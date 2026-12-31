package com.example.agentscope.harness.service;

import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.FilesystemChatRequest;
import com.example.agentscope.harness.model.LabChatResponse;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.UserMessage;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识点 12/13：文件系统 Filesystem 与沙箱 Sandbox
 *
 * <p>同一套 read_file / write_file / execute 工具，底层可以换三种文件系统形态：</p>
 * <ul>
 *   <li>LocalFilesystemSpec：直接操作宿主机目录，mode 决定边界
 *       （SANDBOXED 只许工作区内 / ROOTED 允许显式加根 / UNRESTRICTED 不限制），
 *       IsolationScope.USER 时每个用户一个子目录，互相不可见；</li>
 *   <li>RemoteFilesystemSpec：文件放进 BaseStore（键值存储），
 *       本演示用 InMemoryStore + IsolationScope.GLOBAL，所有用户共享同一份文件，
 *       生产可换 Redis / 数据库实现；</li>
 *   <li>DockerFilesystemSpec：文件与 shell 全部进 Docker 容器执行；
 *       工作区投影是单向的（宿主机 → 容器），默认只注入 AGENTS.md / skills 等说明资产，
 *       容器里写的业务文件默认留在容器内；docker CLI 继承进程环境变量，
 *       DOCKER_HOST 指向远程守护进程即可用远程服务器当沙箱。</li>
 * </ul>
 */
@Service
public class LabFilesystemService {

    private final HarnessAgent labHarnessAgent;
    private final HarnessAgent labSharedAgent;
    /**
     * 沙箱 Agent 是条件装配（sandbox-enabled=true 才存在），
     * 用 ObjectProvider 延迟获取：没开启时 Bean 不存在也不影响启动
     */
    private final ObjectProvider<HarnessAgent> labSandboxAgentProvider;
    private final HarnessLabProperties properties;
    private final Duration timeout;

    public LabFilesystemService(
            HarnessAgent labHarnessAgent,
            HarnessAgent labSharedAgent,
            @Qualifier("labSandboxAgent") ObjectProvider<HarnessAgent> labSandboxAgentProvider,
            HarnessLabProperties properties) {
        this.labHarnessAgent = labHarnessAgent;
        this.labSharedAgent = labSharedAgent;
        this.labSandboxAgentProvider = labSandboxAgentProvider;
        this.properties = properties;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());
    }

    /**
     * 按 agent 参数选择文件系统形态对话。
     * 演示建议：
     * shared 用 alice 写文件、bob 读同一文件（全局共享）；
     * harness 用 alice / bob 各写同名文件（按用户隔离，互不可见）；
     * sandbox 执行 uname -a 看容器内的 Linux 环境。
     */
    public LabChatResponse chat(FilesystemChatRequest request) {
        HarnessAgent agent = resolveAgent(request.getAgent());
        RuntimeContext ctx = RuntimeContext.builder()
                .userId(normalizeUser(request.getUserId()))
                .sessionId(request.getSessionId())
                .build();
        long start = System.currentTimeMillis();
        Msg answer = agent
                .call(List.of(new UserMessage(request.getMessage())), ctx)
                .block(timeout);
        return new LabChatResponse(
                agent.getName(),
                request.getSessionId(),
                answer == null ? "" : answer.getTextContent(),
                System.currentTimeMillis() - start);
    }

    /**
     * 三种文件系统形态对照表：与装配代码一一对应
     */
    public Map<String, Object> info() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();

        Map<String, Object> local = new LinkedHashMap<String, Object>();
        local.put("agent", "harness（lab-harness）");
        local.put("spec", "LocalFilesystemSpec");
        local.put("mode", "SANDBOXED：只允许访问工作区内路径，越界（如 /etc/passwd、../）会被拒绝");
        local.put("isolation", "USER：每个用户独立子目录 workspace/<userId>/，互相不可见");
        local.put("storage", "宿主机目录 " + properties.getHarnessWorkspaceDirectory());
        local.put("tryIt", "alice 与 bob 各写 notes.md 再互读，验证隔离；让 Agent 读 /etc/passwd 验证越界拦截");
        root.put("local", local);

        Map<String, Object> remote = new LinkedHashMap<String, Object>();
        remote.put("agent", "shared（lab-shared）");
        remote.put("spec", "RemoteFilesystemSpec(InMemoryStore)");
        remote.put("mode", "无本地路径概念，文件是存储里的键值条目");
        remote.put("isolation", "GLOBAL：所有用户共享同一份文件");
        remote.put("storage", "进程内存（演示用），重启即清空；生产可换 Redis / 数据库实现的 BaseStore");
        remote.put("tryIt", "alice 写 team-plan.md，换 bob 读同一文件，验证共享");
        root.put("remote", remote);

        Map<String, Object> docker = new LinkedHashMap<String, Object>();
        docker.put("agent", "sandbox（lab-sandbox，条件装配）");
        docker.put("spec", "DockerFilesystemSpec");
        docker.put("mode", "文件与 shell 全部在容器内执行；工作区投影单向（宿主机→容器），默认只注入 AGENTS.md / skills 等说明资产");
        docker.put("isolation", "USER：每个用户独立容器与工作区");
        docker.put("storage", "容器镜像 " + properties.getSandboxImage() + "，宿主机工作区 " + properties.getSandboxWorkspaceDirectory());
        docker.put("enabled", properties.isSandboxEnabled());
        docker.put("tryIt", "执行 uname -a 与 cat /etc/os-release 看容器环境（Linux 而非宿主机 macOS）；write_file 写文件再 execute cat 验证容器内文件操作");
        root.put("docker", docker);

        return root;
    }

    /**
     * 沙箱运行环境信息：是否开启、镜像、DOCKER_HOST 指向。
     * DOCKER_HOST 由启动进程的环境变量继承给 docker CLI，
     * 形如 ssh://root@172.16.75.106 时表示用远程服务器上的 Docker 守护进程。
     */
    public Map<String, Object> sandboxInfo() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("enabled", properties.isSandboxEnabled());
        root.put("image", properties.getSandboxImage());
        String dockerHost = System.getenv("DOCKER_HOST");
        root.put("dockerHost", dockerHost == null || dockerHost.isEmpty() ? "（未设置，使用本机 Docker）" : dockerHost);
        root.put("agentReady", labSandboxAgentProvider.getIfAvailable() != null);

        List<String> notes = new ArrayList<String>();
        notes.add("开启方式：启动参数 --harness.lab.sandbox-enabled=true");
        notes.add("远程沙箱：启动前 export DOCKER_HOST=ssh://root@<服务器>，服务器需已拉取镜像");
        notes.add("DockerSandbox 底层调用 docker CLI（ProcessBuilder 继承环境变量），无需 Java Docker 客户端依赖");
        root.put("notes", notes);
        return root;
    }

    private HarnessAgent resolveAgent(String agent) {
        if ("shared".equals(agent)) {
            return labSharedAgent;
        }
        if ("sandbox".equals(agent)) {
            HarnessAgent sandboxAgent = labSandboxAgentProvider.getIfAvailable();
            if (sandboxAgent == null) {
                throw new IllegalStateException(
                        "沙箱 Agent 未启用：请用 --harness.lab.sandbox-enabled=true 启动，"
                                + "并确认 docker CLI 可用（远程沙箱需先 export DOCKER_HOST=ssh://root@<服务器>）");
            }
            return sandboxAgent;
        }
        return labHarnessAgent;
    }

    private String normalizeUser(String userId) {
        return userId == null || userId.trim().isEmpty() ? "local-demo-user" : userId.trim();
    }
}