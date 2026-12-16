package com.u9.kb.rag.retrieval;

import java.util.Map;

public interface VectorStore {

    record ScoreResult(Map<Long, Double> scores, long parseFailures, long dimMismatches) {
    }

    ScoreResult scores(float[] queryVec, Map<Long, String> embeddings, int expectedDim);

    default float[] parse(String json) {
        if (json == null || json.isBlank()) return new float[0];
        try {
            String s = json.strip();
            if (s.startsWith("[")) s = s.substring(1);
            if (s.endsWith("]")) s = s.substring(0, s.length() - 1);
            if (s.isBlank()) return new float[0];
            String[] parts = s.split(",");
            float[] v = new float[parts.length];
            for (int i = 0; i < parts.length; i++) v[i] = Float.parseFloat(parts[i].strip());
            return v;
        } catch (Exception e) {
            return new float[0];
        }
    }
}
