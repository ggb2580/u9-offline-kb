package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeBase;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.mapper.KnowledgeBaseMapper;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.mapper.KnowledgeFaqMapper;
import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.RagSettings;
import com.u9.kb.rag.status.DocumentPipelineService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class KnowledgeService {

    private final KnowledgeDocMapper docMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final DocumentParser parser;
    private final TextChunker chunker;
    private final EmbeddingService embeddingService;
    private final KnowledgeIndexService indexService;
    private final KnowledgeEnrichService enrichService;
    private final RawFileStore rawFileStore;
    private final DocumentPipelineService pipelineService;
    private final KnowledgeBaseMapper kbMapper;
    private final KnowledgeFaqMapper faqMapper;

    public KnowledgeService(KnowledgeDocMapper docMapper, KnowledgeChunkMapper chunkMapper,
                            DocumentParser parser, TextChunker chunker,
                            EmbeddingService embeddingService, KnowledgeIndexService indexService,
                            KnowledgeEnrichService enrichService, RawFileStore rawFileStore,
                            DocumentPipelineService pipelineService, KnowledgeBaseMapper kbMapper,
                            KnowledgeFaqMapper faqMapper) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.parser = parser;
        this.chunker = chunker;
        this.embeddingService = embeddingService;
        this.indexService = indexService;
        this.enrichService = enrichService;
        this.rawFileStore = rawFileStore;
        this.pipelineService = pipelineService;
        this.kbMapper = kbMapper;
        this.faqMapper = faqMapper;
    }

    public KnowledgeDoc upload(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : "";
        String title = original.contains(".") ? original.substring(0, original.lastIndexOf('.')) : original;

        KnowledgeDoc doc = new KnowledgeDoc();
        doc.setTitle(title);
        doc.setFileName(original);
        doc.setFileType(ext.replace(".", "").toLowerCase());
        doc.setSourceType("UPLOAD");
        doc.setStatus("PARSING");
        doc.setParseStatus(com.u9.kb.rag.status.ParseStatus.PENDING);
        doc.setEnableStatus(com.u9.kb.rag.status.ParseStatus.ENABLE_DISABLED);
        doc.setKbId(defaultKbId());
        docMapper.insert(doc);

        try {
            String rel = rawFileStore.saveDocFile(file, doc.getId());
            doc.setRawFilePath(rel);
            String text = parser.parse(file);
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException("文档内容为空或无法提取文字");
            }
            KnowledgeBase kb = loadKb(doc.getKbId());
            pipelineService.submit(doc.getId(), text,
                    kb.getChunkSize(), kb.getChunkOverlap(), kb.getStrategy(),
                    Boolean.TRUE.equals(kb.getEnableParentChild()),
                    kb.getParentChunkSize(), kb.getChildChunkSize());
            return doc;
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setParseStatus(com.u9.kb.rag.status.ParseStatus.FAILED);
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            docMapper.updateById(doc);
            return doc;
        }
    }

    private Long defaultKbId() {
        List<KnowledgeBase> kbs = kbMapper.selectList(new LambdaQueryWrapper<KnowledgeBase>()
                .eq(KnowledgeBase::getDeleted, 0).orderByAsc(KnowledgeBase::getId));
        return kbs.isEmpty() ? null : kbs.get(0).getId();
    }

    private KnowledgeBase loadKb(Long kbId) {
        KnowledgeBase kb = kbId == null ? null : kbMapper.selectById(kbId);
        if (kb == null) {
            kb = new KnowledgeBase();
            kb.setChunkSize(RagSettings.chunkSize());
            kb.setChunkOverlap(RagSettings.chunkOverlap());
            kb.setStrategy(RagSettings.strategy());
            kb.setEnableParentChild(false);
            kb.setParentChunkSize(RagSettings.parentChunkSize());
            kb.setChildChunkSize(RagSettings.childChunkSize());
        }
        return kb;
    }

    public KnowledgeDoc reindex(Long id) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new IllegalArgumentException("文档不存在");
        try {
            String text = indexService.readTextByDocId(id);
            if (text == null || text.isBlank()) throw new IllegalArgumentException("该文档没有可读取的原文缓存");
            KnowledgeBase kb = loadKb(doc.getKbId());
            pipelineService.submit(id, text,
                    kb.getChunkSize(), kb.getChunkOverlap(), kb.getStrategy(),
                    Boolean.TRUE.equals(kb.getEnableParentChild()),
                    kb.getParentChunkSize(), kb.getChildChunkSize());
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            docMapper.updateById(doc);
        }
        return doc;
    }

    public KnowledgeDoc reembed(Long id) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new IllegalArgumentException("文档不存在");
        pipelineService.reembed(id);
        return doc;
    }

    public KnowledgeDoc updateContent(Long id, String content) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new IllegalArgumentException("文档不存在");
        if (content == null || content.isBlank()) throw new IllegalArgumentException("内容不能为空");
        try {
            KnowledgeBase kb = loadKb(doc.getKbId());
            pipelineService.submit(id, content,
                    kb.getChunkSize(), kb.getChunkOverlap(), kb.getStrategy(),
                    Boolean.TRUE.equals(kb.getEnableParentChild()),
                    kb.getParentChunkSize(), kb.getChildChunkSize());
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            docMapper.updateById(doc);
        }
        return doc;
    }

    public KnowledgeDoc reindex(Long id, boolean withEnrich) {
        return reindex(id);
    }

    public java.util.List<com.u9.kb.knowledge.entity.KnowledgeFaq> faqs(Long id) {
        return enrichService.listFaqs(id);
    }

    public List<KnowledgeChunk> chunks(Long id) {
        List<KnowledgeChunk> list = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getDocId, id)
                .eq(KnowledgeChunk::getDeleted, 0)
                .orderByAsc(KnowledgeChunk::getChunkIndex));
        for (KnowledgeChunk c : list) {
            c.setEmbedding(null);
            c.setSourceContent(null);
        }
        return list;
    }

    public KnowledgeFaq saveFaq(Long docId, KnowledgeFaq faq) {
        if (faq.getId() == null) {
            faq.setDocId(docId);
            faq.setSource("manual");
            if (faq.getEnabled() == null) faq.setEnabled(1);
            faqMapper.insert(faq);
        } else {
            faq.setDocId(docId);
            faqMapper.updateById(faq);
        }
        return faq;
    }

    public void deleteFaq(Long faqId) {
        faqMapper.deleteById(faqId);
    }

    public void enrich(Long id) {
        enrichService.enrichAsync(id);
    }

    public String readContent(Long id) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new IllegalArgumentException("文档不存在");
        return indexService.readStoredText(doc);
    }

    public KnowledgeDoc createTextDoc(String title, String content) {
        KnowledgeDoc doc = new KnowledgeDoc();
        doc.setTitle(title);
        doc.setFileName(title + ".txt");
        doc.setFileType("txt");
        doc.setSourceType("FEEDBACK");
        doc.setStatus("PARSING");
        doc.setParseStatus(com.u9.kb.rag.status.ParseStatus.PENDING);
        doc.setKbId(defaultKbId());
        docMapper.insert(doc);
        try {
            KnowledgeBase kb = loadKb(doc.getKbId());
            pipelineService.submit(doc.getId(), content,
                    kb.getChunkSize(), kb.getChunkOverlap(), kb.getStrategy(),
                    Boolean.TRUE.equals(kb.getEnableParentChild()),
                    kb.getParentChunkSize(), kb.getChildChunkSize());
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setParseStatus(com.u9.kb.rag.status.ParseStatus.FAILED);
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            docMapper.updateById(doc);
        }
        return doc;
    }

    public List<KnowledgeDoc> list() {
        return list(null, null);
    }

    public List<KnowledgeDoc> list(String tenantId, Long kbId) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgeDoc> q =
                new LambdaQueryWrapper<KnowledgeDoc>();
        if (tenantId != null && !tenantId.isBlank()) {
            q.eq(KnowledgeDoc::getTenantId, tenantId);
        }
        if (kbId != null) {
            q.eq(KnowledgeDoc::getKbId, kbId);
        }
        q.orderByDesc(KnowledgeDoc::getId);
        return docMapper.selectList(q);
    }

    public void setTenant(Long docId, String tenantId) {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) return;
        doc.setTenantId(tenantId == null || tenantId.isBlank() ? null : tenantId.trim());
        docMapper.updateById(doc);
    }

    public void delete(Long id) {
        docMapper.deleteById(id);
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>().eq(KnowledgeChunk::getDocId, id));
        faqMapper.delete(new LambdaQueryWrapper<KnowledgeFaq>().eq(KnowledgeFaq::getDocId, id));
    }

    public KnowledgeDoc get(Long id) {
        return docMapper.selectById(id);
    }
}
