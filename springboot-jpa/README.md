# springboot-jpa

Spring Data JPA + Hibernate 6.2 + Druid 连接池示例：`Person` / `WorkInfo` 关联查询、公共字段、JSON 字段转换器、DTO/VO 分离。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| ORM | Spring Data JPA + Hibernate 6.2.7（显式指定，排除 starter 传递版本） |
| 连接池 | Druid（stat/wall/slf4j 监控过滤器） |
| 数据库 | MySQL 8 |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL | 172.16.75.105:3306，库 `springboot-jpa` | `root / abcd@123456` |
| Druid 监控页 | 启动后 `/jpa/druid/` | `root / 123456` |

连接信息字面量写在 `src/main/resources/application-dev.yml`。

**初始化数据库**：手动执行 `src/main/resources/sql/springboot-jpa.sql`（建库建表 + 演示数据）。

## 三、启动

```bash
# 仓库根目录
mvn clean package -pl springboot-jpa -am -DskipTests
java -jar springboot-jpa/target/*.jar
# 或 IDE 直接运行 JpaApplication
```

- 端口 **8388**，context-path **`/jpa`**
- 验证：`curl http://localhost:8388/jpa/person/findPersonById/1`

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/jpa/person/addPerson` | POST | 新增人员 |
| `/jpa/person/findPersonById/{id}` | GET | 按 id 查询 |
| `/jpa/person/findPersonByCondition`（0/1 变体） | POST | 条件查询三种写法对比 |
| `/jpa/person/findPersonPageByCondition` | POST | 分页条件查询 |
| `/jpa/person/findPersonPageBySql` | POST | 原生 SQL 分页 |
| `/jpa/person/findPersonExtraInfo` | POST | 关联 WorkInfo 查询 |
| `/jpa/person/updatePerson` / `deletePerson/{id}` | POST / DELETE | 更新 / 删除 |
| `/jpa/workInfo/addWorkInfo` | POST | 新增工作信息 |

```bash
curl -X POST http://localhost:8388/jpa/person/findPersonByCondition \
  -H 'Content-Type: application/json' -d '{"userName":"张三"}'
```

## 五、代码结构

```
com.example.jpa
├── controller        PersonController / WorkInfoController
├── service / impl    业务分层
├── dao               JpaRepository
├── entity            Person / WorkInfo / BaseEntity（公共字段）
├── model/dto、vo     出入参分离
└── config            JpaConverterListJson（List ↔ JSON 字段转换器）等
```

## 六、注意事项

- Hibernate 6 与 Boot 3.5 传递版本不一致时以根 pom 显式声明的 6.2.7 为准。
- 统一返回 `ResultBody`、全局异常处理由 `springboot-starter-web` 提供。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)：配置字面量、中文注释、JDK 8 语法习惯。