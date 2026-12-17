package com.u9.kb.chat.controller;

import com.u9.kb.auth.service.TokenService;
import com.u9.kb.chat.service.ChatSessionService;
import com.u9.kb.common.Result;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat/sessions")
public class ChatSessionController {

    private static final String VISITOR_COOKIE = "kb_visitor";

    private final ChatSessionService service;
    private final TokenService tokenService;

    public ChatSessionController(ChatSessionService service, TokenService tokenService) {
        this.service = service;
        this.tokenService = tokenService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(HttpServletRequest request, HttpServletResponse response) {
        return Result.ok(service.listSessions(resolveVisitor(request, response)));
    }

    @PutMapping
    public Result<Void> save(@RequestBody(required = false) Map<String, Object> body,
                             HttpServletRequest request, HttpServletResponse response) {
        if (body == null) {
            return Result.ok();
        }
        service.saveSession(resolveVisitor(request, response), body);
        return Result.ok();
    }

    @PutMapping("/{id}/rename")
    public Result<Void> rename(@PathVariable String id,
                               @RequestBody(required = false) Map<String, Object> body,
                               HttpServletRequest request, HttpServletResponse response) {
        String title = body == null ? null : str(body.get("title"));
        service.rename(resolveVisitor(request, response), id, title);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable String id,
                               HttpServletRequest request, HttpServletResponse response) {
        service.delete(resolveVisitor(request, response), id);
        return Result.ok();
    }

    @PostMapping("/trim")
    public Result<Void> trim(@RequestBody(required = false) Map<String, Object> body,
                             HttpServletRequest request, HttpServletResponse response) {
        long keep = body == null ? 0 : num(body.get("keep"), 0);
        service.trim(resolveVisitor(request, response), (int) Math.max(0, Math.min(1000, keep)));
        return Result.ok();
    }

    private String resolveVisitor(HttpServletRequest request, HttpServletResponse response) {
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        String owner = tokenService.isValid(token) ? tokenService.owner(token) : "";
        if (owner != null && !owner.isBlank()) {
            return "u_" + owner;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (VISITOR_COOKIE.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                    return "v_" + c.getValue();
                }
            }
        }
        String visitor = UUID.randomUUID().toString().replace("-", "");
        Cookie cookie = new Cookie(VISITOR_COOKIE, visitor);
        cookie.setPath("/");
        cookie.setMaxAge(60 * 60 * 24 * 365);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
        return "v_" + visitor;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static long num(Object v, long def) {
        if (v == null) {
            return def;
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return def;
        }
    }
}
