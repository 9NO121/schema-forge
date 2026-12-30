# SchemaForge 1.1.0 独立复核报告

- **复核人**：石磐安（评审负责人 / 后端开发组长）
- **复核日期**：2026-12-30
- **复核对象**：SchemaForge 1.1.0（F3 枚举默认映射 + F1 SQL 脚本导出）未提交实现，基线 tag `v1.0.0`（commit `4b50dc4`）
- **最高效力依据**：`docs/feature-plan-decision.md`（钟帷幄裁决书，重点第二、四、五、七章）
- **复核方式**：只读审查源码/测试/文档/证据，独立复跑 JDK8 离线 `clean package`，独立用 JDK8 `jar`/`javap` 复验制品；未修改任何源码、pom、README 或其他文档，未执行 git 写操作；未自行修复发现的问题（留由 leader 转交实现负责人）。
- **本次产出**：`docs/review-1.1.0.md`（本文件）、`docs/oscar-verification-1.1.0.md`（真 OSCAR 实库验证清单）
- **状态说明（2026-12-30 补记）**：本报告为复核时点记录（当时 92/92）；复核后完成低-1/低-2/低-3 修正并新增 2 项测试至 94/94，经独立验收软件侧通过（见 `docs/test-report-1.1.0.md` 第七、八章）；复核结论（仅软件侧通过、真 OSCAR 未完成）保持不变。正文表格中的历史数字不改写。

---

## 一、复核范围与方法

1. **材料审阅**：`docs/feature-plan-decision.md`、`docs/feature-plan-1.1.md`、`docs/feature-plan-review.md`、`README.md`（1.1.0 回填版，476 行）、`docs/test-report-1.1.0.md`、`docs/test-evidence/1.1.0-*.txt`、`docs/CHANGELOG-1.1.0.md`、`docs/upgrade-guide-1.1.0.md`、`docs/roadmap-1.2-proposal.md`。
2. **代码取证**：`git status --short`、`git diff v1.0.0 -- src pom.xml README.md`、`git diff v1.0.0 -- src/test`、新增文件逐行阅读（`script/ScriptExporter.java`、`ddl/DdlCounts.java`、6 个新增测试类与 2 个测试支撑类、枚举测试实体）。
3. **独立复跑**：按任务给定命令在 JDK8 下离线执行 `clean package`，记录实际结果；用 JDK8 `jar`/`javap` 独立核验 28 个 class 的 major version 与 `META-INF/spring.factories`。
4. **兼容性核验**：核对 `DefaultPathRegressionTest`、`1.1.0-default-path-regression.txt`、1.0.0 基线证据文件哈希与 `git diff v1.0.0` 的源码改动面。
5. **测试完备性**：核对既有 62 项测试零改动（`git diff v1.0.0 -- src/test` 为空），逐条对照裁决书第四章测试清单映射 30 项新增测试，检查弱断言与覆盖空洞。
6. **范围与规范**：检查 F2/`renameFrom` 泄漏、无关改动、Java 8 语法、中文注释/日志、模型字段 JavaDoc、功能域拆分、受保护文件未改、文档一致性。

---

## 二、契约回填逐条核对（裁决书第四章 + 第一轮遗漏）

