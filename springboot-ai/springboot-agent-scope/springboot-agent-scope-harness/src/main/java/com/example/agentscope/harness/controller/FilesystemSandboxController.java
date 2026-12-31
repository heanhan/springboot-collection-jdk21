package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.FilesystemChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import com.example.agentscope.harness.service.LabFilesystemService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 知识点 12/13：文件系统 Filesystem 与沙箱 Sandbox
 *
 * <p>/filesystem/info 看三种文件系统形态对照；
 * /filesystem/chat 用 agent 参数切换 harness（本地隔离）/ shared（远程共享）/ sandbox（Docker 容器）；
 * /sandbox/info 看沙箱开关、镜像与 DOCKER_HOST 指向。</p>
 */
@RestController
public class FilesystemSandboxController {

    @Resource
    private LabFilesystemService labFilesystemService;

    /**
     * 三种文件系统形态对照（Local / Remote / Docker）
     */
    @GetMapping("/harness/filesystem/info")
    public Map<String, Object> info() {
        return labFilesystemService.info();
    }

    /**
     * 文件系统演示对话：agent=harness|shared|sandbox
     */
    @PostMapping("/harness/filesystem/chat")
    public LabChatResponse chat(@Valid @RequestBody FilesystemChatRequest request) {
        return labFilesystemService.chat(request);
    }

    /**
     * 沙箱运行环境信息
     */
    @GetMapping("/harness/sandbox/info")
    public Map<String, Object> sandboxInfo() {
        return labFilesystemService.sandboxInfo();
    }
}