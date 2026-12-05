# springboot-minio：MinIO + Spring Boot 对象存储学习教程

本模块不是“能上传下载就算完成”的 Demo，而是一个面向学习和复用的 MinIO 场景集合。目标是在一个 Spring Boot 3.5.16 / JDK 21 模块里，尽量覆盖真实业务系统中对象存储常见能力：

- 文件上传：浏览器表单、多文件、文本内容、CSV 报表、服务器本地文件、输入流。
- 文件查看：对象列表、目录浏览、文件详情、文本预览、浏览器在线预览、附件下载。
- 文件维护：复制、移动、重命名、批量删除、按前缀清理、回收站软删除和恢复。
- 大文件处理：分片上传、进度查询、分片合并、取消上传、临时分片清理。
- 访问控制：预签名 GET、预签名 PUT、浏览器表单直传、匿名公共读直链。
- 图片场景：头像上传、中心裁剪、缩略图保存、流式缩略图预览。
- 治理能力：桶版本控制、生命周期规则、对象用户元数据、对象标签、桶标签、存储容量统计。
- 历史兼容：保留 `/file/*` 旧接口，同时把内部实现迁移到新的 Controller / Service / Util 分层。

## 一、技术栈与依赖

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16，随根 pom，JDK 21 |
| Web | `springboot-starter-web`，统一返回 `ResultBody`、全局异常处理、knife4j 文档 |
| MinIO SDK | 8.5.2，来自公共组件 `mino-springboot-starter` |
| 公共 MinIO starter | `MinioConfig` 创建 `MinioClient`，本模块直接注入 SDK，而不是继续使用薄工具类完成所有功能 |
| 图片处理 | JDK 自带 `ImageIO` / AWT，用于头像缩略图教学 |

## 二、环境准备

本地开发中间件约定见仓库根目录 [AGENTS.md](../AGENTS.md)。本模块默认连接：

| 中间件 | 地址 | 账号 |
|---|---|---|
| MinIO S3 API | `http://172.16.75.105:9000` | `root / 12345678`（仅本地学习环境） |

`application-dev.yml` 中的连接值全部是实际字面量，不使用 `${...}` 占位符。生产环境不得把真实账号密码写进仓库。

## 三、启动与文档

```bash
mvn clean install -pl springboot-minio -am -DskipTests
java -jar springboot-minio/target/springboot-minio.jar --spring.profiles.active=dev
```

- 应用端口：`8990`
- knife4j：`http://127.0.0.1:8990/doc.html`
- OpenAPI JSON：`http://127.0.0.1:8990/v3/api-docs`
- Swagger UI：`http://127.0.0.1:8990/swagger-ui/index.html`

建议先打开 `doc.html`，接口按 `00-教程入口`、`01-桶管理`、`02-对象查看与维护`、`03-上传场景`、`04-大文件分片上传`、`05-临时访问与直传`、`06-图片与头像`、`07-元数据与版本`、`90-旧接口兼容` 分组。

## 四、推荐学习顺序

### 1. 环境初始化

```bash
curl http://127.0.0.1:8990/tutorial/config
curl http://127.0.0.1:8990/tutorial/index
curl -X POST http://127.0.0.1:8990/tutorial/init-buckets
curl http://127.0.0.1:8990/tutorial/check
```

学习点：

- `/tutorial/config` 返回脱敏配置，帮助理解教程使用了哪些桶和限制。
- `/tutorial/init-buckets` 幂等创建教程桶，适合反复练习。
- `/tutorial/check` 会访问 MinIO；如果失败，通常是 MinIO 未启动、网络不可达、端口被代理拦截或凭据错误。

### 2. 桶管理

```bash
curl http://127.0.0.1:8990/bucket/list
curl -X POST 'http://127.0.0.1:8990/bucket/create?bucket=demo-bucket'
curl 'http://127.0.0.1:8990/bucket/exists?bucket=demo-bucket'
curl -X PUT 'http://127.0.0.1:8990/bucket/public-read?bucket=demo-bucket'
curl 'http://127.0.0.1:8990/bucket/policy?bucket=demo-bucket'
curl -X PUT 'http://127.0.0.1:8990/bucket/versioning?bucket=demo-bucket&enabled=true'
curl -X PUT 'http://127.0.0.1:8990/bucket/lifecycle?bucket=minio-temp&prefix=temp&days=1'
curl http://127.0.0.1:8990/bucket/stats
```

