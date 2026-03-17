package com.example.springai.chat;

import com.example.common.PrintUtils;
import com.example.springai.functioncalling.FunctionCallingDemo;
import com.example.springai.memory.ChatMemoryDemo;
import com.example.springai.rag.RagDemo;
import com.example.springai.react.ReactAgentDemo;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Spring AI Demo 启动运行器
 *
 * 启动时自动执行所有演示。
 * 通过配置 demo.run.enabled=true 开启（默认关闭，避免启动时误触发 API 调用）。
 *
 * 运行方式：
 *   java -jar spring-ai-demo.jar --demo.run.enabled=true
 * 或在 application.properties 中设置：
 *   demo.run.enabled=true
 */
@Component
@ConditionalOnProperty(name = "demo.run.enabled", havingValue = "true", matchIfMissing = false)
public class SpringAiDemoRunner implements CommandLineRunner {

    private final BasicChatDemo basicChatDemo;
    private final FunctionCallingDemo functionCallingDemo;
    private final ReactAgentDemo reactAgentDemo;
    private final ChatMemoryDemo chatMemoryDemo;
    private final RagDemo ragDemo;

    public SpringAiDemoRunner(BasicChatDemo basicChatDemo,
                               FunctionCallingDemo functionCallingDemo,
                               ReactAgentDemo reactAgentDemo,
                               ChatMemoryDemo chatMemoryDemo,
                               RagDemo ragDemo) {
        this.basicChatDemo = basicChatDemo;
        this.functionCallingDemo = functionCallingDemo;
        this.reactAgentDemo = reactAgentDemo;
        this.chatMemoryDemo = chatMemoryDemo;
        this.ragDemo = ragDemo;
    }

    @Override
    public void run(String... args) {
        PrintUtils.printSection("Spring AI Demo 开始运行");
        System.out.println("  框架版本：Spring AI 1.0.0.M2");
        System.out.println("  演示模块：基础对话 / Function Calling / ReAct / Memory / RAG");

        try {
            // 01. 基础对话
            basicChatDemo.demoChatClient();
            basicChatDemo.demoChatModel();
            basicChatDemo.demoStreaming();

            // 02. Function Calling
            functionCallingDemo.demoFunctionCalling();
            functionCallingDemo.explainToolRegistrationApproaches();

            // 03. ReAct Agent
            reactAgentDemo.demoReActAgent();
            reactAgentDemo.compareReActImplementation();

            // 04. Memory
            chatMemoryDemo.demoMultiTurnMemory();
            chatMemoryDemo.demoSessionIsolation();

            // 05. RAG
            ragDemo.demoRag();

        } catch (Exception e) {
            System.err.println("[ERROR] 演示过程中发生异常（可能是 API Key 未配置）: " + e.getMessage());
            System.err.println("  提示：请在 application.properties 中设置正确的 API Key");
        }

        PrintUtils.printSection("Spring AI Demo 运行完毕");
    }
}
