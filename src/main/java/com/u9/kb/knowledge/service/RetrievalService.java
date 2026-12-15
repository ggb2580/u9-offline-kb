package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.mapper.KnowledgeFaqMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RetrievalService {

    private static final int TOP_K = 6;
    private static final double MIN_SCORE = 0.12;
    private static final double SESSION_BOOST = 1.8;

    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeDocMapper docMapper;
    private final KnowledgeFaqMapper faqMapper;
    private final EmbeddingService embeddingService;

    public RetrievalService(KnowledgeChunkMapper chunkMapper, KnowledgeDocMapper docMapper,
                            KnowledgeFaqMapper faqMapper, EmbeddingService embeddingService) {
        this.chunkMapper = chunkMapper;
        this.docMapper = docMapper;
        this.faqMapper = faqMapper;
        this.embeddingService = embeddingService;
    }

    public List<Hit> search(String query) {
        return search(query, null);
    }

    public List<Hit> search(String query, String sessionId) {
        if (query == null || query.isBlank()) return List.of();
        List<KnowledgeDoc> allowedDocs = docMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getDeleted, 0)
                .eq(KnowledgeDoc::getStatus, "READY")
                .and(w -> w.isNull(KnowledgeDoc::getSessionId)
                        .or(sessionId != null && !sessionId.isBlank(), s -> s.eq(KnowledgeDoc::getSessionId, sessionId))));
        if (allowedDocs == null || allowedDocs.isEmpty()) return List.of();
        java.util.Map<Long, KnowledgeDoc> docById = new HashMap<>();
        for (KnowledgeDoc d : allowedDocs) docById.put(d.getId(), d);
        java.util.Set<Long> allowedIds = docById.keySet();

        List<KnowledgeChunk> chunks = chunkMapper.selectList(
                new LambdaQueryWrapper<KnowledgeChunk>()
                        .in(KnowledgeChunk::getDocId, allowedIds)
                        .orderByAsc(KnowledgeChunk::getDocId, KnowledgeChunk::getChunkIndex));
        if (chunks == null || chunks.isEmpty()) return List.of();

        List<float[]> queryVec;
        try {
            queryVec = embeddingService.embed(List.of(query));
        } catch (Exception e) {
            queryVec = List.of();
        }

        boolean hasSession = sessionId != null && !sessionId.isBlank();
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
            double score = vecScore * 0.7 + kwScore * 0.3;
            KnowledgeDoc doc = docById.get(c.getDocId());
            boolean isSessionDoc = hasSession && doc != null && sessionId.equals(doc.getSessionId());
            if (isSessionDoc) {
                score *= SESSION_BOOST;
                score = Math.max(score, 0.3);
            }
            if (score >= MIN_SCORE) {
                scored.add(toHit(c.getId(), doc, c.getContent(), score));
            }
        }
        List<KnowledgeFaq> faqs = faqMapper.selectList(new LambdaQueryWrapper<KnowledgeFaq>()
                .eq(KnowledgeFaq::getEnabled, 1).eq(KnowledgeFaq::getDeleted, 0));
        if (faqs != null) {
            for (KnowledgeFaq faq : faqs) {
                if (!allowedIds.contains(faq.getDocId())) continue;
                String content = "问：" + faq.getQuestion() + "\n答：" + faq.getAnswer();
                double kw = keywordScore(query, content);
                double score = kw * 0.85;
                KnowledgeDoc doc = docById.get(faq.getDocId());
                if (hasSession && doc != null && sessionId.equals(doc.getSessionId())) score *= SESSION_BOOST;
                if (score >= MIN_SCORE) {
                    Hit base = toHit(-faq.getId(), doc, content, score);
                    scored.add(new Hit(base.chunkId(), base.docId(), base.title(), base.content(),
                            base.score(), base.fileName(), base.fileType(), base.rawFilePath(), base.sourceType()));
                }
            }
        }

        scored.sort(Comparator.comparingDouble(Hit::score).reversed());
        return aggregateByDoc(scored);
    }

    private List<Hit> aggregateByDoc(List<Hit> hits) {
        Map<Long, List<Hit>> grouped = new java.util.LinkedHashMap<>();
        for (Hit h : hits) {
            Long key = h.docId() == null ? Long.valueOf(h.chunkId()) : h.docId();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(h);
        }
        List<Hit> result = new ArrayList<>();
        for (List<Hit> group : grouped.values()) {
            Hit best = group.get(0);
            double topScore = best.score();
            StringBuilder merged = new StringBuilder();
            int limit = 900;
            for (Hit h : group) {
                String piece = h.content() == null ? "" : h.content().trim();
                if (piece.isEmpty() || merged.length() >= limit) continue;
                if (merged.length() > 0) merged.append("\n…\n");
                merged.append(piece.length() > limit - merged.length() ? piece.substring(0, limit - merged.length()) : piece);
            }
            result.add(new Hit(best.chunkId(), best.docId(), best.title(), merged.toString(), topScore,
                    best.fileName(), best.fileType(), best.rawFilePath(), best.sourceType()));
        }
        result.sort(Comparator.comparingDouble(Hit::score).reversed());
        if (result.size() > TOP_K) return result.subList(0, TOP_K);
        return result;
    }

    private Hit toHit(Long chunkId, KnowledgeDoc doc, String content, double score) {
        if (doc == null) {
            return new Hit(chunkId, null, "文档", content, score, null, null, null, null);
        }
        return new Hit(chunkId, doc.getId(), doc.getTitle(), content, score,
                doc.getFileName(), doc.getFileType(), doc.getRawFilePath(), doc.getSourceType());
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

    public record Hit(Long chunkId, Long docId, String title, String content, double score,
                      String fileName, String fileType, String rawFilePath, String sourceType) {
    }
}
