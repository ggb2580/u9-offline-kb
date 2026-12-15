package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RetrievalService {

    private static final int TOP_K = 5;
    private static final double MIN_SCORE = 0.12;

    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeDocMapper docMapper;
    private final EmbeddingService embeddingService;

    public RetrievalService(KnowledgeChunkMapper chunkMapper, KnowledgeDocMapper docMapper,
                            EmbeddingService embeddingService) {
        this.chunkMapper = chunkMapper;
        this.docMapper = docMapper;
        this.embeddingService = embeddingService;
    }

    public List<Hit> search(String query) {
        if (query == null || query.isBlank()) return List.of();
        List<KnowledgeChunk> chunks = chunkMapper.selectList(
                new LambdaQueryWrapper<KnowledgeChunk>().orderByAsc(KnowledgeChunk::getDocId, KnowledgeChunk::getChunkIndex));
        if (chunks == null || chunks.isEmpty()) return List.of();

        List<float[]> queryVec;
        try {
            queryVec = embeddingService.embed(List.of(query));
        } catch (Exception e) {
            queryVec = List.of();
        }

        Map<Long, String> docTitles = new HashMap<>();
        List<Hit> scored = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeChunk c = chunks.get(i);
            double vecScore = 0;
            if (!queryVec.isEmpty() && c.getEmbedding() != null && !c.getEmbedding().isBlank()) {
                float[] cv = parseVec(c.getEmbedding());
                if (cv.length > 0 && cv.length == queryVec.get(0).length) {
                    vecScore = cosine(queryVec.get(0), cv);
                }
            }
            double kwScore = keywordScore(query, c.getContent());
            double score = vecScore * 0.75 + kwScore * 0.25;
            if (score >= MIN_SCORE) {
                String title = docTitles.computeIfAbsent(c.getDocId(), this::docTitle);
                scored.add(new Hit(c.getId(), c.getDocId(), title, c.getContent(), score));
            }
        }
        scored.sort(Comparator.comparingDouble(Hit::score).reversed());
        if (scored.size() > TOP_K) return scored.subList(0, TOP_K);
        return scored;
    }

    private String docTitle(Long id) {
        KnowledgeDoc doc = docMapper.selectById(id);
        return doc == null ? "文档" + id : doc.getTitle();
    }

    private float[] parseVec(String json) {
        try {
            String s = json.trim();
            if (s.startsWith("[")) s = s.substring(1);
            if (s.endsWith("]")) s = s.substring(0, s.length() - 1);
            if (s.isBlank()) return new float[0];
            String[] parts = s.split(",");
            float[] v = new float[parts.length];
            for (int i = 0; i < parts.length; i++) v[i] = Float.parseFloat(parts[i].trim());
            return v;
        } catch (Exception e) {
            return new float[0];
        }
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

    private double keywordScore(String query, String content) {
        if (content == null || content.isBlank()) return 0;
        String q = query.toLowerCase();
        String c = content.toLowerCase();
        int matched = 0;
        int total = 0;
        for (int i = 0; i + 2 <= q.length(); i++) {
            String gram = q.substring(i, i + 2).replaceAll("\\s", "");
            if (gram.length() < 2) continue;
            total++;
            if (c.contains(gram)) matched++;
        }
        return total == 0 ? 0 : (double) matched / total;
    }

    public record Hit(Long chunkId, Long docId, String title, String content, double score) {
    }
}
