package com.example.ai.alibaba.tcm.service;

import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 急诊分诊服务（规则版）
 *
 * <p>教学示例用关键词规则做确定性分诊，保证演示结果稳定；
 * 生产环境可把同样的判断交给 LLM 或独立分诊 Agent，但必须保留人工兜底。</p>
 */
@Service
public class TcmTriageService {

    /**
     * 危险信号关键词，命中任意一个即走急诊转诊分支
     */
    private static final List<String> DANGER_KEYWORDS = Arrays.asList(
            "胸痛", "呼吸困难", "意识不清", "昏迷", "抽搐", "大出血",
            "呕血", "咯血", "便血", "高热不退", "剧烈头痛", "自杀");

    /**
     * 判断主诉是否命中危险信号
     */
    public boolean isEmergency(String message) {
        if (null == message) {
            return false;
        }
        for (String keyword : DANGER_KEYWORDS) {
            if (message.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 返回命中的危险信号关键词，便于在结果中说明分诊依据
     */
    public String findMatchedKeyword(String message) {
        if (null == message) {
            return "";
        }
        for (String keyword : DANGER_KEYWORDS) {
            if (message.contains(keyword)) {
                return keyword;
            }
        }
        return "";
    }
}
