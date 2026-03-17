package com.example.springai.functioncalling;

import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【Spring AI】02. Function Calling / Tool 调用演示
 *
 * <h2>底层原理</h2>
 * <pre>
 * 调用流程（Spring AI 自动处理 2-4 步）：
 *
 *   1. 用户请求 → ChatClient
 *   2. Spring AI 扫描 @Tool 方法，生成 ToolDefinition（含 name/description/schema）
 *   3. 将 ToolDefinition 作为 tools 列表附加到 ChatCompletionRequest 发给模型
 *   4. 模型决策：返回 tool_calls（包含函数名 + JSON 参数）而非直接文本
 *   5. Spring AI 的 ToolCallingManager 解析 tool_calls，反射调用对应方法
 *   6. 将函数返回值封装为 ToolResponseMessage 追加到对话历史
 *   7. 再次发给模型，模型基于工具结果生成最终自然语言回复
 *   8. 返回最终答案给用户
 *
 * ┌────────┐    ┌──────────────┐    ┌──────────┐    ┌─────────┐
 * │ User   │───▶│  ChatClient  │───▶│  Model   │───▶│  Tool   │
 * │        │    │  + Tools     │◀───│ tool_call│◀───│ Result  │
 * │        │◀───│              │───▶│  Model   │    │         │
 * └────────┘    └──────────────┘    │  Final   │    └─────────┘
 *                                   └──────────┘
 * </pre>
 *
 * <h2>@Tool 注解说明</h2>
 * - {@code name}        : 工具名，模型用此名称发起调用（默认取方法名）
 * - {@code description} : 关键！模型依据此描述决定何时调用该工具
 * - {@code @ToolParam}  : 参数描述，帮助模型正确填写 JSON 参数
 */
@Component
public class FunctionCallingDemo {

    private final ChatClient chatClient;

    // 模拟订单数据库
    private static final Map<String, String> ORDERS = new ConcurrentHashMap<>(Map.of(
            "ORD-001", "已发货 - 预计明天到达",
            "ORD-002", "处理中 - 等待仓库出库",
            "ORD-003", "已签收 - 2024-01-10 14:30"
    ));

    public FunctionCallingDemo(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    // ================================================================
    //  工具定义（@Tool 注解）
    //  Spring AI 会自动扫描当前对象内的 @Tool 方法并注册为工具
    // ================================================================

    @Tool(description = "查询指定订单号的物流状态。当用户询问订单、快递、物流情况时调用此工具。")
    public String queryOrderStatus(
            @ToolParam(description = "订单号，格式为 ORD-XXX") String orderId) {
        String status = ORDERS.get(orderId.toUpperCase());
        return status != null
                ? String.format("订单 %s 状态：%s", orderId, status)
                : String.format("未找到订单 %s，请确认订单号是否正确", orderId);
    }

    @Tool(description = "获取当前的精确日期和时间。当用户询问现在几点、今天日期时调用。")
    public String getCurrentDateTime() {
        return LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm:ss"));
    }

    @Tool(description = "计算两个数字的四则运算。当用户提出数学计算需求时调用。")
    public double calculate(
            @ToolParam(description = "第一个操作数") double a,
            @ToolParam(description = "运算符，支持: +, -, *, /") String operator,
            @ToolParam(description = "第二个操作数") double b) {
        return switch (operator) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "*" -> a * b;
            case "/" -> { if (b == 0) throw new ArithmeticException("除数不能为零"); yield a / b; }
            default -> throw new IllegalArgumentException("不支持的运算符: " + operator);
        };
    }

    // ================================================================
    //  演示方法
    // ================================================================

    /**
     * 演示 Function Calling 的自动调用流程
     *
     * 关键 API：.tools(this) 将当前对象中所有 @Tool 方法注册给模型
     */
    public void demoFunctionCalling() {
        PrintUtils.printSection("Spring AI - Function Calling (@Tool)");

        // 场景1：触发订单查询工具
        PrintUtils.printStep(1, "查询订单状态（触发 queryOrderStatus 工具）");
        String orderReply = chatClient.prompt()
                .user("我的订单号是 ORD-001，现在到哪里了？")
                .tools(this)   // 注册当前类中所有 @Tool 方法
                .call()
                .content();
        PrintUtils.printResult("回复", orderReply);

        // 场景2：触发时间查询工具
        PrintUtils.printStep(2, "查询当前时间（触发 getCurrentDateTime 工具）");
        String timeReply = chatClient.prompt()
                .user("现在几点了？")
                .tools(this)
                .call()
                .content();
        PrintUtils.printResult("回复", timeReply);

        // 场景3：同一对话中可能多次调用工具（并行/串行）
        PrintUtils.printStep(3, "复合问题（可能触发多个工具）");
        String complexReply = chatClient.prompt()
                .user("现在是几号？另外帮我算一下 128 * 256 等于多少？")
                .tools(this)
                .call()
                .content();
        PrintUtils.printResult("回复", complexReply);
    }

    /**
     * 演示 @Bean 方式注册工具（对比说明）
     *
     * Spring AI 支持两种工具注册方式：
     * 1. .tools(Object instance) → 扫描实例中的 @Tool 方法（本演示使用）
     * 2. .tools("beanName1", "beanName2") → 从 Spring 容器按 Bean 名查找
     *
     * 区别：Bean 名方式适合跨服务复用工具，实例方式更简洁适合局部场景。
     */
    public void explainToolRegistrationApproaches() {
        PrintUtils.printSection("Spring AI - 工具注册方式对比");
        System.out.println("""
                  方式一：@Tool 注解在方法上 + .tools(this)
                    ✔ 代码最简洁
                    ✔ 工具与业务逻辑内聚
                    ✘ 工具无法跨请求共享为 Bean
                
                  方式二：将工具类注册为 @Bean + .tools("beanName")
                    ✔ 工具可在多处复用
                    ✔ 符合 Spring DI 理念
                    ✘ 需要额外配置
                
                  方式三：实现 ToolCallback 接口（编程式，最灵活）
                    ✔ 可动态构建工具定义（运行时生成 schema）
                    ✔ 适合从数据库/配置中心动态加载工具
                    ✘ 代码量最多
                """);
    }
}
