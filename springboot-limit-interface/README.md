# springboot-limit-interface

接口限流**占位骨架**：当前仅 `com.example.limited.App` 启动类，无业务接口与配置。

## 扩展指引

1. 单机限流：Guava RateLimiter / Bucket4j 注解式限流。
2. 分布式限流：Redis + Lua（参考 [springboot-gateway](../springboot-gateway/README.md) 的 RequestRateLimiter 按 IP 限流实现）。
3. 配置字面量写 resources 下 yml；Redis 环境：172.16.75.105:6379，密码 `abcd@123456`。

项目约定见仓库根 [AGENTS.md](../AGENTS.md)。