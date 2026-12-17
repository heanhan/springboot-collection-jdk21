package com.example.ai.alibaba.tcm.service;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 中医辅助工具集（教学示例，数据为内存模拟）
 *
 * <p>方法上的 {@link Tool} 注解让 Agent 能按描述自主调用；
 * ReactAgent 通过 {@code ToolCallbacks.from(tcmTools)} 一次性注册本类全部工具。
 * 对应 SKILL.md 中声明的 knowledge_mcp / find_similar_cases / read_reference /
 * prescription_assist / herb_interaction_check 能力，这里以本地模拟实现。</p>
 */
@Component
public class TcmTools {

    /**
     * 十八反、十九畏常见配伍禁忌（药对 -> 风险说明）
     */
    private final Map<String, String> incompatiblePairs = new HashMap<String, String>();

    /**
     * 常见证型 -> 代表经方
     */
    private final Map<String, String> syndromeFormula = new HashMap<String, String>();

    /**
     * 参考资料库（模拟知识库）
     */
    private final Map<String, String> references = new HashMap<String, String>();

    public TcmTools() {
        incompatiblePairs.put("附子+半夏", "乌头类与半夏相反（十八反），同用可能增强毒性，禁止配伍");
        incompatiblePairs.put("附子+瓜蒌", "乌头类与瓜蒌相反（十八反），禁止配伍");
        incompatiblePairs.put("附子+贝母", "乌头类与贝母相反（十八反），禁止配伍");
        incompatiblePairs.put("附子+白蔹", "乌头类与白蔹相反（十八反），禁止配伍");
        incompatiblePairs.put("附子+白及", "乌头类与白及相反（十八反），禁止配伍");
        incompatiblePairs.put("甘草+甘遂", "甘草与甘遂相反（十八反），禁止配伍");
        incompatiblePairs.put("甘草+大戟", "甘草与大戟相反（十八反），禁止配伍");
        incompatiblePairs.put("甘草+海藻", "甘草与海藻相反（十八反），禁止配伍");
        incompatiblePairs.put("甘草+芫花", "甘草与芫花相反（十八反），禁止配伍");
        incompatiblePairs.put("丁香+郁金", "丁香与郁金相畏（十九畏），不宜同用");
        incompatiblePairs.put("人参+五灵脂", "人参畏五灵脂（十九畏），不宜同用");
        incompatiblePairs.put("肉桂+赤石脂", "肉桂畏赤石脂（十九畏），不宜同用");

        syndromeFormula.put("太阳中风", "桂枝汤（桂枝、芍药、生姜、大枣、甘草），调和营卫，解肌发表");
        syndromeFormula.put("太阳伤寒", "麻黄汤（麻黄、桂枝、杏仁、甘草），发汗解表，宣肺平喘");
        syndromeFormula.put("太阳蓄水", "五苓散（猪苓、泽泻、白术、茯苓、桂枝），利水渗湿，温阳化气");
        syndromeFormula.put("少阳病", "小柴胡汤（柴胡、黄芩、人参、半夏、甘草、生姜、大枣），和解少阳");
        syndromeFormula.put("阳明气分", "白虎汤（石膏、知母、甘草、粳米），清热生津");
        syndromeFormula.put("阳明腑实", "承气汤类（大黄、厚朴、枳实、芒硝），峻下热结，中病即止");
        syndromeFormula.put("太阴病", "理中汤（人参、干姜、白术、甘草），温中祛寒，补气健脾");
        syndromeFormula.put("少阴寒化", "四逆汤（附子、干姜、甘草），回阳救逆；附子需先煎");
        syndromeFormula.put("少阴热化", "黄连阿胶汤（黄连、黄芩、芍药、阿胶、鸡子黄），滋阴降火");
        syndromeFormula.put("厥阴病", "乌梅丸（乌梅、细辛、干姜、黄连、当归、附子等），寒热并用");
        syndromeFormula.put("太阳蓄血", "桃核承气汤（桃仁、大黄、桂枝、甘草、芒硝），逐瘀泻热");

        references.put("contraindications",
                "用药安全底线：附子常规 3-10g，超过 15g 需先煎 60 分钟；细辛不超过 3g；"
                        + "麻黄 3-9g，高血压、心脏病患者慎用；大黄中病即止，不宜久服。"
                        + "妊娠、儿童、年老体弱者需在医师指导下用药。");
        references.put("diagnostic-criteria",
                "六经辨证提纲：太阳之为病，脉浮，头项强痛而恶寒；阳明之为病，胃家实是也；"
                        + "少阳之为病，口苦、咽干、目眩也；太阴之为病，腹满而吐，食不下，自利益甚；"
                        + "少阴之为病，脉微细，但欲寐也；厥阴之为病，消渴，气上撞心，心中疼热。");
        references.put("formula-library",
                "经方库示例：桂枝汤、麻黄汤、小柴胡汤、白虎汤、承气汤类、理中汤、四逆汤、"
                        + "黄连阿胶汤、乌梅丸、五苓散、桃核承气汤。使用前必须核对禁忌与剂量。");
        references.put("case-studies-cold",
                "相似医案示例：患者恶风发热、汗出、脉浮缓，辨证为太阳中风，予桂枝汤加减，"
                        + "服后啜热稀粥、温覆微汗出而解。");
    }

