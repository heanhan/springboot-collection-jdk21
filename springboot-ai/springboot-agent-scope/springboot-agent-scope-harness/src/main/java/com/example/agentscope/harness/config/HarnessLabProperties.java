package com.example.agentscope.harness.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Harness 学习台配置
 *
 * <p>绑定 application.yml 中 harness.lab.* 配置项。
 * 模型密钥 api-key 不写入配置文件：留空时启动阶段从环境变量 AGENTSCOPE_API_KEY 读取，
 * 也可以用启动参数 --harness.lab.api-key=... 运行时注入。</p>
 */
@ConfigurationProperties(prefix = "harness.lab")
public class HarnessLabProperties {

    /**
     * OpenAI 兼容接口地址，必须保留 /v1 后缀
     */
    private String baseUrl = "http://127.0.0.1:8000/v1";

    /**
     * 对话模型名称
     */
    private String modelName = "Qwen3.6-35B-A3B-5bit";

    /**
     * 模型密钥：配置文件中留空，运行时注入（启动参数或环境变量 AGENTSCOPE_API_KEY）
     */
    private String apiKey = "";

    /**
     * 模型内部是否流式生成（HTTP 同步接口仍聚合为完整回答，SSE 接口逐事件推送）
     */
    private boolean stream = true;

    /**
     * 生成随机程度，学习演示用低温度保证稳定
     */
    private double temperature = 0.2;

    /**
     * 单次回答最大 Token 数
     */
    private int maxTokens = 2048;

    /**
     * 单次 Agent 调用超时秒数
     */
    private int timeoutSeconds = 180;

    /**
     * AgentState 会话状态保存目录（JsonFileAgentStateStore）
     */
    private String stateDirectory = ".agentscope-data/harness-lab/state";

    /**
     * 核心组件演示 Agent 的工作区目录
     */
    private String coreWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-core";

    /**
     * 权限系统演示 Agent 的工作区目录（文件工具 / shell 工具在这里读写）
     */
    private String permissionWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-permission";

    /**
     * Harness 全能力主 Agent 的工作区目录
     */
    private String harnessWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-harness";

    /**
     * 共享文件系统演示 Agent 的本地工作区目录（AGENTS.md 等说明书文件）
     */
    private String sharedWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-shared";

    /**
     * 沙箱演示 Agent 的宿主机工作区目录（投影进容器）
     */
    private String sandboxWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-sandbox";

    /**
     * 子 Agent / 技能演示 Agent 的工作区目录（skills/ 下预置技能）
     */
    private String orchestratorWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-orchestrator";

    /**
     * 计划模式演示 Agent 的工作区目录（计划文件与执行产物存放处）
     */
    private String plannerWorkspaceDirectory = ".agentscope-data/harness-lab/workspace-planner";

    /**
     * 是否启用 Docker 沙箱演示 Agent。
     * 需要本机有 docker CLI，且 DOCKER_HOST 指向可用 Docker 守护进程
     * （例如 ssh://root@172.16.75.106），服务器上需已拉取 sandbox-image 镜像。
     */
    private boolean sandboxEnabled = false;

    /**
     * 沙箱容器镜像，官方默认 ubuntu:22.04，容器内用 sh 执行命令
     */
    private String sandboxImage = "ubuntu:22.04";

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public boolean isStream() {
        return stream;
    }

    public void setStream(boolean stream) {
        this.stream = stream;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public String getStateDirectory() {
        return stateDirectory;
    }

    public void setStateDirectory(String stateDirectory) {
        this.stateDirectory = stateDirectory;
    }

    public String getCoreWorkspaceDirectory() {
        return coreWorkspaceDirectory;
    }

    public void setCoreWorkspaceDirectory(String coreWorkspaceDirectory) {
        this.coreWorkspaceDirectory = coreWorkspaceDirectory;
    }

    public String getPermissionWorkspaceDirectory() {
        return permissionWorkspaceDirectory;
    }

    public void setPermissionWorkspaceDirectory(String permissionWorkspaceDirectory) {
        this.permissionWorkspaceDirectory = permissionWorkspaceDirectory;
    }

    public String getHarnessWorkspaceDirectory() {
        return harnessWorkspaceDirectory;
    }

    public void setHarnessWorkspaceDirectory(String harnessWorkspaceDirectory) {
        this.harnessWorkspaceDirectory = harnessWorkspaceDirectory;
    }

    public String getSharedWorkspaceDirectory() {
        return sharedWorkspaceDirectory;
    }

    public void setSharedWorkspaceDirectory(String sharedWorkspaceDirectory) {
        this.sharedWorkspaceDirectory = sharedWorkspaceDirectory;
    }

    public String getSandboxWorkspaceDirectory() {
        return sandboxWorkspaceDirectory;
    }

    public void setSandboxWorkspaceDirectory(String sandboxWorkspaceDirectory) {
        this.sandboxWorkspaceDirectory = sandboxWorkspaceDirectory;
    }

    public String getOrchestratorWorkspaceDirectory() {
        return orchestratorWorkspaceDirectory;
    }

    public void setOrchestratorWorkspaceDirectory(String orchestratorWorkspaceDirectory) {
        this.orchestratorWorkspaceDirectory = orchestratorWorkspaceDirectory;
    }

    public String getPlannerWorkspaceDirectory() {
        return plannerWorkspaceDirectory;
    }

    public void setPlannerWorkspaceDirectory(String plannerWorkspaceDirectory) {
        this.plannerWorkspaceDirectory = plannerWorkspaceDirectory;
    }

    public boolean isSandboxEnabled() {
        return sandboxEnabled;
    }

    public void setSandboxEnabled(boolean sandboxEnabled) {
        this.sandboxEnabled = sandboxEnabled;
    }

    public String getSandboxImage() {
        return sandboxImage;
    }

    public void setSandboxImage(String sandboxImage) {
        this.sandboxImage = sandboxImage;
    }
}