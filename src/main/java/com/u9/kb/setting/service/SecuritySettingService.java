package com.u9.kb.setting.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.setting.entity.SecuritySetting;
import com.u9.kb.setting.mapper.SecuritySettingMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SecuritySettingService {

    private final SecuritySettingMapper mapper;
    private final TokenService tokenService;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public SecuritySettingService(SecuritySettingMapper mapper, TokenService tokenService) {
        this.mapper = mapper;
        this.tokenService = tokenService;
    }

    @PostConstruct
    public void reload() {
        Map<String, String> fresh = new ConcurrentHashMap<>();
        for (SecuritySetting item : mapper.selectList(null)) {
            if (item.getSettingKey() != null) {
                fresh.put(item.getSettingKey(), item.getSettingValue() == null ? "" : item.getSettingValue());
            }
        }
        cache.clear();
        cache.putAll(fresh);
    }

    public String get(String key, String defaultValue) {
        String value = cache.get(key);
        return value == null ? defaultValue : value;
    }

    public int getInt(String key, int defaultValue) {
        String value = cache.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBool(String key, boolean defaultValue) {
        String value = cache.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }

    public List<SecuritySetting> list() {
        return mapper.selectList(new LambdaQueryWrapper<SecuritySetting>().orderByAsc(SecuritySetting::getSettingKey));
    }

    public void update(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        String oldPassword = get("authPassword", "admin123");
        String newPassword = values.get("authPassword");
        boolean passwordChanged = newPassword != null && !newPassword.equals(oldPassword);
        for (Map.Entry<String, String> entry : values.entrySet()) {
            SecuritySetting item = mapper.selectOne(new LambdaQueryWrapper<SecuritySetting>()
                    .eq(SecuritySetting::getSettingKey, entry.getKey()).last("limit 1"));
            if (item == null) {
                continue;
            }
            item.setSettingValue(entry.getValue() == null ? "" : entry.getValue());
            mapper.updateById(item);
        }
        reload();
        if (passwordChanged) {
            tokenService.revokeAll();
        }
    }

    public void upsert(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (entry.getKey() == null) continue;
            SecuritySetting item = mapper.selectOne(new LambdaQueryWrapper<SecuritySetting>()
                    .eq(SecuritySetting::getSettingKey, entry.getKey()).last("limit 1"));
            String value = entry.getValue() == null ? "" : entry.getValue();
            if (item == null) {
                item = new SecuritySetting();
                item.setSettingKey(entry.getKey());
                item.setSettingValue(value);
                item.setRemark("RAG 配置项");
                mapper.insert(item);
            } else {
                item.setSettingValue(value);
                mapper.updateById(item);
            }
        }
        reload();
    }

    public Map<String, String> publicMap() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("ipAllow", get("ipAllow", ""));
        result.put("ratePerMinute", String.valueOf(getInt("ratePerMinute", 120)));
        result.put("trustProxy", String.valueOf(getBool("trustProxy", false)));
        result.put("authUsername", get("authUsername", "admin"));
        result.put("articleViewMode", get("articleViewMode", "SINGLE"));
        return result;
    }
}
