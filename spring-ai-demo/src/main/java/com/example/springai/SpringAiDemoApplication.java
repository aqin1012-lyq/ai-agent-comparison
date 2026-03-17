package com.example.springai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring AI Demo 启动类
 *
 * <h2>项目结构说明</h2>
 * <pre>
 * spring-ai-demo/
 * ├── chat/          → 01. 基础对话：ChatClient 用法
 * ├── functioncalling/ → 02. 工具调用：@Tool 注解 & ToolCallback 接口原理
 * ├── react/         → 03. ReAct Agent：手动实现 Reason+Act 循环
 * ├── memory/        → 04. 对话记忆：ChatMemory 实现原理
 * ├── rag/           → 05. RAG：QuestionAnswerAdvisor 检索增强
 * └── config/        → 配置类
 * </pre>
 *
 * <h2>运行方式</h2>
 * <pre>
 * # 设置 API Key
 * export OPENAI_API_KEY=your-key
 * # 启动
 * mvn spring-boot:run -pl spring-ai-demo
 * </pre>
 */
@SpringBootApplication
public class SpringAiDemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringAiDemoApplication.class, args);
    }
}
