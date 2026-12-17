package com.u9.kb.config;

import com.u9.kb.auth.interceptor.AdminRoleInterceptor;
import com.u9.kb.auth.interceptor.AuthInterceptor;
import com.u9.kb.auth.interceptor.LoginLockInterceptor;
import com.u9.kb.log.interceptor.OperationLogInterceptor;
import com.u9.kb.security.IpAllowInterceptor;
import com.u9.kb.security.RateLimitInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${upload.dir}")
    private String uploadDir;

    @Value("${upload.base-url}")
    private String baseUrl;

    private final AuthInterceptor authInterceptor;
    private final LoginLockInterceptor loginLockInterceptor;
    private final AdminRoleInterceptor adminRoleInterceptor;
    private final IpAllowInterceptor ipAllowInterceptor;
    private final RateLimitInterceptor rateLimitInterceptor;
    private final OperationLogInterceptor operationLogInterceptor;

    public WebConfig(AuthInterceptor authInterceptor, LoginLockInterceptor loginLockInterceptor,
                     AdminRoleInterceptor adminRoleInterceptor,
                     IpAllowInterceptor ipAllowInterceptor, RateLimitInterceptor rateLimitInterceptor,
                     OperationLogInterceptor operationLogInterceptor) {
        this.authInterceptor = authInterceptor;
        this.loginLockInterceptor = loginLockInterceptor;
        this.adminRoleInterceptor = adminRoleInterceptor;
        this.ipAllowInterceptor = ipAllowInterceptor;
        this.rateLimitInterceptor = rateLimitInterceptor;
        this.operationLogInterceptor = operationLogInterceptor;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        String root = "file:" + dir.toString().replace("\\", "/") + "/";
        // 知识库原始文件与渲染页不再作为静态资源直接暴露，必须走 /api/files/preview 鉴权接口；
        // 只有明确面向公开的站点图片才允许直接静态访问。
        registry.addResourceHandler(baseUrl + "/kbimg/**").addResourceLocations(root + "kbimg/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginLockInterceptor).addPathPatterns("/api/auth/login", "/api/auth/admin-login");
        registry.addInterceptor(operationLogInterceptor).addPathPatterns("/api/**");
        registry.addInterceptor(ipAllowInterceptor).addPathPatterns("/api/**");
        registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/api/**");
        registry.addInterceptor(authInterceptor).addPathPatterns("/api/**");
        registry.addInterceptor(adminRoleInterceptor).addPathPatterns("/api/**");
    }
}
