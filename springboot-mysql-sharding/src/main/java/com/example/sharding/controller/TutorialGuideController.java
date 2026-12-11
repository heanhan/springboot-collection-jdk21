package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.vo.TutorialGuideVo;
import com.example.sharding.service.TutorialGuideService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 教程指南接口 —— 与当前激活的 profile 无关，任何场景下都可访问
 *
 * <p>用法：启动后访问 {@code GET /sharding/api/tutorial/guide} 看全部场景，
 * {@code GET /sharding/api/tutorial/current} 看当前场景该点什么接口、该看哪段日志。
 */
@RequestMapping(value = "/api/tutorial")
@RestController
public class TutorialGuideController {

    @Resource
    private TutorialGuideService tutorialGuideService;

    /**
     * 全部教程场景
     */
    @GetMapping("/guide")
    public ResultBody<List<TutorialGuideVo>> guide() {
        return ResultBody.success(tutorialGuideService.listAll());
    }

    /**
     * 当前激活场景
     */
    @GetMapping("/current")
    public ResultBody<TutorialGuideVo> current() {
        return ResultBody.success(tutorialGuideService.current());
    }
}
