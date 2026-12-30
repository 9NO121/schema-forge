package io.schemaforge.autoconfigure;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.core.env.Environment;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.config.SchemaForgeProperties;
import io.schemaforge.ddl.DdlAction;
import io.schemaforge.ddl.DdlExecutor;
import io.schemaforge.diff.SchemaDiffer;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.scan.EntityParser;
import io.schemaforge.scan.EntityScanner;
import io.schemaforge.schema.DatabaseSchemaReader;
import io.schemaforge.script.ScriptExporter;
import io.schemaforge.validate.DefinitionValidator;

/**
 * 启动执行入口：容器就绪后扫描 → 解析 → 读库 → 定义校验（先于任何 DDL）→ 差分 → 按契约顺序执行或导出脚本。
 *
 * @author wuzijian
 */
public class SchemaForgeRunner implements ApplicationRunner {

    /**
     * 契约约定 logger 名 io.schemaforge
     */
    private static final Logger LOGGER = LoggerFactory.getLogger("io.schemaforge");

    /**
     * 日志统一前缀
     */
    private static final String LOG_PREFIX = "[schema-forge] ";

    /**
     * 导出模式启动告警文案
     */
    private static final String SCRIPT_EXPORT_WARN = "script-export 已开启，本次只导出脚本不执行 DDL";

    /**
     * dry-run 与导出模式叠加时的提示文案
     */
    private static final String DRY_RUN_SCRIPT_EXPORT_TIP = "[dry-run] script-export 已配置，但 dry-run 模式只打印日志不写文件";

    /**
     * 导出日志标记
     */
    private static final String SCRIPT_EXPORT_MARK = "[script-export] ";

    /**
     * 无结构差异日志文案
     */
    private static final String NO_DIFF_MESSAGE = "无结构差异，未生成脚本";

    /**
     * 容器环境 bean 名（Spring ApplicationContext 标准注册名）
     */
    private static final String ENVIRONMENT_BEAN_NAME = "environment";

    /**
     * 宿主应用名配置项
     */
    private static final String APPLICATION_NAME_PROPERTY = "spring.application.name";

    /**
     * 配置项
     */
    private final SchemaForgeProperties properties;

    /**
     * 容器 bean 工厂（用于 DataSource 选择与启动类包定位）
     */
    private final ConfigurableListableBeanFactory beanFactory;

    /**
     * 时间源（默认系统时钟；用于脚本导出的文件时间戳与文件头时间）
     */
    private final Clock clock;

    /**
     * 构造启动执行入口（默认系统时钟）。
     *
     * @param properties  配置项
     * @param beanFactory 容器 bean 工厂
     */
    public SchemaForgeRunner(SchemaForgeProperties properties, BeanFactory beanFactory) {
        this(properties, beanFactory, Clock.systemDefaultZone());
    }

    /**
     * 构造启动执行入口（可注入时间源，用于稳定测试同秒序号与文件头时间）。
     *
     * @param properties  配置项
     * @param beanFactory 容器 bean 工厂
     * @param clock       时间源（不可为空）
     */
    public SchemaForgeRunner(SchemaForgeProperties properties, BeanFactory beanFactory, Clock clock) {
        this.properties = properties;
        this.beanFactory = (ConfigurableListableBeanFactory) beanFactory;
        this.clock = Objects.requireNonNull(clock, "clock 不能为空");
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }
        String scriptExportPath = resolveScriptExportPath();
        boolean exportConfigured = scriptExportPath != null;
        if (exportConfigured && !properties.isDryRun()) {
            LOGGER.warn("{}{}", LOG_PREFIX, SCRIPT_EXPORT_WARN);
        }
        List<Class<?>> entityClasses = new EntityScanner().scan(resolveBasePackages());
        LOGGER.info("{}扫描到 {} 个 @AutoTable 实体", LOG_PREFIX, entityClasses.size());
        if (entityClasses.isEmpty()) {
            if (exportConfigured && !properties.isDryRun()) {
                LOGGER.info("{}{}{}", LOG_PREFIX, SCRIPT_EXPORT_MARK, NO_DIFF_MESSAGE);
            }
            return;
        }
        DataSource dataSource = new DataSourceResolver().resolve(beanFactory, properties.getDatasourceBeanName());

        EntityParser parser = new EntityParser();
        List<TableDefinition> tables = new ArrayList<>(entityClasses.size());
        for (Class<?> entityClass : entityClasses) {
            tables.add(parser.parse(entityClass));
        }
        // 执行顺序写死：表名字典序逐表处理
        tables.sort((left, right) -> left.getName().compareTo(right.getName()));

