package com.u9.kb.knowledge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.common.Result;
import com.u9.kb.knowledge.entity.KnowledgeBase;
import com.u9.kb.knowledge.mapper.KnowledgeBaseMapper;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge-bases")
public class KnowledgeBaseController {

    private final KnowledgeBaseMapper mapper;

    public KnowledgeBaseController(KnowledgeBaseMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping
    public Result<List<KnowledgeBase>> list(@RequestParam(required = false) String tenantId) {
        LambdaQueryWrapper<KnowledgeBase> q = new LambdaQueryWrapper<KnowledgeBase>()
                .eq(KnowledgeBase::getDeleted, 0);
        if (tenantId != null && !tenantId.isBlank()) {
            q.and(w -> w.isNull(KnowledgeBase::getTenantId).or().eq(KnowledgeBase::getTenantId, tenantId));
        }
        q.orderByAsc(KnowledgeBase::getId);
        return Result.ok(mapper.selectList(q));
    }

    @GetMapping("/{id}")
    public Result<KnowledgeBase> get(@PathVariable Long id) {
        return Result.ok(mapper.selectById(id));
    }

    @PostMapping
    public Result<KnowledgeBase> create(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Result.fail(400, "参数错误");
        }
        String name = str(body.get("name"));
        if (name == null || name.isBlank()) {
            return Result.fail(400, "知识库名称不能为空");
        }
        KnowledgeBase kb = new KnowledgeBase();
        kb.setName(name);
        kb.setDescription(str(body.get("description")));
        kb.setTenantId(blankToNull(str(body.get("tenantId"))));
        kb.setChunkSize(num(body.get("chunkSize"), 512).intValue());
        kb.setChunkOverlap(num(body.get("chunkOverlap"), 80).intValue());
        kb.setRerankEnabled(bool(body.get("rerankEnabled"), true));
        kb.setVectorEnabled(bool(body.get("vectorEnabled"), true));
        kb.setKeywordEnabled(bool(body.get("keywordEnabled"), true));
        kb.setSummaryEnabled(bool(body.get("summaryEnabled"), true));
        kb.setCreatedAt(LocalDateTime.now());
        kb.setUpdatedAt(LocalDateTime.now());
        kb.setDeleted(0);
        mapper.insert(kb);
        return Result.ok(kb);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        KnowledgeBase kb = mapper.selectById(id);
        if (kb == null) {
            return Result.fail(404, "知识库不存在");
        }
        if (body == null) {
            return Result.ok();
        }
        if (body.containsKey("name")) {
            kb.setName(str(body.get("name")));
        }
        if (body.containsKey("description")) {
            kb.setDescription(str(body.get("description")));
        }
        if (body.containsKey("tenantId")) {
            kb.setTenantId(blankToNull(str(body.get("tenantId"))));
        }
        if (body.containsKey("chunkSize")) kb.setChunkSize(num(body.get("chunkSize"), kb.getChunkSize()).intValue());
        if (body.containsKey("chunkOverlap")) kb.setChunkOverlap(num(body.get("chunkOverlap"), kb.getChunkOverlap()).intValue());
        if (body.containsKey("rerankEnabled")) kb.setRerankEnabled(bool(body.get("rerankEnabled"), kb.getRerankEnabled()));
        if (body.containsKey("vectorEnabled")) kb.setVectorEnabled(bool(body.get("vectorEnabled"), kb.getVectorEnabled()));
        if (body.containsKey("keywordEnabled")) kb.setKeywordEnabled(bool(body.get("keywordEnabled"), kb.getKeywordEnabled()));
        if (body.containsKey("summaryEnabled")) kb.setSummaryEnabled(bool(body.get("summaryEnabled"), kb.getSummaryEnabled()));
        kb.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(kb);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        KnowledgeBase kb = mapper.selectById(id);
        if (kb == null || "默认知识库".equals(kb.getName())) {
            return Result.fail(400, "默认知识库不可删除");
        }
        mapper.deleteById(id);
        return Result.ok();
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v;
    }

    private static Long num(Object v, long def) {
        if (v == null) return def;
        try { return Long.parseLong(String.valueOf(v)); } catch (Exception e) { return def; }
    }

    private static Boolean bool(Object v, Boolean def) {
        if (v == null) return def;
        return Boolean.parseBoolean(String.valueOf(v));
    }
}
