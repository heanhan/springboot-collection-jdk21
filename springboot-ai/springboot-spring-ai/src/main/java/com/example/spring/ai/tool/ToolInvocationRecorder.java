package com.example.spring.ai.tool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一次工具探测请求的独立调用记录器，避免多个并发请求共享状态。
 */
public class ToolInvocationRecorder
{
    private final List<String> topics = Collections.synchronizedList(new ArrayList<String>());

    public void record(String topic)
    {
        topics.add(topic);
    }

    public List<String> getTopics()
    {
        return topics;
    }
}
