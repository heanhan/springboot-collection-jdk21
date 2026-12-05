package com.example.mybatis.config;

import com.example.mybatis.service.TutorialService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 可选启动初始化。
 *
 * <p>默认不执行，避免应用启动时强依赖示例表结构。学习环境中把
 * {@code mybatis-plus-tutorial.init-demo-data-on-startup} 改为 true 后，启动会自动尝试初始化。</p>
 */
@Slf4j
@Component
public class TutorialStartupInitializer implements ApplicationRunner {

    @Resource
    private TutorialService tutorialService;

    @Resource
    private MybatisPlusTutorialProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.initDemoDataOnStartup()) {
            log.info("MyBatis-Plus 教程启动初始化已关闭。需要自动造数时开启 mybatis-plus-tutorial.init-demo-data-on-startup=true");
            return;
        }
        try {
            log.info("MyBatis-Plus 教程启动初始化完成：{}", tutorialService.initDemoData());
        } catch (Exception e) {
            log.warn("MyBatis-Plus 教程启动初始化失败，请确认已执行 db/mp-schema.sql：{}", e.getMessage());
        }
    }
}
