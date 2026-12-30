# SchemaForge 设计规格（实现契约）

在 Spring Boot 应用启动时自动补齐数据库表结构的轻量 jar：给实体类加注解，启动时把"注解定义的表结构"和"库里的实际结构"做一次差分，**缺表建表、缺列加列、缺索引建索引**。

> **文档定位**：SchemaForge 项目尚未实现，本文档是设计先行的**实现契约**——文中描述的行为、规则、默认值与日志口径即实现必须达成的目标，实现者可照此文档直接开发。实现完成并按本文档验证后，本文档转为使用文档。

- **只增不删**、**幂等**、**零侵入**（不依赖 MyBatis-Plus / JPA，只依赖 JDK 和 Spring）
- 行为规则的完整、唯一口径见第 9 节；上线操作与失败处置见第 8 节

## 目录

1. 工作原理
2. 环境要求与兼容边界
3. 引入
4. 快速开始
5. 注解参考
6. 映射细则
7. 配置
8. 上线与回滚
9. 行为与限制（行为规则唯一权威口径）
10. 常见问题
- 附录 A：完整注解示例

## 1. 工作原理

1. 启动时扫描 `base-packages` 下带 `@AutoTable` 的实体类，反射出表、列、索引、注释定义
2. 通过 JDBC 读取库中现有的表、列、索引、注释
3. 比对得出差异动作：建表、加列、建索引、更新注释
4. 逐条执行 DDL 并打印日志（执行顺序见第 9 节规则 4，日志计数口径见 4.2）

## 2. 环境要求与兼容边界

| 项 | 要求 |
|---|---|
| JDK | 8 及以上 |
| Spring Boot | 2.x（目标支持，计划验证基线版本 2.2.13）；**3.x 不在本期范围，不要使用** |
| 数据库 | 神通 OSCAR（目标兼容其 Oracle 兼容语法；具体支持版本以实现后的实际验证结果为准） |
| 第三方依赖 | 无（只需引入本 jar） |

**自动装配注册（设计决策）**：本期仅通过 `META-INF/spring.factories` 注册自动配置，这是 Boot 2.x 的官方加载机制，与目标环境匹配、实现最简。

**Spring Boot 3.x 边界**：Boot 3 的自动装配只从 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 加载，不再从 `spring.factories` 读取自动配置（Spring 官方文档已核实）。因此本 jar 在 Boot 3 项目中引入会**静默不生效**：不报错、也不执行任何动作。Boot 3 适配留待后续版本（届时补充 `AutoConfiguration.imports` 注册），本期只做 2.x。

## 3. 引入

术语约定：引入本 jar 的 Spring Boot 应用，下文统一称**宿主应用**。以下坐标与制品路径为设计约定，实现完成后按此方式引入。

### 3.1 安装 jar 到本地 Maven 仓库

**方式一：有源码**。在 `schema-forge` 源码目录执行：

```bash
mvn install -DskipTests
```

构建产物在 `target/schema-forge-1.0.0.jar`；`install` 成功后，供宿主应用依赖解析的制品位于本地仓库 `~/.m2/repository/io/schemaforge/schema-forge/1.0.0/`。离线环境可加 `-o`，前提是构建所需的全部插件与依赖已在本地仓库中。

**方式二：只拿到 jar 文件**。用 `install:install-file` 直接入库：

```bash
mvn install:install-file -Dfile=schema-forge-1.0.0.jar -DgroupId=io.schemaforge -DartifactId=schema-forge -Dversion=1.0.0 -Dpackaging=jar
```

### 3.2 宿主应用添加依赖

```xml
<dependency>
    <groupId>io.schemaforge</groupId>
    <artifactId>schema-forge</artifactId>
    <version>1.0.0</version>
</dependency>
```

引入后不需要初始化代码和 `@Enable` 注解，启动时自动装配生效（限 Boot 2.x，边界见第 2 节；关闭方式见第 7 节）。

## 4. 快速开始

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

再次启动时结构已齐，不会有动作（幂等，见第 9 节规则 2）。

## 5. 注解参考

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
| length | 0（未设置，String 用默认 255） | 仅 String 生效，生成 `VARCHAR(length)` |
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

## 6. 映射细则

### 6.1 默认类型映射（数值默认精度的唯一口径）

| Java 类型 | 默认 SQL 类型 |
|---|---|
| String | VARCHAR(255) |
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

## 7. 配置

全部有默认值，**不配置即可使用**：

