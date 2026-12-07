# 构建 AI 智能体

本项目采用**配置驱动**的方式构建智能体：编写一份 YAML 配置并注册到 `application.yml`，应用启动时会自动完成「API 客户端 → ChatModel → 工具 → Agent → 工作流 → Runner」的装配，生成一个可对话的智能体。

一份配置对应一个智能体应用，顶层结构固定为：

```yaml
ai:
  agent:
    config:
      tables:
        <配置键>:
          app-name: <应用名>
          agent: <智能体标识>
          module: <模块配置>
```

## 1. 新增并注册配置文件

在 `ai-agent-scaffold-app/src/main/resources/agent/` 下新建 YAML，例如 `my-agent.yml`，然后在 `application.yml` 中引入：

```yaml
spring:
  config:
    import:
      - classpath:agent/my-agent.yml
```

`tables` 下的配置键只是配置标识，可自定义，与 `app-name` 无关，但同一份配置中不能重复。可以同时引入多个文件，`tables` 会合并；不同文件里的配置键不要重复。仓库中已有的示例：

- `agent/only-one-agent.yml`：单智能体 + MCP 工具
- `agent/test-agent.yml`：顺序工作流（写代码 → 评审 → 重构）
- `agent/parallel_research_app.yml`：并行 + 顺序组合工作流

## 2. 最小示例

```yaml
ai:
  agent:
    config:
      tables:
        myAgent:
          app-name: myAgent
          agent:
            agent-id: 200001
            agent-name: 我的智能体
            agent-desc: 一个演示用的问答智能体
          module:
            ai-api:
              base-url: https://api.deepseek.com
              api-key: ${DEEPSEEK_API_KEY}
            chat-model:
              model-name: deepseek-flash
              thinking-level: high
            agents:
              - name: MyAgent
                description: 通用问答助手
                instruction: |
                  你是一个乐于助人的中文助手，请用简洁的语言回答用户问题。
                output-key: answer
            runner:
              agent-name: MyAgent
```

启动后，`agent-id` 就是对话接口使用的智能体标识。

## 3. 配置说明

### 3.1 应用与标识

| 字段 | 说明 |
| --- | --- |
| `app-name` | 应用名，作为 ADK Runner 的 `appName`，不同应用之间会话隔离，必须唯一 |
| `agent.agent-id` | 智能体业务 ID，对话时使用；必须全局唯一，装配后按该 ID 注册 |
| `agent.agent-name` | 智能体展示名称 |
| `agent.agent-desc` | 智能体描述 |

### 3.2 模型接入

`module.ai-api`：OpenAI 兼容接口的连接信息。

| 字段 | 说明 |
| --- | --- |
| `base-url` | 接口地址，如 `https://api.deepseek.com` |
| `api-key` | 密钥，建议使用 `${ENV_NAME}` 从环境变量注入 |
| `completions-path` | 对话路径，默认 `/v1/chat/completions` |
| `embeddings-path` | 向量路径，默认 `/v1/embeddings` |

`module.chat-model`：模型本身的能力配置。

| 字段 | 说明 |
| --- | --- |
| `model-name` | 模型名称，如 `deepseek-flash` |
| `thinking-level` | 思考强度：`disabled` / `low` / `medium` / `high` / `max`，默认 `high`；`disabled` 会关闭思考模式 |
| `tool-mcp-list` | MCP 工具列表，见 3.3 |
| `tool-skills-list` | Skills 工具列表，见 3.3 |
| `tool-adk-list` | 谷歌 ADK 原生工具，见 3.3 |
| `other-tool` | 内置本地工具开关，见 3.3 |
| `rag` | 知识库检索配置，见 3.3 |

### 3.3 工具配置

#### MCP 工具（`tool-mcp-list`）

每个列表项三选一：`sse`、`stdio`、`local`。

