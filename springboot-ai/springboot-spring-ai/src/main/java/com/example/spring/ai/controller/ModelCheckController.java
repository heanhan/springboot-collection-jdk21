package com.example.spring.ai.controller;

import com.example.spring.ai.model.vo.ModelCheckResult;
import com.example.spring.ai.service.ModelCheckService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模型检查接口会真实调用 Chat 和 Embedding，而不是只检查 Bean 是否存在。
 */
@RestController
@RequestMapping("/api/ai")
public class ModelCheckController
{
    @Resource
    private ModelCheckService modelCheckService;

    @GetMapping("/model-check")
    public ModelCheckResult modelCheck()
    {
        return modelCheckService.checkModels();
    }
}
