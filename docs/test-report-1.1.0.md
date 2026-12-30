# SchemaForge 1.1.0 测试验收报告（实现自测、复核修正与独立验收）

- **版本范围**：1.1.0 = F3（枚举默认映射）+ F1（SQL 脚本导出），按 F3 → F1 顺序实施；F2/`renameFrom` 不在本版范围。
- **基线**：1.0.0（git tag `v1.0.0`，commit `4b50dc4`），既有 62 项测试全部保持原样。
- **实现日期**：2026-12-30（同日完成第二轮收口修正：复核低-1/低-2/低-3）。
- **说明**：本报告第一章至第六章为实现负责人自测部分；第七章为独立复核意见修正记录（第二轮收口）；第八章为独立测试验收（验收阶段，查无漏）。独立复核结论见 `docs/review-1.1.0.md`，真 OSCAR 实库验证清单见 `docs/oscar-verification-1.1.0.md`（尚未执行，本报告不含实库验证结论）。实现过程未执行 git add/commit/tag/push。

## 一、改动清单

### 1.1 生产代码（src/main/java）

| 文件 | 改动 |
|---|---|
| `pom.xml` | 版本 `1.0.0` → `1.1.0`；未新增任何依赖 |
| `io/schemaforge/config/SchemaForgeProperties.java` | 新增配置项 `scriptExport`（`schemaforge.script-export`，String，默认 `""`）及 getter/setter |
| `io/schemaforge/annotation/AutoColumn.java` | `length()` JavaDoc 改为“字符串 / 枚举长度，默认 0（未设置，String 默认 255、枚举默认 64），仅 String 与枚举生效” |
| `io/schemaforge/scan/EntityParser.java` | `resolveSqlType` 新增 `type.isEnum()` 分支：默认 `VARCHAR(64)`，`length > 0` 用 `VARCHAR(length)`，`sqlType` 仍最优先；更新方法 JavaDoc |
| `io/schemaforge/ddl/DdlAction.java` | 新增 `tableName` 字段（所属表名，用于脚本按表分段）及 `getTableName()`；保留原三参构造委托四参构造（`tableName = null`），原 `sql`/`logText` 不变 |
| `io/schemaforge/ddl/DdlCounts.java`（新增） | 抽出分类计数与文案格式工具 `count(List<DdlAction>)`、`format(Map)`，统一 `（建表 a、加列 b、建索引 c、注释 d）` 口径 |
| `io/schemaforge/ddl/DdlExecutor.java` | `formatCounts` 委托 `DdlCounts.format`；日志输出与 1.0.0 完全一致 |
| `io/schemaforge/diff/SchemaDiffer.java` | 四类 `DdlAction` 构造时追加所属表名 `definition.getName()`；`sql`/`logText` 与 1.0.0 一致 |
| `io/schemaforge/schema/DatabaseSchemaReader.java` | `resolveSchema(Connection)` 由 private 改为 public（供 Runner 复用同一连接先取 schema，行为逻辑不变，补 `@return` JavaDoc） |
| `io/schemaforge/script/ScriptExporter.java`（新增） | 脚本导出器：命名/同秒序号、多级目录、同目录临时文件 + 原子改名、失败清理、文件头（统计由实际动作生成）、逐条与汇总日志（绝对路径）、IO 异常包装含路径 |
| `io/schemaforge/autoconfigure/SchemaForgeRunner.java` | 新增可注入 `Clock` 的三参构造（原两参构造委托系统时钟）；新增 `script-export` 分支：导出覆盖执行（默认路径逐字节/日志不变）、`dry-run` 叠加只打日志不写文件不建目录、启动打 WARN、无差异日志、读取现有 schema、宿主应用名解析；新增私有 `ExistingSchema` 封装 |

### 1.2 测试代码（src/test/java，新增；既有测试文件零改动）

| 文件 | 说明 |
|---|---|
| `io/schemaforge/config/SchemaForgePropertiesTest.java` | 配置默认 `script-export=""`、Spring 环境绑定、未配置默认值（3 项） |
| `io/schemaforge/scan/EnumTypeMappingTest.java` | 枚举默认/length/sqlType 优先、含方法体常量枚举、与列属性组合、非枚举未知类型仍报错、不同常量集合枚举列类型均为 `VARCHAR(64)`（5 项） |
| `io/schemaforge/it/EnumMappingIntegrationTest.java` | 枚举首建列类型/默认值/顺序、二次启动零动作（枚举常量不参与列定义）、已有列（类型长度不一致）零动作（2 项） |
| `io/schemaforge/it/entity/enums/ApprovalStatus.java`、`BillType.java`、`EnumStatusEntity.java` | 枚举集成测试实体（含带方法体常量的枚举、`@AutoIndex`、`length`、`sqlType`、枚举 `defaultValue` 原样拼接） |
| `io/schemaforge/script/ScriptExporterTest.java` | 导出内容/文件头/分号/按表分段/日志对账、统计非硬编码、兜底文案、同秒 `_2`/`_3`、不覆盖、无差异不产文件不建目录、目录/写/改名失败含路径并清理残留（9 项） |
| `io/schemaforge/it/ScriptExportH2IntegrationTest.java` | 导出首建与 dry-run 日志一致且库零变化（含 WARN 级别断言）、组合矩阵关键行（含 dry-run 叠加提示语断言）、无差异不产文件、扫描为空导出分支、DBA 整份/半份执行后重启幂等、同秒序号、IO 失败不受 fail-fast 控制、驱动未提供 schema 兜底（10 项） |
| `io/schemaforge/it/DefaultPathRegressionTest.java` | 默认执行日志逐行等于 1.0.0 基线、空白 `script-export` 视同未配置、默认 dry-run 日志口径不变（3 项） |
| `io/schemaforge/testsupport/LogCapture.java` | 测试用 logback 日志捕获器（仅测试范围） |
| `io/schemaforge/testsupport/LegacySchemaDataSource.java` | 模拟驱动 `getSchema` 抛 `AbstractMethodError` 的数据源包装（仅测试范围） |

