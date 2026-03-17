package com.example.springai.rag;

import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 【Spring AI】05. RAG（检索增强生成）演示
 *
 * <h2>RAG 流程</h2>
 * <pre>
 * ┌──────────── 离线阶段（构建知识库）────────────┐
 * │                                              │
 * │  原始文档（PDF/TXT/Web）                      │
 * │      │ DocumentReader                        │
 * │      ▼                                       │
 * │  List<Document>（分块后的文本片段）            │
 * │      │ EmbeddingModel                        │
 * │      ▼                                       │
 * │  向量（float[]）                              │
 * │      │                                       │
 * │      ▼                                       │
 * │  VectorStore（向量数据库）← 存储              │
 * └──────────────────────────────────────────────┘
 *
 * ┌──────────── 在线阶段（检索增强生成）──────────┐
 * │                                              │
 * │  用户问题                                     │
 * │      │ EmbeddingModel                        │
 * │      ▼                                       │
 * │  问题向量                                     │
 * │      │ VectorStore.similaritySearch()        │
 * │      ▼                                       │
 * │  TopK 相关文档片段                            │
 * │      │ QuestionAnswerAdvisor（Advisor 注入）  │
 * │      ▼                                       │
 * │  增强后的 Prompt = 检索到的上下文 + 原始问题    │
 * │      │ ChatModel                             │
 * │      ▼                                       │
 * │  最终答案（基于知识库，而非训练数据）           │
 * └──────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>Spring AI 1.1.x 包路径变更</h2>
 * <pre>
 * 1.0.x: org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor
 * 1.1.x: org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor
 * </pre>
 *
 * <h2>VectorStore 实现对比</h2>
 * <pre>
 * SimpleVectorStore    → 纯内存，余弦相似度，适合演示（本示例使用）
 * PgVectorStore        → PostgreSQL pgvector 扩展，生产推荐
 * RedisVectorStore     → Redis Stack
 * ChromaVectorStore    → Chroma 向量数据库
 * MilvusVectorStore    → Milvus 分布式向量数据库
 * </pre>
 */
@Component
public class RagDemo {

    private final ChatClient chatClient;
    private final EmbeddingModel embeddingModel;

    public RagDemo(ChatClient chatClient, EmbeddingModel embeddingModel) {
        this.chatClient = chatClient;
        this.embeddingModel = embeddingModel;
    }

    public void demoRag() {
        PrintUtils.printSection("Spring AI - RAG（检索增强生成）");

        // ── Step 1：构建知识库 ──
        PrintUtils.printStep(1, "构建知识库（Document → Embedding → VectorStore）");

        VectorStore vectorStore = SimpleVectorStore.builder(embeddingModel).build();

        List<Document> documents = List.of(
                new Document("Spring AI 是 Spring 官方推出的 AI 集成框架，版本 1.1 于 2025 年发布。" +
                        "它提供了统一的 ChatClient API，可以接入 OpenAI、Claude、Ollama 等多种模型。"),
                new Document("Spring AI Alibaba 是阿里云基于 Spring AI 扩展的 AI 框架，" +
                        "深度集成了阿里云 DashScope 服务，并提供了 ReactAgent、StateGraph 等企业级能力。"),
                new Document("ChatClient 是 Spring AI 的高层对话 API，通过 Advisor 拦截链支持 Memory、RAG、Logging 等功能。" +
                        "ChatModel 是底层接口，直接与具体模型通信。"),
                new Document("Function Calling 是让 LLM 调用外部工具的机制。" +
                        "Spring AI 通过 @Tool 注解简化工具定义，ToolCallingManager 自动处理调用循环。"),
                new Document("向量数据库（VectorStore）用于存储文本的向量表示，支持相似度检索。" +
                        "Spring AI 支持 PgVector、Redis、Chroma、Milvus 等多种向量存储后端。")
        );

        vectorStore.add(documents);
        System.out.printf("  >> 已向量化并存入 %d 个文档片段%n", documents.size());

        // ── Step 2：使用 QuestionAnswerAdvisor 进行 RAG ──
        PrintUtils.printStep(2, "RAG 检索增强问答（通过 QuestionAnswerAdvisor）");

        // Spring AI 1.1.x：QuestionAnswerAdvisor 包路径迁移到 advisor.vectorstore 子包
        // SearchRequest 1.1.x 改为 builder() 模式，废弃了 defaults() / query() 静态方法
        var ragAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(SearchRequest.builder().topK(3).build())
                .build();

        String[] questions = {
                "Spring AI 和 Spring AI Alibaba 有什么区别？",
                "ChatClient 和 ChatModel 各自的作用是什么？",
                "@Tool 注解的作用是什么？"
        };

        for (String question : questions) {
            String answer = chatClient.prompt()
                    .user(question)
                    .advisors(ragAdvisor)
                    .call()
                    .content();
            System.out.printf("%n  问: %s%n  答: %s%n", question, answer);
        }

        // ── Step 3：直接查看相似度检索结果 ──
        PrintUtils.printStep(3, "直接查看相似度检索结果（不经过 LLM）");
        var results = vectorStore.similaritySearch(
                SearchRequest.builder().query("Spring AI 框架的特点").topK(2).build());
        results.forEach(doc ->
                System.out.printf("  [相关度: %.4f] %s...%n",
                        doc.getScore(),
                        doc.getText().substring(0, Math.min(60, doc.getText().length()))));
    }
}
