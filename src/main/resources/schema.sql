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

CREATE INDEX idx_kb_category_parent ON kb_category(parent_id);
CREATE INDEX idx_kb_category_channel ON kb_category(channel_key);

CREATE TABLE IF NOT EXISTS kb_article (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    category_id   BIGINT,
    channel_key   VARCHAR(32)  NOT NULL,
    title         VARCHAR(200) NOT NULL,
    summary       VARCHAR(500),
    content       TEXT,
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

CREATE INDEX idx_kb_article_category ON kb_article(category_id);
CREATE INDEX idx_kb_article_channel ON kb_article(channel_key);
CREATE INDEX idx_kb_article_status ON kb_article(status);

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

CREATE INDEX idx_kb_user_module_user ON kb_user_module(user_id);

CREATE TABLE IF NOT EXISTS kb_operation_log (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    operator      VARCHAR(64),
    operator_name VARCHAR(100),
    role          VARCHAR(64),
    ip            VARCHAR(64),
    ip_region     VARCHAR(64),
    method        VARCHAR(16),
    path          VARCHAR(500),
    module        VARCHAR(64),
    action        VARCHAR(64),
    target        VARCHAR(255),
    detail        TEXT,
    status        INT,
    success       BOOLEAN      DEFAULT TRUE,
    error_msg     VARCHAR(1000),
    duration_ms   BIGINT,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(64),
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);



CREATE INDEX idx_oplog_created ON kb_operation_log(created_at);
CREATE INDEX idx_oplog_operator ON kb_operation_log(operator);
CREATE INDEX idx_oplog_ip ON kb_operation_log(ip);
CREATE INDEX idx_oplog_module ON kb_operation_log(module);

CREATE TABLE IF NOT EXISTS kb_security_setting (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    setting_key   VARCHAR(64)  NOT NULL,
    setting_value VARCHAR(1000),
    remark        VARCHAR(255),
    created_by    VARCHAR(64),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0,
    CONSTRAINT uk_security_setting_key UNIQUE (setting_key)
);

INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'ipAllow', '', '后台IP白名单，逗号分隔，留空不启用' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'ipAllow');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'ratePerMinute', '120', '匿名请求每分钟上限，0表示不限' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'ratePerMinute');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'trustProxy', 'false', '是否信任X-Forwarded-For等代理头获取真实IP' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'trustProxy');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'authUsername', 'admin', '后台登录账号' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'authUsername');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'authPassword', 'admin123', '后台登录密码' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'authPassword');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'articleViewMode', 'SINGLE', '前台文章查看方式：SINGLE=单篇阅读，LIST=长页列表' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'articleViewMode');

INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiEnabled', 'true', '是否启用AI助手' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiEnabled');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiMode', 'mock', 'AI运行模式：mock=本地演示（无需Key），online=调用大模型API' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiMode');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiProvider', 'zhipu', '模型厂商备注，仅后台展示用' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiProvider');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiBaseUrl', 'https://open.bigmodel.cn/api/paas/v4/chat/completions', 'OpenAI兼容的对话接口地址' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiBaseUrl');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiApiKey', '', '大模型API Key，仅后端使用，不下发到前端' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiApiKey');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiModel', 'glm-4-flash', '模型名称，智谱GLM-Flash系列长期免费' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiModel');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiSystemPrompt', '你是企业知识库智能助手，回答简洁、准确、有条理。回答U9 ERP相关问题时优先依据知识库文档；不确定的内容如实说明，不要编造。', '系统提示词' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiSystemPrompt');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiTemperature', '0.7', '生成温度，0~2，越低越稳定' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiTemperature');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiMaxTokens', '1024', '单次回复最大token数' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiMaxTokens');

CREATE TABLE IF NOT EXISTS kb_knowledge_doc (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    title         VARCHAR(255) NOT NULL,
    file_name     VARCHAR(255),
    file_type     VARCHAR(32),
    file_path     VARCHAR(500),
    source_type   VARCHAR(32)  DEFAULT 'UPLOAD',
    summary       TEXT,
    tags          VARCHAR(500),
    status        VARCHAR(20)  DEFAULT 'READY',
    chunk_count   INT          DEFAULT 0,
    char_count    BIGINT       DEFAULT 0,
    error_msg     VARCHAR(1000),
    created_by    VARCHAR(64),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);

CREATE INDEX idx_kb_doc_status ON kb_knowledge_doc(status);
CREATE INDEX idx_kb_doc_deleted ON kb_knowledge_doc(deleted);

CREATE TABLE IF NOT EXISTS kb_knowledge_chunk (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    doc_id        BIGINT       NOT NULL,
    chunk_index   INT          NOT NULL,
    content       TEXT         NOT NULL,
    embedding     TEXT,
    char_count    INT          DEFAULT 0,
    revision      INT          DEFAULT 1,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);

CREATE INDEX idx_kb_chunk_doc ON kb_knowledge_chunk(doc_id);
CREATE INDEX idx_kb_chunk_deleted ON kb_knowledge_chunk(deleted);

CREATE TABLE IF NOT EXISTS kb_knowledge_faq (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    doc_id        BIGINT,
    question      VARCHAR(500) NOT NULL,
    answer        TEXT,
    source        VARCHAR(32)  DEFAULT 'AUTO',
    enabled       INT          DEFAULT 1,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);
CREATE INDEX idx_kb_faq_doc ON kb_knowledge_faq(doc_id);

CREATE TABLE IF NOT EXISTS kb_ai_feedback (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    session_id    VARCHAR(64),
    message_id    VARCHAR(64),
    question      TEXT,
    answer        TEXT,
    rating        INT,
    correction    TEXT,
    status        VARCHAR(20)  DEFAULT 'PENDING',
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);
CREATE INDEX idx_kb_feedback_status ON kb_ai_feedback(status);

ALTER TABLE kb_knowledge_doc ADD COLUMN session_id VARCHAR(64) NULL COMMENT '会话ID，为空表示全局知识库';
ALTER TABLE kb_knowledge_doc ADD COLUMN raw_file_path VARCHAR(500) NULL COMMENT '原始文件相对路径，用于在线预览';
CREATE INDEX idx_kb_doc_session ON kb_knowledge_doc(session_id);

INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'embeddingBaseUrl', 'https://api.siliconflow.cn/v1/embeddings', 'Embedding向量接口地址（OpenAI兼容）' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'embeddingBaseUrl');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'embeddingModel', 'BAAI/bge-m3', 'Embedding模型名称' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'embeddingModel');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'embeddingApiKey', '', 'Embedding接口Key，留空则复用对话API Key' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'embeddingApiKey');
