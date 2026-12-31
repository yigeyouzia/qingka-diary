package cn.kaluli;

import cn.kaluli.agent.MealVisionAgent;
import cn.kaluli.config.AgentScopeConfig;
import cn.kaluli.config.VisionProperties;
import io.agentscope.core.model.Model;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 只加载识别配置，验证错误配置在应用接收请求前暴露，全程不访问模型和数据库。
 */
class VisionConfigTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ConfigurationPropertiesAutoConfiguration.class,
                    VisionProperties.class, AgentScopeConfig.class)
            .withPropertyValues("kaluli.vision.api-key=");

    @Test void noKeySkipsVisionBeansButStillBindsConcurrency() {
        runner.withPropertyValues("kaluli.vision.max-concurrency=1").run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(Model.class).doesNotHaveBean(MealVisionAgent.class);
            assertThat(context.getBean(VisionProperties.class).getMaxConcurrency()).isOne();
        });
    }

    @Test void nonPositiveConcurrencyFailsAtStartup() {
        for (int limit : new int[]{0, -1}) {
            runner.withPropertyValues("kaluli.vision.max-concurrency=" + limit).run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(BindValidationException.class)
                        .hasStackTraceContaining("maxConcurrency");
            });
        }
    }
}
