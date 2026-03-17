package com.example.springai.chat;

import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 【Spring AI】01. 基础对话演示
 *
 * <h2>核心概念</h2>
 * Spring AI 提供两层对话 API：
 * <pre>
 * ┌─────────────────────────────────────────────────────┐
 * │  高层：ChatClient（Fluent Builder API，推荐使用）     │
 * │    - ChatClient.builder(chatModel).build()          │
 * │    - 支持链式调用：.prompt().user().call()            │
 * │    - 内置 Advisor 拦截链（Memory/RAG/Logging）       │
 * ├─────────────────────────────────────────────────────┤
 * │  低层：ChatModel（直接调用，灵活但繁琐）               │
 * │    - chatModel.call(new Prompt(...))                │
 * │    - 直接拼装 Message 列表                           │
 * └─────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>Message 类型</h2>
 * <ul>
 *   <li>{@link SystemMessage}   - 系统指令，定义模型角色/行为</li>
 *   <li>{@link UserMessage}     - 用户输入</li>
 *   <li>{@link AssistantMessage}- 模型历史回复（用于多轮对话上下文）</li>
 *   <li>ToolResponseMessage    - 工具调用结果（Function Calling 用）</li>
 * </ul>
 */
@Component
public class BasicChatDemo {

    private final ChatClient chatClient;
    private final ChatModel chatModel;

    public BasicChatDemo(ChatClient chatClient, ChatModel chatModel) {
        this.chatClient = chatClient;
        this.chatModel = chatModel;
    }

    /**
     * 方式一：使用高层 ChatClient（推荐）
     * 底层原理：ChatClient 将 user/system 字符串封装为 Message 列表，
     * 通过内部 ChatModel 发起请求，Advisor 链在发送前后执行拦截逻辑。
     */
    public void demoChatClient() {
        PrintUtils.printSection("Spring AI - ChatClient 高层 API");

        // 单次问答，最简写法
        String response = chatClient.prompt()
                .user("用一句话解释什么是 Spring AI")
                .call()
                .content();
        PrintUtils.printResult("单次问答", response);

        // 带 system 指令的问答
        String technicalResponse = chatClient.prompt()
                .system("你是一位资深 Java 架构师，回答要简洁专业，不超过 50 字")
                .user("Spring AI 的 ChatClient 和 ChatModel 有什么区别？")
                .call()
                .content();
        PrintUtils.printResult("带 System 指令", technicalResponse);
    }

    /**
     * 方式二：使用低层 ChatModel（了解底层原理）
     * 适合需要完全控制消息列表的场景。
     * ChatModel.call(Prompt) 返回 ChatResponse，包含：
     *   - getResult().getOutput() → AssistantMessage
     *   - getMetadata().getUsage() → Token 用量统计
     */
    public void demoChatModel() {
        PrintUtils.printSection("Spring AI - ChatModel 低层 API");

        var prompt = new Prompt(List.of(
                new SystemMessage("你是 Spring AI 专家"),
                new UserMessage("什么是 Prompt 对象？")
        ));

        var response = chatModel.call(prompt);
        PrintUtils.printResult("模型输出", response.getResult().getOutput().getText());
        PrintUtils.printResult("Token 用量", String.valueOf(
                response.getMetadata().getUsage().getTotalTokens()));
    }

    /**
     * 流式输出：Reactive Streams（Flux）
     * Spring AI 使用 Project Reactor 的 Flux 实现流式响应，
     * 每个 onNext() 事件对应模型吐出的一个 Token 片段。
     */
    public void demoStreaming() {
        PrintUtils.printSection("Spring AI - 流式输出（Streaming）");
        System.out.print("  >> 流式响应: ");

        Flux<String> stream = chatClient.prompt()
                .user("用三句话介绍 Reactive Streams")
                .stream()
                .content();

        // blockLast() 仅用于演示，生产中应返回 Flux 给调用方
        stream.doOnNext(token -> System.out.print(token))
              .doOnComplete(() -> System.out.println("\n  >> 流式输出完成"))
              .blockLast();
    }
}
