package com.example.sharding.service.impl;

import com.example.common.exceptins.BizException;
import com.example.sharding.common.ShardingTutorialConstant;
import com.example.sharding.dao.TravelRouteLogDao;
import com.example.sharding.entity.TravelRouteLog;
import com.example.sharding.model.vo.HintDemoVo;
import com.example.sharding.model.vo.TravelRouteLogVo;
import com.example.sharding.service.TravelRouteLogService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.shardingsphere.infra.hint.HintManager;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 链路日志服务实现（Hint 分片）
 *
 * <p>本类不加 {@code @Transactional}：Hint 是线程级上下文，把它和事务耦合在一起会让「哪条 SQL 用了哪个 Hint」
 * 难以定位。教学示例里让每次仓库调用独立执行，日志里一条 Logic SQL 对应它自己那组 Actual SQL，归属关系最清晰。
 */
@Slf4j
@Service
public class TravelRouteLogServiceImpl implements TravelRouteLogService {

    /**
     * 逻辑表名，Hint 的 key 必须与规则文件中的表名一致
     */
    private static final String LOGIC_TABLE = "t_travel_route_log";

    @Resource
    private TravelRouteLogDao travelRouteLogDao;

    @Override
    public HintDemoVo routeByDatabaseAndTable(final String traceId, final String logContent,
                                             final String databaseName, final String tableIndex) {
        HintDemoVo vo = new HintDemoVo();
        vo.setLogicQuery("select * from t_travel_route_log where trace_id = ?");
        vo.setHintTargetNode(databaseName + "." + LOGIC_TABLE + "_" + tableIndex);
        vo.setSqlCountWithoutHint(ShardingTutorialConstant.TOTAL_NODE_COUNT);
        vo.setSqlCountWithHint(1);
        vo.getHintSteps().add("HintManager.addDatabaseShardingValue(\"" + LOGIC_TABLE + "\", \"" + databaseName + "\")");
        vo.getHintSteps().add("HintManager.addTableShardingValue(\"" + LOGIC_TABLE + "\", \"" + tableIndex + "\")");
        vo.setNote("内置 HINT_INLINE 直接把 Hint 值当作数据源名，所以传 \"ds_0\" 而不是下标；"
                + "自定义 TABLE_INDEX_FROM_HINT 把 Hint 值当作分表下标，拼出 t_travel_route_log_0。"
                + "注意 HintManager.getInstance() 在同一线程重复调用会抛 \"Hint has previous value\"，"
                + "必须用 try-with-resources 保证 close() 清理 ThreadLocal。"
                + "对照日志：sqlCount* 是命中的物理节点数，Actual SQL 的日志行数会更少——"
                + "未设 Hint 时 4 个节点按库合并成 2 行 UNION ALL，设了库+表才是 1 行 1 节点。");
        // try-with-resources：close() 会移除 ThreadLocal，避免线程池复用导致 Hint 泄漏到下一个请求
        try (HintManager hintManager = HintManager.getInstance()) {
            hintManager.addDatabaseShardingValue(LOGIC_TABLE, databaseName);
            hintManager.addTableShardingValue(LOGIC_TABLE, tableIndex);
            TravelRouteLog entity = saveOne(traceId, logContent, tableIndex);
            vo.setRowsWithHint(readBackWithHint(traceId).size());
            log.info("Hint 精准路由写入完成，traceId={}，预期节点 {}", entity.getId(), vo.getHintTargetNode());
        }
        vo.setRowsWithoutHint(travelRouteLogDao.findByTraceId(traceId).size());
        return vo;
    }

    @Override
    public HintDemoVo routeByDatabaseOnly(final String traceId, final String logContent, final String databaseName) {
        HintDemoVo vo = new HintDemoVo();
        vo.setLogicQuery("select * from t_travel_route_log where trace_id = ?");
        vo.setHintTargetNode(databaseName + "." + LOGIC_TABLE + "_0 / " + databaseName + "." + LOGIC_TABLE + "_1");
        vo.setSqlCountWithoutHint(ShardingTutorialConstant.TOTAL_NODE_COUNT);
        // 仅分库时该库下的全部分表都会执行
        vo.setSqlCountWithHint(ShardingTutorialConstant.TABLE_SHARD_COUNT);
        vo.getHintSteps().add("HintManager.setDatabaseShardingValue(\"" + databaseName + "\")");
        vo.setNote("setDatabaseShardingValue 会清空已有的库/表分片值并把 databaseShardingOnly 置为 true，"
                + "因此它不能与 addDatabaseShardingValue / addTableShardingValue 混用，"
                + "混用时后调用的方法会覆盖前者的语义。"
                + "只指定库时该库 2 张分表都会执行（INSERT 会下发 2 条），读回则是 1 条 UNION ALL。");
        try (HintManager hintManager = HintManager.getInstance()) {
            hintManager.setDatabaseShardingValue(databaseName);
            saveOne(traceId, logContent, "database-only");
            vo.setRowsWithHint(readBackWithHint(traceId).size());
        }
        vo.setRowsWithoutHint(travelRouteLogDao.findByTraceId(traceId).size());
        return vo;
    }

    @Override
    public List<TravelRouteLogVo> listWithoutHint(final String traceId) {
        List<TravelRouteLog> entities = travelRouteLogDao.findByTraceId(traceId);
        List<TravelRouteLogVo> result = new ArrayList<TravelRouteLogVo>();
        for (TravelRouteLog each : entities) {
            result.add(toVo(each));
        }
        log.info("未设置 Hint 的查询返回 {} 行：2 库 × 2 表 = 4 个节点，日志按库合并成 2 条 UNION ALL 形式的 Actual SQL", result.size());
        return result;
    }

    /**
     * 写入一条日志（调用时必须已处于 Hint 作用域内）
     */
    private TravelRouteLog saveOne(final String traceId, final String logContent, final String tableIndex) {
        if (null == traceId || traceId.trim().isEmpty()) {
            throw new BizException("traceId 不能为空");
        }
        TravelRouteLog entity = new TravelRouteLog();
        entity.setTraceId(traceId);
        entity.setLogContent(logContent);
        entity.setHintTargetIndex(tableIndex);
        entity.setIsDeleted(Boolean.FALSE);
        return travelRouteLogDao.save(entity);
    }

    /**
     * 在同一 Hint 作用域内读回
     */
    private List<TravelRouteLog> readBackWithHint(final String traceId) {
        return travelRouteLogDao.findByTraceId(traceId);
    }

    /**
     * 实体转出参
     */
    private TravelRouteLogVo toVo(final TravelRouteLog entity) {
        TravelRouteLogVo vo = new TravelRouteLogVo();
        vo.setId(entity.getId());
        vo.setTraceId(entity.getTraceId());
        vo.setLogContent(entity.getLogContent());
        vo.setHintTargetIndex(entity.getHintTargetIndex());
        vo.setCreatedTime(entity.getCreatedTime());
        return vo;
    }
}
