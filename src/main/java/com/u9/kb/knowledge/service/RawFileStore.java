package com.u9.kb.knowledge.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

@Component
public class RawFileStore {

    @Value("${upload.dir:./upload}")
    private String uploadDir;

    public String saveDocFile(MultipartFile file, Long docId) throws Exception {
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = extOf(original);
        String name = "doc_" + docId + (ext.isEmpty() ? "" : "." + ext);
        return saveTo(file, Paths.get("kbraw"), name);
    }

    public String saveChatFile(MultipartFile file, Long docId, String sessionId) throws Exception {
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = extOf(original);
        String safeSession = sessionId == null || sessionId.isBlank() ? "default" : sessionId.replaceAll("[^A-Za-z0-9_-]", "_");
        String name = "doc_" + docId + (ext.isEmpty() ? "" : "." + ext);
        return saveTo(file, Paths.get("chat", safeSession), name);
    }

    private String saveTo(MultipartFile file, Path subDir, String name) throws Exception {
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(subDir);
        Files.createDirectories(dir);
        Path target = dir.resolve(name);
        file.transferTo(target);
        return subDir.toString().replace("\\", "/") + "/" + name;
    }

    public Path resolve(String relative) {
        if (relative == null || relative.isBlank()) return null;
        Path p = Paths.get(relative);
        if (!p.isAbsolute()) p = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(p);
        return p.normalize();
    }

    public String url(String relative) {
        return relative == null || relative.isBlank() ? null : "/upload/" + relative.replace("\\", "/");
    }

    private String extOf(String name) {
        int i = name.lastIndexOf('.');
        if (i < 0 || i == name.length() - 1) return "";
        return name.substring(i + 1).toLowerCase(Locale.ROOT);
    }
}
