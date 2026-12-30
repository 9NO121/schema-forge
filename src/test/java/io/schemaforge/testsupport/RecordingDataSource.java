package io.schemaforge.testsupport;

import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import javax.sql.DataSource;

/**
 * 测试用数据源包装：记录通过 Statement 下发的全部 SQL（读元数据 / PreparedStatement 不记录），
 * 用于断言 DDL 执行序列与 dry-run 不执行。
 *
 * @author wuzijian
 */
public class RecordingDataSource implements DataSource {

    /**
     * 真实数据源
     */
    private final DataSource delegate;

    /**
     * 已下发的 SQL 序列（按执行顺序）
     */
    private final List<String> executedSql = new ArrayList<>();

    public RecordingDataSource(DataSource delegate) {
        this.delegate = delegate;
    }

    public List<String> getExecutedSql() {
        return executedSql;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return wrapConnection(delegate.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return wrapConnection(delegate.getConnection(username, password));
    }

    /**
     * 包装连接：createStatement 返回记录型 Statement，其余方法透传
     */
    private Connection wrapConnection(Connection real) {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("createStatement".equals(method.getName())) {
                Statement realStatement = (Statement) invokeReal(method, real, args);
                return wrapStatement(realStatement);
            }
            return invokeReal(method, real, args);
        };
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{Connection.class}, handler);
    }

    /**
     * 包装 Statement：execute / executeUpdate / executeLargeUpdate 记录 SQL 后透传
     */
    private Statement wrapStatement(Statement real) {
        InvocationHandler handler = (proxy, method, args) -> {
            String name = method.getName();
            boolean executeWithSql = ("execute".equals(name) || "executeUpdate".equals(name)
                    || "executeLargeUpdate".equals(name))
                    && args != null && args.length > 0 && args[0] instanceof String;
            if (executeWithSql) {
                executedSql.add((String) args[0]);
            }
            return invokeReal(method, real, args);
        };
        return (Statement) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{Statement.class}, handler);
    }

    /**
     * 反射透传调用，解包 InvocationTargetException 保留原始异常语义
     */
    private Object invokeReal(Method method, Object target, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getTargetException();
        }
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {
        return delegate.getLogWriter();
    }

    @Override
    public void setLogWriter(PrintWriter out) throws SQLException {
        delegate.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(int seconds) throws SQLException {
        delegate.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {
        return delegate.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        return delegate.getParentLogger();
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        if (iface.isInstance(this)) {
            return iface.cast(this);
        }
        return delegate.unwrap(iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) throws SQLException {
        return iface.isInstance(this) || delegate.isWrapperFor(iface);
    }
}