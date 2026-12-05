package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.mybatis.entity.OperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 操作日志 Mapper。
 *
 * <p>实体逻辑表名是 {@code mp_operation_log}，动态表名插件会根据 ThreadLocal 改写为
 * {@code mp_operation_log_yyyyMM}。XML 中也写逻辑表名即可。</p>
 */
@Mapper
public interface OperationLogMapper extends BaseBatchMapper<OperationLog> {

    /**
     * XML 分页查询日志。
     */
    IPage<OperationLog> selectLogPage(IPage<OperationLog> page,
                                      @Param("module") String module,
                                      @Param("operator") String operator);
}
