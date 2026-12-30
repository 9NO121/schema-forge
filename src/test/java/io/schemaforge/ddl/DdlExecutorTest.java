package io.schemaforge.ddl;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.Assert;
import org.junit.Test;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.diff.SchemaDiffer;
import io.schemaforge.it.entity.sample.FundsWorkHours;
import io.schemaforge.scan.EntityParser;
import io.schemaforge.testsupport.RecordingDataSource;

/**
 * DDL 执行器测试：计数口径（全部下发语句计入）、dry-run 同口径计计划语句且不执行、fail-fast 行为。
 *
 * @author wuzijian
 */
public class DdlExecutorTest {

    /**
     * dry-run：返回计划条数（与执行同口径），不触碰数据源（传 null 也不报错）
     */
    @Test
    public void testDryRunCountsWithoutExecuting() {
        List<DdlAction> actions = sampleActions();
        int planned = new DdlExecutor().execute(actions, null, true, true);
        Assert.assertEquals(6, planned);
    }

    /**
     * 真实执行：共 6 条 DDL 全部下发（建表 1、建索引 1、注释 4），逐条可对账
     */
    @Test
    public void testExecuteCountsAllIssuedStatements() throws SQLException {
        RecordingDataSource dataSource = new RecordingDataSource(newH2("executor_count"));
        int issued = new DdlExecutor().execute(sampleActions(), dataSource, false, true);
        Assert.assertEquals(6, issued);
        Assert.assertEquals(6, dataSource.getExecutedSql().size());
    }

    /**
     * fail-fast=true：DDL 失败抛异常终止
     */
    @Test
    public void testFailFastThrows() {
        RecordingDataSource dataSource = new RecordingDataSource(newH2("executor_failfast"));
        List<DdlAction> actions = Arrays.asList(
                new DdlAction(DdlAction.Kind.CREATE_TABLE, "CREATE TABLE BROKEN (X VARCHAR()", "坏语句"),
                new DdlAction(DdlAction.Kind.CREATE_TABLE, "CREATE TABLE OK_AFTER (ID VARCHAR(8))", "好语句"));
        try {
            new DdlExecutor().execute(actions, dataSource, false, true);
            Assert.fail("应抛出 DDL 执行失败");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("CREATE TABLE BROKEN"));
        }
        Assert.assertEquals(1, dataSource.getExecutedSql().size());
    }

    /**
     * fail-fast=false：失败仅记日志继续，后续语句照常下发，计数含已下发语句
     */
    @Test
    public void testFailFastDisabledContinues() throws SQLException {
        JdbcDataSource raw = newH2("executor_continue");
        RecordingDataSource dataSource = new RecordingDataSource(raw);
        List<DdlAction> actions = Arrays.asList(
                new DdlAction(DdlAction.Kind.CREATE_TABLE, "CREATE TABLE BROKEN (X VARCHAR()", "坏语句"),
                new DdlAction(DdlAction.Kind.CREATE_TABLE, "CREATE TABLE OK_AFTER (ID VARCHAR(8))", "好语句"));
        int issued = new DdlExecutor().execute(actions, dataSource, false, false);
        Assert.assertEquals(2, issued);
        Assert.assertTrue(tableExists(raw, "OK_AFTER"));
    }

    private List<DdlAction> sampleActions() {
        return new SchemaDiffer().diff(new EntityParser().parse(FundsWorkHours.class), null);
    }

    private JdbcDataSource newH2(String name) {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setUrl("jdbc:h2:mem:schemaforge_" + name + ";MODE=Oracle;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        return dataSource;
    }

    private boolean tableExists(JdbcDataSource dataSource, String tableName) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = '" + tableName + "'")) {
            resultSet.next();
            return resultSet.getInt(1) > 0;
        }
    }
}