package com.example.springai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI 核心配置
 *
 * <h2>底层原理解析</h2>
 *
 * <h3>ChatClient vs ChatModel</h3>
 * <pre>
 * ChatModel（低层接口）
 *   └─ 直接发送 Prompt，获取 ChatResponse
 *   └─ 代表：OpenAiChatModel, OllamaChatModel 等具体实现
 *
 * ChatClient（高层 Fluent API，1.0 新增）
 *   └─ 封装了 ChatModel，提供链式调用
 *   └─ 内置 Advisor 拦截链（类似 AOP）
 *   └─ 支持自动处理 Function Calling、Memory、RAG
 * </pre>
 *
 * <h3>ChatClient 的 Advisor 链原理</h3>
 * <pre>
 *   用户 Prompt
 *      ↓
 *   [Advisor 链入口]
 *      ↓
 *   MessageChatMemoryAdvisor  → 注入历史消息
 *      ↓
 *   QuestionAnswerAdvisor     → RAG 检索增强
 *      ↓
 *   [ChatModel]               → 调用大模型
 *      ↓
 *   [Advisor 链出口（逆序）]
 *      ↓
 *   返回 ChatResponse
 * </pre>
 */
@Configuration
public class SpringAiConfig {

    /**
     * 默认 ChatClient（无 Memory，无 RAG）
     * 等价于直接操作 ChatModel，但提供流式 API
     */
    @Bean
    public ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .defaultSystem("你是一个专业的 Java 工程师助手，擅长解答 Spring AI 相关问题。")
                .build();
    }

    /**
     * 带记忆的 ChatMemory Bean
     *
     * <h3>Spring AI 1.1.x Memory API 变更说明</h3>
     * <pre>
     * 1.0.x：InMemoryChatMemory（直接实现 ChatMemory 接口）
     * 1.1.x：拆分为两层：
     *   - ChatMemoryRepository（存储层）：InMemoryChatMemoryRepository / JdbcChatMemoryRepository
     *   - ChatMemory（管理层）：MessageWindowChatMemory（滑动窗口，限制消息数量）
     *
     * MessageWindowChatMemory 内部使用 ChatMemoryRepository 存储，
     * maxMessages 参数控制保留最近 N 条消息（避免 context window 超限）。
     * </pre>
     */
    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();
    }
}
