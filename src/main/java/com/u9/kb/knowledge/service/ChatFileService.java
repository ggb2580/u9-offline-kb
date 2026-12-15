package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ChatFileService {

    private final KnowledgeDocMapper docMapper;
    private final com.u9.kb.knowledge.mapper.KnowledgeChunkMapper chunkMapper;
    private final DocumentParser parser;
    private final KnowledgeIndexService indexService;
    private final RawFileStore rawFileStore;

    public ChatFileService(KnowledgeDocMapper docMapper, com.u9.kb.knowledge.mapper.KnowledgeChunkMapper chunkMapper,
                           DocumentParser parser, KnowledgeIndexService indexService, RawFileStore rawFileStore) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.parser = parser;
        this.indexService = indexService;
        this.rawFileStore = rawFileStore;
    }

    public List<KnowledgeDoc> upload(List<MultipartFile> files, String sessionId) {
        List<KnowledgeDoc> results = new ArrayList<>();
        for (MultipartFile file : files) {
            results.add(uploadOne(file, sessionId));
        }
        return results;
    }

    private KnowledgeDoc uploadOne(MultipartFile file, String sessionId) {
        String original = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : "";
        String title = original.contains(".") ? original.substring(0, original.lastIndexOf('.')) : original;

        KnowledgeDoc doc = new KnowledgeDoc();
        doc.setTitle(title);
        doc.setFileName(original);
        doc.setFileType(ext.replace(".", "").toLowerCase(Locale.ROOT));
        doc.setSourceType("CHAT");
        doc.setSessionId(sessionId);
        doc.setStatus("PARSING");
        docMapper.insert(doc);

        try {
            String rel = rawFileStore.saveChatFile(file, doc.getId(), sessionId);
            doc.setRawFilePath(rel);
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

    public List<KnowledgeDoc> listBySession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return List.of();
        return docMapper.selectList(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getSessionId, sessionId)
                .eq(KnowledgeDoc::getDeleted, 0)
                .orderByDesc(KnowledgeDoc::getId));
    }

    public void delete(Long id, String sessionId) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) return;
        if (sessionId != null && !sessionId.isBlank() && !sessionId.equals(doc.getSessionId())) return;
        docMapper.deleteById(id);
        chunkMapper.delete(new LambdaQueryWrapper<com.u9.kb.knowledge.entity.KnowledgeChunk>()
                .eq(com.u9.kb.knowledge.entity.KnowledgeChunk::getDocId, id));
    }
}
