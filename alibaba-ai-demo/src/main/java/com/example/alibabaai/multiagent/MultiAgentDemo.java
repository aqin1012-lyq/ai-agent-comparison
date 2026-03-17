package com.example.alibabaai.multiagent;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;

/**
 * 【Spring AI Alibaba】04. 多智能体协作演示
 *
 * <h2>什么是多智能体（Multi-Agent）</h2>
 * 将复杂任务分解给多个专业 Agent 协作完成，每个 Agent 有独立的：
 * - 角色定义（System Prompt）
 * - 工具集合
 * - 决策逻辑
 *
 * <h2>Spring AI Alibaba 中多智能体的实现方式</h2>
 * 多智能体通过 StateGraph 的多个节点来实现，每个节点就是一个独立 Agent。
 * Agent 间通过 OverAllState（共享状态）传递信息。
 *
 * <pre>
 * 多智能体协作模式（本示例：研究报告生成）：
 *
 *   START
 *     │
 *     ▼
 *  [Planner Agent]   ← 规划 Agent：分析需求，制定研究计划
 *     │
 *     ▼
 *  [Researcher Agent] ← 研究 Agent：执行检索，收集信息
 *     │
 *     ▼
 *  [Writer Agent]    ← 写作 Agent：基于研究结果撰写报告
 *     │
 *     ▼
 *  [Reviewer Agent]  ← 审查 Agent：检查质量，决定是否需要修改
 *     │
 *   (条件边)
 *    ├── 质量不足 → [Writer Agent]（重写）
 *    └── 质量达标 → END
 * </pre>
 *
 * <h2>与 Spring AI 的对比</h2>
 * Spring AI 没有内置多智能体框架，需要开发者手动编排 Agent 之间的调用顺序。
 * Spring AI Alibaba 通过 StateGraph 原生支持多 Agent 编排，
 * 条件边可以实现 Agent 间的反馈循环（如质量不足则重写）。
 */
@Component
public class MultiAgentDemo {

    private final ChatClient chatClient;

