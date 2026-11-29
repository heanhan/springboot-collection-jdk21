# any_position_start_file

配置文件外置示例（WAR 部署场景）：`ConfEnvironmentPostProcessor`（EnvironmentPostProcessor）在启动时从 **WAR 外部任意路径** 加载 `application-*.properties`，解决多现场部署反复改包内配置的问题。

> 注意：本模块是「WAR 外置配置」的**专题演示**，与仓库「业务配置直接写 resources 下 yml」的日常约定不冲突——
> 日常开发模块一律禁止外置 config 文件，本模块仅用于学习 EnvironmentPostProcessor 机制。

## 一、技术栈

- Spring Boot 3.5.16（随根 pom，JDK 21），**WAR 打包** + `ServletInitializer`。
- 无中间件依赖。

## 二、核心机制

| 配置项（application.properties） | 说明 |
|---|---|
| `spring.profiles.relative.position=true` | 启用相对位置外置配置（优先级第一） |
| `spring.profiles.conf.path` | 绝对路径方式（注释状态，仅相对位置开启时生效） |
| `spring.profiles.include=dev` | 加载的外部配置文件名后缀 |

外部配置文件的搜索相对路径在 `ConfEnvironmentPostProcessor` 的 `CONFIG_PATH` 常量中定义。

## 三、启动

```bash
mvn clean package -pl any_position_start_file -am -DskipTests
# WAR 部署到外部 Tomcat；或 IDE 直接运行 StartFileApplication（默认 8080，注意端口冲突）
```

- 验证：`curl http://localhost:8080/test/getYmlInfo`（返回加载到的外部配置内容）

## 四、代码结构

```
org.example.start.file
├── StartFileApplication / ServletInitializer
├── config            ConfEnvironmentPostProcessor（核心）
└── controller        TestController（/test/getYmlInfo）
```

项目约定见仓库根 [AGENTS.md](../AGENTS.md)。