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

    public KnowledgeService(KnowledgeDocMapper docMapper, KnowledgeChunkMapper chunkMapper,
                            DocumentParser parser, TextChunker chunker,
                            EmbeddingService embeddingService, KnowledgeIndexService indexService) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.parser = parser;
        this.chunker = chunker;
        this.embeddingService = embeddingService;
        this.indexService = indexService;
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
            String text = parser.parse(file);
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException("文档内容为空或无法提取文字");
            }
            indexService.buildIndex(doc, text);
            doc.setStatus("READY");
            doc.setErrorMsg(null);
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
