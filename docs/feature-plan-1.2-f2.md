# SchemaForge 1.2 F2（@AutoColumn renameFrom）设计补全稿与可开工复核结论

- **编制**：石磐安（后端开发组长）
- **日期**：2026-12-30
- **依据（按效力）**：`docs/feature-plan-decision.md`（终局裁决书，最高效力；重点第三章 1～9 项、第五章、第七章）、`docs/feature-plan-1.1.md`（F2 原始设计、Q4/Q5/Q7/Q8）、`docs/feature-plan-review.md`（第一轮两处缺口、M1/M2/M3/L1/L3）、`README.md`（1.0.0 契约 374 行；1.1.0 回填在并行进行，规则 10 为 F1 预留，规则 11 为 F2 预留）
- **性质**：设计补全稿 + 逐项复核结论 + README 回填草案文字。只写本文档，不改源码、pom、README、其他文档；不做 git 操作；不实施 F2。
- **版本约束**：F2 归属 1.2.0；F2 编码可与 1.1.0 收尾并行（前提：1.0.0 基线 tag 已按裁决第六章打好且本复核通过）；**1.2.0 发布不早于 1.1.0**；真 OSCAR `RENAME COLUMN` 验证为 1.2.0 发布门禁（第七章）。
- **状态说明（2026-12-30 补记）**：截至 2026-12-30，1.1.0 已完成（软件侧实现、复核修正与独立验收通过；真 OSCAR 实库验证尚未完成，不构成生产可用/发布放行）；规则 10 已作为 F1 脚本导出规则生效；规则 11 仍预留给 F2 状态矩阵；F2 归 1.2.0、未开工，发布不早于 1.1.0 且真 OSCAR RENAME 验证为 1.2.0 门禁。

---

## 0. 复核结论摘要

- 对照裁决书第三章第 1～8 项逐项核查，**全部满足，无偏离**；按第三章第 9 项，本补全稿**复核通过，F2 可进入 1.2.0 立项与编码**。
- **无需上报钟帷幄的偏离项**。
- 关键复核口径一句话：四态判定唯一来源为 `RenameResolver`；快照改名投影只在动库态一次性执行；定义自洽校验全状态生效；幂等跳过态下 `renameFrom` 不参与投影与索引集合调整；改名来的列只有列名变化，其他列属性以库现状为准；旧索引只建新 + WARN，工具永不 DROP；属性为空路径与 1.0.0 逐字节一致。
- 计数明细"改名 n"与"属性为空逐字节一致"两项裁决要求同时满足的实现口径：**仅当改名次数大于 0 时在"建表"后输出"改名 n"，为 0 时保持 1.0.0 原文**（见 §2.7、§3.1）。此为实现口径，不是对裁决的偏离。
- 边界与门禁：规则 1 封闭白名单仅 `@AutoColumn(renameFrom)` 一条例外且仅限 `RENAME COLUMN`（第五章）；真 OSCAR RENAME 验证通过前不得以生产可用交付，验证失败降级为 F1 导出 RENAME 脚本交 DBA（第七章）。

---

## 1. 设计总览

### 1.1 启动流程（F2 接入后）

`SchemaForgeRunner.run()` 的顺序固定为：

1. 扫描 `@AutoTable` 实体 → `EntityParser.parse` 解析（`renameFrom` 在解析时用共享归一化工具归一化，写入 `ColumnDefinition.renameFrom`）→ 按表名字典序排序。
2. `readExistingTables` 由 `DatabaseSchemaReader` 读取库中快照（表不存在不出现在 map 中）。
3. **新增：`RenamePlan renamePlan = new RenameResolver().resolve(tables, existingTables)`**——读库后、校验前，一次性计算全部表/列的四态与新建忽略态。
4. `DefinitionValidator.validate(tables, existingTables, renamePlan)`——定义自洽校验、库状态错误校验、索引引用校验全部使用同一 `renamePlan`，先于任何 DDL，不受 `fail-fast` 控制。
5. 逐表按表名字典序：`SchemaDiffer.diff(table, existingTables.get(table.getName()), renamePlan.forTable(table.getName()))`，在 `diff` 内部完成改名动作生成与库快照一次性投影，产出同一份 `List<DdlAction>`。
6. 下游出口：1.1.0 起若 `script-export` 非空走 `ScriptExporter`（规则 10，导出 `List<DdlAction>`，不执行），否则走 `DdlExecutor.execute`；dry-run 由执行器统一按同一动作列表打印。**F2 不区分执行/导出/dry-run 模式**，`RENAME_COLUMN` 作为普通 `DdlAction.Kind` 自动进入日志、导出脚本与计数；`dry-run=true` 叠加导出时按规则 10 只打日志不写文件。

### 1.2 新增与改动类清单

| 类 / 文件 | 改动内容（只到类/方法/数据结构，不写实现代码） |
|---|---|
| `io.schemaforge.annotation.AutoColumn` | 新增属性 `String renameFrom() default ""`，JavaDoc 写明判定见规则 11、其他列属性对改名来的列不生效 |
| `io.schemaforge.model.ColumnDefinition` | 新增字段 `String renameFrom = ""` 及 getter/setter（非空即已归一化的旧列名） |
| `io.schemaforge.util.NamingUtils` | 新增共享归一化方法 `normalizeColumnRef(String raw)`（原 `EntityParser.parseIndex` 的 `containsLowerCase` 分流逻辑迁入，`@AutoIndex.columns` 与 `renameFrom` 共用） |
| `io.schemaforge.scan.EntityParser` | `parseColumn` 增加 `column.setRenameFrom(NamingUtils.normalizeColumnRef(autoColumn.renameFrom()))`；`parseIndex` 的列名归一化改调 `NamingUtils.normalizeColumnRef`，行为不变；`shouldSkip` 与跳过逻辑不变（`ignore = true` 优先于 `renameFrom` 的结构保障） |
| `io.schemaforge.resolve.RenameState`（新增，或置于 `io.schemaforge.diff` 同包） | 枚举：`NEW_TABLE`、`RENAME_REQUIRED`、`ALREADY_RENAMED`、`ERROR_BOTH_MISSING`、`ERROR_BOTH_PRESENT` |
| `io.schemaforge.resolve.RenameEntry`（新增） | 不可变数据：`tableName`、`entityClassName`、`oldName`、`newName`、`state` |
| `io.schemaforge.resolve.TableRenamePlan`（新增） | 数据：`tableName`、`entityClassName`、`newTable` 标记、`List<RenameEntry> entries`（按新列名升序）；方法：`entries()`、`activeRenames()`（仅 `RENAME_REQUIRED`，按旧列名字典序升序）、`newTableIgnored()`（仅 `NEW_TABLE`，按新列名升序） |
| `io.schemaforge.resolve.RenamePlan`（新增） | 数据：`Map<String, TableRenamePlan>`；方法：`forTable(String tableName)`（无声明时返回空计划） |
| `io.schemaforge.resolve.RenameResolver`（新增） | 方法 `RenamePlan resolve(List<TableDefinition> tables, Map<String, DatabaseTable> existingTables)`；纯计算、无 IO、无日志、不改入参 |
| `io.schemaforge.validate.DefinitionValidator` | `validate(List<TableDefinition>, Map<String, DatabaseTable>, RenamePlan)`；新增 `validateRenameSelfConsistency`、`validateRenameStates`、`buildFinalColumns`（仅 `activeRenames()` 做减法） |
| `io.schemaforge.diff.SchemaDiffer` | `diff(TableDefinition, DatabaseTable, TableRenamePlan)`；新增 `appendRenameColumns`、`projectSnapshot`、旧索引 WARN 判定；`appendMissingColumns` / `appendMissingIndexes` / `appendComments` 全部改读投影后快照；新建表分支打 INFO |
| `io.schemaforge.ddl.DdlGenerator` | 新增 `renameColumn(String tableName, String oldName, String newName)` → `ALTER TABLE 表名 RENAME COLUMN 旧列名 TO 新列名`（名称不带引号，规则 5） |
| `io.schemaforge.ddl.DdlAction.Kind` | 新增枚举值 `RENAME_COLUMN` |
| `io.schemaforge.ddl.DdlExecutor` | `formatCounts` 在"建表"后条件插入"改名 n"（仅 n > 0 输出，见 §2.7） |
| `io.schemaforge.autoconfigure.SchemaForgeRunner` | 读库后插入 `RenameResolver.resolve`；把 `renamePlan` 传给 `DefinitionValidator`，按表传给 `SchemaDiffer` |
| 不改动 | `DatabaseSchemaReader`、`OscarDialect`、`DatabaseTable` 结构、`SchemaForgeProperties`（不加全局开关）、`DdlGenerator` 其他方法。现有快照的列名/索引名/表注释/列注释四类信息已足够支撑四态判定、投影与注释比对；列类型/可空/默认值/主键不读取也不比对（一律以库现状为准） |

