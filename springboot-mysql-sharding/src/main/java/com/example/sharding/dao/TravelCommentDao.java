package com.example.sharding.dao;

import com.example.sharding.entity.TravelComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * 评价 DAO —— 配合「自定义分片算法」场景（profile: custom）
 *
 * <p>该场景的分库键是 user_id（自定义 USER_ID_ABS_MOD_DB 算法），分表键是 comment_date
 * （自定义 COMMENT_MONTH_TABLE 算法，按月落 t_travel_comment_yyyyMM）。
 * 因此本接口的查询形态直接决定路由效果：
 * <br>· 带 user_id + comment_date → 1 库 1 表（日志 1 条）；
 * <br>· 带 user_id、comment_date BETWEEN 两个月 → 1 库 2 表，两表被拼进同一条 UNION ALL，日志仍只有 1 条；
 * <br>· 只带 travelId（既无库键也无表键）→ 2 库 × 3 表 = 6 个节点，日志按库分 2 条 UNION ALL，
 * 用来直观感受「全分片扫描」的代价。
 */
@Repository
public interface TravelCommentDao extends JpaRepository<TravelComment, Long>, JpaSpecificationExecutor<TravelComment> {

    /**
     * 库键 + 表键齐全：精准命中单张月表
     */
    List<TravelComment> findByUserIdAndCommentDate(Long userId, LocalDate commentDate);

    /**
     * 库键 + 范围表键：触发 RangeShardingValue 分支，逐月收集目标表
     */
    List<TravelComment> findByUserIdAndCommentDateBetween(Long userId, LocalDate begin, LocalDate end);

    /**
     * 只有库键：同一库内的所有月份表都要查
     */
    List<TravelComment> findByUserId(Long userId);

    /**
     * 既无库键也无表键：全分片广播，仅作反面示例
     */
    List<TravelComment> findByTravelId(Long travelId);

    /**
     * 按月统计评分：范围条件命中分表键，可裁剪到具体月份表
     */
    @Query("select avg(c.score) from TravelComment c where c.userId = :userId and c.commentDate between :begin and :end")
    Double avgScoreByMonth(@Param("userId") Long userId, @Param("begin") LocalDate begin, @Param("end") LocalDate end);
}
