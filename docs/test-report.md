# SchemaForge 独立验收报告

> **状态更新（2026-12-30 复检）**：实现方按评审结论修复 H1/M1/M2/L2 后，独立复检**通过**（62/62）。首轮记录完整保留于下文，复检结论与证据见文末「复检（第二轮）」章节。

- **验收日期**：2026-12-30
- **验收对象**：`D:\java\schema-forge` 当前工作区快照（仓库尚无提交，`git status` 全部为未跟踪文件）；独立构建时间 22:35，产物 `target/schema-forge-1.0.0.jar`（40,724 字节，SHA-256 `9066263e0494d45252270d717035d1f6f01bfda4eed97240f578d6b2e6825d6f`）
- **验收依据**：`README.md`（353 行实现契约），重点 §4.2、§5.2、§6、§7、§9
- **验收方式**：独立 `clean package` 离线构建复现 + 已有单元/集成测试证据 + 构建期真实运行日志逐行比对 + jar 解包检查 + 索引名哈希独立复算。未修改任何源码与 README，未写临时验证脚本（已有证据足以覆盖全部检查项）。
- **环境**：JDK8 `C:/Users/23115/.jdks/corretto-1.8.0_504`；Maven 离线（`-o -llr`），本地仓库显式指定 `D:/java/maven_tools/maven_tools/mvn_repository`；零联网。

## 总体结论：通过

检查项 1～3 全部通过，无失败项。检查项 4 所列三项（真实 OSCAR 库、完整 SpringApplication 启动、Boot 3）按任务预设边界如实标注为**无法验证**，不构成失败；其中 OSCAR 真库行为是上线前遗留验证点（见文末建议）。实现方自报的"构建成功、56/56、major 52、日志与 §4.2 一致"经独立复现**全部属实**。

## 检查项清单

### 1. 离线构建 / 测试 / 产物 —— 通过

独立执行（从零 clean 复现，非沿用实现方产物）：

```bash
export JAVA_HOME=C:/Users/23115/.jdks/corretto-1.8.0_504
mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package
```

结果：`BUILD SUCCESS`（Total time 2.846 s），`Tests run: 56, Failures: 0, Errors: 0, Skipped: 0`，产物 `target/schema-forge-1.0.0.jar` 存在。与自报 56/56 一致。

分类明细（9 个测试类，合计 56）：

| 测试类 | 通过/总数 |
|---|---|
| DataSourceResolverTest | 6/6 |
| SchemaForgeAutoConfigurationTest | 4/4 |
| DdlExecutorTest | 4/4 |
| DdlGeneratorTest | 5/5 |
| SchemaDifferTest | 5/5 |
| SchemaForgeH2IntegrationTest | 11/11 |
| EntityParserTest | 10/10 |
| NamingUtilsTest | 4/4 |
| DefinitionValidatorTest | 7/7 |

证据：[build-log.txt](test-evidence/build-log.txt)、[surefire-summary.txt](test-evidence/surefire-summary.txt)。

### 2. 字节码版本 / 自动装配注册 —— 通过

- jar 解包后逐一读取全部 **24 个 class** 文件第 7–8 字节，major version 集合 = **{52}**（Java 8），无一例外。
- jar 内含 `META-INF/spring.factories`，内容：
  `org.springframework.boot.autoconfigure.EnableAutoConfiguration=io.schemaforge.autoconfigure.SchemaForgeAutoConfiguration`
- 机制级佐证：`SchemaForgeAutoConfigurationTest.testListedBySpringFactoriesLoader` 用 Boot 2.x 官方 `SpringFactoriesLoader.loadFactoryNames` 实际加载到该自动配置类；`testAutoConfigurationRegistersRunnerByDefault` 验证默认配置下容器注册 `SchemaForgeRunner`，`testDisabledRegistersNothing` 验证 `schemaforge.enabled=false` 时完全不注册。

### 3. 契约关键行为

