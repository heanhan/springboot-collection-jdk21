package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.mybatis.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * <p>这个接口保留了最初的教学写法：继承 {@code BaseMapper<User>} 即可获得单表 CRUD。
 * 同时补充了 XML 动态 SQL 和分页示例，便于从“零 SQL”过渡到“复杂 SQL”。</p>
 *
 * @author zhaojh
 * @since 2024-07-12
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 使用 XML 动态 SQL 查询用户。
     *
     * <p>这里适合演示 MyBatis 原生能力：{@code <where>}、{@code <if>}、{@code <foreach>}，
     * 以及 MyBatis-Plus 分页插件配合 {@code Page} 参数自动追加 limit。</p>
     */
    List<User> selectUsersByXml(@Param("page") Page<User> page,
                                @Param("username") String username,
                                @Param("className") String className,
                                @Param("ids") List<Long> ids);

    /**
     * XML 查询返回 Map 的聚合统计示例。
     */
    List<Map<String, Object>> countUsersByClass();

    /**
     * MyBatis-Plus 分页接口也可以写在 Mapper 中，返回 {@code IPage}。
     */
    IPage<User> selectUserPageByXml(IPage<User> page, @Param("className") String className);

    /**
     * 绕过逻辑删除条件的原生查询，便于观察 deleted 字段真实值。
     */
    User selectIgnoreLogicDelete(@Param("id") Long id);
}
