package com.u9.kb.access.service;

import com.u9.kb.access.dto.GrantRequest;
import com.u9.kb.access.dto.LandingResult;
import com.u9.kb.access.dto.U9LandingRequest;
import com.u9.kb.access.entity.KbUser;

import java.util.List;
import java.util.Set;

public interface AccessService {

    LandingResult landing(U9LandingRequest request);

    KbUser resolveUser(String account);

    Set<String> visibleModules(String account);

    List<com.u9.kb.category.entity.Category> visibleCategories(String account, String channelKey);

    void grant(GrantRequest request);

    void revoke(GrantRequest request);

    List<String> grantedModules(String account);

    List<KbUser> users();

    void setEnabled(Long id, Boolean enabled);

    void setTenant(Long id, String tenantId);

    List<String> allModuleCodes();
}
