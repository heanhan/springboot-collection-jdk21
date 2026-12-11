package com.example.sharding.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 影子库验证出参
 *
 * <p>影子库的效果只能「从库外面看」：应用通过 ShardingSphere 连接时，SELECT 始终路由到生产库，
 * 压测数据写进了影子库也查不到。因此本接口绕过分片驱动，用原生 JDBC 分别直连生产库与影子库统计行数，
 * 从而证明 stress_tag=1 的写入确实落在了 sharding_shadow_test。
 */
@Data
public class ShadowVerifyVo {

    /**
     * 生产库名
     */
    private String productionDatabase;

    /**
     * 影子库名
     */
    private String shadowDatabase;

    /**
     * 生产库 t_travel_order 行数
     */
    private Integer productionRowCount;

    /**
     * 影子库 t_travel_order 行数
     */
    private Integer shadowRowCount;

    /**
     * 生产库最新几条记录（id / user_id / stress_tag）
     */
    private List<Map<String, Object>> productionRows = new ArrayList<Map<String, Object>>();

    /**
     * 影子库最新几条记录（id / user_id / stress_tag）
     */
    private List<Map<String, Object>> shadowRows = new ArrayList<Map<String, Object>>();

    /**
     * 结论说明
     */
    private String note;

    /**
     * 直连失败时的原因（例如未执行建表脚本），正常时为 null
     */
    private String errorMessage;

    /**
     * 便于日志输出的简易行容器
     */
    public Map<String, Object> newRow(final Long id, final Long userId, final String stressTag) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("id", id);
        row.put("user_id", userId);
        row.put("stress_tag", stressTag);
        return row;
    }
}
