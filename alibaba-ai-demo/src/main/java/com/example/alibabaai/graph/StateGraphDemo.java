package com.example.alibabaai.graph;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.GraphRepresentation;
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
 * 【Spring AI Alibaba】03. StateGraph / DAG 工作流演示
 *
 * <h2>StateGraph 是 Spring AI Alibaba 的独有能力</h2>
 * Spring AI 官方没有提供工作流/图编排引擎，Spring AI Alibaba 内置了
 * 基于有向无环图（DAG）的 {@link StateGraph} 引擎。
 *
 * <h2>核心概念</h2>
 * <pre>
 * ┌─────────────────────────────────────────────────────────────┐
 * │  StateGraph 核心组件                                         │
 * │                                                             │
 * │  Node（节点）    → 一个处理单元（可以是 LLM 调用、工具、代码）  │
 * │  Edge（边）      → 节点间的连接，定义执行顺序                  │
 * │  OverAllState   → 贯穿整个 Graph 的共享状态（类似 Context）   │
 * │  ConditionalEdge→ 根据状态动态决定下一个节点（实现分支/循环）   │
 * │  CompiledGraph  → 编译后可执行的图实例                        │
 * └─────────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h2>DAG 工作流 vs ReAct Agent</h2>
 * <pre>
 * ReAct Agent：
 *   - 流程由 LLM 动态决定（不可预知）
 *   - 适合开放性问题，灵活但不可控
 *   - 难以保证执行路径，适合探索型任务
 *
 * StateGraph（DAG）：
 *   - 流程由开发者显式定义（可预知）
 *   - 适合确定性业务流程（审批、数据处理流水线）
 *   - 每个节点的职责清晰，易于测试和监控
 *   - 支持条件分支，实现复杂业务逻辑
 * </pre>
 *
 * <h2>典型应用场景</h2>
 * <ul>
 *   <li>内容审核流水线（分类 → 检测 → 人工审核 → 发布）</li>
 *   <li>客服工单处理（意图识别 → 路由 → 处理 → 回复）</li>
 *   <li>数据 ETL 管道（提取 → 转换 → 验证 → 加载）</li>
 * </ul>
 */
@Component
public class StateGraphDemo {

    private final ChatClient chatClient;

