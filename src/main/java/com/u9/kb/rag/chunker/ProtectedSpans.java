package com.u9.kb.rag.chunker;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ProtectedSpans {

    private ProtectedSpans() {
    }

    public record Span(int start, int end) {
    }

    private static final Pattern[] PATTERNS = {
            Patterns.PROTECTED_BLOCK_MATH,
            Patterns.PROTECTED_IMAGE,
            Patterns.PROTECTED_LINK,
            Patterns.PROTECTED_TABLE_HEADER,
            Patterns.PROTECTED_TABLE_ROW,
            Patterns.PROTECTED_FENCED_CODE,
            Patterns.PROTECTED_INLINE_CODE
    };

    public static List<Span> of(String text) {
        List<Span> all = new ArrayList<>();
        for (Pattern p : PATTERNS) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                if (m.end() > m.start()) {
                    all.add(new Span(m.start(), m.end()));
                }
            }
        }
        if (all.isEmpty()) {
            return List.of();
        }
        all.sort(Comparator.comparingInt(Span::start).thenComparing(Comparator.comparingInt(Span::end).reversed()));
        List<Span> result = new ArrayList<>();
        int lastEnd = 0;
        for (Span s : all) {
            if (s.start() >= lastEnd) {
                result.add(s);
                lastEnd = s.end();
            }
        }
        return result;
    }

    public static List<Span> toRuneSpans(String text, List<Span> byteSpans) {
        List<Span> out = new ArrayList<>();
        int runeIdx = 0;
        int byteIdx = 0;
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        for (Span s : byteSpans) {
            while (byteIdx < s.start() && byteIdx < bytes.length) {
                byte b = bytes[byteIdx];
                int seqLen = b < 0x80 ? 1 : (b < 0xE0 ? 2 : (b < 0xF0 ? 3 : 4));
                byteIdx += seqLen;
                runeIdx++;
            }
            int startRune = runeIdx;
            while (byteIdx < s.end() && byteIdx < bytes.length) {
                byte b = bytes[byteIdx];
                int seqLen = b < 0x80 ? 1 : (b < 0xE0 ? 2 : (b < 0xF0 ? 3 : 4));
                byteIdx += seqLen;
                runeIdx++;
            }
            out.add(new Span(startRune, runeIdx));
        }
        return out;
    }
}
