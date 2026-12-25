# springboot-validation

Spring / Jakarta Validation 参数校验学习示例模块。围绕真实开发中最常用的校验场景做了系统化拆解，
每个场景一个 Controller + 对应 VO，配合 `springboot-starter-web` 的全局校验异常处理统一输出错误信息，
可直接克隆运行、逐个接口对照学习。

## 一、技术栈与环境

- Spring Boot 3.5.16（随根 pom，JDK 21）+ `spring-boot-starter-validation`（Jakarta `jakarta.validation.*` 命名空间）。
- 校验实现为 Hibernate Validator，`@Length`、`@Range` 等为其扩展注解。
- **无中间件依赖**，克隆即可运行。

## 二、启动

```bash
mvn clean package -pl springboot-validation -am -DskipTests
java -jar springboot-validation/target/*.jar
# 或 IDE 直接运行 ValidationApplication
```

- 端口 **9310**，context-path **`/validate`**

## 三、学习场景总览

| # | 场景 | 触发异常 | 关键代码 |
|---|---|---|---|
| 1 | 内置注解校验（JSON 请求体） | `MethodArgumentNotValidException` | `UserController` + `UserVo` |
| 2 | 分组校验（新增/修改/查询复用同一 VO） | `MethodArgumentNotValidException` | `GroupController` + `GroupUserVo` + `common/groups` |
| 3 | 嵌套 / 级联校验（对象、集合元素） | `MethodArgumentNotValidException` | `NestedController` + `OrderVo`/`AddressVo`/`OrderItemVo` |
| 4 | 单个 query / path 参数校验 | `ConstraintViolationException` | `ParamController`（类上 `@Validated`） |
| 5 | 自定义校验注解（字段级 + 类级跨字段） | `MethodArgumentNotValidException` | `CustomConstraintController` + `common/constraint` |
| 6 | Service 方法级校验（非 Controller 层） | `ConstraintViolationException` | `MethodValidationController` + `UserServiceImpl`（类上 `@Validated`） |

> 所有异常均由 `springboot-starter-web` 的 `ValidationExceptionHandle` 捕获并转成统一 `ResultBody`。

## 四、接口与 curl 示例

### 1. 内置注解校验

覆盖 `@NotNull/@NotBlank/@NotEmpty/@Size/@Length/@Min/@Max/@Range/@Positive/@DecimalMin/@Digits/@Email/@Pattern/@Past/@Future/@AssertTrue/@AssertFalse/@Null`，
message 中的 `{min}`、`{max}` 是 Bean Validation 的消息（EL）插值。

```bash
# 传空对象，观察多字段错误聚合
curl -X POST http://localhost:9310/validate/user/validateUserAttribution \
  -H 'Content-Type: application/json' -d '{}'

# 校验通过的样例
curl -X POST http://localhost:9310/validate/user/validateUserAttribution \
  -H 'Content-Type: application/json' -d '{
    "name":"张三","password":"123456","age":20,"email":"a@b.com",
    "sex":false,"hobby":["code"],"score":10,"quantity":1,
    "balance":99.99,"createTime":"2020-01-01 00:00:00",
    "expireTime":"2099-01-01 00:00:00","agreed":true}'
```

### 2. 分组校验

同一 `GroupUserVo`：`create` 时 `id` 必须为空，`update` 时 `id` 必填，`query` 时 `queryId` 必填。

```bash
# 新增：不传 id -> 通过；传 id -> 命中 @Null(Create) 报错
curl -X POST http://localhost:9310/validate/group/create \
  -H 'Content-Type: application/json' -d '{"name":"张三"}'

# 修改：不传 id -> 命中 @NotNull(Update) 报错
curl -X POST http://localhost:9310/validate/group/update \
  -H 'Content-Type: application/json' -d '{"name":"张三"}'
```

### 3. 嵌套 / 级联校验

`OrderVo` 的 `address`、`items` 字段标了 `@Valid`，校验深入内部；错误 field 形如 `items[0].count`。

