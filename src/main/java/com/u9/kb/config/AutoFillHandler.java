package com.u9.kb.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

@Component
public class AutoFillHandler implements MetaObjectHandler {

    private static final String SYSTEM_USER = "system";
    private static final String OPERATOR_HEADER = "X-Operator";

    @Override
    public void insertFill(MetaObject metaObject) {
        String operator = currentOperator();
        this.strictInsertFill(metaObject, "createdAt", LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "createdBy", String.class, operator);
        this.strictInsertFill(metaObject, "updatedBy", String.class, operator);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        String operator = currentOperator();
        this.strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
        this.strictUpdateFill(metaObject, "updatedBy", String.class, operator);
    }

    private String currentOperator() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return SYSTEM_USER;
            }
            HttpServletRequest request = attrs.getRequest();
            String operator = request.getHeader(OPERATOR_HEADER);
            if (operator == null || operator.isBlank()) {
                return SYSTEM_USER;
            }
            try {
                byte[] decoded = Base64.getDecoder().decode(operator);
                String value = new String(decoded, StandardCharsets.UTF_8);
                return value.isBlank() ? SYSTEM_USER : value;
            } catch (IllegalArgumentException e) {
                return operator;
            }
        } catch (Exception e) {
            return SYSTEM_USER;
        }
    }
}