学习点：

- 桶是对象存储顶层命名空间，通常按业务域、安全等级、生命周期策略拆桶。
- `public-read` 只适合公共图片、静态资源、公开文档，不适合私有附件。
- 生命周期规则不是立即执行，MinIO 后台会按规则周期扫描。

### 3. 对象上传

```bash
curl -X POST http://127.0.0.1:8990/upload/basic -F 'file=@/path/to/demo.png'
curl -X POST http://127.0.0.1:8990/upload/text \
  -H 'Content-Type: application/json' \
  -d '{"bucket":"default-buckets","fileName":"notes/readme.txt","content":"hello minio","contentType":"text/plain","overwrite":true,"metadata":{"biz":"note"},"tags":{"type":"text"}}'
curl -X POST 'http://127.0.0.1:8990/upload/report?objectName=reports/sales.csv&rowCount=20'
curl -X POST http://127.0.0.1:8990/upload/prepare-local-sample
curl -X POST 'http://127.0.0.1:8990/upload/local?relativePath=sample/import.txt&bucket=default-buckets&objectName=imports/import.txt&overwrite=true'
curl -X POST 'http://127.0.0.1:8990/upload/stream?objectName=streams/generated.txt&repeatTimes=5000'
```

学习点：

- 表单上传最常见，但真实项目仍要校验后缀、Content-Type、大小和业务权限。
- 文本上传适合笔记、协议、配置文件、日志摘要。
- CSV 报表上传适合导出中心，上传成功后给用户下载链接。
- 流式上传避免应用服务器保存临时文件，但要注意流只能读取一次，SDK 需要可靠获取长度或分片。

### 4. 查看、预览、下载

```bash
curl 'http://127.0.0.1:8990/object/list?bucket=default-buckets&prefix=demo/&recursive=true'
curl 'http://127.0.0.1:8990/object/folders?bucket=default-buckets&prefix=demo/'
curl 'http://127.0.0.1:8990/object/stat?bucket=default-buckets&objectName=demo/hello.txt'
curl 'http://127.0.0.1:8990/object/text-preview?bucket=default-buckets&objectName=demo/hello.txt'
curl -L 'http://127.0.0.1:8990/object/download?bucket=default-buckets&objectName=demo/hello.txt'
curl -L 'http://127.0.0.1:8990/object/preview?bucket=default-buckets&objectName=demo/hello.txt'
curl -H 'Range: bytes=0-10' 'http://127.0.0.1:8990/object/range?bucket=default-buckets&objectName=demo/hello.txt'
curl 'http://127.0.0.1:8990/object/download-to-local?bucket=default-buckets&objectName=demo/hello.txt'
```

学习点：

- 对象存储没有真实目录，`prefix=demo/` 只是 key 前缀。
- `/object/download` 与 `/object/preview` 都直接写 `HttpServletResponse`，不能返回 JSON，否则二进制文件会被统一响应包装破坏。
- `/object/range` 返回 `206 Partial Content`，是音视频拖动进度条的基础。
- `/object/download-to-local` 演示业务节点从文件中心拉取并缓存到本地。

### 5. 文件维护、复制、移动、删除、回收站

```bash
curl -X POST 'http://127.0.0.1:8990/object/copy?sourceBucket=default-buckets&sourceObjectName=demo/hello.txt&targetBucket=minio-document&targetObjectName=archive/hello.txt&overwrite=true'
curl -X POST 'http://127.0.0.1:8990/object/move?sourceBucket=default-buckets&sourceObjectName=demo/hello.txt&targetBucket=minio-document&targetObjectName=moved/hello.txt&overwrite=true'
curl -X DELETE 'http://127.0.0.1:8990/object/delete?bucket=minio-document&objectName=moved/hello.txt'
curl -X DELETE 'http://127.0.0.1:8990/object/delete-batch?bucket=minio-document' -H 'Content-Type: application/json' -d '["archive/hello.txt"]'
curl -X POST 'http://127.0.0.1:8990/object/recycle-move?bucket=default-buckets&objectName=notes/readme.txt&overwrite=true'
curl -X POST 'http://127.0.0.1:8990/object/recycle-restore?bucket=default-buckets&recycleObjectName=recycle/YYYY-MM-DD/URL_ENCODED_NAME&overwrite=true'
```

