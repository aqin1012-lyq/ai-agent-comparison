package com.example.springai.memory;

import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.stereotype.Component;

/**
 * 【Spring AI】04. 对话记忆（ChatMemory）演示
 *
 * <h2>底层原理（Spring AI 1.1.x 版本）</h2>
 * <pre>
 * Spring AI 1.1.x 将 Memory 拆分为两层：
 *
 * 存储层 ChatMemoryRepository（负责读写）：
 *   - InMemoryChatMemoryRepository  → 内存，重启丢失
 *   - JdbcChatMemoryRepository      → 数据库持久化（引入 spring-ai-model-chat-memory-repository-jdbc）
 *   - MongoDbChatMemoryRepository   → MongoDB
 *
 * 管理层 ChatMemory（负责滑动窗口/摘要）：
 *   - MessageWindowChatMemory → 保留最近 N 条消息（maxMessages 参数）
 *
 * Advisor 机制（请求拦截注入历史）：
 *   请求前：MessageChatMemoryAdvisor 从 ChatMemory 取历史消息注入 Prompt
 *   响应后：将本轮 User + Assistant 消息存回 ChatMemory
 *
 * ┌──────────────────────────────────────────────────────┐
 * │  Prompt = [最近N条历史消息] + [当前 UserMessage]       │
 * │           ↑                                          │
 * │     MessageChatMemoryAdvisor 在请求前自动注入          │
 * └──────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>与 Spring AI Alibaba 的对比</h2>
 * Spring AI Alibaba 1.1 引入了"自动上下文工程"，ReactAgent 内置记忆管理，
 * 支持长对话的摘要压缩（超过 N 条后自动将旧消息压缩为摘要）。
 */
@Component
public class ChatMemoryDemo {

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;

    public ChatMemoryDemo(ChatClient chatClient, ChatMemory chatMemory) {
        this.chatClient = chatClient;
        this.chatMemory = chatMemory;
    }

    /**
     * 演示多轮对话记忆
     * conversationId 是会话唯一标识，相同 ID 共享同一段历史。
     */
    public void demoMultiTurnMemory() {
        PrintUtils.printSection("Spring AI - 对话记忆（MessageWindowChatMemory + Advisor）");

        String conversationId = "demo-session-001";

        // 创建带 Memory Advisor 的 ChatClient
        // conversationId 指定会话 ID，maxMessages 限制窗口大小
        var memoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory)
                .conversationId(conversationId)
                .build();

        // 第1轮：自我介绍
        PrintUtils.printStep(1, "用户自我介绍");
        String r1 = chatClient.prompt()
                .user("你好，我叫小明，我是一名 Java 工程师，正在学习 Spring AI")
                .advisors(memoryAdvisor)
                .call().content();
        PrintUtils.printResult("回复", r1);

        // 第2轮：测试记忆
        PrintUtils.printStep(2, "测试记忆：问名字");
        String r2 = chatClient.prompt()
                .user("你还记得我叫什么名字吗？")
                .advisors(memoryAdvisor)
                .call().content();
        PrintUtils.printResult("回复（应提到小明）", r2);

        // 第3轮：测试职业记忆
        PrintUtils.printStep(3, "测试记忆：问职业");
        String r3 = chatClient.prompt()
                .user("我目前在学习什么技术？")
                .advisors(memoryAdvisor)
                .call().content();
        PrintUtils.printResult("回复（应提到 Spring AI）", r3);

        // 查看存储状态
        PrintUtils.printStep(4, "查看 Memory 存储状态");
        var messages = chatMemory.get(conversationId);
        System.out.printf("  >> 已存储消息数: %d 条%n", messages.size());
        messages.forEach(msg ->
                System.out.printf("  >> [%s]: %s...%n",
                        msg.getMessageType(),
                        msg.getText().substring(0, Math.min(50, msg.getText().length()))));
    }

    /**
     * 演示多会话隔离
     */
    public void demoSessionIsolation() {
        PrintUtils.printSection("Spring AI - 多会话隔离演示");

        ChatMemory isolatedMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(10)
                .build();

        String sessionA = "session-A";
        String sessionB = "session-B";

        // 会话 A 录入信息
        chatClient.prompt()
                .user("我是Alice，我喜欢猫")
                .advisors(MessageChatMemoryAdvisor.builder(isolatedMemory).conversationId(sessionA).build())
                .call().content();

        // 会话 B 录入信息
        chatClient.prompt()
                .user("我是Bob，我喜欢狗")
                .advisors(MessageChatMemoryAdvisor.builder(isolatedMemory).conversationId(sessionB).build())
                .call().content();

        // 会话 A 测试隔离
        PrintUtils.printStep(1, "会话A：我喜欢什么宠物？（应回答猫）");
        String rA = chatClient.prompt()
                .user("我喜欢什么宠物？")
                .advisors(MessageChatMemoryAdvisor.builder(isolatedMemory).conversationId(sessionA).build())
                .call().content();
        PrintUtils.printResult("会话A回复", rA);

        // 会话 B 测试隔离
        PrintUtils.printStep(2, "会话B：我喜欢什么宠物？（应回答狗）");
        String rB = chatClient.prompt()
                .user("我喜欢什么宠物？")
                .advisors(MessageChatMemoryAdvisor.builder(isolatedMemory).conversationId(sessionB).build())
                .call().content();
        PrintUtils.printResult("会话B回复", rB);
    }
}