---

## 2. 逐项设计（对应裁决书第三章 1～8 项）

### 2.1 差分快照改名投影（对应第 1 项）

**数据流（`SchemaDiffer.diff` 既有表分支，顺序固定）**：

1. 取 `TableRenamePlan tablePlan`，`List<RenameEntry> active = tablePlan.activeRenames()`（仅 `RENAME_REQUIRED`，已按旧列名字典序升序）。
2. `appendRenameColumns`：对 `active` 逐条生成 `DdlAction(Kind.RENAME_COLUMN, DdlGenerator.renameColumn(table, old, new), logText)`。logText 固定格式：`表 <表名> 列改名 <旧列> -> <新列>（数据随列保留） -> <SQL>`。此阶段位于表内最前（建表不存在时无此阶段），先于加列/建索引/注释。
3. **一次性投影**：`DatabaseTable projected = projectSnapshot(existing, active)`。`projectSnapshot` 不修改 `existing` 原快照，返回新 `DatabaseTable`：
   - `columnNames`：复制后在动库态逐条 `remove(oldName)`、`add(newName)`；
   - `columnComments`：复制后对每条动库态改名迁移键——移除 `oldName` 键与防御性移除 `newName` 键，若旧键存在则把旧值放到 `newName` 键下（旧列注释随列迁移）；
   - `indexNames`：原样复制（索引名不随列改名变化）；
   - `tableComment`：原样复制。
   - 投影只消费 `active`（`RENAME_REQUIRED`）；`ALREADY_RENAMED` 不进入 `active`，故不参与投影。
4. 后续三阶段全部改读 `projected`：
   - `appendMissingColumns(definition, projected, actions)`：新列名已在 `projected.columnNames` 中 → 不生成 `ADD 新列`；旧列名不在实体列集合中（定义自洽校验禁止）→ 也不生成 `ADD 旧列`。
   - `appendMissingIndexes(definition, projected, active, actions)`：按 `projected.indexNames` 只按名比对（与 6.5 一致），并做旧索引 WARN 判定（见 §2.6）。
   - `appendComments(definition, projected, false, actions)`：对改名来的列，`newColumn = !projected.columnNames.contains(列名)` 为 `false`；`existingComment = projected.columnComments.get(新列名)` 取到迁移后的旧注释；仅当注解 `comment` 非空且与迁移后注释不同才生成 `COMMENT ON COLUMN 新列名`；注解 `comment` 为空直接跳过。表注释逻辑不变。

**新建表分支**：`existing == null` 时不投影、不生成 RENAME；`SchemaDiffer` 对 `tablePlan.newTableIgnored()` 逐条打 INFO（见 §2.7），随后按现行逻辑执行建表、建索引、注释；字段按普通列使用全部注解属性（此时 renameFrom 被忽略，不因其存在而禁用到类型/长度等属性）。

**禁止同表同时生成 RENAME OLD TO NEW 与 ADD NEW（证明）**：
- 动库态下 `active` 中每条 `old→new` 都在投影时把 `newName` 加入 `projected.columnNames`；
- `appendMissingColumns` 只遍历实体列（实体列不可能含旧列名——自洽校验禁止旧名撞本实体任何列名；新列名即实体列名），对 `newName` 判定为已存在，故不会生成 `ADD NEW`；
- 全表所有列名唯一（既有重复列名校验），不存在同一新列被两个改名引用；投影在差分入口一次完成，三处判定看到同一份 `projected`，不存在某处读原快照导致双动作的路径。

**禁止改名来的列注释无条件重发（证明）**：
- 未投影时 `appendComments` 会因 `newName` 不在原快照列集合而把改名来的列当新增列，无条件发 `COMMENT ON`；投影后 `newName` 已在列集合，`newColumn=false`；且旧注释值已迁移到 `newName` 键下，比较的是"注解 comment"与"随列保留的库中旧注释"：
  - 注解 comment 为空 → 不发；
  - 注解 comment 与旧注释相等 → 不发；
  - 注解 comment 与旧注释不同 → 发一次更新（这是 6.4 对已有列的既定语义，属于期望行为）。

**幂等证明（二次启动零动作）**：
- 第一次启动（动库态，记原始快照 S0）生成：1 条 RENAME（必有）+ 0 条 `ADD 新列` + 至多 1 条该列注释更新（仅注解非空且与旧注释不同时）+ 按名缺则建的新索引；执行后库快照 S1 满足：`old` 不存在、`new` 存在、`new` 列定义/数据/默认值/主键/索引沿用原列、列注释为"旧注释（或首次更新的注解注释）"、索引名集合包含首次新建的索引名。
- 第二次启动：旧不在/新在 → `RENAME_REQUIRED` 的 `active` 为空，状态为 `ALREADY_RENAMED`，不投影、不生成 RENAME；`appendMissingColumns` 对 `new` 判定已存在，零加列；`appendMissingIndexes` 按名全部已存在，零建索引；`appendComments`：注解为空跳过；注解非空时与 S1 中注释相等（首次已对齐），零注释。**结论：在代码与库结构不变的前提下，第二次启动动作数为 0，且 `renameFrom` 长期保留在实体上不会重复改名。**
- 首次执行中途失败（`fail-fast: true` 在 RENAME 之后某条失败）：已成功 RENAME 因隐式提交保留，再次启动落入 `ALREADY_RENAMED` 幂等跳过态，按现行 6.x 规则补齐剩余加列/索引/注释，不会重复 RENAME。
- 新建表：第一次建表用新列名；第二次启动表已存在且旧不在/新在 → 幂等跳过态，零动作。

---

