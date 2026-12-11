package com.example.sharding.dao;

import com.example.sharding.entity.Travel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 旅游产品 DAO —— 操作广播表 t_travel
 *
 * <p>广播表的特点：每张分片库里都有一份完全相同的表，任何 SQL 都直接下发到所有（或单个）数据源，
 * 因此这里的查询<b>不需要</b>带分片键，也不存在「路由到哪个库」的问题。
 * 广播表的价值在于：它可以和分片表在<b>同一个数据源内</b>完成本地 JOIN，避免跨库关联查询。
 */
@Repository
public interface TravelDao extends JpaRepository<Travel, Long>, JpaSpecificationExecutor<Travel> {

    /**
     * 按状态查询在售 / 已下架产品
     */
    List<Travel> findByStatus(String status);

    /**
     * 按目的地查询，演示广播表上的普通条件查询
     */
    List<Travel> findByDestination(String destination);

    // 说明：主键查询直接使用继承来的 findById(Long)。
    // 广播表主键由应用侧雪花算法生成（见 TravelServiceImpl#save），不能用 JPA 的 IDENTITY 自增策略，
    // 否则每个分片库都会各自从 1 开始计数，产生重复 ID。
}
