package com.u9.kb.access.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.u9.kb.access.dto.GrantRequest;
import com.u9.kb.access.dto.LandingResult;
import com.u9.kb.access.dto.U9LandingRequest;
import com.u9.kb.access.entity.KbUser;
import com.u9.kb.access.entity.UserModule;
import com.u9.kb.access.enums.ModuleSource;
import com.u9.kb.access.mapper.KbUserMapper;
import com.u9.kb.access.mapper.UserModuleMapper;
import com.u9.kb.access.service.AccessService;
import com.u9.kb.category.entity.Category;
import com.u9.kb.category.service.CategoryService;
import com.u9.kb.common.BizException;
import com.u9.kb.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AccessServiceImpl extends ServiceImpl<UserModuleMapper, UserModule> implements AccessService {

    private final KbUserMapper userMapper;
    private final CategoryService categoryService;

    public AccessServiceImpl(KbUserMapper userMapper, CategoryService categoryService) {
        this.userMapper = userMapper;
        this.categoryService = categoryService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LandingResult landing(U9LandingRequest request) {
        String account = request.getAccount().trim();
        KbUser user = findUser(account);
        if (user == null) {
            user = new KbUser();
            user.setAccount(account);
            user.setName(request.getName());
            user.setEnabled(true);
            userMapper.insert(user);
        } else if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName());
            userMapper.updateById(user);
        }

        List<String> u9Modules = new ArrayList<>();
        if (request.getModules() != null) {
            u9Modules.addAll(request.getModules());
        }
        if (request.getModuleNames() != null) {
            u9Modules.addAll(request.getModuleNames());
        }
        replaceModules(user.getId(), u9Modules, ModuleSource.U9);

        Set<String> visible = visibleModules(account);
        LandingResult result = new LandingResult();
        result.setAccount(account);
        result.setName(user.getName());
        result.setVisibleModules(visible);
        result.setVisibleCategories(filterTree(categoryService.tree(null, true), visible));
        return result;
    }

    @Override
    public KbUser resolveUser(String account) {
        KbUser user = findUser(account);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    @Override
    public Set<String> visibleModules(String account) {
        KbUser user = findUser(account);
        if (user == null || Boolean.FALSE.equals(user.getEnabled())) {
            return new LinkedHashSet<>();
        }
        LambdaQueryWrapper<UserModule> query = Wrappers.lambdaQuery(UserModule.class);
        query.eq(UserModule::getUserId, user.getId());
        List<UserModule> rows = list(query);
        Set<String> result = new LinkedHashSet<>();
        for (UserModule row : rows) {
            if (row.getModuleCode() != null && !row.getModuleCode().isBlank()) {
                result.add(row.getModuleCode());
            }
        }
        return result;
    }

    @Override
    public List<Category> visibleCategories(String account, String channelKey) {
        Set<String> visible = visibleModules(account);
        return filterTree(categoryService.tree(channelKey, true), visible);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grant(GrantRequest request) {
        String account = request.getAccount().trim();
        KbUser user = findUser(account);
        if (user == null) {
            user = new KbUser();
            user.setAccount(account);
            user.setEnabled(true);
            userMapper.insert(user);
        }
        if (request.getModules() != null) {
            for (String code : normalize(request.getModules())) {
                addIfAbsent(user.getId(), code, ModuleSource.ADMIN);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(GrantRequest request) {
        KbUser user = findUser(request.getAccount().trim());
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (request.getModules() == null || request.getModules().isEmpty()) {
            baseMapper.deletePhysicalByUserAndSource(user.getId(), ModuleSource.ADMIN.name());
            return;
        }
        for (String code : normalize(request.getModules())) {
            baseMapper.deletePhysicalByUserAndCode(user.getId(), code, ModuleSource.ADMIN.name());
        }
    }

    @Override
    public List<String> grantedModules(String account) {
        KbUser user = findUser(account);
        if (user == null) {
            return List.of();
        }
        LambdaQueryWrapper<UserModule> query = Wrappers.lambdaQuery(UserModule.class);
        query.eq(UserModule::getUserId, user.getId());
        query.eq(UserModule::getSource, ModuleSource.ADMIN.name());
        return list(query).stream()
                .map(UserModule::getModuleCode)
                .collect(Collectors.toList());
    }

    @Override
    public List<KbUser> users() {
        return userMapper.selectList(Wrappers.<KbUser>lambdaQuery().orderByDesc(KbUser::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setEnabled(Long id, Boolean enabled) {
        KbUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        user.setEnabled(enabled != null && enabled);
        userMapper.updateById(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setTenant(Long id, String tenantId) {
        KbUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        user.setTenantId(tenantId == null || tenantId.isBlank() ? null : tenantId.trim());
        userMapper.updateById(user);
    }

    @Override
    public List<String> allModuleCodes() {
        return baseMapper.selectDistinctModuleCodes();
    }

    private KbUser findUser(String account) {
        if (account == null) {
            return null;
        }
        String normalized = account.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        LambdaQueryWrapper<KbUser> query = Wrappers.lambdaQuery(KbUser.class);
        query.eq(KbUser::getAccount, normalized);
        return userMapper.selectOne(query);
    }

    private void replaceModules(Long userId, List<String> modules, ModuleSource source) {
        baseMapper.deletePhysicalByUserAndSource(userId, source.name());
        if (modules == null) {
            return;
        }
        for (String code : normalize(modules)) {
            UserModule row = new UserModule();
            row.setUserId(userId);
            row.setModuleCode(code);
            row.setSource(source.name());
            save(row);
        }
    }

    private void addIfAbsent(Long userId, String code, ModuleSource source) {
        baseMapper.deletePhysicalByUserAndCode(userId, code, source.name());
        UserModule row = new UserModule();
        row.setUserId(userId);
        row.setModuleCode(code);
        row.setSource(source.name());
        save(row);
    }

    private Set<String> normalize(List<String> modules) {
        Set<String> result = new LinkedHashSet<>();
        for (String code : modules) {
            if (code != null && !code.isBlank()) {
                result.add(code.trim());
            }
        }
        return result;
    }

    private List<Category> filterTree(List<Category> nodes, Set<String> visible) {
        List<Category> result = new ArrayList<>();
        for (Category node : nodes) {
            String module = node.getU9ModuleCode();
            boolean selfVisible = module == null || module.isBlank() || visible.contains(module);
            List<Category> keptChildren = filterTree(node.getChildren(), visible);
            if (selfVisible) {
                node.setChildren(keptChildren);
                result.add(node);
            } else {
                result.addAll(keptChildren);
            }
        }
        return result;
    }
}