| # | 核对项 | 裁决要求 | 证据（文件:行 / 内容） | 结论 |
|---|---|---|---|---|
| 2.1 | README 第 5 行文档定位（leader 修改） | 定位句准确反映 1.0.0 已验收、1.1.0 增量回填、1.1.0 实现见测试报告、README 为规则唯一出处、真 OSCAR 未完成 | `README.md:5`：“SchemaForge 1.0.0 已实现并通过 62 项 H2 测试验收；1.1.0 在本文档中增量回填 F3（枚举默认映射）与 F1（脚本导出，新增规则 10）契约，1.1.0 实现见 `docs/test-report-1.1.0.md`。本文档是行为规则的唯一出处；真 OSCAR 实库验证为生产可用门禁，尚未完成。” | **通过** |
| 2.2 | §1 第 4 步 | 补“或导出为脚本（见 §7）”（第一轮遗漏 3） | `README.md:29` | **通过** |
| 2.3 | §2 版本兼容承诺收紧 | “除枚举映射修复外，默认行为与 1.0.0 完全兼容”并显著标注唯一默认变化 | `README.md:44`；`CHANGELOG-1.1.0.md:11-22`；`upgrade-guide-1.1.0.md:37` | **通过** |
| 2.4 | §3 制品坐标 | 1.0.0 → 1.1.0 | `README.md:58,63,72` | **通过** |
| 2.5 | §4.2 导出模式计数口径 | 与执行同口径、按实际写入脚本动作统计、与逐条日志/文件头对账；dry-run 叠加按计划动作统计且不写文件 | `README.md:121` | **通过** |
| 2.6 | §5.2 length 行 | 默认值列与说明同步为“String 默认 255、枚举默认 64”；`length > 0` 覆盖默认（第一轮遗漏 2） | `README.md:147`：`0（未设置，String 默认 255、枚举默认 64）`，说明列“String 与枚举生效……`length > 0` 时覆盖默认长度” | **通过** |
| 2.7 | §6.1 枚举行及 length 提示 | 新增 `Java 枚举 \| VARCHAR(64)` 行与枚举映射说明（name/ordinal 写法、length 预留、已有列不改、新增值不触发 DDL） | `README.md:181,193` | **通过** |
| 2.8 | F3 L2 措辞纠正 | 不得出现“MyBatis-Plus 枚举处理器习惯存 ordinal”错误表述；只写“默认按存 `name()` 设计；宿主 ORM 存 ordinal 时用 `sqlType` 指定数值类型” | `README.md:181,193,402`；`CHANGELOG-1.1.0.md:41`；`upgrade-guide-1.1.0.md:40`。全库检索 README/CHANGELOG/升级指引/路线图/测试报告无该错误表述（历史计划 `feature-plan-1.1.md:235` 为受保护旧提案，已被裁决书取代） | **通过** |
| 2.9 | §7 配置行 | 新增 `script-export` 配置与默认空说明 | `README.md:263` | **通过** |
| 2.10 | §7.1 组合语义表 | 5 行完整：`enabled=false` 最高优先；空/false 执行；空/true dry-run；非空/false 只导出 + 启动 WARN；非空/true 只打日志不写文件不建目录 | `README.md:290-301`；`README.md:303` 无差异不产文件；`README.md:302` fail-fast 不参与导出；`README.md:300` 导出覆盖执行 | **通过** |
| 2.11 | §7.1 命名/落盘 | `schemaforge_<yyyyMMdd-HHmmss>.sql`、同秒 `_2`/`_3`、多级目录、同目录临时文件 + 原子改名、不覆盖、无半成品、IO 失败无条件终止且异常含路径 | `README.md:305-311` | **通过** |
| 2.12 | §7.1 文件头与日志样例 | 文件头字段齐全（时间、schema、宿主应用、统计、顺序、Oracle 兼容族提示、静默不对齐显著提示、未知兜底文案）；日志逐条 + 汇总含绝对路径；DBA 执行后自然幂等 | `README.md:313-356`；`README.md:334-335` 兜底文案；`README.md:336` 显著提示；`README.md:338-350` 日志样例 | **通过**（样例日志两行顺序与实现不一致，见低-1） |
| 2.13 | §8 checklist 第 2/5 步 | 第 2 步旁新增导出路径；第 5 步补导出模式分支（DBA 执行 → 清空 `script-export` → 重启确认零动作/防静默漂移） | `README.md:365-370` | **通过** |
| 2.14 | §9 规则 2 补句 | 导出模式无结构差异不生成脚本文件 | `README.md:381` | **通过** |
| 2.15 | §9 规则 9 交叉引用 | 规则 9 引用规则 10 | `README.md:388`：“脚本导出落盘 IO 失败同属无条件终止，见规则 10” | **通过** |
| 2.16 | §9 新增规则 10 | 导出模式不执行 DDL、dry-run 不写文件不建目录、无差异不产文件、IO 失败无条件终止且异常含路径、不留半成品（与规则 9 同族） | `README.md:389` | **通过** |
| 2.17 | 规则 11 仅预留编号 | 仅编号说明，不写 F2 未定契约细节 | `README.md:391`；README 无 `renameFrom` 实现条文 | **通过** |
| 2.18 | §10 新增问答 | 枚举默认列/ordinal、枚举新增值长度不够、生产不允许执行 DDL、script-export + dry-run、忘清空、写一半失败 | `README.md:401-405`；`README.md:428-438`（第一轮遗漏 4 编号统一） | **通过** |
| 2.19 | 第一轮遗漏 1-4 | 遗漏 2/3/4 已在 1.1.0 范围内补齐；遗漏 1（F2 的 §5.2/6.3/6.4 澄清）属 F2 范围，按裁决归 1.2.0，1.1.0 README 未泄漏 F2 细节 | 遗漏 2→`README.md:147`；遗漏 3→`README.md:29,365-370`；遗漏 4→`README.md:391` 及规则 10 交叉引用；遗漏 1 见 `docs/feature-plan-decision.md:47`（F2 回填清单） | **通过（范围内）** |
| 2.20 | 规则只讲一处 | README 为规则唯一出处；CHANGELOG/升级指引/路线图只做摘要并引用 README 章节/规则号 | `CHANGELOG-1.1.0.md:6,34,46`；`upgrade-guide-1.1.0.md:5,46`；`roadmap-1.2-proposal.md:6`；README §7.1 为配置操作细则、§9 为规则权威索引 | **通过** |

---

## 三、代码正确性核对（裁决书第四章 F3 / F1 全部条目）

### 3.1 F3 枚举默认映射

