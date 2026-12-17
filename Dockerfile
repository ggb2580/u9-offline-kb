# ---------- 构建阶段：编译后端 Jar + 构建前端静态资源 ----------
# 后端构建
FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN mvn -q -B -DskipTests package

# 前端构建
FROM node:22-alpine AS frontend-build
WORKDIR /build/web
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web ./
RUN npm run build

# ---------- 运行阶段：Spring Boot 后端 ----------
FROM eclipse-temurin:21-jre AS backend
WORKDIR /app
ENV TZ=Asia/Shanghai
COPY --from=backend-build /build/target/u9-offline-kb-0.0.1-SNAPSHOT.jar /app/app.jar
# 上传目录（建议挂载卷持久化）
RUN mkdir -p /app/upload
VOLUME ["/app/upload"]
EXPOSE 18080
# 优先 IPv4，避免容器内 IPv6 连接超时
ENTRYPOINT ["java", "-Djava.net.preferIPv4Stack=true", "-Djava.net.preferIPv4Addresses=true", "-Xms256m", "-Xmx1g", "-jar", "/app/app.jar"]

# ---------- 运行阶段：Nginx 托管前端 + 反代后端 ----------
FROM nginx:1.27-alpine AS frontend
COPY --from=frontend-build /build/web/dist /usr/share/nginx/html
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
