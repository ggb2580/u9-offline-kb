# u9-offline-kb

U9 知识库离线版——对原 ASP.NET WebForms 知识库站点的独立复刻。保留前台三栏浏览体验，配套可自主维护的后台，并在其上构建了一套可迭代的企业级 RAG 问答系统。

## 目录

- [背景](#背景)
- [系统架构](#系统架构)
- [功能](#功能)
- [技术栈](#技术栈)
- [RAG 问答管线](#rag-问答管线)
- [快速开始](#快速开始)
- [配置说明](#配置说明)
- [目录结构](#目录结构)
- [状态](#状态)

## 背景

原站点基于 ASP.NET WebForms + jQuery EasyUI，内容依赖服务端回发，难以离线自持与维护。本项目重建前台浏览体验、将文章与图片完整本地化，并逐步演进出三个层面：

1. **内容层**：栏目 / 文章 / 图片的可维护后台，替代原站点的服务端回发；
2. **知识层**：把 Word / PPT / PDF / Excel / Markdown 等文档解析、切片、向量化入库，作为问答的事实来源；
3. **问答层**：对标腾讯 WeKnora 重构的 RAG 管线，结合大模型流式输出，给出带来源引用的回答。

"工作区交接"目录下 700 余份 U9 操作手册已导入知识库，前台按真实目录重建为带图原版预览。

## 系统架构

![系统架构图](docs/architecture.svg)

浏览器侧分前台浏览、后台管理、AI 问答三个入口，统一走 Vue 3 + Vite 前端（开发端口 `5173`）。前端仅通过 REST API 与后端交互，`/api`、`/upload` 经 Vite（生产环境由 Nginx / IIS ARR）反向代理到 Spring Boot 服务（端口 `18080`）。后端所有 `/api/**` 请求先经过认证鉴权、IP 白名单、限流、操作日志四道拦截器，再进入业务模块或 AI / RAG 模块。数据落在 MySQL `u9kb` 库与本地 `upload/` 目录，向量化与问答则调用外部大模型服务。

后端按业务域解耦分包，模块间只通过 Service 接口协作；AI、RAG、知识库作为独立模块接入，不改动已有业务模块。

## 功能

### 前台

- 6 个频道切换（U9 / elearning / 企业平台 / 公司流程 / 电脑系统及网络 / 手机应用）
- 左侧栏目树 + 中间目录 + 右侧文章的经典三栏布局
- 文章浏览、关键字搜索、`?article=ID` 直达
- 文档带图原版预览（解析结果保留原始排版、图片、表格、幻灯片结构）

### 后台

- 栏目管理与文章管理（增删改、排序、启停、移动）
- 富文本编辑，支持粘贴图片自动上传
- **文件导入生成文章**：上传 DOCX / PPTX / PPT / PDF / XLSX / XLS / MD / TXT / CSV，自动渲染为带图 HTML 文章，可选建栏目、发布、同步进知识库
- 图片与附件管理
- 草稿 → 提交 → 审核 → 发布的状态流转
- 用户、角色、模块授权、IP 白名单、操作日志、安全设置
- **知识文档管理**：上传 / 重建索引 / 编辑原文 / 切片浏览 / FAQ 增删改 / 处理状态与摘要展示 / 检索测试
- **RAG 参数配置**：18 项检索与重排参数后台可视化调整，即时生效
- **反馈审核**：AI 回答的点踩纠错经人工审核后再沉淀为知识，绝不直接入库

### AI 助手

- 基于 AG-UI 协议的 SSE 流式问答，展示回答耗时与来源引用角标 `[来源N]`
- 同一会话多文件上传，检索按会话隔离
- 来源卡片在线预览（原版渲染页 / PDF / 图片 / 原文下载）
- 多轮追问的查询改写、意图识别与拒答兜底
- 模型可按需输出 10 种交互组件（指标卡 / 表格 / 柱状图 / 折线图 / 环图 / 进度条 / 提示 / 时间轴 / 步骤 / 卡片），由前端按协议渲染
- 会话侧栏可折叠、重命名、删除

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Java 21, Spring Boot 4.2, Spring MVC, MyBatis-Plus |
| 数据库 | MySQL 8（`u9kb`），启动时建表 / 索引 |
| 全文与向量 | MySQL 表内向量（JSON 存储）+ BM25 关键词 + RRF 融合 |
| 文档解析 | Apache PDFBox 3、POI 5.4（OOXML + scratchpad） |
| 大模型 | 智谱 GLM（问答与重排，OpenAI 兼容流式接口） |
| 向量模型 | 硅基流动 bge-m3（无 Key 时降级为本地哈希假向量） |
| 前端 | Vue 3.5 + Vite 6 + Pinia + vue-router + axios + vditor |
| 构建 | Maven（后端）、npm（前端） |

外部大模型与向量服务的密钥不明文写在配置文件中，统一在后台「安全设置」里维护，存于 `kb_security_setting` 表。

## RAG 问答管线

一次问答从提问到回答，经过下列环节（对应 `rag/` 与 `knowledge/` 包）：

1. **查询理解**（`QueryUnderstandService`）：意图识别（9 类）+ 多轮追问改写，闲聊 / 越界问题直接拒答；
2. **混合检索**（`HybridRetrievalService`）：向量余弦 + BM25 关键词，配合 `QueryExpansionService` 关键词扩展与 FAQ 召回；
3. **融合与去重**（`FusionService` / `DedupService`）：RRF 加权融合，按内容签名与 token 重叠去重；
4. **重排**（`RerankService` + `MmrSelector`）：大模型重排 + MMR 多样性，低于阈值时降级拒答；
5. **上下文组装**（`ContextMergeService` / `ContextBuilder`）：历史引用注入、父子块展开、按文档合并，生成统一 `[来源N]` 协议；
6. **流式回答**（`AguiService`）：SSE 推送文本、来源与耗时事件；
7. **引用展开**（`CitationExpander`）：把模型输出的引用标记统一转成 `[来源N]` 角标，并防止内部标签泄漏。

文档入库链路：上传 → `RawFileStore` 存原件 → `DocumentParser` 解析 → `DocumentPipelineService` 异步状态机（`PENDING → PROCESSING → COMPLETED`）→ `StructuredChunker` 结构感知切片（标题面包屑 / 表格保护 / 语义 overlap / 父子块）→ `EmbeddingService` 向量化 → 落 `kb_knowledge_chunk` → 异步生成摘要与 FAQ。关键参数全部由 `RagSettings` 提供（DB 优先、`application.yaml` 兜底），后台改完即时生效。

## 快速开始

要求 JDK 21+、Maven、Node.js、MySQL 8。

```bash
# 1. 准备数据库：创建 u9kb 库，应用启动时自动建表
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS u9kb DEFAULT CHARACTER SET utf8mb4;"

# 2. 构建并运行后端（默认 :18080）
./mvnw clean package
java -jar target/u9-offline-kb-0.0.1-SNAPSHOT.jar

# 3. 运行前端（开发模式 :5173，/api 与 /upload 自动代理到 18080）
cd web
npm install
npm run dev
```

浏览器打开 `http://localhost:5173`。首次使用在后台「安全设置」中配置大模型与向量服务的地址和密钥；未配置向量 Key 时使用本地哈希假向量，功能可跑通但检索质量有限。

> 生产部署：后端可 Jar 直接运行，或由 Nginx / IIS + ARR 反代；前端 `npm run build` 产物由 Nginx / IIS 静态托管，并将 `/api`、`/upload` 反代到后端端口，对外仍表现为单一站点。

## 配置说明

`src/main/resources/application.yaml` 中的主要配置项：

| 配置 | 说明 |
|---|---|
| `spring.datasource` | MySQL 连接（`u9kb`），默认本机 `3306` |
| `spring.sql.init` | 启动时执行 `schema.sql`，`continue-on-error` 容忍重复建索引 |
| `server.port` | 后端端口，默认 `18080` |
| `upload.dir` / `upload.base-url` | 上传文件本地目录与静态访问前缀（`/upload`） |
| `auth.token-ttl-hours` | 登录令牌有效期（小时） |
| `rag.*` | 18 项切片 / 检索 / 重排默认参数（后台可覆盖） |

大模型、向量服务与重排开关等敏感 / 运行期配置存 `kb_security_setting` 表，经后台接口读写，不写入配置文件。

## 目录结构

```
src/main/java/com/u9/kb/   后端源码（按业务域分包）
  ├── article/category/    前台文章与栏目
  ├── auth/access/         认证、用户、模块授权
  ├── file/                文件上传与管理
  ├── knowledge/           文档解析、索引、切片、向量、问答反馈审核
  ├── rag/                 检索增强管线（chunker/retrieval/pipeline/status）
  ├── ai/                  AG-UI 流式问答与交互组件
  ├── log/security/setting/ 操作日志、IP 白名单与限流、安全与系统设置
  └── common/config/       统一返回、异常处理、拦截器与全局配置
src/main/resources/        配置、建表脚本、IP 库
web/src/                   前端源码（views / components / api / router / stores）
docs/architecture.svg      系统架构图
```

## 状态

功能按前台浏览 → 后台维护 → 知识库与 RAG → AI 问答的顺序逐步实现，当前前三层与 AI 问答主体均已落地并实测。需求边界见工作区的《知识库系统需求设计文档》，与 WeKnora 的能力差距及后续优先级见《KB差距对比分析》。
