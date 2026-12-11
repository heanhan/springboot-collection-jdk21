package com.example.sharding.dao;

import com.example.sharding.entity.TravelOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 旅游订单 DAO —— 演示分库分表各种查询形态的核心类
 *
 * <p>本接口的每个方法都对应一种典型的分片路由行为，配合 {@code props.sql-show: true} 打印的
 * Logic SQL / Actual SQL 可以直接看到差异：
 * <table border="1">
 *   <caption>方法 → 路由结果（节点数 ≠ 日志行数，同库多表会被拼成一条 UNION ALL）</caption>
 *   <tr><th>方法</th><th>是否带分片键</th><th>实际执行</th></tr>
 *   <tr><td>findByUserId</td><td>带库分片键 user_id</td><td>1 库 × 2 表 = 2 个节点，日志 1 条（两表 UNION ALL 合并）</td></tr>
 *   <tr><td>findByIdAndUserId</td><td>带库键 + 表键</td><td>1 库 × 1 表 = 1 个节点，日志 1 条（最优路径）</td></tr>
 *   <tr><td>findByOrderStatus</td><td>不带分片键</td><td>2 库 × 2 表 = 4 个节点全路由，日志按库分 2 条后归并</td></tr>
 *   <tr><td>findByTravelDateBetween</td><td>范围条件落在普通列</td><td>全路由 4 个节点，说明「时间范围查询要按分片键设计」</td></tr>
 * </table>
 *
 * <p>注意：这里全部使用 JPQL（面向逻辑表和实体名），Hibernate 生成一条逻辑 SQL 交给 ShardingSphere 改写；
 * 不要写 {@code nativeQuery = true} 的 {@code LIMIT ? OFFSET ?}——物理表各自有 LIMIT，
 * 全局分页必须由 ShardingSphere 的归并引擎处理，见 TravelOrderService#pageByUser 的说明。
 */
@Repository
public interface TravelOrderDao extends JpaRepository<TravelOrder, Long>, JpaSpecificationExecutor<TravelOrder> {

    /**
     * 【单库多表路由】按用户查订单：命中库分片键 user_id，只查一个库的两张表
     */
    List<TravelOrder> findByUserId(Long userId);

    /**
     * 【多库多表路由】IN 条件会按每个 user_id 分别路由，命中的分片越多 SQL 越多
     */
    List<TravelOrder> findByUserIdIn(List<Long> userIds);

    /**
     * 【最佳路径】同时带库键 user_id 与表键 id，精准定位到 1 张物理表
     */
    List<TravelOrder> findByIdAndUserId(Long id, Long userId);

    /**
     * 【全路由】不含分片键，ShardingSphere 只能广播到 4 张表再归并，性能最差
     */
    List<TravelOrder> findByOrderStatus(String orderStatus);

    /**
     * 【Hint 分片演示专用】按备注查询：SQL 里既无库键也无表键，
     * 单独调用会全路由；配合 HintManager 强行指定路由节点后只查 1 张表。
     * 这类「SQL 本身无法表达路由意图」的场景（如按手机号查订单、分片键在缓存里）正是 Hint 算法的用途
     */
    List<TravelOrder> findByRemark(String remark);

    /**
     * 【范围全路由】travel_date 不是分片键，BETWEEN 无法裁剪节点
     */
    List<TravelOrder> findByTravelDateBetween(LocalDate begin, LocalDate end);

    /**
     * 【跨分片分页】Pageable 由 ShardingSphere 改写成各分片的 LIMIT 并在内存中归并排序，
     * 深翻页时每个分片都要取 offset+size 行，代价随页码线性增长
     */
    Page<TravelOrder> findByUserIdOrderByCreatedTimeDesc(Long userId, Pageable pageable);

    /**
     * 【不分片键的分页】全分片分页，用于对比上面方法：同样的 Pageable，SQL 数量从 2 条变成 4 条
     */
    Page<TravelOrder> findByOrderStatusOrderByCreatedTimeDesc(String orderStatus, Pageable pageable);

    /**
     * 【聚合 + 分片键】按用户统计订单数：COUNT 下发到各分片，归并引擎做 SUM 累加
     */
    @Query("select count(o.id) from TravelOrder o where o.userId = :userId")
    Long countByUserId(@Param("userId") Long userId);

    /**
     * 【聚合 + 全分片】不带分片键的 SUM：各分片分别 SUM 后再累加，注意返回的是 BigDecimal
     */
    @Query("select sum(o.totalAmount) from TravelOrder o where o.userId = :userId")
    BigDecimal sumTotalAmountByUserId(@Param("userId") Long userId);

    /**
     * 【GROUP BY 归并】按用户分组统计金额，演示跨分片分组 + ORDER BY + LIMIT 的归并过程
     *
     * <p>返回 List<Object[]>：每个元素是 [userId, orderCount, totalAmount]，由 Service 层转成 VO。
     */
    @Query("select o.userId, count(o.id), sum(o.totalAmount) from TravelOrder o group by o.userId order by sum(o.totalAmount) desc")
    List<Object[]> groupAmountByUser();

    /**
     * 【绑定表 JOIN】订单表与订单明细表都是「2 库 2 表、分片算法一致」的绑定表，
     * 关联条件 o.id = i.orderId 能让 ShardingSphere 把 JOIN 拆成
     * t_travel_order_0 JOIN t_travel_order_item_0、t_travel_order_1 JOIN t_travel_order_item_1，
     * 而不是 2×2 的笛卡尔积。若去掉规则里的 bindingTables，SQL 条数会翻倍。
     */
    @Query("select o, i from TravelOrder o, TravelOrderItem i where o.id = i.orderId and o.userId = :userId")
    List<Object[]> joinOrderWithItems(@Param("userId") Long userId);

    /**
     * 【分片表 JOIN 广播表】t_travel_order 分片、t_travel 广播，
     * 因为广播表在每个库都有，JOIN 可以在单个数据源内完成，不会跨库拉取数据
     */
    @Query("select o, t.travelName, t.destination from TravelOrder o, Travel t where o.travelId = t.id and o.userId = :userId")
    List<Object[]> joinOrderWithTravel(@Param("userId") Long userId);

    /**
     * 【更新 + 分片键】UPDATE 不带分片键时会广播到所有分片执行；
     * 本模块把分片审计（DML_SHARDING_CONDITIONS）配在发票表 t_travel_invoice 上而不是这张表，
     * 好让「无分片键全路由」的查询接口能正常演示，审计的效果见 TravelInvoiceDao
     *
     * <p>{@code @Modifying} 声明这是写操作，{@code clearAutomatically} 清空一级缓存，
     * 避免后续查询拿到 JPQL 更新前缓存的旧实体。
     */
    @Modifying(clearAutomatically = true)
    @Query("update TravelOrder o set o.orderStatus = :status where o.id = :id and o.userId = :userId")
    int updateStatus(@Param("id") Long id, @Param("userId") Long userId, @Param("status") String status);

    /**
     * 【删除 + 分片键】同上，删除也走精准路由；返回受影响行数
     */
    @Modifying(clearAutomatically = true)
    @Query("delete from TravelOrder o where o.id = :id and o.userId = :userId")
    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);
}
