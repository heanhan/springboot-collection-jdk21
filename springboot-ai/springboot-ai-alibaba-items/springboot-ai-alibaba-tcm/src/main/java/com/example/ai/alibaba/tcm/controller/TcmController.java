package com.example.ai.alibaba.tcm.controller;

import com.example.ai.alibaba.tcm.model.dto.ConsultRequest;
import com.example.ai.alibaba.tcm.model.vo.ConsultVo;
import com.example.ai.alibaba.tcm.model.vo.SkillVo;
import com.example.ai.alibaba.tcm.model.vo.ToolInfoVo;
import com.example.ai.alibaba.tcm.service.TcmConsultGraphService;
import com.example.ai.alibaba.tcm.service.TcmDoctorAgentService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 中医多智能体接口
 *
 * <p>1）{@code GET  /tcm/agents}   查看专家 Agent 配置信息
 * <br>2）{@code GET  /tcm/skills}   查看从 classpath:agents 加载的技能
 * <br>3）{@code GET  /tcm/tools}    查看已注册的中医工具
 * <br>4）{@code GET  /tcm/graph}    导出 StateGraph 的 Mermaid 图
 * <br>5）{@code POST /tcm/consult}  发起问诊（自动分诊：危险信号走急诊，否则走张仲景 Agent）</p>
 */
@RestController
@RequestMapping("/tcm")
public class TcmController {

    @Resource
    private TcmDoctorAgentService doctorAgentService;

    @Resource
    private TcmConsultGraphService consultGraphService;

    /**
     * 查看专家 Agent 信息
     */
    @GetMapping("/agents")
    public Map<String, Object> agents() {
        Map<String, Object> info = new LinkedHashMap<String, Object>();
        info.put("name", "doctor_zhang");
        info.put("doctorName", "张仲景");
        info.put("school", "伤寒学派");
        info.put("description", "擅长六经辨证与经方运用，开方前先校验配伍禁忌");
        info.put("skill", "doctor-zhang");
        info.put("disclaimer", TcmDoctorAgentService.DISCLAIMER);
        return info;
    }

    /**
     * 查看 Skills 技能列表
     */
    @GetMapping("/skills")
    public List<SkillVo> skills() {
        return doctorAgentService.listSkills();
    }

    /**
     * 查看工具列表
     */
    @GetMapping("/tools")
    public List<ToolInfoVo> tools() {
        return doctorAgentService.listTools();
    }

    /**
     * 查看编排图（Mermaid）
     */
    @GetMapping("/graph")
    public Map<String, String> graph() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        result.put("mermaid", consultGraphService.mermaidGraph());
        return result;
    }

    /**
     * 发起问诊
     */
    @PostMapping("/consult")
    public ConsultVo consult(@Valid @RequestBody ConsultRequest request) {
        String threadId = null == request.getThreadId() || request.getThreadId().trim().isEmpty()
                ? UUID.randomUUID().toString()
                : request.getThreadId().trim();
        return consultGraphService.consult(request.getMessage(), threadId);
    }
}
