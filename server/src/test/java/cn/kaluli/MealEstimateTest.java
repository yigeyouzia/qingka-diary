package cn.kaluli;

import cn.kaluli.agent.MealVisionAgent;
import cn.kaluli.agent.prompt.MealVisionPrompt;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.agentscope.core.model.Model;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.*;
import java.util.function.Function;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实执行浏览器接口与 AgentScope 序列化流程。模型地址始终指向测试进程内的 HTTP 服务。
 */
class MealEstimateTest extends MySqlTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final AtomicInteger calls = new AtomicInteger();
    private static final String VALID = """
            {"mealName":"示例便当","aiTotalCalories":620,"note":"用油待确认",
             "foodItems":[{"name":"米饭","weight":150.5,"calories":180},
                          {"name":"配菜","weight":null,"calories":390}]}
            """;
    private static HttpServer stub;
    private static volatile Function<JsonNode, String> answer;
    private static volatile int status;
    private static volatile JsonNode request;
    private final HttpClient http = HttpClient.newHttpClient();
    @LocalServerPort int port;
    @Autowired ApplicationContext context;

    /**
     * 覆盖模型地址和测试凭据，避免真实业务空间参与测试。
     *
     * @param registry Spring 测试配置
     */
    @DynamicPropertySource
    static void visionProperties(DynamicPropertyRegistry registry) {
        try {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stub.createContext("/compatible-mode/v1/chat/completions", MealEstimateTest::respond);
            // 模拟上游允许多个请求同时到达，避免测试服务器本身将请求串行化。
            stub.setExecutor(Thread::startVirtualThread);
            stub.start();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        registry.add("kaluli.vision.base-url", () -> "http://127.0.0.1:" + stub.getAddress().getPort() + "/compatible-mode/v1");
        registry.add("kaluli.vision.api-key", () -> "local-test-only");
        registry.add("kaluli.vision.timeout", () -> "10s");
        registry.add("kaluli.vision.max-concurrency", () -> 2);
    }

    /**
     * 模拟非流式 Chat Completions，保留本次进程的请求供断言。
     *
     * @param exchange 本地 HTTP 交换对象
     * @throws IOException 读写本地响应失败
     */
    private static void respond(HttpExchange exchange) throws IOException {
        try (exchange) {
            calls.incrementAndGet();
            var body = JSON.readTree(exchange.getRequestBody().readAllBytes());
            request = body;
            byte[] response = status == 200 ? JSON.writeValueAsBytes(Map.of("id", "local-test",
                    "model", "qwen3-vl-plus", "created", 1, "object", "chat.completion",
                    "choices", List.of(Map.of("index", 0, "finish_reason", "stop",
                            "message", Map.of("role", "assistant", "content", answer.apply(body))))))
                    : "private-upstream-details".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
        }
    }

    @AfterAll static void stop() {
        if (stub != null) stub.stop(0);
    }

    @BeforeEach void prepare() {
        calls.set(0);
        answer = body -> VALID;
        status = 200;
    }

    private byte[] jpeg() throws IOException {
        return jpeg(100);
    }

    /**
     * 使用运行时生成的纯色图，附加标记验证服务端丢弃尾部数据。
     *
     * @param width 用于区分并发请求的图片宽度，单位为像素
     * @return 仅用于本机测试的 JPEG
     * @throws IOException 图片编码失败
     */
    private byte[] jpeg(int width) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, 100, BufferedImage.TYPE_INT_RGB), "jpeg", out);
        out.write("discard-me".getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    /**
     * 调用本机识别接口并检查响应中不出现第三方原文。
     *
     * @param input 需要提交的图像字节
     * @param expected 期望的 HTTP 状态码
     * @return 临时估算或错误对象
     * @throws Exception 请求或解析失败
     */
    private JsonNode post(byte[] input, int expected) throws Exception {
        return postAsync(input, expected).get(12, TimeUnit.SECONDS);
    }

    /**
     * 异步提交图片，允许测试在前两个请求仍在处理时检查第三个请求。
     *
     * @param input 测试 JPEG
     * @param expected 预期 HTTP 状态
     * @return 完成响应校验后的 JSON 结果
     */
    private CompletableFuture<JsonNode> postAsync(byte[] input, int expected) {
        var uri = URI.create("http://127.0.0.1:" + port + "/api/v1/meal-estimates");
        var req = HttpRequest.newBuilder(uri).header("Content-Type", "image/jpeg")
                .POST(HttpRequest.BodyPublishers.ofByteArray(input)).build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(res -> {
            assertThat(res.statusCode()).as(res.body()).isEqualTo(expected);
            assertThat(res.headers().firstValue("Cache-Control")).contains("no-store");
            assertThat(res.body()).doesNotContain("private-upstream-details", "local-test-only", "base64");
            return JSON.readTree(res.body());
        });
    }

    @Test void oneRequestReturnsTotalAndDetailsWithoutSaving() throws Exception {
        var data = post(jpeg(), 200);
        assertThat(data.propertyNames()).containsExactlyInAnyOrder("mealName", "aiTotalCalories", "foodItems", "note");
        assertThat(data.get("aiTotalCalories").asInt()).isEqualTo(620);
        assertThat(data.get("foodItems").get(1).get("weight").isNull()).isTrue();
        assertThat(calls.get()).isOne();
        assertThat(request.get("model").asString()).isEqualTo("qwen3-vl-plus");
        assertThat(request.get("stream").asBoolean()).isFalse();
        assertThat(request.get("enable_thinking").asBoolean()).isFalse();
        assertThat(request.at("/response_format/type").asString()).isEqualTo("json_schema");
        assertThat(request.at("/response_format/json_schema/strict").asBoolean()).isTrue();
        assertThat(request.get("messages").size()).isOne();
        assertThat(request.at("/messages/0/content/0/text").asString()).isEqualTo(MealVisionPrompt.INSTRUCTIONS);
        var url = request.at("/messages/0/content/1/image_url/url").asString();
        assertThat(url).startsWith("data:image/jpeg;base64,");
        var bytes = Base64.getDecoder().decode(url.split(",")[1]);
        assertThat(new String(bytes, StandardCharsets.ISO_8859_1)).doesNotContain("discard-me");
        assertThat(meals.count() + plans.count() + checkIns.count()).isZero();
    }

    /**
     * 对同一张图主动发起两次识别，两次都应返回各自的结果，均不写入日记。
     *
     * @throws Exception 合成图片或本地模拟请求失败
     */
    @Test void repeatedImageUsesFreshResultWithoutSaving() throws Exception {
        var image = jpeg();
        assertThat(post(image, 200).get("aiTotalCalories").asInt()).isEqualTo(620);
        answer = body -> VALID.replace("620", "580");
        assertThat(post(image, 200).get("aiTotalCalories").asInt()).isEqualTo(580);
        assertThat(calls.get()).isEqualTo(2);
        assertThat(meals.count()).isZero();
    }

    @Test void rejectInvalidAndOversizedImagesBeforeCallingModel() throws Exception {
        post(new byte[]{1, 2, 3}, 400);
        post(new byte[4 * 1024 * 1024 + 1], 413);
        assertThat(calls.get()).isZero();
        post(jpeg(), 200);
        assertThat(calls.get()).isOne();
    }

    @Test void noFoodAndInvalidTotalsAreNotLoggedAsMeals() throws Exception {
        answer = body -> "{\"mealName\":\"\",\"aiTotalCalories\":null,\"foodItems\":[],\"note\":\"\"}";
        assertThat(post(jpeg(), 422).get("error").asString()).isEqualTo("NO_FOOD");
        for (String invalid : List.of("plain text", VALID.replace("620", "null"),
                VALID.replace("620", "1.5"), VALID.replace("150.5", "-2"), VALID.replace("620", "100000"),
                VALID.replace("\"weight\":null,", ""))) {
            answer = body -> invalid;
            assertThat(post(jpeg(), 502).get("error").asString()).isEqualTo("INVALID_ESTIMATE");
        }
        assertThat(meals.count()).isZero();
    }

    @Test void upstreamErrorsAreSanitizedAndNeverRetried() throws Exception {
        status = 429;
        assertThat(post(jpeg(), 429).get("error").asString()).isEqualTo("VISION_LIMIT");
        assertThat(calls.get()).isOne();
        status = 401;
        assertThat(post(jpeg(), 502).get("error").asString()).isEqualTo("VISION_AUTH");
        assertThat(calls.get()).isEqualTo(2);
        status = 200;
        post(jpeg(), 200);
        assertThat(calls.get()).isEqualTo(3);
    }

    /**
     * 让两个上游请求都保持未完成，确认超额请求不会排队或消耗模型调用次数。
     * 模拟模型根据收到的图片宽度返回不同总值，避免依赖两个请求的到达顺序。
     *
     * @throws Exception 本地并发请求或图片生成失败
     */
    @Test void sharedAgentKeepsImagesSeparateAndRejectsOverflow() throws Exception {
        var model = context.getBean(Model.class);
        var agent = context.getBean(MealVisionAgent.class);
        var arrived = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        answer = body -> {
            arrived.countDown();
            try {
                if (!release.await(8, TimeUnit.SECONDS)) return "late";
                if (body.get("messages").size() != 1) return "unexpected history";
                var url = body.at("/messages/0/content/1/image_url/url").asString();
                var bytes = Base64.getDecoder().decode(url.split(",")[1]);
                int width = ImageIO.read(new ByteArrayInputStream(bytes)).getWidth();
                return VALID.replace("620", Integer.toString(width));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(ex);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        };
        var first = postAsync(jpeg(110), 200);
        var second = postAsync(jpeg(220), 200);
        try {
            assertThat(arrived.await(4, TimeUnit.SECONDS)).isTrue();
            var busy = postAsync(jpeg(), 429).get(2, TimeUnit.SECONDS);
            assertThat(busy.get("error").asString()).isEqualTo("VISION_BUSY");
            assertThat(calls.get()).isEqualTo(2);
        } finally {
            release.countDown();
        }
        assertThat(first.get(4, TimeUnit.SECONDS).get("aiTotalCalories").asInt()).isEqualTo(110);
        assertThat(second.get(4, TimeUnit.SECONDS).get("aiTotalCalories").asInt()).isEqualTo(220);
        assertThat(post(jpeg(), 200).get("aiTotalCalories").asInt()).isEqualTo(100);
        assertThat(calls.get()).isEqualTo(3);
        assertThat(context.getBean(Model.class)).isSameAs(model);
        assertThat(context.getBean(MealVisionAgent.class)).isSameAs(agent);
        assertThat(meals.count()).isZero();
    }
}
