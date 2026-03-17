# StateGraph（DAG 工作流）深度解析

> **StateGraph 是 Spring AI Alibaba 的独有能力，Spring AI 官方没有提供对应实现。**

---

## 1. 为什么需要 StateGraph？

ReAct Agent 灵活但不可控——流程由 LLM 动态决定，难以预知执行路径。
对于**确定性业务流程**（客服路由、数据处理管道、内容审核），我们需要：
- 明确的执行顺序
- 可预测的分支逻辑
- 每个节点职责单一，便于测试和监控

StateGraph 提供了基于**有向无环图（DAG）**的工作流引擎，让开发者显式定义 Agent 的执行路径。

---

## 2. 核心概念

```
┌──────────────────────────────────────────────────────────┐
│  StateGraph 组件                                          │
│                                                          │
│  Node（节点）    → 一个处理单元                            │
│                  可以是：LLM调用、工具执行、条件判断、代码逻辑│
│                                                          │
│  Edge（固定边）  → 节点间的固定连接，定义执行顺序            │
│                  graph.addEdge("A", "B")                 │
│                                                          │
│  ConditionalEdge → 根据状态动态决定下一个节点（实现分支）    │
│                  graph.addConditionalEdges("A",           │
│                      state -> ...,                       │
│                      Map.of("case1", "B", "case2", "C")) │
│                                                          │
│  OverAllState   → 贯穿整个 Graph 的共享状态               │
│                  各节点通过 state.value("key") 读写数据    │
│                                                          │
│  CompiledGraph  → graph.compile() 后的可执行实例          │
│                  编译时会校验 DAG 合法性（检测环、悬空节点等）│
└──────────────────────────────────────────────────────────┘
```

---

## 3. 构建 StateGraph 步骤

```java
// Step 1：定义共享状态 Schema
StateGraph graph = new StateGraph(() -> new OverAllState()
    .registerKeyAndStrategy("input",    (old, newVal) -> newVal)  // 用户输入（覆盖策略）
    .registerKeyAndStrategy("result",   (old, newVal) -> newVal)  // 处理结果
    .registerKeyAndStrategy("history",  (old, newVal) ->          // 历史记录（追加策略）
        old == null ? newVal : old + "\n" + newVal)
);

// Step 2：定义节点（NodeAction 接口）
NodeAction processNode = state -> {
    String input = (String) state.value("input").orElse("");
    // ... 处理逻辑（可调用 LLM、数据库、外部API等）
    return Map.of("result", processedResult);  // 返回要更新的状态字段
};

// Step 3：添加节点和边
graph.addNode("process", processNode);
graph.addNode("reply",   replyNode);

graph.addEdge(START,     "process");   // 起点
graph.addEdge("process", "reply");     // 固定边
graph.addEdge("reply",   END);         // 终点

// Step 4：编译（校验 DAG 合法性）
CompiledGraph compiled = graph.compile();

// Step 5：执行
Optional<OverAllState> result = compiled.invoke(Map.of("input", "用户问题"));
result.ifPresent(state -> System.out.println(state.value("result").orElse("")));
```

---

## 4. 条件边（分支路由）

```java
// 客服路由示例：根据意图分类，路由到不同处理节点
graph.addConditionalEdges(
    "classify",                                    // 来源节点
    state -> {                                     // 路由函数（返回路由 key）
        String category = (String) state.value("category").orElse("其他");
        if (category.contains("技术")) return "tech";
        if (category.contains("退款")) return "refund";
        return "default";
    },
    Map.of(                                        // 路由 key → 目标节点
        "tech",    "tech_handler",
        "refund",  "refund_handler",
        "default", "default_handler"
    )
);
```

---

## 5. OverAllState 更新策略

```java
// 策略一：覆盖（replace） - 新值直接替换旧值
.registerKeyAndStrategy("category", (old, newVal) -> newVal)

// 策略二：追加（append） - 列表追加
.registerKeyAndStrategy("messages", (old, newVal) -> {
    List<String> list = old == null ? new ArrayList<>() : new ArrayList<>((List<String>) old);
    list.add((String) newVal);
    return list;
})

// 策略三：合并（merge） - Map 合并
.registerKeyAndStrategy("context", (old, newVal) -> {
    Map<String, Object> merged = old == null ? new HashMap<>() : new HashMap<>((Map<String, Object>) old);
    merged.putAll((Map<String, Object>) newVal);
    return merged;
})
```

---

## 6. ReAct vs StateGraph：何时选择？

| 维度 | ReAct Agent | StateGraph（DAG） |
|---|---|---|
| 流程控制者 | LLM 动态决定 | 开发者显式定义 |
| 可预测性 | ❌ 不可预知执行路径 | ✅ 完全可预知 |
| 灵活性 | ✅ 开放性问题表现好 | ⚠️ 需要提前定义所有分支 |
| 可测试性 | ❌ 依赖模型行为 | ✅ 每个节点可独立测试 |
| 适用任务 | 探索型、开放型问题 | 确定性业务流程 |
| 典型场景 | 研究、规划、开放问答 | 客服路由、数据管道、内容审核 |

---

## 7. 典型应用场景

### 客服工单路由
```
START → [意图分类] → (条件边) → [技术处理] → [生成回复] → END
                              → [退款处理] ↗
                              → [投诉处理] ↗
```

### 内容审核流水线
```
START → [内容提取] → [违规检测] → (条件边) → [自动通过] → END
                                           → [人工审核] → (条件边) → [发布] → END
                                                                   → [拒绝] → END
```

### 数据 ETL 管道
```
START → [数据提取] → [格式转换] → [数据验证] → (条件边) → [写入数据库] → END
                                                        → [错误处理]  → [重试] → ...
```

---

## 8. 示例代码位置

| 文件 | 功能 |
|---|---|
| `alibaba-ai-demo/.../graph/StateGraphDemo.java` | 客服工单处理 DAG 完整演示 |
| `alibaba-ai-demo/.../multiagent/MultiAgentDemo.java` | 多 Agent 通过 StateGraph 协作 |
