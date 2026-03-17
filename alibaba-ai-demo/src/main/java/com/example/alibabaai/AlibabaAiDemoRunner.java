package com.example.alibabaai;

import com.example.alibabaai.agent.ReactAgentDemo;
import com.example.alibabaai.chat.AlibabaChatDemo;
import com.example.alibabaai.graph.StateGraphDemo;
import com.example.alibabaai.multiagent.MultiAgentDemo;
import com.example.common.PrintUtils;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Spring AI Alibaba Demo 启动运行器
 *
 * 运行方式：
 *   java -jar alibaba-ai-demo.jar --demo.run.enabled=true
 */
@Component
@ConditionalOnProperty(name = "demo.run.enabled", havingValue = "true", matchIfMissing = false)
public class AlibabaAiDemoRunner implements CommandLineRunner {

    private final AlibabaChatDemo chatDemo;
    private final ReactAgentDemo reactAgentDemo;
    private final StateGraphDemo stateGraphDemo;
    private final MultiAgentDemo multiAgentDemo;

    public AlibabaAiDemoRunner(AlibabaChatDemo chatDemo,
                                ReactAgentDemo reactAgentDemo,
                                StateGraphDemo stateGraphDemo,
                                MultiAgentDemo multiAgentDemo) {
        this.chatDemo       = chatDemo;
        this.reactAgentDemo = reactAgentDemo;
        this.stateGraphDemo = stateGraphDemo;
        this.multiAgentDemo = multiAgentDemo;
    }

    @Override
    public void run(String... args) throws Exception {
        PrintUtils.printSection("Spring AI Alibaba Demo 开始运行");
        System.out.println("  框架版本：Spring AI Alibaba 1.1.2.2");
        System.out.println("  演示模块：基础对话 / ReactAgent / StateGraph / 多智能体");

        try {
            // 01. 基础对话（与 Spring AI 兼容）
            chatDemo.demoBasicChat();
            chatDemo.demoDashScopeSpecificFeature();

            // 02. ReactAgent（Spring AI Alibaba 核心差异）
            reactAgentDemo.demoToolCallingViaClient();
            reactAgentDemo.demoReactAgent();

            // 03. StateGraph（DAG 工作流，Spring AI 无对应能力）
            stateGraphDemo.demoCustomerServiceGraph();

            // 04. 多智能体协作（Spring AI 无对应能力）
            multiAgentDemo.demoMultiAgentCollaboration();

        } catch (Exception e) {
            System.err.println("[ERROR] 演示异常（可能是 API Key 未配置）: " + e.getMessage());
            System.err.println("  提示：请设置环境变量 DASHSCOPE_API_KEY");
        }

        PrintUtils.printSection("Spring AI Alibaba Demo 运行完毕");
    }
}
