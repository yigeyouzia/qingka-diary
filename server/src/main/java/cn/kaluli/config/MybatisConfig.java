package cn.kaluli.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/**
 * 扫描轻卡日记的 Mapper 接口，交给 MyBatis-Plus 创建代理。
 */
@Configuration(proxyBeanMethods = false)
@MapperScan("cn.kaluli.mapper")
public class MybatisConfig {
}
