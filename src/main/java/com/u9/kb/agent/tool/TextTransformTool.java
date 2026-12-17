package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文本处理工具：统计字数/词频、大小写转换、正则提取、去重排序、哈希等。
 */
@Component
public class TextTransformTool implements AgentTool {

    private static final String NAME = "text_transform";
    private static final String DESCRIPTION = "文本处理工具：stats 统计字数/行数/字符数、upper/lower 大小写、trim 去首尾空白、dedupe 去重、sort 排序、reverse 反转、regex 正则提取、replace 替换、hash 计算 md5/sha256、split 按分隔符拆分、join 合并。";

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
        op.put("description", "操作：stats / upper / lower / trim / dedupe / sort / reverse / regex / replace / hash / split / join");
        op.put("enum", List.of("stats", "upper", "lower", "trim", "dedupe", "sort", "reverse", "regex", "replace", "hash", "split", "join"));

        Map<String, Object> text = new LinkedHashMap<>();
        text.put("type", "string");
        text.put("description", "待处理文本");

        Map<String, Object> pattern = new LinkedHashMap<>();
        pattern.put("type", "string");
        pattern.put("description", "regex/replace 的正则表达式");

        Map<String, Object> replacement = new LinkedHashMap<>();
        replacement.put("type", "string");
        replacement.put("description", "replace 的替换文本");

        Map<String, Object> separator = new LinkedHashMap<>();
        separator.put("type", "string");
        separator.put("description", "split/join 的分隔符");

        Map<String, Object> algorithm = new LinkedHashMap<>();
        algorithm.put("type", "string");
        algorithm.put("description", "hash 算法：md5 / sha256");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("op", op);
        properties.put("text", text);
        properties.put("pattern", pattern);
        properties.put("replacement", replacement);
        properties.put("separator", separator);
        properties.put("algorithm", algorithm);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("op", "text"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String op = args == null ? null : str(args.get("op"));
        String text = args == null ? null : str(args.get("text"));
        if (op == null || op.isBlank()) return Result.failure("缺少 op 参数");
        if (text == null) text = "";
        try {
            Map<String, Object> out = new LinkedHashMap<>();
            switch (op) {
                case "stats": {
                    out.put("chars", text.length());
                    out.put("chars_no_space", text.replaceAll("\\s", "").length());
                    out.put("lines", text.isEmpty() ? 0 : text.split("\r?\n", -1).length);
                    out.put("words", text.trim().isEmpty() ? 0 : text.trim().split("\\s+").length);
                    return Result.success(toJson(out));
                }
                case "upper": return Result.success(text.toUpperCase());
                case "lower": return Result.success(text.toLowerCase());
                case "trim": return Result.success(text.trim());
                case "dedupe": {
                    String sep = str(args.get("separator"));
                    if (sep == null || sep.isEmpty()) sep = "\n";
                    java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
                    for (String line : text.split(java.util.regex.Pattern.quote(sep))) set.add(line.trim());
                    return Result.success(String.join(sep, set));
                }
                case "sort": {
                    String sep = str(args.get("separator"));
                    if (sep == null || sep.isEmpty()) sep = "\n";
                    List<String> lines = new java.util.ArrayList<>(List.of(text.split(java.util.regex.Pattern.quote(sep))));
                    lines.sort(String::compareTo);
                    return Result.success(String.join(sep, lines));
                }
                case "reverse": return Result.success(new StringBuilder(text).reverse().toString());
                case "regex": {
                    String pattern = str(args.get("pattern"));
                    if (pattern == null || pattern.isBlank()) return Result.failure("regex 需要 pattern 参数");
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(text);
                    List<String> hits = new java.util.ArrayList<>();
                    while (m.find()) {
                        hits.add(m.group());
                        if (hits.size() >= 200) break;
                    }
                    out.put("count", hits.size());
                    out.put("matches", hits);
                    return Result.success(toJson(out));
                }
                case "replace": {
                    String pattern = str(args.get("pattern"));
                    if (pattern == null || pattern.isBlank()) return Result.failure("replace 需要 pattern 参数");
                    String rep = str(args.get("replacement"));
                    return Result.success(text.replaceAll(pattern, rep == null ? "" : rep));
                }
                case "hash": {
                    String alg = str(args.get("algorithm"));
                    if (alg == null || alg.isBlank()) alg = "sha256";
                    String javaAlg = alg.equalsIgnoreCase("md5") ? "MD5" : "SHA-256";
                    MessageDigest md = MessageDigest.getInstance(javaAlg);
                    byte[] digest = md.digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    StringBuilder sb = new StringBuilder();
                    for (byte b : digest) sb.append(String.format("%02x", b));
                    out.put("algorithm", javaAlg);
                    out.put("hash", sb.toString());
                    return Result.success(toJson(out));
                }
                case "split": {
                    String sep = str(args.get("separator"));
                    if (sep == null || sep.isEmpty()) sep = ",";
                    return Result.success(toJson(List.of(text.split(java.util.regex.Pattern.quote(sep)))));
                }
                case "join": {
                    String sep = str(args.get("separator"));
                    if (sep == null) sep = ",";
                    return Result.success(String.join(sep, text.split("\\r?\\n")));
                }
                default:
                    return Result.failure("不支持的文本操作：" + op);
            }
        } catch (Exception e) {
            return Result.failure("文本处理失败：" + e.getMessage());
        }
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private String toJson(Object o) {
        try {
            return new ObjectMapper().writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
