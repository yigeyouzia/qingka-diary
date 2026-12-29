package cn.kaluli.service.impl;

import cn.kaluli.dto.MealEstimate;
import cn.kaluli.service.EstimateException;
import cn.kaluli.service.IMealEstimateService;
import cn.kaluli.utils.MealImage;
import cn.kaluli.utils.MealPhotoMessage;
import io.agentscope.core.formatter.JsonSchema;
import io.agentscope.core.formatter.ResponseFormat;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.ExecutionConfig;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.transport.HttpTransportConfig;
import io.agentscope.core.model.transport.JdkHttpTransport;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.exception.OpenAIException;
import jakarta.validation.Validator;
import java.io.*;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.http.HttpStatus.*;

/**
 * 通过 AgentScope 的 Chat Completions 适配器调用百炼，无会话记忆、工具调用或数据库事务。
 */
@Service
public class MealEstimateServiceImpl implements IMealEstimateService {
    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final Validator validator;
    private final OpenAIChatModel model;
    private final Semaphore slot = new Semaphore(1);

    /**
     * 按服务端配置初始化单次识别客户端。无密钥时仍可启动并手填日记。
     *
     * @param validator 用于检查识别明细和整餐总值
     * @param key 百炼业务空间的服务端密钥
     * @param baseUrl 百炼 OpenAI 兼容接口根地址
     * @param modelName 视觉模型标识
     * @param timeout 一次识别的等待上限
     * @throws IOException 无法读取本地输出结构定义
     */
    public MealEstimateServiceImpl(Validator validator, @Value("${kaluli.vision.api-key}") String key,
            @Value("${kaluli.vision.base-url}") String baseUrl, @Value("${kaluli.vision.model}") String modelName,
            @Value("${kaluli.vision.timeout}") Duration timeout) throws IOException {
        this.validator = validator;
        if (key.isBlank()) {
            model = null;
            return;
        }
        Map<String, Object> schema;
        try (var input = new ClassPathResource("meal-estimate.schema.json").getInputStream()) {
            schema = JSON.readValue(input, new TypeReference<>() {});
        }
        var format = JsonSchema.builder().name("meal_estimate").strict(true).schema(schema).build();
        var options = GenerateOptions.builder()
                .executionConfig(ExecutionConfig.builder().maxAttempts(1).timeout(timeout).build())
                .responseFormat(ResponseFormat.jsonSchema(format))
                .additionalBodyParam("enable_thinking", false)
                .temperature(0.1).maxTokens(1200).build();
        var transport = JdkHttpTransport.builder()
                .client(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build())
                .config(HttpTransportConfig.builder().readTimeout(timeout).build()).build();
        model = OpenAIChatModel.builder().modelName(modelName).apiKey(key).baseUrl(baseUrl)
                .stream(false).generateOptions(options).httpTransport(transport).build();
    }

    /**
     * 仅报告配置状态，不向百炼发送探测请求。
     *
     * @return 模型客户端是否已初始化
     */
    @Override
    public boolean available() {
        return model != null;
    }

    /**
     * 单机同时只处理一张图片。每次请求只调用一次模型，异常时不自动重试。
     *
     * @param image 客户端提交的 JPEG 数据流
     * @return 已通过字段和数值校验的餐食草稿
     * @throws EstimateException 当前不可用、图片无效或模型返回失败
     */
    @Override
    public MealEstimate estimate(InputStream image) {
        if (!available()) throw new EstimateException(SERVICE_UNAVAILABLE, "VISION_DISABLED");
        if (!slot.tryAcquire()) throw new EstimateException(TOO_MANY_REQUESTS, "VISION_BUSY");
        try {
            var message = MealPhotoMessage.fromSanitizedJpeg(MealImage.sanitize(image));
            var reply = model.stream(List.of(message), List.of(), null).single().block();
            if (reply == null || reply.getContent().size() != 1
                    || !(reply.getContent().getFirst() instanceof TextBlock text)
                    || "length".equals(reply.getFinishReason())) {
                throw new EstimateException(BAD_GATEWAY, "INVALID_ESTIMATE");
            }
            return parse(text.getText());
        } catch (EstimateException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw providerFailure(failure);
        } finally {
            slot.release();
        }
    }

    /**
     * 拒绝缺失或非法的整餐总值，不以明细求和补齐模型输出。
     *
     * @param text 模型返回的 JSON 文本
     * @return 临时识别结果
     * @throws EstimateException 无法辨认食物或响应格式不符合协议
     */
    private MealEstimate parse(String text) {
        try {
            var result = JSON.readValue(text, MealEstimate.class);
            if (result != null && result.foodItems() != null && result.foodItems().isEmpty()) {
                throw new EstimateException(UNPROCESSABLE_CONTENT, "NO_FOOD");
            }
            if (result != null && validator.validate(result).isEmpty()) return result;
        } catch (JacksonException ignored) {
            // 解析错误可能含模型返回的原文，只保留固定错误码。
        }
        throw new EstimateException(BAD_GATEWAY, "INVALID_ESTIMATE");
    }

    /**
     * 将供应商状态和超时异常转换成稳定错误码，不透传第三方响应。
     *
     * @param failure 模型调用异常
     * @return 可直接交给统一异常处理器的业务异常
     */
    private EstimateException providerFailure(Throwable failure) {
        for (var cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
                return new EstimateException(GATEWAY_TIMEOUT, "VISION_TIMEOUT");
            }
            if (cause instanceof OpenAIException api && api.getStatusCode() != null) {
                return switch (api.getStatusCode()) {
                    case 401, 403 -> new EstimateException(BAD_GATEWAY, "VISION_AUTH");
                    case 429 -> new EstimateException(TOO_MANY_REQUESTS, "VISION_LIMIT");
                    default -> new EstimateException(BAD_GATEWAY, "VISION_UPSTREAM");
                };
            }
        }
        return new EstimateException(BAD_GATEWAY, "VISION_UPSTREAM");
    }
}
