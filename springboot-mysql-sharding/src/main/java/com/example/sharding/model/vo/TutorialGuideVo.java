package com.example.sharding.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 教程指南出参 —— GET /tutorial/guide 返回当前场景的学习要点
 *
 * <p>把「规则文件在哪、该观察什么、有哪些接口可点」做成接口，
 * 是为了让学习者在启动应用后不用翻源码就能拿到操作路线。
 */
@Data
public class TutorialGuideVo {

    /**
     * 当前 Spring Profile 中生效的教程场景名（sharding / custom / readwrite / encrypt / shadow）
     */
    private String scenario;

    /**
     * 场景标题
     */
    private String title;

    /**
     * 当前加载的 ShardingSphere 规则文件
     */
    private String ruleFile;

    /**
     * 观察要点
     */
    private String observation;

    /**
     * 当前 profile 是否已激活该场景
     */
    private Boolean current;

    /**
     * 可点击的接口清单（含 context-path 后缀）
     */
    private List<String> endpoints = new ArrayList<String>();

    /**
     * 日志位置提示
     */
    private String logHint;
}
