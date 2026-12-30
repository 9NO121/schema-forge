package io.schemaforge.script;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.ddl.DdlAction;
import io.schemaforge.ddl.DdlCounts;

/**
 * SQL 脚本导出器：导出模式下不执行任何 DDL，把按契约顺序排列的差分动作写入脚本文件并打印日志。
 * <p>文件名 schemaforge_&lt;yyyyMMdd-HHmmss&gt;.sql，只增不覆盖，同秒冲突追加 _2、_3；
 * 内容先写同目录临时文件再原子改名落盘，失败清理临时文件与占位文件、不留半成品；
 * 目录创建、写文件、原子改名等 IO 失败一律抛出 {@link SchemaForgeException} 终止启动。</p>
 *
 * @author wuzijian
 */
public class ScriptExporter {

    /**
     * 契约约定 logger 名 io.schemaforge
     */
    private static final Logger LOGGER = LoggerFactory.getLogger("io.schemaforge");

    /**
     * 日志统一前缀
     */
    private static final String LOG_PREFIX = "[schema-forge] ";

    /**
     * 导出日志标记
     */
    private static final String SCRIPT_EXPORT_MARK = "[script-export] ";

    /**
     * 脚本头版本标识
     */
    private static final String SCRIPT_VERSION = "1.1.0";

    /**
     * 无结构差异日志文案
     */
    private static final String NO_DIFF_MESSAGE = "无结构差异，未生成脚本";

    /**
     * 驱动未提供 schema 时的展示文案
     */
    private static final String UNKNOWN_SCHEMA = "未知（驱动未提供）";

    /**
     * 未配置宿主应用名时的展示文案
     */
    private static final String UNKNOWN_APPLICATION = "未知（未配置 spring.application.name）";

    /**
     * 脚本文件名前缀
     */
    private static final String FILE_NAME_PREFIX = "schemaforge_";

    /**
     * 脚本文件后缀
     */
    private static final String FILE_NAME_SUFFIX = ".sql";

    /**
     * 临时文件后缀
     */
    private static final String TEMP_FILE_SUFFIX = ".tmp";

    /**
     * 文件时间戳格式（本地时间 yyyyMMdd-HHmmss）
     */
    private static final DateTimeFormatter FILE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    /**
     * 文件头生成时间格式（本地时间 yyyy-MM-dd HH:mm:ss）
     */
    private static final DateTimeFormatter HEADER_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 时间源（默认系统时钟；文件时间戳使用其本地时区，测试可注入固定 Clock）
     */
    private final Clock clock;

    /**
     * 使用系统默认时区系统时钟构造导出器。
     */
    public ScriptExporter() {
        this(Clock.systemDefaultZone());
    }

    /**
     * 使用指定时间源构造导出器。
     *
     * @param clock 时间源（不可为空；文件时间戳与文件头时间使用其本地时区）
     */
    public ScriptExporter(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock 不能为空");
    }

