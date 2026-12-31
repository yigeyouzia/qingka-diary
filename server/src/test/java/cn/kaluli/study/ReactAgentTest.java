package cn.kaluli.study;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.event.AgentEvent;
import io.agentscope.core.event.AgentEventType;
import io.agentscope.core.event.AgentResultEvent;
import io.agentscope.core.event.TextBlockDeltaEvent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.Model;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.io.PrintStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * AgentScope 学习示例 V3。一个智能体同时支持完整回答、事件流和增量文本。
 */
public class ReactAgentTest implements AutoCloseable {

    // ==================== 基础配置 ====================

    private static final String AGENT_NAME = "JavaAssistant";

    private static final String MODEL_NAME = "qwen-plus";

    private static final String DEFAULT_BASE_URL =
        "https://dashscope.aliyuncs.com/compatible-mode/v1";

    private static final Path CONFIG_PATH = Path.of(
        System.getProperty("user.home"),
        ".config",
        "kaluli",
        "vision.env"
    );

    // ==================== 提示词 ====================

    private static final String SYSTEM_PROMPT = """
    你是一名资深的 Java 开发工程师和 AI 智能体开发老师。

    回答要求：
    1. 使用中文回答。
    2. 优先解释核心原理。
    3. 尽量结合 Java 代码举例。
    4. 回答简洁，控制在 300 字以内。
    """;

    private static final String USER_PROMPT = """
    请介绍一下什么是 Agent，以及 Agent 和大模型的区别。
    """;

    private final ReActAgent agent;

    /**
     * 从本地配置创建智能体。订阅对话时才发起模型请求。
     *
     * @throws IOException 无法读取本地配置
     */
    public ReactAgentTest() throws IOException {
        this(createModel(loadConfig()));
    }

    /**
     * 供同包练习注入本地模型，复用真实的智能体执行流程。
     *
     * @param model 生成回答的模型
     */
    ReactAgentTest(Model model) {
        this.agent = createAgent(model);
    }

    // ==================== 配置加载 ====================

    /**
     * 读取本地模型配置。
     *
     * @return 百炼配置项
     * @throws IOException 无法读取配置文件
     */
    private static Properties loadConfig() throws IOException {

        Properties properties = new Properties();

        try (Reader reader = Files.newBufferedReader(
            CONFIG_PATH, StandardCharsets.UTF_8)) {

            properties.load(reader);
        }

        return properties;
    }

    // ==================== 创建模型 ====================

