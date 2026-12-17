package com.example.ai.alibaba.tcm.model.vo;

/**
 * 问诊出参
 */
public class ConsultVo {

    /**
     * 会话线程 ID
     */
    private String threadId;

    /**
     * 路由结果：emergency（急诊转诊）或 specialist（张仲景专家问诊）
     */
    private String route;

    /**
     * 处理该请求的节点 / Agent 名称
     */
    private String handler;

    /**
     * 回答内容
     */
    private String answer;

    /**
     * 医疗免责声明
     */
    private String disclaimer;

    public String getThreadId() {
        return threadId;
    }

    public void setThreadId(String threadId) {
        this.threadId = threadId;
    }

    public String getRoute() {
        return route;
    }

    public void setRoute(String route) {
        this.route = route;
    }

    public String getHandler() {
        return handler;
    }

    public void setHandler(String handler) {
        this.handler = handler;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }
}
