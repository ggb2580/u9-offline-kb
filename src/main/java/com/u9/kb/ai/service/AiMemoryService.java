package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiMemory;
import com.u9.kb.ai.mapper.AiMemoryMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Agent 长期记忆服务：跨会话记住用户偏好、常用指令、重要事实。
 */
@Service
public class AiMemoryService {

    private final AiMemoryMapper mapper;

    public AiMemoryService(AiMemoryMapper mapper) {
        this.mapper = mapper;
    }

    public AiMemory remember(String principal, String kind, String title, String content) {
        String p = normalize(principal);
        if (p == null) return null;
        AiMemory m = new AiMemory();
        m.setId("mem_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        m.setPrincipal(p);
        m.setKind(kind == null || kind.isBlank() ? "fact" : kind.trim());
        m.setTitle(title == null ? "" : title.trim());
        m.setContent(content == null ? "" : content.trim());
        m.setHitCount(0);
        m.setEnabled(1);
        m.setCreatedAt(LocalDateTime.now());
        m.setUpdatedAt(LocalDateTime.now());
        mapper.insert(m);
        return m;
    }

    public List<AiMemory> list(String principal, String keyword) {
        String p = normalize(principal);
        if (p == null) return List.of();
        LambdaQueryWrapper<AiMemory> q = new LambdaQueryWrapper<AiMemory>()
                .eq(AiMemory::getPrincipal, p)
                .eq(AiMemory::getEnabled, 1);
        if (keyword != null && !keyword.isBlank()) {
            q.like(AiMemory::getTitle, keyword).or().like(AiMemory::getContent, keyword);
        }
        return mapper.selectList(q.orderByDesc(AiMemory::getUpdatedAt));
    }

    public List<AiMemory> searchForPrompt(String principal, String query, int limit) {
        String p = normalize(principal);
        if (p == null) return List.of();
        List<AiMemory> all = mapper.selectList(new LambdaQueryWrapper<AiMemory>()
                .eq(AiMemory::getPrincipal, p)
                .eq(AiMemory::getEnabled, 1));
        if (query == null || query.isBlank()) {
            return all.size() > limit ? all.subList(0, limit) : all;
        }
        String ql = query.toLowerCase();
        List<AiMemory> hits = all.stream()
                .filter(m -> (m.getTitle() != null && m.getTitle().toLowerCase().contains(ql))
                        || (m.getContent() != null && m.getContent().toLowerCase().contains(ql)))
                .toList();
        List<AiMemory> result = hits.isEmpty() ? all : hits;
        result = result.size() > limit ? result.subList(0, limit) : result;
        for (AiMemory m : result) {
            m.setHitCount(m.getHitCount() == null ? 1 : m.getHitCount() + 1);
            m.setLastUsedAt(LocalDateTime.now());
            mapper.updateById(m);
        }
        return result;
    }

    public AiMemory get(String id) {
        return mapper.selectById(id);
    }

    public boolean forget(String id, String principal) {
        AiMemory m = mapper.selectById(id);
        if (m == null) return false;
        String p = normalize(principal);
        if (p != null && !p.equals(m.getPrincipal())) return false;
        mapper.deleteById(id);
        return true;
    }

    private String normalize(String principal) {
        if (principal == null || principal.isBlank()) return null;
        return principal.trim();
    }
}