### 2.2 作用态分层（对应第 2 项）

**四态矩阵与新建忽略态（名称均按大写归一化后比对，规则 5）**：

| 表状态 | 旧列在库 | 新列在库 | `RenameState` | 行为 | 定义自洽校验（3 项） | 快照投影 / 最终列集合调整 / 索引引用联动 |
|---|---|---|---|---|---|---|
| 表不存在（新建） | — | — | `NEW_TABLE` | **忽略 renameFrom + INFO**（每字段一条）；按新列名建表，无 RENAME | **生效** | 不生效（按注解列建表） |
| 表存在 | 在 | 不在 | `RENAME_REQUIRED`（动库态） | **唯一生成 RENAME** 的状态；唯一做投影与调整的状态 | **生效** | **生效** |
| 表存在 | 不在 | 在 | `ALREADY_RENAMED`（幂等跳过态） | 幂等跳过，不生成 RENAME；`renameFrom` 视同不存在 | **生效** | **不生效**（不投影、不做"库中列 − 旧列 + 新列"调整） |
| 表存在 | 不在 | 不在 | `ERROR_BOTH_MISSING` | **启动报错**（定义校验，疑似旧列名拼错；先于任何 DDL、不受 fail-fast 控制） | **生效** | 不生效（已报错） |
| 表存在 | 在 | 在 | `ERROR_BOTH_PRESENT` | **启动报错**（定义校验，两列并存无法判断意图，须人工处理；先于任何 DDL、不受 fail-fast 控制） | **生效** | 不生效（已报错） |

**定义自洽校验（所有状态生效，含新建表/跳过态/报错态，检查对象为经 6.2 跳过规则过滤后的模型列）**：

1. **同一旧列被多个字段引用**：表内按列名顺序扫描，`oldName → 首个引用列` 映射出现重复即报错，信息含表名、实体类名、旧列名、两个新列名。
2. **renameFrom 旧名撞本实体任何列名（含禁止链式改名）**：归一化旧列名出现在 `table.getColumns()` 任何列名集合中即报错（自身新旧相等的情况由第 3 条先给出精确信息）；报错信息提示"链式改名请分两次发版"。被 6.2 跳过的字段（`ignore = true`、`@TableField(exist = false)`、`transient`、`static`）不是模型列，不构成撞名；同批 `A→B` 且 `B→C` 会因 `B` 是本实体列名被拦截。
3. **旧名归一化后等于新名**：`oldName.equals(column.getName())` 即报错，信息含表名、实体类名、列名，提示无意义改名/疑似笔误。

**仅动库态生效的三项（限定边界，不得扩散）**：

1. **最终列集合调整**：`DefinitionValidator.buildFinalColumns` 仅在 `existing != null` 时取"注解列名集合 ∪ 库中现有列名集合"，再对 `tableRenamePlan.activeRenames()`（仅 `RENAME_REQUIRED`）逐条 `remove(oldName)`（新列名已在注解列名集合中，同时显式加入新列名以自证）。幂等跳过态 `activeRenames()` 为空，新列保留在"库中列 ∪ 注解列"中，不会被减掉。
2. **差分快照投影**：`SchemaDiffer.projectSnapshot` 只读取 `activeRenames()`；跳过态不投影。
3. **索引引用联动校验**：`validateIndexes` 使用上述 `finalColumns`；仅在动库态把旧列从最终列集合剔除，所以 `@AutoIndex(columns = {"旧列名"})` 在校验阶段报错并提示改用新列名；`@AutoIndex(columns = {"新列名"})` 与字段 `index = true`（自动用列名=新列名）在动库态与幂等跳过态均通过，**不会出现二次启动误报"引用不存在的列"**。

**校验时序**：`RenameResolver` 在 `DefinitionValidator` 之前完成状态计算；`DefinitionValidator` 顺序为：表名重复 → 同表列名重复 → rename 自洽三项 → rename 库状态错误（双不存在、双存在）→ 索引校验（引用列、显式名长度、撞名）。所有错误均在任何 DDL 之前抛出 `SchemaForgeException`，不受 `fail-fast` 控制；错误信息必须包含表名、实体类名、列名（索引错误含索引名）。

---

### 2.3 共享 RenameResolver（对应第 3 项）

**职责与唯一性**：`RenameResolver.resolve(tables, existingTables)` 是四态与新建忽略态的**唯一判定点**。输入为已排序的 `List<TableDefinition>` 与只读库快照 map；输出不可变 `RenamePlan`。

**计算顺序（确定性）**：
1. 按 `tables` 既有表名字典序逐表；
2. 表内按 `table.getColumns()` 中列名升序遍历带非空 `renameFrom` 的列，逐条建 `RenameEntry`；
3. 判定：
   - `existingTables.get(tableName) == null` → `NEW_TABLE`；
   - 否则 `oldPresent = existing.getColumnNames().contains(oldName)`、`newPresent = existing.getColumnNames().contains(newName)`，映射为四态之一（旧在新不在→`RENAME_REQUIRED`；旧不在新在→`ALREADY_RENAMED`；双不在→`ERROR_BOTH_MISSING`；双在→`ERROR_BOTH_PRESENT`）；
   - 状态错误不在此处抛出，记录在 `RenameEntry` 中由 `DefinitionValidator` 统一抛出（保证"定义校验"集中、错误信息统一、校验先行语义不变）。
4. 无 `renameFrom` 的表生成空 `TableRenamePlan`，不产生额外对象语义。

**共享约束（禁止两处各自判定）**：
- `DefinitionValidator` 只读 `renamePlan` 的状态、旧名、新名，**禁止**再访问 `existing.getColumnNames().contains(oldName/newName)` 判态；
- `SchemaDiffer` 只读 `renamePlan.forTable(tableName)` 的 `activeRenames()` / `newTableIgnored()`，**禁止**自行对旧列/新列做存在性判定；
- 两个消费方拿到的是同一 `RenamePlan` 实例（测试可用同一 plan 分别喂给校验器与差分器断言一致结论）。
- `RenameResolver` 不访问 JDBC、不写库、不打印日志、不修改 `TableDefinition` / `DatabaseTable`；新建表的 INFO 日志由 `SchemaDiffer` 在新建表分支输出（见 §2.7），保证校验失败时无多余改名 INFO。

---

### 2.4 renameFrom 归一化（对应第 4 项）

**共享工具**：在 `NamingUtils` 新增静态方法 `normalizeColumnRef(String raw)`，规则与现行 `@AutoIndex.columns` 完全一致：
1. 去首尾空白（`trim`）；结果为空串视为"未声明 renameFrom"；
2. `trim` 后**含小写字母**（`Character.isLowerCase` 任一命中）→ `NamingUtils.toUpperUnderscore`（驼峰转大写下划线）；
3. 不含小写字母 → `NamingUtils.normalizeName`（trim + `toUpperCase(Locale.ROOT)`）；
4. `EntityParser.parseIndex` 的 `columns` 每项改调 `normalizeColumnRef`（删除类内私有 `containsLowerCase`，逻辑唯一化）；`EntityParser.parseColumn` 对 `autoColumn.renameFrom()` 调用同一方法。

**典型输入输出（回归基线）**：

