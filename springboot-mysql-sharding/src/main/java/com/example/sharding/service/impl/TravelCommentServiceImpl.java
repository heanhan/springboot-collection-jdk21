package com.example.sharding.service.impl;

import com.example.sharding.common.ShardingTutorialConstant;
import com.example.sharding.dao.TravelCommentDao;
import com.example.sharding.entity.TravelComment;
import com.example.sharding.model.dto.TravelCommentDto;
import com.example.sharding.model.vo.RoutePreviewVo;
import com.example.sharding.model.vo.TravelCommentVo;
import com.example.sharding.service.TravelCommentService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 评价服务实现（自定义分片算法）
 *
 * <p>这里的 {@link #previewMonthRoute} 用 Java 复现了两个自定义算法的计算过程，
 * 目的是让接口返回值本身就能与日志中的 Actual SQL 对齐——如果对不上，说明规则文件或算法实现被改错了。
 */
@Slf4j
@Service
public class TravelCommentServiceImpl implements TravelCommentService {

    /**
     * 月表后缀格式，必须与 CommentMonthTableShardingAlgorithm 中的 SUFFIX_FORMATTER 一致
     */
    private static final DateTimeFormatter SUFFIX_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    /**
     * 逻辑表名前缀
     */
    private static final String TABLE_PREFIX = "t_travel_comment_";

    /**
     * 分库数，与 custom-sharding-rule.yaml 中 user_id_abs_mod_db 的 sharding-count 一致
     */
    private static final int DATABASE_COUNT = 2;

    @Resource
    private TravelCommentDao travelCommentDao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelCommentVo create(final TravelCommentDto dto) {
        TravelComment entity = new TravelComment();
        entity.setUserId(dto.getUserId());
        entity.setTravelId(dto.getTravelId());
        entity.setOrderId(dto.getOrderId());
        entity.setContent(dto.getContent());
        entity.setScore(dto.getScore());
        entity.setCommentDate(dto.getCommentDate());
        entity.setIsDeleted(Boolean.FALSE);
        TravelComment saved = travelCommentDao.save(entity);
        TravelCommentVo vo = toVo(saved);
        log.info("新增评价 id={}，预期落点 {}", saved.getId(), predictNode(dto.getUserId(), dto.getCommentDate()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> seedDemoComments() {
        // 覆盖：偶数用户（ds_0）与奇数用户（ds_1）× 三个月份，便于观察范围查询的节点裁剪
        Long[] userIds = new Long[]{ShardingTutorialConstant.DEMO_USER_ID_EVEN, ShardingTutorialConstant.DEMO_USER_ID_ODD,
                ShardingTutorialConstant.DEMO_USER_ID_NEGATIVE};
        String[] dates = new String[]{"2025-10-08", "2025-11-05", "2025-12-20"};
        Map<String, String> result = new LinkedHashMap<String, String>();
        int index = 0;
        for (Long userId : userIds) {
            for (String date : dates) {
                TravelCommentDto dto = new TravelCommentDto();
                dto.setUserId(userId);
                dto.setTravelId(1L);
                dto.setOrderId(0L);
                dto.setContent("演示评价-" + userId + "-" + date);
                dto.setScore(3 + (index % 3));
                dto.setCommentDate(LocalDate.parse(date));
                TravelCommentVo created = create(dto);
                result.put(String.valueOf(created.getId()), predictNode(userId, LocalDate.parse(date)));
                index++;
            }
        }
        return result;
    }

    @Override
    public List<TravelCommentVo> listByUserAndDate(final Long userId, final LocalDate commentDate) {
        return toVoList(travelCommentDao.findByUserIdAndCommentDate(userId, commentDate));
    }

    @Override
    public List<TravelCommentVo> listByUserAndDateRange(final Long userId, final LocalDate begin, final LocalDate end) {
        List<TravelCommentVo> result = toVoList(travelCommentDao.findByUserIdAndCommentDateBetween(userId, begin, end));
        log.info("comment_date BETWEEN {} AND {} 命中月表 {}；同库多表被合并，日志只有 1 条 UNION ALL 形式的 Actual SQL",
                begin, end, predictMonthTables(begin, end));
        return result;
    }

    @Override
    public List<TravelCommentVo> listByUser(final Long userId) {
        List<TravelCommentVo> result = toVoList(travelCommentDao.findByUserId(userId));
        log.info("只带库键 user_id={} → ds_{}，需扫描该库全部 3 张月表，但日志只有 1 条 Actual SQL（三表 UNION ALL）",
                userId, predictDatabaseIndex(userId));
        return result;
    }

    @Override
    public List<TravelCommentVo> listByTravelId(final Long travelId) {
        List<TravelCommentVo> result = toVoList(travelCommentDao.findByTravelId(travelId));
        log.info("无分片键查询返回 {} 行：2 库 × 3 月表 = 6 个节点全路由，日志按库分 2 条 UNION ALL 形式的 Actual SQL", result.size());
        return result;
    }

    @Override
    public Double avgScore(final Long userId, final LocalDate begin, final LocalDate end) {
        return travelCommentDao.avgScoreByMonth(userId, begin, end);
    }

    @Override
    public RoutePreviewVo previewMonthRoute(final Long userId, final LocalDate commentDate) {
        RoutePreviewVo vo = new RoutePreviewVo();
        vo.setLogicTable(ShardingTutorialConstant.LOGIC_TABLE_TRAVEL_COMMENT);
        vo.setDatabaseShardingColumn(ShardingTutorialConstant.SHARDING_COLUMN_USER_ID);
        vo.setDatabaseShardingValue(String.valueOf(userId));
        vo.setTableShardingColumn("comment_date");
        vo.setTableShardingValue(commentDate.toString());
        vo.setPredictedDataSource("ds_" + predictDatabaseIndex(userId));
        vo.setPredictedTable(TABLE_PREFIX + SUFFIX_FORMATTER.format(commentDate));
        vo.setPredictedNode(vo.getPredictedDataSource() + "." + vo.getPredictedTable());
        vo.setExpectedSqlCount(1);
        vo.setBroadcastNodeCount(DATABASE_COUNT * 3);
        vo.setNote(String.format("复算规则：Math.abs(%d %% %d) = %d 决定分库；%s 格式化 yyyyMM = %s 决定分表。"
                        + "自定义算法的分表结果必须在 actualDataNodes 中显式存在，否则抛「月表不存在」。",
                userId, DATABASE_COUNT, predictDatabaseIndex(userId), commentDate, SUFFIX_FORMATTER.format(commentDate)));
        return vo;
    }

    /**
     * 复算 USER_ID_ABS_MOD_DB 的分库下标
     */
    private int predictDatabaseIndex(final Long userId) {
        return (int) Math.abs(userId % DATABASE_COUNT);
    }

    /**
     * 预期节点名
     */
    private String predictNode(final Long userId, final LocalDate commentDate) {
        return "ds_" + predictDatabaseIndex(userId) + "." + TABLE_PREFIX + SUFFIX_FORMATTER.format(commentDate);
    }

    /**
     * 复算范围分片命中的月表列表（逐月推进，与算法实现同构）
     */
    private List<String> predictMonthTables(final LocalDate begin, final LocalDate end) {
        List<String> result = new ArrayList<String>();
        LocalDate cursor = begin.withDayOfMonth(1);
        LocalDate last = end.withDayOfMonth(1);
        while (!cursor.isAfter(last)) {
            result.add(TABLE_PREFIX + SUFFIX_FORMATTER.format(cursor));
            cursor = cursor.plusMonths(1);
        }
        return result;
    }

    /**
     * 实体转出参
     */
    private TravelCommentVo toVo(final TravelComment entity) {
        TravelCommentVo vo = new TravelCommentVo();
        vo.setId(entity.getId());
        vo.setUserId(entity.getUserId());
        vo.setTravelId(entity.getTravelId());
        vo.setOrderId(entity.getOrderId());
        vo.setContent(entity.getContent());
        vo.setScore(entity.getScore());
        vo.setCommentDate(entity.getCommentDate());
        vo.setCreatedTime(entity.getCreatedTime());
        return vo;
    }

    /**
     * 列表转VO
     */
    private List<TravelCommentVo> toVoList(final List<TravelComment> entities) {
        List<TravelCommentVo> result = new ArrayList<TravelCommentVo>();
        for (TravelComment each : entities) {
            result.add(toVo(each));
        }
        return result;
    }
}
