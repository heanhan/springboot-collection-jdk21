package com.example.ai.alibaba.hello.model.vo;

import java.util.List;

/**
 * 结构化输出示例的模型返回对象
 *
 * <p>{@code chatClient.prompt().call().entity(StructuredAnswerVo.class)} 会借助
 * BeanOutputConverter 自动生成 JSON Schema，并在拿到模型文本后反序列化为本对象。</p>
 */
public class StructuredAnswerVo {

    /**
     * 标题
     */
    private String title;

    /**
     * 一句话摘要
     */
    private String summary;

    /**
     * 关键要点
     */
    private List<String> keyPoints;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public List<String> getKeyPoints() {
        return keyPoints;
    }

    public void setKeyPoints(List<String> keyPoints) {
        this.keyPoints = keyPoints;
    }
}
