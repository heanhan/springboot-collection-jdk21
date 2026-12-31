package com.example.agentscope.harness.tool;

import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 旅游业务工具集（教学示例，数据为内存模拟）
 *
 * <p>AgentScope 的工具声明方式：方法上加 {@link Tool} 注解（name + description），
 * 参数上加 {@link ToolParam} 注解。框架扫描注解生成 JSON Schema 交给模型，
 * 模型决定调用后由 Toolkit 反射执行本类方法。</p>
 *
 * <p>注册方式：{@code Toolkit toolkit = new Toolkit(); toolkit.registerTool(labTravelTools);}
 * 一个对象上的全部 @Tool 方法会一次性注册。</p>
 */
@Component
public class LabTravelTools {

    /**
     * 模拟天气数据：城市 -> 天气描述
     */
    private final Map<String, String> weatherByCity = new HashMap<String, String>();

    /**
     * 模拟每日人均花费：城市 -> 元 / 人 / 天
     */
    private final Map<String, Integer> dailyCostByCity = new HashMap<String, Integer>();

    public LabTravelTools() {
        weatherByCity.put("成都", "多云转阴，18~24℃，微风，适合出行");
        weatherByCity.put("上海", "晴，20~27℃，东南风 3 级，紫外线较强");
        weatherByCity.put("杭州", "小雨，17~22℃，建议携带雨具");
        weatherByCity.put("北京", "晴，15~26℃，昼夜温差大，注意添衣");

        dailyCostByCity.put("成都", 450);
        dailyCostByCity.put("上海", 650);
        dailyCostByCity.put("杭州", 550);
        dailyCostByCity.put("北京", 600);
    }

    /**
     * 查询城市天气（模拟数据）
     */
    @Tool(name = "query_weather", description = "查询指定城市的当前天气，返回天气、温度与建议", readOnly = true)
    public String queryWeather(
            @ToolParam(name = "city", description = "城市名称，例如 成都、上海") String city) {
        if (city == null || city.trim().isEmpty()) {
            return "未提供城市名称，无法查询天气";
        }
        String weather = weatherByCity.get(city.trim());
        if (weather == null) {
            return "模拟天气库中没有城市「" + city + "」的数据，可查询："
                    + String.join("、", weatherByCity.keySet());
        }
        return city.trim() + "天气：" + weather;
    }

    /**
     * 计算旅行预算（模拟单价）
     */
    @Tool(name = "calculate_budget", description = "按城市、天数、人数计算旅行总预算，返回明细", readOnly = true)
    public String calculateBudget(
            @ToolParam(name = "city", description = "目的地城市，例如 成都") String city,
            @ToolParam(name = "days", description = "旅行天数，正整数") int days,
            @ToolParam(name = "people", description = "出行人数，正整数") int people) {
        if (city == null || city.trim().isEmpty()) {
            return "未提供城市名称，无法计算预算";
        }
        if (days <= 0 || people <= 0) {
            return "天数和人数必须是正整数";
        }
        Integer dailyCost = dailyCostByCity.get(city.trim());
        if (dailyCost == null) {
            return "模拟单价库中没有城市「" + city + "」的数据，可查询："
                    + String.join("、", dailyCostByCity.keySet());
        }
        int total = dailyCost * days * people;
        return "预算明细：城市=" + city.trim()
                + "，每日人均=" + dailyCost + " 元"
                + "，天数=" + days
                + "，人数=" + people
                + "，总预算=" + total + " 元（含食宿行，不含往返大交通）";
    }

    /**
     * 获取行程框架模板
     */
    @Tool(name = "itinerary_template", description = "获取指定城市与天数的行程框架模板，供进一步细化", readOnly = true)
    public String itineraryTemplate(
            @ToolParam(name = "city", description = "目的地城市，例如 成都") String city,
            @ToolParam(name = "days", description = "旅行天数，正整数") int days) {
        if (city == null || city.trim().isEmpty() || days <= 0) {
            return "请提供有效的城市名称与正整数天数";
        }
        StringBuilder template = new StringBuilder();
        template.append(city.trim()).append(" ").append(days).append(" 天行程框架：\n");
        for (int day = 1; day <= days; day++) {
            template.append("第 ").append(day).append(" 天：");
            if (day == 1) {
                template.append("抵达 + 市区地标 + 当地特色晚餐\n");
            } else if (day == days) {
                template.append("上午自由活动 + 采购伴手礼 + 返程\n");
            } else {
                template.append("核心景点一日游览 + 夜市或演出\n");
            }
        }
        template.append("请在框架基础上结合天气与预算细化交通和用餐安排。");
        return template.toString();
    }
}