    public StateGraphDemo(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * 演示：客服工单处理 DAG 流水线
     *
     * 流程图：
     * <pre>
     *   START
     *     │
     *     ▼
     *  [classify]    ← 意图分类节点（LLM）
     *     │
     *     ▼ (条件边，根据分类结果路由)
     *    ╱│╲
     *   ╱ │ ╲
     *  ▼  ▼  ▼
     * [技术] [退款] [投诉]   ← 专业处理节点
     *  │    │    │
     *  └────┴────┘
     *         │
     *         ▼
     *      [reply]    ← 生成回复节点（LLM）
     *         │
     *         ▼
     *        END
     * </pre>
     */
    public void demoCustomerServiceGraph() throws GraphStateException {
        PrintUtils.printSection("Spring AI Alibaba - StateGraph（DAG 工作流）");
        PrintUtils.printStep(1, "构建客服工单处理 DAG");

        // 定义全局状态 Schema（1.1.x API：使用 KeyStrategy.builder() + KeyStrategy.REPLACE）
        // 每个 key 对应一个更新策略：REPLACE = 新值覆盖旧值（类似 Map.put）
        StateGraph graph = new StateGraph(
                KeyStrategy.builder()
                        .addStrategy("input",          KeyStrategy.REPLACE)
                        .addStrategy("category",       KeyStrategy.REPLACE)
                        .addStrategy("handler_result", KeyStrategy.REPLACE)
                        .addStrategy("reply",          KeyStrategy.REPLACE)
                        .build()
        );

        // ── 节点定义 ──

        // 节点1：意图分类（LLM 调用）
        NodeAction classifyNode = state -> {
            String input = (String) state.value("input").orElse("");
            System.out.println("  [Node: classify] 正在分类: " + input);
            String category = chatClient.prompt()
                    .user("将以下客服问题分类为：技术问题/退款问题/投诉建议/其他，只输出分类名称。\n问题：" + input)
                    .call().content().trim();
            System.out.println("  [Node: classify] 分类结果: " + category);
            return Map.of("category", category);
        };

        // 节点2a：技术问题处理
        NodeAction techHandler = state -> {
            System.out.println("  [Node: tech_handler] 处理技术问题...");
            return Map.of("handler_result", "技术团队将在24小时内处理，工单号: TEC-" + System.currentTimeMillis());
        };

        // 节点2b：退款问题处理
        NodeAction refundHandler = state -> {
            System.out.println("  [Node: refund_handler] 处理退款申请...");
            return Map.of("handler_result", "退款申请已受理，预计3-5个工作日到账，流水号: REF-" + System.currentTimeMillis());
        };

        // 节点2c：其他问题处理
        NodeAction defaultHandler = state -> {
            System.out.println("  [Node: default_handler] 处理其他问题...");
            return Map.of("handler_result", "您的问题已记录，客服专员将优先跟进");
        };

        // 节点3：生成最终回复（LLM 调用）
        NodeAction replyNode = state -> {
            String handlerResult = (String) state.value("handler_result").orElse("");
            String input = (String) state.value("input").orElse("");
            System.out.println("  [Node: reply] 生成回复...");
            String reply = chatClient.prompt()
                    .system("你是一个专业友善的客服，请根据处理结果生成正式的回复")
                    .user("用户问题：" + input + "\n处理结果：" + handlerResult + "\n请生成完整的客服回复")
                    .call().content();
            return Map.of("reply", reply);
        };

        // ── 构建图 ──
        graph.addNode("classify",        AsyncNodeAction.node_async(classifyNode));
        graph.addNode("tech_handler",    AsyncNodeAction.node_async(techHandler));
        graph.addNode("refund_handler",  AsyncNodeAction.node_async(refundHandler));
        graph.addNode("default_handler", AsyncNodeAction.node_async(defaultHandler));
        graph.addNode("reply",           AsyncNodeAction.node_async(replyNode));

        // 固定边：START → classify
        graph.addEdge(START, "classify");

        // 条件边：classify → 根据 category 路由到不同处理节点
        graph.addConditionalEdges("classify",
                AsyncEdgeAction.edge_async(state -> {
                    String category = (String) state.value("category").orElse("其他");
                    if (category.contains("技术")) return "tech";
                    if (category.contains("退款")) return "refund";
                    return "default";
                }),
                Map.of(
                        "tech",    "tech_handler",
                        "refund",  "refund_handler",
                        "default", "default_handler"
                )
        );

        // 固定边：所有处理节点 → reply
        graph.addEdge("tech_handler",    "reply");
        graph.addEdge("refund_handler",  "reply");
        graph.addEdge("default_handler", "reply");

        // 固定边：reply → END
        graph.addEdge("reply", END);

        // 编译图（校验 DAG 合法性，检测环等）
        CompiledGraph compiledGraph = graph.compile();

        // 打印 DAG 结构（Mermaid 格式，可在 mermaid.live 可视化）
        PrintUtils.printStep(2, "DAG 结构（Mermaid 格式）");
        GraphRepresentation repr = compiledGraph.getGraph(GraphRepresentation.Type.MERMAID, "客服工单处理流程");
        System.out.println(repr.content());

        // ── 执行图 ──
        PrintUtils.printStep(3, "执行 DAG 处理工单");

        String[] tickets = {
                "我的订单付款了但一直显示处理中，页面报错 500",
                "我上周买的商品想申请退款，还在保修期内"
        };

        for (String ticket : tickets) {
            System.out.println("\n  >>> 工单内容: " + ticket);
            Optional<OverAllState> result = compiledGraph.invoke(Map.of("input", ticket));
            result.ifPresent(state -> {
                System.out.println("  分类: " + state.value("category").orElse("未知"));
                System.out.println("  最终回复: " + state.value("reply").orElse("无回复"));
            });
        }
    }
}
