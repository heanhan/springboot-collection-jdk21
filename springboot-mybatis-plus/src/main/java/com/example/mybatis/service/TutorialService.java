package com.example.mybatis.service;

import java.util.Map;

/**
 * 教程辅助服务。
 *
 * <p>提供学习入口信息、插件说明、数据库连通性检查和示例数据初始化。</p>
 */
public interface TutorialService {

    /**
     * 教程导航信息。
     */
    Map<String, Object> overview();

    /**
     * 数据库连接检查。
     */
    Map<String, Object> checkDatabase();

    /**
     * 初始化学习数据。重复调用尽量不制造重复样本。
     */
    Map<String, Object> initDemoData();

    /**
     * 插件与配置说明。
     */
    Map<String, Object> pluginSummary();
}
