package com.example.sharding.service;

import com.example.sharding.model.vo.TutorialGuideVo;

import java.util.List;

/**
 * 教程指南服务 —— 把「有哪些场景、各自看什么」做成接口
 *
 * <p>启动后访问 {@code GET /sharding/api/tutorial/guide} 即可拿到全部场景与当前激活场景，
 * 不需要翻源码就知道下一步该点什么接口、该看哪段日志。
 */
public interface TutorialGuideService {

    /**
     * 全部场景，当前激活的场景 {@code current=true}
     */
    List<TutorialGuideVo> listAll();

    /**
     * 当前激活的场景；未激活任何教程场景时返回 null
     */
    TutorialGuideVo current();
}
