package com.example.mybatis.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.TenantAccount;
import com.example.mybatis.model.vo.TenantAccountSaveVo;

import java.util.List;

/**
 * 租户账号服务。
 */
public interface TenantAccountService extends IService<TenantAccount> {

    List<TenantAccount> search(String keyword);

    Long saveAccount(TenantAccountSaveVo vo);
}
