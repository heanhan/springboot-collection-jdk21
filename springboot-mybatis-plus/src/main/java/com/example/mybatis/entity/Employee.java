package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.example.mybatis.enums.EmployeeStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 员工表。
 *
 * <p>这张表用来集中演示 MyBatis-Plus 实体映射：</p>
 * <ul>
 *     <li>主键策略：数据库自增。</li>
 *     <li>枚举入库：{@code status} 使用 {@code @EnumValue}，数据库中存整型 code。</li>
 *     <li>JSON 字段：{@code extraInfo} 使用 {@code JacksonTypeHandler}，数据库列是 MySQL {@code json}。</li>
 *     <li>乐观锁/逻辑删除：继承 {@link BaseEntity} 的 {@code version}、{@code deleted}。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "mp_employee", autoResultMap = true)
public class Employee extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String empNo;

    private String name;

    private Long deptId;

    private BigDecimal salary;

    private EmployeeStatus status;

    /**
     * 额外扩展信息。
     *
     * <p>{@code autoResultMap = true} 很关键，否则 MP 生成的 resultMap 不知道这个字段需要
     * TypeHandler，查询 JSON 时可能无法映射回 Map。</p>
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> extraInfo;
}
