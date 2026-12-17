package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 计算器工具：安全地计算数学表达式（支持 + - * / % ^ 括号 与常用函数）。
 * 不使用脚本引擎，手写递归下降解析器，避免任意代码执行。
 */
@Component
public class CalculatorTool implements AgentTool {

    private static final String NAME = "calculator";
    private static final String DESCRIPTION = "数学计算器，用于计算算术表达式并返回结果。支持 + - * / % ^、括号和常见函数 sqrt、abs、round、floor、ceil、sin、cos、tan、log、ln。例如 (1284*3+56)/2、sqrt(144)。";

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
        Map<String, Object> expr = new LinkedHashMap<>();
        expr.put("type", "string");
        expr.put("description", "要计算的数学表达式，例如 (1284*3+56)/2");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("expression", expr);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("expression"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String expr = args == null ? null : String.valueOf(args.get("expression"));
        if (expr == null || expr.isBlank()) return Result.failure("缺少 expression 参数");
        try {
            Parser p = new Parser(expr);
            double v = p.parse();
            String out;
            if (isWhole(v)) {
                out = String.valueOf((long) v);
            } else {
                out = String.valueOf(v);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("expression", expr);
            data.put("result", v);
            data.put("formatted", out);
            return Result.success(toJson(data));
        } catch (Exception e) {
            return Result.failure("表达式计算失败：" + e.getMessage());
        }
    }

    private boolean isWhole(double v) {
        return !Double.isInfinite(v) && !Double.isNaN(v) && Math.abs(v - Math.rint(v)) < 1e-9 && Math.abs(v) < 1e15;
    }

    private String toJson(Object o) {
        try {
            return new tools.jackson.databind.ObjectMapper().writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }

    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        double parse() {
            double v = parseExpr();
            skipWs();
            if (pos < s.length()) throw new IllegalArgumentException("无法解析位置 " + pos + " 的字符：" + s.charAt(pos));
            return v;
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        private double parseExpr() {
            double v = parseTerm();
            while (true) {
                skipWs();
                if (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) {
                    char op = s.charAt(pos++);
                    double r = parseTerm();
                    v = op == '+' ? v + r : v - r;
                } else {
                    return v;
                }
            }
        }

        private double parseTerm() {
            double v = parseUnary();
            while (true) {
                skipWs();
                if (pos < s.length() && (s.charAt(pos) == '*' || s.charAt(pos) == '/' || s.charAt(pos) == '%')) {
                    char op = s.charAt(pos++);
                    double r = parseUnary();
                    if (op == '*') v = v * r;
                    else if (op == '/') {
                        if (r == 0) throw new IllegalArgumentException("除数不能为 0");
                        v = v / r;
                    } else {
                        v = v % r;
                    }
                } else {
                    return v;
                }
            }
        }

        private double parseUnary() {
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '-') {
                pos++;
                return -parseUnary();
            }
            if (pos < s.length() && s.charAt(pos) == '+') {
                pos++;
                return parseUnary();
            }
            return parsePower();
        }

        private double parsePower() {
            double base = parsePrimary();
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '^') {
                pos++;
                double exp = parseUnary();
                return Math.pow(base, exp);
            }
            return base;
        }

        private double parsePrimary() {
            skipWs();
            if (pos >= s.length()) throw new IllegalArgumentException("表达式不完整");
            char c = s.charAt(pos);
            if (c == '(') {
                pos++;
                double v = parseExpr();
                skipWs();
                if (pos >= s.length() || s.charAt(pos) != ')') throw new IllegalArgumentException("括号不匹配");
                pos++;
                return v;
            }
            if (Character.isLetter(c)) {
                StringBuilder name = new StringBuilder();
                while (pos < s.length() && (Character.isLetterOrDigit(s.charAt(pos)) || s.charAt(pos) == '_')) {
                    name.append(s.charAt(pos++));
                }
                String fn = name.toString().toLowerCase();
                skipWs();
                double arg;
                if (pos < s.length() && s.charAt(pos) == '(') {
                    pos++;
                    arg = parseExpr();
                    skipWs();
                    if (pos >= s.length() || s.charAt(pos) != ')') throw new IllegalArgumentException("函数括号不匹配");
                    pos++;
                } else if (fn.equals("pi")) {
                    return Math.PI;
                } else if (fn.equals("e")) {
                    return Math.E;
                } else {
                    throw new IllegalArgumentException("未知函数：" + fn);
                }
                switch (fn) {
                    case "sqrt": return Math.sqrt(arg);
                    case "abs": return Math.abs(arg);
                    case "round": return Math.round(arg);
                    case "floor": return Math.floor(arg);
                    case "ceil": return Math.ceil(arg);
                    case "sin": return Math.sin(arg);
                    case "cos": return Math.cos(arg);
                    case "tan": return Math.tan(arg);
                    case "log": return Math.log10(arg);
                    case "ln": return Math.log(arg);
                    case "exp": return Math.exp(arg);
                    default: throw new IllegalArgumentException("未知函数：" + fn);
                }
            }
            // number
            int start = pos;
            boolean hasDot = false;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || (!hasDot && s.charAt(pos) == '.'))) {
                if (s.charAt(pos) == '.') hasDot = true;
                pos++;
            }
            if (start == pos) throw new IllegalArgumentException("非法字符：" + c);
            return Double.parseDouble(s.substring(start, pos));
        }
    }
}