#### 3a. 首建顺序与 §4.2 预期日志逐行一致 —— 通过

从本次独立构建的真实运行日志（H2 集成测试段，build-log.txt 第 227–234 行）提取首建 8 行，与 §4.2 预期文本（`(...)` 按 4.1 注解 + §6.1 映射 + §9.4 列字典序展开、`<hash>` 按 §6.5 规则取值）做 `diff` 比对：**8/8 行完全一致，零差异**。

关键行实样：

```
[schema-forge] 扫描到 1 个 @AutoTable 实体
[schema-forge] 表 FUNDS_WORK_HOURS 不存在 -> CREATE TABLE FUNDS_WORK_HOURS (APPLY_DEPT_NAME VARCHAR(128), ID VARCHAR(64) NOT NULL, TENANT_ID VARCHAR(64) NOT NULL, PRIMARY KEY (ID))
[schema-forge] CREATE INDEX IDX_FUNDS_WORK_HOURS_TENA_f82c ON FUNDS_WORK_HOURS (TENANT_ID, APPLY_DEPT_NAME)
[schema-forge] COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'
[schema-forge] COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'
[schema-forge] COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'
[schema-forge] COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'
[schema-forge] 执行完成：共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）
```

- 计数口径"共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）"逐字符合 §4.2。
- 列注释字典序 APPLY_DEPT_NAME → ID → TENANT_ID 符合 §9.4。
- **索引名独立复算**（不依赖实现方测试）：全名 `IDX_FUNDS_WORK_HOURS_TENANT_ID_APPLY_DEPT_NAME` 共 46 字符 > 30，取前 25 字符 `IDX_FUNDS_WORK_HOURS_TENA` + `_` + MD5 前 4 位；本机 `md5sum` 独立计算得 **f82c**，与日志及 `IDX_FUNDS_WORK_HOURS_TENA_f82c` 一致。
- 测试证据：`SchemaForgeH2IntegrationTest.testFirstStartupExecutesInContractOrder` 对 6 条 SQL 全序列精确断言；样本实体 `it/entity/sample/FundsWorkHours.java` 与契约 4.1 逐字一致。
- logger 名为 `io.schemaforge`，符合 §4.2。

证据：[first-startup-log-actual.txt](test-evidence/first-startup-log-actual.txt) vs [first-startup-log-expected.txt](test-evidence/first-startup-log-expected.txt)（diff 为空）。

#### 3b. 幂等：二次启动零 DDL —— 通过

- 测试：`testSecondStartupIdempotent` —— 同一内存库二次 `run()`，`RecordingDataSource` 记录的执行列表为空（断言通过）。
- 日志佐证：二次启动仅打印扫描行后输出 `执行完成：共 0 条 DDL（建表 0、加列 0、建索引 0、注释 0）`，无任何 DDL 下发行（build-log.txt 第 407–408 行附近，23.978→23.985 段）。
- 单测佐证：`SchemaDifferTest.testIdempotentWhenStructureMatches`。

#### 3c. 只增不删：已有列不改、注释不一致才更新 —— 通过

- 测试：`testAddMissingColumnsAndUpdateComments` —— 预建 `ID VARCHAR(10)`、`TENANT_ID` 可空的旧表后启动：仅补 `APPLY_DEPT_NAME` 列；断言库中 ID 长度仍为 10、TENANT_ID 仍可空（注解 `nullable=false` 对已有列不生效）；与库中一致的 TENANT_ID 注释不重发，旧表注释被更新。执行序列精确断言 5 条（加列 1、建索引 1、注释 3）。
- 默认值不改：`SchemaDiffer.appendMissingColumns` 只对缺失列生成 `ALTER TABLE ADD`，全部源码无任何修改已有列类型/长度/可空性/默认值的路径（只增不删由构造保证）；`SchemaDifferTest.testMissingColumnsSortedAndExistingUntouched`、`testCommentUpdateRules` 佐证。
- 索引只按名比对：`testExistingIndexSkippedByName` —— 库里已有同名但列不同的索引被跳过，日志段仅 4 条注释、零建索引（23.936→23.948 段）。