```yaml
tool-mcp-list:
  # 远程 SSE 服务
  - sse:
      name: baidu-search
      base-uri: https://appbuilder.baidu.com
      sse-endpoint: /v2/ai_search/mcp
      api-key: ${BAIDU_QIANFAN_KEY}
      api-key-location: header        # header / query
      authorization-header-name: Authorization
      api-key-query-param: api_key    # location=query 时的参数名
      api-key-prefix: "Bearer "       # 不配置时 header 默认 "Bearer "，query 无前缀
      request-timeout: 50000
    # 该 MCP 服务中需要忽略的可选参数（模型自动填充会导致服务端报错时使用）
    ignored-parameters:
      - model

  # 本地命令行进程（Node/Python/jar/可执行文件等）
  - stdio:
      name: my-stdio-mcp
      request-timeout: 3000
      server-parameters:
        command: npx
        args:
          - -y
          - "@modelcontextprotocol/server-filesystem"
        env:
          SOME_KEY: some-value

  # Spring 容器中的本地 ToolCallbackProvider Bean
  - local:
      name: myToolCallbackProvider
```

`local` 指向一个实现 `ToolCallbackProvider` 的 Spring Bean 名称。

#### Skills（`tool-skills-list`）

```yaml
tool-skills-list:
  - type: directory          # directory / resource
    path: classpath:/skills
```

#### ADK 原生工具（`tool-adk-list`）

先提供一个 Spring Bean，方法用 ADK 注解声明：

```java
import com.google.adk.tools.Annotations;

@Service("myTestAdkTool")
public class MyTestAdkTool {

    @Annotations.Schema(name = "multiply", description = "两个数相乘工具")
    public int multiply(
            @Annotations.Schema(name = "num1", description = "第一个数") int num1,
            @Annotations.Schema(name = "num2", description = "第二个数") int num2) {
        return num1 * num2;
    }
}
```

再在配置中引用 Bean 名称和要暴露的方法名：

```yaml
tool-adk-list:
  - adk-tool-instance-name: myTestAdkTool
    tool-names:
      - multiply
```

#### 内置本地工具（`other-tool`）

内置工具默认全部关闭，按智能体形态开启：

```yaml
other-tool:
  # 工作目录：推荐按会话隔离
  workspace-root: ./data/agent-workspaces   # {workspaceRoot}/{agentId}/{userId}/{sessionId}
  workspace: ./data/agent-workspace         # 未配置 workspace-root 时使用，所有会话共享

  # 文件 / 搜索 / 命令类工具
  file-system-tools: false
  grep-tool: false
  glob-tool: false
  list-directory-tool: false
  shell-tool: false
  # 开启 Shell 时生产环境建议清理继承的环境变量，并显式保留 PATH/HOME 等
  shell-clean-environment: false
  # shell-environment:
  #   PATH: /usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
  #   HOME: /tmp
  #   LANG: C.UTF-8

  # 任务进度与记忆
  todo-write-tool: false
  auto-memory-tool: false
  memories-root: ./data/agent-memories      # {memoriesRoot}/{agentId}/{userId}

  # 工具调用日志（不是工具，是 ToolCallback 装饰器）
  tool-call-listeners: false

  # Claude 风格 Task / TaskOutput 子代理工具
  subagent-tool: false
  # subagent-definitions:
  #   - classpath:/agent/my-researcher.md
  # subagent-skills-directories:
  #   - classpath:/skills
```

> `shell-tool` 只能在 Docker/沙箱等隔离环境中对公网用户开放，不要把宿主机 Shell 暴露出去。

#### RAG 知识库（`rag`）

```yaml
rag:
  mode: tool                       # none / tool / always / hybrid
  vector-store-name: agentKnowledgeVectorStore   # Spring 容器中的 VectorStore Bean 名称
  tool-name: search_knowledge_base
  tool-description: 检索企业知识库，返回相关片段
  top-k: 5
  similarity-threshold: 0.7
  max-content-length: 4000
  # 仅 hybrid 生效
  supplement-top-k: 8
  supplement-similarity-threshold: -1    # 小于 0 表示复用 similarity-threshold
  max-supplement-calls: 1
  supplement-tool-name: search_knowledge_base_more
  supplement-tool-description: 当已有资料不足时才调用，不要重复检索
```