    /**
     * 配伍禁忌与用药安全校验
     */
    @Tool(name = "herb_interaction_check", description = "校验中药处方中是否存在十八反、十九畏等配伍禁忌，开方前必须调用")
    public String herbInteractionCheck(
            @ToolParam(description = "处方中的药材名称列表，例如 [附子, 半夏]") List<String> herbs) {
        if (null == herbs || herbs.isEmpty()) {
            return "未提供药材列表，无法校验配伍禁忌";
        }
        List<String> warnings = new ArrayList<String>();
        for (Map.Entry<String, String> entry : incompatiblePairs.entrySet()) {
            String[] pair = entry.getKey().split("\\+");
            if (herbs.contains(pair[0]) && herbs.contains(pair[1])) {
                warnings.add(entry.getKey() + "：" + entry.getValue());
            }
        }
        if (warnings.isEmpty()) {
            return "已校验药材 " + herbs + "，未发现常见十八反、十九畏配伍禁忌；仍需注意剂量与特殊煎法";
        }
        return "发现配伍风险：" + String.join("；", warnings);
    }

    /**
     * 根据证型给出经方建议
     */
    @Tool(name = "prescription_assist", description = "根据六经辨证证型给出经方组成与功效参考，仅作辅助建议")
    public String prescriptionAssist(
            @ToolParam(description = "六经辨证证型，例如 太阳中风、少阳病、少阴寒化") String syndrome) {
        if (null == syndrome || syndrome.trim().isEmpty()) {
            return "未提供证型，无法给出方剂建议";
        }
        String formula = syndromeFormula.get(syndrome.trim());
        if (null == formula) {
            return "未在经方库中找到证型「" + syndrome + "」的对应方剂，可用证型："
                    + String.join("、", syndromeFormula.keySet());
        }
        return "证型「" + syndrome + "」参考方剂：" + formula + "。请结合患者具体情况加减，并先做配伍禁忌校验。";
    }

    /**
     * 检索相似医案
     */
    @Tool(name = "find_similar_cases", description = "根据症状关键词检索相似中医医案")
    public String findSimilarCases(
            @ToolParam(description = "症状或病名关键词，例如 发热、恶风、汗出") String keyword) {
        String normalized = null == keyword ? "" : keyword.trim();
        if (normalized.isEmpty()) {
            return "未提供关键词，无法检索医案";
        }
        if (normalized.contains("发热") || normalized.contains("恶风") || normalized.contains("汗出")) {
            return "医案 1：恶风发热、汗出、脉浮缓，辨为太阳中风，予桂枝汤调和营卫，覆取微汗而愈。";
        }
        if (normalized.contains("口苦") || normalized.contains("寒热往来")) {
            return "医案 2：往来寒热、口苦咽干、胸胁苦满，辨为少阳病，予小柴胡汤和解少阳。";
        }
        return "未检索到与「" + normalized + "」高度相似的医案，建议补充主症、舌象与脉象";
    }

    /**
     * 读取参考资料
     */
    @Tool(name = "read_reference", description = "读取中医参考资料，可选名称：diagnostic-criteria、formula-library、case-studies-cold、contraindications")
    public String readReference(
            @ToolParam(description = "资料名称，例如 contraindications") String name) {
        if (null == name || name.trim().isEmpty()) {
            return "未提供资料名称，可用资料：" + String.join("、", references.keySet());
        }
        String content = references.get(name.trim());
        return null == content
                ? "未找到资料「" + name + "」，可用资料：" + String.join("、", references.keySet())
                : content;
    }

}
