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
    content       LONGTEXT,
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

CREATE TABLE IF NOT EXISTS kb_knowledge_base (
    id                  BIGINT       PRIMARY KEY AUTO_INCREMENT,
    name                VARCHAR(200) NOT NULL,
    chunk_size          INT          DEFAULT 512,
    chunk_overlap       INT          DEFAULT 80,
    enable_parent_child BOOLEAN      DEFAULT FALSE,
    parent_chunk_size   INT          DEFAULT 4096,
    child_chunk_size    INT          DEFAULT 384,
    strategy            VARCHAR(32)  DEFAULT 'auto',
    vector_enabled      BOOLEAN      DEFAULT TRUE,
    keyword_enabled     BOOLEAN      DEFAULT TRUE,
    summary_enabled     BOOLEAN      DEFAULT TRUE,
    question_enabled    BOOLEAN      DEFAULT FALSE,
    question_count      INT          DEFAULT 3,
    rerank_enabled      BOOLEAN      DEFAULT TRUE,
    description         VARCHAR(1000),
    created_at          DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted             INT          DEFAULT 0
);
INSERT INTO kb_knowledge_base (name, description) SELECT '默认知识库', '系统默认知识库' WHERE NOT EXISTS (SELECT 1 FROM kb_knowledge_base WHERE name = '默认知识库');
ALTER TABLE kb_knowledge_doc ADD COLUMN kb_id BIGINT NULL COMMENT '知识库ID';
ALTER TABLE kb_knowledge_doc ADD COLUMN parse_status VARCHAR(32) DEFAULT 'completed';
ALTER TABLE kb_knowledge_doc ADD COLUMN enable_status VARCHAR(32) DEFAULT 'enabled';
ALTER TABLE kb_knowledge_doc ADD COLUMN summary_status VARCHAR(32) DEFAULT 'none';
ALTER TABLE kb_knowledge_doc ADD COLUMN pending_subtasks INT DEFAULT 0;
ALTER TABLE kb_knowledge_doc ADD COLUMN file_hash VARCHAR(128);
ALTER TABLE kb_knowledge_doc ADD COLUMN file_size BIGINT DEFAULT 0;
ALTER TABLE kb_knowledge_doc ADD COLUMN processed_at DATETIME;
ALTER TABLE kb_knowledge_doc ADD COLUMN custom_metadata TEXT;
ALTER TABLE kb_knowledge_chunk ADD COLUMN chunk_type VARCHAR(32) DEFAULT 'text';
ALTER TABLE kb_knowledge_chunk ADD COLUMN context_header TEXT;
ALTER TABLE kb_knowledge_chunk ADD COLUMN parent_chunk_id VARCHAR(64);
ALTER TABLE kb_knowledge_chunk ADD COLUMN pre_chunk_id VARCHAR(64);
ALTER TABLE kb_knowledge_chunk ADD COLUMN next_chunk_id VARCHAR(64);
ALTER TABLE kb_knowledge_chunk ADD COLUMN start_at INT DEFAULT 0;
ALTER TABLE kb_knowledge_chunk ADD COLUMN end_at INT DEFAULT 0;
ALTER TABLE kb_knowledge_chunk ADD COLUMN index_status VARCHAR(16) DEFAULT 'ready';
ALTER TABLE kb_knowledge_chunk ADD COLUMN is_enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE kb_knowledge_chunk ADD COLUMN flags INT DEFAULT 1;
ALTER TABLE kb_knowledge_chunk ADD COLUMN content_hash VARCHAR(64);
ALTER TABLE kb_knowledge_chunk ADD COLUMN source_locators TEXT;
ALTER TABLE kb_knowledge_chunk ADD COLUMN source_content TEXT;
CREATE INDEX idx_kb_chunk_parent ON kb_knowledge_chunk(parent_chunk_id);
CREATE INDEX idx_kb_chunk_type ON kb_knowledge_chunk(chunk_type);
CREATE INDEX idx_kb_chunk_index ON kb_knowledge_chunk(doc_id, chunk_index);
CREATE TABLE IF NOT EXISTS kb_knowledge_chunk_revision (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    chunk_id      BIGINT       NOT NULL,
    revision      INT          NOT NULL,
    content       TEXT,
    is_enabled    BOOLEAN      DEFAULT TRUE,
    editor_id     VARCHAR(64),
    edit_source   VARCHAR(32),
    edited_at     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_chunk_revision (chunk_id, revision)
);
ALTER TABLE kb_knowledge_faq ADD COLUMN chunk_id BIGINT NULL;
ALTER TABLE kb_knowledge_faq ADD COLUMN kb_id BIGINT NULL;
CREATE TABLE IF NOT EXISTS kb_processing_span (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    doc_id        BIGINT       NOT NULL,
    attempt       INT          NOT NULL,
    stage         VARCHAR(64),
    status        VARCHAR(32),
    detail        TEXT,
    started_at    DATETIME,
    ended_at      DATETIME,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_kb_span_doc ON kb_processing_span(doc_id, attempt);
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'ragRerankEnabled', '1', '是否启用检索重排序 1启用 0关闭' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'ragRerankEnabled');

INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'rerankProvider', 'model', '重排方式：model专用模型 llm对话打分 off关闭' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'rerankProvider');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'rerankModel', 'BAAI/bge-reranker-v2-m3', '重排模型名称' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'rerankModel');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'rerankBaseUrl', 'https://api.siliconflow.cn/v1/rerank', '重排接口地址' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'rerankBaseUrl');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'rerankApiKey', '', '重排接口Key，留空复用向量Key' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'rerankApiKey');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aguiTimeoutSeconds', '300', '单次对话超时秒数' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aguiTimeoutSeconds');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiRetry', '1', '模型调用失败重试次数' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiRetry');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'dailyTokenLimit', '0', '每日token上限，0不限' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'dailyTokenLimit');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'monthlyBudget', '0', '月度预算元，0不限' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'monthlyBudget');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'budgetAlertPercent', '80', '预算告警阈值百分比' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'budgetAlertPercent');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'sessionKeepCount', '0', '会话保留条数，0全部保留' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'sessionKeepCount');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'fallbackModels', '', '降级模型链，逗号分隔' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'fallbackModels');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'auditEnabled', '0', '是否记录AI请求审计日志' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'auditEnabled');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'maskEnabled', '0', '是否对输入输出脱敏' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'maskEnabled');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiAgentEnabled', '0', '是否启用Agent工具循环(需模型支持tool_calls)' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiAgentEnabled');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'aiAgentMaxRounds', '3', 'Agent工具循环最大轮次(1-5)' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'aiAgentMaxRounds');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'outboundHostAllowList', '', '出站域名白名单，逗号分隔，留空用内置默认' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'outboundHostAllowList');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'price.deepseek-chat.in', '2', 'deepseek-chat 每百万输入token单价元' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'price.deepseek-chat.in');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'price.deepseek-chat.out', '8', 'deepseek-chat 每百万输出token单价元' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'price.deepseek-chat.out');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'price.gpt-4o-mini.in', '1', 'gpt-4o-mini 每百万输入token单价元' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'price.gpt-4o-mini.in');
INSERT INTO kb_security_setting (setting_key, setting_value, remark) SELECT 'price.gpt-4o-mini.out', '4', 'gpt-4o-mini 每百万输出token单价元' WHERE NOT EXISTS (SELECT 1 FROM kb_security_setting WHERE setting_key = 'price.gpt-4o-mini.out');

