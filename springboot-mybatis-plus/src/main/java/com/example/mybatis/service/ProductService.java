package com.example.mybatis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.Product;
import com.example.mybatis.model.vo.StockDeductVo;

import java.util.List;

/**
 * 商品服务。
 */
public interface ProductService extends IService<Product> {

    int batchInsertBySqlInjector(List<Product> products);

    IPage<Product> lowStockPage(long current, long size, Integer threshold);

    /**
     * 使用乐观锁 version 扣减库存。
     */
    Product deductByOptimisticLock(StockDeductVo vo);

    /**
     * 使用条件更新 {@code stock >= quantity} 扣减库存。
     */
    Product deductByCondition(StockDeductVo vo);
}
