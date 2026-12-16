package com.u9.kb.rag.retrieval;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class InMemoryVectorStore implements VectorStore {

    @Override
    public ScoreResult scores(float[] queryVec, Map<Long, String> embeddings, int expectedDim) {
        Map<Long, Double> out = new HashMap<>();
        long parseFailures = 0;
        long dimMismatches = 0;
        if (queryVec == null || queryVec.length == 0) {
            return new ScoreResult(out, 0, 0);
        }
        int dim = expectedDim > 0 ? expectedDim : queryVec.length;
        for (Map.Entry<Long, String> e : embeddings.entrySet()) {
            String raw = e.getValue();
            if (raw == null || raw.isBlank()) continue;
            float[] v = parse(raw);
            if (v.length == 0) {
                parseFailures++;
                continue;
            }
            if (v.length != dim || v.length != queryVec.length) {
                dimMismatches++;
                continue;
            }
            double score = cosine(queryVec, v);
            out.put(e.getKey(), Math.max(0, Math.min(1, score)));
        }
        return new ScoreResult(out, parseFailures, dimMismatches);
    }

    private double cosine(float[] a, float[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) return 0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