### 1.3 文档

| 文件 | 改动 |
|---|---|
| `README.md` | 按裁决书第四章回填：版本兼容承诺收紧；§1 第 4 步补导出分支；§3 制品坐标升 1.1.0；§4.2 补导出模式计数口径；§5.2 length 默认值与说明同步；§6.1 新增枚举行与枚举映射说明；§7 配置行 + 新增 §7.1 脚本导出模式（组合表、命名、原子落盘、无差异、IO 失败、文件头样例、日志样例、DBA 幂等）；§8 checklist 第 2/5 步补导出路径；§9 规则 2 补句、规则 9 交叉引用、新增规则 10 及规则 11 预留编号说明；§10 新增枚举与导出相关问答；第二轮收口修正 §7.1 导出日志样例首两行顺序（先 WARN 后扫描行，与实现一致） |
| `docs/test-evidence/1.1.0-build-log.txt`（新增） | 第二轮收口修正后 1.1.0 离线 `clean package` 完整构建日志（94 项测试全部通过） |
| `docs/test-evidence/1.1.0-surefire-summary.txt`（新增） | 1.1.0 分测试类统计与总数汇总（既有 62 + 新增 32 = 94） |
| `docs/test-evidence/1.1.0-bytecode-verification.txt`（新增） | jar 路径、大小、全部 class major=52、`META-INF/spring.factories` 核验（收口构建复验结果一致） |
| `docs/test-evidence/1.1.0-default-path-regression.txt`（新增） | 默认路径 1.1.0 实测日志/下发 SQL 与 1.0.0 基线对比（SHA-256 与 diff 结果；本次未修改默认路径实现，结果保持一致） |

未改动的受保护文件：`docs/feature-plan-1.1.md`、`docs/feature-plan-review.md`、`docs/feature-plan-decision.md`、`docs/test-report.md`、1.0.0 既有 `docs/test-evidence/*`、`.gitignore`。

## 二、逻辑变化说明（含重构与新接口）

1. **F3 枚举映射（唯一默认行为变化）**：`EntityParser.resolveSqlType` 在 `sqlType` 优先判断之后、固定类型映射之前新增 `type.isEnum()` 分支，按 `length > 0 ? length : 64` 生成 `VARCHAR(length)`。含方法体常量的枚举类 `Class.isEnum()` 仍为 true，走同一分支。非枚举未知类型仍按原路径抛出 `SchemaForgeException`。已有列的比对与差分逻辑未改，因此枚举列存在后无论库中类型/长度如何一律零动作；枚举新增值不触发 DDL。`length` 属性从仅 String 扩展到 String 与枚举，其余属性组合（primaryKey/nullable/defaultValue/comment/index）沿用原有逻辑。
2. **`DdlAction` 新接口与兼容**：新增第四字段 `tableName` 和四参构造，原三参构造保留并委托（`tableName = null`），避免破坏既有调用与测试；`SchemaDiffer` 仅多传表名，`sql` 与 `logText` 未改，故执行日志与 dry-run 日志不变。导出器据此按表输出 `-- ===== 表 X =====` 分段注释。
3. **计数口径统一（重构）**：新增 `DdlCounts`，`DdlExecutor` 与 `ScriptExporter` 共用同一 `count`/`format` 实现，避免执行日志、dry-run 日志、文件头与导出汇总行出现口径分叉。该重构只替换内部实现，默认路径日志文本保持不变（已由回归测试与基线哈希证明）。
4. **`DatabaseSchemaReader.resolveSchema` 可见性调整**：由 private 改为 public，方法体（含捕获 `Throwable` 回退 null）不变；`SchemaForgeRunner` 在同一连接读取现有表前先取 schema，供导出文件头展示，驱动不支持时文件头写 `未知（驱动未提供）`。
5. **`SchemaForgeRunner` 导出分支与 Clock 注入**：保留两参构造（委托 `Clock.systemDefaultZone()`），新增 public 三参构造供测试注入固定时钟。流程保持“扫描 → 解析 → 读库 → 定义校验 → 差分”不变，仅差分后分支：
   - `enabled=false` 在入口直接返回，优先级最高（不导出不执行）。
   - `script-export` 为空/空白时完全走原 `DdlExecutor` 执行路径，不产生任何新增日志，默认路径与 1.0.0 一致。
   - `script-export` 非空且 `dry-run=false`：打 WARN `[schema-forge] script-export 已开启，本次只导出脚本不执行 DDL`，差分动作交由 `ScriptExporter` 落盘，不执行任何 DDL，应用照常启动；`fail-fast` 不参与导出。
   - `script-export` 非空且 `dry-run=true`：只打提示日志并复用原 dry-run 日志通道（带 `[dry-run]` 标记），不写文件、不建目录。
   - 无差异：`ScriptExporter` 打 `[schema-forge] [script-export] 无结构差异，未生成脚本` 返回 null，不建目录、不产文件；实体扫描为空且导出非 dry-run 时同样打印该日志。
6. **`ScriptExporter` 落盘与异常语义**：文件名 `schemaforge_<yyyyMMdd-HHmmss>.sql`（Clock 本地时间），`Files.createFile`（CREATE_NEW）占位循环追加 `_2`、`_3` 保证只增不覆盖；内容先写同目录临时文件，再 `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` 原子替换占位文件；任一步失败清理临时文件与占位文件，异常包装为 `SchemaForgeException` 且消息包含目录/目标路径。目录创建、写文件、原子改名失败不受 `fail-fast` 控制，一律终止启动（README §9 规则 10，与规则 9 交叉引用）。逐条动作日志复用 `DdlAction.logText`，汇总行格式 `[schema-forge] [script-export] 导出完成：共 N 条 DDL（...）-> <文件绝对路径>`；文件头条数与分类计数由实际动作列表经 `DdlCounts` 统计生成。

## 三、测试清单与结果