```yaml
schemaforge:
  enabled: true             # 总开关，默认 true（引入 jar 即开）；配 false 关闭
  dry-run: false            # true：只在日志打印将要执行的 DDL，不执行
  fail-fast: true           # DDL 执行失败抛异常终止启动；false 则仅记 error 日志继续启动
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

## 8. 上线与回滚

OSCAR/Oracle 的 DDL 隐式提交，**没有事务级回滚**（见第 9 节规则 4）。上线遵循"先预演、再执行、失败人工兜底"。

**上线 checklist**

1. 确认宿主应用为 Spring Boot 2.x（见第 2 节）。
2. 设 `schemaforge.dry-run: true` 启动一次，逐条核对日志中计划执行的 DDL（见第 7 节）。
3. 重点核对：非空表新增无默认值的 NOT NULL 列（见 6.3）；库里已有同名索引被跳过（见 6.5）；目标库 / schema 是否符合预期（见 6.4 与第 7 节 DataSource 选择规则）。
4. 多节点部署：只让一个节点开启，或先单节点启动完成结构补齐（见第 9 节规则 6）。
5. 核对无误后把 `dry-run` 改回 false 正式上线，并检查执行日志。

**失败处置与"回滚"**

- `fail-fast: true`（默认）时 DDL 失败会终止启动；已成功执行的 DDL 因隐式提交而保留，工具不会自动撤销。
- 恢复路径：按错误日志定位 → 手工修复（补齐剩余结构，或 `DROP` 本次误建的对象）→ 重新启动，靠幂等自动跳过已完成部分（见第 9 节规则 2）。
- 紧急关闭：配 `schemaforge.enabled: false` 后重启，即完全停止任何动作（见第 7 节）。

## 9. 行为与限制（行为规则唯一权威口径）

1. **只增不删**：不删表、不删列，不改已有列的类型、长度、可空性、默认值。已存在的列以库里现状为准，注解上改了对该列不生效（**注释除外**，见 6.4）。
2. **幂等**：每次启动全量比对所有 `@AutoTable` 表，缺什么补什么，已存在的对象跳过，不需要版本表。
3. **只管标了 `@AutoTable` 的类**，其它表（平台表、存量表）一律不碰。扫描沿用 Spring 默认候选规则：抽象类、非静态内部类标了 `@AutoTable` 也会被跳过（已知取舍）。
4. **执行顺序（写死）**：按**表名字典序**逐表处理；每张表内依次为 **建表（列序见 5.2）→ 加列（`ALTER TABLE ADD`，按列名字典序）→ 建索引（按索引名字典序）→ 注释（`COMMENT ON`，先表注释、后列注释按列名字典序）**。新建表 / 新建列的注释也统一在注释阶段写入，不随建表语句附带。DDL 隐式提交，中途失败无法整体回滚；`fail-fast: true` 时抛异常终止启动，已成功执行的保留。处置流程见第 8 节。
5. **名称按大写比对**：表名、列名、索引名不带引号、统一按大写处理，注解里大小写不敏感。
6. **单实例假设**：多节点同时启动可能同时尝试同一条 DDL，不做分布式锁；多实例部署时只让一个节点开启，或先单节点启动完成建表。
7. 同一个类可以同时是 MyBatis-Plus 实体，两边注解互不影响。
8. **定义校验先行**：索引引用不存在的列（见 5.3）、索引撞名或显式名超长（见 6.5）、同一表名被多个实体映射、同表列名重复（含父子同名字段，见 6.2）、字段类型无默认映射（见 6.1）、DataSource 无法确定（见第 7 节）等定义与配置错误，以及**读取库中现有结构失败**，一律在**执行任何 DDL 之前**报错终止启动，错误信息指出具体表 / 列 / 索引 / bean 名。此类错误不受 `fail-fast` 控制——`fail-fast` 只控制 DDL 执行失败。
9. **环境错误无条件终止**：执行阶段获取数据库连接失败视为环境错误，无条件终止启动，不受 `fail-fast` 控制（计数口径见 4.2）。

## 10. 常见问题

**Q：加了新字段，启动后没建列？**
按顺序排查：① 类是否在 `base-packages` 扫描范围内，且未被 Spring 默认候选规则跳过（抽象类、非静态内部类，见第 9 节规则 3）；② 字段是否被 `static`、`transient`、`@TableField(exist = false)`、`@AutoColumn(ignore = true)` 跳过（见 6.2）；③ `enabled` 是否被配成 false；④ `dry-run` 是否为 true（看日志有无计划执行的 DDL）。

**Q：表已存在，但字段长度 / 类型和注解不一致怎么办？**
工具不会修改已有列（见第 9 节规则 1），请手工执行 SQL 处理。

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

## 附录 A：完整注解示例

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