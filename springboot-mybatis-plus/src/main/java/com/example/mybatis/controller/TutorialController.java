package com.example.mybatis.controller;

import com.example.common.result.ResultBody;
import com.example.mybatis.service.TutorialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * MyBatis-Plus 教程入口。
 *
 * <p>建议新手先访问这几个接口：</p>
 * <ol>
 *     <li>{@code /tutorial/check}：确认数据库是否连通。</li>
 *     <li>{@code /tutorial/init}：初始化学习数据。</li>
 *     <li>{@code /tutorial/overview}：查看学习路径。</li>
 *     <li>{@code /tutorial/plugins}：查看插件作用。</li>
 * </ol>
 */
@Tag(name = "MyBatis-Plus 教程入口")
@Validated
@RestController
@RequestMapping("/tutorial")
public class TutorialController {

    @Resource
    private TutorialService tutorialService;

    @Operation(summary = "教程导航")
    @GetMapping("/overview")
    public ResultBody<Map<String, Object>> overview() {
        return ResultBody.success(tutorialService.overview());
    }

    @Operation(summary = "数据库连接检查")
    @GetMapping("/check")
    public ResultBody<Map<String, Object>> checkDatabase() {
        return ResultBody.success(tutorialService.checkDatabase());
    }

    @Operation(summary = "初始化学习数据")
    @PostMapping("/init")
    public ResultBody<Map<String, Object>> init() {
        return ResultBody.success(tutorialService.initDemoData());
    }

    @Operation(summary = "插件说明")
    @GetMapping("/plugins")
    public ResultBody<Map<String, Object>> plugins() {
        return ResultBody.success(tutorialService.pluginSummary());
    }
}
