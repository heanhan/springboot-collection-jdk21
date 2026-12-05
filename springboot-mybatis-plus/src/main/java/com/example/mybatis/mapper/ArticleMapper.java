package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.mybatis.entity.Article;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文章 Mapper。
 *
 * <p>该实体继承 {@code Model<Article>}，所以 Active Record 能力由实体提供；Mapper 在这里主要用于
 * XML 自定义查询和复杂统计。</p>
 */
@Mapper
public interface ArticleMapper extends BaseMapper<Article> {

    /**
     * 查询已发布文章，演示 XML resultMap 和枚举字段映射。
     */
    List<Article> selectPublished(@Param("authorId") Long authorId);
}
