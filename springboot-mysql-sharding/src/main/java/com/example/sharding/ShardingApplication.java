package com.example.sharding;

import com.example.web.exceptions.GlobalExceptionHandler;
import com.example.web.exceptions.ValidationExceptionHandle;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * ShardingSphere-JDBC 分库分表教程启动类
 *
 * <p>模块包含 5 个互不干扰的场景，通过 {@code spring.profiles.active} 的第二段切换：
 * <table border="1">
 *   <caption>profile → 规则文件 → 演示能力</caption>
 *   <tr><th>profile</th><th>规则文件</th><th>能力</th></tr>
 *   <tr><td>sharding</td><td>sharding/sharding-rule.yaml</td><td>分库分表、绑定表、广播表、分布式主键、Hint 分片、DML 审计</td></tr>
 *   <tr><td>custom</td><td>sharding/custom-sharding-rule.yaml</td><td>自定义 StandardShardingAlgorithm（SPI）</td></tr>
 *   <tr><td>readwrite</td><td>sharding/readwrite-splitting-rule.yaml</td><td>读写分离与负载均衡</td></tr>
 *   <tr><td>encrypt</td><td>sharding/encrypt-rule.yaml</td><td>透明数据加密</td></tr>
 *   <tr><td>shadow</td><td>sharding/shadow-rule.yaml</td><td>影子库（压测隔离）</td></tr>
 * </table>
 *
 * <p>接入方式是 5.3 之后的唯一官方姿势——<b>JDBC 驱动模式</b>：
 * <br>{@code spring.datasource.driver-class-name=org.apache.shardingsphere.driver.ShardingSphereDriver}
 * <br>{@code spring.datasource.url=jdbc:shardingsphere:classpath:sharding/xxx.yaml}
 * <br>应用看到的只是一个普通 DataSource，分片细节全部收敛在 YAML 规则文件里。
 *
 * <p>启动前请先执行 {@code src/main/resources/sql/01-schema.sql} 建库建表，
 * 读写分离场景还需执行 {@code 02-seed-readwrite.sql}。
 *
 * <p>为什么这里要显式 {@code @Import} 异常处理器？{@code springboot-starter-web} 只有
 * {@code @Configuration} 类、没有 {@code META-INF/spring/...AutoConfiguration.imports}，
 * 而本类只扫描 {@code com.example.sharding} 包，starter 里 {@code com.example.web} 下的
 * {@code @RestControllerAdvice} 不会被发现。不导入的话，抛 {@code BizException} 会直接变成
 * HTTP 500 + Spring 默认错误体（实测 {@code GET /api/travel/{不存在id}}）。
 */
@Import(value = {GlobalExceptionHandler.class, ValidationExceptionHandle.class})
@SpringBootApplication
public class ShardingApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShardingApplication.class, args);
    }
}
