package com.example.agentscope.harness.service;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.workspace.WorkspaceManager;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 知识点 10/11：工作区 Workspace 与记忆 Memory 的文件观察
 *
 * <p>工作区是 Harness「事实来源」理念的载体：
 * AGENTS.md（说明书，注入系统提示）、memory/（长期记忆）、
 * sessions/（会话镜像）、skills/（技能，第 5 步）以及按用户隔离的业务文件。
 * 本服务把这些目录与文件内容暴露成接口，方便边聊边看文件变化。</p>
 */
@Service
public class LabWorkspaceService {

    /**
     * 目录树最大深度与条目上限，防止工作区变大后接口失控
     */
    private static final int MAX_DEPTH = 5;
    private static final int MAX_ENTRIES = 300;

    private final HarnessAgent labHarnessAgent;

    public LabWorkspaceService(HarnessAgent labHarnessAgent) {
        this.labHarnessAgent = labHarnessAgent;
    }

    /**
     * 工作区目录树：直观看到 AGENTS.md / memory / sessions / 用户隔离目录
     */
    public List<Map<String, Object>> tree(String userId) {
        Path workspace = labHarnessAgent.getWorkspaceManager().getWorkspace();
        List<Map<String, Object>> entries = new ArrayList<Map<String, Object>>();
        try (Stream<Path> walk = Files.walk(workspace, MAX_DEPTH)) {
            List<Path> paths = walk.sorted().toList();
            for (Path path : paths) {
                if (entries.size() >= MAX_ENTRIES) {
                    break;
                }
                if (path.equals(workspace)) {
                    continue;
                }
                Map<String, Object> entry = new LinkedHashMap<String, Object>();
                entry.put("path", workspace.relativize(path).toString());
                boolean directory = Files.isDirectory(path);
                entry.put("type", directory ? "dir" : "file");
                entry.put("sizeBytes", directory ? 0L : Files.size(path));
                entries.add(entry);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("读取工作区目录失败：" + workspace, exception);
        }
        return entries;
    }

    /**
     * 读取 AGENTS.md（工作区说明书，会被注入系统提示）
     */
    public String agentsMd(String userId) {
        return labHarnessAgent.getWorkspaceManager().readAgentsMd(buildContext(userId));
    }

    /**
     * 列出当前用户的记忆文件：MEMORY.md（整理后的长期记忆）+ memory/ 每日日志
     */
    public List<Map<String, Object>> memoryFiles(String userId) {
        WorkspaceManager manager = labHarnessAgent.getWorkspaceManager();
        RuntimeContext ctx = buildContext(userId);
        List<Map<String, Object>> files = new ArrayList<Map<String, Object>>();

        Path memoryMd = manager.resolveRuntimeDataPath(ctx, "MEMORY.md");
        if (Files.exists(memoryMd)) {
            files.add(fileEntry(manager.getWorkspace(), memoryMd));
        }
        Path memoryDir = manager.getMemoryDir(ctx);
        if (Files.exists(memoryDir)) {
            try (Stream<Path> walk = Files.walk(memoryDir, MAX_DEPTH)) {
                List<Path> paths = walk.filter(Files::isRegularFile).sorted().toList();
                for (Path path : paths) {
                    if (files.size() >= MAX_ENTRIES) {
                        break;
                    }
                    files.add(fileEntry(manager.getWorkspace(), path));
                }
            } catch (IOException exception) {
                throw new IllegalStateException("读取记忆目录失败：" + memoryDir, exception);
            }
        }
        return files;
    }

    /**
     * 读取工作区内指定文件内容（相对路径，如 MEMORY.md 或 memory/2026-12-31.md）。
     * readManagedWorkspaceFileUtf8 内部做了路径归一化与越界检查，防止目录穿越。
     */
    public String fileContent(String userId, String relativePath) {
        String content = labHarnessAgent.getWorkspaceManager()
                .readManagedWorkspaceFileUtf8(buildContext(userId), relativePath);
        if (content.isEmpty()) {
            throw new IllegalArgumentException("文件不存在或为空：" + relativePath
                    + "（可先调用 /harness/memory/files 查看有哪些文件）");
        }
        return content;
    }

    private Map<String, Object> fileEntry(Path workspace, Path file) {
        Map<String, Object> entry = new LinkedHashMap<String, Object>();
        entry.put("path", workspace.relativize(file).toString());
        try {
            entry.put("sizeBytes", Files.size(file));
        } catch (IOException exception) {
            entry.put("sizeBytes", -1L);
        }
        return entry;
    }

    private RuntimeContext buildContext(String userId) {
        String normalized = userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
        return RuntimeContext.builder()
                .userId(normalized)
                .sessionId("workspace-observe")
                .build();
    }
}