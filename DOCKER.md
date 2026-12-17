# Docker 部署指南

本项目提供 `Dockerfile` 与 `docker-compose.yml`，一条命令拉起完整环境：

- **mysql**：MySQL 8（数据存 named volume）
- **backend**：Spring Boot 后端（Jar，端口 18080，仅本机暴露）
- **frontend**：Nginx（托管 Vue 前端 + 反代 /api、/upload，对外 8080）

访问入口：`http://<服务器IP>:8080`

---

## 1. 前置要求

- Docker（含 docker compose v2，`docker compose version` 可用）
- 服务器可访问外网（拉镜像、调用大模型 API）
- 2GB+ 内存（MySQL + JVM 至少）

## 2. 一键启动

```bash
# 进入项目根目录
cd u9-offline-kb

# 首次构建并启动（-d 后台运行）
docker compose up -d --build

# 查看状态（等待 mysql 变 healthy、容器都 running）
docker compose ps

# 查看日志
docker compose logs -f backend
```

启动完成后打开 `http://<服务器IP>:8080`。

**首次使用**：
1. 用默认管理员登录：`admin` / `admin123`（登录后立即在「安全设置」改密码）
2. 进入后台「AI 配置」，填大模型接口地址 + API Key / 模型名
3. **打开「Agent 工具循环」开关**（`aiAgentEnabled`），否则 Agent 工具不生效
4. 如需联网搜索，填写 `webSearchBaseUrl`（并确保域名在出站白名单）

## 3. 数据库怎么处理

### 3.1 自动建库、自动建表

- **建库**：compose 里 mysql 的 `MYSQL_DATABASE=u9kb` 会自动创建 `u9kb` 库。
- **建表**：项目 `spring.sql.init.mode=always` + `schema.sql` 会在**后端每次启动时自动建表/建索引**（`CREATE TABLE IF NOT EXISTS`，重复执行安全）。所以首次启动不用手动执行 SQL。

### 3.2 数据持久化

- MySQL 数据存在 named volume `mysql_data`（`docker compose down` 不会删；`docker compose down -v` 才会删）。
- 上传文件存在 named volume `upload_data`（挂载到 backend 的 `/app/upload`）。

### 3.3 数据备份 / 恢复

```bash
# 备份数据库
docker exec u9kb-mysql mysqldump -uroot -p<密码> --single-transaction u9kb > u9kb_$(date +%F).sql

# 恢复
docker exec -i u9kb-mysql mysql -uroot -p<密码> u9kb < u9kb_2026-01-01.sql

# 备份上传文件
docker run --rm -v u9-offline-kb_upload_data:/data -v $(pwd):/backup alpine \
  tar czf /backup/upload_$(date +%F).tar.gz -C /data .
```

### 3.4 用外部已有 MySQL（不用容器自带）

如果公司已有 MySQL，把 `docker-compose.yml` 里的 `mysql` 服务去掉，并修改 `backend` 的环境变量：

```yaml
environment:
  SPRING_DATASOURCE_URL: jdbc:mysql://192.168.1.10:3306/u9kb?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
  SPRING_DATASOURCE_USERNAME: your_user
  SPRING_DATASOURCE_PASSWORD: your_pwd
```

然后在外部 MySQL 里先 `CREATE DATABASE u9kb DEFAULT CHARACTER SET utf8mb4;`，后端启动会自动建表。记得把 `depends_on: mysql` 一并删掉。

### 3.5 换 MySQL 密码

在项目根目录建 `.env` 文件（compose 会自动读取）：

```dotenv
MYSQL_ROOT_PASSWORD=换成你的强密码
MYSQL_DATABASE=u9kb
```

> 注意：已经启动过之后改密码，需要同步改 MySQL 里 root 的密码，或删掉 `mysql_data` 卷重建（会清空数据库！）。

## 4. 常用运维命令

```bash
docker compose ps                 # 状态
docker compose logs -f backend    # 后端日志
docker compose restart backend    # 重启后端
docker compose up -d --build      # 改代码后重新构建
docker compose down               # 停止（保留数据）
docker compose down -v            # 停止并删除数据卷（清空数据库，慎用！）
```

## 5. 环境变量（可覆盖的配置）

| 变量 | 默认 | 说明 |
|---|---|---|
| `MYSQL_ROOT_PASSWORD` | `u9kb_root_pwd` | MySQL root 密码，**生产务必修改** |
| `MYSQL_DATABASE` | `u9kb` | 数据库名 |
| `SPRING_DATASOURCE_URL` | 见 compose | 数据库连接串（用外部 MySQL 时改这里） |

业务配置（大模型地址、API Key、Agent 开关、RAG 参数等）不写在 compose 里，统一在**后台页面**维护（存 `kb_security_setting` 表）。

## 6. 生产部署建议

1. **改默认密码**：登录后立即修改管理员密码；在 `.env` 里设强 `MYSQL_ROOT_PASSWORD`。
2. **不要暴露 MySQL**：compose 里 mysql 已限制只绑 `127.0.0.1`；若要对外部开放请谨慎。
3. **HTTPS**：在 frontend 前面再加一层 Nginx / Traefik 做 TLS 终止，或给 nginx 配置证书。
4. **备份**：把上面「数据备份」做成定时任务（crontab）。
5. **资源**：backend 默认 `-Xmx1g`；大文件解析/大知识库可调大 `-Xmx`（改 Dockerfile ENTRYPOINT）。
6. **反代超时**：本项目的 Agent 接口是 SSE 流式，nginx 已设 `proxy_buffering off` + 300s 读超时；如你外层还有一层代理，同样要关缓冲。

## 7. 架构说明

```
浏览器 ──> frontend(Nginx:8080)
              ├── /            → Vue 静态资源（SPA 回退 index.html）
              ├── /api/*       → backend:18080（SSE 流式，关闭缓冲）
              └── /upload/*    → backend:18080（上传文件访问）
backend(18080) ──> mysql:3306（u9kb 库）
              └── 外部大模型 API（需外网）
```

## 8. 故障排查

| 现象 | 原因 / 处理 |
|---|---|
| 页面 404、刷新子路由白屏 | 检查 nginx 是否启用 `try_files ... /index.html`（已在 `deploy/nginx.conf` 配好） |
| 问 AI 报「连接大模型接口超时」 | 服务器到模型 API 网络不通；确认容器有外网、检查 DNS/IPv6 |
| Agent 不调用工具 | 后台 AI 配置里 `aiAgentEnabled` 没开 |
| 启动报数据库连接失败 | mysql 尚未就绪（稍等）或数据源账号密码错；看 `docker compose logs mysql` |
| 上传文件重启后丢失 | 确认 `upload_data` 卷挂载存在（`docker volume ls`） |
