# 常见问题与故障排查

## Maven 构建相关

### Q1：`mvn compile` 执行极慢，卡在下载依赖

**原因**：使用了不存在的版本号，Maven 在所有仓库轮询 404，每次超时等几十秒。

**检查**：确认 `pom.xml` 中的版本号如下：
```xml
<spring-boot.version>3.3.5</spring-boot.version>
<spring-ai.version>1.1.2</spring-ai.version>
<spring-ai-alibaba.version>1.1.2.2</spring-ai-alibaba.version>
```

不要使用 `1.0.0`、`1.0.0.M2`、`1.1.0-SNAPSHOT` 等不存在于 Maven Central 的版本。

---

### Q2：构建时出现大量 404，镜像仓库拦截

**原因**：`~/.m2/settings.xml` 中配置了 `<mirrorOf>*</mirrorOf>`，阿里云镜像接管了所有请求，但它不包含 Spring Milestones 仓库的内容。

**解决**：
```xml
<!-- ~/.m2/settings.xml -->
<mirrors>
  <mirror>
    <id>aliyun</id>
    <url>https://maven.aliyun.com/repository/public</url>
    <mirrorOf>central</mirrorOf>  <!-- ✅ 只代理 central，不要用 * -->
  </mirror>
</mirrors>
```

---

### Q3：编译时 Maven 使用 JDK 8，但项目需要 JDK 17

**症状**：出现类似 `source level 1.8` 或 `records/sealed classes not supported` 的错误。

**解决**：
```bash
# 临时指定 JDK 17
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-17.jdk/Contents/Home \
PATH=$JAVA_HOME/bin:$PATH \
mvn compile

# 或永久设置（~/.zshrc 或 ~/.bash_profile）
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-17.jdk/Contents/Home
```

---

### Q4：`spring-ai-transformers-spring-boot-starter` 触发 500MB 下载

**原因**：该依赖会自动下载 ONNX Runtime 和本地 Embedding 模型文件（>500MB）。

**解决**：本项目已移除该依赖。RAG 演示改为使用 OpenAI 远程 Embedding 接口，不需要本地模型。

---

## Spring AI API 相关

### Q5：`InMemoryChatMemory` 找不到（编译报错）

**原因**：Spring AI 1.1.x 将 Memory API 重构，`InMemoryChatMemory` 已拆分为：
- `InMemoryChatMemoryRepository`（存储层）
- `MessageWindowChatMemory`（管理层，带滑动窗口）

**修复**：
```java
// ❌ 旧写法（1.0.x）
ChatMemory memory = new InMemoryChatMemory();

// ✅ 新写法（1.1.x）
ChatMemory memory = MessageWindowChatMemory.builder()
    .chatMemoryRepository(new InMemoryChatMemoryRepository())
    .maxMessages(20)
    .build();
```

---

### Q6：`QuestionAnswerAdvisor` 找不到（编译报错）

**原因**：Spring AI 1.1.x 将 `QuestionAnswerAdvisor` 迁移到子模块 `spring-ai-advisors-vector-store`。

**修复**：
1. 在 `pom.xml` 中添加依赖：
```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-advisors-vector-store</artifactId>
</dependency>
```

2. 更新 import：
```java
// ❌ 旧 import
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;

// ✅ 新 import（1.1.x）
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
```

---

### Q7：`spring-ai-openai-spring-boot-starter` 找不到

**原因**：Spring AI 1.1.x 将所有模型 Starter 重命名。

**修复**：
```xml
<!-- ❌ 旧名称（1.0.x） -->
<artifactId>spring-ai-openai-spring-boot-starter</artifactId>

<!-- ✅ 新名称（1.1.x） -->
<artifactId>spring-ai-starter-model-openai</artifactId>
```

其他模型 Starter 新名称：
- `spring-ai-starter-model-anthropic`（Claude）
- `spring-ai-starter-model-ollama`（Ollama 本地模型）
- `spring-ai-starter-model-google-genai`（Gemini）

---

## 运行时相关

### Q8：启动后没有任何输出

**原因**：演示默认关闭（避免启动时触发 API 调用消耗 Token）。

**解决**：需要通过属性开启：
```bash
# 方式一：命令行参数
mvn spring-boot:run -pl spring-ai-demo -Ddemo.run.enabled=true

# 方式二：application.properties
demo.run.enabled=true
```

---

### Q9：API Key 未配置，出现 401 / authentication error

**Spring AI 模块**：
```bash
export OPENAI_API_KEY=your-openai-api-key
# 或使用 DashScope 兼容模式
export OPENAI_API_KEY=your-dashscope-api-key
# 并在 application.properties 中取消 DashScope 兼容模式的注释
```

**Alibaba AI 模块**：
```bash
export DASHSCOPE_API_KEY=your-dashscope-api-key
# 申请地址：https://dashscope.console.aliyun.com/
```

---

### Q10：`ReactAgent` 类找不到

**原因**：`ReactAgent` 来自 `spring-ai-alibaba-starter-dashscope`，确认 alibaba-ai-demo 模块的 pom.xml 中包含此依赖：

```xml
<dependency>
    <groupId>com.alibaba.cloud.ai</groupId>
    <artifactId>spring-ai-alibaba-starter-dashscope</artifactId>
    <version>${spring-ai-alibaba.version}</version>
</dependency>
```

正确的 import：
```java
import com.alibaba.cloud.ai.agent.ReactAgent;
```

---

### Q11：`StateGraph` / `OverAllState` 类找不到

**原因**：StateGraph 在单独的 `spring-ai-alibaba-graph-core` 模块中。

**修复**：
```xml
<dependency>
    <groupId>com.alibaba.cloud.ai</groupId>
    <artifactId>spring-ai-alibaba-graph-core</artifactId>
</dependency>
```

---

## 性能建议

| 场景 | 建议 |
|---|---|
| 开发/测试 | 使用 `qwen-turbo`（速度最快，成本最低） |
| 生产环境 | 使用 `qwen-plus`（均衡），复杂任务用 `qwen-max` |
| 长对话 RAG | 使用 `qwen-long`（支持 1M context） |
| 高并发 | 启用 Spring AI 的异步/流式 API，避免阻塞线程 |