| 核对项 | 证据（源码:行 / 测试） | 结论 |
|---|---|---|
| 默认 `VARCHAR(64)` | `EntityParser.java:40` 常量 64；`:163-167` `type.isEnum()` 分支；`EnumTypeMappingTest#testEnumDefaultLengthAndSqlTypePriority`（`EnumTypeMappingTest.java:33-42`） | **通过** |
| `length > 0` 用 `VARCHAR(length)`，`length <= 0` 回退默认 | `EntityParser.java:164-165`；同上测试覆盖 `length=32`、`length=0` | **通过** |
| `sqlType` 最优先 | `EntityParser.java:154-156` 在枚举分支之前判断；测试覆盖 `sqlType="INTEGER"`、`CLOB`、`VARCHAR(16)` + `length=128` | **通过** |
| 已有列不论类型一律不动 | 差分层仅按列名判断（`SchemaDiffer.java:51`），未改比对逻辑；`EnumMappingIntegrationTest#testExistingEnumColumnsUntouchedZeroAction`（`EnumMappingIntegrationTest.java:68-90`）用 `NUMBER(5)`/`VARCHAR(10)`/`VARCHAR(20)` 旧列验证零动作并保留原类型 | **通过** |
| 枚举新增值不触发 DDL | `EntityParser` 不读取枚举常量，列定义与常量集合无关；`EnumMappingIntegrationTest.java:59-62` 二次启动零动作（测试口径偏弱见低-2） | **通过** |
| 非枚举未知类型仍报错 | `EntityParser.java:172-177` 原路径保留；`EnumTypeMappingTest#testNonEnumUnknownTypeStillFails`（`:89-99`） | **通过** |
| 含方法体常量枚举仍按 `isEnum()` | `type.isEnum()` 对枚举类本身为 true；`EnumTypeMappingTest#testEnumWithConstantBodyStillMapped`（`:47-52`）与集成实体 `ApprovalStatus`（常量带方法体） | **通过** |
| 与 primaryKey/nullable/defaultValue/comment/index 组合 | `EnumTypeMappingTest#testEnumCombinesWithColumnAttributes`（`:57-84`）覆盖模型解析；集成实体 `EnumStatusEntity` 覆盖主键/索引/注释；`defaultValue` 仅解析层覆盖（见低-2） | **通过** |
| `AutoColumn.length` JavaDoc 同步 | `AutoColumn.java:36` | **通过** |

### 3.2 F1 SQL 脚本导出

| 核对项 | 证据（源码:行 / 测试） | 结论 |
|---|---|---|
| `enabled=false` 最高优先 | `SchemaForgeRunner.java:123-125` 入口直接返回；`ScriptExportH2IntegrationTest#testEnabledFalseSkipsExportAndExecution`（`:168-181`）断言无日志/无目录/无 SQL | **通过** |
| `dry-run=true` + `script-export` 非空只打日志不写文件不建目录 | `SchemaForgeRunner.java:169-175` 仅打提示并走 `DdlExecutor` dry-run；`ScriptExportH2IntegrationTest#testDryRunWithScriptExportLogsOnlyNoFileNoDirectory`（`:140-163`）断言目录及父目录均不存在、库零变化 | **通过** |
| 仅 `dry-run=false` 落盘导出 | `SchemaForgeRunner.java:176`；`ScriptExporter.export`；以上两测试 | **通过** |
| 导出覆盖执行 + 启动 WARN | `SchemaForgeRunner.java:128-130,159-163`；`ScriptExportH2IntegrationTest#testExportFirstStartupMatchesDryRunAndLeavesDatabaseUntouched`（`:83-135`）断言 `recording.getExecutedSql().isEmpty()` 且日志含 WARN 文案（级别断言见低-2） | **通过** |
| `fail-fast` 不参与导出 | 导出分支不读取 `failFast`；`ScriptExportH2IntegrationTest#testIoFailureTerminatesEvenWhenFailFastDisabled`（`:271-289`）以 `fail-fast=false` 验证 IO 失败仍终止 | **通过** |
| 无差异不产文件、不建目录、日志文案正确 | `ScriptExporter.java:126-129`、`SchemaForgeRunner.java:133-137`；`ScriptExporterTest#testNoDiffNoFileNoDirectoryAndLogs`、`ScriptExportH2IntegrationTest#testNoDiffProducesNoFileAndLogsMessage`（`:186-202`） | **通过** |
| 命名 `schemaforge_<yyyyMMdd-HHmmss>.sql`（本地时间） | `ScriptExporter.java:88,133,146`，`LocalDateTime.now(clock)` | **通过** |
| 同秒 `_2`/`_3` 只增不覆盖；已有同名不覆盖 | `ScriptExporter.java:213-225` `Files.createFile`（CREATE_NEW）循环；`ScriptExporterTest#testSameSecondSuffixAndFirstFileUnchanged`（`:136-148`）、`#testExistingFileNotOverwritten`（`:153-162`）、`ScriptExportH2IntegrationTest#testSameSecondExportsUseSequenceSuffixViaInjectedClock`（`:250-266`） | **通过** |
| 多级目录自动创建 | `ScriptExporter.java:145`；首建测试传 `first-startup/nested/levels` 并断言目录存在 | **通过** |
| 同目录临时文件 + 原子改名 + 失败清理无半成品 | `ScriptExporter.java:189-208,234-247,252-261`：`createTempFile(directory,...)` → 写内容 → `reserveTarget` 占位 → `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`；`finally` 清理 temp/目标占位。单测 `testDirectoryCreationFailureContainsPath`（`:182-195`）、`testWriteFailureCleansTempFile`（`:200-217`）、`testMoveFailureCleansTempAndPlaceholder`（`:222-240`）断言失败后目录内无残留、异常含路径 | **通过** |
| IO 失败无条件终止、异常含路径、不受 fail-fast 控制 | `ScriptExporter.java:130-149,201-203` 包装 `SchemaForgeException` 含目录/目标路径；`ScriptExportH2IntegrationTest#testIoFailureTerminatesEvenWhenFailFastDisabled` 验证 `fail-fast=false` 仍抛异常、库零变化、无残留 | **通过** |
| 文件头字段齐全 + 统计由实际动作生成 | `ScriptExporter.java:161-183`：版本、生成时间、目标 schema、宿主应用、`actions.size()` + `DdlCounts.format(counts)`、执行顺序、Oracle 兼容族提示、静默不对齐显著提示、按表分段；`ScriptExporterTest#testHeaderCountsGeneratedFromActualActions`（`:93-118`）用非样例动作验证非硬编码 | **通过** |
| 逐条日志与汇总行含绝对路径、计数对账 | `ScriptExporter.java:150-154` 逐条复用 `action.getLogText()`；`targetFile` 由 `toAbsolutePath().normalize()` 解析；`ScriptExporterTest#testExportContentHeaderAndLogsReconcile`（`:49-88`）、`ScriptExportH2IntegrationTest#testExportFirstStartupMatchesDryRunAndLeavesDatabaseUntouched` 断言 summary 以绝对路径结尾且与文件头条数一致 | **通过**（日志样例行序见低-1） |
| `Clock` 可注入 | `ScriptExporter.java:103-114`；`SchemaForgeRunner.java:104-119` 两参委托三参；测试注入固定 Clock 稳定同秒序号与文件头时间 | **通过** |
| 目标 schema / 宿主应用名兜底文案 | `ScriptExporter.java:63,68,266-275`；`ScriptExporterTest#testHeaderFallbackTexts`（`:123-131`）；`ScriptExportH2IntegrationTest#testHeaderSchemaFallbackWhenDriverGetSchemaUnsupported`（`:294-307`） | **通过** |
| 规则 10 交叉引用规则 9 | `README.md:388-389` | **通过** |
| 导出复用差分层顺序与日志文本，不另造 SQL | `SchemaForgeRunner.java:154-160`；`SchemaDiffer` 仅追加 `tableName` 构造参数，`sql`/`logText` 未改；`DdlCounts` 统一计数 | **通过** |