学习点：

- 对象存储没有真正的“重命名”，移动通常是复制后删除源对象。
- 回收站可通过 `recycle/` 前缀模拟软删除，并结合生命周期自动清理。
- 批量删除和目录清理接口适合管理后台，但生产环境必须加权限和审计。

### 6. 预签名、直传、匿名访问

```bash
curl 'http://127.0.0.1:8990/access/presign-get?bucket=default-buckets&objectName=demo/hello.txt&expiresSeconds=600'
curl 'http://127.0.0.1:8990/access/presign-put?bucket=default-buckets&objectName=client/direct.txt&expiresSeconds=600'
curl 'http://127.0.0.1:8990/access/form-upload?bucket=default-buckets&objectName=form/direct.txt&expiresMinutes=10'
curl -X POST 'http://127.0.0.1:8990/access/direct-url?bucket=default-buckets&objectName=demo/hello.txt'
```

学习点：

- 私有文件不要直接暴露永久 URL，应通过后端鉴权或预签名 URL 访问。
- PUT 预签名适合大文件不经过业务服务器，直接由浏览器/客户端上传。
- 表单直传返回 `action` 和 `fields`，前端把字段 append 到 `FormData` 后即可提交 MinIO。
- 匿名直链只有在桶策略允许公共读时才可用。

### 7. 大文件分片上传

```bash
curl -X POST http://127.0.0.1:8990/chunk/init \
  -H 'Content-Type: application/json' \
  -d '{"bucket":"minio-document","fileName":"large.zip","totalChunks":2,"contentType":"application/zip"}'

curl -X POST 'http://127.0.0.1:8990/chunk/upload?sessionId=会话ID&chunkIndex=0' -F 'chunk=@/path/to/part0.bin'
curl -X POST 'http://127.0.0.1:8990/chunk/upload?sessionId=会话ID&chunkIndex=1' -F 'chunk=@/path/to/part1.bin'
curl http://127.0.0.1:8990/chunk/progress/会话ID
curl -X POST http://127.0.0.1:8990/chunk/merge \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"会话ID","targetBucket":"minio-document","targetObjectName":"merged/large.zip","deleteChunksAfterMerge":true}'
```

学习点：

- S3/MinIO multipart 非最后一片通常至少 5MiB，本模块默认配置 6MiB。
- 教程使用临时对象 + `composeObject` 合并，便于理解分片上传状态；生产环境也可用 SDK 原生 multipart API 或上传管理器。
- 当前会话保存在内存，适合学习；生产环境应使用 Redis、数据库或对象存储元数据保存会话，避免应用重启后丢失。

### 8. 图片、头像、缩略图

```bash
curl -X POST 'http://127.0.0.1:8990/image/avatar?userId=user001&makePublic=true' -F 'file=@/path/to/avatar.png'
curl -X POST http://127.0.0.1:8990/image/upload -F 'file=@/path/to/photo.jpg'
curl -L 'http://127.0.0.1:8990/image/thumb?bucket=minio-avatar&objectName=avatars/user001/avatar.png&size=128'
```

学习点：

- 头像对象路径通常按用户隔离，例如 `avatars/{userId}/avatar.png`。
- 生产系统更常见的是上传时异步生成缩略图，列表页只展示缩略图，详情页展示原图。
- PNG 可保留透明背景；非 PNG 示例输出 JPEG，并使用白色背景填充。

### 9. 元数据、标签、版本