**总体**：`Tests run: 94, Failures: 0, Errors: 0, Skipped: 0`
- 既有 1.0.0 测试：62 项，未删改、未弱化断言，全部通过。
- 新增 1.1.0 测试：32 项（首轮 30 + 第二轮收口增补 2），全部通过。

### 3.1 新增测试覆盖清单

**F3 枚举默认映射（7 项）**
- `EnumTypeMappingTest`（5）：默认 `VARCHAR(64)` / `length` 覆盖 / `sqlType` 优先；含方法体常量枚举仍映射；与 primaryKey/nullable/defaultValue/comment/index 组合；非枚举未知类型仍报错；不同常量集合的枚举字段均解析为 `VARCHAR(64)`（证明映射不读取枚举常量）。
- `EnumMappingIntegrationTest`（2）：首建列类型与顺序、枚举 `defaultValue` 原样拼接（`DEFAULT 'DRAFT'`）且插入缺省值实际生效、二次启动零动作（枚举常量不参与列定义）；已有列（`NUMBER(5)`/`VARCHAR(10)`/`VARCHAR(20)`）与注解不一致且索引注释齐时零动作、旧类型长度保留。

**F1 SQL 脚本导出（22 项）**
- `ScriptExporterTest`（9）：文件头字段/正文/分号/按表分段/逐条与汇总日志绝对路径对账；文件头统计由实际动作列表生成（非硬编码）；schema/应用名兜底文案；同秒 `_2`/`_3` 且首文件不变；已存在同名不覆盖顺延；无差异不产文件不建目录并打日志；目录创建失败含路径无残留；写临时文件失败清理；原子改名失败清理临时文件与占位文件且异常含目录/目标路径。
- `ScriptExportH2IntegrationTest`（10）：导出首建内容/顺序/分号与 dry-run 日志一致且库零变化、WARN 级别（`LogCapture.getMessages(Level.WARN)`）与汇总日志；`dry-run + script-export` 只打日志不写文件不建目录并断言叠加提示语；`enabled=false` 不导出不执行；无差异不产文件日志；实体扫描为空 + script-export 非空 + `dry-run=false` 只打无结构差异日志且不建目录/不产文件/库零动作；DBA 整份执行后重启零动作；DBA 执行前 3 条后重启只补后 3 条、再次零动作；Runner 注入固定 Clock 连续三次导出基础/`_2`/`_3` 且首文件字节不变；目录创建 IO 失败在 `fail-fast=false` 下仍终止且异常含绝对路径、库零变化、无残留；驱动 `getSchema` 不支持时文件头写 `未知（驱动未提供）`。
- `SchemaForgePropertiesTest`（3）：`script-export` 默认空、Spring 环境绑定、未配置保持默认空。

**默认路径回归（3 项）**
- `DefaultPathRegressionTest`（3）：默认执行日志逐行等于 1.0.0 验收证据（8 行）且下发 6 条 SQL；空白 `script-export` 视同未配置；默认 dry-run 日志保持 1.0.0 口径（9 行）。

### 3.2 兼容回归结论

- 不配置 `script-export`、非枚举示例实体首建：1.1.0 实测日志与 1.0.0 证据 `docs/test-evidence/first-startup-log-actual.txt` 逐字节一致，`diff` 退出码 0，SHA-256 均为 `23b85e4257ad1c0c6aacef42c103477c5d99e1f3eed34a3e236298c94b1838a3`；下发 SQL 6 条顺序一致。
- 既有 62 项测试全部通过，无断言删改弱化。
- 唯一默认行为变化为枚举字段从启动报错变为默认映射 `VARCHAR(64)`（已在 README §2 版本兼容承诺中收紧并标注）。

## 四、构建与字节码核验

构建命令（JDK 8，离线）：

```bash
export JAVA_HOME=/c/Users/23115/.jdks/corretto-1.8.0_504
/d/java/maven_tools/maven_tools/apache-maven-3.6.0/bin/mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package
```

结果：
- `BUILD SUCCESS`，测试 `Tests run: 94, Failures: 0, Errors: 0, Skipped: 0`（既有 62 + 新增 32）。
- 制品：`target/schema-forge-1.1.0.jar`（存在，50855 bytes；本次仅改测试与文档，主代码与 jar 体积/class 数未变）。
- 字节码：jar 内 28 个 `.class` 文件 major version 全部为 `52`（JDK 8）。
- `META-INF/spring.factories` 保留，注册 `SchemaForgeAutoConfiguration`。
- 依赖：pom 仅版本号变更，未新增第三方运行时依赖；测试仍为 JUnit 4.12 + H2 1.4.200 + logback 1.2.3，未使用 spring-boot-test。

## 五、证据路径

- `docs/test-evidence/1.1.0-build-log.txt`
- `docs/test-evidence/1.1.0-surefire-summary.txt`
- `docs/test-evidence/1.1.0-bytecode-verification.txt`
- `docs/test-evidence/1.1.0-default-path-regression.txt`

1.0.0 既有证据文件保持原样未修改。

## 六、未做项与限制

1. **真 OSCAR 实库未验证**：当前仅有 H2 1.4.200（`MODE=Oracle`）集成测试与单元测试，未在真实神通 OSCAR 库执行验证。按裁决书第七章，真 OSCAR 实库验证（`USER_TAB_COMMENTS`/`USER_COL_COMMENTS` 真实口径、30 字符标识符、DDL 隐式提交、ORA-01758 同类行为、导出脚本整文件顺序执行、枚举建列与幂等）是 1.1.0“生产可用”的硬门禁；本次**不得宣称生产可用**，需环境可得后补验并补齐记录。
2. **F2（renameFrom）未实现**：按裁决书归属 1.2.0，本版不做；README 仅按裁决在规则编号说明中预留规则 11，未写 F2 未定契约细节。
3. **文档交付分工说明**：CHANGELOG / 升级指引 / 路线图已由蓝图画并行交付（`docs/CHANGELOG-1.1.0.md`、`docs/upgrade-guide-1.1.0.md`、`docs/roadmap-1.2-proposal.md`）；本实现仅回填 README 契约与测试证据，未改动计划/评审/1.0.0 验收文档与 `.gitignore`。
4. **未执行 git 提交**：按要求只做实现与测试，未执行 git add/commit/tag/push。