### 3.3 边界行为核查（任务点名项）

| 边界项 | 核查结果 | 结论 |
|---|---|---|
| 无实体类时的导出日志 | `SchemaForgeRunner.java:133-137`：`exportConfigured && !dryRun` 时打印 `[schema-forge] [script-export] 无结构差异，未生成脚本`，不建目录、不写文件；无自动化测试覆盖（见低-2） | 实现正确，测试待补 |
| 空白配置 | `SchemaForgeRunner.java:182-188`：`null` 或 `trim().isEmpty()` 视为未配置，走默认执行路径；`DefaultPathRegressionTest#testWhitespaceScriptExportTreatedAsDisabled`（`:70-81`）断言日志与默认执行完全一致 | **通过** |
| 异常路径信息 | 目录非法路径（`InvalidPathException`）、目录创建失败、写失败、改名失败均包装为 `SchemaForgeException` 且消息含目录/目标文件路径（`ScriptExporter.java:140-149,201-203`）；测试断言路径存在 | **通过** |
| 占位文件/临时文件命名 | 临时文件 `.<fileBase>-<随机>.tmp` 与目标同目录，正常成功与可捕获失败均清理；JVM 被强杀时占位空文件可能残留（观察项 O1） | 通过（见观察项） |
| 并发/单实例假设 | 文件名占位用 `CREATE_NEW` 循环，同目录同秒并发不会互相覆盖；其余仍遵守规则 6 单实例假设；自动化仅覆盖顺序同秒（观察项） | 通过（见观察项） |
| `spring.application.name` 解析 | `SchemaForgeRunner.java:193-208` 通过容器 `environment` bean 读取，缺失/异常回退 null；测试用 `MockEnvironment` 覆盖配置与未配置两条路径 | **通过** |
| 导出模式与 `enabled=false` 自动装配 | 自动配置 `@ConditionalOnProperty` 仍为总开关，且 Runner 入口二次防御 | **通过** |

---

## 四、默认路径逐字节兼容核对