        ExistingSchema existingSchema = readExistingTables(dataSource, tables);
        Map<String, DatabaseTable> existingTables = existingSchema.getTables();
        // 定义校验先行：任何 DDL 之前报错终止，不受 fail-fast 控制
        new DefinitionValidator().validate(tables, existingTables);

        SchemaDiffer differ = new SchemaDiffer();
        List<DdlAction> actions = new ArrayList<>();
        for (TableDefinition table : tables) {
            actions.addAll(differ.diff(table, existingTables.get(table.getName())));
        }
        if (exportConfigured) {
            exportOrDryRun(actions, dataSource, existingSchema.getSchemaName(), scriptExportPath);
        } else {
            new DdlExecutor().execute(actions, dataSource, properties.isDryRun(), properties.isFailFast());
        }
    }

    /**
     * 导出分支：dry-run 叠加时只打日志不写文件不建目录；仅 dry-run=false 才落盘导出（覆盖执行）
     */
    private void exportOrDryRun(List<DdlAction> actions, DataSource dataSource, String schemaName,
                                String scriptExportPath) {
        if (properties.isDryRun()) {
            LOGGER.info("{}{}", LOG_PREFIX, DRY_RUN_SCRIPT_EXPORT_TIP);
            new DdlExecutor().execute(actions, dataSource, true, properties.isFailFast());
            return;
        }
        new ScriptExporter(clock).export(actions, scriptExportPath, schemaName, resolveApplicationName());
    }

    /**
     * 解析导出目录：null 或仅空白视为未配置导出模式
     */
    private String resolveScriptExportPath() {
        String configured = properties.getScriptExport();
        if (configured == null || configured.trim().isEmpty()) {
            return null;
        }
        return configured.trim();
    }

    /**
     * 从容器环境解析宿主应用名（spring.application.name），解析失败或未配置返回 null（由导出器写默认文案）
     */
    private String resolveApplicationName() {
        try {
            if (beanFactory.containsBean(ENVIRONMENT_BEAN_NAME)) {
                Object candidate = beanFactory.getBean(ENVIRONMENT_BEAN_NAME);
                if (candidate instanceof Environment) {
                    String name = ((Environment) candidate).getProperty(APPLICATION_NAME_PROPERTY);
                    if (name != null && !name.trim().isEmpty()) {
                        return name.trim();
                    }
                }
            }
        } catch (RuntimeException e) {
            LOGGER.debug("{}读取宿主应用名失败，将使用默认文案：{}", LOG_PREFIX, e.getMessage());
        }
        return null;
    }

    /**
     * 解析扫描包：配置了 base-packages 用配置，否则取启动类所在包（Boot @AutoConfigurationPackage 注册）
     */
    private List<String> resolveBasePackages() {
        List<String> configured = new ArrayList<>();
        for (String basePackage : properties.getBasePackages()) {
            if (basePackage != null && !basePackage.trim().isEmpty()) {
                configured.add(basePackage.trim());
            }
        }
        if (!configured.isEmpty()) {
            return configured;
        }
        if (!AutoConfigurationPackages.has(beanFactory)) {
            throw new SchemaForgeException("无法确定扫描包：未配置 schemaforge.base-packages，"
                    + "且容器中没有启动类包信息（@SpringBootApplication 所在包）");
        }
        return AutoConfigurationPackages.get(beanFactory);
    }

    /**
     * 读取全部涉及表的现有结构快照与当前 schema（只读，先于任何 DDL）
     */
    private ExistingSchema readExistingTables(DataSource dataSource, List<TableDefinition> tables) {
        DatabaseSchemaReader reader = new DatabaseSchemaReader();
        Map<String, DatabaseTable> existingTables = new HashMap<>(tables.size());
        String schemaName;
        try (Connection connection = dataSource.getConnection()) {
            schemaName = reader.resolveSchema(connection);
            for (TableDefinition table : tables) {
                DatabaseTable existing = reader.read(connection, table.getName());
                if (existing != null) {
                    existingTables.put(table.getName(), existing);
                }
            }
        } catch (SQLException e) {
            throw new SchemaForgeException("读取库中现有表结构失败：" + e.getMessage(), e);
        }
        return new ExistingSchema(existingTables, schemaName);
    }

    /**
     * 读库结果：现有结构快照映射与当前 schema（驱动未提供时为 null）
     */
    private static final class ExistingSchema {

        /**
         * 表名 → 现有结构快照
         */
        private final Map<String, DatabaseTable> tables;

        /**
         * 当前连接 schema，驱动未提供时为 null
         */
        private final String schemaName;

        private ExistingSchema(Map<String, DatabaseTable> tables, String schemaName) {
            this.tables = tables;
            this.schemaName = schemaName;
        }

        private Map<String, DatabaseTable> getTables() {
            return tables;
        }

        private String getSchemaName() {
            return schemaName;
        }
    }
}
