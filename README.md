# 南海华师校园墙

## 项目简介

南海华师校园墙后端，提供帖子、评论、互动及用户资料等能力。

## 技术栈

Java 17、Spring Boot 3.4.3、MyBatis、MySQL、Elasticsearch、MinIO。

## 目录结构

各 Maven 模块按 app、trigger、api、case、domain、infrastructure、types 划分；数据库脚本位于 `docs/database/`。

## 开发规范

遵循 `AGENTS.md`；后端变更在根目录运行 `mvn verify`。

## 如何运行

准备 Java 17、Maven 和本机中间件，在项目根目录的 `.env` 中设置以下键：

```dotenv
CAMPUS_DB_PASSWORD=替换为本机数据库密码
CAMPUS_ES_PASSWORD=替换为本机Elasticsearch密码
CAMPUS_MINIO_USER=替换为本机MinIO用户名
CAMPUS_MINIO_PASSWORD=替换为本机MinIO密码
```

应用与 Compose 共用以上变量；已有的 Redis 密码和镜像变量供 Compose 使用，保留即可。`.env` 已被 Git 忽略。local 配置通过 `spring.config.import` 按 Java properties 语法加载它，值不要加引号或使用 `export`；反斜杠须转义。缺少文件时允许继续加载，但所需占位符必须由进程环境变量等配置源提供。

在项目根目录执行：

```powershell
mvn verify
java -jar scnu-campus-wall-app/target/scnu-campus-wall-app.jar
```

IDE 启动 `edu.scnu.campuswall.Application` 时，将工作目录设为项目根目录。默认启用 local 配置；`.env` 不应放入资源目录或打包进 JAR。
