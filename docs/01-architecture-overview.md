# 架构总览：Spring AI vs Spring AI Alibaba

## 1. 框架层次关系

```
Spring AI Alibaba
    │
    ├── 完全兼容 Spring AI 核心接口（Adapter 模式）
    │   ├── ChatModel         ← DashScopeChatModel 实现
    │   ├── EmbeddingModel    ← DashScopeEmbeddingModel 实现
    │   ├── ChatClient        ← 直接复用 Spring AI 实现
    │   ├── @Tool / Advisor   ← 直接复用 Spring AI 实现
    │   └── VectorStore       ← 兼容所有 Spring AI VectorStore
    │
    └── 扩展新增（Spring AI 无对应能力）
        ├── DashScopeChatModel  — 通义千问/qwen 系列深度集成
        ├── ReactAgent          — 显式 ReAct 推理循环
        ├── StateGraph          — DAG 工作流引擎
        └── Multi-Agent         — 多智能体协作框架
```

---

## 2. 核心接口对应关系

| Spring AI 接口/类 | Spring AI Alibaba 对应实现 | 说明 |
|---|---|---|
| `ChatModel` | `DashScopeChatModel` | 底层模型调用，通义千问系列 |
| `EmbeddingModel` | `DashScopeEmbeddingModel` | 文本向量化 |
| `ChatClient` | 直接使用 Spring AI 实现 | 高层 Fluent API，无需重新实现 |
| `@Tool` 注解 | 直接使用 Spring AI 注解 | 工具注册方式完全相同 |
| `ChatMemory` | 直接使用 Spring AI 实现 | Memory Advisor 完全兼容 |
| `VectorStore` | 兼容所有 Spring AI 实现 | RAG 无缝接入 |
| ❌ 无 | `ReactAgent` | 显式 ReAct 循环，Spring AI Alibaba 独有 |
| ❌ 无 | `StateGraph` | DAG 工作流，Spring AI Alibaba 独有 |

---

## 3. 依赖结构

```
父 pom.xml（BOM 管理）
├── common/
│   └── PrintUtils、AgentMode 等工具类
├── spring-ai-demo/                    端口 8081
│   ├── spring-ai-starter-model-openai
│   ├── spring-ai-vector-store
│   ├── spring-ai-advisors-vector-store
│   └── spring-ai-pdf-document-reader
└── alibaba-ai-demo/                   端口 8082
    ├── spring-ai-alibaba-starter-dashscope
    └── spring-ai-alibaba-graph-core
```

---

## 4. 版本对应关系

| 组件 | 版本 | 发布渠道 |
|---|---|---|
| Java | 17+ | — |
| Spring Boot | 3.3.5 | Maven Central |
| Spring AI | **1.1.2** | Maven Central（无需额外仓库） |
| Spring AI Alibaba | **1.1.2.2** | Maven Central（版本号与 Spring AI 1.1.2 对齐） |

> ⚠️ **常见陷阱**：使用不存在的版本（如 `1.0.0` 或旧的 milestone 版本）会导致 Maven
> 在所有配置的仓库中轮询 404，造成构建极慢甚至卡死。务必使用上表中的版本号。

---

## 5. 模型配置对比

**Spring AI（OpenAI 兼容接口）**：
```properties
spring.ai.openai.api-key=your-key
spring.ai.openai.base-url=https://api.openai.com
spring.ai.openai.chat.options.model=gpt-4o-mini
```

**通过 DashScope 兼容模式使用通义千问（可选）**：
```properties
spring.ai.openai.api-key=${DASHSCOPE_API_KEY}
spring.ai.openai.base-url=https://dashscope.aliyuncs.com/compatible-mode
spring.ai.openai.chat.options.model=qwen-plus
```

**Spring AI Alibaba（原生 DashScope）**：
```properties
spring.ai.dashscope.api-key=${DASHSCOPE_API_KEY}
spring.ai.dashscope.chat.options.model=qwen-plus
```

> 原生 DashScope 配置相比兼容模式能解锁更多 DashScope 特有参数（联网搜索、多模态等）。
