package com.u9.kb.knowledge.controller;

import com.u9.kb.common.Result;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.service.KnowledgeService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;
    private final com.u9.kb.knowledge.service.RetrievalService retrievalService;

    public KnowledgeController(KnowledgeService knowledgeService,
                               com.u9.kb.knowledge.service.RetrievalService retrievalService) {
        this.knowledgeService = knowledgeService;
        this.retrievalService = retrievalService;
    }

    @PostMapping("/upload")
    public Result<KnowledgeDoc> upload(@RequestPart("file") MultipartFile file) {
        return Result.ok(knowledgeService.upload(file));
    }

    @GetMapping
    public Result<List<KnowledgeDoc>> list(@RequestParam(required = false) String tenantId,
                                           @RequestParam(required = false) Long kbId) {
        return Result.ok(knowledgeService.list(tenantId, kbId));
    }

    @PutMapping("/{id}/tenant")
    public Result<Void> setTenant(@PathVariable Long id, @RequestBody(required = false) java.util.Map<String, String> body) {
        knowledgeService.setTenant(id, body == null ? null : body.get("tenantId"));
        return Result.ok();
    }

    @GetMapping("/{id}")
    public Result<KnowledgeDoc> get(@PathVariable Long id) {
        return Result.ok(knowledgeService.get(id));
    }

    @GetMapping("/search")
    public Result<java.util.List<com.u9.kb.knowledge.service.RetrievalService.Hit>> search(
            @RequestParam String q, @RequestParam(required = false) String sessionId) {
        return Result.ok(retrievalService.search(q, sessionId));
    }

    @GetMapping("/{id}/content")
    public Result<String> content(@PathVariable Long id) {
        return Result.ok(knowledgeService.readContent(id));
    }

    @PutMapping("/{id}/content")
    public Result<KnowledgeDoc> updateContent(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.ok(knowledgeService.updateContent(id, body.get("content")));
    }

    @GetMapping("/{id}/faqs")
    public Result<List<KnowledgeFaq>> faqs(@PathVariable Long id) {
        return Result.ok(knowledgeService.faqs(id));
    }

    @GetMapping("/{id}/chunks")
    public Result<List<com.u9.kb.knowledge.entity.KnowledgeChunk>> chunks(@PathVariable Long id) {
        return Result.ok(knowledgeService.chunks(id));
    }

    @PostMapping("/{id}/faqs")
    public Result<KnowledgeFaq> saveFaq(@PathVariable Long id, @RequestBody KnowledgeFaq faq) {
        return Result.ok(knowledgeService.saveFaq(id, faq));
    }

    @DeleteMapping("/faqs/{faqId}")
    public Result<Void> deleteFaq(@PathVariable Long faqId) {
        knowledgeService.deleteFaq(faqId);
        return Result.ok();
    }

    @PostMapping("/{id}/enrich")
    public Result<Void> enrich(@PathVariable Long id) {
        knowledgeService.enrich(id);
        return Result.ok();
    }

    @PostMapping("/{id}/reindex")
    public Result<KnowledgeDoc> reindex(@PathVariable Long id) {
        return Result.ok(knowledgeService.reindex(id, true));
    }

    @PostMapping("/{id}/reembed")
    public Result<KnowledgeDoc> reembed(@PathVariable Long id) {
        return Result.ok(knowledgeService.reembed(id));
    }

    @DeleteMapping
    public Result<Void> delete(@RequestParam Long id) {
        knowledgeService.delete(id);
        return Result.ok();
    }
}
