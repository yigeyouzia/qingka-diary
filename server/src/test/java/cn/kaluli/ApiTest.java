package cn.kaluli;

import cn.kaluli.entity.FoodItem;
import cn.kaluli.entity.Meal;
import cn.kaluli.utils.MealPhotoMessage;
import io.agentscope.core.message.ImageBlock;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 通过本机随机端口验证 v1 请求、并发提交和 MySQL 存储结果。
 */
class ApiTest extends MySqlTest {
    @LocalServerPort int port;
    @Autowired Clock clock;
    @Autowired JsonMapper mapper;
    private final HttpClient client = HttpClient.newHttpClient();

    /**
     * 发送 HTTP 请求并断言状态码。
     *
     * @param method 请求方法
     * @param path 相对 v1 根路径的地址
     * @param json 请求正文，无正文时传空字符串
     * @param expected 期望的 HTTP 状态码
     * @return 解析后的 JSON 响应
     * @throws Exception 请求或解析失败时抛出
     */
    private JsonNode request(String method, String path, String json, int expected) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/" + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json)).build();
        var result = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(result.statusCode()).as(result.body()).isEqualTo(expected);
        return mapper.readTree(result.body());
    }

    @Test void duplicateCheckInAndDateBoundary() throws Exception {
        var day = LocalDate.now(clock);
        request("PUT", "check-ins/" + day.minusDays(1), "", 409);
        request("PUT", "check-ins/" + day.plusDays(1), "", 409);
        request("PUT", "check-ins/" + day, "", 200);
        var data = request("PUT", "check-ins/" + day, "", 200);
        assertThat(data.get("checkIns").size()).isEqualTo(1);
        assertThat(data.get("checkIns").get(0).asString()).isEqualTo(day.toString());
    }

    @Test void updateAndDeleteMeal() throws Exception {
        var id = UUID.randomUUID();
        var meal = """
                {"id":"%s","date":"%s","category":"breakfast","name":"  吐司  ","kcal":350}
                """.formatted(id, LocalDate.now(clock).minusDays(1));
        request("PUT", "meals", meal, 200);
        var saved = request("PUT", "meals", meal.replace("350}", "420}"), 200).get("meals");
        assertThat(saved.size()).isEqualTo(1);
        assertThat(saved.get(0).get("kcal").asInt()).isEqualTo(420);
        assertThat(saved.get(0).get("name").asString()).isEqualTo("吐司");
        request("DELETE", "meals/" + id, "", 200);
        assertThat(request("GET", "diary", "", 200).get("meals").size()).isZero();
        request("PUT", "meals", meal.replace("350}", "-1}"), 400);
        request("PUT", "meals", meal.replace("吐司", " "), 400);
        request("PUT", "meals", meal.replace("breakfast", "invalid"), 400);
        request("PUT", "meals", meal.replace(LocalDate.now(clock).minusDays(1).toString(),
                LocalDate.now(clock).plusDays(1).toString()), 400);
    }

    @Test void optionalMeasurementsAndPlanValidation() throws Exception {
        var plan = """
                {"date":"%s","goal":"gain","target":2100,"heightCm":168.5,"weightKg":null}
                """.formatted(LocalDate.now(clock));
        var data = request("PUT", "plans", plan, 200);
        assertThat(data.get("plans").get(0).get("heightCm").asDouble()).isEqualTo(168.5);
        var edited = request("PUT", "plans", plan.replace("168.5", "null").replace("2100", "1900"), 200);
        assertThat(edited.get("plans").size()).isEqualTo(1);
        assertThat(edited.get("plans").get(0).get("heightCm").isNull()).isTrue();
        assertThat(edited.get("plans").get(0).get("target").asInt()).isEqualTo(1900);
        request("PUT", "plans", plan.replace("2100", "0"), 400);
        request("PUT", "plans", plan.replace("2100", "100.5"), 400);
        request("PUT", "plans", plan.replace("168.5", "-3"), 400);
        request("PUT", "plans", plan.replace(LocalDate.now(clock).toString(),
                LocalDate.now(clock).minusDays(1).toString()), 409);
    }

    @Test void parallelRetriesDoNotDuplicateMealsOrCheckIns() throws Exception {
        var day = LocalDate.now(clock);
        var meal = """
                {"id":"%s","date":"%s","category":"snack","name":"加餐🍎","kcal":120}
                """.formatted(UUID.randomUUID(), day);
        Callable<Void> save = () -> {
            request("PUT", "check-ins/" + day, "", 200);
            request("PUT", "meals", meal, 200);
            return null;
        };
        try (var pool = Executors.newFixedThreadPool(4)) {
            for (var task : pool.invokeAll(List.of(save, save, save, save))) task.get();
        }
        assertThat(checkIns.count()).isEqualTo(1);
        assertThat(meals.count()).isEqualTo(1);
        var row = meals.list().getFirst();
        assertThat(row.getFoodItems()).isEmpty();
        assertThat(row.getMealName()).isEqualTo("加餐🍎");
        assertThat(row.getAiTotalCalories()).isNull();
        assertThat(row.getSource()).isEqualTo(1);
    }

    @Test void v1EditsPreserveJsonAndUseOnlyFinalCalories() throws Exception {
        var row = new Meal();
        row.setMealUuid(UUID.randomUUID().toString());
        row.setMealName("示例");
        row.setMealDate(LocalDate.of(2024, 2, 29));
        row.setMealType(2);
        row.setSource(2);
        row.setAiTotalCalories(620);
        row.setTotalCalories(620);
        row.setFoodItems(List.of(new FoodItem("示例一", new BigDecimal("120.5"), null),
                new FoodItem("示例二", null, new BigDecimal("90.5"))));
        meals.save(row);
        var original = meals.getById(row.getId());
        var result = request("PUT", "meals", """
                {"id":"%s","date":"2024-02-29","category":"dinner","name":"改名","kcal":560}
                """.formatted(row.getMealUuid()), 200);
        assertThat(result.get("meals").get(0).get("kcal").asInt()).isEqualTo(560);
        var updated = meals.getById(row.getId());
        assertThat(updated.getCreateTime()).isEqualTo(original.getCreateTime());
        assertThat(updated.getAiTotalCalories()).isEqualTo(620);
        assertThat(updated.getSource()).isEqualTo(2);
        assertThat(updated.getFoodItems()).isEqualTo(row.getFoodItems());
        assertThat(updated.getMealType()).isEqualTo(3);
    }

    @Test void noProviderOrApiKeyRequired() throws Exception {
        assertThat(request("GET", "health", "", 200).get("photoRecognition").asBoolean()).isFalse();
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/meal-estimates"))
                .header("Content-Type", "image/jpeg").POST(HttpRequest.BodyPublishers.ofByteArray(new byte[]{1})).build();
        var response = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(mapper.readTree(response.body()).get("error").asString()).isEqualTo("VISION_DISABLED");
        var message = MealPhotoMessage.fromSanitizedJpeg(new byte[]{1,2,3});
        assertThat(message.hasContentBlocks(ImageBlock.class)).isTrue();
        assertThat(message.getTextContent()).contains("确认");
    }
}
