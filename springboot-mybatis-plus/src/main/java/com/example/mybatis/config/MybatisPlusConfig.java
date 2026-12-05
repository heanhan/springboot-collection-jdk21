package com.example.mybatis.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.core.injector.ISqlInjector;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.DynamicTableNameInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import jakarta.annotation.Resource;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置。
 *
 * <p>插件不是越多越好。本模块用注释说明每个插件适合解决什么问题，也说明为什么学习环境中没有把全部
 * 插件都开到最严格：</p>
 * <ul>
 *     <li>分页插件：生产系统几乎必装，避免 {@code list()} 一次把整张表读进内存。</li>
 *     <li>乐观锁插件：适合库存、账户余额这类并发更新，需要实体字段标 {@code @Version}。</li>
 *     <li>防全表更新删除：拦截没有 {@code WHERE} 条件的 update/delete，防止误操作。</li>
 *     <li>动态表名：适合按月分日志表、按租户拆小表，本示例用 ThreadLocal 控制表名。</li>
 *     <li>租户插件：适合 SaaS 多租户，本示例只对 {@code mp_tenant_*} 表生效，避免影响旧 {@code user} 表。</li>
 * </ul>
 *
 * <p><b>顺序提醒</b>：多租户、动态表名这类“改写 SQL”的插件通常放在分页插件之前；这样分页插件统计总数时
 * 也能拿到已经带租户条件的 SQL。</p>
 */
@Configuration
public class MybatisPlusConfig {

    @Resource
    private MybatisPlusTutorialProperties properties;

    /**
     * MyBatis-Plus 核心拦截器入口。
     *
     * <p>新版 MP 不再把每个插件配置成独立 {@code Interceptor} Bean，而是统一挂到
     * {@link MybatisPlusInterceptor} 的 inner interceptor 列表中。</p>
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 1. 多租户：只给带 tenant_id 的表追加条件，其他表忽略，便于和旧 demo 表共存。
        TenantLineInnerInterceptor tenantInterceptor = new TenantLineInnerInterceptor();
        tenantInterceptor.setTenantLineHandler(new com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new StringValue(properties.tenantId());
            }

            @Override
            public String getTenantIdColumn() {
                return "tenant_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                return !tableName.startsWith("mp_tenant_");
            }
        });
        interceptor.addInnerInterceptor(tenantInterceptor);

        // 2. 动态表名：把逻辑表 mp_operation_log 改写为物理表 mp_operation_log_yyyyMM。
        DynamicTableNameInnerInterceptor dynamicTableNameInterceptor = new DynamicTableNameInnerInterceptor();
        dynamicTableNameInterceptor.setTableNameHandler((sql, tableName) -> {
            if (!properties.dynamicTableEnabled() || !"mp_operation_log".equals(tableName)) {
                return tableName;
            }
            String suffix = DynamicTableNameHolder.get();
            return suffix == null ? tableName : tableName + "_" + suffix;
        });
        interceptor.addInnerInterceptor(dynamicTableNameInterceptor);

        // 3. 乐观锁：updateById 会自动把 @Version 旧值写入 WHERE，并把新值写入 SET。
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());

        // 4. 防全表更新/删除：对没有条件的 update/delete 抛异常，学习时可以用它理解危险 SQL。
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());

        // 5. 分页插件：必须指定数据库类型，MP 才能生成 MySQL limit 语法。
        PaginationInnerInterceptor paginationInterceptor = new PaginationInnerInterceptor(DbType.MYSQL);
        paginationInterceptor.setMaxLimit(1000L);
        interceptor.addInnerInterceptor(paginationInterceptor);

        return interceptor;
    }

    /**
     * 注册自定义 SQL 注入器。
     *
     * <p>如果不需要 {@code insertBatchSomeColumn}，删除这个 Bean 即可回到 MP 默认方法集合。</p>
     */
    @Bean
    public ISqlInjector sqlInjector() {
        return new TutorialSqlInjector();
    }

    /**
     * 公共字段自动填充。
     *
     * <p>保留原有 {@link MyMetaObjectHandler} 行为，同时把创建人、删除状态这类字段也填上。
     * 这样学习者能看到“实体注解 + MetaObjectHandler + 数据库默认值”三层协作。</p>
     */
    @Bean
    public MetaObjectHandler auditMetaObjectHandler() {
        return new TutorialAuditMetaObjectHandler();
    }

    /**
     * 教程自动填充处理器。
     *
     * <p>{@code strictInsertFill} 只会在实体字段标注了 {@code FieldFill.INSERT} 时填充；
     * {@code fillStrategy} 可以自定义默认值逻辑。</p>
     */
    static class TutorialAuditMetaObjectHandler implements MetaObjectHandler {

        @Override
        public void insertFill(MetaObject metaObject) {
            this.strictInsertFill(metaObject, "createTime", java.time.LocalDateTime.class, java.time.LocalDateTime.now());
            this.strictInsertFill(metaObject, "updateTime", java.time.LocalDateTime.class, java.time.LocalDateTime.now());
            this.strictInsertFill(metaObject, "createBy", String.class, "tutorial");
            this.strictInsertFill(metaObject, "deleted", Integer.class, 0);
        }

        @Override
        public void updateFill(MetaObject metaObject) {
            this.strictUpdateFill(metaObject, "updateTime", java.time.LocalDateTime.class, java.time.LocalDateTime.now());
            this.strictUpdateFill(metaObject, "updateBy", String.class, "tutorial");
        }
    }
}
