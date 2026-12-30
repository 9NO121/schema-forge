package io.schemaforge.it;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.autoconfigure.SchemaForgeRunner;
import io.schemaforge.config.SchemaForgeProperties;
import io.schemaforge.testsupport.RecordingDataSource;

/**
 * H2（Oracle 兼容模式）集成测试：走完整启动流程验证执行顺序、幂等、dry-run、注释更新、
 * 已有列不改、定义校验先行与 fail-fast 行为。
 * <p>H2 无 USER_TAB_COMMENTS / USER_COL_COMMENTS 视图，测试库上以 INFORMATION_SCHEMA
 * 的 REMARKS 建同名视图模拟 OSCAR 的注释读取口径。</p>
 *
 * @author wuzijian
 */
public class SchemaForgeH2IntegrationTest {

    /**
     * 测试库名序号，保证各用例独立内存库
     */
    private static final AtomicInteger DB_SEQUENCE = new AtomicInteger();

    /**
     * 首次启动：6 条 DDL 按契约顺序逐条下发（建表 → 建索引 → 表注释 → 列注释字典序）
     */
    @Test
    public void testFirstStartupExecutesInContractOrder() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.sample", false, true).run(null);
        List<String> expected = Arrays.asList(
                "CREATE TABLE FUNDS_WORK_HOURS (APPLY_DEPT_NAME VARCHAR(128), ID VARCHAR(64) NOT NULL, "
                        + "TENANT_ID VARCHAR(64) NOT NULL, PRIMARY KEY (ID))",
                "CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_f82c ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME)",
                "COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'",
                "COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'",
                "COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'",
                "COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'");
        Assert.assertEquals(expected, recording.getExecutedSql());
    }

    /**
     * 幂等：结构补齐后再次启动无任何动作
     */
    @Test
    public void testSecondStartupIdempotent() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        SchemaForgeRunner runner = runner(recording, "io.schemaforge.it.entity.sample", false, true);
        runner.run(null);
        recording.getExecutedSql().clear();
        runner.run(null);
        Assert.assertTrue(recording.getExecutedSql().isEmpty());
    }

    /**
     * dry-run：只打印计划，不执行任何 DDL，表不被创建
     */
    @Test
    public void testDryRunExecutesNothing() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.sample", true, true).run(null);
        Assert.assertTrue(recording.getExecutedSql().isEmpty());
        Assert.assertFalse(tableExists(raw, "FUNDS_WORK_HOURS"));
    }

    /**
     * 缺列补列 + 注释更新 + 已有列不改：ID 长度 10 保留、TENANT_ID 可空性保留、相同注释不重发
     */
    @Test
    public void testAddMissingColumnsAndUpdateComments() throws SQLException {
        JdbcDataSource raw = newDatabase();
        try (Connection connection = raw.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE FUNDS_WORK_HOURS (ID VARCHAR(10) NOT NULL, "
                    + "TENANT_ID VARCHAR(64), PRIMARY KEY (ID))");
            statement.execute("COMMENT ON TABLE FUNDS_WORK_HOURS IS '旧表注释'");
            statement.execute("COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'");
        }
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.sample", false, true).run(null);
        List<String> expected = Arrays.asList(
                "ALTER TABLE FUNDS_WORK_HOURS ADD (APPLY_DEPT_NAME VARCHAR(128))",
                "CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_f82c ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME)",
                "COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'",
                "COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'",
                "COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'");
        Assert.assertEquals(expected, recording.getExecutedSql());
        // 已有列不改：ID 长度仍为 10，TENANT_ID 仍可空（注解 nullable=false 对已有列不生效）
        Assert.assertEquals(10, columnLength(raw, "FUNDS_WORK_HOURS", "ID"));
        Assert.assertEquals("YES", columnNullable(raw, "FUNDS_WORK_HOURS", "TENANT_ID"));
    }

    /**
     * 索引比对只按名：库里已有同名索引（即使列不同）跳过不建
     */
    @Test
    public void testExistingIndexSkippedByName() throws SQLException {
        JdbcDataSource raw = newDatabase();
        try (Connection connection = raw.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE FUNDS_WORK_HOURS (ID VARCHAR(64) NOT NULL, "
                    + "TENANT_ID VARCHAR(64), APPLY_DEPT_NAME VARCHAR(128), PRIMARY KEY (ID))");
            statement.execute("CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_f82c ON FUNDS_WORK_HOURS (TENANT_ID)");
        }
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.sample", false, true).run(null);
        for (String sql : recording.getExecutedSql()) {
            Assert.assertFalse(sql.startsWith("CREATE INDEX") || sql.startsWith("CREATE UNIQUE INDEX"));
        }
    }

    /**
     * 多表按表名字典序逐表处理
     */
    @Test
    public void testTablesProcessedInNameOrder() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.order", false, true).run(null);
        List<String> executed = recording.getExecutedSql();
        Assert.assertEquals(2, executed.size());
        Assert.assertTrue(executed.get(0).startsWith("CREATE TABLE AAA_TEST"));
        Assert.assertTrue(executed.get(1).startsWith("CREATE TABLE ZZZ_TEST"));
    }

    /**
     * fail-fast=true：DDL 失败终止启动，后续表不再处理
     */
    @Test
    public void testFailFastStopsStartup() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        try {
            runner(recording, "io.schemaforge.it.entity.broken", false, true).run(null);
            Assert.fail("应抛出 DDL 执行失败");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("AAA_BAD"));
        }
        Assert.assertFalse(tableExists(raw, "ZZZ_GOOD"));
    }

    /**
     * fail-fast=false：失败仅记日志继续启动，后续表照常创建
     */
    @Test
    public void testFailFastDisabledContinuesStartup() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.broken", false, false).run(null);
        Assert.assertFalse(tableExists(raw, "AAA_BAD"));
        Assert.assertTrue(tableExists(raw, "ZZZ_GOOD"));
    }

    /**
     * 定义校验先行：字典序在前的正常表也不得执行任何 DDL
     */
    @Test
    public void testValidationFailsBeforeAnyDdl() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        try {
            runner(recording, "io.schemaforge.it.entity.badref", false, true).run(null);
            Assert.fail("应抛出定义校验错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("NO_SUCH_COL"));
        }
        Assert.assertTrue(recording.getExecutedSql().isEmpty());
        Assert.assertFalse(tableExists(raw, "AAA_GOOD"));
    }

    /**
     * 多个 DataSource 且无 @Primary：启动报错且不受 fail-fast 控制，不执行任何 DDL
     */
    @Test
    public void testAmbiguousDataSourceFailsBeforeAnyDdl() throws SQLException {
        JdbcDataSource first = newDatabase();
        JdbcDataSource second = newDatabase();
        RecordingDataSource recordingFirst = new RecordingDataSource(first);
        RecordingDataSource recordingSecond = new RecordingDataSource(second);
        SchemaForgeProperties properties = new SchemaForgeProperties();
        properties.setBasePackages(Collections.singletonList("io.schemaforge.it.entity.sample"));
        properties.setFailFast(false);
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        factory.registerSingleton("firstDataSource", recordingFirst);
        factory.registerSingleton("secondDataSource", recordingSecond);
        try {
            new SchemaForgeRunner(properties, factory).run(null);
            Assert.fail("应抛出 DataSource 配置错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("datasource-bean-name"));
        }
        Assert.assertTrue(recordingFirst.getExecutedSql().isEmpty());
        Assert.assertTrue(recordingSecond.getExecutedSql().isEmpty());
    }

    /**
     * base-packages 不配：默认扫描启动类所在包（@AutoConfigurationPackage 注册信息）
     */
    @Test
    public void testDefaultBasePackagesFromBootMainClass() throws SQLException {
        JdbcDataSource raw = newDatabase();
        RecordingDataSource recording = new RecordingDataSource(raw);
        SchemaForgeProperties properties = new SchemaForgeProperties();
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        factory.registerSingleton("dataSource", recording);
        AutoConfigurationPackages.register(factory, "io.schemaforge.it.entity.sample");
        new SchemaForgeRunner(properties, factory).run(null);
        Assert.assertEquals(6, recording.getExecutedSql().size());
    }

    /**
     * H1 回归：库有 TXORDER 时，getTables 的 _ 通配不得把 T_ORDER 误判为已存在——仍须建表，
     * 且 T_ORDER 列快照不得并入 TXORDER 的列 X
     */
    @Test
    public void testUnderscoreWildcardDoesNotFakeTableExistence() throws SQLException {
        JdbcDataSource raw = newDatabase();
        try (Connection connection = raw.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE TXORDER (X VARCHAR(8))");
        }
        RecordingDataSource recording = new RecordingDataSource(raw);
        runner(recording, "io.schemaforge.it.entity.wildcard", false, true).run(null);
        Assert.assertEquals(Collections.singletonList(
                "CREATE TABLE T_ORDER (ID VARCHAR(32) NOT NULL, NAME VARCHAR(64), PRIMARY KEY (ID))"),
                recording.getExecutedSql());
        Assert.assertTrue(tableExists(raw, "T_ORDER"));
        Assert.assertEquals(new HashSet<>(Arrays.asList("ID", "NAME")),
                columnNames(raw, "T_ORDER"));
    }

    /**
     * H1 回归：等长撞名变体表（TXORDER 含同名别列 ID 与别列 X）不得并入快照——
     * T_ORDER 照常建表、不缺列误判，补齐后再次启动幂等
     */
    @Test
    public void testSameLengthVariantColumnsNotMerged() throws SQLException {
        JdbcDataSource raw = newDatabase();
        try (Connection connection = raw.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE TXORDER (ID VARCHAR(32), X VARCHAR(8))");
        }
        RecordingDataSource recording = new RecordingDataSource(raw);
        SchemaForgeRunner runner = runner(recording, "io.schemaforge.it.entity.wildcard", false, true);
        runner.run(null);
        Assert.assertEquals(Collections.singletonList(
                "CREATE TABLE T_ORDER (ID VARCHAR(32) NOT NULL, NAME VARCHAR(64), PRIMARY KEY (ID))"),
                recording.getExecutedSql());
        Assert.assertEquals(new HashSet<>(Arrays.asList("ID", "NAME")),
                columnNames(raw, "T_ORDER"));
        // 变体表不受影响
        Assert.assertEquals(new HashSet<>(Arrays.asList("ID", "X")),
                columnNames(raw, "TXORDER"));
        recording.getExecutedSql().clear();
        runner.run(null);
        Assert.assertTrue(recording.getExecutedSql().isEmpty());
    }

    /**
     * 构造完整流程执行入口
     */
    private SchemaForgeRunner runner(DataSource dataSource, String basePackage, boolean dryRun, boolean failFast) {
        SchemaForgeProperties properties = new SchemaForgeProperties();
        properties.setBasePackages(Collections.singletonList(basePackage));
        properties.setDryRun(dryRun);
        properties.setFailFast(failFast);
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        factory.registerSingleton("dataSource", dataSource);
        return new SchemaForgeRunner(properties, factory);
    }

    /**
     * 新建独立 H2 内存库（Oracle 兼容模式）并建 OSCAR 注释视图
     */
    private JdbcDataSource newDatabase() throws SQLException {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setUrl("jdbc:h2:mem:schemaforge_it_" + DB_SEQUENCE.incrementAndGet()
                + ";MODE=Oracle;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE OR REPLACE VIEW USER_TAB_COMMENTS AS "
                    + "SELECT TABLE_NAME, REMARKS AS COMMENTS FROM INFORMATION_SCHEMA.TABLES "
                    + "WHERE TABLE_SCHEMA = 'PUBLIC'");
            statement.execute("CREATE OR REPLACE VIEW USER_COL_COMMENTS AS "
                    + "SELECT TABLE_NAME, COLUMN_NAME, REMARKS AS COMMENTS FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE TABLE_SCHEMA = 'PUBLIC'");
        }
        return dataSource;
    }

    private boolean tableExists(DataSource dataSource, String tableName) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                     + "WHERE TABLE_NAME = '" + tableName + "'")) {
            resultSet.next();
            return resultSet.getInt(1) > 0;
        }
    }

    private String queryString(DataSource dataSource, String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getString(1);
        }
    }

    private int columnLength(DataSource dataSource, String tableName, String columnName) throws SQLException {
        return Integer.parseInt(queryString(dataSource, "SELECT CHARACTER_MAXIMUM_LENGTH "
                + "FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = '" + tableName
                + "' AND COLUMN_NAME = '" + columnName + "'"));
    }

    private String columnNullable(DataSource dataSource, String tableName, String columnName) throws SQLException {
        return queryString(dataSource, "SELECT IS_NULLABLE FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME = '" + tableName + "' AND COLUMN_NAME = '" + columnName + "'");
    }

    /**
     * 读取指定表的全部列名集合（精确表名查询，验证快照未并入别表列）
     */
    private Set<String> columnNames(DataSource dataSource, String tableName) throws SQLException {
        Set<String> names = new HashSet<>();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                     + "WHERE TABLE_NAME = '" + tableName + "'")) {
            while (resultSet.next()) {
                names.add(resultSet.getString(1));
            }
        }
        return names;
    }
}