package com.example.ai.alibaba.tcm.service;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.GraphRepresentation;
import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.example.ai.alibaba.tcm.model.vo.ConsultVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 中医问诊多智能体编排服务（StateGraph）
 *
 * <p>图结构：
 * <pre>
 * START -> triage --(emergency)--> emergency -> END
 *                --(specialist)--> doctor    -> END
 * </pre>
 * triage 节点用规则判断危险信号，条件边根据 route 字段分流：
 * 命中危险信号直接返回急诊转诊指引，不调用大模型；
 * 否则交给张仲景 ReactAgent 节点完成六经辨证与开方。</p>
 */
@Service
public class TcmConsultGraphService {

    private static final Logger log = LoggerFactory.getLogger(TcmConsultGraphService.class);

    private static final String ROUTE_EMERGENCY = "emergency";
    private static final String ROUTE_SPECIALIST = "specialist";

    private final TcmTriageService triageService;
    private final TcmDoctorAgentService doctorAgentService;
    private final CompiledGraph compiledGraph;

    public TcmConsultGraphService(TcmTriageService triageService,
                                  TcmDoctorAgentService doctorAgentService) {
        this.triageService = triageService;
        this.doctorAgentService = doctorAgentService;
        this.compiledGraph = buildGraph();
    }

    /**
     * 构建并编译状态图
     */
    private CompiledGraph buildGraph() {
        KeyStrategyFactory keyStrategyFactory = KeyStrategy.builder()
                .addStrategy("input", KeyStrategy.REPLACE)
                .addStrategy("threadId", KeyStrategy.REPLACE)
                .addStrategy("route", KeyStrategy.REPLACE)
                .addStrategy("triageReason", KeyStrategy.REPLACE)
                .addStrategy("handler", KeyStrategy.REPLACE)
                .addStrategy("answer", KeyStrategy.REPLACE)
                .build();

        StateGraph graph = new StateGraph(keyStrategyFactory);

        try {
            // 节点 1：分诊（纯规则，快且稳定）
            graph.addNode("triage", AsyncNodeAction.node_async(state -> {
                String input = state.value("input", String.class).orElse("");
                boolean emergency = triageService.isEmergency(input);
                Map<String, Object> output = new HashMap<String, Object>();
                output.put("route", emergency ? ROUTE_EMERGENCY : ROUTE_SPECIALIST);
                output.put("triageReason", emergency
                        ? "命中危险信号关键词：" + triageService.findMatchedKeyword(input)
                        : "未命中危险信号，转专家辨证");
                return output;
            }));

            // 节点 2：急诊转诊（不调用模型，直接返回固定指引）
            graph.addNode("emergency", AsyncNodeAction.node_async(state -> {
                String reason = state.value("triageReason", String.class).orElse("");
                String dangerSigns = TcmDoctorAgentService.readClasspathText("agents/common/danger-signs.md");
                Map<String, Object> output = new HashMap<String, Object>();
                output.put("handler", "emergency_triage");
                output.put("answer", "【急诊提示】" + reason + "。请立即前往线下急诊或拨打 120，"
                        + "不要等待线上问诊结果。\n\n以下为危险信号识别参考：\n" + dangerSigns);
                return output;
            }));

            // 节点 3：张仲景专家 Agent
            graph.addNode("doctor", AsyncNodeAction.node_async(state -> {
                String input = state.value("input", String.class).orElse("");
                String threadId = state.value("threadId", String.class).orElse("default");
                String answer = doctorAgentService.consult(input, threadId);
                Map<String, Object> output = new HashMap<String, Object>();
                output.put("handler", "doctor_zhang");
                output.put("answer", answer);
                return output;
            }));

            // 连线：START -> triage -> 条件分流 -> 对应节点 -> END
            graph.addEdge(StateGraph.START, "triage");
            Map<String, String> routeTargets = new HashMap<String, String>();
            routeTargets.put(ROUTE_EMERGENCY, "emergency");
            routeTargets.put(ROUTE_SPECIALIST, "doctor");
            graph.addConditionalEdges("triage",
                    AsyncEdgeAction.edge_async(state -> state.value("route", String.class).orElse(ROUTE_SPECIALIST)),
                    routeTargets);
            graph.addEdge("emergency", StateGraph.END);
            graph.addEdge("doctor", StateGraph.END);

            CompileConfig compileConfig = CompileConfig.builder()
                    .recursionLimit(10)
                    .build();
            return graph.compile(compileConfig);
        } catch (GraphStateException exception) {
            log.error("构建问诊状态图失败：{}", exception.getMessage());
            throw new IllegalStateException("构建问诊状态图失败：" + exception.getMessage(), exception);
        }
    }

    /**
     * 执行一次完整问诊（分诊 + 专家/急诊分支）
     */
    public ConsultVo consult(String message, String threadId) {
        Map<String, Object> input = new HashMap<String, Object>();
        input.put("input", message);
        input.put("threadId", threadId);

        OverAllState finalState = compiledGraph.invoke(input)
                .orElseThrow(() -> new IllegalStateException("问诊状态图未返回最终状态"));

        ConsultVo vo = new ConsultVo();
        vo.setThreadId(threadId);
        vo.setRoute(finalState.value("route", String.class).orElse(ROUTE_SPECIALIST));
        vo.setHandler(finalState.value("handler", String.class).orElse(""));
        vo.setAnswer(finalState.value("answer", String.class).orElse(""));
        vo.setDisclaimer(TcmDoctorAgentService.DISCLAIMER);
        return vo;
    }

    /**
     * 导出状态图的 Mermaid 文本，便于在文档或 Mermaid 在线编辑器查看
     */
    public String mermaidGraph() {
        return compiledGraph.getGraph(GraphRepresentation.Type.MERMAID).content();
    }
}
