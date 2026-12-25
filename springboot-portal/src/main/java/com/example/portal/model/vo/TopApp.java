package com.example.portal.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 访问量排行条目。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TopApp {

    private Long appId;

    private String appName;

    private long visits;
}
