package com.example.sharding.service.impl;

import com.example.sharding.common.ShardingTutorialConstant;
import com.example.sharding.dao.TravelOrderDao;
import com.example.sharding.entity.TravelOrder;
import com.example.sharding.enums.OrderStatus;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.vo.ShadowVerifyVo;
import com.example.sharding.model.vo.TravelOrderVo;
import com.example.sharding.service.ShadowDatabaseService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 影子库服务实现
 *
 * <p>写接口与普通单表完全一样——影子路由发生在 SQL 改写阶段：
 * {@code !SHADOW} 规则里的 VALUE_MATCH 算法发现 {@code stress_tag='1'} 且操作是 insert，
 * 就把这条 INSERT 的目标数据源从 {@code ds_prod} 换成 {@code ds_shadow}，SQL 文本本身不变。
 */
@Slf4j
@Service
public class ShadowDatabaseServiceImpl implements ShadowDatabaseService {

    /**
     * 影子演示：生产库 JDBC 地址配置项
     */
    private static final String PRODUCTION_URL_KEY = "tutorial.shadow.production-url";

    /**
     * 影子演示：影子库 JDBC 地址配置项
     */
    private static final String SHADOW_URL_KEY = "tutorial.shadow.shadow-url";

    /**
     * 直连账号配置项
     */
    private static final String USERNAME_KEY = "tutorial.shadow.username";

    /**
     * 直连密码配置项
     */
    private static final String PASSWORD_KEY = "tutorial.shadow.password";

    /**
     * 行数统计 SQL
     */
    private static final String COUNT_SQL = "select count(*) from t_travel_order";

    /**
     * 最近记录预览 SQL（MySQL 方言，直连物理库时使用）
     */
    private static final String LATEST_SQL = "select id, user_id, stress_tag from t_travel_order order by id desc limit 5";

    @Resource
    private TravelOrderDao travelOrderDao;

    @Resource
    private Environment environment;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelOrderVo createOrder(final TravelOrderCreateDto dto) {
        TravelOrder entity = new TravelOrder();
        entity.setUserId(dto.getUserId());
        entity.setTravelId(dto.getTravelId());
        entity.setTravelDate(dto.getTravelDate());
        entity.setTotalAmount(dto.getTotalAmount());
        entity.setOrderStatus(null == dto.getOrderStatus() ? OrderStatus.CREATED.name() : dto.getOrderStatus());
        entity.setRemark(dto.getRemark());
        // 这个字段就是影子路由的唯一依据：命中 shadowAlgorithm 的 value 即写入影子库
        entity.setStressTag(null == dto.getStressTag() ? ShardingTutorialConstant.STRESS_TAG_OFF : dto.getStressTag());
        entity.setIsDeleted(Boolean.FALSE);
        TravelOrder saved = travelOrderDao.save(entity);
        boolean stress = ShardingTutorialConstant.STRESS_TAG_ON.equals(entity.getStressTag());
        log.info("写入订单 id={}，stress_tag={} → 实际落库 {}", saved.getId(), entity.getStressTag(),
                stress ? "sharding_shadow_test（影子库）" : "sharding_shadow_prod（生产库）");
        return toVo(saved, stress);
    }

    @Override
    public List<TravelOrderVo> listFromProduction() {
        List<TravelOrder> entities = travelOrderDao.findAll();
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        for (TravelOrder each : entities) {
            result.add(toVo(each, false));
        }
        log.info("查询返回 {} 行，全部来自生产库；影子库中的压测数据从应用侧不可见（这正是隔离目的）", result.size());
        return result;
    }

    @Override
    public ShadowVerifyVo verifyPhysicalDatabases() {
        ShadowVerifyVo vo = new ShadowVerifyVo();
        vo.setProductionDatabase("sharding_shadow_prod");
        vo.setShadowDatabase("sharding_shadow_test");
        vo.setNote("本方法不使用 ShardingSphere 数据源，而是用 DriverManager 直连两个物理库："
                + "生产库行数只随正常流量增长，影子库行数只随 stress_tag=1 的流量增长，即证明影子路由生效。"
                + "直连地址与账号配置在 application-shadow.yml 的 tutorial.shadow 段。");
        String username = environment.getProperty(USERNAME_KEY);
        String password = environment.getProperty(PASSWORD_KEY);
        try {
            fillStatistics(vo, environment.getProperty(PRODUCTION_URL_KEY), username, password, true);
            fillStatistics(vo, environment.getProperty(SHADOW_URL_KEY), username, password, false);
        } catch (Exception e) {
            // 未执行建表脚本、账号不通等都归到这里，把原因直接返回给调用者
            vo.setErrorMessage(e.getClass().getSimpleName() + ": " + e.getMessage());
            log.error("直连物理库验证失败", e);
        }
        return vo;
    }

    /**
     * 统计单个物理库的行数与最近记录
     *
     * @param production true 表示结果写入生产库字段，false 表示写入影子库字段
     */
    private void fillStatistics(final ShadowVerifyVo vo, final String jdbcUrl, final String username,
                                final String password, final boolean production) throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrl, username, password);
             Statement statement = connection.createStatement()) {
            int rowCount;
            try (ResultSet countRs = statement.executeQuery(COUNT_SQL)) {
                countRs.next();
                rowCount = countRs.getInt(1);
            }
            List<java.util.Map<String, Object>> rows = new ArrayList<java.util.Map<String, Object>>();
            try (ResultSet rs = statement.executeQuery(LATEST_SQL)) {
                while (rs.next()) {
                    rows.add(vo.newRow(rs.getLong("id"), rs.getLong("user_id"), rs.getString("stress_tag")));
                }
            }
            if (production) {
                vo.setProductionRowCount(rowCount);
                vo.setProductionRows(rows);
            } else {
                vo.setShadowRowCount(rowCount);
                vo.setShadowRows(rows);
            }
        }
    }

    /**
     * 实体转出参
     */
    private TravelOrderVo toVo(final TravelOrder entity, final boolean stress) {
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
        vo.setRouteHint(stress
                ? "该条 INSERT 的 stress_tag=1，被 VALUE_MATCH 影子算法改写至影子库 sharding_shadow_test"
                : "该条 INSERT 未命中影子条件，写入生产库 sharding_shadow_prod");
        return vo;
    }
}
