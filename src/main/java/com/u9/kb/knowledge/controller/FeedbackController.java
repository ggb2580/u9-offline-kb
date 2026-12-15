package com.u9.kb.knowledge.controller;

import com.u9.kb.common.Result;
import com.u9.kb.knowledge.entity.AiFeedback;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.service.FeedbackService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public Result<AiFeedback> submit(@RequestBody AiFeedback feedback) {
        return Result.ok(feedbackService.submit(feedback));
    }

    @GetMapping("/list")
    public Result<List<AiFeedback>> list(@RequestParam(required = false) String status) {
        return Result.ok(feedbackService.list(status));
    }

    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id) {
        feedbackService.reject(id);
        return Result.ok();
    }

    @PostMapping("/{id}/approve-doc")
    public Result<KnowledgeDoc> approveDoc(@PathVariable Long id) {
        return Result.ok(feedbackService.approveAsDoc(id));
    }

    @PostMapping("/{id}/approve-faq")
    public Result<KnowledgeFaq> approveFaq(@PathVariable Long id) {
        return Result.ok(feedbackService.approveAsFaq(id));
    }
}