## 七、独立复核意见修正记录（第二轮收口）

针对 `docs/review-1.1.0.md` 第九章的 3 条低级别问题（高 0、中 0），仅修改测试与文档，未改动 `src/main/java` 实现逻辑；复核报告 `docs/review-1.1.0.md` 与 `docs/oscar-verification-1.1.0.md` 为历史记录未改；CHANGELOG 第 21 行措辞与 README 第 5 行文档定位由 leader 已修正，本次未重复改动。

| 编号 | 修正内容 | 涉及文件 |
|---|---|---|
| 低-1 | §7.1「导出日志样例」首两行顺序调整为与实现一致：先 `[schema-forge] script-export 已开启，本次只导出脚本不执行 DDL`，再 `[schema-forge] 扫描到 1 个 @AutoTable 实体`，其余行不变 | `README.md`（§7.1 日志样例） |
| 低-2① | 导出首建用例增加 `LogCapture.getMessages(Level.WARN)` 断言 WARN 级别包含导出启动告警（保留原断言不删弱） | `ScriptExportH2IntegrationTest#testExportFirstStartupMatchesDryRunAndLeavesDatabaseUntouched` |
| 低-2② | `dry-run + script-export` 用例增加叠加提示语 `[schema-forge] [dry-run] script-export 已配置，但 dry-run 模式只打印日志不写文件` 断言 | `ScriptExportH2IntegrationTest#testDryRunWithScriptExportLogsOnlyNoFileNoDirectory` |
| 低-2③ | 新增「实体扫描为空 + script-export 非空 + dry-run=false」用例（扫描包 `io.schemaforge.testsupport` 不含 `@AutoTable`）：只打印导出告警、扫描 0 个实体与 `[schema-forge] [script-export] 无结构差异，未生成脚本`，不建目录、不产文件、库零动作 | `ScriptExportH2IntegrationTest#testEmptyScanWithScriptExportLogsNoDiffAndCreatesNothing`（新增 1 项） |
| 低-2④ | 枚举集成实体 `EnumStatusEntity.approveStatus` 增补 `defaultValue = "'DRAFT'"`（按 README §6.3 原样拼接、字符串自带单引号），首建 SQL 断言 `APPROVE_STATUS VARCHAR(64) DEFAULT 'DRAFT'`，H2 Oracle 模式实际建表成功并插入缺省值验证默认值生效 | `EnumStatusEntity`、`EnumMappingIntegrationTest#testEnumFirstStartupCreatesColumnsAndSecondStartupZeroAction` |
| 低-2⑤ | 原「枚举新增值不触发 DDL」用例名/注释诚实化为「二次启动零动作（枚举常量不参与列定义）」；`EnumTypeMappingTest` 新增 `testEnumColumnTypeIndependentOfConstants` 明确断言两个不同常量集合的枚举字段均解析为 `VARCHAR(64)`（映射不读取枚举常量） | `EnumMappingIntegrationTest`、`EnumTypeMappingTest`（新增 1 项） |
| 低-3 | 本报告「未产出 CHANGELOG / 升级指引」改为事实：CHANGELOG/升级指引/路线图已由蓝图画并行交付，本实现仅回填 README 契约与测试证据 | `docs/test-report-1.1.0.md` |

修正后测试总数：94（既有 62 + 新增 32，其中本轮新增 2 项、增强既有用例 3 处），`BUILD SUCCESS`，0 失败/错误/跳过。

**口径重申**：真 OSCAR 实库验证仍未完成，属于 1.1.0「生产可用」硬门禁；在验证通过或完成书面降级裁决前，不得宣称生产可用或已在 OSCAR 验证。

---

## 八、独立测试验收（验收阶段）

> **章节编号说明**：任务口径要求的章节名为「七、独立测试验收（验收阶段）」；本报告前文已有「七、独立复核意见修正记录（第二轮收口）」，为保持章节编号唯一，本章顺延编号为「八」，章节名称与验收内容不变。

- **验收人**：查无漏（测试工程师 / 独立测试验收负责人）
- **验收日期**：2026-12-30
- **验收对象**：`D:\java\schema-forge` 工作区快照（HEAD `e9d1e13`；基线 tag `v1.0.0` → commit `4b50dc4`；1.1.0 改动未提交）
- **最高效力依据**：`docs/feature-plan-decision.md`（第二、四、五、七、九章）
- **验收性质**：只做独立验收与文档记录；未修改源码、pom、README 或其他既有文档，未执行 git 写操作。本次仅新增本章节与验收证据 `docs/test-evidence/1.1.0-acceptance-build-log.txt`、`docs/test-evidence/1.1.0-acceptance-verification.txt`（不改既有 1.0.0/1.1.0 证据）。

### 8.1 验收范围与方法

1. **独立复跑**：按任务给定命令在 JDK8 下离线执行 `clean package`（不复用实现方产物），读取 `target/surefire-reports` 独立聚合计数；用 JDK8 `jar`/`javap` 独立核验 jar 内全部 class 的 major version 与 `META-INF/spring.factories`（并与 `git show v1.0.0:src/main/resources/META-INF/spring.factories` 逐字节对比）。
2. **改动面核对**：`git diff v1.0.0 -- pom.xml`、`git diff --name-status v1.0.0 -- src/test`、`git diff v1.0.0 -- src/main`、`git diff v1.0.0 -- README.md`；核查既有 62 项测试文件零改动、pom 无新增依赖、无 F2/`renameFrom` 泄漏、受保护文件未改。
3. **契约与行为取证**：逐条对照裁决书第二章 1.1.0 发布条件（除真 OSCAR 外）与第四章 F3/F1 修正项，核对 README 条款（文件:行号）、源码实现（文件:行号）与测试断言（测试类#方法）。
4. **默认路径兼容**：核对 `DefaultPathRegressionTest` 3 项断言、1.0.0 基线日志 SHA-256 独立复算、本次构建日志中 `DefaultPathRegressionTest` 段的实际 8 行执行日志。
5. **低级别问题闭环**：逐项对照 `docs/review-1.1.0.md` 第九章低-1/低-2/低-3，核对修正后的文件/行号与断言有效性。
6. **文档交付物与一致性**：核对 CHANGELOG、升级指引、路线图提案、F2 设计补全稿、复核报告、真 OSCAR 验证清单、测试报告的存在性与互相一致性；全量扫描是否存在「已实库验证/生产可用」虚假宣称；核对 OSCAR 清单未预填通过。
7. **Git 状态**：只读核对 `git log`、tag、`git status`、reflog、stash 与远端跟踪引用。
8. **未执行项**：未做真 OSCAR 实库验证（环境不可得），仅确认验证清单真实可用。

