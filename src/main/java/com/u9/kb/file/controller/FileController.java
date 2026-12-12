package com.u9.kb.file.controller;

import com.u9.kb.common.Result;
import com.u9.kb.file.dto.FileInfo;
import com.u9.kb.file.service.FileService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping("/upload")
    public Result<FileInfo> upload(@RequestPart("file") MultipartFile file) {
        return Result.ok(fileService.upload(file));
    }

    @GetMapping
    public Result<List<FileInfo>> list() {
        return Result.ok(fileService.list());
    }

    @DeleteMapping
    public Result<Void> delete(@RequestParam String url) {
        fileService.delete(url);
        return Result.ok();
    }
}
