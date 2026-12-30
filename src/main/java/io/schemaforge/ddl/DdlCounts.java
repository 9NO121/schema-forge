package io.schemaforge.ddl;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * DDL 动作分类计数工具：执行日志、dry-run 日志与脚本导出文件头 / 汇总行共用同一统计口径，
 * 保证按实际动作列表统计且一一对账。
 *
 * @author wuzijian
 */
public final class DdlCounts {

    private DdlCounts() {
    }

    /**
     * 按动作类别统计动作数量。
     *
     * @param actions 动作列表
     * @return 动作类别 → 数量（未出现的类别不放入映射）
     */
    public static Map<DdlAction.Kind, Integer> count(List<DdlAction> actions) {
        Map<DdlAction.Kind, Integer> counts = new EnumMap<>(DdlAction.Kind.class);
        for (DdlAction action : actions) {
            counts.merge(action.getKind(), 1, Integer::sum);
        }
        return counts;
    }

    /**
     * 计数明细文案：（建表 a、加列 b、建索引 c、注释 d）
     *
     * @param counts 分类计数
     * @return 计数明细文案
     */
    public static String format(Map<DdlAction.Kind, Integer> counts) {
        return "（建表 " + counts.getOrDefault(DdlAction.Kind.CREATE_TABLE, 0)
                + "、加列 " + counts.getOrDefault(DdlAction.Kind.ADD_COLUMN, 0)
                + "、建索引 " + counts.getOrDefault(DdlAction.Kind.CREATE_INDEX, 0)
                + "、注释 " + counts.getOrDefault(DdlAction.Kind.COMMENT, 0) + "）";
    }
}
