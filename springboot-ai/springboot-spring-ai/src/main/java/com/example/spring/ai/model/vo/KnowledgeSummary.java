package com.example.spring.ai.model.vo;

import java.util.List;

/**
 * 结构化输出探测使用的目标类型，字段名会参与 JSON Schema 生成。
 */
public class KnowledgeSummary
{
    private String title;
    private List<String> keyPoints;
    private String conclusion;

    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public List<String> getKeyPoints()
    {
        return keyPoints;
    }

    public void setKeyPoints(List<String> keyPoints)
    {
        this.keyPoints = keyPoints;
    }

    public String getConclusion()
    {
        return conclusion;
    }

    public void setConclusion(String conclusion)
    {
        this.conclusion = conclusion;
    }
}
