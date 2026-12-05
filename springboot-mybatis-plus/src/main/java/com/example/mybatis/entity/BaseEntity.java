package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 教程实体公共字段。
 *
 * <p>这里集中演示 MyBatis-Plus 最常用的几个实体注解：</p>
 * <ul>
 *     <li>{@link FieldFill#INSERT}：新增时自动填充。</li>
 *     <li>{@link FieldFill#INSERT_UPDATE}：新增和更新都自动填充。</li>
 *     <li>{@link TableLogic}：逻辑删除字段，查询默认追加未删除条件，删除会转成 update。</li>
 *     <li>{@link Version}：乐观锁字段，配合乐观锁插件生效。</li>
 * </ul>
 *
 * <p>注意：自动填充需要字段上有 {@code @TableField(fill = ...)}，并在配置中注册
 * {@code MetaObjectHandler}。只在数据库设置默认值不等于 MyBatis-Plus 自动填充。</p>
 */
@Data
public class BaseEntity implements Serializable {

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(value = "create_by", fill = FieldFill.INSERT)
    private String createBy;

    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableLogic
    @TableField(value = "deleted", fill = FieldFill.INSERT)
    private Integer deleted;

    @Version
    private Integer version;
}
