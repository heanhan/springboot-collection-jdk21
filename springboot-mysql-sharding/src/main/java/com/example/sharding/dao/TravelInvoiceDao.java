package com.example.sharding.dao;

import com.example.sharding.common.ShardingTutorialConstant;
import com.example.sharding.entity.TravelInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 发票 DAO —— 分片审计（auditStrategy）演示
 *
 * <p>本表的规则文件里配了：
 * <pre>
 *   auditStrategy:
 *     auditorNames: [dml_sharding_conditions]
 *     allowHintDisable: true
 * </pre>
 * 于是「SQL 中不含分片键条件」的语句会在路由前被
 * {@code DMLShardingConditionsShardingAuditAlgorithm#check} 抛
 * {@code DMLWithoutShardingKeyException: Not allow DML operation without sharding conditions.} 拦下。
 *
 * <p>两个容易踩的点，源码可查证：
 * <br>1. 该算法判断的是 {@code sqlStatement instanceof DMLStatement}，而 {@code SelectStatement}
 * 是 {@code DMLStatement} 的子类 —— <b>SELECT 也会被拦</b>，不是只拦写操作；
 * <br>2. 绕过方式是内联 SQL Hint（{@link #findAllWithAuditDisabled()}），
 * 且 Hint 里的审计器名必须与配置里的小写名一致，{@code ShardingSQLAuditor} 用
 * {@code disableAuditNames.contains(name.toLowerCase())} 比较，写大写不生效。
 */
@Repository
public interface TravelInvoiceDao extends JpaRepository<TravelInvoice, Long> {

    /**
     * 【审计通过】带分库键 user_id：ShardingConditionEngine 能从 WHERE 里取到分片值
     */
    List<TravelInvoice> findByUserId(Long userId);

    /**
     * 【审计通过】库键 + 表键齐全，精准命中一个节点
     */
    List<TravelInvoice> findByIdAndUserId(Long id, Long userId);

    /**
     * 【预期被审计拦截】JPQL 不带任何分片键条件，Hibernate 生成的 SELECT 同样属于 DMLStatement
     */
    @Query("select i from TravelInvoice i")
    List<TravelInvoice> findAllWithoutShardingKey();

    /**
     * 【Hint 关闭审计后放行】同一条无条件查询，前面加上 SHARDINGSPHERE_HINT 注释后审计器被跳过，
     * 路由退化为 2 库 × 2 表全扇出。注意这里是 nativeQuery：Hint 必须出现在真正发给驱动的 SQL 文本里，
     * JPQL 拼接注释会被 Hibernate 丢掉。
     */
    @Query(value = ShardingTutorialConstant.SQL_HINT_DISABLE_AUDIT + " select * from t_travel_invoice", nativeQuery = true)
    List<TravelInvoice> findAllWithAuditDisabled();

    /**
     * 【审计通过】带分片键的更新：演示审计并不妨碍正常的精准写
     */
    @Modifying(clearAutomatically = true)
    @Query("update TravelInvoice i set i.invoiceStatus = :status where i.id = :id and i.userId = :userId")
    int updateStatus(@Param("id") Long id, @Param("userId") Long userId, @Param("status") String status);
}
