package com.example.sharding.service;

import com.example.sharding.model.dto.TravelInvoiceCreateDto;
import com.example.sharding.model.vo.InvoiceAuditVo;
import com.example.sharding.model.vo.TravelInvoiceVo;

import java.util.List;

/**
 * 发票服务 —— 分片审计（DML_SHARDING_CONDITIONS）专项演示
 *
 * <p>与订单服务的分工：订单服务演示「路由怎么算」，发票服务演示「路由不让怎么办」。
 * 审计器会在路由之前检查 SQL 是否携带分片键条件，缺失即抛异常，用来阻断「一条 UPDATE 打穿所有分片」这类事故。
 */
public interface TravelInvoiceService {

    /**
     * 新增发票：INSERT 带 user_id（分库键）与 SNOWFLAKE 生成的 id（分表键），审计直接放行
     */
    TravelInvoiceVo create(TravelInvoiceCreateDto dto);

    /**
     * 按用户查询：WHERE 中含分片键，审计放行，只命中一个数据源的两张表
     */
    List<TravelInvoiceVo> listByUser(Long userId);

    /**
     * 审计对照实验：先跑一条无分片键的查询（预期被拦），再用内联 SQL Hint 关闭审计跑同一条（预期全扇出）
     */
    InvoiceAuditVo compareAudit();

    /**
     * 开票状态流转：带分片键的 UPDATE
     */
    TravelInvoiceVo updateStatus(Long id, Long userId, String invoiceStatus);
}