| 原始写入 | 归一化结果 | 说明 |
|---|---|---|
| `tenantId` | `TENANT_ID` | 含小写，走驼峰转大写下划线 |
| `TENANT_ID` / `  TENANT_ID  ` | `TENANT_ID` | 不含小写，trim + 大写 |
| `deptName` | `DEPT_NAME` | 与 `DEPT_NAME` 等价 |
| `MD5SUM` | `MD5SUM` | **不得变为 `MD5_SUM`**（无小写不走驼峰拆分） |
| `md5sum` | `MD5SUM` | 含小写但无大写边界，转换后仍为 `MD5SUM` |
| `V2FLAG` / `v2Flag` | `V2FLAG` / `V2_FLAG` | 与既有 `@AutoIndex.columns` 行为逐字节一致 |
| `""` / 空白串 | `""` | 未声明 renameFrom |

新列名本身仍按既有规则归一化（`@AutoColumn.name` 或字段名，规则不变），`renameFrom` 只作用于旧列名。回归用例须同时覆盖 `@AutoIndex.columns` 旧行为不变与 `renameFrom` 新路径（见 §2.8 T19）。

---

### 2.5 属性不生效清单与示例澄清（对应第 5 项）

**改名来的列（动库态 RENAME 后）属性生效矩阵**：

| `@AutoColumn` / 字段属性 | 对改名来的列是否生效 | 口径 |
|---|---|---|
| `renameFrom` | 参与判定 | 仅声明旧列名；动库态执行 RENAME，跳过态/新建表不产生 RENAME |
| 字段名 / `name` | 生效 | 决定新列名（改名目标） |
| `sqlType`、`length`、`precision`、`scale`、`nullable`、`defaultValue`、`primaryKey` | **一律不生效** | 类型、长度、精度、可空性、默认值、主键约束全部以库中现状为准（RENAME 只改名，列定义、NOT NULL、DEFAULT、主键约束不变） |
| `comment` | 按 6.4 生效 | RENAME 保留库中原注释；注解非空且与库中现值不同才 `COMMENT ON` 更新，空则不管 |
| `index` | 生效 | 按新列名生成单列自动索引并照常建；旧自动索引仍在时按 6.5 打 WARN（见 §2.6） |
| `ignore = true` | **ignore 优先** | 字段在 `EntityParser.shouldSkip` 阶段整体按 6.2 跳过，`renameFrom` 视同未写：不解析、不校验、不判态、不投影、不生成 RENAME、不输出新表 INFO |

说明：新建表场景下 `renameFrom` 被整体忽略，字段按普通列按全部注解属性建表（此时 `length` 等对新建列正常生效）；"属性不生效"只针对已存在列被改名后的列定义。

**示例澄清（不得带 `length` 等误导属性）**：

```java
// 字段 applyDeptName 改名为 deptName：库中原列 APPLY_DEPT_NAME 改名后数据随列保留
@AutoColumn(renameFrom = "APPLY_DEPT_NAME")
private String deptName;
```

不要写成 `@AutoColumn(renameFrom = "APPLY_DEPT_NAME", length = 128, ...)` 期待 `length` 生效；确有类型/长度等变更需求时按规则 1 手工处理。

**§5.2 / §6.3 / §6.4 同步澄清**（回填草案见 §3.2、§3.4、§3.5）：
- §5.2：`renameFrom` 行 + 固定设计规则新增"renameFrom 只改名"条（列出不生效属性、comment/index 例外语义、ignore 优先）；
- §6.3：补"改名来的列 `defaultValue` 不生效，库中原默认值随列保留"；
- §6.4：补"改名来的列 RENAME 保留原注释；comment 非空且不一致才更新；差分基于投影后快照，不无条件重发"。

---

### 2.6 旧索引处理（对应第 6 项，Q5 维持）

- **旧索引**：RENAME 后旧自动索引名字不变、列引用自动跟随新列名，索引继续有效（Oracle 兼容语义；H2 独立探针已证实，真 OSCAR 以第七章门禁验证为准）。
- **新列自动索引**：改名后的字段若标 `index = true`（或 `@AutoIndex` 引用新列名），按 6.5 自动命名规则生成新索引名（含 30 字符超长截取：前 25 字符 + `_` + 4 位 MD5 哈希），按"库中无同名索引则建"照常创建。**不做旧名→新名映射跳过**，不给 6.5"比对只按索引名"开洞。
- **WARN 判定（确定性，不读索引列）**：`SchemaDiffer.appendMissingIndexes` 在决定创建某索引（索引名不在 `projected.indexNames` 中）时，若该索引为自动命名（`explicitName == false`）且其列集合包含至少一个本次 `activeRenames()` 的新列名，则构造"旧列名版本列序"：把列集合中所有动库态改名的新列名替换回对应旧列名，调用 `NamingUtils.generateIndexName(tableName, oldColumns)` 得到候选旧自动索引名；若 `projected.indexNames` 含该名（大写比对），输出一条 WARN 并去重。单列 `index = true` 即候选 `IDX_<表>_<旧列名>`（超长同样走哈希截取）。
- **WARN 日志格式**：logger `io.schemaforge`，前缀 `[schema-forge] `，级别 WARN：`表 <表名> 的旧自动索引 <旧索引名> 仍存在（对应列 <旧列名> 已改名为 <新列名>），请评估后手工 DROP；工具永不删除索引`。WARN 在差分阶段产生，执行/dry-run/导出三种模式同样可见；不计入 DDL 条数与分类计数。
- **跳过态不输出旧索引 WARN**：WARN 判定只消费 `activeRenames()`；`ALREADY_RENAMED` 下 `renameFrom` 视同不存在，不改写该语义。
- **显式命名索引**：名字不随改名变化；按 6.5 同名跳过（库中已有同名索引则不生成任何动作，不核对列）；若显式索引名库中不存在则照常创建（不做旧索引名映射，也不做自动名 WARN）。
- **底线**：工具永不 `DROP` 任何索引（规则 1/第五章）；旧索引的清理动作以 WARN 提示人工评估后执行。

---

### 2.7 其余口径与执行/计数（对应第 7 项）

- **Q4 新建表**：表不存在时忽略 `renameFrom`，按新列名建表，并对每个声明了 `renameFrom` 的字段打一条 INFO：`表 <表名> 不存在（新建表），忽略列 <新列名> 的 renameFrom=<旧列名>`（按新列名字典序输出；非 DDL，不计入计数）。定义自洽校验仍生效。
- **Q7 不加全局开关**：不新增任何配置项；`renameFrom` 非空即显式书面声明。预演通道为 dry-run 与 1.1.0 的脚本导出（规则 10）。
- **Q8 表内顺序**：**建表 → 改名（仅动库态，按旧列名字典序）→ 加列（列名字典序）→ 建索引（索引名字典序）→ 注释（先表后列、列名字典序）**；表间仍按表名字典序。新建表无改名阶段。
- **DDL 与动作**：`DdlAction.Kind.RENAME_COLUMN`；SQL `ALTER TABLE <表名> RENAME COLUMN <旧列名> TO <新列名>`；logText 见 §2.1；导出脚本直接使用 `DdlAction.getSql()`，每条以 `;` 结尾由导出器统一处理（规则 10）。
- **计数（同时满足"加改名 n"与"属性空逐字节一致"）**：`DdlExecutor.formatCounts` 顺序为 建表、改名、加列、建索引、注释；**仅当 `RENAME_COLUMN` 计数 > 0 时**在"建表 a"之后插入"改名 n"，即 `（建表 a、改名 n、加列 b、建索引 c、注释 d）`；改名计数为 0 时输出与 1.0.0 完全相同的 `（建表 a、加列 b、建索引 c、注释 d）`。dry-run 复用同一 `formatCounts`。1.2.0 合并 1.1.0 的 `ScriptExporter` 时，文件头分类统计按同一条件口径增加"改名 n"（仅 >0 输出），与逐条动作对账；属性为空/无改名时导出头保持 1.0.0/1.1.0 既有格式。
- **dry-run / 导出可见性**：`RENAME_COLUMN` 是普通动作：dry-run 逐条带 `[dry-run]` 打印，导出模式写入脚本并在头部分类计数体现；`dry-run=true` 且 `script-export` 非空按规则 10 只打日志不写文件、不建目录。
- **表内混合动作的确定性**：多个改名按旧列名字典序（不是新列名字典序）；改名先于加列/建索引/注释，保证后续语句引用的都是新列名。

