# AI Agent 对比项目：Spring AI vs Spring AI Alibaba

深入对比 **Spring AI** 与 **Spring AI Alibaba** 的 Agent 模式及底层实现原理，帮助 Java 工程师快速掌握两个框架的异同。

## 项目结构

```
ai-agent-comparison/
├── common/                    # 公共工具类（PrintUtils、AgentMode 枚举）
├── spring-ai-demo/            # Spring AI 官方框架演示（端口 8081）
│   └── src/main/java/com/example/springai/
│       ├── chat/              # 01. 基础对话：ChatClient vs ChatModel
│       ├── functioncalling/   # 02. Function Calling：@Tool 注解原理
│       ├── react/             # 03. ReAct Agent：隐式推理循环
│       ├── memory/            # 04. ChatMemory：对话记忆 Advisor
│       └── rag/               # 05. RAG：QuestionAnswerAdvisor
└── alibaba-ai-demo/           # Spring AI Alibaba 框架演示（端口 8082）
    └── src/main/java/com/example/alibabaai/
        ├── chat/              # 01. 基础对话：兼容性演示
        ├── agent/             # 02. ReactAgent：显式 ReAct 循环
        ├── graph/             # 03. StateGraph：DAG 工作流引擎
        └── multiagent/        # 04. 多智能体协作
```

## 版本信息

| 组件 | 版本 |
|------|------|
| Java | 17+ |
| Spring Boot | 3.3.5 |
| Spring AI | 1.1.2 |
| Spring AI Alibaba | 1.1.2.2 |

## 快速开始

### 1. 配置 API Key

**Spring AI 模块**（使用 OpenAI 兼容接口）：
```bash
export OPENAI_API_KEY=your-openai-api-key
# 或使用 DashScope 兼容模式（在 application.properties 中取消对应注释）
```

**Alibaba AI 模块**（使用阿里云 DashScope）：
```bash
export DASHSCOPE_API_KEY=your-dashscope-api-key
# 申请地址：https://dashscope.console.aliyun.com/
```

### 2. 运行演示

```bash
# 运行 Spring AI 演示
mvn spring-boot:run -pl spring-ai-demo -Ddemo.run.enabled=true

# 运行 Spring AI Alibaba 演示
mvn spring-boot:run -pl alibaba-ai-demo -Ddemo.run.enabled=true
```

---

## 核心差异对比

### 总览

| 能力 | Spring AI | Spring AI Alibaba |
|------|-----------|-------------------|
| 基础对话 ChatClient | ✅ 原生提供 | ✅ 完全兼容 |
| Function Calling @Tool | ✅ 原生提供 | ✅ 完全兼容 |
| ReAct Agent | ⚠️ 隐式（LLM 原生） | ✅ 显式 ReactAgent 类 |
| 对话记忆 Memory | ✅ Advisor 机制 | ✅ 兼容 + 自动上下文工程 |
| RAG | ✅ QuestionAnswerAdvisor | ✅ 兼容 |
| 工作流 / DAG | ❌ 无 | ✅ StateGraph |
| 多智能体 | ❌ 无 | ✅ Multi-Agent 框架 |
| 国内模型支持 | 需手动配置 | ✅ DashScope 深度集成 |

---

### 差异一：ReAct Agent 实现原理

**Spring AI（隐式）**：
```java
// ReAct 推理完全在 LLM 内部，开发者看不到中间步骤
String answer = chatClient.prompt()
    .user("帮我规划北京到杭州的旅行")
    .tools(this)   // 注册工具
    .call()
    .content();
```

**Spring AI Alibaba（显式）**：
```java
// ReactAgent 将推理循环显式化，每步均可观测
ReactAgent agent = ReactAgent.builder()
    .chatClient(chatClient)
    .tools(List.of(this))
    .maxIterations(5)          // 安全限制
    .build();

String answer = agent.call("帮我规划北京到杭州的旅行");
// 内部执行：Thought → Action → Observation → Thought → ... → Answer
```

