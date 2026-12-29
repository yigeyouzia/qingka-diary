package cn.kaluli;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * 轻卡日记本机服务入口，统一提供上海时区的业务时钟。
 */
@SpringBootApplication
public class KaluliApplication {
    /**
     * 启动 Spring Boot 应用并加载本机数据库配置。
     *
     * @param args 启动参数，例如本机监听端口
     */
    public static void main(String[] args) {
        SpringApplication.run(KaluliApplication.class, args);
    }

    /**
     * 按上海时间判断签到和计划生效的日期，避免受操作系统时区影响。
     *
     * @return 上海时区的业务时钟
     */
    @Bean
    Clock businessClock() {
        return Clock.system(ZoneId.of("Asia/Shanghai"));
    }
}
