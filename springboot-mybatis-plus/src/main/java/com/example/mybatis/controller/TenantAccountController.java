package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.TenantAccount;
import com.example.mybatis.model.vo.TenantAccountSaveVo;
import com.example.mybatis.service.TenantAccountService;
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

import java.util.List;

/**
 * 租户账号示例：演示多租户插件自动追加 tenant_id 条件。
 */
@Tag(name = "租户账号-多租户插件")
@Validated
@RestController
@RequestMapping("/tutorial/tenant")
public class TenantAccountController {

    @Resource
    private TenantAccountService tenantAccountService;

    @Operation(summary = "新增租户账号")
    @PostMapping("/save")
    public ResultBody<Long> save(@RequestBody @Validated TenantAccountSaveVo vo) {
        return ResultBody.success(tenantAccountService.saveAccount(vo));
    }

    @Operation(summary = "XML 查询租户账号，观察 SQL 自动追加 tenant_id")
    @GetMapping("/search")
    public ResultBody<List<TenantAccount>> search(@RequestParam(required = false) String keyword) {
        return ResultBody.success(tenantAccountService.search(keyword));
    }

    @Operation(summary = "BaseMapper 查询租户账号，同样会被租户插件改写")
    @GetMapping("/list")
    public ResultBody<List<TenantAccount>> list() {
        return ResultBody.success(tenantAccountService.list(new LambdaQueryWrapper<TenantAccount>()
                .orderByDesc(TenantAccount::getId)));
    }
}
