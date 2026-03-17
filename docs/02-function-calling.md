# Function Calling 深度解析

## 1. 底层调用流程

```
用户请求
   │
   ▼
ChatClient / ChatModel
   │  将 @Tool 方法扫描为 ToolDefinition（含 name/description/JSON Schema）
   ▼
ChatCompletionRequest（含 tools 列表）→ 发给大模型
   │
   ▼  模型决策：返回 tool_calls（函数名 + JSON 参数），而非直接文本
ToolCallingManager（Spring AI 内置，自动处理）
   │  反射调用 @Tool 方法，获取返回值
   ▼
ToolResponseMessage 追加到对话历史
   │
   ▼
再次请求大模型（含工具执行结果）
   │
   ▼
最终自然语言回复 → 返回给用户
```

关键点：步骤 2-5 由 Spring AI 的 `ToolCallingManager` **自动处理**，开发者无需手动实现调用循环。

---

## 2. Spring AI vs Spring AI Alibaba 对比

| 维度 | Spring AI | Spring AI Alibaba |
|---|---|---|
| 工具定义方式 | `@Tool` + `@ToolParam` 注解 | **完全相同**（直接复用 Spring AI） |
| 注册方式 | `.tools(instance)` / `.tools("beanName")` | **完全相同** |
| 调用循环 | `ToolCallingManager` 自动处理 | **完全相同** |
| 工具执行结果 | 自动注入上下文，不可见中间过程 | **完全相同** |
| 扩展能力 | — | DashScope 特有参数（并行调用优化等） |

**结论**：Function Calling 两个框架 API 完全一致，可直接迁移代码。

---

## 3. 三种工具注册方式

### 方式一：`@Tool` 注解 + `.tools(this)` — 最常用

```java
@Component
public class OrderService {

    @Tool(description = "查询订单物流状态。当用户询问订单/快递/物流时调用。")
    public String queryOrderStatus(
            @ToolParam(description = "订单号，格式 ORD-XXX") String orderId) {
        return "订单 " + orderId + " 已发货，预计明天到达";
    }
}

// 使用时
chatClient.prompt()
    .user("我的订单 ORD-001 到哪了？")
    .tools(orderService)   // 注册 orderService 中所有 @Tool 方法
    .call().content();
```

**适用场景**：工具与业务逻辑内聚，局部使用。

### 方式二：Spring Bean + `.tools("beanName")` — 跨服务复用

```java
@Bean(name = "weatherTool")
public MethodToolCallback weatherTool() {
    // 从配置中心或数据库动态加载工具定义
    return MethodToolCallback.builder()
        .toolDefinition(ToolDefinition.builder()
            .name("getWeather")
            .description("查询城市天气")
            .inputSchema("...JSON Schema...")
            .build())
        .build();
}

// 使用时（多个请求可复用同一工具 Bean）
chatClient.prompt()
    .user("北京天气怎么样？")
    .tools("weatherTool")
    .call().content();
```

**适用场景**：工具需要在多个服务中共享，符合 Spring DI 原则。

### 方式三：实现 `ToolCallback` 接口 — 动态工具

```java
// 适合从数据库动态加载工具定义的场景
List<ToolCallback> dynamicTools = toolRepository.loadTools()
    .stream()
    .map(toolDef -> new DynamicToolCallback(toolDef))
    .collect(toList());

chatClient.prompt()
    .user(userMessage)
    .toolCallbacks(dynamicTools)
    .call().content();
```

**适用场景**：插件系统、工具需要运行时动态注册。

---

## 4. `@Tool` 注解参数详解

```java
@Tool(
    name = "query_order",           // 工具名（默认取方法名），模型用此名称发起调用
    description = "查询订单状态",    // 关键！模型依据此描述决定何时调用，要写清楚触发条件
    returnDirect = false            // true = 工具结果直接返回给用户，跳过模型后处理
)
public String queryOrder(
    @ToolParam(
        description = "订单号",      // 帮助模型正确填写 JSON 参数
        required = true             // 标记必填参数
    ) String orderId) { ... }
```

**description 写法建议**：
- ✅ 好：`"查询指定订单的物流状态。当用户询问订单、快递、包裹到哪里了时调用。"`
- ❌ 差：`"查询订单"`（描述太简短，模型难以判断何时调用）

---

## 5. 并行工具调用（Parallel Tool Calls）

现代大模型（GPT-4o、通义千问等）支持在单次响应中返回**多个** `tool_calls`，Spring AI 会并行执行后统一回复。

```
用户：现在几点了？另外帮我算一下 128 × 256 是多少？
   │
   ▼ 模型一次返回两个 tool_calls:
   ├── getCurrentTime()
   └── calculate(128, "*", 256)
   │
   ▼ Spring AI 并行执行两个工具
   ├── 结果1: "2025年03月16日 10:30:00"
   └── 结果2: 32768
   │
   ▼ 再次调用模型，生成综合回答
```

这在本项目的 `FunctionCallingDemo.demoFunctionCalling()` 步骤三中有演示。

---

## 6. 示例代码位置

| 文件 | 功能 |
|---|---|
| `spring-ai-demo/.../FunctionCallingDemo.java` | @Tool 注解演示、三种注册方式说明 |
| `alibaba-ai-demo/.../ReactAgentDemo.java` | Alibaba 中工具调用（与 Spring AI 完全一致） |
