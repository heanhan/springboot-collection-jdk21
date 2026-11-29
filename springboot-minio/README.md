# springboot-minio

MinIO 8.5.2 对象存储示例：文件上传下载、预签名 URL、桶管理，配合公共组件 `mino-springboot-starter` 使用。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| 对象存储 | MinIO 8.5.2（Java SDK） |
| 公共组件 | [mino-springboot-starter](../springboot-common-starter/mino-springboot-starter/)（`MinioConfig` + `MinioUtil` + `FileInfo`） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MinIO API | http://172.16.75.105:9000 | `root / 12345678`（accessKey / secretKey）；服务器端为源码编译安装（RELEASE.2025-10-15T17-29-55Z，社区版官方已停发二进制），systemd 服务名 `minio`，常驻 |

- 连接信息字面量写在 `src/main/resources/application-dev.yml`（`minio.url / accessKey / secretKey / bucketName`）。
- 默认桶 `default-buckets`，不存在时先通过接口或 MinIO 控制台创建。
- 注意 MinIO API 端口 9000 与本机 oauth-auth（localhost:9000）不冲突（不同主机）。

## 三、启动

```bash
mvn clean package -pl springboot-minio -am -DskipTests
java -jar springboot-minio/target/*.jar
# 或 IDE 直接运行 MinioApplication
```

- 端口 **8990**，无 context-path
- 验证：`curl http://localhost:8990/file/listBuckets`

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/file/uploadfile` | POST | 上传文件（multipart） |
| `/file/downloadFile` | GET | 下载文件 |
| `/file/listBuckets` / `deleteBucket` | GET | 桶列表 / 删除桶 |
| `/file/listFiles` / `listAllFile` / `folderList` | GET | 文件列表 / 目录浏览 |
| `/file/getObjectInfo` | GET | 对象元信息 |
| `/file/getPresignedObjectUrl` | GET | 预签名临时访问 URL |
| `/file/copyObject` / `deleteFile` | GET | 复制 / 删除对象 |

```bash
curl -X POST http://localhost:8990/file/uploadfile -F 'file=@/path/to/demo.png'
```

## 五、代码结构

```
com.example.minio
└── controller        FileController（全部操作经 starter 的 MinioUtil）
```

## 六、注意事项

- `minio.accessKey / secretKey` 为 starter `@Value` 必填项，缺失会启动失败。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。