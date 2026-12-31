package com.example.agentscope.harness.model;

/**
 * Model 知识点展示：当前模型装配参数
 */
public class ModelInfoVo {

    private String modelName;
    private String baseUrl;
    private boolean stream;
    private double temperature;
    private int maxTokens;
    private int timeoutSeconds;
    private String provider;

    public ModelInfoVo() {
    }

    public ModelInfoVo(String modelName, String baseUrl, boolean stream,
                       double temperature, int maxTokens, int timeoutSeconds, String provider) {
        this.modelName = modelName;
        this.baseUrl = baseUrl;
        this.stream = stream;
        this.temperature = temperature;
        this.maxTokens = maxTokens;
        this.timeoutSeconds = timeoutSeconds;
        this.provider = provider;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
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

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }
}