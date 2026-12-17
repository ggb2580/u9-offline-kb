package com.u9.kb.agent.tool;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.agent.AgentTool;
import com.u9.kb.security.OutboundUrlGuard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class FileReadWriteTool implements AgentTool {

    private static final String NAME = "file_read_write";
    private static final String DESCRIPTION = "在受限工作区内读取或写入文本文件，仅可访问 upload 目录下的文件，禁止读写系统敏感文件。";

    private final Path root;

    public FileReadWriteTool(@Value("${upload.dir:./upload}") String uploadDir) {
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
        op.put("description", "操作类型：read 或 write");

        Map<String, Object> path = new LinkedHashMap<>();
        path.put("type", "string");
        path.put("description", "相对路径，如 upload/chat/session123/doc_1.txt，相对于 upload 目录");

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("type", "string");
        content.put("description", "写入时的文件内容，read 操作可不填");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("op", op);
        properties.put("path", path);
        properties.put("content", content);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("op", "path"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String op = args == null ? null : String.valueOf(args.get("op"));
        String relPath = args == null ? null : String.valueOf(args.get("path"));
        String content = args == null ? null : String.valueOf(args.get("content"));

        if (op == null || (!op.equals("read") && !op.equals("write"))) {
            return Result.failure("op 必须是 read 或 write");
        }
        if (relPath == null || relPath.isBlank()) {
            return Result.failure("缺少 path 参数");
        }

        Path target;
        try {
            target = resolveSafe(relPath);
        } catch (IllegalArgumentException e) {
            return Result.failure(e.getMessage());
        }

        try {
            if ("read".equals(op)) {
                if (!Files.isRegularFile(target)) {
                    return Result.failure("文件不存在");
                }
                byte[] bytes = Files.readAllBytes(target);
                if (bytes.length > 200_000) {
                    return Result.failure("文件过大，最大支持 200KB");
                }
                return Result.success(new String(bytes, StandardCharsets.UTF_8));
            } else {
                Files.createDirectories(target.getParent());
                byte[] data = content == null ? new byte[0] : content.getBytes(StandardCharsets.UTF_8);
                Files.write(target, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                return Result.success("已写入 " + target.getFileName());
            }
        } catch (IOException e) {
            return Result.failure("文件操作失败：" + e.getMessage());
        }
    }

    private Path resolveSafe(String relPath) {
        Path cleaned = Paths.get(relPath).normalize();
        if (cleaned.isAbsolute()) {
            throw new IllegalArgumentException("路径不能是绝对路径");
        }
        String str = cleaned.toString();
        if (str.contains("..")) {
            throw new IllegalArgumentException("路径不能包含 ..");
        }
        Path target = root.resolve(cleaned).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("路径超出 upload 工作区");
        }
        return target;
    }
}
