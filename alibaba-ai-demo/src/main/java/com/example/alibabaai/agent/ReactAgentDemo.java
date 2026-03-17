package com.example.alibabaai.agent;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 【Spring AI Alibaba】02. ReactAgent 演示
 *
 * <h2>ReactAgent 是 Spring AI Alibaba 的核心差异点</h2>
 *
 * Spring AI Alibaba 提供了显式的 {@link ReactAgent} 类，
 * 对比 Spring AI 需要通过 LLM 的原生 tool_call 隐式实现 ReAct：
 *
 * <pre>
 * ┌───────────────────────────────────────────────────────────────────┐
 * │  Spring AI（隐式 ReAct）                                           │
 * │                                                                   │
 * │  chatClient.prompt().user(q).tools(this).call()                   │
 * │                │                                                  │
 * │  LLM 内部自主决策 → 调用工具 → 继续推理 → 返回结果                  │
 * │  开发者看不到中间过程，无法干预                                      │
 * ├───────────────────────────────────────────────────────────────────┤
 * │  Spring AI Alibaba（显式 ReAct）                                   │
 * │                                                                   │
 * │  ReactAgent:                                                      │
 * │    while (!isDone && iteration < maxIterations) {                 │
 * │      Thought thought = llm.reason(currentState)   // 推理         │
 * │      if (thought.isFinished()) break               // 终止判断     │
 * │      Action action = thought.getAction()           // 决定行动     │
 * │      // ← 可在此注入 Human-in-the-Loop 确认                        │
 * │      Observation obs = toolExecutor.execute(action)// 执行工具    │
 * │      currentState.addObservation(obs)              // 记录观察     │
 * │    }                                                              │
 * │    return finalAnswer                                             │
 * │                                                                   │
 * │  开发者可观测每步 Thought/Action/Observation，可注入 HIL            │
 * └───────────────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>ReactAgent 关键配置</h2>
 * <ul>
 *   <li>maxIterations  - 最大推理循环次数（防止无限循环）</li>
 *   <li>humanInTheLoop - 是否在每次 Action 前等待人工确认</li>
 *   <li>tools          - 注册的工具列表</li>
 * </ul>
 */
@Component
public class ReactAgentDemo {

    private final ChatClient chatClient;

    public ReactAgentDemo(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    // ================================================================
    //  工具集（与 Spring AI 模块相同的工具，用于横向对比）
    // ================================================================

    @Tool(description = "查询指定城市的当前天气信息，包括温度和天气状况")
    public String getWeather(
            @ToolParam(description = "城市名称") String city) {
        Map<String, String> data = Map.of(
                "北京", "晴天 15°C，适合出行",
                "上海", "多云 20°C，可能有小雨",
                "杭州", "小雨 18°C，景区能见度低"
        );
        return data.getOrDefault(city, "暂无 " + city + " 天气数据");
    }

    @Tool(description = "查询城市间的交通信息和票价")
    public String getTransport(
            @ToolParam(description = "出发城市") String from,
            @ToolParam(description = "目的城市") String to) {
        return String.format("从%s到%s：高铁约1.5h/300元，机票约1h/600元起", from, to);
    }

    @Tool(description = "搜索目的地景点和游览建议")
    public String searchAttractions(
            @ToolParam(description = "目的地") String city,
            @ToolParam(description = "天数") int days) {
        return days <= 1
                ? city + "一日游推荐：历史文化街区 → 特色美食街 → 标志性景点"
                : city + "多日游：Day1(主要景点) Day2(周边游) ...";
    }

    // ================================================================
    //  演示方法
    // ================================================================

    /**
     * 方式一：使用 ReactAgent 类（Spring AI Alibaba 特有）
     *
     * ReactAgent 继承自 AbstractAgent，实现了显式的 ReAct 循环。
     * 核心特性：
     * 1. 每次迭代的 Thought/Action/Observation 都被显式记录
     * 2. 支持设置 maxIterations 防止无限循环
     * 3. 支持 Human-in-the-Loop（在 Action 执行前暂停等待确认）
     */
    public void demoReactAgent() throws com.alibaba.cloud.ai.graph.exception.GraphRunnerException {
        PrintUtils.printSection("Spring AI Alibaba - ReactAgent（显式 ReAct 循环）");

        // 构建 ReactAgent
        // methodTools(this) 扫描当前对象中所有 @Tool 注解方法并注册为工具
        // 注意：1.1.2 版本的 Builder 已移除 maxIterations()，由 CompileConfig 控制
        ReactAgent agent = ReactAgent.builder()
                .chatClient(chatClient)
                .methodTools(this)             // 注册 @Tool 方法（替代 tools(List.of(this))）
                .build();

        String question = "我在北京，想周末去杭州玩2天，帮我规划行程";
        System.out.println("  用户问题: " + question);
        System.out.println("  [ReactAgent 正在推理，每步均可观测...]\n");

        // call() 返回 AssistantMessage，需 .getText() 获取文本
        String answer = agent.call(question).getText();

        PrintUtils.printResult("最终答案", answer);

        PrintUtils.printCompare("关键差异",
                """
                Spring AI：调用 chatClient.tools(this).call() 即可，
                           推理过程完全在 LLM 内部，开发者无法干预。
                
                Spring AI Alibaba：ReactAgent 将每个 Thought/Action/Observation
                                   步骤显式化，可在 Action 执行前注入审批逻辑（HIL），
                                   支持 maxIterations 等安全控制，更适合生产环境。
                """);
    }

    /**
     * 方式二：通过 ChatClient 使用工具（与 Spring AI 完全相同的方式）
     * Spring AI Alibaba 完全兼容 Spring AI 的工具调用方式
     */
    public void demoToolCallingViaClient() {
        PrintUtils.printSection("Spring AI Alibaba - 兼容 Spring AI 的工具调用方式");

        // 与 Spring AI 完全相同的代码
        String answer = chatClient.prompt()
                .user("北京今天天气怎么样？")
                .tools(this)
                .call()
                .content();
        PrintUtils.printResult("回复", answer);
        System.out.println("  ↑ 此代码与 Spring AI 模块 FunctionCallingDemo 完全一致");
    }
}
