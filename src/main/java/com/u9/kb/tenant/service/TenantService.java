package com.u9.kb.tenant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.tenant.entity.Tenant;
import com.u9.kb.tenant.mapper.TenantMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TenantService {

    private final TenantMapper mapper;

    public TenantService(TenantMapper mapper) {
        this.mapper = mapper;
    }

    public List<Tenant> list() {
        return mapper.selectList(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getDeleted, 0)
                .orderByAsc(Tenant::getId));
    }

    public Tenant get(Long id) {
        return mapper.selectById(id);
    }

    public Tenant create(String code, String name, String description) {
        Tenant t = new Tenant();
        t.setCode(code);
        t.setName(name);
        t.setDescription(description);
        t.setEnabled(true);
        t.setCreatedAt(LocalDateTime.now());
        t.setUpdatedAt(LocalDateTime.now());
        t.setDeleted(0);
        mapper.insert(t);
        return t;
    }

    public void update(Long id, String name, String description, Boolean enabled) {
        Tenant t = mapper.selectById(id);
        if (t == null) {
            return;
        }
        if (name != null) {
            t.setName(name);
        }
        if (description != null) {
            t.setDescription(description);
        }
        if (enabled != null) {
            t.setEnabled(enabled);
        }
        t.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(t);
    }

    public void delete(Long id) {
        mapper.deleteById(id);
    }

    public boolean existsCode(String code) {
        return code != null && mapper.selectOne(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getCode, code)
                .eq(Tenant::getDeleted, 0)
                .last("limit 1")) != null;
    }
}
