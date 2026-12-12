# u9-offline-kb

U9 知识库离线版——对原有 ASP.NET WebForms 知识库站点的独立复刻，保留前台浏览体验，并提供可自主维护的后台。

## 背景

原站点基于 ASP.NET WebForms + jQuery EasyUI，内容依赖服务端回发，难以离线自持与维护。本项目重建前台浏览体验，并将文章、图片完整本地化，配套一个可维护的后台。

## 功能

**前台**
- 6 个频道切换（U9 / elearning / 企业平台 / 公司流程 / 电脑系统及网络 / 手机应用）
- 左侧栏目树 + 中间目录 + 右侧文章的经典三栏布局
- 文章浏览、关键字搜索

**后台**
- 栏目管理与文章管理（增删改、排序、启停）
- 富文本编辑，支持粘贴图片自动上传
- 图片与附件管理
- 草稿 → 提交 → 审核 → 发布的状态流转
- 用户、角色与权限，操作日志

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Java 21, Spring Boot 4.2, Spring MVC |
| 构建 | Maven |
| 数据库 | SQL Server（规划） |
| 搜索 | SQL Server 全文索引（规划） |
| 前端 | Vue3 + Vite，独立工程，前后端分离 |

依赖与版本以 [pom.xml](pom.xml) 为准。

## 架构

```
浏览器 → IIS / Nginx（静态托管 + /api 反向代理）→ Spring Boot 服务 → SQL Server + 本地图片目录
```

后端按业务域解耦分包（栏目、文章、权限、搜索、文件、系统），模块间只通过 Service 接口协作；前端为独立 Vue3 工程，仅通过 REST API 交互。AI 问答等后续功能以独立模块接入，不改已有模块。数据迁移由独立脚本一次性完成，不进入主程序。

部署可选两种方式：Jar 直接运行，或由 IIS + ARR/URL Rewrite 反代到本机端口，对外仍表现为 IIS 站点。

## 快速开始

```bash
# 构建
./mvnw clean package

# 运行
java -jar target/u9-offline-kb-0.0.1-SNAPSHOT.jar
```

要求 JDK 21+。接口默认端口见运行日志。

## 目录结构

```
src/main/java/com/u9/kb/   后端源码
src/main/resources/        配置文件
src/test/java/             测试
```

## 状态

项目处于初始化阶段，功能按前台浏览、后台维护、数据迁移、权限流程的顺序逐步实现。需求边界见《知识库系统需求设计文档》。