    /**
     * 创建百炼兼容模型。
     *
     * @param properties 本地模型配置
     * @return 使用百炼兼容接口的流式模型
     */
    private static OpenAIChatModel createModel(Properties properties) {

        String apiKey = properties.getProperty(
            "DASHSCOPE_API_KEY"
        );

        String baseUrl = properties.getProperty(
            "DASHSCOPE_BASE_URL",
            DEFAULT_BASE_URL
        );

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                "未配置 DASHSCOPE_API_KEY"
            );
        }

        return OpenAIChatModel.builder()
            .modelName(MODEL_NAME)
            .apiKey(apiKey.trim())
            .baseUrl(baseUrl.trim())
            .stream(true)
            .build();
    }

    // ==================== 创建智能体 ====================

    /**
     * 创建 ReActAgent。
     *
     * @param model 用于回答问题的模型
     * @return 当前示例持有的智能体
     */
    private static ReActAgent createAgent(Model model) {

        return ReActAgent.builder()
            .name(AGENT_NAME)
            .sysPrompt(SYSTEM_PROMPT)
            .model(model)
            .toolkit(new Toolkit())
            .build();
    }

    // ==================== 调用智能体 ====================

    /**
     * 订阅时校验问题，避免将空白输入发送给模型。
     *
     * @param question 原始问题
     * @return 去除首尾空白的问题，输入无效时发出错误信号
     */
    private Mono<String> prepareQuestion(String question) {
        return Mono.fromSupplier(() -> {
            if (question == null || question.isBlank()) {
                throw new IllegalArgumentException("用户问题不能为空");
            }
            return question.strip();
        });
    }

    /**
     * 每次订阅发起一次对话。doOnNext 和 doOnError 只观察信号，错误继续传给调用方。
     *
     * @param question 用户问题
     * @return 智能体的最终回答文本
     */
    public Mono<String> chat(String question) {
        return prepareQuestion(question)
            .doOnNext(input -> System.out.println("[1] 用户输入校验通过"))
            // agent.call 返回 Mono<Msg>，flatMap 将消息交给后续操作。
            .flatMap(agent::call)
            .switchIfEmpty(Mono.error(() -> new IllegalStateException("智能体没有返回消息")))
            .doOnNext(msg -> System.out.println("[2] 已收到智能体消息"))
            // map 将 Msg 转为 String，随后清理文本首尾空白。
            .map(Msg::getTextContent)
            .map(String::strip)
            .doOnNext(text -> System.out.println("[3] 回答长度：" + text.length()))
            .doOnError(error -> System.err.println("[ERROR] 调用失败：" + error.getClass().getSimpleName()));
    }

    // ==================== 流式智能体调用 ====================

    /**
     * 一次订阅发起一次对话。一个问题对应多个生命周期事件。
     *
     * @param question 用户问题
     * @return 从智能体启动到结束的完整事件流
     */
    public Flux<AgentEvent> streamEvents(String question) {
        return prepareQuestion(question)
            .flatMapMany(agent::streamEvents);
    }

    /**
     * 提取实时文本。保留增量中的空格、缩进和换行，跳过已聚合的最终消息。
     *
     * @param question 用户问题
     * @return 按生成顺序到达的文本片段
     */
    public Flux<String> streamChat(String question) {
        return streamEvents(question)
            .ofType(TextBlockDeltaEvent.class)
            .map(TextBlockDeltaEvent::getDelta);
    }

    /**
     * 在同一次订阅中展示各个阶段并取得最终消息。等到事件流结束才关闭本轮对话，
     * 避免取到 AgentResultEvent 后提前取消后续的 AgentEndEvent。
     *
     * @param question 用户问题
     * @param out 展示阶段和增量回答的输出流
     * @return 智能体汇总的最终消息，调用方无需再次请求模型
     */
    public Mono<Msg> printStream(String question, PrintStream out) {
        // 每次订阅单独计数，复用智能体时不会累加上一轮的片段。
        return Mono.defer(() -> {
            AtomicInteger fragments = new AtomicInteger();
            return streamEvents(question)
                .doOnNext(event -> printStage(event, out, fragments))
                .ofType(AgentResultEvent.class)
                .map(AgentResultEvent::getResult)
                .singleOrEmpty()
                .switchIfEmpty(Mono.error(() -> new IllegalStateException("事件流缺少最终消息")));
        }).doOnError(error -> out.println("\n[调用失败] " + error.getClass().getSimpleName()));
    }

    /**
     * 根据实际事件打印阶段。只输出回答的增量文本，不输出思考内容、工具参数或结果。
     *
     * @param event 当前智能体事件
     * @param out 控制台或测试输出流
     * @param fragments 当前文本块已收到的增量片段数
     */
    private static void printStage(AgentEvent event, PrintStream out, AtomicInteger fragments) {
        if (event instanceof TextBlockDeltaEvent delta) {
            fragments.incrementAndGet();
            out.print(delta.getDelta());
            out.flush();
            return;
        }

        String stage = switch (event.getType()) {
            case AGENT_START -> "智能体启动";
            case MODEL_CALL_START -> "开始调用模型";
            case THINKING_BLOCK_START -> "模型开始思考";
            case THINKING_BLOCK_END -> "模型思考结束";
            case TOOL_CALL_START -> "开始生成工具请求";
            case TOOL_CALL_END -> "工具请求生成完毕";
            case TOOL_RESULT_START -> "开始接收工具结果";
            case TOOL_RESULT_END -> "工具结果接收完毕";
            case TEXT_BLOCK_START -> "开始输出文本";
            case TEXT_BLOCK_END -> "文本输出结束";
            case MODEL_CALL_END -> "模型调用结束";
            case AGENT_RESULT -> "已收到最终消息";
            case AGENT_END -> "智能体结束";
            default -> null;
        };
        if (stage != null) {
            if (event.getType() == AgentEventType.TEXT_BLOCK_END) {
                out.printf("%n[增量统计] TextBlockDeltaEvent × %d%n", fragments.getAndSet(0));
            }
            out.printf("[%s] %s%n", stage, event.getClass().getSimpleName());
        }
    }

    /** 释放当前示例持有的智能体资源。 */
    @Override
    public void close() {
        agent.close();
    }
}