#### 3d. dry-run 零执行且计数同口径 —— 通过

- 测试：`testDryRunExecutesNothing` —— 执行列表为空且 `FUNDS_WORK_HOURS` 表未被创建（双断言通过）。
- 日志佐证（23.959→23.960 段）：逐条 `[dry-run]` 计划语句后输出 `[dry-run] 计划执行：共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）`，与真实执行计数**同口径**。
- 单测佐证：`DdlExecutorTest.testDryRunCountsWithoutExecuting`（DataSource 传 null 也不触碰，返回计划数 6）、`testExecuteCountsAllIssuedStatements`（真实执行返回 6 且记录 6 条）。

#### 3e. 定义校验先行（任何 DDL 前报错，不受 fail-fast 控制）—— 通过

| 场景 | 证据 |
|---|---|
| 索引引用不存在列 | 集成 `testValidationFailsBeforeAnyDdl`：badref 包报错含 `NO_SUCH_COL`，**字典序在前的正常表 AAA_GOOD 也未建**、执行列表为空；单测 `DefinitionValidatorTest.testIndexReferencesMissingColumn`（错误含表名+列名） |
| 索引撞名（显式重名、定义不同） | `DefinitionValidatorTest.testDuplicateIndexNameDifferentDefinition`（错误含表名+索引名）；同定义重复去重不报错 `testIdenticalIndexDefinitionsDeduplicated` |
| 显式索引名超 30 字符 | `DefinitionValidatorTest.testExplicitIndexNameTooLong`（错误含索引名与"30"） |
| DataSource 无法确定 | 集成 `testAmbiguousDataSourceFailsBeforeAnyDdl`：**failFast=false 仍抛异常**、两个数据源均零 DDL；单测 `DataSourceResolverTest` 覆盖指定 bean 不存在 / 多个无 @Primary / 无 DataSource，错误信息含 bean 名与 `datasource-bean-name` 提示 |
| 不受 fail-fast 控制的构造保证 | 校验在 `SchemaForgeRunner.run` 中先于 `DdlExecutor.execute` 执行并直接抛 `SchemaForgeException`；fail-fast 分支仅存在于 DdlExecutor 内部 |

附加覆盖（超出任务最低要求）：重复表名、重复列名校验（`testDuplicateTableName`、`testDuplicateColumnName`）。

#### 3f. fail-fast 两态 —— 通过

- true：`testFailFastStopsStartup` —— AAA_BAD 建表失败抛 `SchemaForgeException`（含表名），后续 ZZZ_GOOD **未创建**。日志可见 ERROR 行后无 ZZZ_GOOD 动作（23.964 段）。
- false：`testFailFastDisabledContinuesStartup` —— AAA_BAD 失败仅记 ERROR 日志，ZZZ_GOOD 照常创建，最终 `执行完成：共 2 条 DDL`（23.952→23.955 段）。
- 单测佐证：`DdlExecutorTest.testFailFastThrows` / `testFailFastDisabledContinues`。
- 配置默认值核对：`SchemaForgeProperties` 中 `enabled=true`、`dryRun=false`、`failFast=true`，与 §7 一致。

#### 3g. DECIMAL(10,0) 只写 precision=10；主键强制 NOT NULL —— 通过

- `EntityParserTest.testPrecisionScaleBoundary`：仅 `precision=10` → `DECIMAL(10,0)`；`precision=10, scale=2` → `DECIMAL(10,2)`；`precision=0, scale=5` → 默认 `DECIMAL(18,2)` 且忽略 scale。
- `DdlGeneratorTest.testDefaultValueRawConcatenation` / `testAddColumn`：生成 `AMOUNT DECIMAL(10,0) DEFAULT 0.00`，加列语句同形态。
- 主键 NOT NULL：`EntityParserTest.testPrimaryKeyForcesNotNull`；`DdlGeneratorTest.testCreateTableSortedColumnsAndCompositePk` 断言联合主键两列均 `NOT NULL` 且 `PRIMARY KEY (APPLE_KEY, ZEBRA_KEY)` 按列名字典序（与字段声明顺序相反）；首建日志 `ID VARCHAR(64) NOT NULL` 佐证。

