package cn.kaluli;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.web.server.LocalServerPort;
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
    private static volatile String result;
    private static volatile int status;
    private static volatile JsonNode request;
    private final HttpClient http = HttpClient.newHttpClient();
    @LocalServerPort int port;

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
            stub.start();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        registry.add("kaluli.vision.base-url", () -> "http://127.0.0.1:" + stub.getAddress().getPort() + "/compatible-mode/v1");
        registry.add("kaluli.vision.api-key", () -> "local-test-only");
        registry.add("kaluli.vision.timeout", () -> "3s");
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
            request = JSON.readTree(exchange.getRequestBody().readAllBytes());
            byte[] response = status == 200 ? JSON.writeValueAsBytes(Map.of("id", "local-test",
                    "model", "qwen3-vl-plus", "created", 1, "object", "chat.completion",
                    "choices", List.of(Map.of("index", 0, "finish_reason", "stop",
                            "message", Map.of("role", "assistant", "content", result)))))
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
        result = VALID;
        status = 200;
    }

    /**
     * 使用运行时生成的纯色图，附加标记验证服务端丢弃尾部数据。
     *
     * @return 仅用于本机测试的 JPEG
     * @throws IOException 图片编码失败
     */
    private byte[] jpeg() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB), "jpeg", out);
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
        var uri = URI.create("http://127.0.0.1:" + port + "/api/v1/meal-estimates");
        var req = HttpRequest.newBuilder(uri).header("Content-Type", "image/jpeg")
                .POST(HttpRequest.BodyPublishers.ofByteArray(input)).build();
        var res = http.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(res.statusCode()).as(res.body()).isEqualTo(expected);
        assertThat(res.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(res.body()).doesNotContain("private-upstream-details", "local-test-only", "base64");
        return JSON.readTree(res.body());
    }

    @Test void oneRequestReturnsTotalAndDetailsWithoutSaving() throws Exception {
        var data = post(jpeg(), 200);
        assertThat(data.get("aiTotalCalories").asInt()).isEqualTo(620);
        assertThat(data.get("foodItems").get(1).get("weight").isNull()).isTrue();
        assertThat(calls.get()).isOne();
        assertThat(request.get("model").asString()).isEqualTo("qwen3-vl-plus");
        assertThat(request.get("stream").asBoolean()).isFalse();
        assertThat(request.get("enable_thinking").asBoolean()).isFalse();
        assertThat(request.at("/response_format/type").asString()).isEqualTo("json_schema");
        assertThat(request.at("/response_format/json_schema/strict").asBoolean()).isTrue();
        var url = request.at("/messages/0/content/1/image_url/url").asString();
        assertThat(url).startsWith("data:image/jpeg;base64,");
        var bytes = Base64.getDecoder().decode(url.split(",")[1]);
        assertThat(new String(bytes, StandardCharsets.ISO_8859_1)).doesNotContain("discard-me");
        assertThat(meals.count() + plans.count() + checkIns.count()).isZero();
    }

    @Test void rejectInvalidAndOversizedImagesBeforeCallingModel() throws Exception {
        post(new byte[]{1, 2, 3}, 400);
        post(new byte[4 * 1024 * 1024 + 1], 413);
        assertThat(calls.get()).isZero();
    }

    @Test void noFoodAndInvalidTotalsAreNotLoggedAsMeals() throws Exception {
        result = "{\"mealName\":\"\",\"aiTotalCalories\":null,\"foodItems\":[],\"note\":\"\"}";
        assertThat(post(jpeg(), 422).get("error").asString()).isEqualTo("NO_FOOD");
        for (String invalid : List.of("plain text", VALID.replace("620", "null"),
                VALID.replace("620", "1.5"), VALID.replace("150.5", "-2"), VALID.replace("620", "100000"))) {
            result = invalid;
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
    }
}
