package com.u9.kb.knowledge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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

    private static final String CSP = "sandbox; default-src 'none'; style-src 'unsafe-inline'; img-src data: https: http:; font-src data:;";

    private final KnowledgeDocMapper docMapper;
    private final RawFileStore rawFileStore;
    private final com.u9.kb.knowledge.service.KnowledgeIndexService indexService;

    public FilePreviewController(KnowledgeDocMapper docMapper, RawFileStore rawFileStore,
                                 com.u9.kb.knowledge.service.KnowledgeIndexService indexService) {
        this.docMapper = docMapper;
        this.rawFileStore = rawFileStore;
        this.indexService = indexService;
    }

    private KnowledgeDoc visibleDoc(Long id, String sessionId) {
        if (id == null) return null;
        KnowledgeDoc doc = docMapper.selectOne(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getId, id)
                .eq(KnowledgeDoc::getDeleted, 0)
                .eq(KnowledgeDoc::getStatus, "READY")
                .eq(KnowledgeDoc::getEnableStatus, "enabled")
                .last("limit 1"));
        if (doc == null) return null;
        String docSession = doc.getSessionId();
        if (docSession != null && !docSession.isBlank()) {
            if (sessionId == null || !docSession.equals(sessionId)) return null;
        }
        return doc;
    }

    @GetMapping("/doc/{id}/text")
    public ResponseEntity<?> text(@PathVariable Long id,
                                  @RequestParam(value = "sessionId", required = false) String sessionId) {
        KnowledgeDoc doc = visibleDoc(id, sessionId);
        if (doc == null) return ResponseEntity.notFound().build();
        try {
            String text = indexService.readTextByDocId(doc.getId());
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
                    .body(text == null ? "" : text);
        } catch (Exception e) {
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
                    .body("");
        }
    }

    @GetMapping("/doc/{id}/render")
    public ResponseEntity<?> render(@PathVariable Long id,
                                    @RequestParam(value = "sessionId", required = false) String sessionId) {
        KnowledgeDoc doc = visibleDoc(id, sessionId);
        if (doc == null) return ResponseEntity.notFound().build();
        Path dir = java.nio.file.Paths.get("upload", "kbrender").toAbsolutePath().normalize();
        Path file = dir.resolve("doc_" + id + ".html");
        if (!java.nio.file.Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        try {
            String html = java.nio.file.Files.readString(file, java.nio.charset.StandardCharsets.UTF_8);
            String wrapped = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\">"
                    + "<style>body{font-family:system-ui,'Microsoft YaHei',sans-serif;margin:0;padding:20px 26px;color:#34405a;line-height:1.85;font-size:15px}"
                    + "img{max-width:100%;height:auto;display:block;margin:12px auto 18px;border:1px solid #e8ecf4;border-radius:6px}"
                    + "table{border-collapse:collapse;width:100%;margin:12px 0;font-size:13px}td,th{border:1px solid #e2e8f2;padding:6px 10px;word-break:break-all}"
                    + ".kb-slide{border-bottom:1px dashed #e8ecf2;padding:14px 0}.kb-slide:last-child{border:0}"
                    + ".kb-slide-no{font-size:12px;color:#94a3b8;background:#f1f5fb;padding:2px 10px;border-radius:10px;display:inline-block;margin-bottom:8px}"
                    + "p{margin:4px 0}</style></head><body>" + html + "</body></html>";
            return ResponseEntity.ok()
                    .header("Content-Security-Policy", CSP)
                    .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                    .body(wrapped);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("");
        }
    }

    @GetMapping("/doc/{id}")
    public ResponseEntity<?> preview(@PathVariable Long id,
                                     @RequestParam(value = "download", defaultValue = "false") boolean download,
                                     @RequestParam(value = "sessionId", required = false) String sessionId) throws Exception {
        KnowledgeDoc doc = visibleDoc(id, sessionId);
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
                .header("Content-Security-Policy", "sandbox")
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