#### 3h. 多表按表名字典序处理 —— 通过

- 集成 `testTablesProcessedInNameOrder`：order 包两实体，断言第 1 条 `CREATE TABLE AAA_TEST`、第 2 条 `CREATE TABLE ZZZ_TEST`。
- 日志佐证（23.991→23.995 段）：AAA_TEST 先于 ZZZ_TEST。
- 表内顺序（加列按列名字典序、索引按索引名字典序、注释先表后列）：`SchemaDifferTest.testNewTableActionOrderAndCount`、`testMissingColumnsSortedAndExistingUntouched` 及 3a 首建全序列断言佐证。

### 4. 无法验证项（如实标注，非失败）

| 项 | 状态 | 原因与替代证据 |
|---|---|---|
| 真实 OSCAR 库行为 | **无法验证** | 离线环境无 OSCAR 实例与驱动。以 H2 1.4.200 Oracle 兼容模式替代；H2 无 `USER_TAB_COMMENTS`/`USER_COL_COMMENTS`，集成测试用 `INFORMATION_SCHEMA.REMARKS` 建同名视图模拟 OSCAR 注释读取口径（测试类 JavaDoc 已声明）。OSCAR 的标识符长度限制、DDL 隐式提交、ORA-01758 同类行为、注释视图真实口径均未在真库验证。契约 §2 本身约定"具体支持版本以实现后的实际验证结果为准"。 |
| 完整 SpringApplication 启动 | **无法验证** | 测试通过 `AnnotationConfigApplicationContext` + 直调 `SchemaForgeRunner.run()` 覆盖装配与执行流程，未拉起完整 Boot 应用（无宿主应用工程）。`ApplicationRunner` 触发时机、Boot 2.2.13 真实启动序列未端到端验证。 |
| Spring Boot 3.x | **无法验证（契约排除）** | §2 明确本期仅 Boot 2.x，Boot 3 引入会静默不生效（仅 spring.factories 注册，无 AutoConfiguration.imports——jar 解包确认无该文件，与设计一致）。 |

## 失败项详情

无。

## 建议（非阻塞，供 Leader 决策）

1. **上线前真库预演**：OSCAR 真库行为是唯一实质遗留验证点。按契约 §8 checklist，在目标 OSCAR 库以 `dry-run: true` 预演并核对日志后再正式开启；重点确认注释视图读取与 30 字符标识符限制在真库的表现。
2. 仓库当前无任何提交（全部文件未跟踪），建议实现方按流程入库固化本次验收通过的版本（需用户授权，不在本验收职权内）。

## 证据索引

| 文件 | 内容 |
|---|---|
| [test-evidence/build-log.txt](test-evidence/build-log.txt) | 独立 clean package 完整输出（含 56 测试明细与全部真实运行日志） |
| [test-evidence/surefire-summary.txt](test-evidence/surefire-summary.txt) | 9 个测试类逐类通过数 |
| [test-evidence/first-startup-log-actual.txt](test-evidence/first-startup-log-actual.txt) | 首建 8 行实际日志（提取自 build-log 第 227–234 行） |
| [test-evidence/first-startup-log-expected.txt](test-evidence/first-startup-log-expected.txt) | §4.2 预期文本（占位符展开后），与 actual diff 为空 |

复核命令（可复现）：

```bash
export JAVA_HOME=C:/Users/23115/.jdks/corretto-1.8.0_504
cd D:/java/schema-forge
mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package
printf 'IDX_FUNDS_WORK_HOURS_TENANT_ID_APPLY_DEPT_NAME' | md5sum | cut -c1-4   # → f82c
```

