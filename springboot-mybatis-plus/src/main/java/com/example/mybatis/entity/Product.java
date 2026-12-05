package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品表。
 *
 * <p>这是并发库存扣减场景：当多个请求同时 {@code stock - 1} 时，仅靠普通 update 会覆盖更新。
 * MyBatis-Plus 乐观锁通过 {@code version} 字段让更新 SQL 变成：</p>
 *
 * <pre>{@code
 * UPDATE mp_product
 * SET stock = ?, version = version + 1
 * WHERE id = ? AND version = ?
 * }</pre>
 *
 * <p>如果 version 不匹配，影响行数为 0，业务层可以选择重试或返回冲突。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "mp_product", autoResultMap = true)
public class Product extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String productCode;

    private String productName;

    private BigDecimal price;

    private Integer stock;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> tags;
}
