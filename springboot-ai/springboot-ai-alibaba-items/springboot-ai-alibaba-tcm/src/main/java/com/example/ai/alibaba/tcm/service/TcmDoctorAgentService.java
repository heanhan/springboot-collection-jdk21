package com.example.ai.alibaba.tcm.service;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.Hook;
import com.alibaba.cloud.ai.graph.agent.hook.skills.SkillsAgentHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.skills.SkillMetadata;
import com.alibaba.cloud.ai.graph.skills.registry.SkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.classpath.ClasspathSkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.filesystem.FileSystemSkillRegistry;
import com.example.ai.alibaba.tcm.model.vo.SkillVo;
import com.example.ai.alibaba.tcm.model.vo.ToolInfoVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 张仲景专家智能体服务
 *
 * <p>把 resources/agents 下的静态资产装配成 ReactAgent：
 * <br>1）{@code doctor_zhang/SOUL.md}、{@code common/*.md} 拼成 systemPrompt，作为角色与安全约束；
 * <br>2）{@code ClasspathSkillRegistry} 扫描 {@code agents} 目录，找到 doctor_zhang/SKILL.md；
 * <br>3）{@code SkillsAgentHook} 把技能列表注入系统提示并注册 read_skill 工具（渐进式披露）；
 * <br>4）{@link TcmTools} 的 @Tool 方法通过 methodTools 注册为可调用工具；
 * <br>5）{@link MemorySaver} 结合 RunnableConfig.threadId 保存同一会话的多轮状态。</p>
 */
@Service
public class TcmDoctorAgentService {

    private static final Logger log = LoggerFactory.getLogger(TcmDoctorAgentService.class);

    /**
     * 所有回答统一附加的免责声明
     */
    public static final String DISCLAIMER = "本回答由 AI 根据中医资料生成，仅供学习与健康参考，"
            + "不能替代执业中医师的面对面诊断与处方；如有不适请及时线下就医。";

    private final SkillRegistry skillRegistry;
    private final SkillsAgentHook skillsAgentHook;
    private final ReactAgent doctorAgent;
    private final TcmTools tcmTools;

    public TcmDoctorAgentService(ChatModel chatModel, TcmTools tcmTools) {
        this.tcmTools = tcmTools;

        // 1. 从 classpath:agents 加载技能（目录下必须有 SKILL.md 才会被识别为技能）
        this.skillRegistry = buildSkillRegistry();

        // 2. Skills Hook：注入技能列表 + 注册 read_skill 工具
        this.skillsAgentHook = SkillsAgentHook.builder()
                .skillRegistry(this.skillRegistry)
                .build();

        // 3. 系统提示 = 角色设定（SOUL）+ 四诊 SOP + 危险信号 + 工具使用约束
        String systemPrompt = readClasspathText("agents/doctor_zhang/SOUL.md")
                + "\n\n" + readClasspathText("agents/common/four-diagnosis-sop.md")
                + "\n\n" + readClasspathText("agents/common/danger-signs.md")
                + "\n\n【工具使用约束】开具处方前必须调用 herb_interaction_check 校验配伍禁忌；"
                + "需要方剂参考时调用 prescription_assist；检索医案调用 find_similar_cases；"
                + "读取资料调用 read_reference。遇到危险信号必须建议立即线下急诊或拨打 120。"
                + "\n\n【输出要求】回答末尾必须附加免责声明：" + DISCLAIMER;

        this.doctorAgent = ReactAgent.builder()
                .name("doctor_zhang")
                .description("伤寒学派中医专家张仲景，擅长六经辨证与经方运用")
                .model(chatModel)
                .systemPrompt(systemPrompt)
                .tools(ToolCallbacks.from(tcmTools))
                .hooks(new Hook[]{skillsAgentHook})
                .saver(new MemorySaver())
                .outputKey("diagnosis")
                .enableLogging(true)
                .build();
    }

    /**
     * 执行一次专家问诊
     *
     * @param message  患者主诉
     * @param threadId 会话线程 ID，同一 threadId 共享多轮记忆
     * @return 专家回答文本
     */
    public String consult(String message, String threadId) {
        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        try {
            AssistantMessage answer = doctorAgent.call(message, config);
            return answer.getText();
        } catch (GraphRunnerException exception) {
            log.error("张仲景 Agent 执行失败：{}", exception.getMessage());
            throw new IllegalStateException("张仲景 Agent 执行失败：" + exception.getMessage(), exception);
        }
    }

    /**
     * 列出已加载的技能
     */
    public List<SkillVo> listSkills() {
        List<SkillVo> result = new ArrayList<SkillVo>();
        for (SkillMetadata metadata : skillRegistry.listAll()) {
            SkillVo vo = new SkillVo();
            vo.setName(metadata.getName());
            vo.setDescription(metadata.getDescription());
            vo.setSkillPath(metadata.getSkillPath());
            result.add(vo);
        }
        return result;
    }

    /**
     * 列出已注册的工具（名称与描述来自 @Tool 注解）
     */
    public List<ToolInfoVo> listTools() {
        List<ToolInfoVo> result = new ArrayList<ToolInfoVo>();
        ToolCallback[] callbacks = ToolCallbacks.from(tcmTools);
        for (ToolCallback callback : callbacks) {
            result.add(new ToolInfoVo(
                    callback.getToolDefinition().name(),
                    callback.getToolDefinition().description()));
        }
        return result;
    }

    /**
     * 构建技能注册表：优先使用 ClasspathSkillRegistry 扫描 classpath:agents。
     *
     * <p>Spring Boot 4 的 java -jar 使用嵌套 jar URL（jar:nested:...），SAA 2.1.0.1 的
     * ClasspathSkillRegistry 只识别 file: 与 jar:file:，在嵌套 jar 下会扫描为空。
     * 因此扫描为空时回退：把 doctor_zhang/SKILL.md 解压到临时目录，用
     * FileSystemSkillRegistry 加载，保证 jar 直接运行也能看到技能。</p>
     */
    private SkillRegistry buildSkillRegistry() {
        ClasspathSkillRegistry classpathRegistry = ClasspathSkillRegistry.builder()
                .classpathPath("agents")
                .build();
        if (!classpathRegistry.listAll().isEmpty()) {
            return classpathRegistry;
        }
        try {
            Path skillsRoot = Files.createTempDirectory("tcm-skills-");
            Path skillDir = skillsRoot.resolve("doctor-zhang");
            Files.createDirectories(skillDir);
            byte[] skillBytes = new ClassPathResource("agents/doctor_zhang/SKILL.md")
                    .getInputStream().readAllBytes();
            Files.write(skillDir.resolve("SKILL.md"), skillBytes);
            Path projectDir = Files.createTempDirectory("tcm-empty-skills-");
            log.info("嵌套 jar 下 ClasspathSkillRegistry 未扫描到技能，已把 SKILL.md 解压到临时目录改用 FileSystemSkillRegistry");
            return FileSystemSkillRegistry.builder()
                    .userSkillsDirectory(skillsRoot.toString())
                    .projectSkillsDirectory(projectDir.toString())
                    .build();
        } catch (IOException exception) {
            throw new IllegalStateException("加载中医技能失败", exception);
        }
    }

    /**
     * 读取 classpath 下的文本资源
     */
    public static String readClasspathText(String path) {
        ClassPathResource resource = new ClassPathResource(path);
        try {
            byte[] bytes = resource.getInputStream().readAllBytes();
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("读取 classpath 资源失败：" + path, exception);
        }
    }
}
