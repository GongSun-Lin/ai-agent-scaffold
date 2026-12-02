package com.csl.domain.agent.model.valobj.enums;

/**
 * RAG 检索模式。
 *
 * <p>第一版只提供 {@link #NONE}、{@link #TOOL}、{@link #ALWAYS} 三种模式；
 * hybrid（预检索 + 受控补充检索）在第二版加入。</p>
 *
 * @Author 陈世流
 */
public enum RagMode {
    /**
     * 不启用 RAG
     */
    NONE,
    /**
     * 工具模式：注册检索工具，由模型自行决定是否调用
     */
    TOOL,
    /**
     * 预检索模式：每轮用户提问前自动检索，并临时注入系统提示词
     */
    ALWAYS,
}
