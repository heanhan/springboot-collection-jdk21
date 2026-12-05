# MyBatis-Plus 学习指南

这篇文档补充模块 README，重点解释“为什么这样写”和“新手容易踩什么坑”。建议边看接口调用，边看控制台打印的 SQL。

## 1. MyBatis 和 MyBatis-Plus 的关系

MyBatis 本身只负责 SQL 映射和结果映射，单表 CRUD 也要写 XML 或注解 SQL。

MyBatis-Plus 在 MyBatis 之上做了三件事：

1. **通用 Mapper**：继承 `BaseMapper<T>` 后自动生成常见单表 SQL。
2. **条件构造器**：用 Java 代码拼 `WHERE`、`ORDER BY`、`SET`，减少手写字符串。
3. **插件机制**：通过拦截器改写 SQL，实现分页、乐观锁、逻辑删除、多租户、防全表更新等能力。

学习时不要只背 API，要打开 `log-impl: org.apache.ibatis.logging.stdout.StdOutImpl`，观察最终 SQL。

## 2. BaseMapper 的边界

`BaseMapper` 适合单表：

```java
User user = userMapper.selectById(1L);
userMapper.insert(user);
userMapper.updateById(user);
userMapper.deleteById(1L);
```

不适合：

- 多表 JOIN。
- 窗口函数、复杂报表。
- 需要动态选择不同返回结构的查询。
- 需要精确控制执行计划的 SQL。

这些场景应该回到 XML Mapper，比如本模块的 `EmployeeMapper.xml`、`OrderMapper.xml`。

## 3. QueryWrapper 与 LambdaQueryWrapper

`QueryWrapper` 写列名：

```java
new QueryWrapper<User>().eq("class_name", className);
```

`LambdaQueryWrapper` 写属性方法引用：

```java
new LambdaQueryWrapper<User>().eq(User::getClassName, className);
```

实际项目更推荐 Lambda 写法，字段改名后编译期更容易发现问题。

动态条件常用：

| 方法 | 场景 |
|---|---|
| `eq` | 等于 |
| `like` | 模糊查询 |
| `between` | 时间、金额区间 |
| `in` | 枚举集合 |
| `orderByDesc` | 排序 |
| `last` | 临时加 `limit 1`，生产慎用 |
| `select` | 只查询部分列 |
| `and/or` | 括号组合复杂条件 |

## 4. 分页插件

核心配置在 `MybatisPlusConfig`：

```java
PaginationInnerInterceptor paginationInterceptor = new PaginationInnerInterceptor(DbType.MYSQL);
paginationInterceptor.setMaxLimit(1000L);
```

调用方式有两种：

```java
Page<User> page = new Page<>(1, 10);
userMapper.selectPage(page, wrapper);
```

或 XML：

```java
IPage<User> selectUserPageByXml(IPage<User> page, @Param("className") String className);
```

分页插件会执行两条 SQL：

1. `SELECT COUNT(...)`：统计总数。
2. `SELECT ... LIMIT ...`：查询当前页。

注意：

- 深分页 `limit 1000000, 10` 仍然慢，需要用业务游标优化。
- 自定义 XML 分页不要手写 `limit`，否则可能和插件行为冲突。
- 生产环境建议限制页大小，本模块 `maxLimit=1000`。

## 5. 自动填充

实体字段需要标：

```java
@TableField(fill = FieldFill.INSERT)
private LocalDateTime createTime;

@TableField(fill = FieldFill.INSERT_UPDATE)
private LocalDateTime updateTime;
```

处理器负责填值：

```java
this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, LocalDateTime.now());
```

新手常见误解：

- 数据库默认值 `CURRENT_TIMESTAMP` 不等于 MyBatis-Plus 自动填充。
- 如果实体没有 `@TableField(fill = ...)`，`MetaObjectHandler` 不会填。
- 自定义 XML 手写 `INSERT` 不一定会触发自动填充，批量 SQL 尤其要确认。

本模块在 `batchInsertBySqlInjector` 里手动补齐公共字段，是为了让学习者看清“自动填充不是魔法”。

## 6. 逻辑删除

全局配置：