### 8.2 复跑命令与输出摘要

```bash
export JAVA_HOME=/c/Users/23115/.jdks/corretto-1.8.0_504
/d/java/maven_tools/maven_tools/apache-maven-3.6.0/bin/mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package
```

实际结果（2026-12-30T23:45:52+08:00，退出码 0；完整日志 `docs/test-evidence/1.1.0-acceptance-build-log.txt`）：

- `BUILD SUCCESS`（Total time 3.443 s），`Tests run: 94, Failures: 0, Errors: 0, Skipped: 0`；16 个测试类，`target/surefire-reports/TEST-*.xml` 无 `<failure>`/`<error>`。
- 独立聚合计数：**既有 62**（DataSourceResolverTest 7、SchemaForgeAutoConfigurationTest 4、DdlExecutorTest 4、DdlGeneratorTest 5、SchemaDifferTest 5、SchemaForgeH2IntegrationTest 13、EntityParserTest 11、DatabaseSchemaReaderTest 1、NamingUtilsTest 4、DefinitionValidatorTest 8）+ **新增 32**（SchemaForgePropertiesTest 3、EnumTypeMappingTest 5、EnumMappingIntegrationTest 2、ScriptExporterTest 9、ScriptExportH2IntegrationTest 10、DefaultPathRegressionTest 3）= 94，与 `1.1.0-surefire-summary.txt:7-28` 一致。
- 制品：`target/schema-forge-1.1.0.jar` 存在，50855 bytes；jar 内 28 个 `.class`，逐字节读取第 8 字节（major 高字节）28/28 = 52，JDK8 `javap -verbose` 复核 28/28 为 `major version: 52`（示例 `SchemaForgeAutoConfiguration.class` 为 52）。
- `META-INF/spring.factories` 内容（与 v1.0.0 逐字节一致，标准续行格式）：
  ```
  org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
  io.schemaforge.autoconfigure.SchemaForgeAutoConfiguration
  ```
- `pom.xml`：`git diff v1.0.0 -- pom.xml` 仅 `<version>1.0.0</version>` → `<version>1.1.0</version>`，无新增/变更依赖。
- 既有测试零改动：`git diff --name-status v1.0.0 -- src/test` 无输出；新增测试均为未跟踪新文件。
- 与既有 1.1.0 证据对比：规范化（去时间戳、耗时、临时目录随机数）后 `1.1.0-build-log.txt` 与本次日志仅 `Total time`、`Finished at` 两行不同，`Running ...`/`Tests run:` 测试段逐行一致；`1.1.0-bytecode-verification.txt` 的 50855 bytes / 28 class / 52 与本次一致。

### 8.3 逐项验收核对表

