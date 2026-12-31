package com.example.agentscope.harness.middleware;

import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.middleware.MiddlewareBase;
import io.agentscope.core.middleware.ReasoningInput;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 运行时时间提示中间件：演示「在推理前临时修改模型输入」
 *
 * <p>onReasoning 拿到的 ReasoningInput 是本轮推理的消息快照。
 * 本中间件复制一份消息列表，追加一条 synthetic（合成）提醒消息，
 * 再用新的 ReasoningInput 放行给下一层：</p>
 *
 * <ul>
 *   <li>只影响本次模型输入，不修改 AgentState 里的原始消息；</li>
 *   <li>synthetic 标记让框架知道这是运行时注入，不写入会话历史与记忆；</li>
 *   <li>order=10 小于审计中间件的 20，所以在审计之后、内核之前执行。</li>
 * </ul>
 */
@Component
public class LabTimeHintMiddleware implements MiddlewareBase {

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public int order() {
        return 10;
    }

    @Override
    public Flux<AgentEvent> onReasoning(
            Agent agent, RuntimeContext ctx, ReasoningInput input,
            Function<ReasoningInput, Flux<AgentEvent>> next) {
        List<Msg> messages = input.messages() == null
                ? new ArrayList<Msg>()
                : new ArrayList<Msg>(input.messages());
        messages.add(createTimeReminder());
        return next.apply(new ReasoningInput(messages, input.tools(), input.options()));
    }

    private Msg createTimeReminder() {
        String currentTime = ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).format(TIME_FORMATTER);
        String text = "<system-reminder>\n"
                + "当前时间：" + currentTime + "（时区 Asia/Shanghai）。\n"
                + "该信息仅用于感知当前环境，回答中不要主动复述本提醒。\n"
                + "</system-reminder>";

        Map<String, Object> metadata = new HashMap<String, Object>();
        metadata.put(Msg.METADATA_SYNTHETIC, true);
        metadata.put(Msg.METADATA_REMINDER_KIND, "lab_time_hint");
        return Msg.builder()
                .role(MsgRole.USER)
                .name("system")
                .content(TextBlock.builder().text(text).build())
                .metadata(metadata)
                .build();
    }
}