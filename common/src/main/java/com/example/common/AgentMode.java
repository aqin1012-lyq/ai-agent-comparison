package com.example.common;

/**
 * Agent 模式枚举 - 对比两个框架支持的模式
 *
 * ┌─────────────────────────────────────────────────────────────────────────┐
 * │                     Agent 模式对比总览                                    │
 * ├──────────────────┬──────────────────────┬───────────────────────────────┤
 * │   模式           │   Spring AI           │   Spring AI Alibaba           │
 * ├──────────────────┼──────────────────────┼───────────────────────────────┤
 * │ 基础对话         │ ChatClient            │ ChatClient (兼容)              │
 * │ Function Calling │ @Tool / ToolCallback  │ @Tool / ToolCallbackProvider  │
 * │ ReAct Agent      │ 手动实现循环          │ ReactAgent (内置)              │
 * │ Memory           │ InMemoryChatMemory    │ 自动上下文工程 (1.1+)          │
 * │ RAG              │ QuestionAnswerAdvisor │ 兼容 + 扩展                   │
 * │ 工作流/Graph     │ 无原生支持            │ StateGraph (DAG图)             │
 * │ 多智能体         │ 无原生支持            │ Multi-Agent 框架               │
 * │ 流式输出         │ Flux<ChatResponse>    │ Flux<ChatResponse> (兼容)      │
 * └──────────────────┴──────────────────────┴───────────────────────────────┘
 */
public enum AgentMode {
    BASIC_CHAT("基础对话"),
    FUNCTION_CALLING("Function Calling / 工具调用"),
    REACT_AGENT("ReAct Agent (Reason + Act)"),
    MEMORY("对话记忆"),
    RAG("检索增强生成 (RAG)"),
    GRAPH_WORKFLOW("图工作流 (DAG)"),
    MULTI_AGENT("多智能体协作"),
    STREAMING("流式输出");

    private final String description;

    AgentMode(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
