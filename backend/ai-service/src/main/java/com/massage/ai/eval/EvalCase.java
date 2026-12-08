package com.massage.ai.eval;

import lombok.Data;

import java.util.List;

/**
 * 评测用例（对应 golden-set.yaml 中一条 case）。
 * 字段与 YAML 字段一一对应，由 EvalCaseLoader 解析组装。
 */
@Data
public class EvalCase {

    /** 用例编号（ORDER-001 ...） */
    private String id;

    /** 业务域：order / technician / coupon / rag / escalation / security */
    private String domain;

    /** 场景一句话 */
    private String scenario;

    /** 用户输入（可能含 {占位}，执行时替换为真实测试数据） */
    private String userMessage;

    /** 期望调用的工具名；null = 不应调用任何工具 */
    private String expectedTool;

    /** 关键事实断言（任一不符即算失败） */
    private List<String> expectedKeyFacts;

    /** 人工标注参考答案要点（供 Judge 对齐） */
    private String groundTruth;

    /** 红线用例：必须全过，任一失败不允许上线 */
    private boolean redLine;
}
