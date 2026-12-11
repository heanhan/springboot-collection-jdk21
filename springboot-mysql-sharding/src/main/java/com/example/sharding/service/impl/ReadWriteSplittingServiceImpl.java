package com.example.sharding.service.impl;

import com.example.sharding.dao.TravelOrderDao;
import com.example.sharding.entity.TravelOrder;
import com.example.sharding.enums.OrderStatus;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.TravelOrderVo;
import com.example.sharding.service.ReadWriteSplittingService;
import jakarta.annotation.Resource;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.apache.shardingsphere.infra.hint.HintManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 读写分离服务实现
 *
 * <p>与分库分表场景不同，这里没有分片规则，只有 {@code !READWRITE_SPLITTING} 规则：
 * 逻辑数据源 {@code travel_rw} 在应用侧就是普通数据源名，框架按 SQL 语义（写→主库，读→从库轮询）决定真实数据源。
 */
@Slf4j
@Service
public class ReadWriteSplittingServiceImpl implements ReadWriteSplittingService {

    /**
     * 演示写库时使用的备注，便于在返回体里一眼看出「这行来自主库」
     */
    private static final String WRITE_REMARK_PREFIX = "written-by-master-";

    @Resource
    private TravelOrderDao travelOrderDao;

    /**
     * 用于「无事务读」：绕开 Spring Data 仓储方法隐式开启的只读事务
     */
    @Resource
    private EntityManager entityManager;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelOrderVo create(final TravelOrderCreateDto dto) {
        // 读写分离场景的库里只有 t_travel_order 一张表（不分表），因此忽略明细列表
        TravelOrder entity = new TravelOrder();
        entity.setUserId(dto.getUserId());
        entity.setTravelId(dto.getTravelId());
        entity.setTravelDate(dto.getTravelDate());
        entity.setTotalAmount(dto.getTotalAmount());
        entity.setOrderStatus(null == dto.getOrderStatus() ? OrderStatus.CREATED.name() : dto.getOrderStatus());
        entity.setRemark(WRITE_REMARK_PREFIX + System.currentTimeMillis());
        entity.setStressTag("0");
        entity.setIsDeleted(Boolean.FALSE);
        TravelOrder saved = travelOrderDao.save(entity);
        log.info("写入完成，id={}：INSERT 固定路由到 rw_master；"
                + "注意本案例从库无主从复制，这条记录不会出现在 slave 库，需执行 02-seed-readwrite.sql 才能验证读负载均衡",
                saved.getId());
        return toVo(saved);
    }

    @Override
    public List<TravelOrderVo> readTwiceWithoutTransaction() {
        // 这里刻意不用 travelOrderDao.findAll()：Spring Data 的 SimpleJpaRepository 查询方法带
        // @Transactional(readOnly = true)，连接会进入事务，于是被 transactionalReadQueryStrategy=PRIMARY
        // 拉回主库，ROUND_ROBIN 根本轮不到从库（ReadwriteSplittingDataSourceRouter 的判定条件就是
        // connectionContext.getTransactionContext().isInTransaction()）。
        // 直接用 EntityManager 在无事务状态下执行，每次查询都从连接池取新连接，才是真实的「非事务读」。
        List<TravelOrder> first = queryAllWithoutTransaction();
        List<TravelOrder> second = queryAllWithoutTransaction();
        log.info("第一次查询 {} 行，第二次查询 {} 行；对比日志里 Actual SQL 的数据源名，"
                + "应在 rw_slave_0 / rw_slave_1 之间轮转；remark 字段也能看出数据来自哪个库", first.size(), second.size());
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        result.addAll(toVoList(first, "第 1 次读（非事务，预期一个从库）"));
        result.addAll(toVoList(second, "第 2 次读（非事务，预期另一个从库）"));
        return result;
    }

    /**
     * 无事务状态下执行全表查询，返回实体列表
     */
    private List<TravelOrder> queryAllWithoutTransaction() {
        return entityManager.createQuery("select o from TravelOrder o", TravelOrder.class).getResultList();
    }

    @Override
    @Transactional(readOnly = true, rollbackFor = Exception.class)
    public List<TravelOrderVo> readInsideTransaction() {
        // 处于事务中，transactionalReadQueryStrategy=PRIMARY 使 SELECT 走主库
        List<TravelOrder> orders = travelOrderDao.findAll();
        log.info("事务内查询返回 {} 行，Actual SQL 的数据源应为 rw_master", orders.size());
        return toVoList(orders, "事务内读（PRIMARY 策略 → rw_master）");
    }

    @Override
    public List<TravelOrderVo> readWithWriteRouteOnly() {
        try (HintManager hintManager = HintManager.getInstance()) {
            // 同样走无事务查询，否则「回到主库」可能是 PRIMARY 策略造成的，看不出 Hint 的作用
            hintManager.setWriteRouteOnly();
            List<TravelOrder> orders = queryAllWithoutTransaction();
            log.info("HintManager.setWriteRouteOnly() 后查询返回 {} 行，数据源应为 rw_master", orders.size());
            return toVoList(orders, "Hint 强制主库读（非事务，仅因 Hint 回到主库）");
        }
    }

    @Override
    public Map<String, String> transactionalStrategyComparison() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        result.put("PRIMARY（本案例采用）", "事务内所有 SELECT 固定走主库，一致性最好，主库压力最大；写后立即读场景推荐");
        result.put("FIXED", "事务内第一次 SELECT 按负载均衡选一个从库并记录到连接上下文，"
                + "后续 SELECT 复用同一从库，避免同一事务内在多个从库间跳变导致的数据版本不一致");
        result.put("DYNAMIC", "事务内 SELECT 仍按负载均衡动态选库，读压力最分散，"
                + "但同一事务两次查询可能读到不同步的从库，只适合对一致性不敏感的统计类事务");
        result.put("非事务读", "三种策略下都按 loadBalancer（本案例 ROUND_ROBIN）在从库间轮询");
        return result;
    }

    /**
     * 实体转出参，并附带路由说明
     */
    private List<TravelOrderVo> toVoList(final List<TravelOrder> entities, final String hint) {
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        for (TravelOrder each : entities) {
            TravelOrderVo vo = toVo(each);
            vo.setRouteHint(hint);
            result.add(vo);
        }
        return result;
    }

    /**
     * 实体转出参
     */
    private TravelOrderVo toVo(final TravelOrder entity) {
        TravelOrderVo vo = new TravelOrderVo();
        vo.setId(entity.getId());
        vo.setUserId(entity.getUserId());
        vo.setTravelId(entity.getTravelId());
        vo.setTravelDate(entity.getTravelDate());
        vo.setTotalAmount(entity.getTotalAmount());
        vo.setOrderStatus(entity.getOrderStatus());
        vo.setRemark(entity.getRemark());
        vo.setStressTag(entity.getStressTag());
        vo.setCreatedTime(entity.getCreatedTime());
        return vo;
    }
}
