package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色表。
 *
 * <p>RBAC 示例表：角色本身没有复杂逻辑，重点在于通过中间表和员工建立多对多关系。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_role")
public class Role extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String roleCode;

    private String roleName;
}
