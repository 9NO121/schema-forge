package io.schemaforge.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SchemaForge 配置项，前缀 schemaforge，全部有默认值，不配置即可使用。
 *
 * @author wuzijian
 */
@ConfigurationProperties(prefix = "schemaforge")
public class SchemaForgeProperties {

    /**
     * 总开关，默认 true（引入 jar 即开）；配 false 完全停止任何动作
     */
    private boolean enabled = true;

    /**
     * 预演开关，默认 false；true 时只在日志打印将要执行的 DDL，不执行
     */
    private boolean dryRun = false;

    /**
     * DDL 执行失败是否抛异常终止启动，默认 true；false 则仅记 error 日志继续启动。
     * 只控制 DDL 执行失败，定义与配置校验错误不受本开关控制。
     */
    private boolean failFast = true;

    /**
     * 扫描 @AutoTable 的包列表；不配 = 启动类所在包
     */
    private List<String> basePackages = new ArrayList<>();

    /**
     * 指定 DataSource 的 bean 名；空 = 自动选择（唯一或 @Primary，多个无 @Primary 报错）
     */
    private String datasourceBeanName = "";

    /**
     * 脚本导出目录；非空开启导出模式：差分 DDL 只写入该目录下的 .sql 文件，不执行，应用照常启动；空（默认）= 关闭
     */
    private String scriptExport = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isDryRun() {
        return dryRun;
    }

    public void setDryRun(boolean dryRun) {
        this.dryRun = dryRun;
    }

    public boolean isFailFast() {
        return failFast;
    }

    public void setFailFast(boolean failFast) {
        this.failFast = failFast;
    }

    public List<String> getBasePackages() {
        return basePackages;
    }

    public void setBasePackages(List<String> basePackages) {
        this.basePackages = basePackages;
    }

    public String getDatasourceBeanName() {
        return datasourceBeanName;
    }

    public void setDatasourceBeanName(String datasourceBeanName) {
        this.datasourceBeanName = datasourceBeanName;
    }

    public String getScriptExport() {
        return scriptExport;
    }

    public void setScriptExport(String scriptExport) {
        this.scriptExport = scriptExport;
    }
}