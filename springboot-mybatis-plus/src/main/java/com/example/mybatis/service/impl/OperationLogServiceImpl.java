package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exceptins.BizException;
import com.example.mybatis.config.DynamicTableNameHolder;
import com.example.mybatis.config.MybatisPlusTutorialProperties;
import com.example.mybatis.entity.OperationLog;
import com.example.mybatis.mapper.OperationLogMapper;
import com.example.mybatis.model.vo.OperationLogSaveVo;
import com.example.mybatis.service.OperationLogService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * 操作日志服务实现。
 *
 * <p>动态表名的核心不是 MP 本身，而是“调用 SQL 前把表后缀放到当前线程里，调用后清理”。
 * 忘记清理会导致线程复用后串表，这是 ThreadLocal 最容易踩的坑。</p>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class OperationLogServiceImpl extends ServiceImpl<OperationLogMapper, OperationLog> implements OperationLogService {

    private static final DateTimeFormatter MONTH_SUFFIX = DateTimeFormatter.ofPattern("yyyyMM");

    @Resource
    private OperationLogMapper operationLogMapper;

    @Resource
    private MybatisPlusTutorialProperties properties;

    @Override
    public OperationLog saveWithDynamicTable(OperationLogSaveVo vo) {
        if (!properties.dynamicTableEnabled()) {
            throw new BizException("动态表名演示已关闭，请先开启 mybatis-plus-tutorial.dynamic-table-enabled");
        }
        validateSuffix(vo.getTableSuffix());
        OperationLog log = new OperationLog();
        BeanUtils.copyProperties(vo, log);
        log.setOperationTime(LocalDateTime.now());
        try {
            DynamicTableNameHolder.set(vo.getTableSuffix());
            operationLogMapper.insert(log);
        } finally {
            DynamicTableNameHolder.clear();
        }
        log.setPhysicalTable(resolvePhysicalTable(vo.getTableSuffix()));
        return log;
    }

    @Override
    public IPage<OperationLog> pageLogs(long current, long size, String module, String operator, String tableSuffix) {
        if (!properties.dynamicTableEnabled()) {
            throw new BizException("动态表名演示已关闭，请先开启 mybatis-plus-tutorial.dynamic-table-enabled");
        }
        validateSuffix(tableSuffix);
        Page<OperationLog> page = new Page<>(current, size);
        try {
            DynamicTableNameHolder.set(tableSuffix);
            return operationLogMapper.selectLogPage(page, module, operator);
        } finally {
            DynamicTableNameHolder.clear();
        }
    }

    private void validateSuffix(String tableSuffix) {
        if (!StringUtils.hasText(tableSuffix)) {
            return;
        }
        if (!tableSuffix.matches("\\d{6}")) {
            throw new BizException("表名后缀只允许 6 位数字，例如 202612");
        }
        YearMonth.parse(tableSuffix, java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
    }

    private String resolvePhysicalTable(String tableSuffix) {
        return StringUtils.hasText(tableSuffix) ? "mp_operation_log_" + tableSuffix : "mp_operation_log";
    }
}