```bash
# 第二个商品 count=0，命中 OrderItemVo.count 的 @Min
curl -X POST http://localhost:9310/validate/nested/order \
  -H 'Content-Type: application/json' -d '{
    "orderNo":"NO1","address":{"province":"浙江","city":"杭州","detail":"xx路","zipCode":"100000"},
    "items":[{"productName":"A","count":1,"price":10},{"productName":"B","count":0,"price":5}]}'
```

### 4. 单个参数校验（类上 `@Validated`）

```bash
# 页码 0 -> @Min(1) 报错；抛 ConstraintViolationException
curl "http://localhost:9310/validate/param/page?pageNum=0&pageSize=20"

# 路径 id 非数字 -> @Pattern 报错
curl "http://localhost:9310/validate/param/user/abc"

# 邮箱格式错误 -> @Email 报错
curl "http://localhost:9310/validate/param/exists-email?email=not-an-email"
```

### 5. 自定义校验注解

- `@Chinese` 姓名只能中文；`@PhoneNumber` 手机号；`@EnumValue(GenderEnum.class)` 性别只能是 0/1/2；
- `@PasswordMatch`（类级）校验两次密码一致。

```bash
# 姓名英文、手机号错误、性别 9 -> 命中自定义注解
curl -X POST http://localhost:9310/validate/custom/user \
  -H 'Content-Type: application/json' -d '{"name":"Tom","phone":"123","gender":9}'

# 两次密码不一致 -> 命中类级 @PasswordMatch，错误定位到 confirmPassword
curl -X POST http://localhost:9310/validate/custom/register \
  -H 'Content-Type: application/json' -d '{"username":"u","password":"123456","confirmPassword":"654321"}'
```

### 6. Service 方法级校验

Controller 本身不校验，透传给带 `@Validated` 的 `UserServiceImpl`，由其 AOP 校验方法参数。

```bash
# userId=0 命中 @Min(1)；nickName 空命中 @NotBlank
curl "http://localhost:9310/validate/method/update-nickname?userId=0&nickName="
```

## 五、代码结构

```
com.example.validation
├── controller
│   ├── UserController              场景1 内置注解
│   ├── GroupController             场景2 分组校验
│   ├── NestedController            场景3 嵌套/级联
│   ├── ParamController             场景4 单个 query/path 参数（类上 @Validated）
│   ├── CustomConstraintController  场景5 自定义注解
│   └── MethodValidationController  场景6 Service 方法级校验
├── common
│   ├── groups                      Create / Update / Query 分组标记接口
│   ├── constraint                  自定义注解 + Validator（枚举/中文/手机号/密码匹配）
│   └── enums                       GenderEnum（供 @EnumValue 使用）
├── model/vo                        各场景入参 VO（校验注解集中于此）
└── service                         UserService / UserServiceImpl（方法级校验）
```

## 六、要点与注意事项

- Boot 3 使用 `jakarta.validation.*`（非 javax）。
- **`@Valid` vs `@Validated`**：`@Valid` 是 Jakarta 标准注解，支持级联但不支持分组；`@Validated` 是 Spring 注解，支持分组，用在类上时可校验单个方法参数。
- **只有请求体对象**用 `@RequestBody @Valid`；**校验零散 query/path 参数必须在 Controller 类上加 `@Validated`**，否则单参数注解不生效。
- 嵌套对象 / 集合元素必须在字段上加 `@Valid` 才会级联校验。
- `@NotEmpty` 只适用于字符串/集合/Map/数组，普通对象判空要用 `@NotNull`。
- 自定义约束注解需含 `message/groups/payload` 三件套，并用 `@Constraint(validatedBy=...)` 绑定 `ConstraintValidator`；类级约束的 `@Target` 为 `TYPE`、校验器泛型为 `Object`。
- 校验异常由 `springboot-starter-web` 的 `ValidationExceptionHandle` 统一转为 `ResultBody`。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。
