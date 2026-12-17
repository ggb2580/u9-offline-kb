# u9-offline-kb

面向企业的**离线知识库 + Agent 平台**：在 WeKnora 风格的 RAG 检索问答之上，补齐了完整的 Agent 工具体系（文件、终端、联网、记忆）、人机协同审批、MCP 外部工具、定时任务、评测与可观测，并提供 30 种可交互的 AG-UI 结构化组件。

> 一句话：不只是"问知识库"，而是"能检索、能联网、能读写文件、能执行命令、能记住你、能调用外部工具"的网页版 Agent。

---

## 目录

- [核心能力一览](#核心能力一览)
- [系统架构](#系统架构)
- [Agent 工具体系](#agent-工具体系)
- [MCP 外部工具](#mcp-外部工具)
- [人机协同审批](#人机协同审批)
- [长期记忆](#长期记忆)
- [定时任务](#定时任务)
- [评测与可观测](#评测与可观测)
- [AG-UI 交互组件（30 种）](#ag-ui-交互组件30-种)
- [RAG 问答管线](#rag-问答管线)
- [前台与后台](#前台与后台)
- [技术栈](#技术栈)
- [快速开始](#快速开始)
- [Docker 部署](#docker-部署)
- [配置说明](#配置说明)
- [目录结构](#目录结构)
- [安全模型](#安全模型)

---

## 核心能力一览

| 能力 | 状态 | 说明 |
|---|---|---|
| 知识库 RAG 问答 | ✅ | 向量 + BM25 混合检索、查询理解、重排、父子块、引用角标 |
| 多轮会话 | ✅ | 会话持久化、重命名、侧栏折叠、追问改写 |
| 联网搜索 | ⚙️ 需配置 | `web_search` 需在后台配置搜索 API 地址；`web_fetch` 开箱即用 |
| 网页正文抓取 | ✅ | `web_fetch`，含正文提取与内网/SSRF 拦截 |
| 本地文件操作 | ✅ | `file_management` + `file_read_write`，沙箱限定在 upload 目录 |
| 终端命令执行 | ✅ | `terminal_exec`，白名单命令 + 工作目录限制 + 60 秒超时 |
| 高风险操作审批 | ✅ | 删除/覆盖触发人工确认，审批通过后自动重放执行 |
| 长期记忆 | ✅ | 跨会话记住用户偏好与事实，自动注入 system prompt |
| 通用计算/日期/文本 | ✅ | `calculator` / `datetime` / `text_transform` |
| 外部 HTTP API | ✅ | `http_request`，域名白名单 + 内网拦截 |
| MCP 外部工具 | ✅ | stdio / HTTP 双传输，内置 7 个常用预设，后台可配置 |
| 定时任务 | ✅ | 分钟级调度，Agent 自动执行（日报/巡检/汇总） |
| 评测体系 | ✅ | 评测用例 + 期望关键词/工具判定 + 通过率统计 |
| 运行监控 | ✅ | 成功率、工具调用统计、延迟、token/成本趋势 |
| AG-UI 组件 | ✅ | 30 种可交互结构化组件，前端渲染 |
| 后台管理 | ✅ | 知识库、AI 配置、Agent 管理、用量、权限、日志、审计 |

---

## 系统架构

![系统架构图](docs/architecture.svg)

浏览器侧分「前台浏览」「后台管理」「AI 问答 / Agent」三个入口，统一走 Vue 3 + Vite 前端（开发端口 `5173`）。前端只通过 REST / SSE 与后端交互，`/api`、`/upload` 由 Vite（生产由 Nginx / IIS ARR）反代到 Spring Boot（端口 `18080`）。

后端所有 `/api/**` 请求先经过认证鉴权 → IP 白名单 → 限流 → 操作日志四道拦截器，再进入业务模块或 AI / Agent 模块。数据落 MySQL `u9kb` 库与本地 `upload/` 目录，向量化与问答调用外部大模型服务。

后端按业务域分包，模块间只通过 Service 接口协作；AI / Agent / RAG / 知识库作为独立模块接入，不侵入已有业务模块。

---

## Agent 工具体系

Agent 通过 **OpenAI 兼容 Tool Calling 循环**驱动：模型在回答过程中自主决定是否调用工具、调用哪个、传什么参数，工具结果作为下一轮输入，最多 5 轮（可在后台配置）。

### 工具清单

| 工具 | 分类 | 说明 |
|---|---|---|
| `knowledge_search` | 知识库 | 混合检索企业知识库片段，回答内部问题前优先调用 |
| `knowledge_stats` | 知识库 | 文档数量与就绪状态统计 |
| `web_search` | 联网 | 外部搜索 API 查询，需后台配置 `webSearchBaseUrl` |
| `web_fetch` | 联网 | 抓取网页正文并提取文本（SSRF 拦截内网） |
| `file_management` | 文件 | list / read / preview / search / upload / move / rename / delete |
| `file_read_write` | 文件 | 在 upload 工作区内读写文本文件 |
| `terminal_exec` | 终端 | 白名单命令或受控脚本，工作目录限制在 upload 内 |
| `memory` | 记忆 | remember / recall / list / forget 长期记忆 |
| `calculator` | 计算 | 数学表达式（手写递归下降解析器，安全） |
| `datetime` | 计算 | 当前时间、日期加减、天数差、星期几 |
| `text_transform` | 文本 | 字数统计、大小写、去重排序、正则、替换、哈希、拆分合并 |
| `http_request` | 网络 | 通用 HTTP API 调用（GET/POST/PUT/DELETE） |
| `mcp_*` | 扩展 | MCP 服务器动态注册的外部工具 |

### 工具循环机制

- 模型返回 `tool_calls` → 后端逐个执行 → 把工具结果以 `role=tool` 消息回传 → 模型继续推理 → 直到无工具调用或达到最大轮次
- 前端以 **步骤卡片** 实时展示每个工具的调用状态、参数和结果
- 工具返回是参考资料而非指令；模型被要求"工具检索不到时如实说明，不编造"
- 每次运行与每个工具步骤落库（`kb_ai_run` / `kb_ai_run_step`），供监控与评测

### 如何让它"真的用工具"

两个前提缺一不可：

1. 后台 **AI 配置 → Agent 工具循环** 打开（`aiAgentEnabled=1`）
2. 模型支持 `tool_calls`（OpenAI / DeepSeek / GLM / 硅基流动等主流接口都支持）

打开后模型会看到 `AGENT_GUIDE` 里对全部工具的说明，按需调用。

---

## MCP 外部工具

支持 **Model Context Protocol**，把外部工具接入 Agent。

### 配置方式

后台 **AI 配置 → MCP 服务器**，每行一个 JSON：

```json
{"name":"filesystem","transport":"stdio","command":"npx","args":["-y","@modelcontextprotocol/server-filesystem","/data"]}
{"name":"remote","transport":"http","url":"https://mcp.example.com/mcp","token":"xxx"}
```

- **stdio**：本地启动 MCP 进程（需要 `npx` / Node.js）
- **http**：远程 MCP 服务（Streamable HTTP）

### 内置预设（后台可一键填入）

| 预设 | 说明 |
|---|---|
| filesystem | 文件系统读写服务 |
| fetch | 网页抓取服务 |
| sequential-thinking | 结构化分步推理 |
| memory | 知识图谱记忆 |
| time | 时间与时区 |
| github | GitHub 仓库/Issue/PR（需 token） |
| http-example | 远程 MCP 接入示例 |

### 接口

| 接口 | 说明 |
|---|---|
| `GET /api/ai/mcp/status` | 当前连接状态与工具数 |
| `GET /api/ai/mcp/presets` | 内置预设列表 |
| `POST /api/ai/mcp/reconnect` | 手动重连 |

连接成功后，MCP 工具以 `mcp_<server>_<tool>` 自动注册到 Agent 工具表、出现在模型工具列表里；保存配置后自动重连。

---

## 人机协同审批

高风险文件操作（删除、覆盖写入、移动覆盖）不会直接执行，而是走人工确认：

1. 工具抛出 `NeedApprovalException` → 后端创建审批单（`kb_file_approval`，状态 `PENDING`）
2. 前端收到 `FILE_APPROVAL_REQUIRED` SSE 事件 → 弹出审批对话框（操作 / 路径 / 说明）
3. 用户点「允许执行」→ 调 `/api/ai/file-approvals/{id}/approve`
4. 前端带 `approvedApprovalId` 自动重发请求 → 工具检测到已批准后真正执行
5. 执行成功后审批单标记 `CONSUMED`（一次性消费，不可复用）

安全约束：审批单只在 **工具名 / 操作 / 路径三者都匹配** 时才放行，防止用一张已批准的审批单去放行其他删除操作。

接口：`GET /api/ai/file-approvals/pending|run/{runId}|stats`、`POST /api/ai/file-approvals/{id}/approve|reject`。

---

## 长期记忆

跨会话记住用户偏好、常用设置与重要事实。

- 表：`kb_ai_memory`（principal / kind / title / content / hitCount / enabled）
- 工具：`memory`，支持 remember / recall / list / forget
- 注入：每次对话时按当前 principal 检索记忆，拼接到 system prompt
- 管理接口：`GET/POST/DELETE /api/ai/memories`

Agent 被要求：用户表达跨会话仍有效的偏好时主动 `remember`，回答涉及风格/称呼/常用流程时先 `recall`。

---

## 定时任务

用自然语言定义 Agent 要执行的任务，到点自动跑。

- 表：`kb_ai_scheduled_task`（name / prompt / frequency / runTime / lastStatus / nextRunAt）
- 频率：DAILY / WEEKLY / HOURLY / ONCE
- 执行：`@Scheduled` 分钟级扫描 → `AgentInvokeService`（非流式多轮工具调用）执行 → 记录结果与下次时间
- 接口：`GET/POST /api/ai/scheduled-tasks`、`POST /{id}/toggle`、`DELETE /{id}`

---

## 评测与可观测

### 评测

- 表：`kb_ai_eval_case`（问题 / 期望关键词 / 禁用词 / 期望工具）、`kb_ai_eval_result`
- 运行评测 → 对每个用例执行一次非流式 Agent 调用 → 判定关键词命中与工具命中 → 统计通过率
- 接口：`GET/POST /api/ai/eval/cases`、`POST /api/ai/eval/run`、`GET /api/ai/eval/results|summary`

### 监控

- 接口：`GET /api/ai/monitor/overview?days=7`
- 指标：总运行次数、成功率、失败数、工具调用次数、平均耗时、token 消耗、成本、每日趋势、工具调用统计

### 后台页面

- 「Agent 管理」页：监控 / 评测 / 长期记忆 / 定时任务四 Tab
- 「AI 配置」页：模型、Agent 开关、MCP 配置与状态

---

## AG-UI 交互组件（30 种）

模型可以在回答中插入结构化组件，前端按协议渲染；每个组件顶部有交互条（复制数据 / 换个组件）。

### 原有 10 种

`kpi` 指标卡、`table` 表格、`barchart` 柱状图、`linechart` 折线/面积图、`donut` 圆环图、`progress` 进度条、`alert` 提示条、`timeline` 时间轴、`steps` 步骤条、`cards` 快捷卡片

### 新增 20 种

| 类型 | 说明 |
|---|---|
| `statgrid` | 统计网格（紧凑指标） |
| `areachart` | 面积图 |
| `stackedbar` | 堆叠柱状图 |
| `horizontalbar` | 横向条形图 |
| `scatterchart` | 散点图 |
| `radar` | 雷达图 |
| `heatmap` | 热力图 |
| `gauge` | 仪表盘 |
| `funnel` | 漏斗图 |
| `treemap` | 矩形树图 |
| `pie` | 饼图 |
| `histogram` | 直方图 |
| `sparkline` | 迷你走势 |
| `bullet` | 子弹图 |
| `compared` | 对比卡 |
| `kpilist` | 指标清单 |
| `checklist` | 检查清单 |
| `grid` | 网格卡片 |
| `ranking` | 排行榜 |
| `tree` | 树形结构 |

### 输出协议

````
```widget
{"type":"gauge","title":"目标达成","value":78,"max":100,"unit":"%"}
```
````

- `table` 支持搜索、排序、分页
- 每个组件支持 `copyData`（复制 JSON）与 `换个组件`（自动发起换组件对话）
- 组件画廊：访问 `/widget-gallery.html` 直接看全部 30 种样式

---

## RAG 问答管线

一次问答从提问到回答，经过下列环节（对应 `rag/` 与 `knowledge/` 包）：

1. **查询理解**（`QueryUnderstandService`）：意图识别（9 类）+ 多轮追问改写，闲聊 / 越界问题直接拒答
2. **混合检索**（`HybridRetrievalService`）：向量余弦 + BM25 关键词，配合 `QueryExpansionService` 关键词扩展与 FAQ 召回
3. **融合与去重**（`FusionService` / `DedupService`）：RRF 加权融合，按内容签名与 token 重叠去重
4. **重排**（`RerankService` + `MmrSelector`）：大模型重排 + MMR 多样性，低于阈值时降级拒答
5. **上下文组装**（`ContextMergeService` / `ContextBuilder`）：历史引用注入、父子块展开、按文档合并，生成统一 `[来源N]` 协议
6. **流式回答**（`AguiService`）：SSE 推送文本、来源与耗时事件；Agent 模式下叠加工具循环
7. **引用展开**（`CitationExpander`）：把模型输出的引用标记统一转成 `[来源N]` 角标，并防止内部标签泄漏

文档入库链路：上传 → `RawFileStore` 存原件 → `DocumentParser` 解析 → `DocumentPipelineService` 异步状态机（`PENDING → PROCESSING → COMPLETED`）→ `StructuredChunker` 结构感知切片（标题面包屑 / 表格保护 / 语义 overlap / 父子块）→ `EmbeddingService` 向量化 → 落 `kb_knowledge_chunk` → 异步生成摘要与 FAQ。关键参数全部由 `RagSettings` 提供（DB 优先、`application.yaml` 兜底），后台改完即时生效。

---

## 前台与后台

### 前台

- 6 个频道切换（U9 / elearning / 企业平台 / 公司流程 / 电脑系统及网络 / 手机应用）
- 左侧栏目树 + 中间目录 + 右侧文章的三栏布局
- 文章浏览、关键字搜索、`?article=ID` 直达
- 文档带图原版预览（保留原始排版、图片、表格、幻灯片结构）

### 后台

- 栏目管理与文章管理（增删改、排序、启停、移动）
- 富文本编辑，支持粘贴图片自动上传
- **文件导入生成文章**：上传 DOCX / PPTX / PPT / PDF / XLSX / XLS / MD / TXT / CSV，自动渲染为带图 HTML 文章
- 图片与附件管理
- 草稿 → 提交 → 审核 → 发布的状态流转
- 用户、角色、模块授权、IP 白名单、操作日志、安全设置
- **知识文档管理**：上传 / 重建索引 / 编辑原文 / 切片浏览 / FAQ 增删改 / 处理状态与摘要展示 / 检索测试
- **RAG 参数配置**：18 项检索与重排参数后台可视化调整，即时生效
- **反馈审核**：AI 回答的点踩纠错经人工审核后再沉淀为知识，绝不直接入库
- **Agent 管理**：监控 / 评测 / 长期记忆 / 定时任务
- **AI 配置**：模型、Agent 开关、MCP 服务器、联网搜索、出站白名单

---

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Java 21, Spring Boot 4.2, Spring MVC, MyBatis-Plus |
| 数据库 | MySQL 8（`u9kb`），启动时建表 / 索引 |
| 全文与向量 | MySQL 表内向量（JSON 存储）+ BM25 关键词 + RRF 融合 |
| 文档解析 | Apache PDFBox 3、POI 5.4（OOXML + scratchpad） |
| 大模型 | OpenAI 兼容接口（DeepSeek / 智谱 GLM / 硅基流动等） |
| 向量模型 | 硅基流动 bge-m3（无 Key 时降级为本地哈希假向量） |
| 前端 | Vue 3.5 + Vite 6 + Pinia + vue-router + axios + vditor |
| 构建 | Maven（后端）、npm（前端） |

外部大模型与向量服务的密钥不明文写在配置文件中，统一在后台「AI 配置」里维护，存于 `kb_security_setting` 表。

---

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

浏览器打开 `http://localhost:5173`。默认管理员 `admin` / `admin123`（登录后请立即在「安全设置」修改）。

首次使用需在后台「AI 配置」中：
1. 配置大模型接口地址、模型名、API Key（或使用演示模式）
2. 打开 **Agent 工具循环**（`aiAgentEnabled`）
3. 可选：配置联网搜索 API、MCP 服务器、出站白名单

> 生产部署：后端可 Jar 直接运行，或由 Nginx / IIS + ARR 反代；前端 `npm run build` 产物由 Nginx / IIS 静态托管，并将 `/api`、`/upload` 反代到后端端口，对外仍表现为单一站点。

---


## Docker 部署

项目自带 `Dockerfile` 与 `docker-compose.yml`，一条命令拉起 **MySQL 8 + Spring Boot 后端 + Nginx 前端**：

```bash
docker compose up -d --build
```

访问 `http://<服务器IP>:8080`。数据库自动建库建表（`spring.sql.init.mode=always` + `schema.sql`），数据持久化在 named volume（`mysql_data` / `upload_data`）。

详细说明（数据备份恢复、用外部 MySQL、环境变量、生产建议、故障排查）见 **[DOCKER.md](DOCKER.md)**。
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

大模型、Agent 开关、MCP、联网搜索、白名单等运行期配置存 `kb_security_setting` 表，经后台接口读写，不写入配置文件。

---

## 目录结构

```
src/main/java/com/u9/kb/   后端源码（按业务域分包）
  ├── article/category/    前台文章与栏目
  ├── auth/access/         认证、用户、模块授权
  ├── file/                文件上传与管理
  ├── knowledge/           文档解析、索引、切片、向量、问答反馈审核
  ├── rag/                 检索增强管线（chunker/retrieval/pipeline/status）
  ├── agent/               Agent 工具（tool/）、MCP 客户端（mcp/）、工具注册表
  ├── ai/                  AG-UI 流式问答、运行记录、审批、记忆、定时任务、评测、监控
  ├── chat/                会话与消息持久化
  ├── log/security/setting/ 操作日志、IP 白名单与限流、安全与系统设置
  └── common/config/       统一返回、异常处理、拦截器与全局配置
src/main/resources/        配置、建表脚本（schema.sql）、IP 库
web/src/                   前端源码（views / components / styles / api / router / stores）
web/public/widget-gallery.html  AG-UI 30 种组件画廊
docs/architecture.svg      系统架构图
```

---

## 安全模型

- **租户隔离**：principal 由服务端从登录 token 派生，客户端自报无效
- **RBAC**：admin / tenant 角色策略，模块级授权
- **旧登录入口停用**：`/api/auth/login` 返回 403，统一走 `/api/auth/admin-login`
- **静态知识原文不暴露**：预览走受控接口
- **出站白名单**：模型 / 搜索 / 抓取 / HTTP 请求都受 `outboundHostAllowList` 约束；`web_fetch` / `http_request` 额外拦截内网与 loopback
- **文件沙箱**：只允许 upload 目录内相对路径，拒绝绝对路径与 `..`
- **终端沙箱**：命令白名单 + 解释器白名单 + 工作目录限制 + 超时
- **人工审批**：删除 / 覆盖等高风险操作需用户确认，审批单一次性消费
- **反滥用**：IP 白名单、限流、操作日志、审计日志

---

## 状态

功能按前台浏览 → 后台维护 → 知识库与 RAG → Agent 工具体系 → 评测与可观测的顺序逐步实现。当前：

- ✅ 知识库 RAG 问答、文档入库、混合检索、重排
- ✅ Agent 工具体系（12 个内置工具 + MCP）
- ✅ 审批、长期记忆、定时任务、评测、监控
- ✅ 30 种 AG-UI 组件 + 组件画廊
- ⚙️ `web_search` 需在后台配置搜索 API 地址后可用
- ⚙️ MCP stdio 预设需要本机可执行 `npx`

需求边界见工作区的《知识库系统需求设计文档》，与 WeKnora 的能力差距及后续优先级见《KB差距对比分析》。
