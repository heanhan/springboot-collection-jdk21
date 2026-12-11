package com.example.sharding.service.impl;

import com.example.common.exceptins.BizException;
import com.example.sharding.common.ShardingTutorialConstant;
import com.example.sharding.dao.TravelOrderDao;
import com.example.sharding.dao.TravelOrderItemDao;
import com.example.sharding.entity.TravelOrder;
import com.example.sharding.entity.TravelOrderItem;
import com.example.sharding.enums.OrderStatus;
import com.example.sharding.model.dto.OrderPageQueryDto;
import com.example.sharding.model.dto.TravelOrderCreateDto;
import com.example.sharding.model.dto.TravelOrderItemDto;
import com.example.sharding.model.vo.OrderPageVo;
import com.example.sharding.model.vo.OrderStatisticsVo;
import com.example.sharding.model.vo.RoutePreviewVo;
import com.example.sharding.model.vo.TravelOrderItemVo;
import com.example.sharding.model.vo.TravelOrderVo;
import com.example.sharding.service.TravelOrderService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单服务实现 —— 分库分表各类查询形态的落地
 *
 * <p>阅读本类时请对照 {@code sharding-rule.yaml}：
 * <br>分库 {@code user_id MOD 2} → ds_0 / ds_1；分表 {@code id MOD 2}（明细为 {@code order_id MOD 2}）→ _0 / _1。
 * <br>方法内的 {@code routeHint} 文本给出预期的「命中节点数」与「日志行数」——两者不一定相等，
 * 同库多表的 SELECT 会被合并成一条 UNION ALL，运行时始终以日志中的 Actual SQL 为准。
 */
@Slf4j
@Service
public class TravelOrderServiceImpl implements TravelOrderService {

    /**
     * 本场景的分片算法（ABS_MOD / CLASS_BASED）对非负分片键取绝对值余数，
     * 与 {@code Math.floorMod}、内置 MOD 的 {@code BigInteger.mod} 结果一致，因此用它复算预期分片下标
     */
    private static final int SHARD_COUNT = ShardingTutorialConstant.DATABASE_SHARD_COUNT;

    @Resource
    private TravelOrderDao travelOrderDao;