| # | 验收项 | 证据 | 结论 |
|---|---|---|---|
| 1.1 | 离线 `clean package` 通过，94/94（62 既有 + 32 新增） | 8.2 复跑结果；`target/surefire-reports/*.txt` 聚合 run=94 fail=0 err=0 skip=0 | **通过** |
| 1.2 | `schema-forge-1.1.0.jar` 存在、全部 class major=52、`spring.factories` 保留 | 8.2；`1.1.0-acceptance-verification.txt` 第二、三节 | **通过** |
| 1.3 | pom 版本 1.1.0 且无新增依赖 | `git diff v1.0.0 -- pom.xml` 仅 version 一行 | **通过** |
| 1.4 | 既有 62 项测试文件相对 v1.0.0 零改动弱化 | `git diff --name-status v1.0.0 -- src/test` 无输出 | **通过** |
| 2.1 | 低-1：README §7.1 导出日志样例先 WARN 后扫描行，与实现及实际构建日志一致 | `README.md:341-342`；`SchemaForgeRunner.java:128-132`（WARN 在 129 行、扫描日志在 132 行）；`1.1.0-acceptance-build-log.txt:511`（WARN）先于 `:513`（扫描行）；`1.1.0-build-log.txt:511-513` 同 | **通过** |
| 2.2 | 低-2①：WARN 级别断言（`LogCapture.getMessages(Level.WARN)`） | `ScriptExportH2IntegrationTest.java:131-132`；`LogCapture.java:63-71` 按 level 过滤；本次构建通过 | **通过** |
| 2.3 | 低-2②：`dry-run + script-export` 提示语断言 | `ScriptExportH2IntegrationTest.java:162-163` 断言 `[schema-forge] [dry-run] script-export 已配置，但 dry-run 模式只打印日志不写文件`；`SchemaForgeRunner.java:61,172`；构建日志实际输出该行 | **通过** |
| 2.4 | 低-2③：实体扫描为空 + 导出分支用例（只打无结构差异日志、不建目录不产文件） | 新增测试 `ScriptExportH2IntegrationTest#testEmptyScanWithScriptExportLogsNoDiffAndCreatesNothing`（`ScriptExportH2IntegrationTest.java:218-236`）：断言消息恰为 3 行、`exportDir` 及父目录不存在、`executedSql` 空、表不存在；`SchemaForgeRunner.java:133-137` | **通过** |
| 2.5 | 低-2④：枚举 `defaultValue` DDL 级断言 | `EnumMappingIntegrationTest.java:47-48` 断言 `APPROVE_STATUS VARCHAR(64) DEFAULT 'DRAFT'`，`:60-67` 插入缺省值实际生效；`EnumStatusEntity.java:25` `defaultValue = "'DRAFT'"` | **通过** |
| 2.6 | 低-2⑤：枚举常量集合不影响映射断言 + 幂等用例表述修正 | 新增测试 `EnumTypeMappingTest#testEnumColumnTypeIndependentOfConstants`（`EnumTypeMappingTest.java:89-94`，两种常量集合均 `VARCHAR(64)`）；`EnumMappingIntegrationTest.java:38,69` 表述为「二次启动零动作（枚举常量不参与列定义）」 | **通过** |
| 2.7 | 低-2 新增 2 项测试名称/所在类与 92→94 口径 | `ScriptExportH2IntegrationTest#testEmptyScanWithScriptExportLogsNoDiffAndCreatesNothing`、`EnumTypeMappingTest#testEnumColumnTypeIndependentOfConstants`；surefire XML 中存在且通过；总数 94 | **通过** |
| 2.8 | 低-3：CHANGELOG 兼容措辞与测试报告文档交付表述已更新 | `CHANGELOG-1.1.0.md:21` 已改为「1.1.0 无新增注解属性；1.2.0 F2 的 `renameFrom` 为空时同理」；`test-report-1.1.0.md:121` 已写明 CHANGELOG/升级指引/路线图由蓝图画并行交付 | **通过** |
| 3.1 | 发布条件 1（裁决书第二章）：测试全绿、离线 `clean package`、字节码与 `spring.factories` | 同 1.1～1.3 | **通过** |
| 3.2 | 发布条件 2：README 契约回填与规则编号 | `README.md:5`（文档定位/真 OSCAR 未完成）；`:29`（§1 第 4 步导出分支）；`:44`（版本兼容承诺收紧）；`:58,63,72`（§3 版本 1.1.0）；`:121`（§4.2 导出计数口径）；`:147`（§5.2 length 行「String 默认 255、枚举默认 64」，`length > 0` 覆盖）；`:181,193`（§6.1 枚举行与映射说明）；`:263`（§7 `script-export`）；`:286-356`（§7.1 组合表/命名落盘/文件头/日志样例/兜底文案/DBA 幂等）；`:365-370`（§8 checklist 第 2/5 步导出分支）；`:381`（§9 规则 2 导出无差异不生成脚本）；`:388`（规则 9 交叉引用规则 10）；`:389`（规则 10，F1）；`:391`（规则 11 仅预留 F2，本版不实施）；`:401-405,428-438`（§10 枚举与导出问答） | **通过** |
| 3.3 | F3 L2 措辞纠正（不得出现 MyBatis-Plus 习惯存 ordinal 的错误表述） | `README.md:181,193,402`、`CHANGELOG-1.1.0.md:41`、`upgrade-guide-1.1.0.md:40` 均为「默认按存 `name()` 设计；宿主 ORM 存 ordinal 时用 `sqlType` 指定数值类型」；README/交付文档中无该错误表述 | **通过** |
| 3.4 | 发布条件 3：默认路径与 1.0.0 逐字节/日志一致 | `DefaultPathRegressionTest` 3 项通过（`testDefaultExecuteLogMatchesV100Evidence` 逐行等于 1.0.0 基线 8 行、`testWhitespaceScriptExportTreatedAsDisabled`、`testDefaultDryRunLogMatchesV100Contract`）；`1.1.0-default-path-regression.txt` diff 退出码 0、基线/实测 SHA-256 均为 `23b85e4257ad1c0c6aacef42c103477c5d99e1f3eed34a3e236298c94b1838a3`，本次独立复算 `first-startup-log-actual.txt` 哈希一致；本次构建日志 `DefaultPathRegressionTest` 段实际输出与基线逐行一致 | **通过** |
| 3.5 | F3 关键行为测试覆盖 | `EnumTypeMappingTest`（`EnumTypeMappingTest.java:34-42` 默认/length/sqlType 优先；`:48-52` 常量体枚举；`:58-84` 属性组合；`:90-94` 常量集合无关；`:100-109` 非枚举未知类型仍报错）；`EnumMappingIntegrationTest`（`:41-73` 首建类型/默认值/顺序/二次启动零动作；`:79-100` 已有列类型长度不一致零动作）；实现 `EntityParser.java:163-167` | **通过** |
| 3.6 | F1 关键行为测试覆盖 | `ScriptExporterTest`（内容/文件头/统计非硬编码/兜底/同秒 `_2`/`_3`/不覆盖/无差异不产文件/目录·写·改名失败清理含路径，9 项）；`ScriptExportH2IntegrationTest`（导出首建与 dry-run 一致且库零变化+WARN 级别、组合矩阵第 1/5 行、无差异、空扫描导出、DBA 整份/半份后幂等、Clock 同秒序号、IO 失败 `fail-fast=false` 仍终止含路径无残留、驱动 `getSchema` 兜底，10 项）；`SchemaForgePropertiesTest`（3 项） | **通过** |
| 3.7 | 无 F2/`renameFrom` 实现泄漏 | `grep -rn -i 'renameFrom\|RENAME' src pom.xml` 无命中；`README.md` 仅 `:391` 预留规则 11 编号、无 `renameFrom` 字样；`git diff --stat v1.0.0 -- src/main` 仅 8 个文件改动（AutoColumn 仅 length JavaDoc、EntityParser 枚举分支、SchemaForgeProperties 新配置、DdlAction/DdlExecutor/SchemaDiffer 表名与计数委托、DatabaseSchemaReader 可见性/JavaDoc、SchemaForgeRunner 导出分支）+ 新增 `script/ScriptExporter.java`、`ddl/DdlCounts.java` | **通过** |
| 3.8 | 发布条件 4：真 OSCAR 实库验证 | 未进行（硬门禁未完成）；仅 H2 1.4.200 `MODE=Oracle` 验证；清单 `docs/oscar-verification-1.1.0.md` 就绪、待运维/DBA 执行填写 | **未验证（硬门禁未完成，不构成发布放行）** |
| 4.1 | 文档交付物齐全：CHANGELOG-1.1.0、upgrade-guide-1.1.0、roadmap-1.2-proposal、feature-plan-1.2-f2、review-1.1.0、oscar-verification-1.1.0、test-report-1.1.0 | 均存在于 `docs/`；`CHANGELOG-1.1.0.md:11-22` 显著标注唯一默认变化与收紧兼容；`upgrade-guide-1.1.0.md:44-89` 含 `script-export` 使用/关闭 checklist（3.4 必做）、`:91-135` 滚动发布窗口模板；`roadmap-1.2-proposal.md:33-39` F4 首位候选、`:41-47` 唯一索引重复预检候选、`:9-27` F2 归 1.2.0 与前置/降级；`feature-plan-1.2-f2.md:13-17` 逐项满足、`:408` 「可开工」复核通过、`:7` 归 1.2.0；`oscar-verification-1.1.0.md` 含 1.0.0 遗留项（LEG-01～04）、F1 整文件执行（F1-03，`:298-329`）、F3 建列与幂等（F3-01～03，`:451-478`）、降级路径（`:29-36`） | **通过** |
| 4.2 | OSCAR 验证清单真实可用、未预填通过 | 14 个「实际结果 / 结论（执行人填写）」段；13 处「结论（通过 / 不通过 / 未执行）：（留空待填）」；7.1 汇总表判定列空白、7.2 门禁结论待填写；文档明确「任何人不得预先填写已验证/通过」；仅引用 H2 结果处为 92/92 历史口径（见 8.5） | **通过** |
| 4.3 | 无「已实库验证/生产可用」虚假宣称 | 全量扫描 README、CHANGELOG、升级指引、路线图、测试报告、OSCAR 清单：所有「生产可用/实库验证」表述均为门禁条件、否定式或待填写；`README.md:5`、`test-report-1.1.0.md:119,140` 明确尚未完成 | **通过** |
| 4.4 | README 为规则唯一出处；F1=规则 10，F2 预留=规则 11 | `README.md:5,389,391`；`CHANGELOG-1.1.0.md:6,70`；`upgrade-guide-1.1.0.md:5`；`roadmap-1.2-proposal.md:6,24` 一致引用 README 章节/规则号 | **通过** |
| 4.5 | 受保护文件未被改 | `git diff --quiet v1.0.0 --` 对 `docs/test-report.md`、`docs/feature-plan-1.1.md`、`docs/feature-plan-review.md`、`.gitignore` 及 1.0.0 全部 9 个 `docs/test-evidence/*` 均退出 0（UNCHANGED）；`docs/feature-plan-decision.md` 仅存在于提交 `e9d1e13`（+124 行），工作区与 HEAD 一致 | **通过** |
| 4.6 | 既有 1.0.0 与 1.1.0 证据文件一致 | `1.1.0-surefire-summary.txt` 分测试类计数=实际 surefire；`1.1.0-build-log.txt` 规范化后与本次仅总耗时/完成时间不同；`1.1.0-bytecode-verification.txt` 与本次一致；`1.1.0-default-path-regression.txt` 基线哈希独立复算一致；1.0.0 证据未改 | **通过** |
| 5.1 | Git 仅 v1.0.0 基线 + 裁决书两次提交，无 1.1.0 提交 | `git log --oneline --decorate`：`e9d1e13`（docs: 新增裁决书，仅新增 `docs/feature-plan-decision.md`）+ `4b50dc4`（tag: v1.0.0）；`git status` 显示 1.1.0 改动均为未暂存修改/未跟踪文件 | **通过** |
| 5.2 | v1.0.0 tag 为附注 tag，指向基线 commit | `git cat-file -t v1.0.0` = tag；tag 对象指向 `4b50dc4`；说明含「62/62 通过」 | **通过** |
| 5.3 | 无破坏性操作痕迹 | reflog 仅 2 条 commit（initial + docs）；无 reset/rebase/amend 记录；`git stash list` 为空 | **通过** |
| 5.4 | 无 1.1.0 提交/推送 | 1.1.0 改动未提交、未推送；但本地 `refs/remotes/origin/master` = `e9d1e13`，reflog 记录 `update by push`（2026-12-30 23:19:23）→ 基线与裁决书提交**已推送**至 origin（需确认授权，见 8.5-2） | **通过（1.1.0 未提交未推送）；附说明（见 8.5-2）** |

