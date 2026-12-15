package com.u9.kb.rag.retrieval;

import com.u9.kb.rag.RagConstants;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FusionService {

    private FusionService() {
    }

    public record RankedList(List<ScoredChunk> items) {
    }

    public static List<ScoredChunk> fuseOrDeduplicate(List<ScoredChunk> vectorResults,
                                                      List<ScoredChunk> keywordResults,
                                                      RetrievalConfig cfg) {
        if (keywordResults.isEmpty()) {
            return deduplicateByScore(vectorResults);
        }
        if (vectorResults.isEmpty()) {
            Map<Long, ScoredChunk> kw = new LinkedHashMap<>();
            for (ScoredChunk c : keywordResults) {
                ScoredChunk existing = kw.get(c.getChunkId());
                if (existing == null || c.getScore() > existing.getScore()) {
                    kw.put(c.getChunkId(), c);
                }
            }
            List<ScoredChunk> list = new ArrayList<>(kw.values());
            double max = 0;
            for (ScoredChunk c : list) {
                if (c.getScore() > max) {
                    max = c.getScore();
                }
            }
            if (max > 1) {
                for (ScoredChunk c : list) {
                    c.setScore(c.getScore() / max);
                }
            }
            list.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
            return list;
        }
        return fuseWithRRF(vectorResults, keywordResults, cfg);
    }

    public static List<ScoredChunk> deduplicateByScore(List<ScoredChunk> results) {
        Map<Long, ScoredChunk> map = new LinkedHashMap<>();
        for (ScoredChunk c : results) {
            ScoredChunk existing = map.get(c.getChunkId());
            if (existing == null || c.getScore() > existing.getScore()) {
                map.put(c.getChunkId(), c);
            }
        }
        List<ScoredChunk> out = new ArrayList<>(map.values());
        out.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        return out;
    }

    public static List<ScoredChunk> fuseWithRRF(List<ScoredChunk> vectorResults,
                                                List<ScoredChunk> keywordResults,
                                                RetrievalConfig cfg) {
        int k = cfg.effectiveRRFK();
        double[] weights = cfg.effectiveRRFWeights();
        double wv = weights[0];
        double wk = weights[1];
        double maxRRF = (wv + wk) / (k + 1);

        Map<Long, Integer> vectorRanks = bestRanks(vectorResults);
        Map<Long, Integer> keywordRanks = bestRanks(keywordResults);

        Map<Long, ScoredChunk> info = new LinkedHashMap<>();
        for (ScoredChunk c : vectorResults) {
            ScoredChunk existing = info.get(c.getChunkId());
            if (existing == null || c.getScore() > existing.getScore()) {
                info.put(c.getChunkId(), c);
            }
        }
        for (ScoredChunk c : keywordResults) {
            info.putIfAbsent(c.getChunkId(), c);
        }

        List<ScoredChunk> out = new ArrayList<>();
        for (Map.Entry<Long, ScoredChunk> e : info.entrySet()) {
            Long id = e.getKey();
            ScoredChunk c = e.getValue();
            double rrf = 0;
            Integer rv = vectorRanks.get(id);
            if (rv != null) {
                rrf += wv / (k + rv);
            }
            Integer rk = keywordRanks.get(id);
            if (rk != null) {
                rrf += wk / (k + rk);
            }
            c.setScore(rrf / maxRRF);
            out.add(c);
        }
        out.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        return out;
    }

    private static Map<Long, Integer> bestRanks(List<ScoredChunk> results) {
        Map<Long, Integer> ranks = new HashMap<>();
        List<ScoredChunk> dedup = deduplicateByScore(results);
        for (int i = 0; i < dedup.size(); i++) {
            Long id = dedup.get(i).getChunkId();
            int rank = i + 1;
            Integer existing = ranks.get(id);
            if (existing == null || rank < existing) {
                ranks.put(id, rank);
            }
        }
        return ranks;
    }
}
