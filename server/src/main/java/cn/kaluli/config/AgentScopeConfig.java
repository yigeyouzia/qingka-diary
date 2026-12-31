package cn.kaluli.config;

import cn.kaluli.agent.MealVisionAgent;
import io.agentscope.core.formatter.JsonSchema;
import io.agentscope.core.formatter.ResponseFormat;
import io.agentscope.core.model.ExecutionConfig;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.transport.HttpTransportConfig;
import io.agentscope.core.model.transport.JdkHttpTransport;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import jakarta.validation.Validator;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 在配置百炼密钥时，按 Spring 单例管理餐食识别所需的客户端、模型和 Agent。
 */
@Configuration(proxyBeanMethods = false)
@Conditional(AgentScopeConfig.HasVisionKey.class)
public class AgentScopeConfig {
    /**
     * YAML 中密钥默认为空字符串，缺失或只有空白时保留手动记账路径。
     */
    static class HasVisionKey implements Condition {
        /**
         * 在注册识别相关 Bean 前检查配置，不发送验证请求。
         *
         * @param context 当前应用的配置环境
         * @param metadata 被检查配置类的注解信息
         * @return 密钥包含非空白字符时为真
         */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return StringUtils.hasText(context.getEnvironment().getProperty("kaluli.vision.api-key"));
        }
    }

    /**
     * 在图片请求之间复用连接，应用关闭时由 Spring 释放客户端。
     *
     * @return 禁止自动跟随重定向的 HTTP 客户端
     */
    @Bean
    HttpClient mealVisionHttpClient() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    /**
     * 启动时加载一次整餐输出结构，限定每张图只发一次非流式模型请求。
     *
     * @param vision 图片识别配置
     * @param client 共享的百炼 HTTP 客户端
     * @return 使用 Chat Completions 兼容接口的视觉模型
     * @throws IOException 无法读取餐食估算的 JSON Schema
     */
    @Bean
    OpenAIChatModel mealVisionModel(VisionProperties vision,
            @Qualifier("mealVisionHttpClient") HttpClient client) throws IOException {
        Map<String, Object> schema;
        try (var input = new ClassPathResource("meal-estimate.schema.json").getInputStream()) {
            schema = JsonMapper.builder().build().readValue(input, new TypeReference<>() {});
        }
        var format = JsonSchema.builder().name("meal_estimate").strict(true).schema(schema).build();
        var options = GenerateOptions.builder()
                .executionConfig(ExecutionConfig.builder().maxAttempts(1).timeout(vision.getTimeout()).build())
                .responseFormat(ResponseFormat.jsonSchema(format))
                .additionalBodyParam("enable_thinking", false)
                .temperature(0.1).maxTokens(1200).build();
        var transport = JdkHttpTransport.builder().client(client)
                .config(HttpTransportConfig.builder().readTimeout(vision.getTimeout()).build()).build();
        return OpenAIChatModel.builder().modelName(vision.getModel())
                .apiKey(vision.getApiKey()).baseUrl(vision.getBaseUrl())
                .stream(false).generateOptions(options).httpTransport(transport).build();
    }

    /**
     * 将餐食专用模型注入无会话记忆的识别组件。
     *
     * @param model 餐食视觉模型
     * @param validator 餐食字段校验器
     * @return 可供多个请求复用的图片识别 Agent
     */
    @Bean
    MealVisionAgent mealVisionAgent(@Qualifier("mealVisionModel") Model model, Validator validator) {
        return new MealVisionAgent(model, validator);
    }
}
