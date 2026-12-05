package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.dto.ChunkInitRequest;
import com.example.minio.dto.ChunkMergeRequest;
import com.example.minio.service.MinioChunkUploadService;
import com.example.minio.vo.ChunkSessionVo;
import com.example.minio.vo.UploadResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 大文件分片上传 / 断点续传场景。
 *
 * <p>推荐学习顺序：</p>
 * <ol>
 *     <li>调用 {@code /chunk/init}，传文件名和分片总数，得到 sessionId。</li>
 *     <li>按顺序调用 {@code /chunk/upload?sessionId=...&chunkIndex=0} 上传每个分片。</li>
 *     <li>调用 {@code /chunk/progress/{sessionId}} 查看已完成分片。</li>
 *     <li>全部分片完成后调用 {@code /chunk/merge} 合并为正式文件。</li>
 *     <li>若中途放弃，调用 {@code /chunk/abort/{sessionId}} 清理临时分片。</li>
 * </ol>
 *
 * <p><b>前端切片建议</b>：除最后一片外，每片大小不小于 5MiB。本教程默认使用配置中的
 * {@code minio-tutorial.chunkPartSize}，当前开发环境为 6MiB。</p>
 */
@Tag(name = "04-大文件分片上传", description = "初始化会话、上传分片、查询进度、合并文件、取消会话")
@RestController
@RequestMapping("/chunk")
public class MinioChunkUploadController {

    @Resource
    private MinioChunkUploadService chunkService;

    @Operation(summary = "初始化分片会话")
    @PostMapping("/init")
    public ResultBody<ChunkSessionVo> init(@RequestBody ChunkInitRequest request) {
        return ResultBody.success(chunkService.init(request));
    }

    @Operation(summary = "上传单个分片", description = "chunkIndex 从 0 开始，前端每上传一片就追加一次进度")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<ChunkSessionVo> upload(@Parameter(description = "init 返回的 sessionId") @RequestParam String sessionId,
                                             @Parameter(description = "分片序号，从 0 开始") @RequestParam int chunkIndex,
                                             @RequestParam MultipartFile chunk) {
        return ResultBody.success(chunkService.uploadChunk(sessionId, chunkIndex, chunk));
    }

    @Operation(summary = "查询分片进度", description = "刷新页面后可凭 sessionId 继续查询")
    @GetMapping("/progress/{sessionId}")
    public ResultBody<ChunkSessionVo> progress(@PathVariable String sessionId) {
        return ResultBody.success(chunkService.progress(sessionId));
    }

    @Operation(summary = "合并分片", description = "分片全部上传后，把临时对象合并为正式对象")
    @PostMapping("/merge")
    public ResultBody<UploadResultVo> merge(@RequestBody ChunkMergeRequest request) {
        return ResultBody.success(chunkService.merge(request));
    }

    @Operation(summary = "取消分片上传", description = "删除临时分片并移除会话")
    @DeleteMapping("/abort/{sessionId}")
    public ResultBody<Void> abort(@PathVariable String sessionId) {
        chunkService.abort(sessionId);
        return ResultBody.success();
    }
}
