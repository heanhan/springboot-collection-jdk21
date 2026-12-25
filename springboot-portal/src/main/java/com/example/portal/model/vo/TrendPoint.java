package com.example.portal.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 访问趋势点。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrendPoint {

    private String date;

    private long pv;

    private long uv;
}
