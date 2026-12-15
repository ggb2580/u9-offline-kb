package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Splitter {

    private Splitter() {
    }

    static class SplitUnit {
        String text;
        int start;
        int end;

        SplitUnit(String text, int start, int end) {
            this.text = text;
            this.start = start;
            this.end = end;
        }
    }

    public static List<Chunk> splitText(String text, SplitterConfig cfg) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        int chunkSize = cfg.getChunkSize() <= 0 ? RagConstants.DEFAULT_CHUNK_SIZE : cfg.getChunkSize();
        int chunkOverlap = Math.max(0, cfg.getChunkOverlap());
        List<String> separators = cfg.getSeparators();
        String lang = cfg.getLanguages().isEmpty() ? RagConstants.LANG_MIXED : cfg.getLanguages().get(0);
        int tokenBudget = Tokens.charsForTokenLimit(cfg.getTokenLimit(), lang);
        if (tokenBudget > 0 && tokenBudget < chunkSize) {
            chunkSize = tokenBudget;
        }

        List<ProtectedSpans.Span> protectedSpans = ProtectedSpans.of(text);
        List<SplitUnit> units = buildUnitsWithProtection(text, protectedSpans, separators, chunkSize);
        if (tokenBudget > 0) {
            units = splitOversizeUnits(units, tokenBudget);
        }
        return mergeUnits(units, chunkSize, chunkOverlap);
    }

    public static List<String> splitBySeparators(String text, List<String> separators, int chunkSize) {
        if (text == null || text.isEmpty() || separators == null || separators.isEmpty()) {
            return text == null || text.isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(text));
        }
        if (chunkSize > 0 && text.codePointCount(0, text.length()) <= chunkSize) {
            return new ArrayList<>(List.of(text));
        }
        for (int i = 0; i < separators.size(); i++) {
            String sep = separators.get(i);
            if (sep == null || sep.isEmpty()) {
                continue;
            }
            Pattern re = Pattern.compile("(" + Pattern.quote(sep) + ")");
            Matcher m = re.matcher(text);
            List<String> matches = new ArrayList<>();
            while (m.find()) {
                matches.add(m.group());
            }
            if (matches.isEmpty()) {
                continue;
            }
            String[] splits = re.split(text, -1);
            List<String> pieces = new ArrayList<>();
            for (int j = 0; j < splits.length; j++) {
                if (!splits[j].isEmpty()) {
                    pieces.add(splits[j]);
                }
                if (j < matches.size() && !matches.get(j).isEmpty()) {
                    pieces.add(matches.get(j));
                }
            }
            if (pieces.size() <= 1) {
                continue;
            }
            List<String> out = new ArrayList<>();
            List<String> remaining = separators.subList(i + 1, separators.size());
            for (String p : pieces) {
                if (chunkSize > 0 && p.codePointCount(0, p.length()) > chunkSize && !remaining.isEmpty()) {
                    out.addAll(splitBySeparators(p, remaining, chunkSize));
                } else {
                    out.add(p);
                }
            }
            return out;
        }
        return new ArrayList<>(List.of(text));
    }

    private static List<SplitUnit> buildUnitsWithProtection(String text, List<ProtectedSpans.Span> protectedSpans,
                                                             List<String> separators, int chunkSize) {
        List<SplitUnit> units = new ArrayList<>();
        int bytePos = 0;
        int runePos = 0;
        byte[] bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        for (ProtectedSpans.Span p : protectedSpans) {
            if (p.start() > bytePos) {
                String pre = new String(bytes, bytePos, p.start() - bytePos, java.nio.charset.StandardCharsets.UTF_8);
                List<String> parts = splitBySeparators(pre, separators, chunkSize);
                int runeOffset = runePos;
                for (String part : parts) {
                    int L = part.codePointCount(0, part.length());
                    units.add(new SplitUnit(part, runeOffset, runeOffset + L));
                    runeOffset += L;
                }
                runePos += pre.codePointCount(0, pre.length());
            }
            String protText = new String(bytes, p.start(), p.end() - p.start(), java.nio.charset.StandardCharsets.UTF_8);
            int protRuneLen = protText.codePointCount(0, protText.length());
            if (protRuneLen > RagConstants.MAX_PROTECTED_SIZE) {
                int[] runes = protText.codePoints().toArray();
                int offset = 0;
                while (offset < runes.length) {
                    int chunkEnd = offset + RagConstants.MAX_PROTECTED_SIZE;
                    if (chunkEnd > runes.length) {
                        chunkEnd = runes.length;
                    } else {
                        for (int i = chunkEnd - 1; i > Math.max(offset + 1, chunkEnd - 200); i--) {
                            if (runes[i] == '\n' || runes[i] == ' ') {
                                chunkEnd = i + 1;
                                break;
                            }
                        }
                    }
                    units.add(new SplitUnit(new String(runes, offset, chunkEnd - offset),
                            runePos + offset, runePos + chunkEnd));
                    offset = chunkEnd;
                }
            } else {
                units.add(new SplitUnit(protText, runePos, runePos + protRuneLen));
            }
            runePos += protRuneLen;
            bytePos = p.end();
        }
        if (bytePos < bytes.length) {
            String remaining = new String(bytes, bytePos, bytes.length - bytePos, java.nio.charset.StandardCharsets.UTF_8);
            List<String> parts = splitBySeparators(remaining, separators, chunkSize);
            int runeOffset = runePos;
            for (String part : parts) {
                int L = part.codePointCount(0, part.length());
                units.add(new SplitUnit(part, runeOffset, runeOffset + L));
                runeOffset += L;
            }
        }
        return units;
    }

    private static List<SplitUnit> splitOversizeUnits(List<SplitUnit> units, int limit) {
        List<SplitUnit> out = new ArrayList<>();
        for (SplitUnit u : units) {
            int L = u.text.codePointCount(0, u.text.length());
            if (L <= limit) {
                out.add(u);
                continue;
            }
            int[] runes = u.text.codePoints().toArray();
            int offset = 0;
            while (offset < runes.length) {
                int end = runeSplitEnd(runes, offset, limit);
                out.add(new SplitUnit(new String(runes, offset, end - offset), u.start + offset, u.start + end));
                offset = end;
            }
        }
        return out;
    }

    private static int runeSplitEnd(int[] runes, int offset, int limit) {
        int end = offset + limit;
        if (end >= runes.length) {
            return runes.length;
        }
        for (int i = end - 1; i > offset && i > end - 200; i--) {
            if (runes[i] == '\n' || runes[i] == ' ') {
                return i + 1;
            }
        }
        return end;
    }

    private static List<Chunk> mergeUnits(List<SplitUnit> units, int chunkSize, int chunkOverlap) {
        if (units.isEmpty()) {
            return new ArrayList<>();
        }
        HeaderTracker ht = new HeaderTracker();
        List<Chunk> chunks = new ArrayList<>();
        List<SplitUnit> current = new ArrayList<>();
        int curLen = 0;
        for (SplitUnit u : units) {
            int uLen = u.text.codePointCount(0, u.text.length());
            if (uLen > RagConstants.ABSOLUTE_MAX_SIZE) {
                if (!current.isEmpty()) {
                    chunks.add(buildChunk(current, chunks.size()));
                    current.clear();
                    curLen = 0;
                }
                ht.update(u.text);
                int[] runes = u.text.codePoints().toArray();
                int offset = 0;
                while (offset < runes.length) {
                    int chunkEnd = offset + RagConstants.ABSOLUTE_MAX_SIZE;
                    if (chunkEnd > runes.length) {
                        chunkEnd = runes.length;
                    } else {
                        for (int i = chunkEnd - 1; i > Math.max(offset + 1, chunkEnd - 200); i--) {
                            if (runes[i] == '\n' || runes[i] == ' ') {
                                chunkEnd = i + 1;
                                break;
                            }
                        }
                    }
                    chunks.add(new Chunk(new String(runes, offset, chunkEnd - offset), "", chunks.size(),
                            u.start + offset, u.start + chunkEnd));
                    offset = chunkEnd;
                }
                continue;
            }
            ht.update(u.text);
            if (ht.headerEndedThisUnit && !current.isEmpty()) {
                chunks.add(buildChunk(current, chunks.size()));
                current.clear();
                curLen = 0;
            }
            String headers = ht.getHeaders();
            int headersLen = headers.codePointCount(0, headers.length());
            if (headersLen > chunkSize) {
                headers = "";
                headersLen = 0;
            }

            if (curLen + uLen + headersLen > chunkSize && !current.isEmpty()) {
                chunks.add(buildChunk(current, chunks.size()));
                OverlapResult overlap = computeOverlap(current, chunkOverlap, chunkSize, uLen);
                current = new ArrayList<>(overlap.units);
                curLen = overlap.length;
                if (!headers.isEmpty() && headersLen + uLen <= chunkSize) {
                    while (!current.isEmpty() && curLen + uLen + headersLen > chunkSize) {
                        SplitUnit first = current.get(0);
                        curLen -= first.text.codePointCount(0, first.text.length());
                        current.remove(0);
                    }
                    String overlapText = unitsText(current);
                    if (!HeaderTracker.headerAlreadyPresent(headers, overlapText, u.text)
                            && !HeaderTracker.headerColumnMismatch(headers, u.text)) {
                        int startPos = current.isEmpty() ? u.start : current.get(0).start;
                        current.add(0, new SplitUnit(headers, startPos, startPos));
                        curLen += headersLen;
                    }
                }
            }
            if (curLen + uLen > RagConstants.ABSOLUTE_MAX_SIZE && !current.isEmpty()) {
                chunks.add(buildChunk(current, chunks.size()));
                current.clear();
                curLen = 0;
            }
            current.add(u);
            curLen += uLen;
        }
        if (!current.isEmpty()) {
            chunks.add(buildChunk(current, chunks.size()));
        }
        return chunks;
    }

    private record OverlapResult(List<SplitUnit> units, int length) {
    }

    private static Chunk buildChunk(List<SplitUnit> units, int seq) {
        if (units.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (SplitUnit u : units) {
            sb.append(u.text);
        }
        return new Chunk(sb.toString(), "", seq, units.get(0).start, units.get(units.size() - 1).end);
    }

    private static String unitsText(List<SplitUnit> units) {
        StringBuilder sb = new StringBuilder();
        for (SplitUnit u : units) {
            sb.append(u.text);
        }
        return sb.toString();
    }

    private static OverlapResult computeOverlap(List<SplitUnit> current, int chunkOverlap, int chunkSize, int nextLen) {
        if (chunkOverlap <= 0) {
            return new OverlapResult(new ArrayList<>(), 0);
        }
        int maxOverlap = chunkOverlap;
        int remaining = chunkSize - nextLen;
        if (remaining < maxOverlap) {
            maxOverlap = remaining;
        }
        if (maxOverlap <= 0) {
            return new OverlapResult(new ArrayList<>(), 0);
        }
        List<SplitUnit> window = semanticOverlapWindow(current, maxOverlap + RagConstants.SEMANTIC_OVERLAP_LOOKBEHIND);
        if (window == null || window.isEmpty()) {
            return new OverlapResult(new ArrayList<>(), 0);
        }
        String windowText = unitsText(window);
        int windowRuneLen = windowText.codePointCount(0, windowText.length());
        int originalStart = Math.max(0, windowRuneLen - maxOverlap);
        int[] boundary = findSemanticOverlapBoundary(windowText, originalStart);
        if (boundary[1] == 0) {
            return new OverlapResult(new ArrayList<>(), 0);
        }
        List<SplitUnit> overlap = trimUnitsPrefix(window, boundary[0]);
        int overlapLen = 0;
        for (SplitUnit u : overlap) {
            overlapLen += u.text.codePointCount(0, u.text.length());
        }
        if (overlapLen <= 0 || overlapLen > maxOverlap || unitsText(overlap).strip().isEmpty()) {
            return new OverlapResult(new ArrayList<>(), 0);
        }
        return new OverlapResult(overlap, overlapLen);
    }

    private static List<SplitUnit> semanticOverlapWindow(List<SplitUnit> current, int maxLen) {
        int remaining = maxLen;
        List<SplitUnit> reversed = new ArrayList<>();
        for (int i = current.size() - 1; i >= 0 && remaining > 0; i--) {
            SplitUnit u = current.get(i);
            int L = u.text.codePointCount(0, u.text.length());
            if (L == 0) {
                continue;
            }
            if (u.start == u.end || u.end - u.start != L) {
                break;
            }
            if (L <= remaining) {
                reversed.add(u);
                remaining -= L;
                continue;
            }
            int[] runes = u.text.codePoints().toArray();
            int start = L - remaining;
            reversed.add(new SplitUnit(new String(runes, start, remaining), u.start + start, u.end));
            remaining = 0;
        }
        if (reversed.isEmpty()) {
            return null;
        }
        List<SplitUnit> out = new ArrayList<>();
        for (int i = reversed.size() - 1; i >= 0; i--) {
            out.add(reversed.get(i));
        }
        return out;
    }

    private static int[] findSemanticOverlapBoundary(String text, int minEnd) {
        int[] runes = text.codePoints().toArray();
        if (runes.length == 0) {
            return new int[]{0, 0};
        }
        minEnd = Math.max(0, Math.min(minEnd, runes.length));
        List<ProtectedSpans.Span> protectedList = ProtectedSpans.toRuneSpans(text, ProtectedSpans.of(text));

        int[] best = {-1, -1, Integer.MAX_VALUE};

        boolean[] paragraphRune = new boolean[runes.length];
        for (int i = 0; i + 3 < runes.length; i++) {
            if (runes[i] == '\r' && runes[i + 1] == '\n' && runes[i + 2] == '\r' && runes[i + 3] == '\n') {
                consider(runes, protectedList, i, i + 4, 1, minEnd, best);
                paragraphRune[i] = paragraphRune[i + 1] = paragraphRune[i + 2] = paragraphRune[i + 3] = true;
                i += 3;
            } else if (runes[i] == '\n' && runes[i + 1] == '\n') {
                consider(runes, protectedList, i, i + 2, 1, minEnd, best);
                paragraphRune[i] = paragraphRune[i + 1] = true;
                i++;
            }
        }
        for (int i = 0; i < runes.length; i++) {
            if (paragraphRune[i]) {
                continue;
            }
            if (runes[i] == '\r' && i + 1 < runes.length && runes[i + 1] == '\n') {
                consider(runes, protectedList, i, i + 2, 2, minEnd, best);
                i++;
            } else if (runes[i] == '\n') {
                consider(runes, protectedList, i, i + 1, 2, minEnd, best);
            }
        }
        for (int i = 0; i < runes.length; i++) {
            char c = (char) runes[i];
            if (c == '。' || c == '？' || c == '！') {
                consider(runes, protectedList, i, i + 1, 3, minEnd, best);
            } else if ((c == '.' || c == '?' || c == '!') && i + 1 < runes.length && runes[i + 1] == ' ') {
                consider(runes, protectedList, i, i + 2, 3, minEnd, best);
            }
        }
        return best[1] >= 0 ? new int[]{best[1], 1} : new int[]{0, 0};
    }

    private static void consider(int[] runes, List<ProtectedSpans.Span> protectedList, int start, int end,
                                 int priority, int minEnd, int[] best) {
        if (start < 0 || end <= start || end < minEnd || end > runes.length) {
            return;
        }
        if (insideProtected(protectedList, start)) {
            return;
        }
        StringBuilder tail = new StringBuilder();
        for (int i = end; i < runes.length; i++) {
            tail.appendCodePoint(runes[i]);
        }
        if (tail.toString().strip().isEmpty()) {
            return;
        }
        boolean better = best[1] < 0 || priority < best[2] || (priority == best[2] && start < best[0]);
        if (better) {
            best[0] = start;
            best[1] = end;
            best[2] = priority;
        }
    }

    private static boolean insideProtected(List<ProtectedSpans.Span> spans, int pos) {
        for (ProtectedSpans.Span s : spans) {
            if (pos < s.start()) {
                return false;
            }
            if (s.start() <= pos && pos < s.end()) {
                return true;
            }
        }
        return false;
    }

    private static List<SplitUnit> trimUnitsPrefix(List<SplitUnit> units, int prefixLen) {
        List<SplitUnit> out = new ArrayList<>();
        int remaining = prefixLen;
        for (SplitUnit u : units) {
            int L = u.text.codePointCount(0, u.text.length());
            if (remaining <= 0) {
                out.add(new SplitUnit(u.text, u.start, u.end));
                continue;
            }
            if (L <= remaining) {
                remaining -= L;
                continue;
            }
            int[] runes = u.text.codePoints().toArray();
            out.add(new SplitUnit(new String(runes, remaining, L - remaining), u.start + remaining, u.end));
            remaining = 0;
        }
        return out;
    }

    public static List<Chunk> splitParentChild(String text, SplitterConfig parentCfg, SplitterConfig childCfg) {
        parentCfg.ensureDefaults();
        childCfg.ensureDefaults();
        List<Chunk> parents = StructuredChunker.split(text, parentCfg);
        List<Chunk> newParents = new ArrayList<>();
        List<Chunk> children = new ArrayList<>();
        int childSeq = 0;
        String lang = childCfg.getLanguages().isEmpty() ? RagConstants.LANG_MIXED : childCfg.getLanguages().get(0);
        int budget = Tokens.charsForTokenLimit(childCfg.getTokenLimit(), lang);
        for (Chunk parent : parents) {
            List<Chunk> subs = mapChildrenToSource(parent, StructuredChunker.split(parent.getContent(), childCfg));
            subs = enforceChunkBudget(subs, budget);
            int parentIndex = -1;
            if (subs.size() > 1 || (subs.size() == 1 && !subs.get(0).getContent().equals(parent.getContent()))) {
                parentIndex = newParents.size();
                parent.setSeq(parentIndex);
                newParents.add(parent);
            }
            for (Chunk sub : subs) {
                sub.setParentChunkId(parentIndex >= 0 ? "p" + parentIndex : "");
                sub.setSeq(childSeq++);
                children.add(sub);
            }
        }
        return children;
    }

    private static List<Chunk> mapChildrenToSource(Chunk parent, List<Chunk> children) {
        int offset = parent.getEnd() - parent.getContent().codePointCount(0, parent.getContent().length());
        List<Chunk> out = new ArrayList<>();
        for (Chunk child : children) {
            child.setStart(Math.max(parent.getStart(), offset + child.getStart()));
            child.setEnd(child.getEnd() + offset);
            if (child.getEnd() <= child.getStart()) {
                continue;
            }
            out.add(child);
        }
        return out;
    }

    public static List<Chunk> enforceChunkBudget(List<Chunk> chunks, int budget) {
        if (budget <= 0 || chunks.isEmpty()) {
            return chunks;
        }
        List<Chunk> out = new ArrayList<>();
        for (Chunk c : chunks) {
            int[] content = c.getContent().codePoints().toArray();
            int headerLen = c.getContextHeader().codePointCount(0, c.getContextHeader().length());
            int overhead = headerLen;
            if (headerLen > 0) {
                overhead += 2;
            }
            int spanLen = c.getEnd() - c.getStart();
            int prefixLen = content.length - spanLen;
            if (spanLen <= 0) {
                prefixLen = content.length;
            } else if (prefixLen < 0) {
                prefixLen = 0;
            }
            if (overhead + content.length <= budget) {
                out.add(c);
                continue;
            }
            boolean keepPrefix = prefixLen > 0;
            if (overhead + prefixLen >= budget) {
                c.setContextHeader("");
                overhead = 0;
            }
            if (overhead + prefixLen >= budget) {
                keepPrefix = false;
            }
            int bodyBudget = budget - overhead;
            if (keepPrefix) {
                bodyBudget -= prefixLen;
            }
            if (bodyBudget <= 0) {
                c.setContextHeader("");
                bodyBudget = budget;
                if (keepPrefix) {
                    bodyBudget -= prefixLen;
                }
                if (bodyBudget <= 0) {
                    keepPrefix = false;
                    bodyBudget = budget;
                }
            }
            int[] body = Arrays.copyOfRange(content, prefixLen, content.length);
            int offset = 0;
            while (offset < body.length) {
                int end = runeSplitEnd(body, offset, bodyBudget);
                String piece = new String(body, offset, end - offset);
                if (offset == 0 && keepPrefix && prefixLen > 0) {
                    piece = new String(content, 0, prefixLen) + piece;
                }
                out.add(new Chunk(piece, c.getContextHeader(), c.getSeq(), c.getStart() + offset, c.getStart() + end));
                offset = end;
            }
        }
        return out;
    }
}
