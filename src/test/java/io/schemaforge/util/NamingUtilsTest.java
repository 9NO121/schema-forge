package io.schemaforge.util;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Assert;
import org.junit.Test;

/**
 * 命名与索引名截取哈希规则测试。
 *
 * @author wuzijian
 */
public class NamingUtilsTest {

    /**
     * 驼峰转大写下划线：驼峰、已大写下划线、连续大写等写法
     */
    @Test
    public void testToUpperUnderscore() {
        Assert.assertEquals("TENANT_ID", NamingUtils.toUpperUnderscore("tenantId"));
        Assert.assertEquals("TENANT_ID", NamingUtils.toUpperUnderscore("TENANT_ID"));
        Assert.assertEquals("FUNDS_WORK_HOURS", NamingUtils.toUpperUnderscore("FundsWorkHours"));
        Assert.assertEquals("APPLY_DEPT_NAME", NamingUtils.toUpperUnderscore("applyDeptName"));
        Assert.assertEquals("ID", NamingUtils.toUpperUnderscore("id"));
        Assert.assertEquals("URL_VALUE", NamingUtils.toUpperUnderscore("URLValue"));
    }

    /**
     * 全名不超过 30 字符直接使用
     */
    @Test
    public void testShortIndexNameUnchanged() {
        Assert.assertEquals("IDX_T1_ID", NamingUtils.generateIndexName("T1", Collections.singletonList("ID")));
    }

    /**
     * 超长截取：全名前 25 字符 + "_" + 全名 UTF-8 MD5 十六进制小写前 4 位（固定向量，确定可复现）
     */
    @Test
    public void testTruncatedIndexNameWithHash() {
        String expected = "IDX_FUNDS_WORK_HOURS_TENA_f82c";
        String actual = NamingUtils.generateIndexName("FUNDS_WORK_HOURS",
                Arrays.asList("TENANT_ID", "APPLY_DEPT_NAME"));
        Assert.assertEquals(expected, actual);
        Assert.assertEquals(30, actual.length());
        // 同一索引定义任何时候生成同一名字
        Assert.assertEquals(actual, NamingUtils.generateIndexName("FUNDS_WORK_HOURS",
                Arrays.asList("TENANT_ID", "APPLY_DEPT_NAME")));
    }

    /**
     * 边界：全名恰 30 字符不截取，31 字符截取
     */
    @Test
    public void testIndexNameLengthBoundary() {
        // IDX_(4) + 表名(10) + _(1) + 列名(15) = 30
        String table = "ABCDEFGHIJ";
        String column30 = "KLMNOPQRSTUVWXY";
        String full30 = "IDX_" + table + "_" + column30;
        Assert.assertEquals(30, full30.length());
        Assert.assertEquals(full30, NamingUtils.generateIndexName(table, Collections.singletonList(column30)));

        String column31 = column30 + "Z";
        String full31 = "IDX_" + table + "_" + column31;
        Assert.assertEquals(31, full31.length());
        String truncated = NamingUtils.generateIndexName(table, Collections.singletonList(column31));
        Assert.assertEquals(30, truncated.length());
        Assert.assertTrue(truncated.startsWith(full31.substring(0, 25) + "_"));
    }
}