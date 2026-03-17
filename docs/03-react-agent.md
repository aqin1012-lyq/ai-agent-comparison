# ReAct Agent 深度解析

## 1. 什么是 ReAct？

**ReAct = Reasoning（推理）+ Acting（行动）**

来源：论文《ReAct: Synergizing Reasoning and Acting in Language Models》(Yao et al., 2022)

核心思想：让 LLM 在**推理**和**行动**之间交替循环，每次行动的结果（Observation）
作为下一轮推理的输入，直到得出最终答案。

```
Thought:  需要先查杭州天气，再看交通，最后安排景点
Action:   getWeather(city="杭州")
Observation: 小雨 18°C，景区能见度低

Thought:  天气一般，但仍可出行。现在查交通。
Action:   getTransportInfo(from="北京", to="杭州")
Observation: 高铁约1.5小时/300元，飞机约1小时/600元起

Thought:  交通方便，继续查景点。
Action:   searchAttractions(city="杭州", days=2)
Observation: 杭州两日游：Day1(西湖-雷峰塔-南宋御街) Day2(灵隐寺-西溪湿地)

Thought:  信息充足，可以给出完整规划了。
Answer:   [最终旅行规划...]
```

---

## 2. 两种实现方式对比

### Spring AI：隐式 ReAct（黑盒模式）

```java
// Spring AI 没有内置 ReAct Agent 类
// 通过 LLM 的原生多轮 tool_call 隐式实现推理循环
String answer = chatClient.prompt()
    .system("你是旅行规划助手，请使用工具收集信息后给出建议")
    .user("我在北京，想去杭州玩2天，帮我规划一下")
    .tools(this)        // 注册所有 @Tool 方法
    .call()
    .content();

// 模型内部自主执行 ReAct 循环：
// Thought → Action(tool_call) → Observation → Thought → ...
// Spring AI 的 ToolCallingManager 自动处理多轮工具调用
// ⚠️ 开发者看不到中间推理过程，无法干预
```

### Spring AI Alibaba：显式 ReAct（透明模式）

```java
// ReactAgent 将推理循环显式化
ReactAgent agent = ReactAgent.builder()
    .chatClient(chatClient)
    .tools(List.of(this))      // 注册工具
    .maxIterations(5)           // 安全限制：最多循环5次
    .build();

// 执行 Agent
String answer = agent.call("我在北京，想去杭州玩2天，帮我规划一下");

// ReactAgent 内部伪代码：
// while (!isDone && iteration < maxIterations) {
//     thought = llm.reason(currentState)          // 推理（可监听）
//     if (thought.isFinished()) break              // 判断是否结束
//     action  = thought.getAction()               // 决定调用哪个工具
//     // ← 可在此插入 Human-in-the-Loop 确认逻辑
//     obs = toolExecutor.execute(action)           // 执行工具
//     currentState.addObservation(obs)             // 更新状态
// }
// return finalAnswer
```

---

## 3. 核心差异总结

| 维度 | Spring AI（隐式） | Spring AI Alibaba（显式） |
|---|---|---|
| 实现方式 | LLM 原生 tool_call 循环 | `ReactAgent` 类封装推理循环 |
| 推理可见性 | ❌ 不可见，全部在 LLM 内部 | ✅ 每步 Thought/Action/Obs 可观测 |
| 中间干预 | ❌ 无法干预 | ✅ 支持 Human-in-the-Loop |
| 循环限制 | 依赖模型自身判断 | ✅ `maxIterations` 硬性上限 |
| 超时控制 | ❌ 无内置支持 | ✅ 内置超时机制 |
| 代码复杂度 | 极简（一行链式调用） | 需构建 ReactAgent 对象 |
| 适用场景 | 简单工具调用，快速开发 | 生产环境，需要可观测性和安全控制 |

---

## 4. 何时选择哪种方式？

**选 Spring AI 隐式方式**：
- 任务相对简单，工具数量少（1-3个）
- 不需要观测中间推理过程
- 快速原型开发

**选 Spring AI Alibaba ReactAgent**：
- 复杂多步推理任务（工具数量多，步骤不确定）
- 需要在执行 Action 前做人工审批（如支付、删除等高风险操作）
- 需要监控 Agent 行为（调试、日志、可观测性）
- 生产环境，需要防止 Agent 无限循环的安全兜底

---

## 5. Human-in-the-Loop（HIL）实现示例

Spring AI Alibaba 的 ReactAgent 可以在 Action 执行前暂停，等待人工确认：

```java
ReactAgent agent = ReactAgent.builder()
    .chatClient(chatClient)
    .tools(List.of(paymentTool, deleteOrderTool))
    .maxIterations(5)
    // 注册 HIL 确认回调
    .humanApprovalCallback((action) -> {
        // 高风险操作需要人工确认
        if (action.getName().contains("delete") || action.getName().contains("pay")) {
            System.out.println("⚠️ 高风险操作，等待人工确认: " + action);
            return humanConfirmService.waitForApproval(action);  // 阻塞等待
        }
        return true;  // 普通操作直接放行
    })
    .build();
```

---

## 6. 示例代码位置

| 文件 | 功能 |
|---|---|
| `spring-ai-demo/.../react/ReactAgentDemo.java` | Spring AI 隐式 ReAct 演示 |
| `alibaba-ai-demo/.../agent/ReactAgentDemo.java` | Spring AI Alibaba 显式 ReactAgent 演示 |
