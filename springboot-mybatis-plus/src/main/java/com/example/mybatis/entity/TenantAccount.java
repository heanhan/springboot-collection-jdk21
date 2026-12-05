package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 租户账号表。
 *
 * <p>表名故意以 {@code mp_tenant_} 开头，这样 {@code MybatisPlusConfig} 中的多租户插件只处理
 * 这类表，不会给旧 {@code user} 表强行拼 {@code tenant_id}。</p>
 *
 * <p>多租户插件会在查询/更新/删除 SQL 上追加：</p>
 * <pre>{@code AND tenant_id = '当前租户'}</pre>
 * <p>插入时也会自动补 {@code tenant_id} 列，业务层不需要手动 set。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_tenant_account")
public class TenantAccount extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantId;

    private String accountNo;

    private String accountName;
}
