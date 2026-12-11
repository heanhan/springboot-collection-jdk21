package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.TravelInvoiceCreateDto;
import com.example.sharding.model.vo.InvoiceAuditVo;
import com.example.sharding.model.vo.TravelInvoiceVo;
import com.example.sharding.service.TravelInvoiceService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 发票接口 —— 分片审计场景（profile = sharding）
 *
 * <p>建议调用顺序：create → user/{userId} → audit-compare。
 * 其中 {@code /audit-compare} 是本模块唯一「故意让 SQL 报错」的接口，返回值里会带上原始异常文案。
 */
@RequestMapping(value = "/api/invoice")
@RestController
public class TravelInvoiceController {

    @Resource
    private TravelInvoiceService travelInvoiceService;

    /**
     * 新增发票：带分库键，审计直接放行
     */
    @PostMapping("/create")
    public ResultBody<TravelInvoiceVo> create(@Valid @RequestBody final TravelInvoiceCreateDto dto) {
        return ResultBody.success(travelInvoiceService.create(dto));
    }

    /**
     * 按用户查询发票
     */
    @GetMapping("/user/{userId}")
    public ResultBody<List<TravelInvoiceVo>> listByUser(@PathVariable final Long userId) {
        return ResultBody.success(travelInvoiceService.listByUser(userId));
    }

    /**
     * 审计对照：无分片键查询被拦截 vs 内联 Hint 关闭审计后全扇出
     */
    @GetMapping("/audit-compare")
    public ResultBody<InvoiceAuditVo> auditCompare() {
        return ResultBody.success(travelInvoiceService.compareAudit());
    }

    /**
     * 开票状态流转（必须同时给分库键 userId）
     */
    @PutMapping("/status")
    public ResultBody<TravelInvoiceVo> updateStatus(@RequestParam final Long userId,
                                                   @RequestParam final Long id,
                                                   @RequestParam final String invoiceStatus) {
        return ResultBody.success(travelInvoiceService.updateStatus(id, userId, invoiceStatus));
    }
}
