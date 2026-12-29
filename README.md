# 小马国之星服务端

《小马国之星》的对局规则、房间和 HTTP API。配套的 [Godot 客户端](https://github.com/aria-plume/equestria-star-client) 单独维护。

## 本地构建

使用 Java 17 和仓库中的 Maven Wrapper。在 Windows 下执行 `.\mvnw.cmd -DskipTests package`。

运行前准备独立的 MySQL 数据库，设置环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 和自有的令牌签名密钥 `APP_TOKEN_SECRET`。默认服务端口为 8080。仓库不包含运行库、账号数据或部署凭据。

[数据库脚本](src/main/resources/db) 包含不同阶段的增量和清理脚本，不能作为全量初始化脚本批量执行。

## 接口资料

- [完整 API 文档](docs/ES完整API文档.md)
- [接口清单](docs/API接口清单.md)
- [专项契约和验证记录](docs)
