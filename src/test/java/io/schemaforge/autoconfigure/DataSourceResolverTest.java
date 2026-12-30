package io.schemaforge.autoconfigure;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;

import javax.sql.DataSource;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;

import io.schemaforge.SchemaForgeException;

/**
 * DataSource 选择规则测试：指定 bean 优先、唯一、@Primary、多个无 @Primary 报错。
 *
 * @author wuzijian
 */
public class DataSourceResolverTest {

    private final DataSourceResolver resolver = new DataSourceResolver();

    /**
     * 指定 bean 名：存在则用指定 bean（即使另有 @Primary）
     */
    @Test
    public void testNamedBeanWins() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        register(factory, "first", true);
        register(factory, "second", false);
        DataSource resolved = resolver.resolve(factory, "second");
        Assert.assertSame(factory.getBean("second"), resolved);
    }

    /**
     * 指定 bean 不存在：报错信息含 bean 名
     */
    @Test
    public void testNamedBeanMissing() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        register(factory, "first", false);
        try {
            resolver.resolve(factory, "noSuchBean");
            Assert.fail("应抛出配置错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("noSuchBean"));
        }
    }

    /**
     * L2 回归：指定 bean 存在但类型不是 DataSource——统一为中文 SchemaForgeException（含 bean 名），
     * 不向外抛 Spring BeanNotOfRequiredTypeException
     */
    @Test
    public void testNamedBeanWrongTypeWrapped() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        factory.registerBeanDefinition("notDataSource", new RootBeanDefinition(Object.class));
        try {
            resolver.resolve(factory, "notDataSource");
            Assert.fail("应抛出配置错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("notDataSource"));
            Assert.assertTrue(e.getMessage().contains("DataSource"));
        }
    }

    /**
     * 唯一 DataSource 直接选用
     */
    @Test
    public void testSingleDataSource() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        register(factory, "only", false);
        Assert.assertSame(factory.getBean("only"), resolver.resolve(factory, ""));
    }

    /**
     * 多个 DataSource 取 @Primary
     */
    @Test
    public void testPrimaryAmongMultiple() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        register(factory, "first", false);
        register(factory, "second", true);
        Assert.assertSame(factory.getBean("second"), resolver.resolve(factory, ""));
    }

    /**
     * 多个且无 @Primary：报错并列出候选 bean 名
     */
    @Test
    public void testMultipleWithoutPrimaryFails() {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        register(factory, "first", false);
        register(factory, "second", false);
        try {
            resolver.resolve(factory, "");
            Assert.fail("应抛出配置错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("first"));
            Assert.assertTrue(e.getMessage().contains("second"));
            Assert.assertTrue(e.getMessage().contains("datasource-bean-name"));
        }
    }

    /**
     * 容器中没有 DataSource：报错
     */
    @Test
    public void testNoDataSourceFails() {
        try {
            resolver.resolve(new DefaultListableBeanFactory(), "");
            Assert.fail("应抛出配置错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("DataSource"));
        }
    }

    private void register(DefaultListableBeanFactory factory, String name, boolean primary) {
        RootBeanDefinition definition = new RootBeanDefinition(FakeDataSource.class);
        definition.setPrimary(primary);
        factory.registerBeanDefinition(name, definition);
    }

    /**
     * 占位数据源：仅用于容器选择测试，不建立真实连接
     */
    public static class FakeDataSource implements DataSource {

        @Override
        public Connection getConnection() throws SQLException {
            throw new UnsupportedOperationException("占位数据源");
        }

        @Override
        public Connection getConnection(String username, String password) throws SQLException {
            throw new UnsupportedOperationException("占位数据源");
        }

        @Override
        public PrintWriter getLogWriter() {
            return null;
        }

        @Override
        public void setLogWriter(PrintWriter out) {
            // 占位实现，无需处理
        }

        @Override
        public void setLoginTimeout(int seconds) {
            // 占位实现，无需处理
        }

        @Override
        public int getLoginTimeout() {
            return 0;
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            throw new SQLFeatureNotSupportedException();
        }

        @Override
        public <T> T unwrap(Class<T> iface) throws SQLException {
            throw new SQLException("不支持 unwrap");
        }

        @Override
        public boolean isWrapperFor(Class<?> iface) {
            return false;
        }
    }
}