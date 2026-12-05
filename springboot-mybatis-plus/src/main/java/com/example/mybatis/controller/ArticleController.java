package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.Article;
import com.example.mybatis.enums.ArticleStatus;
import com.example.mybatis.service.ArticleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文章示例：枚举、分页、Active Record。
 *
 * <p>Active Record 的写法非常直观，但会让实体对象直接访问数据库。学习时可以用它理解 MP 能力，
 * 实际项目复杂业务仍建议走 Controller → Service → Mapper。</p>
 */
@Tag(name = "文章管理-枚举/分页/ActiveRecord")
@Validated
@RestController
@RequestMapping("/tutorial/article")
public class ArticleController {

    @Resource
    private ArticleService articleService;

    @Operation(summary = "新增或更新文章")
    @PostMapping("/save")
    public ResultBody<Long> save(@RequestBody Article article) {
        article.setVersion(article.getVersion() == null ? 0 : article.getVersion());
        articleService.saveOrUpdate(article);
        return ResultBody.success(article.getId());
    }

    @Operation(summary = "分页查询文章")
    @GetMapping("/page")
    public ResultBody<IPage<Article>> page(@RequestParam(defaultValue = "1") long current,
                                           @RequestParam(defaultValue = "10") long size,
                                           @RequestParam(required = false) Integer statusCode) {
        Page<Article> page = new Page<>(current, size);
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .eq(statusCode != null, Article::getStatus, ArticleStatus.of(statusCode))
                .orderByDesc(Article::getId);
        return ResultBody.success(articleService.page(page, wrapper));
    }

    @Operation(summary = "查询已发布文章")
    @GetMapping("/published")
    public ResultBody<List<Article>> published(@RequestParam(required = false) Long authorId) {
        return ResultBody.success(articleService.listPublished(authorId));
    }

    @Operation(summary = "修改文章状态")
    @PostMapping("/changeStatus")
    public ResultBody<Boolean> changeStatus(@RequestParam Long id, @RequestParam Integer statusCode) {
        return ResultBody.success(articleService.changeStatus(id, ArticleStatus.of(statusCode)));
    }

    @Operation(summary = "Active Record 插入示例")
    @PostMapping("/active-record/insert")
    public ResultBody<Article> arInsert(@RequestBody Article article) {
        article.setId(null);
        article.setStatus(article.getStatus() == null ? ArticleStatus.DRAFT : article.getStatus());
        article.setViewCount(article.getViewCount() == null ? 0 : article.getViewCount());
        article.setVersion(0);
        article.setDeleted(0);
        LocalDateTime now = LocalDateTime.now();
        article.setCreateTime(now);
        article.setUpdateTime(now);
        // 这里不调用 service/mapper，直接让实体自己完成 INSERT，这就是 Active Record 模式。
        boolean saved = article.insert();
        return ResultBody.success(saved ? article : null);
    }

    @Operation(summary = "Active Record 更新示例")
    @PostMapping("/active-record/update")
    public ResultBody<Boolean> arUpdate(@RequestParam Long id, @RequestParam(required = false) String title) {
        Article article = new Article();
        article.setId(id);
        if (title != null && !title.isBlank()) {
            article.setTitle(title);
        }
        boolean updated = article.updateById();
        return ResultBody.success(updated);
    }

    @Operation(summary = "Active Record 统计示例")
    @PostMapping("/active-record/selectCount")
    public ResultBody<Map<String, Object>> arSelectCount(@RequestParam(required = false) Long authorId) {
        Article article = new Article();
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(authorId != null, Article::getAuthorId, authorId);
        Long count = article.selectCount(wrapper);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", count);
        result.put("authorId", authorId);
        return ResultBody.success(result);
    }
}
