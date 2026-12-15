package com.u9.kb.knowledge.controller;

import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.service.RawFileStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;

@RestController
@RequestMapping("/api/files/preview")
public class FilePreviewController {

    private final KnowledgeDocMapper docMapper;
    private final RawFileStore rawFileStore;

    public FilePreviewController(KnowledgeDocMapper docMapper, RawFileStore rawFileStore) {
        this.docMapper = docMapper;
        this.rawFileStore = rawFileStore;
    }

    @GetMapping("/doc/{id}")
    public ResponseEntity<?> preview(@PathVariable Long id,
                                     @RequestParam(value = "download", defaultValue = "false") boolean download) throws Exception {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null || doc.getRawFilePath() == null || doc.getRawFilePath().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        Path path = rawFileStore.resolve(doc.getRawFilePath());
        if (path == null || !java.nio.file.Files.exists(path)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new UrlResource(path.toUri());
        String type = doc.getFileType() == null ? "" : doc.getFileType().toLowerCase();
        MediaType mediaType = mediaType(type);
        String name = doc.getFileName() == null ? "file." + type : doc.getFileName();
        String disposition = (download ? "attachment" : "inline") + "; filename*=UTF-8''" + encode(name);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(resource);
    }

    private MediaType mediaType(String ext) {
        return switch (ext) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "txt", "md", "markdown", "csv" -> MediaType.parseMediaType("text/plain;charset=UTF-8");
            case "html", "htm" -> MediaType.TEXT_HTML;
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    private String encode(String s) {
        return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
    }
}
