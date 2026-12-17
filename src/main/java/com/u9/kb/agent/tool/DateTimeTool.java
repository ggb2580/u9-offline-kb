package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 日期时间工具：获取当前时间、日期加减、计算两个日期相差天数。
 */
@Component
public class DateTimeTool implements AgentTool {

    private static final String NAME = "datetime";
    private static final String DESCRIPTION = "日期时间工具：now 获取当前时间、add 日期加减天数、diff 计算两个日期相差天数、weekday 判断星期几。日期格式 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss。";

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
        op.put("description", "操作：now / add / diff / weekday");
        op.put("enum", List.of("now", "add", "diff", "weekday"));

        Map<String, Object> date = new LinkedHashMap<>();
        date.put("type", "string");
        date.put("description", "日期，如 2025-10-28 或 2025-10-28 09:30:00");

        Map<String, Object> date2 = new LinkedHashMap<>();
        date2.put("type", "string");
        date2.put("description", "第二个日期（diff 时使用）");

        Map<String, Object> days = new LinkedHashMap<>();
        days.put("type", "integer");
        days.put("description", "加减天数（add 时使用，可为负）");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("op", op);
        properties.put("date", date);
        properties.put("date2", date2);
        properties.put("days", days);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("op"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String op = args == null ? null : str(args.get("op"));
        if (op == null || op.isBlank()) return Result.failure("缺少 op 参数");
        try {
            switch (op) {
                case "now": {
                    LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("datetime", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                    d.put("date", now.toLocalDate().toString());
                    d.put("weekday", weekdayCn(now.toLocalDate()));
                    return Result.success(toJson(d));
                }
                case "add": {
                    LocalDateTime base = parse(args.get("date"));
                    if (base == null) return Result.failure("缺少或无法解析 date 参数");
                    long days = 0;
                    Object raw = args.get("days");
                    if (raw != null) {
                        try { days = Long.parseLong(String.valueOf(raw)); } catch (Exception ignore) {}
                    }
                    LocalDateTime r = base.plusDays(days);
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("date", r.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                    d.put("weekday", weekdayCn(r.toLocalDate()));
                    return Result.success(toJson(d));
                }
                case "diff": {
                    LocalDate d1 = parseDate(args.get("date"));
                    LocalDate d2 = parseDate(args.get("date2"));
                    if (d1 == null || d2 == null) return Result.failure("缺少或无法解析 date/date2 参数");
                    long days = ChronoUnit.DAYS.between(d1, d2);
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("from", d1.toString());
                    d.put("to", d2.toString());
                    d.put("days", days);
                    return Result.success(toJson(d));
                }
                case "weekday": {
                    LocalDate d = parseDate(args.get("date"));
                    if (d == null) return Result.failure("缺少或无法解析 date 参数");
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("date", d.toString());
                    r.put("weekday", weekdayCn(d));
                    return Result.success(toJson(r));
                }
                default:
                    return Result.failure("不支持的日期操作：" + op);
            }
        } catch (Exception e) {
            return Result.failure("日期处理失败：" + e.getMessage());
        }
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private LocalDateTime parse(Object raw) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        try {
            if (s.length() <= 10) return LocalDate.parse(s).atStartOfDay();
            return LocalDateTime.parse(s.replace('T', ' '), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate parseDate(Object raw) {
        LocalDateTime dt = parse(raw);
        return dt == null ? null : dt.toLocalDate();
    }

    private String weekdayCn(LocalDate d) {
        String[] w = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        return w[d.getDayOfWeek().getValue() - 1];
    }

    private String toJson(Object o) {
        try {
            return new tools.jackson.databind.ObjectMapper().writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
