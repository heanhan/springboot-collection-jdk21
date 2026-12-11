package com.example.sharding.service.impl;

import com.example.sharding.enums.TutorialScenario;
import com.example.sharding.model.vo.TutorialGuideVo;
import com.example.sharding.service.TutorialGuideService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 教程指南服务实现
 *
 * <p>接口清单是手写的静态映射，好处是学习者一眼能看到「这个场景值得点哪些接口」，
 * 坏处是新增接口时要同步维护这里——这是有意的取舍（教学模块接口数量可控）。
 */
@Slf4j
@Service
public class TutorialGuideServiceImpl implements TutorialGuideService {

    /**
     * 场景一接口清单
     */
    private static final List<String> SHARDING_ENDPOINTS = Arrays.asList(
            "POST   /sharding/api/travel/seed                     灌广播表演示数据（固定 ID，建议第一步调用）",
            "POST   /sharding/api/travel/save                     新增广播表数据",
            "GET    /sharding/api/travel/list                     查询广播表（读走单播，随机挑一个库）",
            "POST   /sharding/api/order/create                    分片表写入（主键由 SNOWFLAKE 生成）",
            "POST   /sharding/api/order/seed                      批量造演示数据",
            "GET    /sharding/api/order/detail?userId=&orderId=   库键+表键精准路由",
            "GET    /sharding/api/order/user/{userId}             只带库键",
            "GET    /sharding/api/order/status/{orderStatus}      无分片键全路由",
            "GET    /sharding/api/order/range?begin=&end=         非分片键范围查询（全路由）",
            "POST   /sharding/api/order/page                      跨分片分页",
            "GET    /sharding/api/order/statistics?userId=        带分片键聚合",
            "GET    /sharding/api/order/group                     GROUP BY 跨分片归并",
            "GET    /sharding/api/order/join/items?userId=        绑定表 JOIN",
            "GET    /sharding/api/order/join/travel?userId=       分片表 JOIN 广播表",
            "GET    /sharding/api/order/preview?userId=&orderId=  路由复算预览",
            "POST   /sharding/api/invoice/create                  写入发票（带分库键，审计放行）",
            "GET    /sharding/api/invoice/user/{userId}           带分片键查询发票",
            "GET    /sharding/api/invoice/audit-compare           分片审计对照：无分片键被拦 vs Hint 放行",
            "PUT    /sharding/api/invoice/status?userId=&id=      带分片键更新发票状态",
            "POST   /sharding/api/route-log/precise               Hint 指定库+表",
            "POST   /sharding/api/route-log/database-only         Hint 仅指定库",
            "GET    /sharding/api/route-log/list?traceId=         不设 Hint 的对照查询");

    /**
     * 场景二接口清单
     */
    private static final List<String> CUSTOM_ENDPOINTS = Arrays.asList(
            "POST   /sharding/api/comment/create                  写入评价（自定义算法路由）",
            "POST   /sharding/api/comment/seed                    批量造数据（非幂等，重复调用会再插 9 行）",
            "GET    /sharding/api/comment/precise?userId=&date=   等值 → 1 库 1 表",
            "GET    /sharding/api/comment/range?userId=&begin=&end=  范围 → 逐月裁剪",
            "GET    /sharding/api/comment/user/{userId}           只带库键 → 该库 3 表",
            "GET    /sharding/api/comment/travel/{travelId}       无分片键 → 2 库 × 3 表全路由",
            "GET    /sharding/api/comment/avg-score?userId=&begin=&end=  跨片聚合（加权平均，非各片均值再平均）",
            "GET    /sharding/api/comment/preview?userId=&date=   路由复算预览");