---

### 2.8 测试规划（对应第 8 项）

单元测试（`NamingUtilsTest`、`EntityParserTest`、`RenameResolverTest`、`DefinitionValidatorTest`、`SchemaDifferTest`、`DdlGeneratorTest`、`DdlExecutorTest`）与 H2 Oracle 兼容模式集成测试（`SchemaForgeH2IntegrationTest` 等）分层覆盖：

| 编号 | 场景 | 预期断言 |
|---|---|---|
| T1 | 四态① 动库态（旧在/新不在） | 仅 1 条 `ALTER TABLE ... RENAME COLUMN`；无 `ADD 新列`；计数含"改名 1" |
| T2 | 四态② 幂等跳过态（旧不在/新在） | 零 DDL、零报错；`@AutoIndex(columns={"新列"})` 与 `index=true` 通过校验 |
| T3 | 四态③ 双不存在 | 启动报错（含表/列/实体名）；库中无任何 DDL 痕迹 |
| T4 | 四态④ 双存在 | 启动报错（含表/列/实体名）；库中无任何 DDL 痕迹 |
| T5 | 五场景⑤ 新表忽略 | 建表用新列名、无 RENAME、无旧列；INFO 含表/列/renameFrom；二次启动零动作 |
| T6 | 改名后数据可读 | 预置旧列多行数据（字符/数值/空值），RENAME 后查询新列数据完整一致 |
| T7 | 二次启动幂等零动作 | 改名成功后连续多次启动零 DDL、零注释重发；`renameFrom` 长期保留 |
| T8 | 注释不无条件重发 | 注解 comment 与旧库注释一致→首次无 COMMENT；不一致→仅一次 `COMMENT ON 新列`；二次零动作 |
| T9 | 校验① 同一旧列多字段引用 | 报错含表/旧列/两个新列/实体；无 DDL |
| T10 | 校验② 旧名撞实体列名（含链式 A→B、B→C） | 报错并提示分两次发版；无 DDL |
| T11 | 校验③ 旧名归一化后等于新名 | 报错含表/列/实体；无 DDL |
| T12 | 校验④ 动库态索引引用旧列（`@AutoIndex(columns={"OLD"})`） | 校验阶段报错并提示改用新列名；无 DDL |
| T13 | 自洽校验全状态 + ignore 优先 | 跳过态/新建表下重复旧列引用、旧==新仍报错；`ignore=true` 与 `renameFrom` 同写不报错、不 RENAME、不输出 INFO |
| T14 | 同表混合动作顺序 | 两个改名按旧列名字典序 → 加列 → 建索引 → 注释；`@AutoIndex` 引用新列名成功 |
| T15 | 旧索引 WARN / 显式索引跳过 | 预置旧自动索引（含 >30 字符截取哈希名）时：新建 `IDX_<表>_<新列>` + WARN 含旧索引名；显式同名索引跳过；全程无 `DROP` 语句；跳过态不输出旧索引 WARN |
| T16 | dry-run RENAME 可见且计数含"改名" | `[dry-run]` 逐条含 RENAME，汇总为 `（建表 …、改名 1、…）`，库无变化 |
| T17 | 导出模式 RENAME 可见且计数含"改名" | 导出脚本含 RENAME 且位于加列/索引/注释之前，文件头统计含"改名 1"；`dry-run=true` 叠加导出只打日志不写文件（规则 10） |
| T18 | 属性不生效 | 改名字段写与库不同的 `length/sqlType/precision/nullable/defaultValue/primaryKey`：改名后库列类型、长度、精度、可空、默认值、主键约束均不变；`comment` 仍按 6.4 更新 |
| T19 | 归一化回归 | `deptName`=`DEPT_NAME`、`MD5SUM` 不变 `MD5_SUM`、空白 trim、`@AutoIndex.columns` 旧行为逐字节一致 |
| T20 | 快照投影单元测试 | 投影后列名、列注释键迁移、索引名不变；原 `DatabaseTable` 入参未被修改 |
| T21 | RenameResolver 单元测试 | 四态+新建忽略态判定；校验器与差分器共用同一 plan 结论一致 |
| T22 | 计数条件格式 | 改名 0 时输出 1.0.0 原格式；改名 >0 时输出 `（建表 a、改名 n、加列 b、建索引 c、注释 d）` |
| T23 | 属性空全量回归 | 既有 62 项 + 1.1.0 新增测试全绿；不写 `renameFrom` 的默认路径日志/输出/导出文件与 1.0.0（及 1.1.0 默认路径）逐字节一致；jar 构建口径（JDK8、major=52、`spring.factories`）不变 |

---

### 2.9 边界守护、发布门禁与版本约束（第五章、第七章）

- **封闭白名单（第五章）**：1.2.0 对规则 1 仅允许 `@AutoColumn(renameFrom)` 一条例外，且仅限"旧列在/新列不在"动库态执行 `RENAME COLUMN`；白名单之外一律不做（不删表、不删列、不改已有列类型/长度/精度/可空性/默认值/主键约束；F4 未过独立评审前不排期不承诺）。
- **每次扩例外两关**：(a) 属性为空/配置为空与 1.0.0 逐字节一致全量回归（62 项 + 新增，输出/日志零差异）；(b) 真 OSCAR 实库验证通过。缺一不得合并、不得发布。
- **显式声明才动库**：只有 `renameFrom` 非空且判定成立才 RENAME，禁止自动推断改名、禁止隐式迁移；不加全局开关。
- **永不 DROP**：旧索引只建新 + WARN，不删旧索引。
- **发布门禁（第七章）**：1.2.0 发布前必须在真 OSCAR 实库验证 `RENAME COLUMN` 语法、数据/注释/默认值/NOT NULL/主键/索引跟随行为、幂等二次启动零动作以及 F1 导出脚本整文件顺序执行；验证记录并入 `docs/oscar-verification-*`。验证不通过则**降级**：通过 F1 导出 `RENAME COLUMN` 脚本交 DBA 手工执行，**不启用自动 RENAME**，待验证通过后再启用。
- **版本串行**：1.2.0 发布不早于 1.1.0；F2 编码可与 1.1.0 收尾并行，但以 1.0.0 基线 tag 已打且本复核通过为前提。

