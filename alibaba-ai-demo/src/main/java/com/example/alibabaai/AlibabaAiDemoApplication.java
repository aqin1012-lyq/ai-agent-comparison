package com.example.alibabaai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring AI Alibaba Demo 启动类
 *
 * <h2>项目结构说明</h2>
 * <pre>
 * alibaba-ai-demo/
 * ├── chat/        → 01. 基础对话：兼容 Spring AI 的 ChatClient
 * ├── agent/       → 02. ReactAgent：内置 ReAct 循环（核心差异点）
 * ├── graph/       → 03. StateGraph：基于 DAG 的工作流引擎
 * ├── multiagent/  → 04. 多智能体：Agent 间协作与通信
 * └── config/      → 配置类
 * </pre>
 *
 * <h2>与 Spring AI 的架构层次关系</h2>
 * <pre>
 * Spring AI Alibaba
 *   └── 扩展自 Spring AI（完全兼容）
 *       └── 额外提供：
 *           ├── DashScope 模型集成（通义千问等）
 *           ├── ReactAgent（显式 ReAct 循环）
 *           ├── StateGraph（DAG 工作流）
 *           └── Multi-Agent 协作框架
 * </pre>
 *
 * <h2>运行方式</h2>
 * <pre>
 * export DASHSCOPE_API_KEY=your-key
 * mvn spring-boot:run -pl alibaba-ai-demo
 * </pre>
 */
@SpringBootApplication
public class AlibabaAiDemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(AlibabaAiDemoApplication.class, args);
    }
}
