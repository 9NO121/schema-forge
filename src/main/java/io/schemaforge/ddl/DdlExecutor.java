package io.schemaforge.ddl;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.schemaforge.SchemaForgeException;

/**
 * DDL 执行器：逐条打印日志并下发语句，按类别统计计数；dry-run 只打印计划不执行（同一计数口径）。
 * <p>fail-fast 只控制 DDL 执行失败：true 抛异常终止启动，false 记 error 日志继续。</p>
 *
 * @author wuzijian
 */
public class DdlExecutor {

    /**
     * 契约约定 logger 名 io.schemaforge
     */
    private static final Logger LOGGER = LoggerFactory.getLogger("io.schemaforge");

    /**
     * 日志统一前缀
     */
    private static final String LOG_PREFIX = "[schema-forge] ";

    /**
     * dry-run 日志标记
     */
    private static final String DRY_RUN_MARK = "[dry-run] ";

    /**
     * 执行（或预演）DDL 动作序列。
     *
     * @param actions    按契约顺序排列的动作列表
     * @param dataSource 目标数据源
     * @param dryRun     true 时只打印计划语句不执行
     * @param failFast   DDL 执行失败是否抛异常终止启动
     * @return 实际下发（dry-run 时为计划）的 DDL 条数，与日志计数同口径
     */
    public int execute(List<DdlAction> actions, DataSource dataSource, boolean dryRun, boolean failFast) {
        if (dryRun) {
            executeDryRun(actions);
            return actions.size();
        }
        Map<DdlAction.Kind, Integer> counts = new EnumMap<>(DdlAction.Kind.class);
        int issued = 0;
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            for (DdlAction action : actions) {
                LOGGER.info(LOG_PREFIX + action.getLogText());
                issued++;
                count(counts, action.getKind());
                try {
                    statement.execute(action.getSql());
                } catch (SQLException e) {
                    LOGGER.error(LOG_PREFIX + "DDL 执行失败：" + action.getSql(), e);
                    if (failFast) {
                        throw new SchemaForgeException("DDL 执行失败（fail-fast 终止启动，已执行的 DDL 因隐式提交保留）："
                                + action.getSql(), e);
                    }
                }
            }
        } catch (SQLException e) {
            throw new SchemaForgeException("获取数据库连接或释放资源失败", e);
        }
        LOGGER.info(LOG_PREFIX + "执行完成：共 " + issued + " 条 DDL" + formatCounts(counts));
        return issued;
    }

    /**
     * dry-run：按同一口径统计计划执行的语句，只打印不执行
     */
    private void executeDryRun(List<DdlAction> actions) {
        LOGGER.info(LOG_PREFIX + DRY_RUN_MARK + "只在日志打印将要执行的 DDL，不执行");
        Map<DdlAction.Kind, Integer> counts = new EnumMap<>(DdlAction.Kind.class);
        for (DdlAction action : actions) {
            LOGGER.info(LOG_PREFIX + DRY_RUN_MARK + action.getLogText());
            count(counts, action.getKind());
        }
        LOGGER.info(LOG_PREFIX + DRY_RUN_MARK + "计划执行：共 " + actions.size() + " 条 DDL" + formatCounts(counts));
    }

    /**
     * 分类计数累加
     */
    private void count(Map<DdlAction.Kind, Integer> counts, DdlAction.Kind kind) {
        counts.merge(kind, 1, Integer::sum);
    }

    /**
     * 计数明细文案：（建表 a、加列 b、建索引 c、注释 d）
     */
    private String formatCounts(Map<DdlAction.Kind, Integer> counts) {
        return "（建表 " + counts.getOrDefault(DdlAction.Kind.CREATE_TABLE, 0)
                + "、加列 " + counts.getOrDefault(DdlAction.Kind.ADD_COLUMN, 0)
                + "、建索引 " + counts.getOrDefault(DdlAction.Kind.CREATE_INDEX, 0)
                + "、注释 " + counts.getOrDefault(DdlAction.Kind.COMMENT, 0) + "）";
    }
}