    /**
     * 场景三接口清单
     */
    private static final List<String> READWRITE_ENDPOINTS = Arrays.asList(
            "POST   /sharding/api/readwrite/create                写主库",
            "GET    /sharding/api/readwrite/read-twice            两次读观察轮询",
            "GET    /sharding/api/readwrite/read-in-transaction   事务内读走主库",
            "GET    /sharding/api/readwrite/read-force-master     Hint 强制主库",
            "GET    /sharding/api/readwrite/strategy-comparison   三种事务读策略对比");

    /**
     * 场景四接口清单
     */
    private static final List<String> ENCRYPT_ENDPOINTS = Arrays.asList(
            "POST   /sharding/api/customer/create                 明文入参、密文落库",
            "GET    /sharding/api/customer/detail?id=             明文回显 + 密文快照",
            "GET    /sharding/api/customer/phone?phone=           等值查（走 MD5 辅助列）",
            "GET    /sharding/api/customer/name?realName=         等值查（走 AES 密文列）",
            "GET    /sharding/api/customer/list                   全量查询",
            "GET    /sharding/api/customer/like-demo?prefix=      加密列 LIKE 失效演示");

    /**
     * 场景五接口清单
     */
    private static final List<String> SHADOW_ENDPOINTS = Arrays.asList(
            "POST /sharding/api/shadow/create?userId=&stressTag=0  正常流量写生产库（两个参数都必传，缺 userId 直接 400）",
            "POST /sharding/api/shadow/create?userId=&stressTag=1  压测流量写影子库",
            "GET  /sharding/api/shadow/list                        查询只见生产库",
            "GET  /sharding/api/shadow/verify                      直连两库对比行数（不走驱动，SQL 日志 0 行）");

    @Resource
    private Environment environment;

    @Override
    public List<TutorialGuideVo> listAll() {
        String currentProfile = resolveCurrentProfile();
        List<TutorialGuideVo> result = new ArrayList<TutorialGuideVo>();
        for (TutorialScenario each : TutorialScenario.values()) {
            result.add(toGuide(each, each.getProfile().equals(currentProfile)));
        }
        return result;
    }

    @Override
    public TutorialGuideVo current() {
        String currentProfile = resolveCurrentProfile();
        TutorialScenario scenario = TutorialScenario.findByProfile(currentProfile);
        return null == scenario ? null : toGuide(scenario, true);
    }

    /**
     * 找到激活 profile 中的教程场景名
     */
    private String resolveCurrentProfile() {
        for (String each : environment.getActiveProfiles()) {
            if (null != TutorialScenario.findByProfile(each)) {
                return each;
            }
        }
        return "";
    }

    /**
     * 场景枚举转指南出参
     */
    private TutorialGuideVo toGuide(final TutorialScenario scenario, final boolean current) {
        TutorialGuideVo vo = new TutorialGuideVo();
        vo.setScenario(scenario.getProfile());
        vo.setTitle(scenario.getTitle());
        vo.setRuleFile(scenario.getRuleFile());
        vo.setObservation(scenario.getObservation());
        vo.setCurrent(current);
        vo.setLogHint("启动参数无需额外配置：规则文件已设置 props.sql-show=true，"
                + "日志中 logger=org.apache.shardingsphere.sql 的行即为 Logic SQL / Actual SQL。"
                + "注意 Actual SQL 按数据源分组打印，同一库的多张表会被合并成一条 UNION ALL 语句，"
                + "所以日志行数不等于物理节点数，数节点要看语句里出现了几个表名");
        switch (scenario) {
            case SHARDING:
                vo.setEndpoints(SHARDING_ENDPOINTS);
                break;
            case CUSTOM:
                vo.setEndpoints(CUSTOM_ENDPOINTS);
                break;
            case READWRITE:
                vo.setEndpoints(READWRITE_ENDPOINTS);
                break;
            case ENCRYPT:
                vo.setEndpoints(ENCRYPT_ENDPOINTS);
                break;
            case SHADOW:
                vo.setEndpoints(SHADOW_ENDPOINTS);
                break;
            default:
                break;
        }
        return vo;
    }
}
