package com.example.mybatis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.OperationLog;
import com.example.mybatis.model.vo.OperationLogSaveVo;

/**
 * 操作日志服务。
 */
public interface OperationLogService extends IService<OperationLog> {

    OperationLog saveWithDynamicTable(OperationLogSaveVo vo);

    IPage<OperationLog> pageLogs(long current, long size, String module, String operator, String tableSuffix);
}
