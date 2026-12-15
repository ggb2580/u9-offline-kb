package com.u9.kb.knowledge.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class TextChunker {

    private static final int CHUNK_SIZE = 512;
    private static final int OVERLAP = 80;

    public List<String> split(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) return chunks;
        String clean = text.replace("\r\n", "\n").replace("\r", "\n").trim();
        int len = clean.length();
        int start = 0;
        while (start < len) {
            int end = Math.min(start + CHUNK_SIZE, len);
            if (end < len) {
                int cut = findBreak(clean, start, end);
                if (cut > start + CHUNK_SIZE / 2) end = cut;
            }
            String piece = clean.substring(start, end).trim();
            if (!piece.isEmpty()) chunks.add(piece);
            if (end >= len) break;
            start = Math.max(start + 1, end - OVERLAP);
        }
        return chunks;
    }

    private int findBreak(String s, int start, int end) {
        int[] marks = {'\n', '。', '；', '！', '？', '.', ';', ' '};
        int best = -1;
        for (int i = end; i > start + CHUNK_SIZE / 2; i--) {
            char c = s.charAt(i - 1);
            for (int m : marks) {
                if (c == m) return i;
            }
        }
        return best > 0 ? best : end;
    }
}