```bash
curl -X PUT 'http://127.0.0.1:8990/metadata/user-metadata?bucket=default-buckets&objectName=demo/hello.txt' \
  -H 'Content-Type: application/json' \
  -d '{"values":{"owner":"zhaojh","biz":"demo"}}'

curl -X PUT 'http://127.0.0.1:8990/metadata/tags?bucket=default-buckets&objectName=demo/hello.txt' \
  -H 'Content-Type: application/json' \
  -d '{"values":{"grade":"normal","cleanup":"30d"}}'

curl 'http://127.0.0.1:8990/metadata/versions?bucket=demo-bucket&objectName=demo/hello.txt'
```

学习点：

- User Metadata 适合轻量业务上下文，例如来源、负责人、业务单号。
- Tags 适合治理规则，例如保留周期、密级、是否可清理。
- 查询版本历史前需要先开启桶版本控制。

## 五、接口分组

| 分组 | 路径 | 典型接口 |
|---|---|---|
| 教程入口 | `/tutorial` | `/index`、`/config`、`/init-buckets`、`/check`、`/stats`、`/prepare-demo` |
| 桶管理 | `/bucket` | `/list`、`/create`、`/exists`、`/delete`、`/public-read`、`/policy`、`/versioning`、`/lifecycle`、`/tags`、`/stats` |
| 对象查看与维护 | `/object` | `/upload`、`/upload-text`、`/create-demo`、`/upload-multiple`、`/list`、`/folders`、`/stat`、`/exists`、`/download`、`/preview`、`/range`、`/text-preview`、`/download-to-local`、`/copy`、`/move`、`/delete`、`/delete-batch`、`/delete-prefix`、`/recycle-move`、`/recycle-restore` |
| 上传场景 | `/upload` | `/basic`、`/text`、`/multiple`、`/local`、`/prepare-local-sample`、`/stream`、`/report`、`/temp` |
| 大文件分片 | `/chunk` | `/init`、`/upload`、`/progress/{sessionId}`、`/merge`、`/abort/{sessionId}` |
| 临时访问与直传 | `/access` | `/presign-get`、`/presign-put`、`/form-upload`、`/direct-url` |
| 图片与头像 | `/image` | `/avatar`、`/upload`、`/thumb` |
| 元数据与版本 | `/metadata` | `/user-metadata`、`/tags`、`/versions` |
| 旧接口兼容 | `/file` | `/uploadfile`、`/listBuckets`、`/listFiles`、`/folderList`、`/downloadFile`、`/deleteFile`、`/deleteBucket`、`/copyObject`、`/getObjectInfo`、`/getPresignedObjectUrl`、`/listAllFile` |

## 六、代码结构

```
com.example.minio
├── MinioApplication.java              启动类，显式启用教程配置属性
├── common
│   └── MinioErrorEnum.java            对象存储业务错误码
├── config
│   ├── MinioTutorialProperties.java   minio-tutorial.* 教程配置绑定
│   └── MinioSwaggerConfig.java        OpenAPI 文档信息
├── controller
│   ├── FileController.java            旧 /file/* 兼容入口
│   ├── MinioTutorialController.java   教程导航、初始化、健康检查
│   ├── MinioBucketController.java     桶管理能力
│   ├── MinioObjectController.java     对象浏览、下载、预览、维护
│   ├── MinioUploadController.java     上传场景集合
│   ├── MinioChunkUploadController.java大文件分片上传
│   ├── MinioAccessController.java     预签名与浏览器直传
│   ├── MinioImageController.java      图片与头像
│   └── MinioMetadataController.java   元数据、标签、版本
├── dto
│   ├── TextUploadRequest.java         文本上传请求
│   ├── ChunkInitRequest.java          分片初始化请求
│   ├── ChunkMergeRequest.java         分片合并请求
│   └── KeyValueRequest.java           元数据/标签通用键值请求
├── model
│   └── ChunkUploadSession.java        分片会话模型
├── service
│   ├── MinioBucketService.java        桶服务接口
│   ├── MinioObjectService.java        对象服务接口
│   ├── MinioAccessService.java        访问控制服务接口
│   ├── MinioChunkUploadService.java   分片上传服务接口
│   ├── MinioImageService.java         图片服务接口
│   ├── MinioMetadataService.java      元数据服务接口
│   └── impl                           各场景实现，详细注释集中在这一层
├── util
│   ├── MinioExecution.java            统一把 MinIO 异常转成 BizException
│   ├── MinioObjectUtils.java          对象名清洗、路径安全、后缀校验
│   ├── ContentTypeUtils.java          后缀推断 MIME、可 inline 类型判断
│   └── StorageFormatUtils.java        文件大小和日期格式化
└── vo
    ├── BucketSummaryVo.java           桶摘要
    ├── StorageObjectVo.java           对象视图
    ├── UploadResultVo.java            上传结果
    ├── ChunkSessionVo.java            分片会话视图
    ├── PresignedUrlVo.java            预签名 URL
    ├── PresignedFormVo.java           表单直传参数
    ├── TextPreviewVo.java             文本预览
    ├── StorageStatsVo.java            容量统计
    └── LocalFileVo.java               本地文件路径结果
```