### 8.4 低级别问题闭环结果

| 编号 | 复核原问题 | 独立核验结果 | 闭环结论 |
|---|---|---|---|
| 低-1 | README §7.1 导出日志样例行序与实现相反 | `README.md:341-342` 已为「先 WARN 后扫描行」；与 `SchemaForgeRunner.java:128-132` 及本次构建日志 `1.1.0-acceptance-build-log.txt:511,513` 一致 | **已闭环** |
| 低-2 | 5 处弱断言/覆盖缺口（WARN 级别、dry-run 提示语、空扫描导出、枚举 defaultValue DDL 级断言、枚举常量/幂等表述） | ① `ScriptExportH2IntegrationTest.java:131-132` 使用 `LogCapture.getMessages(Level.WARN)`；② `:162-163` 断言 dry-run 叠加提示语；③ 新增 `testEmptyScanWithScriptExportLogsNoDiffAndCreatesNothing`（`:218-236`）；④ `EnumMappingIntegrationTest.java:47-48,60-67` DDL 级断言与插入缺省值验证；⑤ 新增 `testEnumColumnTypeIndependentOfConstants`（`EnumTypeMappingTest.java:89-94`），`EnumMappingIntegrationTest.java:38,69` 表述修正；5 项均通过 | **已闭环** |
| 低-3 | CHANGELOG:21 措辞含 1.2.0 属性、test-report 文档交付表述旧口径 | `CHANGELOG-1.1.0.md:21` 已改为 1.1.0 无新增注解属性、1.2.0 F2 说明；`test-report-1.1.0.md:121` 已更新为蓝图画并行交付事实 | **已闭环** |

