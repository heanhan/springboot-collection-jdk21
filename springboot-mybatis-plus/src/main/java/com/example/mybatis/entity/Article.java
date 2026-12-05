package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.activerecord.Model;
import com.example.mybatis.enums.ArticleStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文章表，用于演示 MyBatis-Plus Active Record 模式。
 *
 * <p>Active Record 让实体自己拥有 {@code insert/updateById/deleteById} 等方法，学习时很直观，
 * 但项目复杂后通常不推荐所有业务都这么写，原因包括：</p>
 * <ul>
 *     <li>实体层承担数据访问职责，边界不清。</li>
 *     <li>事务、缓存、权限控制更难集中在 service。</li>
 *     <li>单测和替换数据源成本更高。</li>
 * </ul>
 *
 * <p>所以本示例用它来理解 MP 能力，业务代码仍以 Service/Mapper 为主。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_article")
public class Article extends Model<Article> {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String content;

    private Long authorId;

    private ArticleStatus status;

    private Integer viewCount;

    private Integer version;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @Override
    public Serializable pkVal() {
        return id;
    }
}
