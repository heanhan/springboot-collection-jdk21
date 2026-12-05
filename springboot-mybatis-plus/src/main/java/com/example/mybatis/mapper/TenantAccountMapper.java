package com.example.mybatis.mapper;

import com.example.mybatis.entity.TenantAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 租户账号 Mapper。
 */
@Mapper
public interface TenantAccountMapper extends BaseBatchMapper<TenantAccount> {

    /**
     * XML 查询。多租户插件会改写这条 SQL，自动追加 tenant_id 条件。
     */
    List<TenantAccount> selectByKeyword(@Param("keyword") String keyword);
}
