package com.u9.kb.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.auth.entity.AdminUser;
import com.u9.kb.auth.mapper.AdminUserMapper;
import com.u9.kb.setting.service.SecuritySettingService;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

@Service
public class AdminAccountService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int ITERATIONS = 120000;

    private final AdminUserMapper mapper;
    private final SecuritySettingService settingService;

    public AdminAccountService(AdminUserMapper mapper, SecuritySettingService settingService) {
        this.mapper = mapper;
        this.settingService = settingService;
    }

    public AdminUser authenticate(String username, String password) {
        if (username == null || username.isBlank() || password == null) {
            return null;
        }
        ensureBuiltin();
        AdminUser u = findByUsername(username);
        if (u == null || !Boolean.TRUE.equals(u.getEnabled())) {
            return null;
        }
        boolean ok;
        if (Boolean.TRUE.equals(u.getBuiltin())) {
            ok = settingBuiltinUsername().equals(username) && settingBuiltinPassword().equals(password);
        } else {
            ok = verify(password, u.getSalt(), u.getPasswordHash());
        }
        if (!ok) {
            return null;
        }
        u.setLastLoginAt(LocalDateTime.now());
        mapper.updateById(u);
        return u;
    }

    public String roleOf(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        AdminUser u = findByUsername(username);
        if (u != null && Boolean.TRUE.equals(u.getEnabled())) {
            return u.getRole();
        }
        if (settingBuiltinUsername().equals(username)) {
            return RolePolicy.SUPER_ADMIN;
        }
        return null;
    }

    public List<AdminUser> list() {
        ensureBuiltin();
        return mapper.selectList(new LambdaQueryWrapper<AdminUser>()
                .eq(AdminUser::getDeleted, 0)
                .orderByAsc(AdminUser::getId));
    }

    public AdminUser get(Long id) {
        return mapper.selectById(id);
    }

    public boolean existsUsername(String username) {
        return findByUsername(username) != null;
    }

    public AdminUser create(String username, String password, String realName, String role) {
        String salt = newSalt();
        AdminUser u = new AdminUser();
        u.setUsername(username);
        u.setSalt(salt);
        u.setPasswordHash(hash(password, salt));
        u.setRealName(realName);
        u.setRole(normalizeRole(role));
        u.setEnabled(true);
        u.setBuiltin(false);
        u.setCreatedAt(LocalDateTime.now());
        u.setUpdatedAt(LocalDateTime.now());
        u.setDeleted(0);
        mapper.insert(u);
        return u;
    }

    public void update(Long id, String realName, String role, Boolean enabled) {
        AdminUser u = mapper.selectById(id);
        if (u == null) {
            return;
        }
        if (realName != null) {
            u.setRealName(realName);
        }
        if (role != null) {
            u.setRole(normalizeRole(role));
        }
        if (enabled != null && !Boolean.TRUE.equals(u.getBuiltin())) {
            u.setEnabled(enabled);
        }
        u.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(u);
    }

    public void changePassword(Long id, String oldPassword, String newPassword) {
        AdminUser u = mapper.selectById(id);
        if (u == null || newPassword == null || newPassword.isBlank()) {
            return;
        }
        if (Boolean.TRUE.equals(u.getBuiltin())) {
            String current = settingBuiltinPassword();
            if (oldPassword == null || !current.equals(oldPassword)) {
                throw new IllegalArgumentException("原密码不正确");
            }
            settingService.update(java.util.Collections.singletonMap("authPassword", newPassword));
        } else if (!verify(oldPassword, u.getSalt(), u.getPasswordHash())) {
            throw new IllegalArgumentException("原密码不正确");
        }
        String salt = newSalt();
        u.setSalt(salt);
        u.setPasswordHash(hash(newPassword, salt));
        u.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(u);
    }

    public void delete(Long id) {
        AdminUser u = mapper.selectById(id);
        if (u == null || Boolean.TRUE.equals(u.getBuiltin())) {
            return;
        }
        mapper.deleteById(id);
    }

    private AdminUser ensureBuiltin() {
        String username = settingBuiltinUsername();
        AdminUser u = findByUsername(username);
        if (u != null) {
            return u;
        }
        String salt = newSalt();
        AdminUser builtin = new AdminUser();
        builtin.setUsername(username);
        builtin.setSalt(salt);
        builtin.setPasswordHash(hash(settingBuiltinPassword(), salt));
        builtin.setRealName("超级管理员");
        builtin.setRole(RolePolicy.SUPER_ADMIN);
        builtin.setEnabled(true);
        builtin.setBuiltin(true);
        builtin.setCreatedAt(LocalDateTime.now());
        builtin.setUpdatedAt(LocalDateTime.now());
        builtin.setDeleted(0);
        try {
            mapper.insert(builtin);
        } catch (Exception ignore) {
        }
        return findByUsername(username);
    }

    private AdminUser findByUsername(String username) {
        return mapper.selectOne(new LambdaQueryWrapper<AdminUser>()
                .eq(AdminUser::getUsername, username)
                .eq(AdminUser::getDeleted, 0)
                .last("limit 1"));
    }

    private String settingBuiltinUsername() {
        return settingService.get("authUsername", "admin");
    }

    private String settingBuiltinPassword() {
        return settingService.get("authPassword", "admin123");
    }

    private static String normalizeRole(String role) {
        if (RolePolicy.SUPER_ADMIN.equals(role) || RolePolicy.ADMIN.equals(role)
                || RolePolicy.EDITOR.equals(role) || RolePolicy.VIEWER.equals(role)) {
            return role;
        }
        return RolePolicy.VIEWER;
    }

    private static String newSalt() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String hash(String password, String salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(), ITERATIONS, 256);
            byte[] out = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("密码哈希失败", e);
        }
    }

    private static boolean verify(String password, String salt, String expected) {
        if (salt == null || expected == null) {
            return false;
        }
        return constantTimeEquals(hash(password, salt), expected);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}
