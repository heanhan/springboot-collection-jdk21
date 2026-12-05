package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 部门表。
 *
 * <p>学习点：</p>
 * <ul>
 *     <li>{@code parentId} 自关联可以构造树形结构，MP 本身不认识“树”，需要业务层或 SQL 组装。</li>
 *     <li>本模块新表统一使用 {@code mp_} 前缀，和最初示例 {@code user} 表隔离，避免破坏历史数据。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_dept")
public class Department extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String deptName;

    private Long parentId;

    private String leader;
}