---

## 3. README 回填草案（可直接落成条文）

> 说明：以下文字基于 1.0.0 README（374 行）章节号编写；1.1.0 并行回填后规则 10 为 F1（规则编号统一约定），本稿新增 **规则 11** 为 F2。合并时按落位章节替换/插入，**规则只讲一处**：状态矩阵与 renameFrom 判定唯一权威在 §9 规则 11，§5.2/§6.3/§6.4/§6.5/§10 只写属性/领域细则并交叉引用。

### 3.1 §4.2 计数口径（替换原"计数口径（设计决策）"段）

> **计数口径（设计决策）**：`共 N 条 DDL` **按下发时点统计**所有实际下发数据库的语句——`CREATE TABLE`、`ALTER TABLE ADD`、`ALTER TABLE ... RENAME COLUMN`、`CREATE INDEX`、`COMMENT ON` 全部计入，可与逐条日志一一对账；`fail-fast: false` 时执行失败的语句已下发、仍计入。计数明细固定顺序为建表、改名、加列、建索引、注释；**仅当存在改名动作时**在"建表"之后输出"改名 n"（`（建表 a、改名 n、加列 b、建索引 c、注释 d）`），不存在改名时保持 `（建表 a、加列 b、建索引 c、注释 d）`。`dry-run` 模式按同一口径统计计划执行的语句（日志示例见第 7 节）。执行阶段获取数据库连接失败属环境错误、无条件终止启动（见第 9 节规则 9）。

（§4.2 首次建表日志示例不变，因其无改名动作；1.1.0 回填的 §4.2 导出模式说明沿用同一条件口径。）

### 3.2 §5.2 @AutoColumn（新增属性行 + 固定设计规则 + 示例）

@AutoColumn 属性表新增一行：

> | renameFrom | 空 | 旧列名，本列由该旧列改名而来；旧列名与 5.3 columns 使用同一归一化规则；仅"旧列在/新列不在"动库态生成 `ALTER TABLE ... RENAME COLUMN`，状态判定与校验见规则 11；改名来的列类型/长度/精度/可空性/默认值/主键约束不生效，以库现状为准；与 `ignore = true` 同写时 ignore 优先 |

"以下三条为固定设计规则"改为"以下四条为固定设计规则"，新增第 4 条：

> - **renameFrom 只改名**：非空表示本列改名自旧列，是规则 1 的唯一显式例外（仅动库态执行 `ALTER TABLE ... RENAME COLUMN`，见规则 11）。改名来的列只改列名：`sqlType`、`length`、`precision`、`scale`、`nullable`、`defaultValue`、`primaryKey` 一律不生效，列定义、默认值与主键约束以库现状为准；`comment` 仍按 6.4 对改名后的列比对更新（非空且与库中现值不同才执行），`index = true` 仍按新列名建单列索引（见 6.5）。`renameFrom` 与 `ignore = true` 同写时 **ignore 优先**：字段整体按 6.2 跳过，`renameFrom` 视同未写。新建表忽略 `renameFrom` 并打 INFO，幂等跳过态不产生动作（见规则 11）。

示例（可放在固定设计规则之后；示例不带 `length` 等误导属性）：

```java
// 字段 applyDeptName 改名为 deptName：库中原列 APPLY_DEPT_NAME 改名后数据随列保留
@AutoColumn(renameFrom = "APPLY_DEPT_NAME")
private String deptName;
```

> 说明：改名来的列类型、长度、精度、可空性、默认值、主键约束以库现状为准，上述属性不生效；确需修改列定义请按规则 1 手工处理。新建表场景下 `renameFrom` 被忽略，字段按普通列使用全部注解属性建表。

### 3.3 §5.3 @AutoIndex 名称归一化（L3 措辞修正）

将"名称归一化"一条改为：

> - **名称归一化**：columns 每一项与 `@AutoColumn.renameFrom` 共用同一归一化规则：先去首尾空白；**含小写字母**才做驼峰转大写下划线转换（`tenantId` → `TENANT_ID`），否则仅 trim + 大写（`TENANT_ID` 不变，`MD5SUM` 保持 `MD5SUM`，不会被拆成 `MD5_SUM`）。因此 `tenantId` 与 `TENANT_ID` 两种写法等价，一条规则同时收下。

### 3.4 §6.3 默认值（新增一条）

> - **改名来的列**：`defaultValue` 不生效，库中原有默认值随列保留（见规则 11）。

### 3.5 §6.4 表注释与列注释（新增一条）

> - **改名来的列**：RENAME 保留库中原注释；`comment` 非空且与库中现值不一致时照常执行 `COMMENT ON` 更新，`comment` 为空时不管原注释；差分判定基于改名投影后的快照（旧列注释随列迁移到新列名下），不会把改名来的列当作新增列而无条件重发注释（见规则 11）。

### 3.6 §6.5 索引规则（新增一条）

> - **列改名后的旧索引**：RENAME 后旧索引名字不变、列引用自动跟随新列名。新列按本节自动命名规则生成的新索引照常创建；若旧自动索引（按本节自动命名规则由旧列名生成的索引名，含超 30 字符截取哈希）仍在库中，创建新索引时打一条 WARN 提示人工评估后 `DROP` 旧索引。不做旧名→新名的映射跳过（比对仍只按索引名），工具**永不 DROP** 任何索引。显式命名索引名字不变，库中同名照常跳过。

### 3.7 §7 配置（dry-run 计数说明补充；不新增配置项）

在 dry-run 日志示例后的说明中补充一句：

> 存在改名动作时，dry-run 逐条日志与导出脚本同样包含 `ALTER TABLE ... RENAME COLUMN`（每条带 `[dry-run]` 标记），计数明细在"建表"后增加"改名 n"（仅 n > 0 时输出，口径见 4.2）。`renameFrom` 不设配置开关：属性非空即显式声明。

### 3.8 §9 行为与限制（规则 1 / 4 / 8 替换 + 新增规则 11）

**规则 1 替换为**：

> 1. **只增不删**：不删表、不删列，不改已有列的类型、长度、精度、可空性、默认值、主键约束。已存在的列以库里现状为准，注解上改了对该列不生效（**注释除外**，见 6.4）。**唯一显式例外**：`@AutoColumn(renameFrom)` 非空且判定为动库态（旧列在、新列不在）时执行 `ALTER TABLE ... RENAME COLUMN`（只改名，不动列定义与数据，见规则 11）；属性为空时行为与 1.0.0 逐字节一致。除此之外不改已有列。

**规则 4 替换为**：

> 4. **执行顺序（写死）**：按**表名字典序**逐表处理；每张表内依次为 **建表（列序见 5.2）→ 改名（`ALTER TABLE ... RENAME COLUMN`，仅动库态，按旧列名字典序，见规则 11）→ 加列（`ALTER TABLE ADD`，按列名字典序）→ 建索引（按索引名字典序）→ 注释（`COMMENT ON`，先表注释、后列注释按列名字典序）**。新建表 / 新建列的注释也统一在注释阶段写入，不随建表语句附带。DDL 隐式提交，中途失败无法整体回滚；`fail-fast: true` 时抛异常终止启动，已成功执行的保留。处置流程见第 8 节。

