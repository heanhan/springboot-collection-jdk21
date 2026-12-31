package com.example.agentscope.harness.model;

import java.util.List;

/**
 * 某个会话当前的权限视图：模式 + 全部规则
 */
public class PermissionRulesVo {

    private String mode;

    private List<RuleView> rules;

    public PermissionRulesVo() {
    }

    public PermissionRulesVo(String mode, List<RuleView> rules) {
        this.mode = mode;
        this.rules = rules;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public List<RuleView> getRules() {
        return rules;
    }

    public void setRules(List<RuleView> rules) {
        this.rules = rules;
    }

    /**
     * 单条权限规则的可读视图。
     * ruleContent 为 null 表示工具级规则（匹配该工具所有调用）。
     */
    public static class RuleView {

        private String toolName;

        private String ruleContent;

        private String behavior;

        private String source;

        public RuleView() {
        }

        public RuleView(String toolName, String ruleContent, String behavior, String source) {
            this.toolName = toolName;
            this.ruleContent = ruleContent;
            this.behavior = behavior;
            this.source = source;
        }

        public String getToolName() {
            return toolName;
        }

        public void setToolName(String toolName) {
            this.toolName = toolName;
        }

        public String getRuleContent() {
            return ruleContent;
        }

        public void setRuleContent(String ruleContent) {
            this.ruleContent = ruleContent;
        }

        public String getBehavior() {
            return behavior;
        }

        public void setBehavior(String behavior) {
            this.behavior = behavior;
        }

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }
    }
}