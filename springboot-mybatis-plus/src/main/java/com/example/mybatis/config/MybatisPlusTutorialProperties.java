package com.example.mybatis.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MyBatis-Plus 学习模块运行时配置。
 *
 * <p>把“学习示例需要切换的开关”集中到 {@code mybatis-plus-tutorial} 下，有两个好处：</p>
 * <ul>
 *     <li>不污染 MyBatis-Plus 自身配置，学习者能分辨框架配置和示例业务配置。</li>
 *     <li>按仓库约定写死本地开发值，不使用 Spring 占位符。</li>
 * </ul>
 *
 * @param tenantId 演示多租户插件时写入/查询的租户编号
 * @param dynamicTableEnabled 是否允许调用动态表名接口；关闭后接口会明确拒绝，避免误操作日志表
 * @param initDemoDataOnStartup 是否在启动后自动初始化学习数据；默认关闭，学习者主动调用接口即可
 */
@ConfigurationProperties(prefix = "mybatis-plus-tutorial")
public record MybatisPlusTutorialProperties(
        String tenantId,
        boolean dynamicTableEnabled,
        boolean initDemoDataOnStartup
) {
}
