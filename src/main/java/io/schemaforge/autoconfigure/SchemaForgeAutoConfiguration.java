package io.schemaforge.autoconfigure;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.schemaforge.config.SchemaForgeProperties;

/**
 * 自动装配入口：通过 META-INF/spring.factories 注册（仅 Boot 2.x），引入即生效无需 @Enable。
 * <p>schemaforge.enabled = false 时整个自动配置不生效，完全停止任何动作。</p>
 *
 * @author wuzijian
 */
@Configuration
@ConditionalOnProperty(prefix = "schemaforge", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SchemaForgeProperties.class)
public class SchemaForgeAutoConfiguration {

    /**
     * 注册启动执行入口，容器就绪后自动执行结构补齐
     *
     * @param properties  配置项
     * @param beanFactory 容器 bean 工厂
     * @return 启动执行入口
     */
    @Bean
    public SchemaForgeRunner schemaForgeRunner(SchemaForgeProperties properties, BeanFactory beanFactory) {
        return new SchemaForgeRunner(properties, beanFactory);
    }
}