| 核对项 | 证据 | 结论 |
|---|---|---|
| 既有测试文件零改动 | `git diff v1.0.0 -- src/test` 输出为空；既有 62 项测试全部在复跑中通过 | **通过** |
| 默认执行日志与 1.0.0 基线逐行一致 | `DefaultPathRegressionTest#testDefaultExecuteLogMatchesV100Evidence`（`DefaultPathRegressionTest.java:53-65`）断言 8 行日志与 1.0.0 `docs/test-evidence/first-startup-log-actual.txt` 完全一致，并断言下发 6 条 SQL 首条；本次复跑该测试通过 | **通过** |
| 默认路径证据哈希 | `docs/test-evidence/1.1.0-default-path-regression.txt:6-9`：diff 退出码 0，基线/实测 SHA-256 均为 `23b85e4257ad1c0c6aacef42c103477c5d99e1f3eed34a3e236298c94b1838a3`；独立计算 1.0.0 基线证据文件 `docs/test-evidence/first-startup-log-actual.txt` 的 SHA-256 与该值一致（文件未被修改） | **通过** |
| 默认 dry-run 日志不变 | `DefaultPathRegressionTest#testDefaultDryRunLogMatchesV100Contract`（`:86-110`）断言 9 行日志与 1.0.0 契约口径一致且零 SQL 下发；复跑通过 | **通过** |
| 空白 `script-export` 等同未配置 | `DefaultPathRegressionTest#testWhitespaceScriptExportTreatedAsDisabled`（`:70-81`）；复跑通过 | **通过** |
| 除 F3 外无其他默认行为变化 | 源码 diff 仅含：`pom` 版本号、`AutoColumn` JavaDoc、`EntityParser` 枚举分支、`SchemaForgeProperties` 新配置、`DdlAction`/`SchemaDiffer` 追加表名、`DdlExecutor` 计数委托 `DdlCounts`、`DatabaseSchemaReader.resolveSchema` 可见性与 JavaDoc、`SchemaForgeRunner` 导出分支与日志参数化、新增 `ScriptExporter`/`DdlCounts`。`DdlExecutor` 日志文本与 `DdlAction.logText` 构造文本未变；`SchemaForgeRunner.java:238` 在默认路径新增一次 `getSchema()` 元数据调用（结果默认路径不使用，无输出/DDL 影响，见观察项 O4） | **通过** |
| 枚举为唯一默认行为变化 | 1.0.0 下含未写 `sqlType` 的枚举实体在定义校验阶段报错；1.1.0 起默认映射 `VARCHAR(64)`（`EntityParser.java:163-167`）；README/CHANGELOG/升级指引均显著标注并收紧兼容措辞 | **通过** |

---

## 五、测试完备性核对

### 5.1 复跑结果与测试计数

- 复跑命令：`export JAVA_HOME=/c/Users/23115/.jdks/corretto-1.8.0_504 && /d/java/maven_tools/maven_tools/apache-maven-3.6.0/bin/mvn -o -llr -Dmaven.repo.local=D:/java/maven_tools/maven_tools/mvn_repository clean package`
- 实际结果：`BUILD SUCCESS`（Total time 3.394 s，Finished at 2026-12-30T23:34:36+08:00）；`Tests run: 92, Failures: 0, Errors: 0, Skipped: 0`。
- 分测试类（独立读取本次复跑 `target/surefire-reports`）：
  - 既有 62：DataSourceResolverTest 7、SchemaForgeAutoConfigurationTest 4、DdlExecutorTest 4、DdlGeneratorTest 5、SchemaDifferTest 5、SchemaForgeH2IntegrationTest 13、EntityParserTest 11、DatabaseSchemaReaderTest 1、NamingUtilsTest 4、DefinitionValidatorTest 8。
  - 新增 30：SchemaForgePropertiesTest 3、EnumTypeMappingTest 4、EnumMappingIntegrationTest 2、ScriptExporterTest 9、ScriptExportH2IntegrationTest 9、DefaultPathRegressionTest 3。
- 与 `docs/test-evidence/1.1.0-surefire-summary.txt:7-28` 一致；实现自报 92/92 属实。

### 5.2 裁决书第四章测试清单映射

| 裁决测试要求 | 对应测试 | 覆盖结论 |
|---|---|---|
| F3：默认/`length`/`sqlType` 优先 | `EnumTypeMappingTest#testEnumDefaultLengthAndSqlTypePriority`；`EnumMappingIntegrationTest#testEnumFirstStartupCreatesColumnsAndSecondStartupIdempotent` 断言数据库实际长度/类型 | 齐全 |
| F3：含方法体常量枚举 | `EnumTypeMappingTest#testEnumWithConstantBodyStillMapped`；集成实体 `ApprovalStatus` | 齐全 |
| F3：与 primaryKey/nullable/defaultValue/comment/index 组合 | `EnumTypeMappingTest#testEnumCombinesWithColumnAttributes`（解析层）；集成实体覆盖 PK/索引/注释，`defaultValue` 未进集成 DDL 断言（低-2） | 基本齐全（小缺口） |
| F3：已有列零动作 | `EnumMappingIntegrationTest#testExistingEnumColumnsUntouchedZeroAction` | 齐全 |
| F3：幂等 / 枚举新增值不触发 DDL | `EnumMappingIntegrationTest` 二次启动零动作（未实际变更枚举常量，见低-2；代码结构上常量不影响列定义） | 基本齐全（弱断言） |
| F3：非枚举未知类型仍报错 | `EnumTypeMappingTest#testNonEnumUnknownTypeStillFails` | 齐全 |
| F1：导出首建内容/顺序/分号与 dry-run 日志一致且库零变化 | `ScriptExportH2IntegrationTest#testExportFirstStartupMatchesDryRunAndLeavesDatabaseUntouched`；`ScriptExporterTest#testExportContentHeaderAndLogsReconcile` | 齐全 |
| F1：无差异不产文件 | `ScriptExporterTest#testNoDiffNoFileNoDirectoryAndLogs`；`ScriptExportH2IntegrationTest#testNoDiffProducesNoFileAndLogsMessage` | 齐全 |
| F1：组合矩阵逐行（含 dry-run 不写文件） | 行1 `testEnabledFalseSkipsExportAndExecution`；行2/3 `DefaultPathRegressionTest#testDefaultExecuteLogMatchesV100Evidence` / `#testDefaultDryRunLogMatchesV100Contract`；行4 `testExportFirstStartupMatchesDryRunAndLeavesDatabaseUntouched`；行5 `testDryRunWithScriptExportLogsOnlyNoFileNoDirectory` | 齐全（行5 提示语断言弱，见低-2） |
| F1：目录自动创建/不可写写失败终止含路径/无半成品 | 嵌套目录自动创建（首建测试）；目录创建失败（单测+集成）；写失败/改名失败清理（单测）；无 `.tmp`/占位残留 | 齐全 |
| F1：DBA 整份执行后零动作 / 执行一半只补剩余 | `testDbaExecutesWholeScriptThenRestartZeroActions`；`testDbaExecutesHalfScriptThenRestartOnlyRemaining` | 齐全 |
| F1：同秒序号（Clock 注入）、不覆盖 | `ScriptExporterTest#testSameSecondSuffixAndFirstFileUnchanged`、`#testExistingFileNotOverwritten`；`ScriptExportH2IntegrationTest#testSameSecondExportsUseSequenceSuffixViaInjectedClock` | 齐全 |
| F1：默认路径 1.0.0 回归 | `DefaultPathRegressionTest` 3 项 + 1.1.0 默认路径证据（SHA-256 一致） | 齐全 |
| 配置默认值与绑定 | `SchemaForgePropertiesTest` 3 项 | 齐全 |
| 弱断言/空洞 | 见下文低-2：WARN 级别未断言、dry-run 叠加提示语未断言、空实体导出未覆盖、枚举 defaultValue 未做 DDL 级断言、枚举“新增值”测试实为同枚举二次启动 | 低风险 |

