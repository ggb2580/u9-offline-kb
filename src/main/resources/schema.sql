CREATE TABLE IF NOT EXISTS kb_category (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    parent_id     BIGINT       DEFAULT 0,
    channel_key   VARCHAR(32)  NOT NULL,
    name          VARCHAR(100) NOT NULL,
    code          VARCHAR(64),
    sort_no       INT          DEFAULT 0,
    u9_module_code VARCHAR(64),
    enabled       BOOLEAN      DEFAULT TRUE,
    remark        VARCHAR(500),
    created_by    VARCHAR(64),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_kb_category_parent ON kb_category(parent_id);
CREATE INDEX IF NOT EXISTS idx_kb_category_channel ON kb_category(channel_key);

CREATE TABLE IF NOT EXISTS kb_article (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    category_id   BIGINT,
    channel_key   VARCHAR(32)  NOT NULL,
    title         VARCHAR(200) NOT NULL,
    summary       VARCHAR(500),
    content       CLOB,
    keywords      VARCHAR(200),
    cover_image   VARCHAR(500),
    source_url    VARCHAR(500),
    status        VARCHAR(20)  DEFAULT 'DRAFT',
    sort_no       INT          DEFAULT 0,
    view_count    INT          DEFAULT 0,
    published_at  DATETIME,
    created_by    VARCHAR(64),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_kb_article_category ON kb_article(category_id);
CREATE INDEX IF NOT EXISTS idx_kb_article_channel ON kb_article(channel_key);
CREATE INDEX IF NOT EXISTS idx_kb_article_status ON kb_article(status);

CREATE TABLE IF NOT EXISTS kb_user (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    account       VARCHAR(64)  NOT NULL,
    name          VARCHAR(100),
    enabled       BOOLEAN      DEFAULT TRUE,
    created_by    VARCHAR(64),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0,
    CONSTRAINT uk_kb_user_account UNIQUE (account)
);

CREATE TABLE IF NOT EXISTS kb_user_module (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL,
    module_code   VARCHAR(64)  NOT NULL,
    source        VARCHAR(16)  NOT NULL,
    created_by    VARCHAR(64),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0,
    CONSTRAINT uk_kb_user_module UNIQUE (user_id, module_code, source)
);

CREATE INDEX IF NOT EXISTS idx_kb_user_module_user ON kb_user_module(user_id);