---

# 复检（第二轮）：H1/M1/M2/L2 修复验证

- **复检日期**：2026-12-30（首轮之后，实现方自报修复完成、62/62）
- **复检对象**：修复后工作区快照（仓库仍无提交）；独立 `clean package` 复现，产物 `target/schema-forge-1.0.0.jar`（SHA-256 `0eb93b949f0a9468e37ed7909f2d6ce23c14f34573901daa194ef0b942b89d49`）
- **复检方式**：独立离线构建复现 + 修复源码审读 + surefire XML 逐用例核验 + 新旧 jar 逐 class 字节码比对（修复范围客观取证）+ §4.2 日志重新逐行 diff。未修改源码与 README。
- **环境/命令**：与首轮完全相同（JDK8 corretto-1.8.0_504，`mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package`，零联网）。

## 复检总体结论：通过

7 项复检检查全部通过，无失败项。自报"62/62（原 56 + 新增 6）"经独立复现属实。无法验证项与首轮相同（真实 OSCAR 库、完整 SpringApplication 启动、Boot 3），不构成本轮失败。

## 复检检查项清单

### R1. 独立构建复现：62/62 —— 通过

`BUILD SUCCESS`，`Tests run: 62, Failures: 0, Errors: 0, Skipped: 0`。10 个测试类逐类核对（首轮 9 类 + 新增 DatabaseSchemaReaderTest）：

| 测试类 | 首轮 | 复检 | 增量 |
|---|---|---|---|
| DataSourceResolverTest | 6 | **7** | +1（L2） |
| SchemaForgeAutoConfigurationTest | 4 | 4 | — |
| DdlExecutorTest | 4 | 4 | — |
| DdlGeneratorTest | 5 | 5 | — |
| SchemaDifferTest | 5 | 5 | — |
| SchemaForgeH2IntegrationTest | 11 | **13** | +2（H1） |
| EntityParserTest | 10 | **11** | +1（M1） |
| DatabaseSchemaReaderTest | — | **1** | +1（M2，新类） |
| NamingUtilsTest | 4 | 4 | — |
| DefinitionValidatorTest | 7 | **8** | +1（M1） |
| **合计** | **56** | **62** | **+6** |

证据：[retest-build-log.txt](test-evidence/retest-build-log.txt)、[retest-surefire-summary.txt](test-evidence/retest-surefire-summary.txt)。

### R2. H1 修复（JDBC `_` 通配符误命中）—— 通过

**源码确认**（`schema/DatabaseSchemaReader.java`）：
- `tableExists`（getTables 结果）：逐行 `tableName.equals(NamingUtils.normalizeName(resultSet.getString("TABLE_NAME")))` 精确过滤后才判存在（第 84 行）；
- `getColumns` 结果：同样按归一化大写 TABLE_NAME 精确 equals 过滤后才采信列名（第 45 行）；
- `getIndexInfo` 与 USER_ 注释视图读取逻辑未动（getIndexInfo 的 table 参数按 JDBC 规范为精确表名而非模式，USER_ 视图走 `WHERE TABLE_NAME = ?` 精确参数，均无通配语义）。

**两个回归用例真实通过**（surefire XML 中为自闭合 `<testcase/>`，无 failure/error 子节点；证据 [retest-new-testcases-surefire.txt](test-evidence/retest-new-testcases-surefire.txt)）：
- `testUnderscoreWildcardDoesNotFakeTableExistence`（time=0.005s）：库预建 `TXORDER(X)`，实体 `T_ORDER`（wildcard 包 WildcardEntity，ID/NAME 两列）→ 断言执行列表**恰为单条** `CREATE TABLE T_ORDER (ID VARCHAR(32) NOT NULL, NAME VARCHAR(64), PRIMARY KEY (ID))`，且实查库中 T_ORDER 列集 = {ID, NAME}，**不含 X**。运行日志佐证（retest-build-log.txt 第 229 行）：`表 T_ORDER 不存在 -> CREATE TABLE T_ORDER (...)`——通配误判已消除。
- `testSameLengthVariantColumnsNotMerged`（time=0.015s）：库预建等长变体 `TXORDER(ID, X)`（含与实体同名的 ID 列）→ T_ORDER 照常整表创建、列集 {ID, NAME} 不串染；变体表 TXORDER 列集 {ID, X} 不受影响；清空记录后**二次启动执行列表为空**（幂等保持）。日志佐证第 425 行。

