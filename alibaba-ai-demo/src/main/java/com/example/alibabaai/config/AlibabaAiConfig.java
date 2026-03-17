package com.example.alibabaai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI Alibaba 核心配置
 *
 * <h2>架构说明</h2>
 * Spring AI Alibaba 完全兼容 Spring AI 的核心接口：
 * <pre>
 * Spring AI 接口           Spring AI Alibaba 实现
 * ─────────────────────────────────────────────────────
 * ChatModel           ←→  DashScopeChatModel
 * EmbeddingModel      ←→  DashScopeEmbeddingModel
 * ImageModel          ←→  DashScopeImageModel
 * ChatClient          ←→  完全兼容，直接使用 Spring AI 的实现
 * VectorStore         ←→  兼容所有 Spring AI VectorStore 实现
 * </pre>
 *
 * <h2>Spring AI Alibaba 额外提供</h2>
 * <pre>
 * ReactAgent          → 显式 ReAct 推理循环（Spring AI 无对应实现）
 * StateGraph          → DAG 工作流引擎（Spring AI 无对应实现）
 * AgentScope          → 多智能体框架（Spring AI 无对应实现）
 * DashScope 特有能力   → 文生图、语音识别、多模态等
 * </pre>
 */
@Configuration
public class AlibabaAiConfig {

    /**
     * ChatClient Bean
     * DashScopeChatModel 由 spring-ai-alibaba-starter-dashscope 自动注入，
     * 这里直接复用 Spring AI 标准的 ChatClient.builder() 即可。
     */
    @Bean
    public ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .defaultSystem("你是一个专业的 Java 智能助手，熟悉 Spring AI 和 Spring AI Alibaba。")
                .build();
    }
}
