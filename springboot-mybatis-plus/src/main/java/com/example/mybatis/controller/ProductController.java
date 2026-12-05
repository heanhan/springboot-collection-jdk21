package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.Product;
import com.example.mybatis.model.vo.StockDeductVo;
import com.example.mybatis.service.ProductService;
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
 * 商品示例：乐观锁、条件更新、JSON 列表字段、批量插入。
 */
@Tag(name = "商品管理-乐观锁/条件更新/批量插入")
@Validated
@RestController
@RequestMapping("/tutorial/product")
public class ProductController {

    @Resource
    private ProductService productService;

    @Operation(summary = "新增或更新商品")
    @PostMapping("/save")
    public ResultBody<Long> save(@RequestBody Product product) {
        product.setVersion(product.getVersion() == null ? 0 : product.getVersion());
        productService.saveOrUpdate(product);
        return ResultBody.success(product.getId());
    }

    @Operation(summary = "insertBatchSomeColumn 批量插入商品")
    @PostMapping("/batch")
    public ResultBody<Integer> batch(@RequestBody List<Product> products) {
        return ResultBody.success(productService.batchInsertBySqlInjector(products));
    }

    @Operation(summary = "低库存分页")
    @GetMapping("/lowStock")
    public ResultBody<IPage<Product>> lowStock(@RequestParam(defaultValue = "1") long current,
                                               @RequestParam(defaultValue = "10") long size,
                                               @RequestParam(defaultValue = "10") Integer threshold) {
        return ResultBody.success(productService.lowStockPage(current, size, threshold));
    }

    @Operation(summary = "乐观锁扣减库存")
    @PostMapping("/deductOptimistic")
    public ResultBody<Product> deductOptimistic(@RequestBody @Validated StockDeductVo vo) {
        return ResultBody.success(productService.deductByOptimisticLock(vo));
    }

    @Operation(summary = "条件更新扣减库存")
    @PostMapping("/deductCondition")
    public ResultBody<Product> deductCondition(@RequestBody @Validated StockDeductVo vo) {
        return ResultBody.success(productService.deductByCondition(vo));
    }
}
