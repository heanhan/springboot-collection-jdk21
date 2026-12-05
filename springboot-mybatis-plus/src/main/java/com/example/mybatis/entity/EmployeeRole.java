package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 员工角色中间表。
 *
 * <p>学习点：</p>
 * <ul>
 *     <li>对象关系映射里多对多需要中间表，MyBatis-Plus 不自动处理关联表，需要手写 service 逻辑。</li>
 *     <li>中间表也建议有自增主键，方便分页、审计和问题排查；不要为了“语义纯粹”使用复合主键而让 ORM 变复杂。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_employee_role")
public class EmployeeRole extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long employeeId;

    private Long roleId;
}