- 低-2 新增 2 项测试：`io.schemaforge.it.ScriptExportH2IntegrationTest#testEmptyScanWithScriptExportLogsNoDiffAndCreatesNothing`、`io.schemaforge.scan.EnumTypeMappingTest#testEnumColumnTypeIndependentOfConstants`；测试总数 92 → 94，与 `1.1.0-surefire-summary.txt:30-42` 及本次复跑一致。
- 本次独立验收未发现高/中级别新问题；原复核 `高 0、中 0、低 3、观察 6` 的低 3 项全部闭环。

### 8.5 遗留风险与未验证项（含验收阶段发现）

1. **真 OSCAR 实库验证未进行（硬门禁，未验证）**：当前仅 H2 1.4.200（`MODE=Oracle`）自动化验证，未在真实神通 OSCAR 执行。`docs/oscar-verification-1.1.0.md` 清单真实可用且未预填（含 1.0.0 遗留项 LEG-01～04、F1 整文件执行 F1-01～06、F3 建列与幂等 F3-01～03、可选 E2E-01、降级路径）。在真 OSCAR 验证通过或完成裁决书第七章书面降级裁决前，**1.1.0 不得宣称生产可用、不得作为生产发布放行**。
2. **Git 远端推送记录（需确认）**：本地 remote-tracking 引用 `refs/remotes/origin/master` 指向 `e9d1e13`，reflog 记录 `update by push`（2026-12-30 23:19:23），即 1.0.0 基线与裁决书提交已推送至 `origin`（`https://gitee.com/wuzijian11/schema-forge.git`）。1.1.0 实现改动全部未提交、未推送。若裁决书第六章「禁止推送远端（除非用户另行授权）」适用于该次推送，需确认已获授权并留存记录；此项不影响软件侧验收结论。
3. **时点口径差异（不阻断）**：`docs/review-1.1.0.md`（92/92，复核时点）与 `docs/oscar-verification-1.1.0.md:27`（92/92，编制时点）早于第二轮收口（92 → 94）。两文件作为历史记录保留未改；本验收复跑确认当前为 94/94（62 + 32）。执行 OSCAR 验证时可口头知悉，无需据此判失败。
4. **默认路径回归证据的可复现性（不阻断）**：`1.1.0-default-path-regression.txt` 引用的取证程序 `target/regression/DefaultPathLogRunner.java` 已被 `clean package` 清理、工作区不保留；其结论已由 `DefaultPathRegressionTest` 3 项逐行断言、1.0.0 基线 SHA-256 独立复算、本次构建日志中该测试类实际输出三方面独立复核一致。
5. **原复核观察项 O1～O6 维持（不阻断）**：占位文件崩溃窗口（O1）、POSIX 临时文件权限可能为 0600 导致 DBA 读取受限（O2，清单已在真 OSCAR 项提示核查）、写失败可能残留空目录（O3）、默认路径新增一次 `getSchema()` 元数据调用（O4）、`ATOMIC_MOVE` 依赖文件系统支持（O5）、枚举新增值不触发 DDL 由结构保证（O6）。建议在真 OSCAR 验证时关注 O2/O5。
6. **1.2.0 / F2 未开始**：`docs/feature-plan-1.2-f2.md` 已完成设计补全并出具「可开工」复核结论（F2 归 1.2.0），但 F2 未编码、未实现、未验证；1.2.0 发布不早于 1.1.0，真 OSCAR `RENAME COLUMN` 验证为 1.2.0 门禁。

### 8.6 验收结论

**软件侧验收：通过**（仅限 1.1.0 发布条件中除真 OSCAR 外的软件侧条件）。

| 裁决书第二章 1.1.0 发布条件 | 本验收结果 |
|---|---|
| 1. 既有 62 项 + 新增测试全绿；离线 `clean package` 通过；jar major=52、`spring.factories` 保留 | **满足**：独立复跑 94/94、`BUILD SUCCESS`；28/28 class major=52；`spring.factories` 与 v1.0.0 逐字节一致；pom 仅版本变更 |
| 2. README 契约回填完成，规则编号统一（F1=规则 10，F2 预留=规则 11） | **满足**：第四章回填清单逐条核对通过；无 F2/`renameFrom` 泄漏 |
| 3. 默认路径与 1.0.0 逐字节/日志一致回归通过 | **满足**：`DefaultPathRegressionTest` 3 项 + 基线 SHA-256 + 本次构建实际日志一致；既有测试零改动 |
| 4. 真 OSCAR 实库验证通过，或按第六章降级路径处理并如实标注 | **未完成（硬门禁）**：仅 H2 验证；清单已就绪待执行填写，未形成门禁结论 |

- **低级别问题闭环**：低-1、低-2（含新增 2 项测试与 5 处断言补强）、低-3 全部闭环，无高/中级别问题。
- **明确限定**：本结论**不构成「生产可用」结论，也不构成生产发布放行**。真 OSCAR 实库验证是 1.1.0「生产可用」的硬门禁且尚未完成；在验证通过（或完成裁决书第七章书面降级裁决）前，1.1.0 须保持「未实库验证」口径，不得宣称生产可用或已在 OSCAR 验证。本结论亦不覆盖 `origin` 推送基线与裁决书提交的授权确认（见 8.5-2）。
- **后续建议**：① 运维/DBA 按 `docs/oscar-verification-1.1.0.md` 在真 OSCAR 执行必做项并填写实际结果/结论，落盘门禁结论后由 leader 决定发布/降级/顺延；② 确认 `origin` 推送基线与裁决书提交的授权记录；③ 1.2.0/F2 按 `docs/feature-plan-1.2-f2.md` 另行立项推进，不早于 1.1.0 发布。
- **验收证据**：`docs/test-evidence/1.1.0-acceptance-build-log.txt`、`docs/test-evidence/1.1.0-acceptance-verification.txt`（验收阶段新增，未改既有证据）。