---

## 六、构建口径复跑记录

| 项 | 实际结果 | 结论 |
|---|---|---|
| 离线 clean package（JDK8） | `BUILD SUCCESS`，92/92 通过，0 失败/0 错误/0 跳过（本次独立复跑） | **通过** |
| pom 变更 | `git diff v1.0.0 -- pom.xml` 仅 `<version>1.0.0</version>` → `1.1.0`；无新增/变更依赖 | **通过** |
| 制品 | `target/schema-forge-1.1.0.jar`，50855 bytes（与证据 `1.1.0-bytecode-verification.txt:5` 一致） | **通过** |
| class 数量与字节码 | JDK8 `jar tf` 计 28 个 `.class`；逐个 `javap -verbose` 全部 `major version: 52`（28/28） | **通过** |
| spring.factories | jar 内存在且内容为 `org.springframework.boot.autoconfigure.EnableAutoConfiguration=\` + `io.schemaforge.autoconfigure.SchemaForgeAutoConfiguration`（JDK8 `jar xf` 提取核对，提取后已清理不残留工作区） | **通过** |
| 证据一致性 | `docs/test-evidence/1.1.0-surefire-summary.txt`、`1.1.0-bytecode-verification.txt`、`1.1.0-default-path-regression.txt`、`1.1.0-build-log.txt` 与本次复跑口径一致 | **通过** |

---

## 七、范围与规范核对

| 核对项 | 证据 | 结论 |
|---|---|---|
| 无 F2 / `renameFrom` 实现泄漏 | `grep -rn -i "renameFrom\|RENAME" src pom.xml README.md` 无命中；README 仅 `:391` 预留规则 11 编号 | **通过** |
| 改动面限于 F3/F1 | `git diff v1.0.0 --name-status`：README、pom、AutoColumn（仅 length JavaDoc）、SchemaForgeRunner、SchemaForgeProperties、DdlAction、DdlExecutor、SchemaDiffer、EntityParser、DatabaseSchemaReader；新增 `script/ScriptExporter.java`、`ddl/DdlCounts.java`、6 个测试类、2 个测试支撑类、枚举测试实体。其余 src 未改 | **通过** |
| 功能域拆分 | `io.schemaforge.script.ScriptExporter`（导出域）；`io.schemaforge.ddl.DdlCounts`（计数工具，与 DdlExecutor 同域）；Runner 只做分支编排 | **通过** |
| Java 8 语法 | JDK8 `source/target 1.8` 编译通过；全量 class major=52；新增代码仅用 Java 8 API（`java.time`、`Files.move`、lambda 等） | **通过** |
| 中文注释/日志、字段 JavaDoc | `ScriptExporter`、`DdlCounts`、`DdlAction.tableName`、`SchemaForgeProperties.scriptExport`、`SchemaForgeRunner` 新字段/内部类 `ExistingSchema` 均有中文 JavaDoc 与中文日志；无拼音缩写 | **通过** |
| 受保护文件未改 | `git diff v1.0.0 -- docs/feature-plan-1.1.md docs/feature-plan-review.md docs/test-report.md docs/test-evidence/first-startup-log-actual.txt .gitignore` 为空；1.0.0 既有证据文件未被修改（仅新增 4 个 1.1.0 证据文件）；`docs/feature-plan-decision.md` 已在 commit `e9d1e13` 提交，工作区未改 | **通过** |
| 实现未做 git 操作 | `git status --short` 显示实现改动均未提交；`docs/feature-plan-1.2-f2.md` 为并行 F2 设计补全稿（非本版实现产物），本次复核未改动 | **通过** |

---

## 八、文档一致性核对（CHANGELOG / 升级指引 / 路线图）

| 核对项 | 证据 | 结论 |
|---|---|---|
| F3 唯一默认变化显著标注、兼容措辞收紧 | `CHANGELOG-1.1.0.md:11-22`；`upgrade-guide-1.1.0.md:37`；与 `README.md:44`、裁决书一致 | **通过** |
| 规则 10 / 规则 11 编号 | `CHANGELOG-1.1.0.md:6,70`；`upgrade-guide-1.1.0.md:5`；`roadmap-1.2-proposal.md:6,24`；与 `README.md:391` 一致，规则 11 仅预留 | **通过** |
| `script-export` 使用/关闭 checklist | `upgrade-guide-1.1.0.md:44-89`（开启前、dry-run、导出交 DBA、执行后清空并重启确认零动作、风险错误） | **通过** |
| 滚动发布窗口指引模板 | `upgrade-guide-1.1.0.md:91-135`（窗口信息填写栏、唯一导出节点、DBA 执行、切回、幂等验证、放量、回滚、禁止带病发布） | **通过** |
| 门禁与降级路径 | `CHANGELOG-1.1.0.md:74-80`；`upgrade-guide-1.1.0.md:137-149`；与裁决书第七章一致（硬门禁非开工门禁、F1 失败只发 F3 或顺延、F2 RENAME 失败降级 F1 导出 RENAME 脚本、不得宣称生产可用） | **通过** |
| F2 归 1.2.0、F4 首位候选等路线图 | `roadmap-1.2-proposal.md:9-27`（F2 主体与前置/降级）；`:33-39`（F4 首位、第二例外、未获批不排期）；`:41-47`（唯一索引预检候选）；`:49-62`（F5 WARN 合并口径/自动重建单独评审、F6 最后）；`:64-86`（不支持清单、边界守护、零例外/单例外） | **通过** |
| 小幅文档瑕疵 | `CHANGELOG-1.1.0.md:21` 在 1.1.0 兼容声明中出现“不写 renameFrom 等新属性”（renameFrom 属 1.2.0/F2）；`docs/test-report-1.1.0.md:121` “未产出 CHANGELOG / 升级指引”为实现自测时点表述（最终文档已由蓝图画补齐） | 低风险，见低-3 |

---

## 九、问题清单

### 高（阻断）

无。

### 中（须修复后通过）

无。

### 低（不阻断软件侧通过，建议 1.1.0 收口时修正）

| 编号 | 问题 | 文件:行号 | 影响与建议 |
|---|---|---|---|
| 低-1 | README §7.1 导出日志样例的日志顺序与实现相反：样例先“扫描到 1 个 @AutoTable 实体”后 WARN；实现先 WARN 再打印扫描行 | `README.md:341-342`；`SchemaForgeRunner.java:128-132`；实测证据 `docs/test-evidence/1.1.0-build-log.txt:511-513`（WARN 在扫描行之前） | 仅影响文档样例与实际日志首两行顺序，不影响功能与计数；测试亦未断言该顺序。建议二选一：将 WARN 移至扫描日志之后，或调整 README 样例顺序使其与实现一致 |
| 低-2 | 新增测试存在弱断言/小覆盖缺口：① 导出集成测试仅断言行文本含 WARN，未用 `LogCapture.getMessages(Level)` 断言 `WARN` 级别（`LogCapture.java:63` 方法未被使用）；② `dry-run + script-export` 测试未断言提示语 `[schema-forge] [dry-run] script-export 已配置，但 dry-run 模式只打印日志不写文件`（`SchemaForgeRunner.java:61,172`）；③ 实体扫描为空时导出模式打印“无结构差异，未生成脚本”的分支（`SchemaForgeRunner.java:133-137`）无自动化测试；④ 枚举 `defaultValue` 仅解析层单测、未做 DDL 级集成断言；⑤ “枚举新增值不触发 DDL”测试实为同枚举二次启动（`EnumMappingIntegrationTest.java:59-62`），未真实变更枚举常量（代码结构上常量不参与列定义，风险低） | `ScriptExportH2IntegrationTest.java:122-123,152-161`；`EnumMappingIntegrationTest.java:59-62`；`EnumTypeMappingTest.java:66-71`；`SchemaForgeRunner.java:133-137` | 实现经代码审查与现有测试正确，但回归保护弱于测试报告表述；建议补充：WARN 级别断言、dry-run 提示语断言、空实体导出用例、枚举 `defaultValue` 集成断言，并将枚举幂等用例说明改为“二次启动零动作（枚举常量不参与列定义）” |
| 低-3 | 文档小瑕疵：`CHANGELOG-1.1.0.md:21` 在 1.1.0 兼容声明中写“属性为空（不写 renameFrom 等新属性）”，renameFrom 属 1.2.0/F2，1.1.0 无新增注解属性；`docs/test-report-1.1.0.md:121` 仍写“未产出 CHANGELOG / 升级指引”（实现自测时点口径，现文档已交付） | `docs/CHANGELOG-1.1.0.md:21`；`docs/test-report-1.1.0.md:121` | 可能造成 1.1.0 读者对 F2 范围的困惑；建议 CHANGELOG 改为“属性为空（1.1.0 无新增注解属性；1.2.0 F2 `renameFrom` 为空时同理）”，并在测试报告说明 CHANGELOG/升级指引由蓝图画并行交付 |

### 观察项（无需修复，供运维/后续版本知悉）

| 编号 | 观察项 | 文件:行号 | 说明 |
|---|---|---|---|
| O1 | 占位文件崩溃窗口：先 `CREATE_NEW` 建 0 字节 `.sql` 占位，再原子改名覆盖；可捕获 IOException 会清理（测试已覆盖），但 JVM 被强杀/断电发生在两步之间会残留 0 字节占位文件，后续导出顺延 `_2` | `ScriptExporter.java:195-207,213-225` | 属极端崩溃窗口，契约只要求失败清理半成品；运维可清理 0 字节脚本并归档；无需代码改动 |
| O2 | POSIX 临时文件权限继承：`Files.createTempFile` 在 Unix 上默认创建仅属主可读写（典型 0600）的临时文件，原子改名后最终 `.sql` 可能保留该权限，DBA 或其他账号可能无法读取 | `ScriptExporter.java:193,246` | Windows 测试环境无法暴露；建议在真 OSCAR 验证主机上检查导出文件权限，必要时由运维通过目录权限/umask 约定处理；已写入 OSCAR 验证清单 F1 项 |
| O3 | 写失败时可能留下新建的空导出目录（文件已清理，目录不回收） | `ScriptExporter.java:145-149` | 契约只要求“不留半成品文件”，不违反；记录为行为观察 |
| O4 | 默认路径新增一次 `connection.getSchema()` 元数据调用（其结果仅在导出模式使用） | `SchemaForgeRunner.java:238` | 老驱动异常已被 `resolveSchema` 捕获 Throwable 回退 null；默认日志/DDL 逐字节一致（回归测试与 SHA-256 证据验证），无功能影响 |
| O5 | `ATOMIC_MOVE` 依赖文件系统支持：网络共享/特殊挂载不支持时导出会失败并终止（异常含路径） | `ScriptExporter.java:246` | 符合规则 10 的 IO 失败语义；导出目录建议使用本地支持原子改名的文件系统 |
| O6 | 枚举“新增值不触发 DDL”在当前实现中由“解析器不读取枚举常量 + 差分层仅按列名比对”结构性保证 | `EntityParser.java:163-167`；`SchemaDiffer.java:51` | 无需额外代码防护，测试表述见低-2 |

---

## 十、独立复核结论

**复核结论：通过（仅限 1.1.0 发布条件中的“非真 OSCAR”软件侧条件）。**

| 1.1.0 发布条件（裁决书第二章） | 复核结果 |
|---|---|
| 1. 既有 62 + 新增测试全绿；JDK8 离线 `clean package` 通过；jar major=52、`spring.factories` 保留 | **满足**：独立复跑 92/92 BUILD SUCCESS；28/28 class major=52；`spring.factories` 内容正确；pom 无新增依赖 |
| 2. README 契约回填完成（第四章清单），规则编号统一（F1=规则 10，F2 预留=规则 11） | **满足**：清单逐条核对通过；仅低-1 的日志样例行序瑕疵、低-3 的文档措辞瑕疵，不构成回填缺项 |
| 3. 默认路径（不配 `script-export`、非枚举场景）与 1.0.0 逐字节/日志一致回归通过 | **满足**：既有测试零改动、默认执行/dry-run 断言与基线一致、SHA-256 一致、空白配置视同未配置 |
| 4. 真 OSCAR 实库验证通过，或按第六章降级路径处理并如实标注 | **未完成（硬门禁）**：当前仅有 H2（`MODE=Oracle`）验证；验证清单已产出 `docs/oscar-verification-1.1.0.md`，待运维/DBA 执行并填写记录 |

**结论表述要求：**

1. 本次复核仅确认 1.1.0 的**软件侧（代码、测试、构建、契约回填、默认路径兼容）**满足条件，**不构成“生产可用”结论，也不构成生产发布放行**。
2. **真 OSCAR 实库验证是 1.1.0“生产可用”的硬门禁，目前未完成**；在验证记录通过（或按裁决书第七章走完书面降级裁决）之前，不得宣称生产可用或已在 OSCAR 验证。
3. 问题分级计数：高 0、中 0、低 3、观察项 6。3 条低级别问题均不阻断软件侧通过，建议由 leader 转交实现负责人/文档负责人在 1.1.0 收口时一并修正。
4. 后续动作：① 将低-1/低-2/低-3 转交对应负责人修正（只改文档/测试，不动已通过的实现逻辑）；② 由运维/DBA 按 `docs/oscar-verification-1.1.0.md` 在真 OSCAR 执行验证并填写实际结果，门禁结论落盘后再由 leader 决定发布或走降级路径；③ 真 OSCAR 验证未过前，1.1.0 保持“未实库验证”口径。
