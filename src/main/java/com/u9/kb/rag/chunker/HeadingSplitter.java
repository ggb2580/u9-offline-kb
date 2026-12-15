package com.u9.kb.rag.chunker;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

public final class HeadingSplitter {

    private HeadingSplitter() {
    }

    record HeadingBoundary(int runeStart, String line) {
    }

    record Sb(int offset, String breadcrumb) {
    }

    public static List<Chunk> splitByHeadings(String text, SplitterConfig cfg, DocProfile profile) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        if (profile == null) {
            profile = ProfileDocument.profile(text);
        }
        int primaryLevel = profile.dominantHeadingLevel();
        if (primaryLevel == 0) {
            return Splitter.splitText(text, cfg);
        }
        List<HeadingBoundary> bounds = findHeadingBoundaries(text, primaryLevel);
        if (bounds.size() <= 1) {
            return Splitter.splitText(text, cfg);
        }
        int[] runes = text.codePoints().toArray();
        HeadingHierarchy hierarchy = new HeadingHierarchy();
        List<Chunk> out = new ArrayList<>();
        int seq = 0;
        for (int i = 0; i < bounds.size(); i++) {
            HeadingBoundary b = bounds.get(i);
            int endRune = i + 1 < bounds.size() ? bounds.get(i + 1).runeStart() : runes.length;
            if (!b.line().isEmpty()) {
                hierarchy.observe(b.line());
            }
            String breadcrumb = hierarchy.breadcrumbWithHashes();
            HeadingHierarchy sectionStart = hierarchy.copy();
            observeSubHeadings(runes, b.runeStart(), endRune, primaryLevel, hierarchy);
            int secLen = endRune - b.runeStart();
            if (secLen == 0) {
                continue;
            }
            int bcLen = breadcrumb.codePointCount(0, breadcrumb.length());
            if (bcLen + 2 + secLen <= cfg.getChunkSize()) {
                out.add(new Chunk(new String(runes, b.runeStart(), secLen), breadcrumb, seq, b.runeStart(), endRune));
                seq++;
                continue;
            }
            List<Sb> subBreadcrumbs = sectionBreadcrumbs(runes, b.runeStart(), endRune, primaryLevel, sectionStart);
            String sectionText = new String(runes, b.runeStart(), secLen);
            List<Chunk> subChunks = Splitter.splitText(sectionText, cfg);
            for (Chunk sub : subChunks) {
                String bc = breadcrumbAtOffset(subBreadcrumbs, sub.getStart(), breadcrumb);
                out.add(new Chunk(sub.getContent(), bc, seq, b.runeStart() + sub.getStart(), b.runeStart() + sub.getEnd()));
                seq++;
            }
        }
        return coalesceTinyChunks(out, cfg.getChunkSize());
    }

    private static List<HeadingBoundary> findHeadingBoundaries(String text, int primaryLevel) {
        int[] runes = text.codePoints().toArray();
        List<HeadingBoundary> bounds = new ArrayList<>();
        bounds.add(new HeadingBoundary(0, ""));
        if (runes.length == 0) {
            return bounds;
        }
        FencedCode fence = new FencedCode();
        int pos = 0;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean[] fc = fence.consume(line);
            if (!fc[0]) {
                Matcher m = Patterns.MARKDOWN_HEADING.matcher(line);
                if (m.find()) {
                    int level = m.group(1).length();
                    if (level >= 1 && level <= primaryLevel) {
                        if (pos > 0) {
                            bounds.add(new HeadingBoundary(pos, line));
                        } else {
                            bounds.set(0, new HeadingBoundary(0, line));
                        }
                    }
                }
            }
            pos += line.codePointCount(0, line.length());
            if (i < lines.length - 1) {
                pos++;
            }
        }
        return bounds;
    }

    private static void observeSubHeadings(int[] runes, int start, int end, int primaryLevel, HeadingHierarchy h) {
        String section = new String(runes, start, end - start);
        FencedCode fence = new FencedCode();
        for (String line : section.split("\n", -1)) {
            boolean[] fc = fence.consume(line);
            if (fc[0]) {
                continue;
            }
            Matcher m = Patterns.MARKDOWN_HEADING.matcher(line);
            if (m.find() && m.group(1).length() > primaryLevel) {
                h.observe(line);
            }
        }
    }

    private static List<Sb> sectionBreadcrumbs(int[] runes, int start, int end, int primaryLevel, HeadingHierarchy seed) {
        HeadingHierarchy h = seed.copy();
        List<Sb> result = new ArrayList<>();
        result.add(new Sb(0, h.breadcrumbWithHashes()));
        String section = new String(runes, start, end - start);
        FencedCode fence = new FencedCode();
        int pos = 0;
        String[] lines = section.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean[] fc = fence.consume(line);
            if (!fc[0]) {
                Matcher m = Patterns.MARKDOWN_HEADING.matcher(line);
                if (m.find() && m.group(1).length() > primaryLevel) {
                    h.observe(line);
                    result.add(new Sb(pos, h.breadcrumbWithHashes()));
                }
            }
            pos += line.codePointCount(0, line.length());
            if (i < lines.length - 1) {
                pos++;
            }
        }
        return result;
    }

    private static String breadcrumbAtOffset(List<Sb> bcs, int offset, String fallback) {
        String result = fallback;
        for (Sb bc : bcs) {
            if (bc.offset() <= offset) {
                result = bc.breadcrumb();
            } else {
                break;
            }
        }
        return result;
    }

    private static List<Chunk> coalesceTinyChunks(List<Chunk> in, int chunkSize) {
        if (in.size() <= 1 || chunkSize <= 0) {
            return in;
        }
        int target = Math.max(chunkSize / 2, 200);
        List<Chunk> out = new ArrayList<>();
        Chunk cur = in.get(0);
        int curLen = cur.getContent().codePointCount(0, cur.getContent().length());
        for (int i = 1; i < in.size(); i++) {
            Chunk next = in.get(i);
            int nextLen = next.getContent().codePointCount(0, next.getContent().length());
            String shared = commonHeadingPrefix(cur.getContextHeader(), next.getContextHeader());
            if (!shared.isEmpty() && cur.getEnd() == next.getStart() && curLen < target && curLen + nextLen <= chunkSize) {
                cur.setContent(cur.getContent() + next.getContent());
                cur.setContextHeader(shared);
                cur.setEnd(next.getEnd());
                curLen += nextLen;
                continue;
            }
            out.add(cur);
            cur = next;
            curLen = nextLen;
        }
        out.add(cur);
        for (int i = 0; i < out.size(); i++) {
            out.get(i).setSeq(i);
        }
        return out;
    }

    private static String commonHeadingPrefix(String a, String b) {
        if (a.equals(b)) {
            return a;
        }
        String[] al = a.split("\n", -1);
        String[] bl = b.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(al.length, bl.length); i++) {
            if (!al[i].equals(bl[i])) {
                break;
            }
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(al[i]);
        }
        return sb.toString();
    }
}