**底层原理对比**：
```
Spring AI：
  用户请求 → ChatModel（含 tools 定义）→ LLM 决策 → tool_calls
           ↑_________________________________|（ToolCallingManager 自动循环）

Spring AI Alibaba ReactAgent：
  用户请求
    → while(!done && iter < max) {
        Thought = llm.reason(state)      // 推理（可监听）
        if Thought.isFinal → break
        Action = Thought.getAction()     // 决定执行哪个工具（可注入 HIL）
        Observation = tool.execute(Action) // 执行工具
        state.add(Observation)           // 更新状态
      }
    → 返回最终答案
```

---

### 差异二：StateGraph（Spring AI Alibaba 独有）

Spring AI **没有**工作流编排引擎。Spring AI Alibaba 提供 `StateGraph`，基于有向无环图（DAG）编排 Agent。

```java
// 构建 DAG 流水线
StateGraph graph = new StateGraph(() -> new OverAllState()...);

graph.addNode("classify",  classifyNode);   // 节点：分类
graph.addNode("handler",   handlerNode);    // 节点：处理
graph.addNode("reply",     replyNode);      // 节点：回复

graph.addEdge(START, "classify");
graph.addConditionalEdges("classify",       // 条件边：动态路由
    state -> getCategory(state),
    Map.of("tech", "tech_handler", "refund", "refund_handler")
);
graph.addEdge("handler", "reply");
graph.addEdge("reply", END);

CompiledGraph compiled = graph.compile();   // 编译（校验 DAG 合法性）
compiled.invoke(Map.of("input", userQuestion));
```

**适用场景**：
- 客服工单路由（分类 → 专业处理 → 回复）
- 内容审核流水线（提取 → 检测 → 人工复核 → 发布）
- 数据处理管道（清洗 → 转换 → 验证 → 存储）

---

### 差异三：架构层次关系

```
Spring AI Alibaba
    │
    ├── 完全兼容 Spring AI 核心接口
    │   ├── ChatClient / ChatModel
    │   ├── @Tool / ToolCallback
    │   ├── ChatMemory / Advisor
    │   └── VectorStore / RAG
    │
    └── 扩展新增
        ├── DashScopeChatModel（通义千问/qwen系列）
        ├── ReactAgent（显式 ReAct 循环）
        ├── StateGraph（DAG 工作流引擎）
        └── Multi-Agent（多智能体协作框架）
```

---

## 如何选择？

| 场景 | 推荐框架 | 理由 |
|------|----------|------|
| 已有 OpenAI/Claude/Ollama 接入 | Spring AI | 生态成熟，模型选择多 |
| 使用阿里云通义千问 | Spring AI Alibaba | 原生支持，配置最简 |
| 需要复杂业务流程编排 | Spring AI Alibaba | StateGraph 提供 DAG 引擎 |
| 需要观测 Agent 推理过程 | Spring AI Alibaba | ReactAgent 显式暴露每步 |
| 简单问答/聊天机器人 | 两者均可 | API 完全一致 |
| 国内生产环境部署 | Spring AI Alibaba | 阿里云生态，合规性更好 |

---

## 学习路径建议

1. **先看 `spring-ai-demo/chat/BasicChatDemo`** — 理解 ChatClient 和 ChatModel 的层次关系
2. **再看 `spring-ai-demo/functioncalling/FunctionCallingDemo`** — 掌握 Function Calling 的调用流程
3. **对比 `spring-ai-demo/react/ReactAgentDemo` 和 `alibaba-ai-demo/agent/ReactAgentDemo`** — 理解 ReAct 的隐式与显式实现差异
4. **重点学习 `alibaba-ai-demo/graph/StateGraphDemo`** — DAG 工作流是 Alibaba 框架最独特的能力
5. **最后看 `alibaba-ai-demo/multiagent/MultiAgentDemo`** — 理解多智能体如何通过 StateGraph 协作