| mode | 行为 |
| --- | --- |
| `none` | 不启用 RAG |
| `tool` | 注册检索工具，由模型决定是否调用 |
| `always` | 不注册工具，每轮提问前自动检索并注入系统提示词 |
| `hybrid` | 先预检索注入上下文，同时注册受控的补充检索工具 |

启用 RAG 时 `vector-store-name` 必填。

### 3.4 定义智能体（`agents`）

`agents` 是 LlmAgent 列表，每个元素既可以是独立对话入口，也可以作为工作流中的子智能体。

| 字段 | 说明 |
| --- | --- |
| `name` | 智能体名称，全局唯一，工作流通过它引用 |
| `description` | 智能体描述，供其他智能体/路由判断使用 |
| `instruction` | 系统提示词；支持 `{stateKey}` 占位符，由会话状态注入 |
| `output-key` | 最终回答写入会话状态的键名，供下游智能体的 `{key}` 引用 |
| `disabled-tools` | 当前智能体不使用的工具名列表；不配置表示使用全部已装配工具 |

> 工具是 `chat-model` 级别统一装配的，`agents` 下的所有智能体默认拿到同一套工具；
> 需要差异化时用 `disabled-tools` 按工具名裁剪。

顺序工作流中，上游智能体的输出通过 `output-key` 写入状态，下游在 `instruction` 中用 `{key}` 引用：

```yaml
agents:
  - name: Writer
    instruction: 根据用户需求编写代码。
    output-key: generated_code

  - name: Reviewer
    instruction: |
      请评审下面的代码：
      {generated_code}
    output-key: review_comments
```

### 3.5 编排工作流（`agent-workflows`，可选）

不配置工作流时，`runner.agent-name` 直接指向单个智能体。需要多智能体协作时，用 `agent-workflows` 编排：

```yaml
agent-workflows:
  # 并行：三个研究智能体同时执行
  - type: parallel
    name: ParallelWebResearchAgent
    description: 并行检索多个主题
    sub-agents:
      - RenewableEnergyResearcher
      - EVResearcher
      - CarbonCaptureResearcher

  # 顺序：先并行研究，再汇总
  - type: sequential
    name: ResearchAndSynthesisPipeline
    description: 并行研究后汇总成报告
    sub-agents:
      - ParallelWebResearchAgent
      - SynthesisAgent

  # 循环：最多执行 3 轮（max-iterations，仅 loop 生效）
  - type: loop
    name: LoopAgent
    description: 循环直到满足退出条件
    max-iterations: 3
    sub-agents:
      - Writer
      - Reviewer
```

规则：

- `type` 取值：`sequential`（顺序）、`parallel`（并行）、`loop`（循环）。
- `sub-agents` 填智能体 `name` 或**已定义的**工作流 `name`。
- `agents` 与 `agent-workflows` 的 `name` 共用一个命名空间，不能重复。
- 所有 `agents` 会先装配完成；工作流之间按 `agent-workflows` 列表顺序装配，因此被其他工作流引用的工作流必须排在前面。
- 子智能体名称必须精确匹配；匹配不到的名称会被**静默跳过**，工作流仍会装配成功，请以启动日志为准。

### 3.6 指定入口（`runner`）

```yaml
runner:
  agent-name: ResearchAndSynthesisPipeline   # 入口智能体或工作流名称
  plugin-name-list:                          # 可选，Spring Bean 名称
    - myLogPlugin
```

`agent-name` 必须存在于 `agents` 或 `agent-workflows` 的 `name` 中，否则装配失败。

## 4. 装配校验

应用启动时会自动装配所有 `tables`，可关注以下信息：

- 启动日志 `Ai Agent 智能体装配操作 - ...` 表示装配链路执行。
- 日志 `智能体[xxx] 最终工具列表: [...]` 用于确认每个智能体实际拿到的工具。
- `disabled-tools` 中写了但未匹配到任何工具时，会输出告警，通常是工具名拼写错误。
- 装配失败（如 RAG 缺少 `vector-store-name`、`runner.agent-name` 不存在、ADK 工具重名）会直接抛出异常并中断启动。

确认装配完成后，用配置里的 `agent-id` 发起对话即可。装配只在应用启动时执行一次，修改配置后需要重启应用。
