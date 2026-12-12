package com.u9.kb.article.enums;

public enum ArticleStatus {

    DRAFT,
    PENDING,
    PUBLISHED,
    OFFLINE;

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        for (ArticleStatus status : values()) {
            if (status.name().equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }
}
