package com.u9.kb.agent.tool;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.agent.AgentTool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * 完整文件管理工具，供 Agent 调用。
 * 所有操作都限制在 upload 工作区内，禁止访问系统敏感路径。
 * 删除和覆盖写入等高风险操作会抛出 NeedApprovalException，前端需弹窗确认后再执行。
 */
@Component
public class FileManagementTool implements AgentTool {

    private static final String NAME = "file_management";
    private static final String DESCRIPTION = "完整的文件管理工具。支持上传、下载、列表、移动、重命名、删除、搜索、预览文件。所有操作限制在 upload 工作区内。删除和覆盖写入需要人工审批。";

    private final Path root;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public FileManagementTool(@Value("${upload.dir:./upload}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return DESCRIPTION;
    }

    @Override
    public Map<String, Object> parameters() {
        Map<String, Object> op = new LinkedHashMap<>();
        op.put("type", "string");
        op.put("description", "操作类型：list/read/download/upload/move/rename/delete/search/preview");
        op.put("enum", List.of("list", "read", "download", "upload", "move", "rename", "delete", "search", "preview"));

        Map<String, Object> path = new LinkedHashMap<>();
        path.put("type", "string");
        path.put("description", "文件或目录的相对路径，如 sessions/s1/doc_1.txt");

        Map<String, Object> destPath = new LinkedHashMap<>();
        destPath.put("type", "string");
        destPath.put("description", "移动/重命名时的目标相对路径");

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("type", "string");
        content.put("description", "上传或写入时的文件内容（文本）");

        Map<String, Object> keyword = new LinkedHashMap<>();
        keyword.put("type", "string");
        keyword.put("description", "搜索关键词，匹配文件名或文件内容");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("op", op);
        properties.put("path", path);
        properties.put("destPath", destPath);
        properties.put("content", content);
        properties.put("keyword", keyword);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("op", "path"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String op = args == null ? null : String.valueOf(args.get("op"));
        String path = args == null ? null : String.valueOf(args.get("path"));
        String destPath = args == null ? null : String.valueOf(args.get("destPath"));
        String content = args == null ? null : String.valueOf(args.get("content"));
        String keyword = args == null ? null : String.valueOf(args.get("keyword"));

        Object approvedArg = args == null ? null : args.get("approved");
        boolean approved = approvedArg != null && (Boolean.TRUE.equals(approvedArg) || "true".equalsIgnoreCase(String.valueOf(approvedArg)));

        if (op == null || op.isBlank()) {
            return Result.failure("缺少 op 参数");
        }
        if (path == null || path.isBlank()) {
            // list/search 等目录类操作允许省略 path，默认在 upload 根目录执行
            if ("list".equals(op) || "search".equals(op)) {
                path = ".";
            } else {
                return Result.failure("缺少 path 参数");
            }
        }

        try {
            switch (op) {
                case "list":
                    return doList(path);
                case "read":
                case "download":
                    return doRead(path);
                case "upload":
                    return doUpload(path, content, approved);
                case "move":
                    return doMove(path, destPath, approved);
                case "rename":
                    return doRename(path, destPath, approved);
                case "delete":
                    return doDelete(path, !approved);
                case "search":
                    return doSearch(path, keyword);
                case "preview":
                    return doPreview(path);
                default:
                    return Result.failure("不支持的操作：" + op);
            }
        } catch (NeedApprovalException e) {
            // 高风险操作必须把审批请求抛给上层（AguiService），不能在此吞掉
            throw e;
        } catch (BizResultException e) {
            return Result.failure(e.getMessage());
        } catch (Exception e) {
            return Result.failure("文件操作失败：" + e.getMessage());
        }
    }

    // ---------- 操作实现 ----------

    private Result doList(String relPath) throws Exception {
        Path target = resolveSafe(relPath);
        if (!Files.isDirectory(target)) {
            return Result.failure("路径不是目录或不存在：" + relPath);
        }
        List<Map<String, Object>> items = new ArrayList<>();
        try (Stream<Path> stream = Files.list(target)) {
            stream.forEach(p -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", p.getFileName().toString());
                item.put("path", buildRelPath(relPath, p.getFileName().toString()));
                item.put("isDirectory", Files.isDirectory(p));
                item.put("size", safeSize(p));
                item.put("modified", safeModified(p));
                items.add(item);
            });
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("count", items.size());
        return Result.success(toJson(data));
    }

    private Result doRead(String relPath) throws Exception {
        Path target = resolveSafe(relPath);
        if (!Files.isRegularFile(target)) {
            return Result.failure("文件不存在：" + relPath);
        }
        long size = Files.size(target);
        if (size > 2_000_000) {
            return Result.failure("文件过大，最大支持 2MB");
        }
        byte[] bytes = Files.readAllBytes(target);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", target.getFileName().toString());
        data.put("path", relPath);
        data.put("size", size);
        data.put("content", new String(bytes, StandardCharsets.UTF_8));
        return Result.success(toJson(data));
    }

    private Result doUpload(String relPath, String content, boolean approved) throws Exception {
        Path target = resolveSafe(relPath);
        if (Files.exists(target)) {
            if (!approved) throw new NeedApprovalException("文件已存在，覆盖写入需要人工审批：" + relPath);
        }
        Files.createDirectories(target.getParent());
        byte[] data = content == null ? new byte[0] : content.getBytes(StandardCharsets.UTF_8);
        Files.write(target, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        return Result.success("文件已上传：" + relPath);
    }

    private Result doMove(String srcRel, String dstRel, boolean approved) throws Exception {
        if (dstRel == null || dstRel.isBlank()) {
            return Result.failure("移动操作需要 destPath 参数");
        }
        Path src = resolveSafe(srcRel);
        Path dst = resolveSafe(dstRel);
        if (!Files.exists(src)) {
            return Result.failure("源文件不存在：" + srcRel);
        }
        if (Files.exists(dst)) {
            if (!approved) throw new NeedApprovalException("目标文件已存在，移动覆盖需要人工审批：" + dstRel);
        }
        Files.createDirectories(dst.getParent());
        Files.move(src, dst);
        return Result.success("文件已移动：" + srcRel + " -> " + dstRel);
    }

    private Result doRename(String srcRel, String dstRel, boolean approved) throws Exception {
        return doMove(srcRel, dstRel, approved);
    }

    private Result doDelete(String relPath, boolean requireApproval) throws Exception {
        Path target = resolveSafe(relPath);
        if (!Files.exists(target)) {
            return Result.failure("文件不存在：" + relPath);
        }
        if (requireApproval) {
            throw new NeedApprovalException("删除文件需要人工审批：" + relPath);
        }
        if (Files.isDirectory(target)) {
            deleteDirectory(target);
        } else {
            Files.delete(target);
        }
        return Result.success("文件已删除：" + relPath);
    }

    private Result doSearch(String relPath, String keyword) throws Exception {
        Path target = resolveSafe(relPath);
        if (!Files.isDirectory(target)) {
            target = target.getParent();
            if (target == null) return Result.failure("搜索路径无效：" + relPath);
        }
        final Path searchRoot = target;
        List<Map<String, Object>> results = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(searchRoot)) {
            stream.filter(Files::isRegularFile)
                  .forEach(p -> {
                      String name = p.getFileName().toString();
                      boolean nameMatch = keyword == null || keyword.isBlank() || name.toLowerCase().contains(keyword.toLowerCase());
                      boolean contentMatch = false;
                      if (keyword != null && !keyword.isBlank()) {
                          try {
                              byte[] bytes = Files.readAllBytes(p);
                              String text = new String(bytes, StandardCharsets.UTF_8);
                              contentMatch = text.toLowerCase().contains(keyword.toLowerCase());
                          } catch (Exception ignore) {
                              // 忽略无法读取的文件
                          }
                      }
                      if (nameMatch || contentMatch) {
                          Map<String, Object> item = new LinkedHashMap<>();
                          item.put("name", name);
                          item.put("path", buildRelPath(searchRoot.toString(), name));
                          item.put("size", safeSize(p));
                          item.put("matchedBy", nameMatch ? "filename" : (contentMatch ? "content" : "both"));
                          results.add(item);
                      }
                  });
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", results);
        data.put("count", results.size());
        data.put("keyword", keyword == null ? "" : keyword);
        return Result.success(toJson(data));
    }

    private Result doPreview(String relPath) throws Exception {
        Path target = resolveSafe(relPath);
        if (!Files.isRegularFile(target)) {
            return Result.failure("文件不存在：" + relPath);
        }
        long size = Files.size(target);
        if (size > 500_000) {
            return Result.failure("预览文件过大，最大支持 500KB");
        }
        byte[] bytes = Files.readAllBytes(target);
        String text = new String(bytes, StandardCharsets.UTF_8);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", target.getFileName().toString());
        data.put("path", relPath);
        data.put("size", size);
        data.put("preview", text);
        return Result.success(toJson(data));
    }

    // ---------- 工具方法 ----------

    private Path resolveSafe(String relPath) {
        Path cleaned = Paths.get(relPath).normalize();
        if (cleaned.isAbsolute()) {
            throw new BizResultException("路径不能是绝对路径");
        }
        String str = cleaned.toString();
        if (str.contains("..")) {
            throw new BizResultException("路径不能包含 ..");
        }
        Path target = root.resolve(cleaned).normalize();
        if (!target.startsWith(root)) {
            throw new BizResultException("路径超出 upload 工作区");
        }
        return target;
    }

    private String buildRelPath(String parent, String name) {
        if (parent == null || parent.isBlank() || parent.equals(".")) {
            return name;
        }
        return parent + "/" + name;
    }

    private long safeSize(Path p) {
        try {
            return Files.size(p);
        } catch (Exception e) {
            return 0;
        }
    }

    private String safeModified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void deleteDirectory(Path dir) throws IOException {
        try (Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder())
                  .forEach(p -> {
                      try { Files.delete(p); } catch (IOException ignore) { }
                  });
        }
    }

    private String toJson(Object obj) throws IOException {
        return objectMapper.writeValueAsString(obj);
    }

    // ---------- 异常类 ----------

    public static class BizResultException extends RuntimeException {
        public BizResultException(String msg) { super(msg); }
    }

    public static class NeedApprovalException extends BizResultException {
        public NeedApprovalException(String msg) { super(msg); }
    }
}
