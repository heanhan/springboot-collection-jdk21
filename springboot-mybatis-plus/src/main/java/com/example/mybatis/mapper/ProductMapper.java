package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.mybatis.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品 Mapper。
 *
 * <p>商品表用于演示批量插入、库存扣减、JSON 列表字段和低库存查询。</p>
 */
@Mapper
public interface ProductMapper extends BaseBatchMapper<Product> {

    /**
     * 条件低库存分页查询。
     */
    IPage<Product> selectLowStockPage(IPage<Product> page, @Param("threshold") Integer threshold);

    /**
     * 带库存条件的原子扣减示例。
     *
     * <p>这里不是使用 {@code @Version}，而是用 {@code stock >= #{quantity}} 作为更新条件。
     * 生产中扣库存更常见这种“条件更新”方案，因为它能避免超卖。</p>
     */
    int deductStock(@Param("id") Long id, @Param("quantity") Integer quantity);
}