## 七、配置说明

`application-dev.yml` 分成两组：

```yaml
minio:
  url: http://172.16.75.105:9000
  accessKey: root
  secretKey: 12345678
  bucketName: default-buckets
```

这是公共 starter 创建 `MinioClient` 需要的连接配置。

```yaml
minio-tutorial:
  publicBaseUrl: http://172.16.75.105:9000
  defaultBucket: default-buckets
  avatarBucket: minio-avatar
  documentBucket: minio-document
  publicBucket: minio-public
  tempBucket: minio-temp
  exportBucket: minio-export
  chunkBucket: minio-chunk
  localFileRoot: /tmp/springboot-minio/local-files
  downloadRoot: /tmp/springboot-minio/downloads
  maxUploadSize: 20971520
  chunkPartSize: 6291456
  maxChunkCount: 1000
  presignDefaultSeconds: 600
  presignMaxSeconds: 604800
  maxTextPreviewBytes: 262144
  thumbnailSize: 128
```

这是教程业务场景配置，不与 MinIO SDK 连接配置混在一起。

## 八、安全与边界

- 本模块会直接操作对象存储，生产环境必须接入登录鉴权、角色权限、业务归属校验和审计日志。
- 不允许通过接口读取任意服务器本地文件。`/upload/local` 只允许读取 `minio-tutorial.localFileRoot` 下的相对路径。
- 不允许下载任意服务器路径。`/object/download-to-local` 只允许写入 `minio-tutorial.downloadRoot` 下的相对路径。
- 对象名会清洗危险路径片段，避免 `../` 造成非预期层级访问。
- 预签名 URL 有时效，不应长期落库或暴露给第三方。
- 公共读桶只能放公共资源，不要放合同、身份证、私有附件等敏感文件。

## 九、常见问题

### `/tutorial/check` 返回 1100 或 MinIO 操作失败

检查 MinIO 是否启动：

```bash
curl -i http://172.16.75.105:9000/minio/health/live
```

如果返回 `502`、连接拒绝或网络不可达，本模块无法完成真实对象存储操作。需要先启动 MinIO 或修正虚拟机网络。

### 上传接口能返回但文件无法匿名打开

私有桶默认不允许匿名访问。需要先调用 `/bucket/public-read` 或改用 `/access/presign-get` 生成的临时 URL。

### 分片合并失败

常见原因：

- 分片未全部上传，或 `totalChunks` 与实际上传数量不一致。
- 除最后一片外，某片小于 5MiB。
- 应用重启导致内存中的分片会话丢失；教程实现不持久化会话。

### 下载接口返回 JSON 而不是文件

下载和缩略图接口直接写 `HttpServletResponse`。如果返回体被统一响应包装，说明接口错误地返回了 Java 对象。保持 `void` 方法签名并手动输出流。

## 十、开发约定

- 不新增测试目录，不写单元测试；通过编译、打包、启动和真实 MinIO 操作验证。
- 配置不使用 `${...}` 占位符。
- 新增接口时保持统一返回 `ResultBody`；二进制输出接口返回 `void` 并直接写响应流。
- 新增场景时优先在 `service/impl` 加详细中文注释，Controller 只负责参数入口和 OpenAPI 标签。
