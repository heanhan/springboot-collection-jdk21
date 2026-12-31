package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.service.LabWorkspaceService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 知识点 10/11：工作区 Workspace 与记忆 Memory
 *
 * <p>/workspace/tree 看工作区目录结构（换 userId 对比用户隔离）；
 * /workspace/agents-md 看注入系统提示的说明书；
 * /memory/files 与 /memory/content 观察长期记忆文件 ——
 * 先对 /harness/harness/chat 说「我不吃辣，喜欢靠窗座位」，
 * 一轮结束后记忆抽取会自动写出每日日志并整理进 MEMORY.md。</p>
 */
@RestController
public class WorkspaceController {

    @Resource
    private LabWorkspaceService labWorkspaceService;

    /**
     * 工作区目录树
     */
    @GetMapping("/harness/workspace/tree")
    public List<Map<String, Object>> tree(
            @RequestParam(defaultValue = "local-demo-user") String userId) {
        return labWorkspaceService.tree(userId);
    }

    /**
     * AGENTS.md 内容（工作区说明书）
     */
    @GetMapping("/harness/workspace/agents-md")
    public String agentsMd(
            @RequestParam(defaultValue = "local-demo-user") String userId) {
        return labWorkspaceService.agentsMd(userId);
    }

    /**
     * 当前用户的记忆文件列表
     */
    @GetMapping("/harness/memory/files")
    public List<Map<String, Object>> memoryFiles(
            @RequestParam(defaultValue = "local-demo-user") String userId) {
        return labWorkspaceService.memoryFiles(userId);
    }

    /**
     * 读取工作区文件内容（相对路径，如 MEMORY.md、memory/2026-12-31.md）
     */
    @GetMapping("/harness/memory/content")
    public String memoryContent(
            @RequestParam(defaultValue = "local-demo-user") String userId,
            @RequestParam(defaultValue = "MEMORY.md") String file) {
        return labWorkspaceService.fileContent(userId, file);
    }
}