package com.example.sharding.config;

import com.example.sharding.enums.TutorialScenario;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Arrays;

/**
 * 启动自检与教程导引
 *
 * <p>做三件事，都是为了降低「跑不起来但不知道卡在哪」的学习成本：
 * <br>1）打印当前激活的教程场景、规则文件与观察要点；
 * <br>2）用一条 {@code SELECT 1} 真正获取一次连接——ShardingSphere 驱动在首次获取连接时会加载各物理库元数据，
 * 这一步失败通常意味着「建表脚本没执行」或「规则文件里的库名与实际不符」，
 * 因此捕获异常后直接把 {@code sql/01-schema.sql} 的位置打印出来；
 * <br>3）打印 SQL 日志开关与接口文档地址。
 */
@Slf4j
@Component
public class ShardingTutorialStartupReporter implements ApplicationRunner {

    /**
     * 自检 SQL：不依赖任何业务表，只验证驱动与规则能正常工作
     */
    private static final String CHECK_SQL = "SELECT 1";

    @Resource
    private Environment environment;

    @Resource
    private DataSource dataSource;

    @Override
    public void run(final ApplicationArguments args) {
        TutorialScenario scenario = resolveScenario();
        String port = environment.getProperty("server.port", "8080");
        String contextPath = environment.getProperty("server.servlet.context-path", "");

        log.info("==================== ShardingSphere-JDBC 分库分表教程 ====================");
        log.info("激活的 Profile      : {}", Arrays.toString(environment.getActiveProfiles()));
        if (null == scenario) {
            log.warn("未识别到教程场景 Profile，请在 spring.profiles.active 中追加 "
                    + "sharding / custom / readwrite / encrypt / shadow 之一");
        } else {
            log.info("当前教程场景        : {} —— {}", scenario.name(), scenario.getTitle());
            log.info("规则文件            : {}", scenario.getRuleFile());
            log.info("观察要点            : {}", scenario.getObservation());
        }
        log.info("SQL 日志            : 规则文件 props.sql-show=true 后，logger=org.apache.shardingsphere.sql 打印 Logic/Actual SQL");
        log.info("日志阅读提示        : Actual SQL 按数据源分组打印，同库多表会被合并成一条 UNION ALL，行数不等于物理节点数");
        String baseUrl = "http://localhost:" + port + (contextPath.isEmpty() ? "/" : contextPath + "/");
        log.info("接口文档            : {}doc.html", baseUrl);
        log.info("教程指南接口        : {}api/tutorial/guide", baseUrl);
        checkDataSource();
        log.info("======================================================================");
    }

    /**
     * 从激活的 profile 中找到教程场景
     */
    private TutorialScenario resolveScenario() {
        for (String each : environment.getActiveProfiles()) {
            TutorialScenario scenario = TutorialScenario.findByProfile(each);
            if (null != scenario) {
                return scenario;
            }
        }
        return null;
    }

    /**
     * 连接自检，失败只告警不阻断启动，方便先看日志再修环境
     */
    private void checkDataSource() {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute(CHECK_SQL);
            log.info("数据源自检          : 通过，驱动 {}", dataSource.getClass().getName());
        } catch (Exception e) {
            log.error("数据源自检          : 失败 —— {}", e.getMessage());
            log.error("请依次确认：1) 是否已执行 src/main/resources/sql/01-schema.sql 建库建表；"
                    + "2) 规则文件中 jdbcUrl 指向的 MySQL 是否可连通；3) 当前 profile 与规则文件是否匹配");
        }
    }
}