    /**
     * 导出 DDL 动作到脚本文件；无动作时不产文件、不建目录，只打印日志。
     *
     * @param actions         按契约顺序排列的动作列表
     * @param exportDirectory 导出目录（非空）
     * @param schemaName      目标 schema（驱动未提供时为 null，文件头写“未知（驱动未提供）”）
     * @param applicationName 宿主应用名（可为空，文件头写默认文案）
     * @return 导出文件的绝对路径；无动作未导出时返回 null
     */
    public Path export(List<DdlAction> actions, String exportDirectory, String schemaName, String applicationName) {
        if (actions == null || actions.isEmpty()) {
            LOGGER.info("{}{}{}", LOG_PREFIX, SCRIPT_EXPORT_MARK, NO_DIFF_MESSAGE);
            return null;
        }
        if (isBlank(exportDirectory)) {
            throw new SchemaForgeException("导出脚本失败：导出目录不能为空");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Map<DdlAction.Kind, Integer> counts = DdlCounts.count(actions);
        byte[] content = buildContent(actions, counts, now, schemaName, applicationName)
                .getBytes(StandardCharsets.UTF_8);
        Path directory;
        try {
            directory = Paths.get(exportDirectory).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            throw new SchemaForgeException("导出脚本失败：导出目录路径非法 " + exportDirectory, e);
        }
        Path targetFile;
        try {
            Files.createDirectories(directory);
            targetFile = writeAtomically(directory, FILE_NAME_PREFIX + FILE_TIME_FORMATTER.format(now), content);
        } catch (IOException e) {
            throw new SchemaForgeException("导出脚本失败（目录 " + directory + "）：" + e.getMessage(), e);
        }
        for (DdlAction action : actions) {
            LOGGER.info("{}{}{}", LOG_PREFIX, SCRIPT_EXPORT_MARK, action.getLogText());
        }
        LOGGER.info("{}{}导出完成：共 {} 条 DDL{}-> {}", LOG_PREFIX, SCRIPT_EXPORT_MARK, actions.size(),
                DdlCounts.format(counts), targetFile);
        return targetFile;
    }

    /**
     * 生成脚本文件内容：文件头统计由实际动作列表生成，正文按传入顺序逐条输出并以分号结尾，按表分段注释
     */
    private String buildContent(List<DdlAction> actions, Map<DdlAction.Kind, Integer> counts, LocalDateTime now,
                                String schemaName, String applicationName) {
        StringBuilder builder = new StringBuilder(1024);
        builder.append("-- SchemaForge ").append(SCRIPT_VERSION).append(" 结构增量脚本\n");
        builder.append("-- 生成时间: ").append(HEADER_TIME_FORMATTER.format(now))
                .append("  目标schema: ").append(displaySchema(schemaName))
                .append("  宿主应用: ").append(displayApplication(applicationName)).append('\n');
        builder.append("-- 共 ").append(actions.size()).append(" 条 DDL").append(DdlCounts.format(counts)).append('\n');
        builder.append("-- 执行顺序已按工具契约排好：表名字典序；表内 建表→加列→建索引→注释。请整文件顺序执行。\n");
        builder.append("-- 语法按 Oracle 兼容族，OSCAR 版本以实库验证为准。\n");
        builder.append("-- 注意: 导出模式不执行 DDL，忘关会导致结构静默不对齐；DDL 隐式提交，中途失败无法整体回滚，"
                + "已执行部分重启工具会幂等跳过。\n");
        String lastTable = null;
        for (DdlAction action : actions) {
            String tableName = action.getTableName();
            if (tableName != null && !tableName.equals(lastTable)) {
                builder.append("\n-- ===== 表 ").append(tableName).append(" =====\n");
                lastTable = tableName;
            }
            builder.append(action.getSql()).append(";\n");
        }
        return builder.toString();
    }

    /**
     * 同目录临时文件写完 + 原子改名落盘；文件名用 CREATE_NEW 占位保证只增不覆盖与同秒序号竞争；
     * 任一步失败清理临时文件与占位文件，不留半成品
     */
    private Path writeAtomically(Path directory, String fileBase, byte[] content) throws IOException {
        Path tempFile = null;
        Path targetFile = null;
        try {
            tempFile = Files.createTempFile(directory, "." + fileBase + "-", TEMP_FILE_SUFFIX);
            writeTempFile(tempFile, content);
            targetFile = reserveTarget(directory, fileBase);
            moveIntoPlace(tempFile, targetFile);
            Path exported = targetFile;
            tempFile = null;
            targetFile = null;
            return exported;
        } catch (IOException e) {
            String targetInfo = targetFile == null ? "" : "（目标文件 " + targetFile + "）";
            throw new IOException("路径 " + directory + targetInfo + "：" + e.getMessage(), e);
        } finally {
            deleteQuietly(tempFile);
            deleteQuietly(targetFile);
        }
    }

    /**
     * 用 CREATE_NEW 占位最终文件名：已存在则依次尝试 _2、_3，保证只增不覆盖
     */
    private Path reserveTarget(Path directory, String fileBase) throws IOException {
        for (int sequence = 1; ; sequence++) {
            String fileName = sequence == 1
                    ? fileBase + FILE_NAME_SUFFIX
                    : fileBase + "_" + sequence + FILE_NAME_SUFFIX;
            Path candidate = directory.resolve(fileName);
            try {
                return Files.createFile(candidate);
            } catch (FileAlreadyExistsException e) {
                // 同秒文件名冲突，按 _2、_3 递增
            }
        }
    }

    /**
     * 写临时文件内容（默认 UTF-8 字节直接写入；包级可见便于测试模拟写失败）
     *
     * @param tempFile 临时文件
     * @param content  脚本文本字节
     * @throws IOException 写失败
     */
    void writeTempFile(Path tempFile, byte[] content) throws IOException {
        Files.write(tempFile, content);
    }

    /**
     * 原子改名临时文件到目标文件（包级可见便于测试模拟改名失败）
     *
     * @param tempFile   临时文件
     * @param targetFile 目标文件（已由 CREATE_NEW 占位）
     * @throws IOException 改名失败
     */
    void moveIntoPlace(Path tempFile, Path targetFile) throws IOException {
        Files.move(tempFile, targetFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * 清理失败残留的临时文件或占位文件，清理异常不覆盖原始失败原因
     */
    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            LOGGER.warn("{}清理导出残留文件失败：{}", LOG_PREFIX, path, e);
        }
    }

    /**
     * 目标 schema 展示文案：驱动未提供（null 或空白）时写“未知（驱动未提供）”
     */
    private String displaySchema(String schemaName) {
        return isBlank(schemaName) ? UNKNOWN_SCHEMA : schemaName.trim();
    }

    /**
     * 宿主应用展示文案：未配置时写默认文案
     */
    private String displayApplication(String applicationName) {
        return isBlank(applicationName) ? UNKNOWN_APPLICATION : applicationName.trim();
    }

    /**
     * 判断字符串是否为 null 或仅空白
     */
    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
