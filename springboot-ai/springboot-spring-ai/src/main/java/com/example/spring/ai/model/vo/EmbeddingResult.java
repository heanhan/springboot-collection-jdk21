package com.example.spring.ai.model.vo;

import java.util.List;

/**
 * 文本向量化结果。vectors 与请求 texts 按相同顺序一一对应。
 */
public class EmbeddingResult
{
    private String model;
    private int count;
    private int dimension;
    private List<float[]> vectors;
    private long durationMillis;

    public String getModel()
    {
        return model;
    }

    public void setModel(String model)
    {
        this.model = model;
    }

    public int getCount()
    {
        return count;
    }

    public void setCount(int count)
    {
        this.count = count;
    }

    public int getDimension()
    {
        return dimension;
    }

    public void setDimension(int dimension)
    {
        this.dimension = dimension;
    }

    public List<float[]> getVectors()
    {
        return vectors;
    }

    public void setVectors(List<float[]> vectors)
    {
        this.vectors = vectors;
    }

    public long getDurationMillis()
    {
        return durationMillis;
    }

    public void setDurationMillis(long durationMillis)
    {
        this.durationMillis = durationMillis;
    }
}