**规则 8 替换为**：

> 8. **定义校验先行**：索引引用不存在的列（见 5.3）、索引撞名或显式名超长（见 6.5）、同一表名被多个实体映射、同表列名重复（含父子同名字段，见 6.2）、字段类型无默认映射（见 6.1）、**renameFrom 定义自洽校验（同一旧列被多个字段引用、旧名撞本实体任何列名、旧名归一化后等于新名，所有状态生效）与库状态错误（新旧列双不存在、双存在，见规则 11）**、DataSource 无法确定（见第 7 节）等定义与配置错误，以及**读取库中现有结构失败**，一律在**执行任何 DDL 之前**报错终止启动，错误信息指出具体表 / 列 / 索引 / bean 名。此类错误不受 `fail-fast` 控制——`fail-fast` 只控制 DDL 执行失败。

**新增规则 11**：

> 11. **renameFrom 改名（状态判定与唯一显式例外）**：`@AutoColumn(renameFrom)` 非空时，按本表库中快照判定（名称按规则 5 大写比对），状态与行为如下：
>     - **新建表（表不存在）**：忽略 renameFrom，按新列名建表，逐字段打一条 INFO；不投影、不生成 RENAME。定义自洽校验仍生效。
>     - **动库态（旧列在、新列不在）**：唯一生成 `ALTER TABLE 表名 RENAME COLUMN 旧列名 TO 新列名` 的状态。差分入口对库快照做一次性改名投影（旧列名→新列名，列注释键同步迁移，索引名不变），后续加列、建索引、注释判定全部基于投影后快照：不会同时生成 RENAME 与 ADD 新列，改名来的列注释不会无条件重发；索引引用校验的最终列集合按"库中列 − 旧列 ＋ 新列"计算。
>     - **幂等跳过态（旧列不在、新列在）**：视为已改过，跳过；renameFrom 视同不存在，不参与快照投影与最终列集合调整（防止二次启动 `@AutoIndex` / `index = true` 误报引用不存在的列）。
>     - **双不存在**：启动报错（定义校验，疑似旧列名拼错；先于任何 DDL、不受 fail-fast 控制）。
>     - **双存在**：启动报错（定义校验，两列并存无法判断意图，须人工处理）。
>     - **定义自洽校验（所有状态生效）**：同一旧列被多个字段引用、renameFrom 旧名撞本实体任何列名（含禁止链式改名，链式改名请分两次发版）、旧名归一化后等于新列名，一律启动报错。`renameFrom` 与 `ignore = true` 同写时 ignore 优先（字段整体按 6.2 跳过）。
>     - **改名来的列**：只改名，类型、长度、精度、可空性、默认值、主键约束以库现状为准，注解对应属性不生效（见 5.2、6.3、6.4）；旧索引名字不变、列引用跟随，新列自动索引照常建并按 6.5 打 WARN，显式命名索引同名跳过；工具永不 DROP。执行顺序见规则 4，计数见 4.2，dry-run/导出模式下 RENAME 同样可见。不加全局开关：属性非空即显式声明。

### 3.9 §10 常见问题（新增两问）

> **Q：字段改名怎么保住数据？**
> 给字段标 `@AutoColumn(renameFrom = "旧列名")`（旧列名归一化规则同 5.3），工具在"旧列在、新列不在"时执行 `ALTER TABLE ... RENAME COLUMN`，数据随列保留；改名来的列只改名，类型、长度、精度、可空性、默认值、主键约束一律以库现状为准，注解上这些属性不生效；`comment` 仍按 6.4 更新。改名成功后 renameFrom 可长期保留，二次启动自动跳过（幂等）。新建表忽略 renameFrom 并打 INFO。写了 renameFrom 但新旧列都不存在、或两列都存在，启动会报错（见规则 11）。链式改名请分两次发版。上线前用 dry-run 或导出脚本（第 7、8 节）核对 RENAME。
>
> **Q：改名后旧索引怎么处理？**
> RENAME 后旧索引名字不变、列引用跟随新列名，仍然有效。若字段同时需要新列名的自动索引，工具会照常建新索引并打 WARN 提示旧自动索引仍在；工具永不 DROP，请按 WARN 评估后手工 `DROP` 旧索引（确认业务无依赖）。显式命名的索引不受改名影响，库中同名照常跳过。详见 6.5 与规则 11。

### 3.10 编号与交叉引用统一表

| 条款 | 内容 | 交叉引用 |
|---|---|---|
| §9 规则 1 | 只增不删 + 唯一显式例外（RENAME COLUMN） | 指向规则 11、6.4 |
| §9 规则 4 | 表内顺序插入改名阶段 | 指向规则 11 |
| §9 规则 8 | 定义校验补 rename 自洽校验与状态错误 | 指向规则 11 |
| §9 规则 10 | F1 脚本文本导出（1.1.0 新增，F2 不改内容，仅复用其导出通道） | 本稿不改规则 10 |
| §9 规则 11 | renameFrom 状态矩阵与唯一例外（本稿新增，全文唯一权威） | §4.2/5.2/5.3/6.3/6.4/6.5/7/10 均指向此处 |
| §5.2 / §6.3 / §6.4 / §6.5 | 属性行、默认值、注释、旧索引领域细则 | 指向规则 11 |
| §4.2 / §7 | 计数含"改名 n"（n>0 条件输出）、dry-run/导出可见 | 指向 4.2、规则 10、规则 11 |

### 3.11 CHANGELOG + 升级指引交接要求（蓝图画负责编写，1.2.0 固定交付物）

不改变"README 是规则唯一出处"：CHANGELOG 与升级指引只做摘要并引用 README（规则 11、6.3/6.4/6.5）；须包含以下要点，其中滚动发布窗口指引为必写项：

- **CHANGELOG 1.2.0 要点**：新增 F2 `@AutoColumn(renameFrom)`（规则 1 首条显式例外，仅 `RENAME COLUMN`）；默认路径与 1.0.0/1.1.0 逐字节一致；无全局开关；改名来的列其他属性不生效；新建表忽略 + INFO；四态矩阵（双不存在/双存在启动报错；跳过态幂等）；旧索引名字不变 + 新自动索引照常建 + WARN + 永不 DROP；计数条件输出"改名 n"；版本前置（不早于 1.1.0）；真 OSCAR 验证门禁与失败降级路径（F1 导出 RENAME 脚本交 DBA）。
- **升级指引 1.2.0 要点（含滚动发布窗口）**：
  1. 发布前：dry-run 或 F1 导出脚本预演，确认改名清单与索引/注释动作，做好库备份；
  2. **滚动发布窗口**：改名期间**新旧版本节点不可同时运行**（旧版本实体仍用旧列名，启动会把已改名的旧列视为缺失并执行 `ADD 旧列`，既可能重建空列，也会让新版本节点落入"双存在"报错；且规则 6 无分布式锁）。标准窗口步骤：全部旧版本节点下线 → 新版本单节点启动完成 RENAME（或由 DBA 执行 F1 导出的 RENAME 脚本）→ 核对日志与库结构（旧列已消失、新列数据可读）→ 再启动其余新版本节点（落入幂等跳过态，零动作）；
  3. 旧索引清理：按 WARN 人工评估后 `DROP` 旧自动索引；
  4. 回滚：工具不自动反向改名，必要时手工 `RENAME COLUMN` 回旧列名并回退应用版本；`renameFrom` 长期保留在代码中符合幂等口径；
  5. OSCAR 门禁失败时：不启用自动 RENAME，走 F1 导出 `RENAME COLUMN` 脚本交 DBA 执行，验证通过后再启用。

