package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 带批量插入能力的 Mapper 基接口。
 *
 * <p>{@code insertBatchSomeColumn} 不是 MyBatis-Plus 默认注入的方法，需要配合
 * {@link com.example.mybatis.config.TutorialSqlInjector} 使用。它会把普通字段拼成一条
 * {@code INSERT INTO ... VALUES (...), (...)}，性能通常优于循环 insert。</p>
 *
 * <p>注意事项：</p>
 * <ul>
 *     <li>逻辑删除、乐观锁、JSON TypeHandler 字段是否参与批量插入取决于注入器配置。</li>
 *     <li>如果字段有自动填充，批量列表里每个实体也应被 MP 填充；复杂场景建议先查库验证。</li>
 *     <li>列表不能为空，否则会生成不合法 SQL。</li>
 * </ul>
 *
 * @param <T> 实体类型
 */
public interface BaseBatchMapper<T> extends BaseMapper<T> {

    /**
     * 批量插入部分列。
     */
    int insertBatchSomeColumn(@Param("list") List<T> entityList);
}
