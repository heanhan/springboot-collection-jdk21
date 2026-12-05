package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.OperationLog;
import com.example.mybatis.model.vo.OperationLogSaveVo;
import com.example.mybatis.service.OperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志示例：动态表名插件。
 *
 * <p>业务代码写逻辑表 {@code mp_operation_log}，插件根据当前线程里的后缀改写物理表。</p>
 */
@Tag(name = "操作日志-动态表名")
@Validated
@RestController
@RequestMapping("/tutorial/operation-log")
public class OperationLogController {

    @Resource
    private OperationLogService operationLogService;

    @Operation(summary = "写入操作日志，可指定月份表后缀")
    @PostMapping("/save")
    public ResultBody<OperationLog> save(@RequestBody @Validated OperationLogSaveVo vo) {
        return ResultBody.success(operationLogService.saveWithDynamicTable(vo));
    }

    @Operation(summary = "分页查询操作日志，可指定月份表后缀")
    @GetMapping("/page")
    public ResultBody<IPage<OperationLog>> page(@RequestParam(defaultValue = "1") long current,
                                                @RequestParam(defaultValue = "10") long size,
                                                @RequestParam(required = false) String module,
                                                @RequestParam(required = false) String operator,
                                                @RequestParam(required = false) String tableSuffix) {
        return ResultBody.success(operationLogService.pageLogs(current, size, module, operator, tableSuffix));
    }
}
