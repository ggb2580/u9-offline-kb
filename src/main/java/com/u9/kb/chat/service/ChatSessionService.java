package com.u9.kb.chat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import tools.jackson.databind.ObjectMapper;
import com.u9.kb.chat.entity.ChatMessage;
import com.u9.kb.chat.entity.ChatSession;
import com.u9.kb.chat.mapper.ChatMessageMapper;
import com.u9.kb.chat.mapper.ChatSessionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ChatSessionService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final ObjectMapper objectMapper;

    public ChatSessionService(ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper, ObjectMapper objectMapper) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> listSessions(String visitorId) {
        List<ChatSession> sessions = sessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getVisitorId, visitorId)
                .eq(ChatSession::getDeleted, 0)
                .orderByDesc(ChatSession::getUpdatedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ChatSession s : sessions) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.getId());
            item.put("title", s.getTitle());
            item.put("createdAt", s.getCreatedAt() == null ? 0 : s.getCreatedAt());
            item.put("updatedAt", s.getUpdatedAt() == null ? 0 : s.getUpdatedAt());
            item.put("messages", listMessages(s.getId()));
            out.add(item);
        }
        return out;
    }

    private List<Map<String, Object>> listMessages(String sessionId) {
        List<ChatMessage> rows = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getDeleted, 0)
                .orderByAsc(ChatMessage::getSortNo)
                .orderByAsc(ChatMessage::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ChatMessage row : rows) {
            Map<String, Object> msg = parsePayload(row.getPayloadJson());
            if (msg == null) {
                msg = new LinkedHashMap<>();
            }
            msg.putIfAbsent("id", row.getMsgId());
            msg.putIfAbsent("role", row.getRole());
            msg.putIfAbsent("time", row.getMsgTime() == null ? 0 : row.getMsgTime());
            out.add(msg);
        }
        return out;
    }

    @Transactional
    public void saveSession(String visitorId, Map<String, Object> body) {
        String id = str(body.get("id"));
        if (id == null || id.isBlank()) {
            return;
        }
        ChatSession existing = sessionMapper.selectById(id);
        long now = System.currentTimeMillis();
        long createdAt = num(body.get("createdAt"), 0);
        long updatedAt = num(body.get("updatedAt"), 0);
        String title = str(body.get("title"));
        if (existing == null) {
            ChatSession s = new ChatSession();
            s.setId(id);
            s.setVisitorId(visitorId);
            s.setTitle(title);
            s.setCreatedAt(createdAt > 0 ? createdAt : now);
            s.setUpdatedAt(updatedAt > 0 ? updatedAt : now);
            s.setRecordTime(LocalDateTime.now());
            s.setUpdateTime(LocalDateTime.now());
            s.setDeleted(0);
            sessionMapper.insert(s);
        } else {
            if (!visitorId.equals(existing.getVisitorId())) {
                return;
            }
            existing.setTitle(title);
            existing.setUpdatedAt(updatedAt > 0 ? updatedAt : now);
            existing.setUpdateTime(LocalDateTime.now());
            sessionMapper.updateById(existing);
        }
        Object messages = body.get("messages");
        if (messages instanceof List<?> list) {
            replaceMessages(id, list);
        }
    }

    @Transactional
    public void rename(String visitorId, String id, String title) {
        ChatSession s = sessionMapper.selectById(id);
        if (s == null || s.getDeleted() != null && s.getDeleted() == 1 || !visitorId.equals(s.getVisitorId())) {
            return;
        }
        s.setTitle(title);
        s.setUpdatedAt(System.currentTimeMillis());
        s.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(s);
    }

    @Transactional
    public void delete(String visitorId, String id) {
        ChatSession s = sessionMapper.selectById(id);
        if (s == null || !visitorId.equals(s.getVisitorId())) {
            return;
        }
        sessionMapper.delete(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getId, id)
                .eq(ChatSession::getVisitorId, visitorId));
        messageMapper.delete(new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, id));
    }

    @Transactional
    public void trim(String visitorId, int keep) {
        if (keep <= 0) {
            return;
        }
        List<ChatSession> sessions = sessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getVisitorId, visitorId)
                .eq(ChatSession::getDeleted, 0)
                .orderByDesc(ChatSession::getUpdatedAt));
        for (int i = keep; i < sessions.size(); i++) {
            String sid = sessions.get(i).getId();
            sessionMapper.delete(new LambdaQueryWrapper<ChatSession>()
                    .eq(ChatSession::getId, sid)
                    .eq(ChatSession::getVisitorId, visitorId));
            messageMapper.delete(new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sid));
        }
    }

    private void replaceMessages(String sessionId, List<?> list) {
        messageMapper.delete(new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sessionId));
        int sort = 0;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> raw)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : raw.entrySet()) {
                if (e.getKey() != null) {
                    m.put(String.valueOf(e.getKey()), e.getValue());
                }
            }
            String msgId = str(m.get("id"));
            if (msgId == null || msgId.isBlank()) {
                msgId = "m_" + sort;
            }
            ChatMessage row = new ChatMessage();
            row.setSessionId(sessionId);
            row.setMsgId(msgId);
            row.setRole(str(m.get("role")));
            row.setMsgTime(num(m.get("time"), 0));
            row.setSortNo(sort++);
            row.setPayloadJson(writePayload(m));
            row.setCreatedAt(LocalDateTime.now());
            row.setDeleted(0);
            try {
                messageMapper.insert(row);
            } catch (Exception ignore) {
            }
        }
    }

    private Map<String, Object> parsePayload(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new tools.jackson.core.type.TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return null;
        }
    }

    private String writePayload(Map<String, Object> m) {
        try {
            return objectMapper.writeValueAsString(m);
        } catch (Exception e) {
            return "{}";
        }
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
