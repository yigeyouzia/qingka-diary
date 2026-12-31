package cn.kaluli.study;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 流式消息练习。运行 main 观察阶段，运行 JUnit 测试核对消息和订阅次数。 */
public class TestMsg {

    private static final String QUESTION = "请用一句话说明 Agent 和 Model 分别负责什么。";

    /**
     * 默认使用模拟模型。显式传入 live 时读取本机配置，调用百炼可能产生费用。
     *
     * @param args 留空运行本地示例，或传入 live 使用真实模型
     * @throws IOException 无法读取本机模型配置
     */
    public static void main(String[] args) throws IOException {
        boolean live = args.length == 1 && "live".equals(args[0]);
        if (args.length > 0 && !live) {
            throw new IllegalArgumentException("程序参数请留空或填写 live");
        }
        System.out.println(live ? "【百炼真实调用】" : "【本地模拟回答】");
        try (ReactAgentTest demo = live
                ? new ReactAgentTest()
                : new ReactAgentTest(new DemoModel())) {
            System.out.println("用户：" + QUESTION);
            Msg result = demo.printStream(QUESTION, System.out).block();
            // 正文已经逐段显示。这里只查看最终消息的属性。
            System.out.printf("最终消息：角色 %s，文本长度 %d%n",
                result.getRole(), result.getTextContent().length());
        }
    }

    @Test
    void printsStagesAndReturnsFinalMessageInOneCall() {
        DemoModel model = new DemoModel();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ReactAgentTest demo = new ReactAgentTest(model);
             PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            Msg result = demo.printStream(QUESTION, out).block(Duration.ofSeconds(5));
            assertThat(model.calls).isEqualTo(1);
            assertThat(result.getTextContent()).isEqualTo("Agent 组织执行流程，Model 生成回答。");
            assertThat(buffer.toString(StandardCharsets.UTF_8))
                .containsSubsequence("AgentStartEvent", "ModelCallStartEvent", "TextBlockStartEvent",
                    result.getTextContent(), "TextBlockDeltaEvent × 4", "TextBlockEndEvent", "ModelCallEndEvent",
                    "AgentResultEvent", "AgentEndEvent")
                .containsOnlyOnce(result.getTextContent());
        }
    }

    @Test
    void keepsWhitespaceAndRejectsBlankQuestionsBeforeCallingModel() {
        DemoModel model = new DemoModel();
        try (ReactAgentTest demo = new ReactAgentTest(model)) {
            assertThatThrownBy(() -> demo.streamChat("  ").blockLast(Duration.ofSeconds(5)))
                .isInstanceOf(IllegalArgumentException.class);
            assertThat(model.calls).isZero();
            assertThat(demo.streamChat(QUESTION).collectList().block(Duration.ofSeconds(5)))
                .containsExactly("Agent", " 组织执行流程，", "Model", " 生成回答。");
            assertThat(model.calls).isEqualTo(1);
        }
    }

    /** 只模拟供应商返回的四段文本，事件生成与消息聚合均由 ReActAgent 完成。 */
    private static final class DemoModel implements Model {
        private int calls;

        @Override
        public String getModelName() {
            return "local-demo";
        }

        @Override
        public Flux<ChatResponse> stream(List<Msg> messages, List<ToolSchema> tools,
                                         GenerateOptions options) {
            calls++;
            return Flux.just("Agent", " 组织执行流程，", "Model", " 生成回答。")
                .delayElements(Duration.ofMillis(120))
                .map(text -> ChatResponse.builder()
                    .id("demo-" + calls)
                    .content(List.of(TextBlock.builder().text(text).build()))
                    .build());
        }
    }
}
