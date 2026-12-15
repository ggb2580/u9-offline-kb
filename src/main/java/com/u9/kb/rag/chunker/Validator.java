package com.u9.kb.rag.chunker;

import com.u9.kb.rag.RagConstants;

import java.util.List;

public final class Validator {

    private Validator() {
    }

    public record Result(boolean ok, String reason) {
    }

    public static Result validate(List<Chunk> chunks, int totalChars, int chunkSize) {
        if (chunks == null || chunks.isEmpty()) {
            return new Result(false, "no chunks produced");
        }
        if (chunks.size() == 1 && totalChars > 2 * chunkSize) {
            return new Result(false, "single chunk for large document");
        }
        int sum = 0;
        int maxLen = 0;
        int minLen = Integer.MAX_VALUE;
        for (Chunk c : chunks) {
            int L = c.getContent().codePointCount(0, c.getContent().length());
            sum += L;
            maxLen = Math.max(maxLen, L);
            minLen = Math.min(minLen, L);
        }
        int tinyCount = 0;
        for (int i = 0; i < chunks.size() - 1; i++) {
            int L = chunks.get(i).getContent().codePointCount(0, chunks.get(i).getContent().length());
            if (L < RagConstants.MIN_TINY_CHUNK) {
                tinyCount++;
            }
        }
        if (tinyCount > chunks.size() / 4 && tinyCount > 2) {
            return new Result(false, "too many tiny chunks");
        }
        if (maxLen < chunkSize / 4 && totalChars > chunkSize) {
            return new Result(false, "all chunks far below target size");
        }
        if (maxLen > 2 * chunkSize && chunkSize > 0) {
            return new Result(false, "chunk exceeds 2x target size");
        }
        return new Result(true, "");
    }
}