    @Resource
    private TravelOrderItemDao travelOrderItemDao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelOrderVo create(final TravelOrderCreateDto dto) {
        TravelOrder order = new TravelOrder();
        // 不给 id：INSERT 语句不含主键列，ShardingSphere 检测到 keyGenerateStrategy 后用 SNOWFLAKE 生成并回填
        order.setUserId(dto.getUserId());
        order.setTravelId(dto.getTravelId());
        order.setTravelDate(dto.getTravelDate());
        order.setOrderStatus(null == dto.getOrderStatus() ? OrderStatus.CREATED.name() : dto.getOrderStatus());
        order.setRemark(dto.getRemark());
        order.setStressTag(null == dto.getStressTag() ? ShardingTutorialConstant.STRESS_TAG_OFF : dto.getStressTag());
        order.setIsDeleted(Boolean.FALSE);
        BigDecimal totalAmount = dto.getTotalAmount();
        if (null == totalAmount) {
            totalAmount = sumItemPrices(dto.getItems());
        }
        order.setTotalAmount(totalAmount);
        TravelOrder savedOrder = travelOrderDao.save(order);
        // IDENTITY 策略下 save() 会立即执行 INSERT 并回读主键，因此这里已能拿到雪花 ID
        if (null == savedOrder.getId()) {
            throw new BizException("未能从 ShardingSphere 获取生成的主键，请检查 keyGenerateStrategy 配置与实体主键策略");
        }

        List<TravelOrderItem> items = new ArrayList<TravelOrderItem>();
        for (TravelOrderItemDto itemDto : dto.getItems()) {
            TravelOrderItem item = new TravelOrderItem();
            // 明细的分表键取订单 ID，与主表同下标 —— 绑定表成立的前提
            item.setOrderId(savedOrder.getId());
            item.setUserId(dto.getUserId());
            item.setTravelerName(itemDto.getTravelerName());
            item.setTravelerIdCard(itemDto.getTravelerIdCard());
            item.setPrice(itemDto.getPrice());
            item.setIsDeleted(Boolean.FALSE);
            items.add(item);
        }
        List<TravelOrderItem> savedItems = travelOrderItemDao.saveAll(items);

        TravelOrderVo vo = toVo(savedOrder);
        vo.setItems(toItemVoList(savedItems));
        vo.setRouteHint(String.format("预期节点 %s，订单与明细共下发 %d 条 INSERT；明细 ORDER_ID 与主表 ID 同值，落在同下标分表",
                previewNode(dto.getUserId(), savedOrder.getId()), 1 + savedItems.size()));
        log.info("创建订单完成，orderId={}，userId={}，落点 {}", savedOrder.getId(), dto.getUserId(), previewNode(dto.getUserId(), savedOrder.getId()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> seedDemoOrders() {
        // 4 个用户 × 每人 2 条订单，覆盖 ds_0/ds_1 与 _0/_1 四种组合，便于观察聚合与分页
        Long[] userIds = new Long[]{ShardingTutorialConstant.DEMO_USER_ID_EVEN, ShardingTutorialConstant.DEMO_USER_ID_ODD,
                ShardingTutorialConstant.DEMO_USER_ID_ODD_OTHER, ShardingTutorialConstant.DEMO_USER_ID_NEGATIVE};
        LocalDate[] travelDates = new LocalDate[]{LocalDate.of(2025, 10, 1), LocalDate.of(2025, 11, 11), LocalDate.of(2025, 12, 25)};
        Map<String, String> result = new LinkedHashMap<String, String>();
        int index = 0;
        for (Long userId : userIds) {
            for (int round = 0; round < 2; round++) {
                TravelOrderCreateDto dto = new TravelOrderCreateDto();
                dto.setUserId(userId);
                dto.setTravelId(1L);
                dto.setTravelDate(travelDates[index % travelDates.length]);
                dto.setOrderStatus(0 == round ? OrderStatus.CREATED.name() : OrderStatus.PAID.name());
                dto.setRemark("seed-" + userId + "-" + round);
                dto.setStressTag(ShardingTutorialConstant.STRESS_TAG_OFF);
                List<TravelOrderItemDto> items = new ArrayList<TravelOrderItemDto>();
                items.add(buildItem("出行人A" + index, "11010100000000000" + (index % 10), new BigDecimal("1990.00")));
                items.add(buildItem("出行人B" + index, "11010200000000000" + (index % 10), new BigDecimal("980.50")));
                dto.setItems(items);
                TravelOrderVo created = create(dto);
                result.put(String.valueOf(created.getId()), created.getRouteHint());
                index++;
            }
        }
        return result;
    }

    @Override
    public TravelOrderVo getById(final Long id, final Long userId) {
        List<TravelOrder> orders = travelOrderDao.findByIdAndUserId(id, userId);
        if (orders.isEmpty()) {
            throw new BizException("订单不存在，id=" + id + "，userId=" + userId);
        }
        TravelOrderVo vo = toVo(orders.get(0));
        vo.setRouteHint(String.format("库键 + 表键齐全，预期只命中 %s，1 条 Actual SQL（最优路径）", previewNode(userId, id)));
        return vo;
    }

    @Override
    public List<TravelOrderVo> listByUser(final Long userId) {
        List<TravelOrder> orders = travelOrderDao.findByUserId(userId);
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        for (TravelOrder each : orders) {
            result.add(toVo(each));
        }
        log.info("按分库键 user_id={} 查询到 {} 条订单，命中 ds_{} 的 2 张分表；同库同构 SELECT 会被合并，"
                + "日志里只有 1 条 Actual SQL（语句内是 UNION ALL）",
                userId, result.size(), Math.floorMod(userId, SHARD_COUNT));
        return result;
    }

    @Override
    public List<TravelOrderVo> listByStatus(final String orderStatus) {
        List<TravelOrder> orders = travelOrderDao.findByOrderStatus(orderStatus);
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        for (TravelOrder each : orders) {
            TravelOrderVo vo = toVo(each);
            vo.setRouteHint("无分片键 → 2 库 × 2 表全路由；日志按数据源分组，2 条 Actual SQL（每条 UNION ALL 拼同库两张表）");
            result.add(vo);
        }
        log.info("按状态查询返回 {} 行：命中全部 4 个节点，日志是 2 条 UNION ALL 形式的 Actual SQL，最后由归并引擎合成一个结果集", result.size());
        return result;
    }

    @Override
    public List<TravelOrderVo> listByTravelDateRange(final LocalDate begin, final LocalDate end) {
        List<TravelOrder> orders = travelOrderDao.findByTravelDateBetween(begin, end);
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        for (TravelOrder each : orders) {
            result.add(toVo(each));
        }
        log.info("travel_date BETWEEN {} AND {} 返回 {} 行；travel_date 不是分片键，无法裁剪节点", begin, end, result.size());
        return result;
    }

    @Override
    public OrderPageVo page(final OrderPageQueryDto query) {
        PageRequest pageRequest = PageRequest.of(query.getPageNum() - 1, query.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdTime"));
        Page<TravelOrder> page;
        String routeHint;
        if (null != query.getUserId()) {
            page = travelOrderDao.findByUserIdOrderByCreatedTimeDesc(query.getUserId(), pageRequest);
            routeHint = String.format("带分库键：只查 ds_%d 的 2 张表，每片取 offset+size=%d 行，归并后截断；"
                            + "带分页时同库合并被禁用，日志是 2 条 Actual SQL",
                    Math.floorMod(query.getUserId(), SHARD_COUNT),
                    (query.getPageNum() - 1) * query.getPageSize() + query.getPageSize());
        } else if (null != query.getOrderStatus()) {
            page = travelOrderDao.findByOrderStatusOrderByCreatedTimeDesc(query.getOrderStatus(), pageRequest);
            routeHint = String.format("不带分片键：4 张表每片都取 offset+size=%d 行，归并代价随页码线性增长（深翻页问题）；"
                            + "有 ORDER BY 分页就不做 UNION ALL 合并，日志是 4 条 Actual SQL",
                    (query.getPageNum() - 1) * query.getPageSize() + query.getPageSize());
        } else {
            throw new BizException("请至少提供 userId 或 orderStatus 之一，避免无条件全表扫描");
        }
        OrderPageVo vo = new OrderPageVo();
        vo.setPageNum(query.getPageNum());
        vo.setPageSize(query.getPageSize());
        vo.setTotal(page.getTotalElements());
        vo.setTotalPages(page.getTotalPages());
        List<TravelOrderVo> content = new ArrayList<TravelOrderVo>();
        for (TravelOrder each : page.getContent()) {
            content.add(toVo(each));
        }
        vo.setContent(content);
        // COUNT 是否真的下发，取决于 Spring Data 的 PageableExecutionUtils.getPage：
        // 「本页没取满」（pageSize > content.size()）时它直接用 content 推算 total，一条 COUNT 都不发；
        // 取满时才执行 totalSupplier，此时 COUNT 因为不带 ORDER BY/LIMIT，同库两分片会被合并成一条 UNION ALL。
        // 所以同一个接口的日志行数会随 pageSize 变化，实测对照见 docs §12。
        vo.setRouteHint(routeHint + "；total 由 COUNT 累加而来，但取不满一页时 COUNT 会被 Spring Data 跳过（docs §12）");
        return vo;
    }

    @Override
    public OrderStatisticsVo statisticsByUser(final Long userId) {
        OrderStatisticsVo vo = new OrderStatisticsVo();
        vo.setUserId(userId);
        vo.setOrderCount(travelOrderDao.countByUserId(userId));
        vo.setTotalAmount(toBigDecimal(travelOrderDao.sumTotalAmountByUserId(userId)));
        vo.setRouteHint(String.format("命中 ds_%d 的 2 张表：COUNT/SUM 各是一条逻辑 SQL，同库合并成 UNION ALL 后，"
                + "日志共 2 条 Actual SQL，聚合值由归并引擎累加", Math.floorMod(userId, SHARD_COUNT)));
        return vo;
    }

    @Override
    public List<OrderStatisticsVo> groupAmountByUser() {
        List<Object[]> rows = travelOrderDao.groupAmountByUser();
        List<OrderStatisticsVo> result = new ArrayList<OrderStatisticsVo>();
        for (Object[] row : rows) {
            OrderStatisticsVo vo = new OrderStatisticsVo();
            vo.setUserId(toLong(row[0]));
            vo.setOrderCount(toLong(row[1]));
            vo.setTotalAmount(toBigDecimal(row[2]));
            vo.setRouteHint("GROUP BY 下推到 4 个分片各自分组，归并引擎再按 userId 二次分组并按 SUM 倒序排序；"
                    + "带 ORDER BY 时不做同库合并，日志是 4 条 Actual SQL");
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<TravelOrderVo> listWithItems(final Long userId) {
        List<Object[]> rows = travelOrderDao.joinOrderWithItems(userId);
        // 一个订单对应多条明细，用 LinkedHashMap 按订单归并，保持返回顺序稳定
        Map<Long, TravelOrderVo> grouped = new LinkedHashMap<Long, TravelOrderVo>();
        for (Object[] row : rows) {
            TravelOrder order = (TravelOrder) row[0];
            TravelOrderItem item = (TravelOrderItem) row[1];
            TravelOrderVo vo = grouped.get(order.getId());
            if (null == vo) {
                vo = toVo(order);
                vo.setItems(new ArrayList<TravelOrderItemVo>());
                grouped.put(order.getId(), vo);
            }
            vo.getItems().add(toItemVo(item));
        }
        for (TravelOrderVo each : grouped.values()) {
            each.setRouteHint(String.format("绑定表 JOIN：该订单落 %s，明细落同下标的 t_travel_order_item_%d。"
                            + "绑定表让 JOIN 按分片下标一一配对，ds_1 两个分片各一条 → 日志 2 条 Actual SQL；"
                            + "含 JOIN 的语句不参与 UNION ALL 合并，未声明绑定表时退化为 2×2 笛卡尔积路由（4 条）",
                    previewNode(userId, each.getId()), Math.floorMod(each.getId(), SHARD_COUNT)));
        }
        return new ArrayList<TravelOrderVo>(grouped.values());
    }

    @Override
    public List<TravelOrderVo> listWithTravel(final Long userId) {
        List<Object[]> rows = travelOrderDao.joinOrderWithTravel(userId);
        List<TravelOrderVo> result = new ArrayList<TravelOrderVo>();
        for (Object[] row : rows) {
            TravelOrder order = (TravelOrder) row[0];
            TravelOrderVo vo = toVo(order);
            vo.setTravelName((String) row[1]);
            vo.setDestination((String) row[2]);
            vo.setRouteHint("分片表 JOIN 广播表：广播表在每个库都有，JOIN 下推到 ds_"
                    + Math.floorMod(userId, SHARD_COUNT) + " 本地执行，不会跨库搬运数据");
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelOrderVo updateStatus(final Long id, final Long userId, final String orderStatus) {
        int updated = travelOrderDao.updateStatus(id, userId, orderStatus);
        if (0 == updated) {
            throw new BizException("订单不存在或未命中分片，id=" + id + "，userId=" + userId);
        }
        return getById(id, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int remove(final Long id, final Long userId) {
        int removedItems = travelOrderItemDao.deleteByOrderIdAndUserId(id, userId);
        int removedOrder = travelOrderDao.deleteByIdAndUserId(id, userId);
        log.info("删除订单 id={}（{} 条）及其明细（{} 条），均带分片键精准路由", id, removedOrder, removedItems);
        return removedOrder;
    }

    @Override
    public RoutePreviewVo previewRoute(final Long userId, final Long orderId) {
        RoutePreviewVo vo = new RoutePreviewVo();
        vo.setLogicTable(ShardingTutorialConstant.LOGIC_TABLE_TRAVEL_ORDER);
        vo.setDatabaseShardingColumn(ShardingTutorialConstant.SHARDING_COLUMN_USER_ID);
        vo.setDatabaseShardingValue(String.valueOf(userId));
        vo.setTableShardingColumn("id");
        vo.setTableShardingValue(String.valueOf(orderId));
        vo.setPredictedDataSource("ds_" + Math.floorMod(userId, SHARD_COUNT));
        vo.setPredictedTable(ShardingTutorialConstant.LOGIC_TABLE_TRAVEL_ORDER + "_" + Math.floorMod(orderId, SHARD_COUNT));
        vo.setPredictedNode(vo.getPredictedDataSource() + "." + vo.getPredictedTable());
        vo.setExpectedSqlCount(1);
        vo.setBroadcastNodeCount(ShardingTutorialConstant.TOTAL_NODE_COUNT);
        // 区分「节点数」与「日志行数」：同库多表会被 RouteSQLRewriteEngine 拼成一条 UNION ALL，
        // 所以只带分库键时命中 2 个节点却只有 1 行 Actual SQL 日志。详见 docs §9.3。
        vo.setNote(String.format("复算规则：%d mod %d = %d，%d mod %d = %d。两个分片键齐全 → 1 个节点、1 条 Actual SQL；"
                        + "只带 user_id → 2 个节点，但同库两表合并成 1 条 UNION ALL；都不带 → 4 个节点、按库分 2 条。",
                userId, SHARD_COUNT, Math.floorMod(userId, SHARD_COUNT),
                orderId, SHARD_COUNT, Math.floorMod(orderId, SHARD_COUNT)));
        return vo;
    }

    /**
     * 明细价格求和，用于未显式传订单总额时自动计算
     */
    private BigDecimal sumItemPrices(final List<TravelOrderItemDto> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (TravelOrderItemDto each : items) {
            if (null != each.getPrice()) {
                total = total.add(each.getPrice());
            }
        }
        return total;
    }

    /**
     * 构造演示明细
     */
    private TravelOrderItemDto buildItem(final String travelerName, final String idCard, final BigDecimal price) {
        TravelOrderItemDto item = new TravelOrderItemDto();
        item.setTravelerName(travelerName);
        item.setTravelerIdCard(idCard);
        item.setPrice(price);
        return item;
    }

    /**
     * 预期节点名
     */
    private String previewNode(final Long userId, final Long orderId) {
        return "ds_" + Math.floorMod(userId, SHARD_COUNT) + "."
                + ShardingTutorialConstant.LOGIC_TABLE_TRAVEL_ORDER + "_" + Math.floorMod(orderId, SHARD_COUNT);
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

    /**
     * 明细实体转出参
     */
    private TravelOrderItemVo toItemVo(final TravelOrderItem entity) {
        TravelOrderItemVo vo = new TravelOrderItemVo();
        vo.setId(entity.getId());
        vo.setOrderId(entity.getOrderId());
        vo.setUserId(entity.getUserId());
        vo.setTravelerName(entity.getTravelerName());
        vo.setTravelerIdCard(entity.getTravelerIdCard());
        vo.setPrice(entity.getPrice());
        return vo;
    }

    /**
     * 明细列表转出参
     */
    private List<TravelOrderItemVo> toItemVoList(final List<TravelOrderItem> entities) {
        List<TravelOrderItemVo> result = new ArrayList<TravelOrderItemVo>();
        for (TravelOrderItem each : entities) {
            result.add(toItemVo(each));
        }
        return result;
    }

    /**
     * 聚合返回值统一转 BigDecimal
     *
     * <p>分片归并后 SUM 的类型取决于各分片驱动返回的类型（MySQL 返回 BigDecimal，
     * 但归并引擎在跨库聚合时可能给出 Double），Long、null 也要兼容，因此集中做一次转换。
     */
    private BigDecimal toBigDecimal(final Object value) {
        if (null == value) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        return new BigDecimal(String.valueOf(value));
    }

    /**
     * 聚合返回值统一转 Long
     */
    private Long toLong(final Object value) {
        if (null == value) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return Long.valueOf(String.valueOf(value));
    }
}
