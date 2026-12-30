package io.schemaforge.autoconfigure;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.mock.env.MockEnvironment;

/**
 * 自动装配测试：引入即生效（无需 @Enable）、enabled=false 完全关闭、spring.factories 注册正确。
 *
 * @author wuzijian
 */
public class SchemaForgeAutoConfigurationTest {

    /**
     * 默认配置：自动装配注册 SchemaForgeRunner
     */
    @Test
    public void testAutoConfigurationRegistersRunnerByDefault() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.setEnvironment(new MockEnvironment());
            context.register(SchemaForgeAutoConfiguration.class);
            context.refresh();
            Assert.assertEquals(1, context.getBeansOfType(SchemaForgeRunner.class).size());
        }
    }

    /**
     * enabled=false：整个自动配置不生效，无任何执行入口
     */
    @Test
    public void testDisabledRegistersNothing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.setEnvironment(new MockEnvironment().withProperty("schemaforge.enabled", "false"));
            context.register(SchemaForgeAutoConfiguration.class);
            context.refresh();
            Assert.assertTrue(context.getBeansOfType(SchemaForgeRunner.class).isEmpty());
        }
    }

    /**
     * Boot 2.x 官方加载入口 SpringFactoriesLoader 能加载到本自动配置（引入即生效的机制验证）
     */
    @Test
    public void testListedBySpringFactoriesLoader() {
        List<String> names = SpringFactoriesLoader.loadFactoryNames(EnableAutoConfiguration.class,
                getClass().getClassLoader());
        Assert.assertTrue(names.contains(SchemaForgeAutoConfiguration.class.getName()));
    }

    /**
     * spring.factories 以 Boot 2.x 官方机制注册本自动配置类
     */
    @Test
    public void testSpringFactoriesRegistration() throws IOException {
        StringBuilder content = new StringBuilder();
        try (InputStream input = getClass().getResourceAsStream("/META-INF/spring.factories");
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
        }
        Assert.assertTrue(content.toString().contains(
                "org.springframework.boot.autoconfigure.EnableAutoConfiguration="));
        Assert.assertTrue(content.toString().contains(SchemaForgeAutoConfiguration.class.getName()));
    }
}