---

## 4. L3 措辞修正清单

原 F2 计划/现行 README 中以下措辞不精确或与补齐后的设计矛盾，随本稿统一修正，回填 README 时不得沿用旧措辞：

1. 原计划"注释/默认值/约束：RENAME 只改名，全部随列保留……无需任何新逻辑" → 修正为：随列保留是数据库 RENAME 语义；差分侧必须依赖**改名投影后快照**按 6.4 比对，投影是必需设计而非"无新逻辑"（见 §2.1、§3.5）。
2. 原计划"旧列名走既有名称归一化（驼峰/大写均可）" → 修正为共享 `normalizeColumnRef` 精确规则：含小写才驼峰转大写下划线，否则 trim + 大写；`MD5SUM` 不得变 `MD5_SUM`；同步修正 README §5.3 原"统一做驼峰转大写下划线"的笼统表述（见 §2.4、§3.3）。
3. 原计划"自动命名的旧索引仍叫 `IDX_表_旧列名`" → 修正为按 6.5 完整自动命名规则（超 30 字符前 25 字符 + `_` + 4 位哈希）表述，WARN 推导必须走 `NamingUtils.generateIndexName`，不得字符串拼接（见 §2.6）。
4. 原计划"数据、注释、默认值、NOT NULL 约束、列上的索引都随列走" → 保留语义但明确标注"以真 OSCAR 实库验证为准"（H2 探针仅语法族预证），README 不写未经验证的 OSCAR 跟随细节为既成事实（见 §2.9）。
5. 版本/规则措辞：原 1.1 计划中"只增不删（F2 为显式例外）"改为分层表述——1.1.0 对规则 1 零例外；F2 属 1.2.0，是 1.2.0 对规则 1 的唯一显式例外；README §9 规则 1 的"（注释除外）"括注同步改为"（注释除外，见 6.4；改名例外见规则 11）"。
6. 示例措辞（L1 联动）：删除 `@AutoColumn` renameFrom 示例中的 `length = 128` 等属性，示例只保留 `renameFrom`（及可选 `comment`），并注明其他列属性对改名来的列不生效（见 §2.5、§3.2）。

---

## 5. 对照裁决书第三章逐项复核结论

| 裁决项 | 裁决要求（摘要） | 补全稿章节 | 结论 |
|---|---|---|---|
| 第 1 项 差分快照改名投影 | 差分入口一次性改名投影（旧列名→新列名，列注释键迁移），加列/索引/注释全部基于投影后快照；禁止同表 RENAME+ADD NEW；禁止改名来的列注释无条件重发导致二次启动不幂等；给出数据流与幂等证明 | §2.1、§2.3、§3.5、§3.8（规则 11/6.4/6.5）、§2.8 T1/T6/T7/T8/T20 | **满足**（含投影步骤、禁双动作证明、幂等证明） |
| 第 2 项 作用态分层 | 四态矩阵 + 新建忽略态；定义自洽校验所有状态生效；仅最终列集合调整/快照投影/索引引用联动限动库态；跳过态 renameFrom 视同不存在；定义校验先行、先于任何 DDL、不受 fail-fast 控制 | §2.2、§2.3、§2.5、§3.8（规则 8/11）、§2.8 T1～T5/T9～T13 | **满足** |
| 第 3 项 共享 RenameResolver | 读库后、校验前统一计算四态；DefinitionValidator 与 SchemaDiffer 共用同一判定结果，禁止两处各自判定 | §1.1、§1.2、§2.3、§2.8 T21 | **满足** |
| 第 4 项 renameFrom 归一化 | 复用 `@AutoIndex.columns` 规则（含小写才驼峰转大写下划线，否则 trim+大写；MD5SUM 不变 MD5_SUM）；抽共享归一化工具并规划回归用例 | §2.4、§3.3、§2.8 T19/T14 | **满足** |
| 第 5 项 属性不生效清单与示例澄清 | 类型/长度/精度/可空性/默认值/primaryKey 以库现状为准、注解属性不生效；ignore 优先；示例不带 length 等误导属性；§5.2/§6.3/§6.4 同步澄清 | §2.5、§3.2、§3.4、§3.5、§4 第 6 条、§2.8 T18/T13 | **满足** |
| 第 6 项 旧索引处理（Q5 维持） | 旧自动索引名字不变、列引用跟随；新列 auto 索引照常建 + WARN 人工评估 DROP；不做名称映射跳过（不给 6.5 开洞）；工具永不 DROP；显式命名索引同名跳过 | §2.6、§3.6、§2.8 T15、§2.9 | **满足** |
| 第 7 项 其余口径 + 契约回填清单 | Q4 新建忽略 + INFO；Q7 不加全局开关；Q8 表内顺序 建表→改名（旧列名字典序）→加列→建索引→注释、表间表名字典序；计数加"改名 n"；回填 §5.2/§6.3/§6.4/§6.5、§9 规则 1/4/8、新增规则 11 并统一编号交叉引用、§4.2/§7 计数、§10 两问 FAQ、CHANGELOG+升级指引（含滚动发布窗口）；L3 措辞修正 | §2.7、§3.1～§3.11、§4、§2.8 T22 | **满足**（"改名 n"按 n>0 条件输出，同时满足第 8 项属性空逐字节一致；非偏离） |
| 第 8 项 测试规划 | 四态矩阵+新表忽略 5 场景（含改名后数据可读）；幂等二次启动零动作；校验四项各一报错；同表混合动作顺序；旧索引 WARN/显式索引跳过；dry-run/导出 RENAME 可见且计数含改名；属性空全量回归与 1.0.0 逐字节一致 | §2.8 T1～T23 | **满足** |

**复核结论**：对照裁决书第三章第 1～8 项，本补全稿**逐项满足、无任何偏离**。依据第三章第 9 项，**F2 设计复核通过，具备"可开工"条件**，可进入 1.2.0 立项与编码（编码可与 1.1.0 收尾并行，前提为 1.0.0 基线 tag 已打且发布串行：1.2.0 不早于 1.1.0）。由于无偏离项，**无需要上报钟帷幄裁决的事项**。

**开工与发布前须守住的硬约束（裁决第五章、第七章）**：
1. 规则 1 封闭白名单：仅 `@AutoColumn(renameFrom)` 非空且动库态执行 `RENAME COLUMN` 一条例外；永不 DROP；显式声明才动库；每次扩例外必须同时通过"属性为空逐字节一致全量回归"与"真 OSCAR 实库验证"两关。
2. 真 OSCAR `RENAME COLUMN` 验证（含索引/注释/默认值/主键/NOT NULL 跟随与幂等）为 1.2.0 发布门禁；验证失败降级为 F1 导出 RENAME 脚本交 DBA 手工执行，不启用自动 RENAME，待验证通过后再启用。
3. 1.2.0 发布不早于 1.1.0；F2 编码不得触碰 1.1.0 并行实现中的源码与 README。
