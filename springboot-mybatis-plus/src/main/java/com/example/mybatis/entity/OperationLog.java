package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 操作日志表。
 *
 * <p>业务上通常把日志按月拆表，例如 {@code mp_operation_log_202612}。本实体对应的逻辑表名是
 * {@code mp_operation_log}，真正访问哪张物理表由 {@code DynamicTableNameInnerInterceptor} 决定。</p>
 *
 * <p>学习点：</p>
 * <ul>
 *     <li>逻辑实体和物理表不是强绑定的，MP 插件可以在运行期改写表名。</li>
 *     <li>表名必须受控，不能让用户传什么就查什么，否则存在 SQL 注入风险。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_operation_log")
public class OperationLog extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String operationModule;

    private String operationType;

    private String operationDetail;

    private String operator;

    private LocalDateTime operationTime;

    /**
     * 仅用于接口返回，告诉学习者这次 SQL 实际落到哪张物理表。
     */
    @TableField(exist = false)
    private String physicalTable;
}
