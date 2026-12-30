package io.schemaforge.schema;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.Assert;
import org.junit.Test;

import io.schemaforge.model.DatabaseTable;

/**
 * 结构读取器防御测试：老驱动按 JDBC 4.0 实现时 getSchema 抛 AbstractMethodError（非 SQLException），
 * 须回退 null schema 继续读取，H2 行为不变。
 *
 * @author wuzijian
 */
public class DatabaseSchemaReaderTest {

    /**
     * getSchema 抛 AbstractMethodError 时回退 null schema，仍能正确读到表结构；不存在的表返回 null
     */
    @Test
    public void testGetSchemaAbstractMethodErrorFallsBackToNull() throws SQLException {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setUrl("jdbc:h2:mem:schemaforge_reader_probe;MODE=Oracle;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE T_PROBE (ID VARCHAR(8) NOT NULL, PRIMARY KEY (ID))");
            statement.execute("CREATE OR REPLACE VIEW USER_TAB_COMMENTS AS "
                    + "SELECT TABLE_NAME, REMARKS AS COMMENTS FROM INFORMATION_SCHEMA.TABLES "
                    + "WHERE TABLE_SCHEMA = 'PUBLIC'");
            statement.execute("CREATE OR REPLACE VIEW USER_COL_COMMENTS AS "
                    + "SELECT TABLE_NAME, COLUMN_NAME, REMARKS AS COMMENTS FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE TABLE_SCHEMA = 'PUBLIC'");
        }
        DatabaseSchemaReader reader = new DatabaseSchemaReader();
        try (Connection real = dataSource.getConnection()) {
            Connection legacy = legacyConnection(real);
            DatabaseTable table = reader.read(legacy, "T_PROBE");
            Assert.assertNotNull(table);
            Assert.assertTrue(table.getColumnNames().contains("ID"));
            Assert.assertNull(reader.read(legacy, "NO_SUCH_TABLE"));
        }
    }

    /**
     * 模拟 JDBC 4.0 老驱动连接：getSchema 抛 AbstractMethodError，其余方法透传
     */
    private Connection legacyConnection(Connection real) {
        InvocationHandler handler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                if ("getSchema".equals(method.getName())) {
                    throw new AbstractMethodError("模拟老驱动未实现 JDBC 4.1 getSchema");
                }
                try {
                    return method.invoke(real, args);
                } catch (InvocationTargetException e) {
                    throw e.getTargetException();
                }
            }
        };
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{Connection.class}, handler);
    }
}