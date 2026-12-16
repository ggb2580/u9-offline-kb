package com.u9.kb.setting.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.setting.entity.SecuritySetting;
import com.u9.kb.setting.mapper.SecuritySettingMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SecuritySettingService {

    private static final Logger log = LoggerFactory.getLogger(SecuritySettingService.class);

    private static final String ENC_PREFIX = "enc:v1:";
    private static final Set<String> SECRET_KEYS = Set.of("aiApiKey", "embeddingApiKey", "rerankApiKey", "authPassword");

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
                String raw = item.getSettingValue() == null ? "" : item.getSettingValue();
                fresh.put(item.getSettingKey(), decryptForCache(item.getSettingKey(), raw));
            }
        }
        cache.clear();
        cache.putAll(fresh);
        String pwd = fresh.get("authPassword");
        if (pwd == null || pwd.isBlank() || "admin123".equals(pwd) || "admin".equals(pwd)) {
            log.warn("安全告警：后台仍在使用默认弱口令，请登录后立即在「安全设置」中修改管理员密码！");
        }
    }

    private String decryptForCache(String key, String raw) {
        if (key != null && SECRET_KEYS.contains(key) && raw.startsWith(ENC_PREFIX)) {
            try {
                return decrypt(raw.substring(ENC_PREFIX.length()));
            } catch (Exception e) {
                return "";
            }
        }
        return raw;
    }

    private String encryptForStore(String key, String value) {
        if (key == null || value == null || !SECRET_KEYS.contains(key) || value.isEmpty()) {
            return value;
        }
        if (value.startsWith(ENC_PREFIX)) {
            return value;
        }
        try {
            return ENC_PREFIX + encrypt(value);
        } catch (Exception e) {
            return value;
        }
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
            item.setSettingValue(encryptForStore(entry.getKey(), entry.getValue() == null ? "" : entry.getValue()));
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
            String value = encryptForStore(entry.getKey(), entry.getValue() == null ? "" : entry.getValue());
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

    private byte[] secretKey() {
        String env = System.getenv("KB_SECRET_KEY");
        String pass = env != null && !env.isBlank() ? env : "u9kb-local-secret-key-v1";
        byte[] raw = pass.getBytes(StandardCharsets.UTF_8);
        byte[] key = new byte[16];
        for (int i = 0; i < raw.length; i++) {
            key[i % 16] ^= raw[i];
        }
        return key;
    }

    private String encrypt(String plain) throws Exception {
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(secretKey(), "AES"), new GCMParameterSpec(128, iv));
        byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] combined = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(ct, 0, combined, iv.length, ct.length);
        return Base64.getEncoder().encodeToString(combined);
    }

    private String decrypt(String payload) throws Exception {
        byte[] combined = Base64.getDecoder().decode(payload);
        byte[] iv = new byte[12];
        byte[] ct = new byte[combined.length - 12];
        System.arraycopy(combined, 0, iv, 0, 12);
        System.arraycopy(combined, 12, ct, 0, ct.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(secretKey(), "AES"), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
    }
}
