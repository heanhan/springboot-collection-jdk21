package com.example.spring.ai.controller;

import com.example.spring.ai.model.vo.StructuredOutputCheckResult;
import com.example.spring.ai.model.vo.ToolCallingCheckResult;
import com.example.spring.ai.service.CapabilityService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 高阶能力探测接口。结果中的 supported 反映本地模型的真实兼容情况。
 */
@RestController
@RequestMapping("/api/ai/capabilities")
public class CapabilityController
{
    @Resource
    private CapabilityService capabilityService;

    @PostMapping("/tool-calling")
    public ToolCallingCheckResult toolCalling()
    {
        return capabilityService.checkToolCalling();
    }

    @PostMapping("/structured-output")
    public StructuredOutputCheckResult structuredOutput()
    {
        return capabilityService.checkStructuredOutput();
    }
}
