package com.u9.kb.rag.retrieval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.mapper.KnowledgeFaqMapper;
import com.u9.kb.knowledge.service.EmbeddingService;
import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.pipeline.QueryExpansionService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class HybridRetrievalService {

    private final KnowledgeDocMapper docMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeFaqMapper faqMapper;
    private final EmbeddingService embeddingService;
    private final RerankService rerankService;
    private final QueryExpansionService expansionService;
    private final VectorStore vectorStore;

    private final AtomicLong vectorParseFailures = new AtomicLong();
    private final AtomicLong vectorDimMismatches = new AtomicLong();

    public HybridRetrievalService(KnowledgeDocMapper docMapper, KnowledgeChunkMapper chunkMapper,
                                  KnowledgeFaqMapper faqMapper, EmbeddingService embeddingService,
                                  RerankService rerankService, QueryExpansionService expansionService,
                                  VectorStore vectorStore) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.faqMapper = faqMapper;
        this.embeddingService = embeddingService;
        this.rerankService = rerankService;
        this.expansionService = expansionService;
        this.vectorStore = vectorStore;
    }

    public record RetrieveResult(List<ScoredChunk> chunks, String intent, boolean needsRetrieval) {
    }

    public long getVectorParseFailures() {
        return vectorParseFailures.get();
    }

    public long getVectorDimMismatches() {
        return vectorDimMismatches.get();
    }

    private List<KnowledgeDoc> visibleDocs(String sessionId, String principal) {
        List<KnowledgeDoc> docs = docMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getDeleted, 0)
                .eq(KnowledgeDoc::getStatus, "READY")
                .eq(KnowledgeDoc::getEnableStatus, "enabled")
                .and(w -> w.isNull(KnowledgeDoc::getSessionId)
                        .or(sessionId != null && !sessionId.isBlank(), s -> s.eq(KnowledgeDoc::getSessionId, sessionId))));
        if (docs == null) return new ArrayList<>();
        String tenant = null;
        java.util.Set<Long> kbScope = null;
        if (principal != null && !principal.isBlank()) {
            for (String part : principal.split("\\|")) {
                if (part.startsWith("tenant:")) {
                    tenant = part.substring(7);
                } else if (part.startsWith("kb:")) {
                    try {
                        kbScope = java.util.Set.of(Long.parseLong(part.substring(3)));
                    } catch (Exception ignore) {
                    }
                }
            }
        }
        final String finalTenant = tenant;
        final java.util.Set<Long> finalKbScope = kbScope;
        docs.removeIf(d -> {
            String t = d.getTenantId();
            if (t != null && !t.isBlank() && !t.equals(finalTenant)) return true;
            if (finalKbScope != null && d.getKbId() != null && !finalKbScope.contains(d.getKbId())) return true;
            String meta = d.getCustomMetadata();
            return meta != null && meta.contains("\"acl:deny\"") && principal != null && meta.contains(principal);
        });
        return docs;
    }

    public RetrieveResult retrieve(String query, String sessionId, RetrievalConfig cfg,
                                   String intent, boolean enableRerank) {
        return retrieve(query, sessionId, null, cfg, intent, enableRerank);
    }

    public RetrieveResult retrieve(String query, String sessionId, String principal, RetrievalConfig cfg,
                                   String intent, boolean enableRerank) {
        boolean needsRetrieval = com.u9.kb.rag.pipeline.QueryUnderstandService.needsRetrieval(intent);
        if (!needsRetrieval) {
            return new RetrieveResult(new ArrayList<>(), intent, false);
        }
        if (query == null || query.isBlank()) {
            return new RetrieveResult(new ArrayList<>(), intent, true);
        }

        List<KnowledgeDoc> docs = visibleDocs(sessionId, principal);
        if (docs == null || docs.isEmpty()) {
            return new RetrieveResult(new ArrayList<>(), intent, true);
        }
        Map<Long, KnowledgeDoc> docById = new HashMap<>();
        for (KnowledgeDoc d : docs) {
            docById.put(d.getId(), d);
        }
        Set<Long> allowedIds = docById.keySet();

        List<KnowledgeChunk> chunks = chunkMapper.selectByDocIds(new ArrayList<>(allowedIds));
        if (chunks == null) {
            chunks = new ArrayList<>();
        }
        List<ScoredChunk> corpus = new ArrayList<>();
        for (KnowledgeChunk c : chunks) {
            if (Boolean.FALSE.equals(c.getIsEnabled()) || "failed".equals(c.getIndexStatus())
                    || "processing".equals(c.getIndexStatus())) {
                continue;
            }
            String type = c.getChunkType() == null ? "text" : c.getChunkType();
            if (!Set.of("text", "parent_text", "summary", "faq", "table_column", "table_summary").contains(type)) {
                continue;
            }
            corpus.add(toScored(c, docById.get(c.getDocId())));
        }

        int matchCount = normalizedMatchCount(cfg.effectiveEmbeddingTopK());
        int poolSize = Math.min(matchCount * 5, RagConstants.MAX_RETRIEVAL_POOL_SIZE);

        Map<Long, KnowledgeChunk> chunkById = new HashMap<>();
        for (KnowledgeChunk c : chunks) {
            chunkById.put(c.getId(), c);
        }

        boolean embeddingLocal = embeddingService.isLocalMode();
        List<ScoredChunk> vectorResults = embeddingLocal
                ? new ArrayList<>()
                : vectorRecall(query, corpus, cfg, poolSize, chunkById);
        List<ScoredChunk> keywordResults = keywordRecall(query, corpus, cfg, poolSize);

        if (keywordResults.isEmpty() && expansionService != null) {
            List<String> variants = expansionService.expand(query);
            for (String v : variants) {
                List<ScoredChunk> expanded = keywordRecall(v, corpus, cfg, poolSize);
                keywordResults.addAll(expanded);
            }
        }

        List<ScoredChunk> fused = FusionService.fuseOrDeduplicate(vectorResults, keywordResults, cfg);
        fused = DedupService.removeDuplicateResults(fused);

        List<ScoredChunk> faqResults = faqRecall(query, allowedIds, docById, sessionId);
        fused.addAll(faqResults);
        fused.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        if (fused.size() > poolSize) {
            fused = new ArrayList<>(fused.subList(0, poolSize));
        }

        fused = enrichWithContext(fused, chunkById, docById);

        if (enableRerank) {
            RerankService.RerankResult rr = rerankService.rerank(query, fused, cfg);
            fused = rr.results();
        }

        int finalTopK = Math.min(cfg.effectiveRerankTopK(), RagConstants.MAX_REQUESTED_RESULTS);
        if (fused.size() > finalTopK) {
            fused = new ArrayList<>(fused.subList(0, finalTopK));
        }
        return new RetrieveResult(fused, intent, true);
    }

    private int normalizedMatchCount(int requested) {
        if (requested <= 0) {
            return RagConstants.DEFAULT_RETRIEVAL_TOP_K;
        }
        return Math.min(requested, RagConstants.MAX_RETRIEVAL_POOL_SIZE);
    }

    private List<ScoredChunk> vectorRecall(String query, List<ScoredChunk> corpus, RetrievalConfig cfg, int topK,
                                           Map<Long, KnowledgeChunk> chunkById) {
        List<ScoredChunk> out = new ArrayList<>();
        List<float[]> qVec;
        try {
            qVec = embeddingService.embed(List.of(query));
        } catch (Exception e) {
            return out;
        }
        if (qVec.isEmpty()) {
            return out;
        }
        float[] q = qVec.get(0);
        Map<Long, String> embeddings = new HashMap<>();
        for (ScoredChunk c : corpus) {
            KnowledgeChunk kc = chunkById.get(c.getChunkId());
            if (kc != null && kc.getEmbedding() != null && !kc.getEmbedding().isBlank()) {
                embeddings.put(c.getChunkId(), kc.getEmbedding());
            }
        }
        int expectedDim = com.u9.kb.rag.RagSettings.embeddingDim();
        VectorStore.ScoreResult result = vectorStore.scores(q, embeddings, expectedDim);
        vectorParseFailures.addAndGet(result.parseFailures());
        vectorDimMismatches.addAndGet(result.dimMismatches());
        for (ScoredChunk c : corpus) {
            Double score = result.scores().get(c.getChunkId());
            if (score != null && score >= cfg.effectiveVectorThreshold()) {
                c.setVectorScore(score);
                c.setScore(score);
                out.add(c);
            }
        }
        out.sort(Comparator.comparingDouble(ScoredChunk::getVectorScore).reversed());
        if (out.size() > topK) {
            return new ArrayList<>(out.subList(0, topK));
        }
        return out;
    }

    private List<ScoredChunk> keywordRecall(String query, List<ScoredChunk> corpus, RetrievalConfig cfg, int topK) {
        Map<Long, Double> scores = Bm25.score(corpus, query);
        Bm25.rescale(scores);
        List<ScoredChunk> out = new ArrayList<>();
        for (ScoredChunk c : corpus) {
            double s = scores.getOrDefault(c.getChunkId(), 0.0);
            if (s >= cfg.effectiveKeywordThreshold()) {
                c.setKeywordScore(s);
                ScoredChunk copy = copyOf(c);
                copy.setScore(s);
                out.add(copy);
            }
        }
        out.sort(Comparator.comparingDouble(ScoredChunk::getKeywordScore).reversed());
        if (out.size() > topK) {
            return new ArrayList<>(out.subList(0, topK));
        }
        return out;
    }

    private List<ScoredChunk> faqRecall(String query, Set<Long> allowedIds, Map<Long, KnowledgeDoc> docById, String sessionId) {
        List<ScoredChunk> out = new ArrayList<>();
        List<KnowledgeFaq> faqs = faqMapper.selectList(new LambdaQueryWrapper<KnowledgeFaq>()
                .eq(KnowledgeFaq::getEnabled, 1).eq(KnowledgeFaq::getDeleted, 0));
        if (faqs == null) {
            return out;
        }
        Map<Long, Double> scores = new HashMap<>();
        List<ScoredChunk> tmp = new ArrayList<>();
        for (KnowledgeFaq f : faqs) {
            if (!allowedIds.contains(f.getDocId())) {
                continue;
            }
            ScoredChunk c = new ScoredChunk();
            c.setChunkId(-f.getId());
            c.setDocId(f.getDocId());
            c.setContent("问：" + f.getQuestion() + "\n答：" + f.getAnswer());
            c.setChunkType("faq");
            c.setScore(0);
            tmp.add(c);
        }
        scores.putAll(Bm25.score(tmp, query));
        for (ScoredChunk c : tmp) {
            double s = scores.getOrDefault(c.getChunkId(), 0.0);
            if (s > 0) {
                c.setScore(s * 0.55);
                KnowledgeDoc doc = docById.get(c.getDocId());
                applyDocMeta(c, doc);
                if (sessionId != null && !sessionId.isBlank() && doc != null && sessionId.equals(doc.getSessionId())) {
                    c.setScore(c.getScore() * 1.2);
                }
                out.add(c);
            }
        }
        return out;
    }

    private List<ScoredChunk> enrichWithContext(List<ScoredChunk> hits, Map<Long, KnowledgeChunk> byId,
                                                Map<Long, KnowledgeDoc> docById) {
        Set<Long> added = new HashSet<>();
        for (ScoredChunk h : hits) {
            added.add(h.getChunkId());
        }
        List<ScoredChunk> enriched = new ArrayList<>(hits);
        for (ScoredChunk h : new ArrayList<>(hits)) {
            KnowledgeChunk kc = byId.get(h.getChunkId());
            if (kc == null || kc.getParentChunkId() == null || kc.getParentChunkId().isBlank()) {
                continue;
            }
            try {
                Long parentId = Long.valueOf(kc.getParentChunkId());
                if (!added.contains(parentId)) {
                    KnowledgeChunk parent = byId.get(parentId);
                    if (parent != null) {
                        ScoredChunk pc = toScored(parent, docById.get(parent.getDocId()));
                        pc.setScore(h.getScore());
                        pc.setMatchType("parent_chunk");
                        enriched.add(pc);
                        added.add(parentId);
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return enriched;
    }

    private ScoredChunk toScored(KnowledgeChunk c, KnowledgeDoc doc) {
        ScoredChunk s = new ScoredChunk();
        s.setChunkId(c.getId());
        s.setDocId(c.getDocId());
        s.setContent(c.getContent());
        s.setContextHeader(c.getContextHeader());
        s.setChunkType(c.getChunkType());
        s.setParentChunkId(c.getParentChunkId());
        s.setPreChunkId(c.getPreChunkId());
        s.setNextChunkId(c.getNextChunkId());
        s.setChunkIndex(c.getChunkIndex());
        s.setStartAt(c.getStartAt());
        s.setEndAt(c.getEndAt());
        s.setSourceLocators(c.getSourceLocators());
        s.setMatchType("chunk");
        applyDocMeta(s, doc);
        s.setDoc(doc);
        return s;
    }

    private void applyDocMeta(ScoredChunk s, KnowledgeDoc doc) {
        if (doc == null) {
            s.setTitle("文档");
            return;
        }
        s.setTitle(doc.getTitle());
        s.setFileName(doc.getFileName());
        s.setFileType(doc.getFileType());
        s.setSourceType(doc.getSourceType());
        s.setRawFilePath(doc.getRawFilePath());
    }

    private ScoredChunk copyOf(ScoredChunk c) {
        ScoredChunk copy = new ScoredChunk();
        copy.setChunkId(c.getChunkId());
        copy.setDocId(c.getDocId());
        copy.setContent(c.getContent());
        copy.setContextHeader(c.getContextHeader());
        copy.setChunkType(c.getChunkType());
        copy.setParentChunkId(c.getParentChunkId());
        copy.setPreChunkId(c.getPreChunkId());
        copy.setNextChunkId(c.getNextChunkId());
        copy.setChunkIndex(c.getChunkIndex());
        copy.setStartAt(c.getStartAt());
        copy.setEndAt(c.getEndAt());
        copy.setSourceLocators(c.getSourceLocators());
        copy.setTitle(c.getTitle());
        copy.setFileName(c.getFileName());
        copy.setFileType(c.getFileType());
        copy.setSourceType(c.getSourceType());
        copy.setRawFilePath(c.getRawFilePath());
        copy.setDoc(c.getDoc());
        copy.setMatchType(c.getMatchType());
        copy.setVectorScore(c.getVectorScore());
        copy.setKeywordScore(c.getKeywordScore());
        return copy;
    }

}
