package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.mapper.KnowledgeFaqMapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class KnowledgeEnrichService {

    private final KnowledgeDocMapper docMapper;
    private final KnowledgeFaqMapper faqMapper;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final KnowledgeIndexService indexService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "kb-enrich");
        t.setDaemon(true);
        return t;
    });

    public KnowledgeEnrichService(KnowledgeDocMapper docMapper, KnowledgeFaqMapper faqMapper,
                                  LlmClient llmClient, ObjectMapper objectMapper,
                                  KnowledgeIndexService indexService) {
        this.docMapper = docMapper;
        this.faqMapper = faqMapper;
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
        this.indexService = indexService;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    public void enrichAsync(Long docId) {
        executor.execute(() -> {
            try {
                enrich(docId);
            } catch (Exception ignored) {
            }
        });
    }

    public void enrich(Long docId) throws Exception {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) return;
        enrich(docId, readText(doc));
    }

    public void enrich(Long docId, String text) throws Exception {
        KnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null || text == null || text.isBlank()) return;
        String sample = text.length() > 6000 ? text.substring(0, 6000) : text;

        faqMapper.delete(new LambdaQueryWrapper<KnowledgeFaq>().eq(KnowledgeFaq::getDocId, docId));

        String prompt = "请根据下面的文档内容，完成两个任务：\n"
                + "1. 用一段话（150字以内）总结文档核心内容，作为摘要。\n"
                + "2. 生成3到5组最可能被问到的问答对，答案必须严格来自文档原文，不要编造。\n"
                + "严格按如下 JSON 格式输出，不要输出任何其他文字、不要加代码块标记：\n"
                + "{\"summary\":\"摘要文本\",\"faqs\":[{\"question\":\"问题\",\"answer\":\"答案\"}]}\n\n"
                + "文档内容：\n" + sample;

        String output = llmClient.generate("你是企业知识库的文档分析助手，只依据给定文档作答，输出合法 JSON。", prompt);
        JsonNode root = objectMapper.readTree(extractJson(output));
        JsonNode summaryNode = root.get("summary");
        if (summaryNode != null && !summaryNode.isNull()) doc.setSummary(summaryNode.asText());
        docMapper.updateById(doc);

        JsonNode faqs = root.get("faqs");
        if (faqs != null && faqs.isArray()) {
            for (JsonNode item : faqs) {
                JsonNode q = item.get("question");
                JsonNode a = item.get("answer");
                if (q == null || a == null) continue;
                String question = q.asText().trim();
                String answer = a.asText().trim();
                if (question.isEmpty() || answer.isEmpty()) continue;
                KnowledgeFaq faq = new KnowledgeFaq();
                faq.setDocId(docId);
                faq.setQuestion(question.length() > 500 ? question.substring(0, 500) : question);
                faq.setAnswer(answer);
                faq.setSource("AUTO");
                faq.setEnabled(1);
                faqMapper.insert(faq);
            }
        }
    }

    public List<KnowledgeFaq> listFaqs(Long docId) {
        return faqMapper.selectList(new LambdaQueryWrapper<KnowledgeFaq>()
                .eq(KnowledgeFaq::getDocId, docId)
                .eq(KnowledgeFaq::getDeleted, 0)
                .orderByAsc(KnowledgeFaq::getId));
    }

    private String readText(KnowledgeDoc doc) {
        String path = doc.getFilePath();
        if (path != null && !path.isBlank()) {
            Path p = Paths.get(path);
            if (!p.isAbsolute()) p = Paths.get("./upload").resolve(path).normalize();
            if (Files.exists(p)) {
                try {
                    return Files.readString(p, StandardCharsets.UTF_8);
                } catch (Exception ignored) {
                }
            }
        }
        return indexService.readTextByDocId(doc.getId());
    }

    private String extractJson(String s) {
        if (s == null) return "{}";
        String t = s.trim();
        int start = t.indexOf('{');
        int end = t.lastIndexOf('}');
        if (start >= 0 && end > start) return t.substring(start, end + 1);
        return "{}";
    }
}
