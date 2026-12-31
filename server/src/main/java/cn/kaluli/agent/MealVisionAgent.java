package cn.kaluli.agent;

import cn.kaluli.dto.MealEstimate;
import cn.kaluli.service.EstimateException;
import cn.kaluli.utils.MealPhotoMessage;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.Model;
import io.agentscope.extensions.model.openai.exception.OpenAIException;
import jakarta.validation.Validator;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.concurrent.TimeoutException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.http.HttpStatus.*;

/**
 * 无状态的餐食图片识别 Agent。只共享模型和校验器，每次请求单独构造消息并解析回复。
 */
public final class MealVisionAgent {
    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final Model model;
    private final Validator validator;

    /**
     * 使用 Spring 管理的模型，避免为每次识别重复创建客户端。
     *
     * @param model 餐食专用的 AgentScope 视觉模型
     * @param validator 识别明细和整餐总值的校验器
     */
    public MealVisionAgent(Model model, Validator validator) {
        this.model = model;
        this.validator = validator;
    }

    /**
     * 只发送当前图片和固定提示词，不携带历史消息或调用工具。
     *
     * @param jpeg 经服务端校验、缩放和去除元数据的 JPEG 字节
     * @return 供用户核对的临时估算
     * @throws EstimateException 无可辨认食物、模型调用失败或响应不符合协议
     */
    public MealEstimate estimate(byte[] jpeg) {
        var message = MealPhotoMessage.fromSanitizedJpeg(jpeg);
        try {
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
            if (result != null && result.getFoodItems() != null && result.getFoodItems().isEmpty()) {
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