### R3. M1 修复（索引列归一化分流）—— 通过

**源码确认**（`scan/EntityParser.parseIndex`，第 228–233 行）：columns 每项 trim 后分流——`containsLowerCase(item)` 为真才走 `toUpperUnderscore`（驼峰转换），否则直接 `normalizeName`（trim + 大写）。`NamingUtils.toUpperUnderscore` **本身未动**（字节码与首轮逐字节一致，见 R7；数字后插下划线规则保留）。

**用例真实通过**：
- `testUpperUnderscoreColumnsWithDigitsUnchanged`（EntityParserTest）：`MD5SUM`/`V2FLAG` 列名与索引列原样保留（不误转 MD5_SUM/V2_FLAG）；驼峰字段 `line1Name` 默认映射仍为 `LINE1_NAME`；索引 columns 精确断言 `[MD5SUM, V2FLAG]`。
- `testIndexOnDigitColumnsValidates`（DefinitionValidatorTest）：索引引用数字后接大写的真实列不再误报"引用不存在的列"，校验通过且列序断言成立。
- 既有等价用例仍通过：`EntityParserTest.testIndexParsing` 断言 `tenantId` 与大写 `APPLY_DEPT_NAME` 混写归一化后 `TENANT_ID` 等价（第 151 行），本轮 11/11 全过。

### R4. M2 防御（老驱动 getSchema 抛 AbstractMethodError）—— 通过

**源码确认**（`DatabaseSchemaReader.resolveSchema`，第 69–75 行）：`catch (Throwable e)` 后回退 `null`（不按 schema 过滤），H2 等完整实现行为不变。

**用例真实通过**：`testGetSchemaAbstractMethodErrorFallsBackToNull`（新类 DatabaseSchemaReaderTest，time=0.009s）：用 JDK 动态代理包装真实 H2 连接，`getSchema` 调用即抛 `AbstractMethodError("模拟老驱动未实现 JDBC 4.1 getSchema")`，其余方法透传——断言仍能读到 T_PROBE 表结构（含 ID 列），不存在的表返回 null。

### R5. L2（指定 bean 类型不符的异常包装）—— 通过

**源码确认**（`DataSourceResolver.resolve`，第 37–43 行）：`getBean(name, DataSource.class)` 捕获 `BeanNotOfRequiredTypeException`，包装为中文 `SchemaForgeException`，消息含 bean 名、实际类型与"类型不是 javax.sql.DataSource"提示，不再外抛 Spring 原生异常。

**用例真实通过**：`testNamedBeanWrongTypeWrapped`（time=0.011s）：注册名为 `notDataSource` 的 `Object` 类型 bean 后指定选用 → 断言抛 SchemaForgeException 且消息含 `notDataSource` 与 `DataSource`。

### R6. 回归无破坏 —— 通过