```yaml
mybatis-plus:
  global-config:
    db-config:
      logic-delete-field: deleted
      logic-not-delete-value: 1
      logic-delete-value: 1
```

调用：

```java
userMapper.deleteById(id);
```

实际 SQL：

```sql
UPDATE user SET deleted = 1 WHERE id = ? AND deleted = 0
```

查询：

```java
userMapper.selectById(id);
```

实际 SQL 会自动追加：

```sql
AND deleted = 0
```

重点：

- MP 自动 SQL 会处理逻辑删除。
- XML 自定义 SQL 通常不会自动追加 `deleted = 0`，必须手写。
- 逻辑删除后想查真实数据，需要单独写绕过逻辑删除的 SQL，本模块用 `selectIgnoreLogicDelete` 演示。

## 7. 乐观锁

实体字段：

```java
@Version
private Integer version;
```

更新：

```java
Product product = productMapper.selectById(id);
product.setStock(product.getStock() - 1);
productMapper.updateById(product);
```

最终 SQL 类似：

```sql
UPDATE mp_product
SET stock = ?, version = version + 1
WHERE id = ? AND version = ? AND deleted = 0
```

乐观锁适合冲突不频繁的场景。如果热点商品并发很高，建议用条件更新：

```sql
UPDATE mp_product
SET stock = stock - ?
WHERE id = ? AND stock >= ? AND deleted = 0
```

本模块 `ProductService` 同时演示两种方案。

## 8. 防全表更新删除

`BlockAttackInnerInterceptor` 会拦截：

```sql
UPDATE mp_employee SET deleted = 1
DELETE FROM mp_employee
```

如果这类 SQL 没有 `WHERE`，会抛异常。

适合防止误操作，不适合无条件的全表清理。真正需要全表维护时，应使用数据库脚本、任务平台或白名单入口。

## 9. 枚举入库

枚举字段：

```java
public enum EmployeeStatus {
    PROBATION(0, "待入职"),
    ON_JOB(1, "在职"),
    LEAVED(2, "离职");

    @EnumValue
    private final Integer code;
}
```

数据库存 `0/1/2`，Java 里使用枚举。配置需要指定默认枚举处理器：

```yaml
mybatis-plus:
  configuration:
    default-enum-type-handler: com.baomidou.mybatisplus.core.handlers.MybatisEnumTypeHandler
```

这样 XML 自定义 SQL 查询 `status` 时也能按 `@EnumValue` 映射。

## 10. JSON TypeHandler

MySQL 列：

```sql
extra_info JSON
```

实体字段：

```java
@TableName(value = "mp_employee", autoResultMap = true)
public class Employee {
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> extraInfo;
}
```

注意 `autoResultMap = true`，否则 MP 自动生成的 resultMap 不知道字段要用 TypeHandler。

XML 查询 JSON 字段时，需要显式写：

```xml
<result column="extra_info" property="extraInfo"
        typeHandler="com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler"/>
```

## 11. 多表 JOIN 与嵌套结果

MyBatis-Plus 的 `BaseMapper` 只管单表，多表必须写 SQL。

订单详情示例：

```xml
<collection property="items" ofType="com.example.mybatis.entity.OrderItem">
    <id column="item_id" property="id"/>
    <result column="item_product_id" property="productId"/>
</collection>
```

一条 JOIN SQL 查询出多行订单明细，MyBatis 会自动把同一订单下的明细组装成 `List<OrderItem>`。

这适合一对多。如果关联表很多，要注意 JOIN 后行数膨胀，必要时拆成多次查询。

## 12. 自定义 SQL 注入器

`saveBatch` 是 JDBC batch，不一定是一条 SQL。需要 `INSERT INTO ... VALUES (...), (...)` 时，可以注入 `InsertBatchSomeColumn`：

```java
public class TutorialSqlInjector extends DefaultSqlInjector {
    @Override
    public List<AbstractMethod> getMethodList(Class<?> mapperClass, TableInfo tableInfo) {
        List<AbstractMethod> methodList = super.getMethodList(mapperClass, tableInfo);
        methodList.add(new InsertBatchSomeColumn());
        return methodList;
    }
}
```

