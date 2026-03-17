package com.example.springai.react;

import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 【Spring AI】03. ReAct Agent 演示
 *
 * <h2>什么是 ReAct？</h2>
 * ReAct = Reasoning（推理）+ Acting（行动）
 * 论文来源：《ReAct: Synergizing Reasoning and Acting in Language Models》(2022)
 *
 * <h2>ReAct 循环流程</h2>
 * <pre>
 *   ┌──────────────────────────────────────────────────────────┐
 *   │                     ReAct 循环                            │
 *   │                                                          │
 *   │   用户问题                                                │
 *   │      │                                                   │
 *   │      ▼                                                   │
 *   │  [Thought] 模型思考：需要做什么？                          │
 *   │      │                                                   │
 *   │      ▼                                                   │
 *   │  [Action] 决定调用哪个工具，传入什么参数                    │
 *   │      │                                                   │
 *   │      ▼                                                   │
 *   │  [Observation] 执行工具，获得结果                         │
 *   │      │                                                   │
 *   │      ▼                                                   │
 *   │  [Thought] 基于观察继续推理，是否需要再次行动？             │
 *   │      │                                                   │
 *   │   (循环，直到 [Answer] 最终回答)                          │
 *   └──────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>Spring AI 中 ReAct 的实现方式</h2>
 * Spring AI 1.x 没有内置 ReAct Agent 类，需要通过：
 * 1. 为模型提供工具（@Tool）
 * 2. 模型在内部自主决定是否以及多少次调用工具（LLM 原生支持多轮 tool_call）
 * 3. Spring AI 的 ToolCallingManager 自动处理工具调用循环
 *
 * 对比：Spring AI Alibaba 1.1 提供了显式的 ReactAgent 类（见 alibaba-ai-demo 模块）
 */
@Component
public class ReactAgentDemo {

    private final ChatClient chatClient;

    // 记录 ReAct 的推理步骤（用于可视化演示）
    private final List<String> reasoningSteps = new ArrayList<>();

    public ReactAgentDemo(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    // ================================================================
    //  工具集：模拟一个旅行规划场景
    // ================================================================

    @Tool(description = "查询指定城市的当前天气。返回温度、天气状况和建议。")
    public String getWeather(
            @ToolParam(description = "城市名称，如：北京、上海、杭州") String city) {
        recordStep("ACTION", "getWeather(city=" + city + ")");
        // 模拟天气数据
        Map<String, String> weatherData = Map.of(
                "北京", "晴天，15°C，适合户外活动，建议带外套",
                "上海", "多云，20°C，可能下小雨，建议带伞",
                "杭州", "小雨，18°C，西湖景区能见度较低"
        );
        String result = weatherData.getOrDefault(city, "暂无 " + city + " 的天气数据");
        recordStep("OBSERVATION", result);
        return result;
    }

    @Tool(description = "查询从出发城市到目的地城市的交通方式和票价信息。")
    public String getTransportInfo(
            @ToolParam(description = "出发城市") String from,
            @ToolParam(description = "目的地城市") String to) {
        recordStep("ACTION", "getTransportInfo(from=" + from + ", to=" + to + ")");
        String result = String.format(
                "从%s到%s：高铁约1.5小时，票价约300元；飞机约1小时，票价约600元起", from, to);
        recordStep("OBSERVATION", result);
        return result;
    }

    @Tool(description = "搜索目的地城市的热门景点和推荐行程安排。")
    public String searchAttractions(
            @ToolParam(description = "目的地城市") String city,
            @ToolParam(description = "游玩天数") int days) {
        recordStep("ACTION", "searchAttractions(city=" + city + ", days=" + days + ")");
        String result = switch (city) {
            case "杭州" -> days == 1
                    ? "杭州一日游：西湖-灵隐寺-河坊街（步行可达）"
                    : "杭州两日游：Day1(西湖-雷峰塔-南宋御街) Day2(灵隐寺-西溪湿地)";
            case "上海" -> "上海推荐：外滩-豫园-南京路-迪士尼（需提前预订）";
            default -> city + "热门景点：市中心广场、历史博物馆、特色小吃街";
        };
        recordStep("OBSERVATION", result);
        return result;
    }

    private void recordStep(String type, String content) {
        reasoningSteps.add(String.format("[%s] %s", type, content));
    }

    // ================================================================
    //  演示方法
    // ================================================================

    /**
     * 演示 Spring AI 中 ReAct 模式的工作方式
     *
     * 关键点：Spring AI 通过 LLM 的原生多轮 tool_call 实现 ReAct 循环。
     * 模型内部会自动产生 Thought → Action → Observation 的推理链，
     * 但 Spring AI 不会将中间推理步骤暴露给开发者（黑盒）。
     *
     * 对比 Spring AI Alibaba：ReactAgent 类会显式暴露每一步的推理过程。
     */
    public void demoReActAgent() {
        PrintUtils.printSection("Spring AI - ReAct Agent（基于 LLM 原生 Tool Calling）");
        reasoningSteps.clear();

        // 这是一个需要多步推理的复杂问题：
        // 1. 先查天气判断目的地是否适合出行
        // 2. 再查交通方式
        // 3. 再搜索景点安排行程
        // 模型需要自主决定调用哪些工具、以什么顺序调用
        String question = "我在北京，想周末去杭州玩2天，帮我规划一下，包括天气情况、交通和景点安排";

        System.out.println("  用户问题: " + question);
        System.out.println("\n  [Spring AI 正在推理，工具调用中...]\n");

        String answer = chatClient.prompt()
                .system("""
                        你是一个旅行规划助手。请使用提供的工具查询实时信息，
                        然后综合给出详细的旅行建议。
                        思考顺序：先查天气 → 再查交通 → 最后查景点 → 综合总结
                        """)
                .user(question)
                .tools(this)   // 注册所有 @Tool 方法
                .call()
                .content();

        // 打印工具调用记录（我们在工具中手动记录的）
        System.out.println("  ── 工具调用记录（ReAct 轨迹）──");
        reasoningSteps.forEach(step -> System.out.println("  " + step));

        System.out.println("\n  ── 最终答案 ──");
        PrintUtils.printResult("规划结果", answer);
    }

    /**
     * 说明 Spring AI 与 Spring AI Alibaba 在 ReAct 实现上的差异
     */
    public void compareReActImplementation() {
        PrintUtils.printSection("ReAct 实现对比：Spring AI vs Spring AI Alibaba");
        System.out.println("""
                  Spring AI（本模块）：
                    - 无内置 ReAct Agent 类
                    - 通过 LLM 原生 tool_calling 隐式实现推理循环
                    - 开发者无法干预每步推理，也无法观察中间 Thought
                    - 优点：代码简洁，零额外配置
                    - 缺点：推理过程不透明，无法注入 Human-in-the-Loop
                
                  Spring AI Alibaba（alibaba-ai-demo 模块）：
                    - 提供显式 ReactAgent 类（继承自 AbstractAgent）
                    - 每个 Thought/Action/Observation 步骤可被监听/拦截
                    - 支持 Human-in-the-Loop（在 Action 执行前暂停等待确认）
                    - 内置最大迭代次数、超时等安全控制
                    - 优点：可观测、可控制、生产级
                    - 缺点：需要更多配置
                """);
    }
}