    public MultiAgentDemo(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * 演示：多智能体协作生成研究报告
     * 四个 Agent 各司其职：规划 → 研究 → 写作 → 审查（含反馈循环）
     */
    public void demoMultiAgentCollaboration() throws GraphStateException {
        PrintUtils.printSection("Spring AI Alibaba - 多智能体协作（Multi-Agent）");
        PrintUtils.printStep(1, "构建多智能体协作图：Planner → Researcher → Writer → Reviewer");

        int[] revisionCount = {0};  // 修改次数计数器

        StateGraph graph = new StateGraph(
                KeyStrategy.builder()
                        .addStrategy("topic",           KeyStrategy.REPLACE)
                        .addStrategy("plan",            KeyStrategy.REPLACE)
                        .addStrategy("research",        KeyStrategy.REPLACE)
                        .addStrategy("draft",           KeyStrategy.REPLACE)
                        .addStrategy("review",          KeyStrategy.REPLACE)
                        .addStrategy("final_report",    KeyStrategy.REPLACE)
                        .addStrategy("revision_needed", KeyStrategy.REPLACE)
                        .build()
        );

        // ── Agent 1：规划 Agent ──
        NodeAction plannerAgent = state -> {
            String topic = (String) state.value("topic").orElse("");
            System.out.println("\n  [Planner Agent] 正在制定研究计划...");
            String plan = chatClient.prompt()
                    .system("你是一个研究规划专家。请为给定主题制定简洁的3步研究计划，每步一行。")
                    .user("研究主题：" + topic)
                    .call().content();
            System.out.println("  [Planner Agent] 计划制定完成");
            return Map.of("plan", plan);
        };

        // ── Agent 2：研究 Agent ──
        NodeAction researcherAgent = state -> {
            String topic = (String) state.value("topic").orElse("");
            String plan  = (String) state.value("plan").orElse("");
            System.out.println("\n  [Researcher Agent] 正在收集信息...");
            String research = chatClient.prompt()
                    .system("你是一个专业研究员。请根据研究计划收集关键信息和数据要点。")
                    .user("研究主题：" + topic + "\n研究计划：\n" + plan + "\n请提供关键发现（3-5个要点）")
                    .call().content();
            System.out.println("  [Researcher Agent] 信息收集完成");
            return Map.of("research", research);
        };

        // ── Agent 3：写作 Agent ──
        NodeAction writerAgent = state -> {
            String topic    = (String) state.value("topic").orElse("");
            String research = (String) state.value("research").orElse("");
            String review   = (String) state.value("review").orElse("");
            System.out.println("\n  [Writer Agent] 正在撰写报告" +
                    (revisionCount[0] > 0 ? "（第" + revisionCount[0] + "次修改）" : "") + "...");
            String userPrompt = review.isEmpty()
                    ? "研究主题：" + topic + "\n研究发现：\n" + research + "\n请撰写一份简短的研究报告（200字以内）"
                    : "原报告需要修改，审查意见：" + review + "\n请根据意见重新撰写报告";
            String draft = chatClient.prompt()
                    .system("你是一个专业的报告写作专家。请用清晰专业的语言撰写报告。")
                    .user(userPrompt)
                    .call().content();
            System.out.println("  [Writer Agent] 报告撰写完成");
            return Map.of("draft", draft, "review", "");  // 清空旧审查意见
        };

        // ── Agent 4：审查 Agent ──
        NodeAction reviewerAgent = state -> {
            String draft = (String) state.value("draft").orElse("");
            System.out.println("\n  [Reviewer Agent] 正在审查报告质量...");
            String review = chatClient.prompt()
                    .system("你是一个严格的报告审查专家。评估报告质量，如果达标输出'APPROVED'，否则输出'REVISE:'加上修改意见。")
                    .user("请审查以下报告：\n" + draft)
                    .call().content();
            boolean approved = review.toUpperCase().contains("APPROVED");
            System.out.println("  [Reviewer Agent] 审查结果: " + (approved ? "✅ 通过" : "⚠️ 需修改"));
            Map<String, Object> result = Map.of(
                    "review", review,
                    "revision_needed", String.valueOf(!approved),
                    "final_report", approved ? draft : ""
            );
            if (!approved) revisionCount[0]++;
            return result;
        };

        // ── 构建图 ──
        graph.addNode("planner",    AsyncNodeAction.node_async(plannerAgent));
        graph.addNode("researcher", AsyncNodeAction.node_async(researcherAgent));
        graph.addNode("writer",     AsyncNodeAction.node_async(writerAgent));
        graph.addNode("reviewer",   AsyncNodeAction.node_async(reviewerAgent));

        graph.addEdge(START,        "planner");
        graph.addEdge("planner",    "researcher");
        graph.addEdge("researcher", "writer");
        graph.addEdge("writer",     "reviewer");

        // 条件边：审查通过 → END；审查不通过 → 返回 writer 修改（最多1次）
        graph.addConditionalEdges("reviewer",
                AsyncEdgeAction.edge_async(state -> {
                    String needed = (String) state.value("revision_needed").orElse("false");
                    return (needed.equals("true") && revisionCount[0] <= 1) ? "revise" : "done";
                }),
                Map.of("revise", "writer", "done", END)
        );

        CompiledGraph compiledGraph = graph.compile();

        // ── 执行 ──
        PrintUtils.printStep(2, "启动多智能体协作：研究主题「Spring AI Alibaba 的核心优势」");

        Optional<OverAllState> result = compiledGraph.invoke(
                Map.of("topic", "Spring AI Alibaba 相比 Spring AI 的核心优势")
        );

        result.ifPresent(state -> {
            PrintUtils.printStep(3, "最终研究报告");
            String finalReport = (String) state.value("final_report").orElse(
                    (String) state.value("draft").orElse("未生成报告"));
            System.out.println(finalReport);
            System.out.printf("\n  >> 总修改次数: %d 次%n", revisionCount[0]);
        });

        PrintUtils.printCompare("多智能体 vs Spring AI",
                """
                Spring AI：无内置多智能体框架，需手动串联多个 ChatClient 调用。
                           Agent 间传参需自行管理，无法原生支持反馈循环。
                
                Spring AI Alibaba：StateGraph 原生支持多 Agent 编排，
                                   条件边实现质量不达标时自动返回修改的反馈循环，
                                   OverAllState 提供标准化的 Agent 间状态共享机制。
                """);
    }
}
