package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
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

    public KnowledgeService(KnowledgeDocMapper docMapper, KnowledgeChunkMapper chunkMapper,
                            DocumentParser parser, TextChunker chunker,
                            EmbeddingService embeddingService, KnowledgeIndexService indexService,
                            KnowledgeEnrichService enrichService, RawFileStore rawFileStore) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.parser = parser;
        this.chunker = chunker;
        this.embeddingService = embeddingService;
        this.indexService = indexService;
        this.enrichService = enrichService;
        this.rawFileStore = rawFileStore;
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
        docMapper.insert(doc);

        try {
            String rel = rawFileStore.saveDocFile(file, doc.getId());
            doc.setRawFilePath(rel);
            String text = parser.parse(file);
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException("文档内容为空或无法提取文字");
            }
            indexService.buildIndex(doc, text);
            doc.setStatus("READY");
            doc.setErrorMsg(null);
            docMapper.updateById(doc);
            enrichService.enrichAsync(doc.getId());
            return doc;
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        docMapper.updateById(doc);
        return doc;
    }

    public KnowledgeDoc reindex(Long id) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new IllegalArgumentException("文档不存在");
        doc.setStatus("PARSING");
        docMapper.updateById(doc);
        try {
            indexService.rebuildFromStored(doc);
            doc.setStatus("READY");
            doc.setErrorMsg(null);
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        docMapper.updateById(doc);
        return doc;
    }

    public KnowledgeDoc updateContent(Long id, String content) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new IllegalArgumentException("文档不存在");
        if (content == null || content.isBlank()) throw new IllegalArgumentException("内容不能为空");
        doc.setStatus("PARSING");
        docMapper.updateById(doc);
        try {
            indexService.buildIndex(doc, content);
            doc.setStatus("READY");
            doc.setErrorMsg(null);
            docMapper.updateById(doc);
            enrichService.enrichAsync(doc.getId());
            return doc;
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            docMapper.updateById(doc);
            return doc;
        }
    }

    public KnowledgeDoc reindex(Long id, boolean withEnrich) {
        KnowledgeDoc doc = reindex(id);
        if (withEnrich && "READY".equals(doc.getStatus())) enrichService.enrichAsync(id);
        return doc;
    }

    public java.util.List<com.u9.kb.knowledge.entity.KnowledgeFaq> faqs(Long id) {
        return enrichService.listFaqs(id);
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
        docMapper.insert(doc);
        try {
            indexService.buildIndex(doc, content);
            doc.setStatus("READY");
            doc.setErrorMsg(null);
            docMapper.updateById(doc);
            return doc;
        } catch (Exception e) {
            doc.setStatus("FAILED");
            doc.setErrorMsg(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            docMapper.updateById(doc);
            return doc;
        }
    }

    public List<KnowledgeDoc> list() {
        return docMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                .orderByDesc(KnowledgeDoc::getId));
    }

    public void delete(Long id) {
        docMapper.deleteById(id);
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>().eq(KnowledgeChunk::getDocId, id));
    }

    public KnowledgeDoc get(Long id) {
        return docMapper.selectById(id);
    }
}