风险：

- 字段策略复杂时，自动填充未必按预期执行。
- 单条 SQL 过长可能超过数据库 `max_allowed_packet`。
- 数据库自增 ID 回填行为需要验证。

本模块在调用前手动补齐公共字段，避免学习者误以为批量插入一定自动填充所有字段。

## 13. 多租户插件

多租户插件适合 SaaS 系统行级隔离，例如每张业务表都有 `tenant_id`。

本模块只对 `mp_tenant_*` 表生效：

```java
@Override
public boolean ignoreTable(String tableName) {
    return !tableName.startsWith("mp_tenant_");
}
```

这样不会影响旧 `user` 表。

查询：

```java
tenantAccountMapper.selectList(null);
```

实际 SQL 会自动追加：

```sql
AND tenant_id = 't001'
```

注意：

- 表必须有 `tenant_id` 字段。
- XML SQL 也会被插件解析追加，但复杂 SQL 仍要测试。
- 统计、更新、删除都需要确认租户条件没有遗漏。

## 14. 动态表名插件

动态表名适合日志按月拆表：

```text
逻辑表：mp_operation_log
物理表：mp_operation_log_202612
```

调用前：

```java
DynamicTableNameHolder.set("202612");
```

调用后：

```java
DynamicTableNameHolder.clear();
```

插件会把 SQL 中的 `mp_operation_log` 改写成 `mp_operation_log_202612`。

必须避免：

- 把用户输入直接拼到表名。
- ThreadLocal 不清理导致线程池串表。
- 只建逻辑表，没有建目标月份物理表。

本模块校验后缀必须是 6 位数字，例如 `202612`。

## 15. Active Record 模式

实体继承：

```java
public class Article extends Model<Article> {
    @Override
    public Serializable pkVal() {
        return id;
    }
}
```

可以直接：

```java
article.insert();
article.updateById();
article.deleteById();
article.selectCount(wrapper);
```

优点是简单，适合 demo。缺点也很明显：实体直接访问数据库，复杂项目会导致边界混乱。

推荐生产代码仍然使用：

```text
Controller → Service → Mapper
```

Active Record 只作为理解 MyBatis-Plus 能力的一种补充。

## 16. 推荐学习顺序

1. 先跑 `/user/*` 接口，理解 BaseMapper、IService、QueryWrapper。
2. 再跑 `/tutorial/check` 和 `/tutorial/init`，准备学习数据。
3. 用 `/user/autoFillDemo` 观察自动填充。
4. 用 `/user/logicDeleteDemo` 理解逻辑删除。
5. 用 `/tutorial/employee/detailPage` 理解 XML JOIN 和分页。
6. 用 `/tutorial/product/deductOptimistic` 和 `/tutorial/product/deductCondition` 对比并发方案。
7. 用 `/tutorial/order/create` 理解主从表事务。
8. 用 `/tutorial/tenant/*` 理解多租户。
9. 用 `/tutorial/operation-log/*` 理解动态表名。

## 17. 数据库不可用时的现象

如果 MySQL 没启动：

- `/tutorial/check` 返回 `connected=false` 或统一异常包装。
- `/tutorial/init` 失败。
- CRUD 接口失败。
- 应用仍可能启动成功，因为连接池通常延迟初始化或启动时只创建部分连接。

验证顺序建议：

```bash
curl http://localhost:8989/api/dev/tutorial/overview
curl http://localhost:8989/api/dev/tutorial/check
curl -X POST http://localhost:8989/api/dev/tutorial/init
```

## 18. 生产迁移建议

这个模块是学习教程，迁移到真实项目时建议保留：

- 统一 `ResultBody`。
- `BizException`。
- Mapper 分层。
- 分页插件。
- 防全表更新删除。
- 审计字段自动填充。

谨慎直接复制到生产：

- 多租户插件：需要结合登录上下文动态决定租户，而不是写死一个租户。
- 动态表名插件：需要配套建表巡检和归档任务。
- `insertBatchSomeColumn`：需要压测字段填充、ID 回填和包大小。
- Active Record：复杂项目不建议作为主要访问方式。
