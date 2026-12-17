package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.ai.service.AiConfigService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 受限终端执行工具。
 * - 命令必须在白名单内（可在 AI 配置中通过 sandboxCommandAllowList 调整）
 * - 工作目录被限制在 upload 根目录内，防止越权访问系统文件
 * - 支持通过 script 参数执行一段受控脚本（写入临时脚本文件后交给白名单解释器）
 * - 每次最多运行 60 秒，输出截断至 200KB
 */
@Component
public class TerminalExecTool implements AgentTool {

    private static final String NAME = "terminal_exec";
    private static final String DESCRIPTION = "在受限沙箱中执行只读或轻量终端命令。默认禁止危险命令，仅允许配置的白名单命令（如 ls、cat、find、grep、python、node 等，取决于白名单配置）；支持通过 command 直接执行或通过 script 执行脚本；工作目录被限制在 upload 根目录内；每次最多运行 60 秒，输出截断至 200KB。";

    private static final long MAX_OUTPUT_BYTES = 200_000L;
    private static final int DEFAULT_TIMEOUT = 30;
    private static final int MAX_TIMEOUT = 60;

    private final AiConfigService configService;
    private final Set<String> allowList;
    private final Path uploadRoot;

    public TerminalExecTool(AiConfigService configService,
                            @Value("${upload.dir:./upload}") String uploadDir) {
        this.configService = configService;
        String raw = configService.get("sandboxCommandAllowList",
                "ls,cat,pwd,head,tail,echo,date,whoami,uname,find,grep,wc,sort,uniq,stat,file,du,df");
        this.allowList = new LinkedHashSet<>();
        for (String cmd : raw.split(",")) {
            String c = cmd.trim().toLowerCase(Locale.ROOT);
            if (!c.isEmpty()) allowList.add(c);
        }
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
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
        Map<String, Object> cmd = new LinkedHashMap<>();
        cmd.put("type", "string");
        cmd.put("description", "要执行的命令，仅支持白名单命令，如 ls、cat、pwd、head");

        Map<String, Object> script = new LinkedHashMap<>();
        script.put("type", "string");
        script.put("description", "可选：一段脚本内容。提供后将被写入临时文件并用 interpreter 指定（默认 sh）的解释器执行，适合多行/逻辑脚本。");

        Map<String, Object> interpreter = new LinkedHashMap<>();
        interpreter.put("type", "string");
        interpreter.put("description", "执行 script 时的解释器，必须在白名单内（如 sh、bash、python、node）");

        Map<String, Object> workDir = new LinkedHashMap<>();
        workDir.put("type", "string");
        workDir.put("description", "工作目录，相对于 upload 目录，默认 upload 根目录");

        Map<String, Object> timeout = new LinkedHashMap<>();
        timeout.put("type", "integer");
        timeout.put("description", "超时秒数，默认 30，最大 60");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("command", cmd);
        properties.put("script", script);
        properties.put("interpreter", interpreter);
        properties.put("workDir", workDir);
        properties.put("timeoutSec", timeout);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of());
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String command = args == null ? null : str(args.get("command"));
        String script = args == null ? null : str(args.get("script"));
        String interpreter = args == null ? null : str(args.get("interpreter"));
        String workDir = args == null ? null : str(args.get("workDir"));
        int timeoutSec = DEFAULT_TIMEOUT;
        Object raw = args == null ? null : args.get("timeoutSec");
        if (raw != null) {
            try {
                timeoutSec = Math.max(1, Math.min(MAX_TIMEOUT, Integer.parseInt(String.valueOf(raw))));
            } catch (Exception ignore) {
            }
        }

        if ((command == null || command.isBlank()) && (script == null || script.isBlank())) {
            return Result.failure("缺少 command 或 script 参数");
        }

        List<String> argv = new ArrayList<>();
        File scriptFile = null;
        if (script != null && !script.isBlank()) {
            String interp = (interpreter == null || interpreter.isBlank()) ? "sh" : interpreter.trim();
            String interpBase = baseName(interp);
            if (!allowList.contains(interpBase.toLowerCase(Locale.ROOT))) {
                return Result.failure("解释器不在白名单中：" + interpBase + "。当前允许：" + String.join(", ", allowList));
            }
            try {
                scriptFile = Files.createTempFile("kb-agent-", ".script").toFile();
                Files.writeString(scriptFile.toPath(), script, StandardCharsets.UTF_8);
            } catch (Exception e) {
                return Result.failure("无法创建临时脚本：" + e.getClass().getSimpleName());
            }
            argv.add(interp);
            argv.add(scriptFile.getAbsolutePath());
        } else {
            String[] parts = shellSplit(command);
            if (parts.length == 0) return Result.failure("空命令");
            String base = baseName(parts[0]).toLowerCase(Locale.ROOT);
            if (!allowList.contains(base)) {
                return Result.failure("命令不在白名单中：" + parts[0] + "。当前允许：" + String.join(", ", allowList));
            }
            argv.addAll(Arrays.asList(parts));
        }

        File work = resolveWorkDir(workDir);
        if (work == null) {
            cleanup(scriptFile);
            return Result.failure("工作目录越界或不存在，必须位于 upload 目录内");
        }

        ProcessBuilder pb = new ProcessBuilder(argv);
        pb.directory(work);
        pb.redirectErrorStream(true);

        try {
            Process process = pb.start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    out.append(line).append("\n");
                    if (out.length() > MAX_OUTPUT_BYTES) {
                        out.append("...（输出已截断）");
                        break;
                    }
                }
            }
            boolean finished = process.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return Result.failure("命令执行超时（" + timeoutSec + "秒）");
            }
            int exit = process.exitValue();
            String output = out.toString();
            if (exit != 0) {
                return Result.failure("命令返回码 " + exit + "：\n" + output);
            }
            return Result.success(output);
        } catch (Exception e) {
            return Result.failure("命令执行失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            cleanup(scriptFile);
        }
    }

    private File resolveWorkDir(String workDir) {
        if (workDir == null || workDir.isBlank()) {
            return uploadRoot.toFile();
        }
        String rel = workDir.replace('\\', '/');
        if (rel.startsWith("/") || rel.matches("^[A-Za-z]:.*")) {
            return null;
        }
        Path p = uploadRoot.resolve(rel).normalize();
        if (!p.startsWith(uploadRoot)) {
            return null;
        }
        File f = p.toFile();
        return f.isDirectory() ? f : null;
    }

    private String baseName(String cmd) {
        String s = cmd.replace('\\', '/');
        int idx = s.lastIndexOf('/');
        return idx >= 0 ? s.substring(idx + 1) : s;
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private void cleanup(File f) {
        if (f != null && f.exists()) {
            try {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            } catch (Exception ignore) {
            }
        }
    }

    private String[] shellSplit(String command) {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);
            if (inSingle) {
                if (c == '\'') inSingle = false;
                else cur.append(c);
            } else if (inDouble) {
                if (c == '"') inDouble = false;
                else cur.append(c);
            } else {
                if (c == '\'') inSingle = true;
                else if (c == '"') inDouble = true;
                else if (Character.isWhitespace(c)) {
                    if (cur.length() > 0) {
                        parts.add(cur.toString());
                        cur.setLength(0);
                    }
                } else {
                    cur.append(c);
                }
            }
        }
        if (cur.length() > 0) parts.add(cur.toString());
        return parts.toArray(new String[0]);
    }
}
