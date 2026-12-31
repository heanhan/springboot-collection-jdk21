package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.middleware.LabAuditMiddleware;
import com.example.agentscope.harness.model.MiddlewareTraceEntry;
import com.example.agentscope.harness.model.ModelInfoVo;
import io.agentscope.core.model.Model;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识点 3/4：Middleware 与 Model 的观察接口
 *
 * <p>/harness/model/info 展示模型装配参数；
 * /harness/middleware/trace 回看审计中间件记录的拦截点顺序与耗时，
 * 对照代码理解洋葱模型：onAgent 包住 onReasoning / onActing，onReasoning 包住 onModelCall。</p>
 */
@RestController
public class ModelInfoController {

    @Resource
    private HarnessLabProperties properties;

    @Resource
    private Model labModel;

    @Resource
    private LabAuditMiddleware labAuditMiddleware;

    /**
     * 当前模型装配信息
     */
    @GetMapping("/harness/model/info")
    public ModelInfoVo modelInfo() {
        return new ModelInfoVo(
                labModel.getModelName(),
                properties.getBaseUrl(),
                properties.isStream(),
                properties.getTemperature(),
                properties.getMaxTokens(),
                properties.getTimeoutSeconds(),
                "OpenAI 兼容协议（agentscope-extensions-model-openai）");
    }

    /**
     * 最近的中间件拦截记录（最新在前，最多 200 条）
     */
    @GetMapping("/harness/middleware/trace")
    public List<MiddlewareTraceEntry> middlewareTrace() {
        return labAuditMiddleware.recentEntries();
    }
}