CREATE TABLE IF NOT EXISTS kb_ai_usage (
    id                BIGINT        PRIMARY KEY AUTO_INCREMENT,
    request_id        VARCHAR(64),
    session_id        VARCHAR(64),
    source            VARCHAR(24)   NOT NULL,
    model             VARCHAR(128),
    prompt_tokens     INT           DEFAULT 0,
    completion_tokens INT           DEFAULT 0,
    total_tokens      INT           DEFAULT 0,
    elapsed_ms        BIGINT        DEFAULT 0,
    success           BOOLEAN       DEFAULT TRUE,
    cost              DECIMAL(18,6) DEFAULT 0,
    error             VARCHAR(512),
    created_at        DATETIME      DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_kb_usage_created ON kb_ai_usage(created_at);
CREATE INDEX idx_kb_usage_source ON kb_ai_usage(source, created_at);
CREATE INDEX idx_kb_usage_session ON kb_ai_usage(session_id);

ALTER TABLE kb_user ADD COLUMN tenant_id VARCHAR(64) NULL;
ALTER TABLE kb_knowledge_doc ADD COLUMN tenant_id VARCHAR(64) NULL;

CREATE TABLE IF NOT EXISTS kb_chat_session (
    id            VARCHAR(64)  PRIMARY KEY,
    visitor_id    VARCHAR(64)  NOT NULL,
    title         VARCHAR(200),
    created_at    BIGINT       DEFAULT 0,
    updated_at    BIGINT       DEFAULT 0,
    record_time   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);
CREATE INDEX idx_chat_session_visitor ON kb_chat_session(visitor_id, updated_at);

CREATE TABLE IF NOT EXISTS kb_chat_message (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    session_id    VARCHAR(64)  NOT NULL,
    msg_id        VARCHAR(64)  NOT NULL,
    role          VARCHAR(16),
    payload_json  MEDIUMTEXT,
    sort_no       INT          DEFAULT 0,
    msg_time      BIGINT       DEFAULT 0,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0
);
CREATE INDEX idx_chat_message_session ON kb_chat_message(session_id, sort_no, deleted);

CREATE TABLE IF NOT EXISTS kb_admin_user (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    username      VARCHAR(64)  NOT NULL,
    password_hash VARCHAR(128) NOT NULL,
    salt          VARCHAR(64)  NOT NULL,
    real_name     VARCHAR(100),
    role          VARCHAR(24)  NOT NULL DEFAULT 'READONLY',
    enabled       BOOLEAN      DEFAULT TRUE,
    builtin       BOOLEAN      DEFAULT FALSE,
    last_login_at DATETIME,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0,
    CONSTRAINT uk_admin_user UNIQUE (username)
);
CREATE INDEX idx_admin_user_role ON kb_admin_user(role, deleted);

CREATE TABLE IF NOT EXISTS kb_tenant (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    code          VARCHAR(64)  NOT NULL,
    name          VARCHAR(200) NOT NULL,
    description   VARCHAR(1000),
    enabled       BOOLEAN      DEFAULT TRUE,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    deleted       INT          DEFAULT 0,
    CONSTRAINT uk_tenant_code UNIQUE (code)
);
ALTER TABLE kb_knowledge_base ADD COLUMN tenant_id VARCHAR(64) NULL;

CREATE TABLE IF NOT EXISTS kb_ai_run (
    id            VARCHAR(64)   PRIMARY KEY,
    session_id    VARCHAR(64),
    visitor_id    VARCHAR(64),
    username      VARCHAR(64),
    role          VARCHAR(24),
    model         VARCHAR(128),
    status        VARCHAR(32)   NOT NULL DEFAULT 'running',
    prompt_tokens INT           DEFAULT 0,
    completion_tokens INT      DEFAULT 0,
    total_tokens  INT           DEFAULT 0,
    cost          DECIMAL(18,6) DEFAULT 0,
    elapsed_ms    BIGINT        DEFAULT 0,
    success       BOOLEAN       DEFAULT TRUE,
    error         VARCHAR(1024),
    created_at    DATETIME      DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE INDEX idx_ai_run_session ON kb_ai_run(session_id, created_at);
CREATE INDEX idx_ai_run_created ON kb_ai_run(created_at);

CREATE TABLE IF NOT EXISTS kb_ai_run_step (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    run_id        VARCHAR(64)  NOT NULL,
    step_index    INT          NOT NULL,
    step_type     VARCHAR(32)  NOT NULL,
    name          VARCHAR(128),
    args_json     MEDIUMTEXT,
    result_json   MEDIUMTEXT,
    ok            BOOLEAN      DEFAULT TRUE,
    error         VARCHAR(1024),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ai_run_step_run ON kb_ai_run_step(run_id, step_index);


CREATE TABLE IF NOT EXISTS kb_file_approval (
    id            VARCHAR(64)   PRIMARY KEY,
    run_id        VARCHAR(64)   NOT NULL,
    tool_call_id  VARCHAR(64),
    tool_name     VARCHAR(128),
    op            VARCHAR(32),
    path          VARCHAR(500),
    args_json     MEDIUMTEXT,
    operator      VARCHAR(64),
    status        VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    reject_reason VARCHAR(512),
    approved_by   VARCHAR(64),
    approved_at   DATETIME,
    created_at    DATETIME      DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE INDEX idx_file_approval_run ON kb_file_approval(run_id, status);
CREATE INDEX idx_file_approval_status ON kb_file_approval(status);


CREATE TABLE IF NOT EXISTS kb_ai_memory (
    id            VARCHAR(64)   PRIMARY KEY,
    principal     VARCHAR(128)  NOT NULL,
    kind          VARCHAR(32)   DEFAULT 'fact',
    title         VARCHAR(255),
    content       TEXT,
    hit_count     INT           DEFAULT 0,
    enabled       INT           DEFAULT 1,
    last_used_at  DATETIME,
    created_at    DATETIME      DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE INDEX idx_ai_memory_principal ON kb_ai_memory(principal, enabled);

CREATE TABLE IF NOT EXISTS kb_ai_scheduled_task (
    id           VARCHAR(64)  PRIMARY KEY,
    name         VARCHAR(255),
    prompt       TEXT,
    principal    VARCHAR(128),
    frequency    VARCHAR(16)  DEFAULT 'DAILY',
    run_time     VARCHAR(8),
    day_of_week  INT,
    enabled      INT          DEFAULT 1,
    last_run_at  DATETIME,
    last_status  VARCHAR(16),
    last_result  TEXT,
    next_run_at  DATETIME,
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE INDEX idx_ai_scheduled_next ON kb_ai_scheduled_task(enabled, next_run_at);

CREATE TABLE IF NOT EXISTS kb_ai_eval_case (
    id                 VARCHAR(64)  PRIMARY KEY,
    name               VARCHAR(255),
    question           TEXT,
    expected_keywords  VARCHAR(1024),
    forbidden_keywords VARCHAR(1024),
    expected_tool      VARCHAR(128),
    category           VARCHAR(64),
    enabled            INT          DEFAULT 1,
    created_at         DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS kb_ai_eval_result (
    id            BIGINT       PRIMARY KEY AUTO_INCREMENT,
    batch_id      VARCHAR(64)  NOT NULL,
    case_id       VARCHAR(64),
    case_name     VARCHAR(255),
    question      TEXT,
    answer        MEDIUMTEXT,
    passed        BOOLEAN      DEFAULT FALSE,
    hit_keywords  VARCHAR(1024),
    miss_keywords VARCHAR(1024),
    tools_used    VARCHAR(1024),
    tool_matched  BOOLEAN,
    elapsed_ms    BIGINT,
    error         VARCHAR(1024),
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_ai_eval_result_batch ON kb_ai_eval_result(batch_id);
