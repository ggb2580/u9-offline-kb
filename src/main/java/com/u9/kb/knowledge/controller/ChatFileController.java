package com.u9.kb.knowledge.controller;

import com.u9.kb.common.Result;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.service.ChatFileService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/chat/files")
public class ChatFileController {

    private final ChatFileService chatFileService;

    public ChatFileController(ChatFileService chatFileService) {
        this.chatFileService = chatFileService;
    }

    @PostMapping("/upload")
    public Result<List<KnowledgeDoc>> upload(@RequestPart("files") List<MultipartFile> files,
                                             @RequestParam("sessionId") String sessionId) {
        return Result.ok(chatFileService.upload(files, sessionId));
    }

    @GetMapping
    public Result<List<KnowledgeDoc>> list(@RequestParam("sessionId") String sessionId) {
        return Result.ok(chatFileService.listBySession(sessionId));
    }

    @DeleteMapping
    public Result<Void> delete(@RequestParam Long id, @RequestParam("sessionId") String sessionId) {
        chatFileService.delete(id, sessionId);
        return Result.ok();
    }
}
