package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;

public final class HeuristicSplitter {

    private HeuristicSplitter() {
    }

    record Boundary(int runeStart, int priority) {
    }

    public static List<Chunk> splitByHeuristics(String text, SplitterConfig cfg) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        int[] runes = text.codePoints().toArray();
        int totalRunes = runes.length;
        if (totalRunes <= cfg.getChunkSize()) {
            return Splitter.splitText(text, cfg);
        }
        List<Boundary> bounds = findHeuristicBoundaries(text);
        List<ProtectedSpans.Span> protectedList = ProtectedSpans.toRuneSpans(text, ProtectedSpans.of(text));
        List<Boundary> filtered = new ArrayList<>();
        for (Boundary b : bounds) {
            boolean inside = false;
            for (ProtectedSpans.Span s : protectedList) {
                if (s.start() < b.runeStart() && b.runeStart() < s.end()) {
                    inside = true;
                    break;
                }
            }
            if (!inside) {
                filtered.add(b);
            }
        }
        if (filtered.isEmpty()) {
            return Splitter.splitText(text, cfg);
        }
        filtered.sort(Comparator.comparingInt(Boundary::runeStart));
        filtered.add(new Boundary(totalRunes, 0));
        if (filtered.get(0).runeStart() != 0) {
            filtered.add(0, new Boundary(0, 0));
        }
        List<Chunk> out = new ArrayList<>();
        int seq = 0;
        int chunkStart = filtered.get(0).runeStart();
        int curEnd = chunkStart;
        int minChunkSize = Math.max(cfg.getChunkSize() / 4, 50);
        for (int i = 1; i < filtered.size(); i++) {
            int nextEnd = filtered.get(i).runeStart();
            int blockLen = nextEnd - curEnd;
            if (blockLen > cfg.getChunkSize()) {
                if (curEnd - chunkStart > 0) {
                    out.add(appendChunk(runes, chunkStart, curEnd, seq++));
                }
                String sub = new String(runes, curEnd, blockLen);
                for (Chunk c : Splitter.splitText(sub, cfg)) {
                    c.setStart(c.getStart() + curEnd);
                    c.setEnd(c.getEnd() + curEnd);
                    c.setSeq(seq++);
                    out.add(c);
                }
                curEnd = nextEnd;
                chunkStart = nextEnd;
                continue;
            }
            int accumulated = nextEnd - chunkStart;
            if (accumulated > cfg.getChunkSize() && curEnd - chunkStart >= minChunkSize) {
                out.add(appendChunk(runes, chunkStart, curEnd, seq++));
                chunkStart = applyOverlapAligned(runes, curEnd, cfg.getChunkOverlap(), filtered);
            }
            curEnd = nextEnd;
        }
        if (curEnd > chunkStart) {
            out.add(appendChunk(runes, chunkStart, curEnd, seq++));
        }
        return out;
    }

    private static Chunk appendChunk(int[] runes, int start, int end, int seq) {
        if (end <= start) {
            return null;
        }
        String raw = new String(runes, start, end - start);
        if (raw.strip().isEmpty()) {
            return null;
        }
        return new Chunk(raw, "", seq, start, end);
    }

    private static List<Boundary> findHeuristicBoundaries(String text) {
        List<Boundary> bounds = new ArrayList<>();
        int[] runes = text.codePoints().toArray();
        int runePos = 0;
        for (int cp : runes) {
            if (cp == '\f') {
                bounds.add(new Boundary(runePos, RagConstants.PRIO_FORM_FEED));
            }
            runePos++;
        }

        FencedCode fence = new FencedCode();
        runePos = 0;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean[] fc = fence.consume(line);
            if (!fc[0]) {
                if (Patterns.GERMAN_CHAPTER.matcher(line).find()
                        || Patterns.ENGLISH_CHAPTER.matcher(line).find()
                        || Patterns.CHINESE_CHAPTER.matcher(line).find()) {
                    bounds.add(new Boundary(runePos, RagConstants.PRIO_CHAPTER_MARKER));
                } else if (Patterns.NUMBERED_SECTION.matcher(line).find()) {
                    bounds.add(new Boundary(runePos, RagConstants.PRIO_NUMBERED_HEAD));
                } else if (Patterns.ALL_CAPS_HEADING.matcher(line).find()) {
                    bounds.add(new Boundary(runePos, RagConstants.PRIO_ALL_CAPS_HEADING));
                } else if (Patterns.VISUAL_SEPARATOR.matcher(line).find()) {
                    bounds.add(new Boundary(runePos, RagConstants.PRIO_VISUAL_SEP));
                } else if (Patterns.PAGE_FOOTER.matcher(line).find()) {
                    bounds.add(new Boundary(runePos, RagConstants.PRIO_PAGE_FOOTER));
                }
            }
            runePos += line.codePointCount(0, line.length());
            if (i < lines.length - 1) {
                runePos++;
            }
        }

        Matcher blank = Patterns.EXCESSIVE_BLANKS.matcher(text);
        while (blank.find()) {
            int endByte = blank.end();
            int endRune = text.substring(0, endByte).codePointCount(0, endByte);
            bounds.add(new Boundary(endRune, RagConstants.PRIO_BLANK_BLOCK));
        }

        bounds.sort(Comparator.comparingInt(Boundary::runeStart).thenComparing(Comparator.comparingInt(Boundary::priority).reversed()));
        List<Boundary> dedup = new ArrayList<>();
        int prev = -1;
        for (Boundary b : bounds) {
            if (b.runeStart() != prev) {
                dedup.add(b);
                prev = b.runeStart();
            }
        }
        return dedup;
    }

    private static int applyOverlapAligned(int[] runes, int curEnd, int overlap, List<Boundary> bounds) {
        if (overlap <= 0) {
            return curEnd;
        }
        int target = Math.max(0, curEnd - overlap);
        int windowStart = Math.max(0, curEnd - 2 * overlap);
        int idx = -1;
        for (int i = 0; i < bounds.size(); i++) {
            if (bounds.get(i).runeStart() >= curEnd) {
                break;
            }
            idx = i;
        }
        if (idx >= 0 && bounds.get(idx).runeStart() >= windowStart) {
            return bounds.get(idx).runeStart();
        }
        for (int i = target; i > windowStart && i < runes.length; i--) {
            if (runes[i] == '\n') {
                return i + 1;
            }
        }
        return target;
    }
}
