package com.u9.kb.rag.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.service.EmbeddingService;
import com.u9.kb.knowledge.service.KnowledgeEnrichService;
import com.u9.kb.knowledge.service.KnowledgeIndexService;
import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.RagSettings;
import com.u9.kb.rag.chunker.Chunk;
import com.u9.kb.rag.chunker.SplitterConfig;
import com.u9.kb.rag.chunker.StructuredChunker;
import com.u9.kb.rag.chunker.Tokens;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class DocumentPipelineService {

    private final KnowledgeDocMapper docMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final EmbeddingService embeddingService;
    private final KnowledgeIndexService indexService;
    private final StructuredChunker chunker;
    private final KnowledgeEnrichService enrichService;

    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "kb-pipeline");
        t.setDaemon(true);
        return t;
    });
    private final Map<Long, Integer> latestAttempt = new ConcurrentHashMap<>();

    public DocumentPipelineService(KnowledgeDocMapper docMapper, KnowledgeChunkMapper chunkMapper,
                                   EmbeddingService embeddingService, KnowledgeIndexService indexService,
                                   StructuredChunker chunker, KnowledgeEnrichService enrichService) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.embeddingService = embeddingService;
        this.indexService = indexService;
        this.chunker = chunker;
        this.enrichService = enrichService;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    public void submit(Long docId, String text, int kbChunkSize, int kbOverlap, String strategy,
                       boolean parentChild, int parentSize, int childSize) {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) {
            return;
        }
        int attempt = latestAttempt.merge(docId, 1, Integer::sum);
        markProcessing(doc, attempt);
        executor.submit(() -> process(docId, text, attempt, kbChunkSize, kbOverlap, strategy,
                parentChild, parentSize, childSize));
    }

    private void markProcessing(KnowledgeDoc doc, int attempt) {
        doc.setParseStatus(ParseStatus.PROCESSING);
        doc.setEnableStatus(ParseStatus.ENABLE_DISABLED);
        doc.setErrorMsg(null);
        doc.setStatus("PARSING");
        docMapper.updateById(doc);
    }

    private void process(Long docId, String text, int attempt, int kbChunkSize, int kbOverlap, String strategy,
                         boolean parentChild, int parentSize, int childSize) {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null || attemptSuperseded(docId, attempt)) {
            return;
        }
        if (!ParseStatus.PROCESSING.equals(doc.getParseStatus())) {
            return;
        }
        try {
            String normalized = normalizeLineEndings(text);
            indexService.saveTextOnly(docId, normalized);

            List<Chunk> chunks = doChunk(normalized, kbChunkSize, kbOverlap, strategy, parentChild, parentSize, childSize);
            if (chunks.isEmpty()) {
                throw new IllegalStateException("切片结果为空");
            }

            chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>().eq(KnowledgeChunk::getDocId, docId));
            embedAndStore(docId, chunks, attempt);

            doc = docMapper.selectById(docId);
            if (doc == null || attemptSuperseded(docId, attempt)) {
                return;
            }
            doc.setChunkCount(chunks.size());
            doc.setCharCount((long) normalized.length());

            int subtasks = 0;
            if (shouldEnrich(doc)) {
                subtasks = 2;
                doc.setParseStatus(ParseStatus.FINALIZING);
                doc.setPendingSubtasks(subtasks);
                doc.setSummaryStatus(ParseStatus.SUMMARY_PENDING);
            } else {
                doc.setParseStatus(ParseStatus.COMPLETED);
                doc.setPendingSubtasks(0);
                doc.setSummaryStatus(ParseStatus.SUMMARY_NONE);
                doc.setEnableStatus(ParseStatus.ENABLE_ENABLED);
                doc.setStatus("READY");
                doc.setProcessedAt(LocalDateTime.now());
            }
            doc.setErrorMsg(null);
            docMapper.updateById(doc);

            if (subtasks > 0) {
                runPostProcess(docId, attempt, normalized, subtasks);
            }
        } catch (Exception e) {
            KnowledgeDoc failed = docMapper.selectById(docId);
            if (failed != null && !attemptSuperseded(docId, attempt)) {
                failed.setParseStatus(ParseStatus.FAILED);
                failed.setStatus("FAILED");
                failed.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                failed.setProcessedAt(LocalDateTime.now());
                docMapper.updateById(failed);
            }
        }
    }

    private List<Chunk> doChunk(String text, int kbChunkSize, int kbOverlap, String strategy,
                                boolean parentChild, int parentSize, int childSize) {
        if (parentChild) {
            return chunker.splitParentChild(text, parentSize, childSize, strategy);
        }
        SplitterConfig cfg = SplitterConfig.defaults();
        cfg.setChunkSize(kbChunkSize > 0 ? kbChunkSize : RagSettings.chunkSize());
        cfg.setChunkOverlap(kbOverlap >= 0 ? kbOverlap : RagSettings.chunkOverlap());
        cfg.setStrategy(strategy == null || strategy.isBlank() ? RagSettings.strategy() : strategy);
        String lang = Tokens.detectLanguage(text.length() > 4096 ? text.substring(0, 4096) : text);
        cfg.setLanguages(List.of(lang));
        return StructuredChunker.split(text, cfg);
    }

    private void embedAndStore(Long docId, List<Chunk> chunks, int attempt) throws Exception {
        int batch = RagConstants.INDEX_WINDOW_SIZE;
        for (int start = 0; start < chunks.size(); start += batch) {
            if (attemptSuperseded(docId, attempt)) {
                return;
            }
            int end = Math.min(start + batch, chunks.size());
            List<Chunk> window = chunks.subList(start, end);
            List<String> texts = new ArrayList<>();
            for (Chunk c : window) {
                texts.add(c.embeddingContent());
            }
            List<float[]> vectors;
            try {
                vectors = embeddingService.embed(texts);
            } catch (Exception e) {
                vectors = new ArrayList<>();
                for (int i = 0; i < texts.size(); i++) {
                    vectors.add(new float[0]);
                }
            }
            for (int j = 0; j < window.size(); j++) {
                Chunk c = window.get(j);
                KnowledgeChunk kc = new KnowledgeChunk();
                kc.setDocId(docId);
                kc.setChunkIndex(c.getSeq() > 0 ? c.getSeq() : start + j);
                kc.setContent(c.getContent());
                kc.setSourceContent(c.getContent());
                kc.setContextHeader(c.getContextHeader());
                kc.setChunkType("text");
                kc.setParentChunkId(c.getParentChunkId() == null || c.getParentChunkId().isEmpty() ? null : c.getParentChunkId());
                kc.setStartAt(c.getStart());
                kc.setEndAt(c.getEnd());
                kc.setCharCount(c.getContent().length());
                kc.setRevision(0);
                kc.setIndexStatus("ready");
                kc.setIsEnabled(true);
                kc.setFlags(1);
                kc.setContentHash(contentHash(c.getContent()));
                kc.setEmbedding(toJson(j < vectors.size() ? vectors.get(j) : new float[0]));
                chunkMapper.insert(kc);
            }
        }
    }

    private static final boolean ENRICH_ENABLED = Boolean.getBoolean("kb.enrich.enabled");

    private boolean shouldEnrich(KnowledgeDoc doc) {
        return ENRICH_ENABLED;
    }

    private void runPostProcess(Long docId, int attempt, String text, int expectedSubtasks) {
        executor.submit(() -> {
            if (attemptSuperseded(docId, attempt)) {
                return;
            }
            KnowledgeDoc d = docMapper.selectById(docId);
            if (d != null) {
                d.setSummaryStatus(ParseStatus.SUMMARY_PROCESSING);
                docMapper.updateById(d);
            }
            try {
                enrichService.enrich(docId, text);
                KnowledgeDoc ok = docMapper.selectById(docId);
                if (ok != null && !attemptSuperseded(docId, attempt)) {
                    ok.setSummaryStatus(ParseStatus.SUMMARY_COMPLETED);
                    docMapper.updateById(ok);
                }
            } catch (Exception e) {
                KnowledgeDoc bad = docMapper.selectById(docId);
                if (bad != null && !attemptSuperseded(docId, attempt)) {
                    bad.setSummaryStatus(ParseStatus.SUMMARY_FAILED);
                    docMapper.updateById(bad);
                }
            }
            for (int i = 0; i < expectedSubtasks; i++) {
                finalizeSubtask(docId, attempt);
            }
        });
    }

    public void finalizeSubtask(Long docId, int attempt) {
        if (attemptSuperseded(docId, attempt)) {
            return;
        }
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null || !ParseStatus.FINALIZING.equals(doc.getParseStatus())) {
            return;
        }
        int count = doc.getPendingSubtasks() == null ? 0 : doc.getPendingSubtasks();
        if (count > 0) {
            doc.setPendingSubtasks(count - 1);
        }
        if (doc.getPendingSubtasks() == 0) {
            doc.setParseStatus(ParseStatus.COMPLETED);
            doc.setEnableStatus(ParseStatus.ENABLE_ENABLED);
            doc.setStatus("READY");
            doc.setErrorMsg(null);
            doc.setProcessedAt(LocalDateTime.now());
        }
        docMapper.updateById(doc);
    }

    public void reparse(Long docId, String text) {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) {
            return;
        }
        submit(docId, text, RagSettings.chunkSize(), RagSettings.chunkOverlap(),
                RagSettings.strategy(), false, RagSettings.parentChunkSize(),
                RagSettings.childChunkSize());
    }

    public void reembed(Long docId) {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null || !ParseStatus.COMPLETED.equals(doc.getParseStatus())) {
            return;
        }
        executor.submit(() -> {
            List<KnowledgeChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeChunk>()
                    .eq(KnowledgeChunk::getDocId, docId).eq(KnowledgeChunk::getDeleted, 0));
            int window = RagConstants.REEMBED_WINDOW;
            for (int s = 0; s < chunks.size(); s += window) {
                int e = Math.min(s + window, chunks.size());
                List<KnowledgeChunk> batch = chunks.subList(s, e);
                List<String> texts = new ArrayList<>();
                for (KnowledgeChunk c : batch) {
                    String passage = c.getContent();
                    if (c.getContextHeader() != null && !c.getContextHeader().isEmpty()) {
                        passage = c.getContextHeader() + "\n\n" + passage;
                    }
                    texts.add(passage);
                }
                try {
                    List<float[]> vectors = embeddingService.embed(texts);
                    for (int j = 0; j < batch.size(); j++) {
                        batch.get(j).setEmbedding(toJson(vectors.get(j)));
                        batch.get(j).setIndexStatus("ready");
                        chunkMapper.updateById(batch.get(j));
                    }
                } catch (Exception ignored) {
                }
            }
        });
    }

    private boolean attemptSuperseded(Long docId, int attempt) {
        Integer latest = latestAttempt.get(docId);
        return latest != null && latest > attempt;
    }

    private String normalizeLineEndings(String text) {
        if (text == null) {
            return "";
        }
        if (!text.contains("\r")) {
            return text;
        }
        return text.replace("\r\n", "\n").replace("\r", "\n");
    }

    private String contentHash(String content) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String toJson(float[] vec) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(String.format(java.util.Locale.ROOT, "%.6f", vec[i]));
        }
        return sb.append(']').toString();
    }
}
