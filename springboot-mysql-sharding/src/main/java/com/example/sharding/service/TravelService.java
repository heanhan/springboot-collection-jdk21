package com.example.sharding.service;

import com.example.sharding.model.dto.TravelDto;
import com.example.sharding.model.vo.TravelVo;

import java.util.List;

/**
 * 旅游产品服务 —— 广播表示例
 */
public interface TravelService {

    /**
     * 查询全部产品
     *
     * <p>广播表的 SELECT 只会下发到一个数据源（ShardingSphere 内部按「广播表读单库」处理，
     * 具体选哪个库由负载均衡算法决定，多次调用可能轮转），日志中只会看到一条 Actual SQL。
     */
    List<TravelVo> listAll();

    /**
     * 按主键查询
     */
    TravelVo getById(Long id);

    /**
     * 新增产品：主键由应用侧雪花算法生成
     *
     * <p>为什么不用数据库自增？广播表在每个分片库都有一份，各自自增必然冲突；
     * 而 {@code !BROADCAST} 规则不支持 keyGenerateStrategy（主键生成策略只属于 !SHARDING 规则），
     * 所以广播表的全局唯一 ID 必须由应用自己保证——这是分库分表实践中最常见的一个坑。
     */
    TravelVo save(TravelDto dto);

    /**
     * 修改产品：写操作会同时下发到所有分片库，保证各库数据一致
     */
    TravelVo update(TravelDto dto);

    /**
     * 删除产品
     */
    void remove(Long id);

    /**
     * 产品总数
     */
    long count();

    /**
     * 灌入演示线路：写入 3 条<b>固定主键</b>（1 / 2 / 3）的线路，订单种子数据引用 travel_id=1
     *
     * <p>为什么固定主键而不是走 {@link #save(TravelDto)} 的雪花 ID？
     * 本方法的目的是让「分片表 JOIN 广播表」（{@code /api/order/join/travel}）有数据可关联，
     * 而订单种子里的 travel_id 是写死的 1；固定 ID 还能让重复调用保持幂等。
     *
     * <p>每条 INSERT 都会由 {@code BroadcastDatabaseBroadcastRouteEngine} 广播到 ds_0 与 ds_1，
     * 日志里能看到同一个语句下发两次——这是验证「广播表写入真的落了两份」最直接的手段。
     */
    List<TravelVo> seedDemoTravels();
}
