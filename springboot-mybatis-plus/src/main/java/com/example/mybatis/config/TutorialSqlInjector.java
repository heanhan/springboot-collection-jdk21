package com.example.mybatis.config;

import com.baomidou.mybatisplus.core.injector.AbstractMethod;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.extension.injector.methods.InsertBatchSomeColumn;

import java.util.List;

/**
 * 自定义全局 SQL 注入器。
 *
 * <p>MyBatis-Plus 默认只注入基础 CRUD、批量方法 {@code saveBatch}（它是 JDBC batch，不是一条 SQL）。
 * 如果业务需要“单条 SQL 插入多行”，可以让 Mapper 继承 {@link BaseBatchMapper} 并声明：
 * {@code int insertBatchSomeColumn(List<T> entityList)}。</p>
 *
 * <p>学习重点：</p>
 * <ul>
 *     <li>{@code saveBatch} 通用、安全，适合大多数场景。</li>
 *     <li>{@code insertBatchSomeColumn} 性能更高，但不支持所有字段策略；逻辑删除默认值、自动填充等要确认 SQL。</li>
 *     <li>生产环境大批量写入仍建议使用数据库原生 COPY/BULK、消息队列削峰或定时任务分批处理。</li>
 * </ul>
 */
public class TutorialSqlInjector extends DefaultSqlInjector {

    @Override
    public List<AbstractMethod> getMethodList(Class<?> mapperClass, TableInfo tableInfo) {
        List<AbstractMethod> methodList = super.getMethodList(mapperClass, tableInfo);
        methodList.add(new InsertBatchSomeColumn());
        return methodList;
    }
}
