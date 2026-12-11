package com.example.sharding.dao;

import com.example.sharding.entity.TravelOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 订单明细 DAO —— 演示「绑定表」的分片一致性
 *
 * <p>明细表的分表键是 {@code order_id}，与订单表的分表键 {@code id} 使用同构的取余算法（ABS_MOD，分片数都是 2），
 * 因此同一个订单的明细一定和订单落在同一张下标的物理表里（订单 t_travel_order_0 ↔ 明细 t_travel_order_item_0）。
 * 这就是绑定表成立的前提，也是关联查询不会产生笛卡尔积的原因。
 */
@Repository
public interface TravelOrderItemDao extends JpaRepository<TravelOrderItem, Long>, JpaSpecificationExecutor<TravelOrderItem> {

    /**
     * 按订单查明细：命中表分片键 order_id，但 user_id（库键）缺失时仍需在同库两张表都查一次
     */
    List<TravelOrderItem> findByOrderId(Long orderId);

    /**
     * 同时带库键 user_id 与表键 orderId：精准定位单张物理表
     */
    List<TravelOrderItem> findByOrderIdAndUserId(Long orderId, Long userId);

    /**
     * 按用户查明细（只带库键）：路由到 1 库 2 表
     */
    List<TravelOrderItem> findByUserId(Long userId);

    /**
     * 统计某订单的出行人数，演示绑定表上的 COUNT 归并
     */
    @Query("select count(i.id) from TravelOrderItem i where i.orderId = :orderId")
    Long countByOrderId(@Param("orderId") Long orderId);

    /**
     * 按订单删除明细：写操作带表分片键，避免广播删除
     */
    @Modifying(clearAutomatically = true)
    @Query("delete from TravelOrderItem i where i.orderId = :orderId and i.userId = :userId")
    int deleteByOrderIdAndUserId(@Param("orderId") Long orderId, @Param("userId") Long userId);
}
