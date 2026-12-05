package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exceptins.BizException;
import com.example.mybatis.entity.Article;
import com.example.mybatis.enums.ArticleStatus;
import com.example.mybatis.mapper.ArticleMapper;
import com.example.mybatis.service.ArticleService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文章服务实现。
 *
 * <p>虽然 {@link Article} 继承了 {@code Model<Article>}，本服务仍保留标准 Mapper 查询方式，
 * 让学习者看到 Active Record 和 Service 两种风格是可以共存的。</p>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article> implements ArticleService {

    @Resource
    private ArticleMapper articleMapper;

    @Override
    public List<Article> listPublished(Long authorId) {
        return articleMapper.selectPublished(authorId);
    }

    @Override
    public Boolean changeStatus(Long id, ArticleStatus status) {
        if (status == null) {
            throw new BizException("文章状态不能为空");
        }
        Article article = articleMapper.selectById(id);
        if (article == null) {
            throw new BizException("文章不存在");
        }
        article.setStatus(status);
        return updateById(article);
    }
}
