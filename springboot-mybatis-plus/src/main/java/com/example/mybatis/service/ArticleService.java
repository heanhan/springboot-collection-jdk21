package com.example.mybatis.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.Article;
import com.example.mybatis.enums.ArticleStatus;

import java.util.List;

/**
 * 文章服务。
 */
public interface ArticleService extends IService<Article> {

    List<Article> listPublished(Long authorId);

    Boolean changeStatus(Long id, ArticleStatus status);
}
