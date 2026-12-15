package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import tools.jackson.databind.ObjectMapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeChunkMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Service
public class KnowledgeIndexService {

    private static final int EMBED_BATCH = 16;

    private final KnowledgeChunkMapper chunkMapper;
    private final TextChunker chunker;
    private final EmbeddingService embeddingService;
    private final ObjectMapper objectMapper;

    @Value("${upload.dir:./upload}")
    private String uploadDir;

    public KnowledgeIndexService(KnowledgeChunkMapper chunkMapper, TextChunker chunker,
                                 EmbeddingService embeddingService, ObjectMapper objectMapper) {
        this.chunkMapper = chunkMapper;
        this.chunker = chunker;
        this.embeddingService = embeddingService;
        this.objectMapper = objectMapper;
    }

    public void buildIndex(KnowledgeDoc doc, String text) throws Exception {
        String textPath = saveText(doc.getId(), text);
        doc.setFilePath(textPath);
        doIndex(doc, text);
    }

    public String readStoredText(KnowledgeDoc doc) {
        String path = doc.getFilePath();
        if (path == null || path.isBlank()) throw new IllegalStateException("该文档没有可读取的原文缓存");
        Path p = Paths.get(path);
        if (!p.isAbsolute()) p = Paths.get(uploadDir).resolve(path).normalize();
        if (!Files.exists(p)) throw new IllegalStateException("原文缓存文件不存在：" + p);
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("读取原文失败：" + e.getMessage());
        }
    }

    public void saveTextOnly(Long docId, String text) throws Exception {
        saveText(docId, text);
    }

    public String readTextByDocId(Long docId) {
        if (docId == null) return null;
        Path dir = Paths.get(uploadDir, "kbtext").toAbsolutePath().normalize();
        Path file = dir.resolve("doc_" + docId + ".txt");
        if (!Files.exists(file)) return null;
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public void rebuildFromStored(KnowledgeDoc doc) throws Exception {
        String path = doc.getFilePath();
        if (path == null || path.isBlank()) throw new IllegalStateException("该文档没有可重建的原文缓存");
        Path p = Paths.get(path);
        if (!p.isAbsolute()) p = Paths.get(uploadDir).resolve(path).normalize();
        if (!Files.exists(p)) throw new IllegalStateException("原文缓存文件不存在：" + p);
        String text = Files.readString(p, StandardCharsets.UTF_8);
        doIndex(doc, text);
    }

    private void doIndex(KnowledgeDoc doc, String text) throws Exception {
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>().eq(KnowledgeChunk::getDocId, doc.getId()));

        List<String> pieces = chunker.split(text);
        List<List<float[]>> batches = embedInBatches(pieces);

        int idx = 0;
        for (int b = 0; b < batches.size(); b++) {
            List<float[]> vecs = batches.get(b);
            for (int j = 0; j < vecs.size(); j++) {
                int i = b * EMBED_BATCH + j;
                if (i >= pieces.size()) break;
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setDocId(doc.getId());
                chunk.setChunkIndex(idx++);
                chunk.setContent(pieces.get(i));
                chunk.setCharCount(pieces.get(i).length());
                chunk.setEmbedding(toJson(vecs.get(j)));
                chunk.setRevision(1);
                chunkMapper.insert(chunk);
            }
        }

        doc.setChunkCount(idx);
        doc.setCharCount((long) text.length());
    }

    private List<List<float[]>> embedInBatches(List<String> pieces) throws Exception {
        List<List<float[]>> all = new ArrayList<>();
        for (int start = 0; start < pieces.size(); start += EMBED_BATCH) {
            int end = Math.min(start + EMBED_BATCH, pieces.size());
            all.add(embeddingService.embed(pieces.subList(start, end)));
        }
        return all;
    }

    private String toJson(float[] vec) throws Exception {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(java.util.Locale.ROOT, "%.6f", vec[i]));
        }
        return sb.append(']').toString();
    }

    private String saveText(Long docId, String text) throws Exception {
        Path dir = Paths.get(uploadDir, "kbtext").toAbsolutePath().normalize();
        Files.createDirectories(dir);
        String name = "doc_" + docId + ".txt";
        Path file = dir.resolve(name);
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file.toString();
    }
}
