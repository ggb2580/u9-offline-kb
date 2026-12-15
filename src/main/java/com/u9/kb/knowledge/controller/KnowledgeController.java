package com.u9.kb.knowledge.controller;

import com.u9.kb.common.Result;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.service.KnowledgeService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @PostMapping("/upload")
    public Result<KnowledgeDoc> upload(@RequestPart("file") MultipartFile file) {
        return Result.ok(knowledgeService.upload(file));
    }

    @GetMapping
    public Result<List<KnowledgeDoc>> list() {
        return Result.ok(knowledgeService.list());
    }

    @GetMapping("/{id}")
    public Result<KnowledgeDoc> get(@PathVariable Long id) {
        return Result.ok(knowledgeService.get(id));
    }

    @PostMapping("/{id}/reindex")
    public Result<KnowledgeDoc> reindex(@PathVariable Long id) {
        return Result.ok(knowledgeService.reindex(id));
    }

    @DeleteMapping
    public Result<Void> delete(@RequestParam Long id) {
        knowledgeService.delete(id);
        return Result.ok();
    }
}
