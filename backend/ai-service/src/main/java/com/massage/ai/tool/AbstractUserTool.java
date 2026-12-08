package com.massage.ai.tool;

import org.springframework.ai.chat.model.ToolContext;

/**
 * 需要"登录门卫"的个人数据工具基类（去重样板）：
 * 统一从工具上下文提取当前登录用户；游客（userId 缺失或非 Number，即 GUEST 哨兵）返回登录引导。
 * <p>订单/优惠券等个人数据查询工具继承本类；公开数据工具（技师/服务项目/知识库）不继承。</p>
 * 归属校验原则：数据在工具手里，登录门在数据入口把关（身份体系下放到工具层的实现载体）。
 */
public abstract class AbstractUserTool {

    /**
     * 登录门卫：游客返回登录引导文案（由 LLM 组织成自然语言引导登录），登录用户返回 null（调用方继续）。
     *
     * @param guide 子类针对自身数据域的引导文案（如"查询订单需要登录后才能使用"）
     */
    protected String requireLogin(ToolContext toolContext, String guide) {
        Object value = toolContext.getContext().get("userId");
        if (!(value instanceof Number)) {
            return guide;
        }
        return null;
    }

    /** 登录用户的 userId（仅登录门卫通过后调用） */
    protected Long currentUserId(ToolContext toolContext) {
        return ((Number) toolContext.getContext().get("userId")).longValue();
    }
}
