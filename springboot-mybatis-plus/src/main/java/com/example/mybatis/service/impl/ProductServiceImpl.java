package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exceptins.BizException;
import com.example.mybatis.entity.Product;
import com.example.mybatis.mapper.ProductMapper;
import com.example.mybatis.model.vo.StockDeductVo;
import com.example.mybatis.service.ProductService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 商品服务实现。
 *
 * <p>库存场景重点不是“会不会更新”，而是“并发时会不会扣错”。这里给出两种方案：</p>
 * <ol>
 *     <li>{@code @Version} 乐观锁：适合先查询、再修改对象、再提交的场景。</li>
 *     <li>条件更新 {@code stock >= quantity}：适合只关心库存是否足够的扣减场景。</li>
 * </ol>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements ProductService {

    @Resource
    private ProductMapper productMapper;

    @Override
    public int batchInsertBySqlInjector(List<Product> products) {
        if (CollectionUtils.isEmpty(products)) {
            throw new BizException("商品列表不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        for (Product product : products) {
            product.setId(null);
            product.setCreateTime(now);
            product.setUpdateTime(now);
            product.setCreateBy("tutorial");
            product.setUpdateBy("tutorial");
            product.setDeleted(0);
            product.setVersion(0);
        }
        return productMapper.insertBatchSomeColumn(products);
    }

    @Override
    public IPage<Product> lowStockPage(long current, long size, Integer threshold) {
        Page<Product> page = new Page<>(current, size);
        return productMapper.selectLowStockPage(page, threshold == null ? 10 : threshold);
    }

    @Override
    public Product deductByOptimisticLock(StockDeductVo vo) {
        int retryTimes = vo.getRetryTimes() == null || vo.getRetryTimes() < 0 ? 3 : vo.getRetryTimes();
        for (int attempt = 0; attempt <= retryTimes; attempt++) {
            Product product = productMapper.selectById(vo.getProductId());
            if (product == null) {
                throw new BizException("商品不存在或已删除");
            }
            if (product.getVersion() == null) {
                throw new BizException("商品缺少 version 字段，无法使用乐观锁");
            }
            if (product.getStock() < vo.getQuantity()) {
                throw new BizException("库存不足");
            }
            product.setStock(product.getStock() - vo.getQuantity());
            boolean success = updateById(product);
            if (success) {
                return productMapper.selectById(product.getId());
            }
        }
        throw new BizException("库存扣减失败：版本冲突，请稍后重试");
    }

    @Override
    public Product deductByCondition(StockDeductVo vo) {
        int affected = productMapper.deductStock(vo.getProductId(), vo.getQuantity());
        if (affected == 0) {
            throw new BizException("库存不足或商品不存在");
        }
        return productMapper.selectById(vo.getProductId());
    }
}
