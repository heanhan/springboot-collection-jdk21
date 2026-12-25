package com.example.portal.model.vo;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.function.Function;

/**
 * 统一分页返回体，屏蔽 MyBatis-Plus IPage 的内部字段。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    private List<T> records;

    private long total;

    private long current;

    private long size;

    public static <T> PageResult<T> from(IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public static <T, R> PageResult<R> from(IPage<T> page, Function<T, R> converter) {
        return new PageResult<>(
                page.getRecords().stream().map(converter).toList(),
                page.getTotal(), page.getCurrent(), page.getSize());
    }
}
