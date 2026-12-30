<div align="center">

# SchemaForge

**注解定义表结构，启动自动补齐 —— 只增不删，幂等安心**

在 Spring Boot 应用启动时自动补齐数据库表结构的轻量 jar：给实体类加注解，启动时把"注解定义的表结构"和"库里的实际结构"做一次差分，**缺表建表、缺列加列、缺索引建索引**。

![JDK 8+](https://img.shields.io/badge/JDK-8%2B-orange?style=flat-square)
![Spring Boot 2.x](https://img.shields.io/badge/Spring%20Boot-2.x-6DB33F?style=flat-square)
![数据库 神通OSCAR / Oracle兼容](https://img.shields.io/badge/%E6%95%B0%E6%8D%AE%E5%BA%93-%E7%A5%9E%E9%80%9AOSCAR%20%2F%20Oracle%E5%85%BC%E5%AE%B9-blue?style=flat-square)
![运行时依赖 零第三方](https://img.shields.io/badge/%E8%BF%90%E8%A1%8C%E6%97%B6%E4%BE%9D%E8%B5%96-%E9%9B%B6%E7%AC%AC%E4%B8%89%E6%96%B9-brightgreen?style=flat-square)
![只增不删·幂等·零侵入](https://img.shields.io/badge/%E5%8F%AA%E5%A2%9E%E4%B8%8D%E5%88%A0%C2%B7%E5%B9%82%E7%AD%89%C2%B7%E9%9B%B6%E4%BE%B5%E5%85%A5-blueviolet?style=flat-square)
![H2测试 94/94](https://img.shields.io/badge/H2%E6%B5%8B%E8%AF%95-94%2F94-brightgreen?style=flat-square)
![版本 1.1.0 软件侧验收通过](https://img.shields.io/badge/%E7%89%88%E6%9C%AC-1.1.0%20%E8%BD%AF%E4%BB%B6%E4%BE%A7%E9%AA%8C%E6%94%B6%E9%80%9A%E8%BF%87-blue?style=flat-square)
![真OSCAR实库验证 未完成](https://img.shields.io/badge/%E7%9C%9FOSCAR%E5%AE%9E%E5%BA%93%E9%AA%8C%E8%AF%81-%E6%9C%AA%E5%AE%8C%E6%88%90-orange?style=flat-square)
![许可证 Apache-2.0](https://img.shields.io/badge/%E8%AE%B8%E5%8F%AF%E8%AF%81-Apache--2.0-blue?style=flat-square)

[🚀 快速开始](#-4-快速开始) · [✨ 特性总览](#-特性总览) · [📜 行为规则](#-9-行为与限制行为规则唯一权威口径) · [🔧 配置](#-7-配置) · [❓ 常见问题](#-10-常见问题)

</div>

> **文档定位**：SchemaForge 1.0.0 已实现并通过 62 项 H2 测试验收；1.1.0 在本文档中增量回填 F3（枚举默认映射）与 F1（脚本导出，新增规则 10）契约，1.1.0 实现见 `docs/test-report-1.1.0.md`。本文档是行为规则的唯一出处；真 OSCAR 实库验证为生产可用门禁，尚未完成。文档导航见 `docs/README.md`。

- **只增不删**、**幂等**、**零侵入**（不依赖 MyBatis-Plus / JPA，只依赖 JDK 和 Spring）
- 行为规则的完整、唯一口径见第 9 节；上线操作与失败处置见第 8 节

---

## 🤔 为什么用 SchemaForge

下面这些场景如果戳中你，这个 jar 就是为你准备的（导览摘要，行为细节以对应章节为准）：

| 你的痛点 | SchemaForge 的答案 | 详见 |
|---|---|---|
| 实体加了字段，库里忘了加列，上线才报"列不存在" | 启动自动差分补齐，缺表建表、缺列加列、缺索引建索引，不用手写 DDL | 第 1、9 节 |
| 不想背迁移框架的版本表与脚本管理负担 | 实体加注解即可，无版本表、零第三方运行时依赖，内网离线只引一个 jar | 第 2 节、第 9 节规则 2 |
| 怕自动化工具误删表、误删列 | 只增不删：不删表、不删列、不改已有列（注释除外） | 第 9 节规则 1 |
| 生产 DDL 必须 DBA 审核、手工执行 | 脚本导出模式：差分 DDL 只写 .sql 交 DBA，一条不执行 | 7.1、第 9 节规则 10 |
| 怕重复启动、多环境发布重复执行 | 幂等：每次启动全量比对，已存在对象跳过 | 第 9 节规则 2 |

---

## ✨ 特性总览

工作原理一图流（摘要，详见第 1、7、9 节）：

```text
实体类 (@AutoTable / @AutoColumn / @AutoIndex)
        │ ① 启动扫描 + 反射解析
        ▼
注解定义的表结构 ─┐
                 │ ② 差分比对（只增不删）
JDBC 读库中现状 ─┘
        │
        ▼
③ 差异动作：建表 / 加列 / 建索引 / 注释
        │
        ├─ 默认模式：逐条执行 DDL + 日志
        ├─ dry-run：只打印计划 DDL，不执行
        └─ script-export：只写 .sql 脚本交 DBA，一条不执行
```

下表只做导览摘要，行为细节以对应章节为准（规则只讲一处）：

| 能力 | 一句话摘要 | 详见 |
|---|---|---|
| ✅ 缺表建表、缺列加列、缺索引建索引 | 启动时按注解定义与库中现状差分补齐 | 第 1、9 节 |
| ✅ 只增不删 | 不删表、不删列、不改已有列（注释除外） | 第 9 节规则 1 |
| ✅ 幂等 | 每次启动全量比对，已存在对象跳过，不需要版本表 | 第 9 节规则 2 |
| ✅ dry-run 预演 | 只打印计划执行的 DDL，不执行 | 第 7 节 |
| ✨ SQL 脚本导出（1.1.0 新增） | 差分 DDL 只写入 .sql 脚本交 DBA 执行，一条不执行 | 7.1、第 9 节规则 10 |
| ✨ 枚举默认映射（1.1.0 新增） | 枚举字段默认 VARCHAR(64)，length 可覆盖 | 6.1 |
| ✅ 定义校验先行 | 定义 / 配置错误在任何 DDL 之前报错终止启动 | 第 9 节规则 8 |
| ✅ 零第三方运行时依赖 | 只依赖 JDK 和 Spring，不依赖 MyBatis-Plus / JPA | 第 2 节 |

> **快速开始路径**：第 3 节引入 jar → 4.1 给实体加注解 → 4.2 启动看日志。上线前按第 8 节先 `dry-run` 预演；生产 DDL 需 DBA 审核时走 7.1 脚本导出。

---

## 🧭 目录

1. [🔄 工作原理](#-1-工作原理) —— 扫描 → 读库 → 差分 → 执行 / 导出
2. [📋 环境要求与兼容边界](#-2-环境要求与兼容边界) —— 支持范围与 1.1.0 版本兼容承诺
3. [📦 引入](#-3-引入) —— 安装 jar 到本地 Maven 仓库、添加依赖
4. [🚀 快速开始](#-4-快速开始) —— 最小注解示例与预期日志
5. [📝 注解参考](#-5-注解参考) —— @AutoTable / @AutoColumn / @AutoIndex 属性表
6. [🔤 映射细则](#-6-映射细则) —— 类型映射、默认值、注释、索引规则
7. [🔧 配置](#-7-配置) —— 全部配置项与 7.1 脚本导出模式
8. [🚦 上线与回滚](#-8-上线与回滚) —— 上线 checklist 与失败处置
9. [📜 行为与限制（行为规则唯一权威口径）](#-9-行为与限制行为规则唯一权威口径) —— 规则 1～10
10. [❓ 常见问题](#-10-常见问题) —— 排查与场景问答
- [📎 附录 A：完整注解示例](#-附录-a完整注解示例) —— 覆盖默认值 / sqlType / 单列索引 / 排除字段
- [📄 许可证](#-许可证) —— Apache-2.0，可自由使用与商用集成
- [📮 联系与支持](#-联系与支持) —— 邮箱与微信赞赏

---

## 🔄 1. 工作原理

1. 启动时扫描 `base-packages` 下带 `@AutoTable` 的实体类，反射出表、列、索引、注释定义
2. 通过 JDBC 读取库中现有的表、列、索引、注释
3. 比对得出差异动作：建表、加列、建索引、更新注释
4. 逐条执行 DDL 并打印日志，或导出为脚本（见 §7）；执行顺序见第 9 节规则 4，日志计数口径见 4.2

---

## 📋 2. 环境要求与兼容边界

| 项 | 要求 |
|---|---|
| JDK | 8 及以上 |
| Spring Boot | 2.x（目标支持，计划验证基线版本 2.2.13）；**3.x 不在本期范围，不要使用** |
| 数据库 | 神通 OSCAR（目标兼容其 Oracle 兼容语法；具体支持版本以实现后的实际验证结果为准） |
| 第三方依赖 | 无（只需引入本 jar） |

**自动装配注册（设计决策）**：本期仅通过 `META-INF/spring.factories` 注册自动配置，这是 Boot 2.x 的官方加载机制，与目标环境匹配、实现最简。

**Spring Boot 3.x 边界**：Boot 3 的自动装配只从 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 加载，不再从 `spring.factories` 读取自动配置（Spring 官方文档已核实）。因此本 jar 在 Boot 3 项目中引入会**静默不生效**：不报错、也不执行任何动作。Boot 3 适配留待后续版本（届时补充 `AutoConfiguration.imports` 注册），本期只做 2.x。

**版本兼容承诺（1.1.0）**：除枚举映射修复外，默认行为与 1.0.0 完全兼容。唯一默认行为变化是枚举字段从 1.0.0 的启动报错变为默认映射 `VARCHAR(64)`（见 6.1）；不配置 `script-export`、实体不含枚举字段时，DDL 输出与日志与 1.0.0 逐字节一致。

---

## 📦 3. 引入

术语约定：引入本 jar 的 Spring Boot 应用，下文统一称**宿主应用**。以下坐标与制品路径按 1.1.0 实际制品书写，照此引入即可。

### 3.1 安装 jar 到本地 Maven 仓库

**方式一：有源码**。在 `schema-forge` 源码目录执行：

```bash
mvn install -DskipTests
```

构建产物在 `target/schema-forge-1.1.0.jar`；`install` 成功后，供宿主应用依赖解析的制品位于本地仓库 `~/.m2/repository/io/schemaforge/schema-forge/1.1.0/`。离线环境可加 `-o`，前提是构建所需的全部插件与依赖已在本地仓库中。

**方式二：只拿到 jar 文件**。用 `install:install-file` 直接入库：

```bash
mvn install:install-file -Dfile=schema-forge-1.1.0.jar -DgroupId=io.schemaforge -DartifactId=schema-forge -Dversion=1.1.0 -Dpackaging=jar
```

### 3.2 宿主应用添加依赖

```xml
<dependency>
    <groupId>io.schemaforge</groupId>
    <artifactId>schema-forge</artifactId>
    <version>1.1.0</version>
</dependency>
```

引入后不需要初始化代码和 `@Enable` 注解，启动时自动装配生效（限 Boot 2.x，边界见第 2 节；关闭方式见第 7 节）。

---

## 🚀 4. 快速开始

### 4.1 给实体类加注解（最小示例）

只要类上标 `@AutoTable` 就纳入管理（规则见第 9 节规则 3）；字段默认全部成为列，写 `@AutoColumn` 只为覆盖默认或补充元数据。

```java
@AutoTable(name = "FUNDS_WORK_HOURS", comment = "工时申请主表")
@AutoIndex(columns = {"TENANT_ID", "APPLY_DEPT_NAME"})
public class FundsWorkHours {

    @AutoColumn(primaryKey = true, length = 64, comment = "主键")
    private String id;

    @AutoColumn(length = 64, nullable = false, comment = "租户ID")
    private String tenantId;

    @AutoColumn(length = 128, comment = "申请部门名称")
    private String applyDeptName;
}
```

`@AutoIndex.columns` 里必须是该表**实际存在的列**（含由字段默认映射生成的列），可写列名或驼峰字段名（见 5.3）。覆盖默认值、`sqlType`、单列索引、排除字段等完整用法见附录 A。

### 4.2 启动应用

正常启动即可，日志（logger 名 `io.schemaforge`）会逐条打印本次比对出的动作。以下为 4.1 最小示例首次建表时的**预期日志**：

```
[schema-forge] 扫描到 1 个 @AutoTable 实体
[schema-forge] 表 FUNDS_WORK_HOURS 不存在 -> CREATE TABLE FUNDS_WORK_HOURS (...)
[schema-forge] CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_<hash> ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME)
[schema-forge] COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'
[schema-forge] COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'
[schema-forge] COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'
[schema-forge] COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'
[schema-forge] 执行完成：共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）
```

（示例中索引名超长被截取，`<hash>` 为 4 位哈希，规则见 6.5。）

**计数口径（设计决策）**：`共 N 条 DDL` **按下发时点统计**所有实际下发数据库的语句——`CREATE TABLE`、`ALTER TABLE ADD`、`CREATE INDEX`、`COMMENT ON` 全部计入，可与逐条日志一一对账；`fail-fast: false` 时执行失败的语句已下发、仍计入。`dry-run` 模式按同一口径统计计划执行的语句（日志示例见第 7 节）。执行阶段获取数据库连接失败属环境错误、无条件终止启动（见第 9 节规则 9）。

**导出模式计数口径**：配 `script-export` 时与执行模式同口径，按实际写入脚本的动作统计，与逐条 `[script-export]` 日志、文件头条数一一对账；`dry-run` 与 `script-export` 叠加时只打印日志不写文件，按计划动作统计（见第 7 节“脚本导出模式”）。

再次启动时结构已齐，不会有动作（幂等，见第 9 节规则 2）。

---

## 📝 5. 注解参考

注解包：`io.schemaforge.annotation`

### 5.1 @AutoTable（标在类上）

标了才纳入管理，不标完全不管（见第 9 节规则 3）。

| 属性 | 默认值 | 说明 |
|---|---|---|
| name | 类名驼峰转大写下划线 | 表名 |
| comment | 空 | 表注释 |

术语约定：本文各表中的默认值「空」统一指**不写该属性或写空字符串**，两者效果相同。

### 5.2 @AutoColumn（标在字段上）

| 属性 | 默认值 | 说明 |
|---|---|---|
| name | 字段名驼峰转大写下划线 | 列名 |
| primaryKey | false | 是否主键，强制 `NOT NULL`；多个字段标 true 即联合主键（列序见下） |
| nullable | true | false 时生成 `NOT NULL`；对主键列不生效 |
| length | 0（未设置，String 默认 255、枚举默认 64） | String 与枚举生效，生成 `VARCHAR(length)`；`length > 0` 时覆盖默认长度 |
| precision / scale | 0 / 0 | 仅 BigDecimal / Double / Float 生效；precision = 0 时用 6.1 的类型默认，precision > 0 时生成 `DECIMAL(precision, scale)` |
| defaultValue | 空 | 默认值，写法见 6.3 |
| comment | 空 | 列注释 |
| sqlType | 空 | 直接指定 SQL 类型，优先于一切类型映射，如 `"CLOB"`、`"DATE"` |
| ignore | false | true 时该字段不建列 |
| index | false | true 时建该列的单列普通索引 |

以下三条为固定设计规则：

- **precision / scale**：`precision = 0` 视为未设置，使用 6.1 的类型默认并忽略 scale；`precision > 0` 时 **scale 按字面值生效（含 0）**。因此 `DECIMAL(10,0)` 只写 `precision = 10` 即可（scale 默认就是 0），不需要任何额外属性。
- **主键强制 NOT NULL**：`primaryKey = true` 的列一律生成 `NOT NULL`，符合数据库主键语义；主键字段无需再写 `nullable = false`。
- **列序字典序**：联合主键列序与 `CREATE TABLE` 的列顺序一律按**列名字典序**排列，与字段声明顺序无关（Java 反射取字段的顺序跨 JVM 不保证一致，字典序保证确定性），与加列顺序口径一致（见第 9 节规则 4）。

### 5.3 @AutoIndex（标在类上，可重复标注）

只用于**联合索引、唯一索引**；单列普通索引在字段上写 `@AutoColumn(index = true)` 即可（见 5.2）。

| 属性 | 默认值 | 说明 |
|---|---|---|
| name | 自动生成 | 索引名，可选，生成规则见 6.5 |
| columns | 必填 | 列数组，按书写顺序建联合索引；可写数据库列名或驼峰字段名（见下） |
| unique | false | true 时生成 `CREATE UNIQUE INDEX` |

- **名称归一化**：columns 每一项统一做"驼峰转大写下划线"转换后与列名匹配；已是大写下划线的列名经转换不变，因此 `tenantId` 与 `TENANT_ID` 两种写法等价，一条规则同时收下。
- **引用不存在的列**：归一化后仍无法在该表最终表结构中找到对应列时，**启动即报错**，错误信息指出表名与列名，不执行任何 DDL（定义校验，见第 9 节规则 8）。

---

## 🔤 6. 映射细则

### 6.1 默认类型映射（数值默认精度的唯一口径）

| Java 类型 | 默认 SQL 类型 |
|---|---|
| String | VARCHAR(255) |
| Java 枚举 | VARCHAR(64)（length 可覆盖；默认按存 name() 设计，宿主 ORM 存 ordinal 时用 sqlType 指定数值类型） |
| Integer / int | INTEGER |
| Long / long | NUMBER(19) |
| Short / short | NUMBER(5) |
| Byte / byte | NUMBER(3) |
| BigDecimal | DECIMAL(18,2) |
| Double / double / Float / float | DECIMAL(18,4) |
| Boolean / boolean | NUMBER(1) |
| Date / java.sql.Date / Timestamp / LocalDate / LocalDateTime | TIMESTAMP |
| byte[] | BLOB |

- **表中未列出的 Java 类型无默认映射，启动即报错**（定义校验，见第 9 节规则 8），请用 `sqlType` 指定类型或 `ignore` 排除该字段。
- **枚举映射**：工具默认按存 `name()` 设计列类型（`VARCHAR(64)`）；宿主 ORM 存 ordinal 时用 `sqlType` 指定数值类型（如 `@AutoColumn(sqlType = "INTEGER")`）。默认长度 64 对超长枚举名可能不够，建列时可用 `length` 预留更大长度；已有列不论类型一律不改，枚举新增值不触发 DDL（见第 9 节规则 1、第 10 节）。
- 数值默认精度以本表为准：BigDecimal 为 DECIMAL(18,2)，Double / Float 为 DECIMAL(18,4)；5.2 中填写的 precision / scale 用于覆盖此默认。
- Double / Float 存金额等精确数值有精度隐患，建议改用 BigDecimal，或用 `sqlType` 显式指定类型。
- 映射不合心意时用 `@AutoColumn(sqlType = "...")` 直接指定。

### 6.2 不建列的字段

父类（`Object` 除外）声明的字段一并纳入建列；父子同名字段视为重复列名，启动即报错（见第 9 节规则 8）。

以下字段跳过，不参与比对也不建列：

| 写法 | 场景 |
|---|---|
| `@AutoColumn(ignore = true)` | 显式排除 |
| `@TableField(exist = false)` | MyBatis-Plus 习惯写法，自动识别（按注解类名反射，不引入 MyBatis-Plus 依赖） |
| `transient` 修饰 | 自动跳过 |
| `static` 字段 | 自动跳过（如 `serialVersionUID`） |

已知取舍：`@TableField` 按**简单类名**反射识别，任何同名的第三方注解若无 `exist()` 方法会启动报错。

### 6.3 默认值

`defaultValue` 是**原样拼进 SQL `DEFAULT` 后面的字面量**，字符串要自带单引号：

| 场景 | 写法 | 生成 SQL |
|---|---|---|
| 数值 | `defaultValue = "0"` | `DEFAULT 0` |
| 小数 | `defaultValue = "0.00"` | `DEFAULT 0.00` |
| 字符串 | `defaultValue = "'0'"`、`defaultValue = "'待审批'"` | `DEFAULT '0'` |
| 时间函数 | `defaultValue = "SYSDATE"` | `DEFAULT SYSDATE` |
| 不设默认值 | 空（不写或写空字符串，见 5.1 约定） | 不生成 `DEFAULT` |

- 字符串里的单引号写两遍：`defaultValue = "'it''s'"` → `DEFAULT 'it''s'`
- 与 `nullable = false` 同时写时生成 `DEFAULT x NOT NULL`
- **建表和新增列时生效**，新增列的 `DEFAULT` 随 `ALTER TABLE ... ADD` 一起下发
- **已有列的默认值不修改**（见第 9 节规则 1）

**警示：非空表新增无默认值的 NOT NULL 列会失败。** 按 Oracle 兼容语义，对已有数据的表执行 `ALTER TABLE ADD` 一个 `NOT NULL` 且无 `DEFAULT` 的列会报错（ORA-01758 同类错误）；默认 `fail-fast: true` 时将终止启动（见第 8 节）。给非空表加此类列，请先配 `defaultValue`，或手工处理存量数据后再加。

### 6.4 表注释与列注释

| 位置 | 写法 | 生成语句 |
|---|---|---|
| 表注释 | `@AutoTable(comment = "...")` | `COMMENT ON TABLE 表名 IS '...'` |
| 列注释 | `@AutoColumn(comment = "...")` | `COMMENT ON COLUMN 表名.列名 IS '...'` |

- **新建表 / 新增列**：按注解写入注释（统一在注释阶段执行，见第 9 节规则 4）
- **已有表 / 已有列**：注解上写了 `comment` 且与库里现有注释不一致时，执行 `COMMENT ON` 更新（只改注释元数据，不动数据）
- **注解不写 `comment`（空）**：不管库里原注释，不清空
- **单引号自动转义**：comment 文本中的单引号由工具自动加倍（写 `it's` 生成 `IS 'it''s'`），注解里原样书写即可；注意这与 `defaultValue` 的原样拼接（见 6.3）不同，不要自行写两遍
- 库里现有注释通过 OSCAR 的 `USER_TAB_COMMENTS` / `USER_COL_COMMENTS` 视图读取比对；**USER_ 视图只覆盖当前连接用户自身 schema**，跨 schema 管理表的场景不在本期设计范围
- 不自动读 JavaDoc（运行时反射拿不到），注释请写进 `comment` 属性

### 6.5 索引规则

- **索引名自动生成**：`@AutoIndex.name` 不填时，全名为 `IDX_<表名>_<列1>_<列2>...`（列名按 columns 书写顺序、以 `_` 连接）；`@AutoColumn(index = true)` 的单列索引全名为 `IDX_<表名>_<列名>`。
- **超长截取（30 字符上限，来自 Oracle 兼容的标识符长度限制）**：全名不超过 30 字符时直接使用；超过时取**全名前 25 字符 + `_` + 4 位哈希**。哈希 = 全名（UTF-8 字节）MD5 十六进制小写表示的**前 4 位**。同一索引定义任何时候生成同一名字，确定可复现。
- **重复定义去重**：名称、列序、唯一性完全相同的重复索引定义自动去重保留一个，不算撞名。
- **撞名处理**：同一张表内，两个定义不同的索引生成或指定了相同名字（含自动名哈希碰撞、显式重名），或显式 `name` 超过 30 字符，**启动即报错**（定义校验，见第 9 节规则 8）；与**库里已有索引**同名则按下一条"同名跳过"。关键索引想要可读名字时可显式指定 `name`。
- **比对只按索引名**：库里该表已有同名索引就跳过，不核对列、不修改、不删除。因此自动命名时改索引列会生成新名字、建出新索引而旧索引保留；显式命名时改列则因同名被跳过、不生效。想改已有索引须手工 `DROP` 后重建（见第 10 节）。

---

## 🔧 7. 配置

全部有默认值，**不配置即可使用**：

```yaml
schemaforge:
  enabled: true             # 总开关，默认 true（引入 jar 即开）；配 false 关闭
  dry-run: false            # true：只在日志打印将要执行的 DDL，不执行
  fail-fast: true           # DDL 执行失败抛异常终止启动；false 则仅记 error 日志继续启动
  script-export: ""         # 非空开启导出模式：差分 DDL 只写入该目录下的 .sql 文件，不执行，应用照常启动；空（默认）= 关闭
  base-packages: []         # 扫描 @AutoTable 的包；不配 = 启动类所在包
  datasource-bean-name: ""  # 指定 DataSource 的 bean 名；空 = 自动选择（规则见下）
```

**DataSource 选择规则（设计决策）**：`datasource-bean-name` 非空时用指定 bean（bean 不存在则启动报错）；为空时，容器中只有一个 DataSource 就直接用，多个则取 `@Primary` 标注的那个；多个且无 `@Primary` 时**启动报错**，提示显式指定。以上校验错误不受 `fail-fast` 控制（见第 9 节规则 8）。多数据源场景仍建议先用 dry-run 日志确认目标库无误再正式开启。

**dry-run 日志示例**：同为 4.1 最小示例首次建表，每条语句带 `[dry-run]` 标记，汇总行与计数口径和执行日志一致（见 4.2）：

```
[schema-forge] 扫描到 1 个 @AutoTable 实体
[schema-forge] [dry-run] 只在日志打印将要执行的 DDL，不执行
[schema-forge] [dry-run] 表 FUNDS_WORK_HOURS 不存在 -> CREATE TABLE FUNDS_WORK_HOURS (...)
[schema-forge] [dry-run] CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_<hash> ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME)
[schema-forge] [dry-run] COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'
[schema-forge] [dry-run] COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'
[schema-forge] [dry-run] COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'
[schema-forge] [dry-run] COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'
[schema-forge] [dry-run] 计划执行：共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）
```

- 上线前先用 `dry-run` 预演，完整流程见第 8 节。

### 7.1 脚本导出模式（script-export）

`schemaforge.script-export` 配非空目录即进入导出模式：扫描 → 解析 → 读库 → 定义校验 → 差分流程与默认完全一致，差分结果不再交给执行器，而是写入该目录下的 `.sql` 脚本文件，**一条 DDL 不执行**，应用照常启动。一个配置项同时承担开关与输出目录，不新增额外模式枚举。

**与 `enabled` / `dry-run` / `fail-fast` 的组合语义**

| enabled | script-export | dry-run | 行为 |
|---|---|---|---|
| false | 任意 | 任意 | 完全不动作（总开关优先级最高，不导出不执行） |
| true | 空 | false | 执行 DDL（默认行为，与 1.0.0 一致） |
| true | 空 | true | 只打印 dry-run 日志（与 1.0.0 一致） |
| true | 非空 | false | **只导出不执行**；启动时打一条 WARN：`script-export 已开启，本次只导出脚本不执行 DDL` |
| true | 非空 | true | 只打日志不写文件、不建目录（日志带 `[dry-run]` 标记） |

- **导出覆盖执行**：`script-export` 非空且 `dry-run=false` 时只落盘导出，不执行任何 DDL；只有把 `script-export` 清空或关闭 `enabled` 才回到执行模式。
- **`dry-run` 优先于落盘**：`dry-run=true` 且 `script-export` 非空时只打印计划执行的日志（并提示 script-export 在 dry-run 下不写文件），**不写文件、不建目录**；仅 `dry-run=false` 才实际落盘。
- **`fail-fast` 不参与导出**：导出模式不执行 DDL，没有“DDL 执行失败继续启动”的语义；但落盘 IO 失败无条件终止启动（见下）。
- **无结构差异不产文件**：实际落盘导出（`dry-run=false`）下差分为空时不创建目录、不生成脚本，只打日志 `[schema-forge] [script-export] 无结构差异，未生成脚本`；`dry-run` 叠加时按 dry-run 计划日志输出。

**文件命名、目录与落盘**

- 文件名 `schemaforge_<yyyyMMdd-HHmmss>.sql`（启动时的本地时间）；**只增不覆盖**，同一秒内多次导出依次追加 `_2`、`_3`… 序号，不覆盖已有脚本。
- 导出目录不存在时自动创建（支持多级目录）。
- 内容采用“同目录临时文件写完 + 原子改名（move）落盘”，失败时清理临时文件，**不会留下半成品或损坏文件**；`CREATE_NEW` 仅用于保证文件名竞争不覆盖。
- 目录创建、写文件或原子改名失败一律**无条件终止启动**（不受 `fail-fast` 控制），异常信息包含相关路径（见第 9 节规则 10）。
- 时间戳文件长期累积需自行归档；多次启动无差异时不会堆积空文件。

**文件内容与文件头**

文件按第 9 节规则 4 的契约顺序输出，每条 SQL 以 `;` 结尾，按表分段注释；文件头条数、分类计数由实际动作列表统计生成，与逐条日志、汇总日志一一对账：

```sql
-- SchemaForge 1.1.0 结构增量脚本
-- 生成时间: 2026-12-30 15:30:00  目标schema: MYAPP  宿主应用: funds-app
-- 共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）
-- 执行顺序已按工具契约排好：表名字典序；表内 建表→加列→建索引→注释。请整文件顺序执行。
-- 语法按 Oracle 兼容族，OSCAR 版本以实库验证为准。
-- 注意: 导出模式不执行 DDL，忘关会导致结构静默不对齐；DDL 隐式提交，中途失败无法整体回滚，已执行部分重启工具会幂等跳过。

-- ===== 表 FUNDS_WORK_HOURS =====
CREATE TABLE FUNDS_WORK_HOURS (APPLY_DEPT_NAME VARCHAR(128), ID VARCHAR(64) NOT NULL, TENANT_ID VARCHAR(64) NOT NULL, PRIMARY KEY (ID));
CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_<hash> ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME);
COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表';
COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称';
COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键';
COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID';
```

- 目标 schema 来自 JDBC 驱动 `getSchema()`；驱动未提供或调用异常时写 `未知（驱动未提供）`。
- 宿主应用名取 `spring.application.name`；未配置时写 `未知（未配置 spring.application.name）`。
- **显著提示**：导出模式不执行 DDL，忘记关闭/清空 `script-export` 会导致后续结构变更只落文件、库不自动补齐，形成静默不对齐；DBA 执行后务必关回执行模式并重启确认零动作。

**导出日志样例**（4.1 最小示例首次建表；汇总行打印文件绝对路径）：

```
[schema-forge] script-export 已开启，本次只导出脚本不执行 DDL
[schema-forge] 扫描到 1 个 @AutoTable 实体
[schema-forge] [script-export] 表 FUNDS_WORK_HOURS 不存在 -> CREATE TABLE FUNDS_WORK_HOURS (...)
[schema-forge] [script-export] CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_<hash> ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME)
[schema-forge] [script-export] COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'
[schema-forge] [script-export] COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'
[schema-forge] [script-export] COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'
[schema-forge] [script-export] COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'
[schema-forge] [script-export] 导出完成：共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）-> /abs/path/sql-export/schemaforge_20261230-153000.sql
```

**DBA 执行后的自然幂等**

- DBA 整份执行脚本后，应用重启（执行模式或导出模式均可）会全量比对当前库结构：无差异则零动作、不产文件，无需任何“已执行”登记。
- DBA 只执行了脚本前半段：下次启动只补齐/导出剩余差异动作，已执行部分靠现状比对跳过（与第 8 节失败续补口径一致）。
- 若导出模式用于生产交付，DBA 执行完成后按第 8 节 checklist 将 `script-export` 清空（或设为关闭）并重启确认零动作，恢复默认执行模式。

---

## 🚦 8. 上线与回滚

OSCAR/Oracle 的 DDL 隐式提交，**没有事务级回滚**（见第 9 节规则 4）。上线遵循"先预演、再执行、失败人工兜底"。

**上线 checklist**

1. 确认宿主应用为 Spring Boot 2.x（见第 2 节）。
2. 设 `schemaforge.dry-run: true` 启动一次，逐条核对日志中计划执行的 DDL（见第 7 节）。
   - 可选（生产 DDL 需 DBA 审核时）：`dry-run` 预演无误后改配 `schemaforge.script-export`（同时保持 `dry-run: false`）导出脚本，交 DBA 执行；执行后重启应用靠幂等确认结构齐备（见 7.1）。
3. 重点核对：非空表新增无默认值的 NOT NULL 列（见 6.3）；库里已有同名索引被跳过（见 6.5）；目标库 / schema 是否符合预期（见 6.4 与第 7 节 DataSource 选择规则）。
4. 多节点部署：只让一个节点开启，或先单节点启动完成结构补齐（见第 9 节规则 6）。
5. 核对无误后把 `dry-run` 改回 false 正式上线，并检查执行日志。
   - 若本次走导出模式：DBA 执行脚本后，必须将 `schemaforge.script-export` 清空（或关闭 `enabled`）并重启应用，确认日志零动作（幂等），并确认 `script-export` 已清空/关闭，防止后续结构变更静默漂移（见 7.1 与规则 10）。

**失败处置与"回滚"**

- `fail-fast: true`（默认）时 DDL 失败会终止启动；已成功执行的 DDL 因隐式提交而保留，工具不会自动撤销。
- 恢复路径：按错误日志定位 → 手工修复（补齐剩余结构，或 `DROP` 本次误建的对象）→ 重新启动，靠幂等自动跳过已完成部分（见第 9 节规则 2）。
- 紧急关闭：配 `schemaforge.enabled: false` 后重启，即完全停止任何动作（见第 7 节）。

---

## 📜 9. 行为与限制（行为规则唯一权威口径）

1. **只增不删**：不删表、不删列，不改已有列的类型、长度、可空性、默认值。已存在的列以库里现状为准，注解上改了对该列不生效（**注释除外**，见 6.4）。
2. **幂等**：每次启动全量比对所有 `@AutoTable` 表，缺什么补什么，已存在的对象跳过，不需要版本表；导出模式下无结构差异不生成脚本文件（见第 7 节）。
3. **只管标了 `@AutoTable` 的类**，其它表（平台表、存量表）一律不碰。扫描沿用 Spring 默认候选规则：抽象类、非静态内部类标了 `@AutoTable` 也会被跳过（已知取舍）。
4. **执行顺序（写死）**：按**表名字典序**逐表处理；每张表内依次为 **建表（列序见 5.2）→ 加列（`ALTER TABLE ADD`，按列名字典序）→ 建索引（按索引名字典序）→ 注释（`COMMENT ON`，先表注释、后列注释按列名字典序）**。新建表 / 新建列的注释也统一在注释阶段写入，不随建表语句附带。DDL 隐式提交，中途失败无法整体回滚；`fail-fast: true` 时抛异常终止启动，已成功执行的保留。处置流程见第 8 节。
5. **名称按大写比对**：表名、列名、索引名不带引号、统一按大写处理，注解里大小写不敏感。
6. **单实例假设**：多节点同时启动可能同时尝试同一条 DDL，不做分布式锁；多实例部署时只让一个节点开启，或先单节点启动完成建表。
7. 同一个类可以同时是 MyBatis-Plus 实体，两边注解互不影响。
8. **定义校验先行**：索引引用不存在的列（见 5.3）、索引撞名或显式名超长（见 6.5）、同一表名被多个实体映射、同表列名重复（含父子同名字段，见 6.2）、字段类型无默认映射（见 6.1）、DataSource 无法确定（见第 7 节）等定义与配置错误，以及**读取库中现有结构失败**，一律在**执行任何 DDL 之前**报错终止启动，错误信息指出具体表 / 列 / 索引 / bean 名。此类错误不受 `fail-fast` 控制——`fail-fast` 只控制 DDL 执行失败。
9. **环境错误无条件终止**：执行阶段获取数据库连接失败视为环境错误，无条件终止启动，不受 `fail-fast` 控制（计数口径见 4.2）；脚本导出落盘 IO 失败同属无条件终止，见规则 10。
10. **脚本导出模式**：`script-export` 非空时只导出脚本、不执行任何 DDL（`dry-run` 叠加时只打日志，不写文件、不建目录，见第 7 节）；无结构差异不生成脚本文件（与规则 2 呼应）；导出目录创建、写文件或原子改名失败一律**无条件终止启动**，不受 `fail-fast` 控制，异常信息包含路径，且不留下半成品文件（与规则 9 同族）。

> 规则编号说明：规则 10 为 1.1.0 新增（F1 脚本导出）；规则 11 预留给 1.2.0 的 F2（本版不实施）。

---

## ❓ 10. 常见问题

**Q：加了新字段，启动后没建列？**
按顺序排查：① 类是否在 `base-packages` 扫描范围内，且未被 Spring 默认候选规则跳过（抽象类、非静态内部类，见第 9 节规则 3）；② 字段是否被 `static`、`transient`、`@TableField(exist = false)`、`@AutoColumn(ignore = true)` 跳过（见 6.2）；③ `enabled` 是否被配成 false；④ `dry-run` 是否为 true（看日志有无计划执行的 DDL）。

**Q：表已存在，但字段长度 / 类型和注解不一致怎么办？**
工具不会修改已有列（见第 9 节规则 1），请手工执行 SQL 处理。

**Q：枚举字段默认建什么列？宿主 ORM 存枚举序号（ordinal）怎么办？**
默认 `VARCHAR(64)`（`length` 可覆盖；工具默认按存 `name()` 设计列类型）；宿主 ORM 存 ordinal 时用 `@AutoColumn(sqlType = "INTEGER")` 等 `sqlType` 指定数值类型（见 6.1）。

**Q：枚举新增值后长度不够怎么办？**
工具不改已有列（见第 9 节规则 1），枚举新增值不触发任何 DDL；若新值 `name()` 超出列长度，插入时数据库会报超长错误。请在首次建列时按最长枚举名用 `length` 预留（如 `@AutoColumn(length = 128)`），或手工执行 `ALTER TABLE ... MODIFY` 扩列；手工扩列后重启工具仍不会改动该列。

**Q：字段从实体里删了或者改成 ignore，库里的列会删吗？**
不会，保留原列（见第 9 节规则 1）。

**Q：想显式指定 DECIMAL(10,0) 怎么写？**
只写 `@AutoColumn(precision = 10)` 即可：precision > 0 时 scale 按字面值生效，默认就是 0（见 5.2）。

**Q：怎么确认启动时会执行哪些 DDL？**
配 `schemaforge.dry-run: true` 启动一次，看日志里打印的 SQL（见第 7、8 节）。

**Q：测试 / 生产环境误建表风险？**
只对带 `@AutoTable` 的实体有动作；上线前按第 8 节用 `dry-run` 预演，或 `enabled: false` 关闭。

**Q：DDL 执行到一半失败怎么办？**
已执行的 DDL 因隐式提交而保留，默认 `fail-fast: true` 会终止启动。按错误日志定位后手工补齐或清理，再重启靠幂等续补，详见第 8 节"失败处置与回滚"。

**Q：多实例同时启动会怎样？**
不做分布式锁，可能并发执行同一条 DDL 而报错。只让一个节点开启，或先单节点启动完成结构补齐（见第 9 节规则 6）。

**Q：想改已有索引的列或唯一性怎么办？**
比对只按索引名（见 6.5）：自动命名时改列会建出新名字的索引、旧索引保留；显式命名时同名跳过、改列不生效。请手工 `DROP` 旧索引后重启让工具按新注解建，或直接手工建新索引。注意：对已有重复数据的非空表建唯一索引会失败。

**Q：生产库不让程序直接执行 DDL 怎么办？**
配 `schemaforge.script-export: ./sql-export`（同时保持 `dry-run: false`）启动一次，只导出 `.sql` 脚本、不执行任何 DDL；DBA 审核并执行脚本后重启应用，靠幂等确认结构已齐（零动作、不产文件）。流程与 checklist 见 7.1 与第 8 节。

**Q：配了 `script-export` 又配了 `dry-run: true`，会写文件吗？**
不会。`dry-run=true` 时只打印带 `[dry-run]` 标记的日志，不写文件、不建目录；只有 `dry-run=false` 才落盘导出（见 7.1 组合表）。

**Q：导出后忘记清空 `script-export` 会怎样？**
后续启动仍处于导出模式：只把差异写进新的 `.sql` 文件，不在库里执行 DDL，容易形成“以为已自动建表/加列”的结构静默不对齐。DBA 执行脚本后务必清空或关闭 `script-export`，重启确认零动作（见第 8 节 checklist 第 5 步与规则 10）。

**Q：导出脚本写到一半失败会留下坏文件吗？**
不会。脚本先写同目录临时文件，写完再原子改名落盘，失败时清理临时文件；IO 失败无条件终止启动且异常含路径（见规则 10）。

---

## 📎 附录 A：完整注解示例

覆盖默认值、`sqlType`、单列索引、排除字段等用法（最小示例见 4.1；示例中 `@AutoIndex` 引用的列均真实存在）：

```java
@AutoTable(name = "FUNDS_WORK_HOURS", comment = "工时申请主表")
@AutoIndex(columns = {"TENANT_ID", "APPLY_DEPT_NAME"})
public class FundsWorkHours {

    @AutoColumn(primaryKey = true, length = 64, comment = "主键")
    private String id;

    @AutoColumn(length = 64, nullable = false, index = true, comment = "租户ID")
    private String tenantId;

    @AutoColumn(length = 128, nullable = false, comment = "申请部门名称")
    private String applyDeptName;

    @AutoColumn(precision = 10, scale = 2, defaultValue = "0.00", nullable = false, comment = "学习工时合计")
    private BigDecimal studyHoursSum;

    @AutoColumn(sqlType = "CLOB", comment = "差异摘要JSON")
    private String diffSummaryJson;

    @AutoColumn(length = 1000, comment = "备注")
    private String remark;

    private Timestamp createTime;        // 不写注解，按默认映射 -> TIMESTAMP（见 6.1）

    @TableField(exist = false)           // MyBatis-Plus 展示字段，不建列（见 6.2）
    private String projectName;

    @AutoColumn(ignore = true)           // 显式排除，不建列（见 6.2）
    private String tempFlag;
}
```

注意：本示例按**新建表**场景书写。对非空表新增无默认值的 NOT NULL 列有失败风险（见 6.3）。

---

## 📄 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源（Copyright 2026 wuzijian）：可自由使用、修改、分发与商用集成（含闭源项目），需保留版权与许可声明；含明确的专利授权条款。完整文本见仓库根目录 [LICENSE](LICENSE)。

---

## 📮 联系与支持

- **邮箱**：[2311574419@qq.com](mailto:2311574419@qq.com)（问题反馈、使用交流欢迎来信）

如果 SchemaForge 帮你省下了手写 DDL 的时间，欢迎请作者喝杯咖啡 ☕

<div align="center">
<img src="wechat-pay.jpg" alt="作者微信收款码" width="300" />
</div>

---

> **延伸阅读**：文档导航与版本状态总览见 `docs/README.md`；1.1.0 变更摘要见 `docs/CHANGELOG-1.1.0.md`，升级指引见 `docs/upgrade-guide-1.1.0.md`，真 OSCAR 实库验证清单见 `docs/oscar-verification-1.1.0.md`。