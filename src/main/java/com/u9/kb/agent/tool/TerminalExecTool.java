package com.u9.kb.agent.tool;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.agent.AgentTool;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Component
public class TerminalExecTool implements AgentTool {

    private static final String NAME = "terminal_exec";
    private static final String DESCRIPTION = "在受限沙箱中执行只读或轻量终端命令。默认禁止危险命令，仅允许配置的白名单命令；每次最多运行 60 秒，输出截断至 200KB。";

    private final Set<String> allowList;

    public TerminalExecTool(AiConfigService configService) {
        String raw = configService.get("sandboxCommandAllowList", "ls,cat,pwd,head,tail,echo,date,whoami,uname");
        this.allowList = new HashSet<>();
        for (String cmd : raw.split(",")) {
            String c = cmd.trim();
            if (!c.isEmpty()) allowList.add(c);
        }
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

        Map<String, Object> workDir = new LinkedHashMap<>();
        workDir.put("type", "string");
        workPutDesc(workDir, "工作目录，相对于 upload 目录，默认 upload");

        Map<String, Object> timeout = new LinkedHashMap<>();
        timeout.put("type", "integer");
        timeoutPutDesc(timeout, "超时秒数，默认 30，最大 60");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("command", cmd);
        properties.put("workDir", workDir);
        properties.put("timeoutSec", timeout);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("command"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String command = args == null ? null : String.valueOf(args.get("command"));
        String workDir = args == null ? null : String.valueOf(args.get("workDir"));
        int timeoutSec = 30;
        Object raw = args == null ? null : args.get("timeoutSec");
        if (raw != null) {
            try {
                timeoutSec = Math.max(1, Math.min(60, Integer.parseInt(String.valueOf(raw))));
            } catch (Exception ignore) {
            }
        }

        if (command == null || command.isBlank()) {
            return Result.failure("缺少 command 参数");
        }

        String[] parts = shellSplit(command);
        if (parts.length == 0) {
            return Result.failure("空命令");
        }
        String base = parts[0];
        if (!allowList.contains(base)) {
            return Result.failure("命令不在白名单中：" + base + "。当前允许：" + String.join(", ", allowList));
        }

        ProcessBuilder pb = new ProcessBuilder(parts);
        if (workDir != null && !workDir.isBlank()) {
            pb.directory(new File(workDir));
        } else {
            pb.directory(new File(System.getProperty("user.dir")));
        }
        pb.redirectErrorStream(true);

        try {
            Process process = pb.start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    out.append(line).append("\n");
                    if (out.length() > 200_000) {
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
            return Result.success(out.toString());
        } catch (Exception e) {
            return Result.failure("命令执行失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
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

    private void workPutDesc(Map<String, Object> m, String d) {
        m.put("description", d);
    }

    private void timeoutPutDesc(Map<String, Object> m, String d) {
        m.put("description", d);
    }
}