- 首轮 11 个集成用例在 13 个中**全部保留并通过**（surefire XML 用例名逐一核对：testFirstStartupExecutesInContractOrder、testSecondStartupIdempotent、testDryRunExecutesNothing、testAddMissingColumnsAndUpdateComments、testExistingIndexSkippedByName、testTablesProcessedInNameOrder、testFailFastStopsStartup、testFailFastDisabledContinuesStartup、testValidationFailsBeforeAnyDdl、testAmbiguousDataSourceFailsBeforeAnyDdl、testDefaultBasePackagesFromBootMainClass）。
- **§4.2 首建日志重新逐行 diff：8/8 行完全一致**（提取复检构建日志第 235–242 行，与首轮预期文本比对为空；[retest-first-startup-log.txt](test-evidence/retest-first-startup-log.txt)）。
- 幂等"共 0 条 DDL"（第 233 行）、dry-run"计划执行：共 6 条 DDL（建表 1、加列 0、建索引 1、注释 4）"（第 147/339 行）、fail-fast 两态 ERROR 日志、DECIMAL(10,0)（DdlGeneratorTest/EntityParserTest 全过）、多表字典序（testTablesProcessedInNameOrder 过）均保持。
- jar 全部 24 个 class 字节码 **major 版本集合仍 = {52}**；`META-INF/spring.factories` 仍在且内容与首轮逐字一致。

### R7. 修复范围约束 —— 通过

**客观取证（新旧 jar 逐 class 字节码 cmp 比对，[retest-bytecode-scope-comparison.txt](test-evidence/retest-bytecode-scope-comparison.txt)）**：24 个主源码 class 中**仅 3 个变化**——
- `io/schemaforge/schema/DatabaseSchemaReader.class`（H1+M2）
- `io/schemaforge/scan/EntityParser.class`（M1）
- `io/schemaforge/autoconfigure/DataSourceResolver.class`（L2）

其余 **21 个 class 与首轮产物逐字节一致**（含 SchemaForgeRunner、SchemaDiffer、DdlExecutor、DdlGenerator、NamingUtils、DefinitionValidator、OscarDialect、全部注解/模型/配置类），无新增 class。即主源码改动严格限定在允许的三个文件内，`toUpperUnderscore` 未动由字节码同一性直接证明。

测试侧改动：新增 DatabaseSchemaReaderTest、wildcard 回归实体，及 4 个既有测试类内新增用例（与 +6 计数吻合）。

**README**：现 374 行（首轮 353 行），为另一路契约澄清回填的预期状态，按任务约定**不算违规**；实现方修复未触碰 README 契约口径（复检全部行为仍按原 §4.2/§9 预期通过）。

## 复检失败项详情

无。

## 无法验证项（与首轮相同，不构成本轮失败）

1. **真实 OSCAR 库**：离线无环境/驱动，H2 Oracle 模式替代（注释视图以 INFORMATION_SCHEMA.REMARKS 模拟）。M2 防御虽以代理模拟老驱动 AbstractMethodError 验证通过，OSCAR 真实驱动行为仍未实测。
2. **完整 SpringApplication 启动**：仍为容器级装配测试 + 直调 Runner，未端到端拉起 Boot 应用。
3. **Boot 3**：契约排除，jar 内仍无 AutoConfiguration.imports（与设计一致）。

## 复检证据索引

| 文件 | 内容 |
|---|---|
| [test-evidence/retest-build-log.txt](test-evidence/retest-build-log.txt) | 复检独立 clean package 完整输出（62 测试明细 + 全部运行日志） |
| [test-evidence/retest-surefire-summary.txt](test-evidence/retest-surefire-summary.txt) | 10 个测试类逐类通过数 |
| [test-evidence/retest-new-testcases-surefire.txt](test-evidence/retest-new-testcases-surefire.txt) | 6 个新增用例的 surefire XML 原文（自闭合 testcase，无 failure/error） |
| [test-evidence/retest-bytecode-scope-comparison.txt](test-evidence/retest-bytecode-scope-comparison.txt) | 新旧 jar 24 个 class 逐字节比对（3 变化 / 21 相同） |
| [test-evidence/retest-first-startup-log.txt](test-evidence/retest-first-startup-log.txt) | 复检首建 8 行日志，与首轮预期文本 diff 为空 |

复检复核命令（可复现）：

```bash
export JAVA_HOME=C:/Users/23115/.jdks/corretto-1.8.0_504
cd D:/java/schema-forge
mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package
```