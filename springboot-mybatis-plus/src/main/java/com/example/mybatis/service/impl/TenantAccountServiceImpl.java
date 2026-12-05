package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.mybatis.entity.TenantAccount;
import com.example.mybatis.mapper.TenantAccountMapper;
import com.example.mybatis.model.vo.TenantAccountSaveVo;
import com.example.mybatis.service.TenantAccountService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 租户账号服务实现。
 *
 * <p>业务代码不要手动 set tenantId，也可以正常工作，因为多租户插件会在 MP/ XML SQL 上自动追加。
 * 这是理解“SQL 行级隔离”的关键：数据权限不一定靠 Java if 判断，可以在 SQL 层统一改写。</p>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class TenantAccountServiceImpl extends ServiceImpl<TenantAccountMapper, TenantAccount>
        implements TenantAccountService {

    @Resource
    private TenantAccountMapper tenantAccountMapper;

    @Override
    public List<TenantAccount> search(String keyword) {
        return tenantAccountMapper.selectByKeyword(keyword);
    }

    @Override
    public Long saveAccount(TenantAccountSaveVo vo) {
        TenantAccount account = new TenantAccount();
        BeanUtils.copyProperties(vo, account);
        save(account);
        return account.getId();
    }
}
