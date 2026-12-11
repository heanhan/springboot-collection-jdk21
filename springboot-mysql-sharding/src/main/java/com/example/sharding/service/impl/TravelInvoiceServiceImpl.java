package com.example.sharding.service.impl;

import com.example.common.exceptins.BizException;
import com.example.sharding.common.ShardingTutorialConstant;
import com.example.sharding.dao.TravelInvoiceDao;
import com.example.sharding.entity.TravelInvoice;
import com.example.sharding.enums.InvoiceStatus;
import com.example.sharding.model.dto.TravelInvoiceCreateDto;
import com.example.sharding.model.vo.InvoiceAuditVo;
import com.example.sharding.model.vo.TravelInvoiceVo;
import com.example.sharding.service.TravelInvoiceService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 发票服务实现 —— 让「分片审计」这件事在接口返回值里就能看清楚
 *
 * <p>{@link #compareAudit()} 刻意<b>不加</b> {@code @Transactional}：第一条查询必然失败，
 * 若与第二条查询共用一个事务，失败会把事务标记为 rollback-only，第二条查询根本执行不到，
 * 演示就看不出对比效果。让两次仓储调用各自使用独立事务，才能「一次报错、一次放行」同时返回。
 */
@Slf4j
@Service
public class TravelInvoiceServiceImpl implements TravelInvoiceService {

    /**
     * 分片数与总节点数：拼 routeHint 时说明「放行后为什么变成 4 条 SQL」
     */
    private static final int SHARD_COUNT = ShardingTutorialConstant.DATABASE_SHARD_COUNT;

    @Resource
    private TravelInvoiceDao travelInvoiceDao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelInvoiceVo create(final TravelInvoiceCreateDto dto) {
        TravelInvoice entity = new TravelInvoice();
        // 主键留给 ShardingSphere 生成：实体继承 BaseEntity，主键策略是 IDENTITY，INSERT 不含 id 列
        entity.setUserId(dto.getUserId());
        entity.setOrderId(dto.getOrderId());
        entity.setInvoiceTitle(dto.getInvoiceTitle());
        entity.setTaxNo(dto.getTaxNo());
        entity.setAmount(dto.getAmount());
        entity.setInvoiceStatus(null == dto.getInvoiceStatus() ? InvoiceStatus.APPLYING.name() : dto.getInvoiceStatus());
        entity.setIsDeleted(Boolean.FALSE);
        TravelInvoice saved = travelInvoiceDao.save(entity);
        if (null == saved.getId()) {
            throw new BizException("未能获取 ShardingSphere 生成的发票主键，请检查 keyGenerateStrategy 配置");
        }
        TravelInvoiceVo vo = toVo(saved);
        vo.setRouteHint(String.format("INSERT 带分库键 user_id=%d，分表键由 SNOWFLAKE 生成，审计器检查通过，只下发 1 条 SQL 到 %s",
                dto.getUserId(), previewNode(dto.getUserId(), saved.getId())));
        log.info("新增发票 id={}（userId={}），落点 {}", saved.getId(), dto.getUserId(), previewNode(dto.getUserId(), saved.getId()));
        return vo;
    }

    @Override
    public List<TravelInvoiceVo> listByUser(final Long userId) {
        List<TravelInvoice> entities = travelInvoiceDao.findByUserId(userId);
        List<TravelInvoiceVo> result = new ArrayList<TravelInvoiceVo>();
        for (TravelInvoice each : entities) {
            TravelInvoiceVo vo = toVo(each);
            vo.setRouteHint(String.format("WHERE 含分库键 user_id，审计放行，只查 ds_%d 的 2 张表；"
                    + "同库两表被合并成 1 条 UNION ALL，日志只有 1 行 Actual SQL", Math.abs(userId % SHARD_COUNT)));
            result.add(vo);
        }
        return result;
    }

    @Override
    public InvoiceAuditVo compareAudit() {
        InvoiceAuditVo vo = new InvoiceAuditVo();
        vo.setLogicTable(ShardingTutorialConstant.LOGIC_TABLE_TRAVEL_INVOICE);
        vo.setAuditName(ShardingTutorialConstant.AUDIT_NAME_DML_SHARDING_CONDITIONS);
        vo.setSqlHint(ShardingTutorialConstant.SQL_HINT_DISABLE_AUDIT);
        vo.setExpectedSqlCount(ShardingTutorialConstant.TOTAL_NODE_COUNT);
        vo.getSteps().add("第一步：执行 JPQL「select i from TravelInvoice i」，SQL 里没有任何分片键条件 → 预期被审计拦截");

        String blockedError;
        try {
            List<TravelInvoice> ignored = travelInvoiceDao.findAllWithoutShardingKey();
            blockedError = null;
            vo.setBlockedWithoutHint(Boolean.FALSE);
            vo.getSteps().add("第一步实际未被拦截（返回 " + ignored.size() + " 行），请确认规则文件里 t_travel_invoice 的 auditStrategy 是否被删除");
        } catch (Exception ex) {
            vo.setBlockedWithoutHint(Boolean.TRUE);
            blockedError = describeException(ex);
            vo.setBlockedMessage(blockedError);
            vo.getSteps().add("捕获异常：" + blockedError);
        }

        vo.getSteps().add("第二步：同一条无条件查询前面加上内联 Hint「" + ShardingTutorialConstant.SQL_HINT_DISABLE_AUDIT + "」，"
                + "ShardingSQLAuditor 发现该审计器在 disableAuditNames 中且 allowHintDisable=true，跳过检查");
        List<TravelInvoice> passed = travelInvoiceDao.findAllWithAuditDisabled();
        vo.setRowsWithAuditDisabled(passed.size());
        vo.getSteps().add("第二步放行，返回 " + passed.size() + " 行；命中 " + ShardingTutorialConstant.TOTAL_NODE_COUNT
                + " 个节点，但同库两表被合并，日志按库只有 2 条 UNION ALL 形式的 Actual SQL");

        vo.setNote("结论：分片审计拦的是「SQL 有没有分片键条件」，与语句是读还是写无关"
                + "（SelectStatement 属于 DMLStatement，所以 SELECT 同样被拦）。"
                + "allowHintDisable: true 是内联 Hint 生效的前提，且 Hint 里的审计器名必须小写，"
                + "因为 ShardingSQLAuditor 用 disableAuditNames.contains(name.toLowerCase()) 比较。"
                + "生产上更推荐的做法是不开 allowHintDisable，把「必须带分片键」变成硬约束。"
                + (null == blockedError ? "" : " 首次调用若无数据，行数会是 0，但审计检查发生在路由之前，空表同样会被拦。"));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelInvoiceVo updateStatus(final Long id, final Long userId, final String invoiceStatus) {
        int updated = travelInvoiceDao.updateStatus(id, userId, invoiceStatus);
        if (0 == updated) {
            throw new BizException("发票不存在或未命中分片，id=" + id + "，userId=" + userId);
        }
        List<TravelInvoice> entities = travelInvoiceDao.findByIdAndUserId(id, userId);
        if (entities.isEmpty()) {
            throw new BizException("更新后回读失败，id=" + id + "，userId=" + userId);
        }
        TravelInvoiceVo vo = toVo(entities.get(0));
        vo.setRouteHint(String.format("UPDATE 带库键 + 表键，只改写 %s 这一张表，1 条 Actual SQL（单节点不会被 UNION ALL 合并）",
                previewNode(userId, id)));
        return vo;
    }

    /**
     * 沿 cause 链收集异常类型与消息，拼成一行可读的报错说明
     *
     * <p>ShardingSphere 的原始异常会被 Hibernate 逐层包装
     * （DMLWithoutShardingKeyException → java.sql.SQLException → SQLGrammarException → …），
     * 只打印最外层看不到关键文案，因此这里把链上的信息串起来返回给调用方。
     */
    private String describeException(final Throwable throwable) {
        StringBuilder builder = new StringBuilder();
        Throwable current = throwable;
        int depth = 0;
        while (null != current && depth < 6) {
            if (builder.length() > 0) {
                builder.append(" <- ");
            }
            builder.append(current.getClass().getSimpleName()).append(": ").append(current.getMessage());
            if (null != current.getMessage() && current.getMessage().contains("Not allow DML operation")) {
                break;
            }
            current = current.getCause();
            depth++;
        }
        return builder.toString();
    }

    /**
     * 预期节点名：绝对值取余，与自定义 ABS_MOD 算法保持一致
     */
    private String previewNode(final Long userId, final Long id) {
        return "ds_" + Math.abs(userId % SHARD_COUNT) + "."
                + ShardingTutorialConstant.LOGIC_TABLE_TRAVEL_INVOICE + "_" + Math.abs(id % SHARD_COUNT);
    }

    /**
     * 实体转出参
     */
    private TravelInvoiceVo toVo(final TravelInvoice entity) {
        TravelInvoiceVo vo = new TravelInvoiceVo();
        vo.setId(entity.getId());
        vo.setUserId(entity.getUserId());
        vo.setOrderId(entity.getOrderId());
        vo.setInvoiceTitle(entity.getInvoiceTitle());
        vo.setTaxNo(entity.getTaxNo());
        vo.setAmount(entity.getAmount());
        vo.setInvoiceStatus(entity.getInvoiceStatus());
        vo.setCreatedTime(entity.getCreatedTime());
        return vo;
    }
}
