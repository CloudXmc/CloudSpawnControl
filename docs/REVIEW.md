# 开发审查记录

目标：本地 Shiroha 26.3 / ver/26.3 / 54e3c14，API 26.3.local-SNAPSHOT，Java 25，Leavesclip Mixin。插件版本 0.1.6。升级核心后必须重新核验注入位置和所有权；本结论不自动适用于其他版本。

## 修改前约束与最终处理

完整应用用户提供的八项 Folia 规则。下表把新功能必须满足的约束及原有调查项对应到最终调用链；分类不是已发生故障的声明。

| 分类 | 入口与相关完整调用链 | 当前上下文 / 真正所有者 | 跨边界内容 | 终止和清理 | 规则与处理 |
| --- | --- | --- | --- | --- | --- |
| must_fix（已落实） | reload → TaskScheduler.async → PluginConfiguration.reload → PolicyManager.publish → RuntimePolicy.publish → 各区域读取 | 命令在玩家区域或控制台上下文；IO 在异步；发布仅处理不可变数据 | 策略、消息快照；回复持有发送者引用但仅在实体或全局调度后使用 | 单次重载门闩；失败保留旧值；close 与 publish 同步，禁止关闭后发布；回复完成或退休即移除登记 | 1、2、3、6、7、8：官方调度、最少一 tick 回复、任务可取消 |
| must_fix（已落实） | NaturalSpawner.getFilteredSpawningCategories / spawnForChunk → 作用域快照 → 原始间隔读取 / SpawnState.canSpawn → 原始 afterSpawn | 已有区域刷怪 tick / 当前区域的 SpawnState | 只读不可变策略和原始区域计数；不修改核心配置缓存 | try/finally 恢复 ThreadLocal；没有跨 tick 实体引用 | 2、6、8：分类筛选和每候选检查均保留核心条件；间隔取较慢值，任一为零则停刷 |
| must_fix（已落实） | 区域实体 tick → Mob.serverAiStep / inactiveTick → EntityPolicies | 实体 tick / 当前实体所属区域 | 当前调用内读取实体；共享部分仅不可变策略和有界类型表 | 不创建实体定时器，不缓存实体引用；关闭后恢复原调用 | 2、6、8：按实体 tick 和 ID 分散 AI 更新；跳过 AI 时保留 noActionTime 推进 |
| must_fix（已落实） | RegionizedWorldData.forEachTickingEntity 前置注入 → RegionCleanup → 本地统计 → 候选集合 → 迭代结束后复核并 discard | 当前区域 tick / 当前区域实体集合 | Map、List 和实体候选仅在本次 owner 调用内使用，不跨区域传递 | 每次清理结束释放局部集合；区域计数器随核心区域对象生命周期结束 | 2、6、8：先统计后删除；复核所有权、保护条件和预算；不异步操作实体 |
| defer | 原核心配置重载与刷怪缓存重建行为 | 核心管理 / 共享配置缓存 | 本插件只读原缓存 | 不修改核心工程，不执行核心 reload | 超出插件配置重载范围；不借插件重载修复核心缓存 |
| uncertain | 生产服其他 Mixin、自定义 AI、全部实体种类、区域频繁拆并、真实双维度刷怪塔 | 取决于实际组合和负载 | 没有充分运行证据 | 发布范围见验证记录 | 不推断所有插件组合安全或带宽改善幅度 |

## 实际核心差异与边界

- 本核心引导环境停留在 Mixin PREINIT；配置必须显式使用 `@env(PREINIT)`。仅识别到插件并不证明注入成功，启用逻辑检查注入标记。
- JDK 25 用于编译并读取核心类，插件输出 Java 21 字节码，Mixin compatibilityLevel 使用 JAVA_21。没有更改核心 Java 25 运行要求。
- 用户明确要求 Mixin，因此注入层使用匹配的 NMS/Leaves 能力；命令使用该核心公开的 Paper 生命周期注册入口。这些是对“只使用标准 Bukkit”要求的兼容边界，不能称为通用 Bukkit 插件。
- MiniMessage、Mixin、MixinExtras 由匹配核心运行时提供，成品不嵌入第三方实现。缺失能力时执行中文禁用提示；缺少引导环境不能靠插件启动后下载补救。
- 没有监听 PlayerRespawnEvent、PlayerTeleportEvent、PlayerChangedWorldEvent、WorldLoadEvent、WorldUnloadEvent，不对其可用性作额外结论。没有传送调用和高频 getOwner 调用。
- 首次安装、更新、移除注入需要重启；配置在线重载不需要重启。禁止通过插件管理器热卸载/热装 Mixin。

## 修改后三轮审查

1. **功能与范围**：仅实现区域自然生成限制/间隔、AI 降频和超量移除及其配置、命令、消息。自然生成和 remove 的统计语义分别说明；默认继承核心、关闭清理。未改核心文件，未加入手动清怪、经济或占位符业务。Vault/PAPI 仅扩展接口和软依赖。
2. **Folia 与性能**：调度统一经过 TaskScheduler；legacy BukkitScheduler 只存在于非 Folia 分支。Folia 检测启动缓存一次。实体操作保留在原 owner tick，无异步实体遍历、同步跨区域等待或小于一 tick 的返回调度。AI 查询预合并快照，不逐 tick 创建策略对象；不改核心刷怪缓存。局部可变集合限定 owner 调用；共享状态使用 immutable、volatile、Atomic 和 ConcurrentHashMap。
3. **生命周期与资源**：任务登记后在完成、退休、失败或取消时清理；disable 取消任务并关闭管理器、清空策略和消息。Mixin 常驻到进程退出，只持有不可变参数，不持有 Plugin、World、Entity。没有持久化实体列表、区域 ID 缓存或额外执行器；正在执行的配置 IO 结束后不能重新发布。

静态审查和 folia-supported 标记不是运行证明。实际隔离服验证、证据和未覆盖范围见 [VALIDATION.md](VALIDATION.md)。

## 0.1.7–0.1.9 修改前记录（逐类型自然生成上限）

目标仍为 Shiroha 26.3@54e3c14。此次用户要求全部生物单独配置自然生成量、AI、remove，默认全部保持当前核心行为。

| 分类 | 入口与调用链 | 当前上下文 / 所有者 | 跨边界数据 | 生命周期 | 规则与计划 |
| --- | --- | --- | --- | --- | --- |
| must_fix（新增约束） | 配置 entities → 不可变 EntityRule/PolicySnapshot → SpawnState.canSpawn → 原核心检查 → afterSpawn | 文件解析为异步；生成判定与计数为同一 owner 区域 | 只跨线程发布不可变数值；实体不离开区域 | 类型计数仅附着当次 SpawnState，无静态区域/实体引用 | 2、6、8：惰性统计当前区域，成功生成后递增，防止一组生成越界 |
| must_fix（新增约束） | 默认资源 → PluginConfiguration.createDefaults/reload → 类型配置继承 → status | 初次生成在启动；在线读取异步；指令原上下文 | 纯 YAML 与快照 | 继续沿用已有重载/关闭流程 | 1、3、7、8：不增调度入口，不改已有用户文件；旧配置缺字段仍继承 |
| uncertain | 特殊生成器、CHUNK_GEN、袭击、巡逻、幻翼等绕过 NaturalSpawner.SpawnState 的生成路径 | 各自核心入口 | 当前不扩展这些路径 | 明确记录范围 | 不把普通自然刷怪上限宣传为所有生成入口的统一拦截 |

### 本次修改后三轮审查

1. 功能与范围：只增加 EntityRule.naturalLimit、配置读取/状态显示、SpawnState 类型检查和默认全部类型清单；保留两参数 EntityRule 构造器。旧配置缺字段时默认 -1，世界字段省略时继承；92 种默认值全部经目标 API 与 YAML 解析验证。没有扩展专用生成器、没有改核心工程或用户正式服。
2. Folia 与性能：新增 collect/canSpawn/afterSpawn 均在现有刷怪区域调用链内执行，无新调度、IO、异步 live 状态访问或等待。对齐核心的持久化、分类、生成原因和已加载区块过滤；使用立即读取接口，不加载区块。全部默认 -1 时不创建额外类型计数；配置正数类型上限时每个 SpawnState 最多增加一次 owner 内遍历，成本随区域实体数增长。
3. 生命周期与资源：新增计数 Map 仅持有有限注册类型和整数，附着于核心当次 SpawnState，不引用 Entity/World/Plugin，不使用静态缓存。区域拆并后随新的核心 SpawnState 重新统计；原有策略关闭、调度取消与重载门闩不变。没有跨区域共享可变集合；局部 IdentityHashMap 只由 owner 访问。

0.1.7 是编译未通过的中间版本（ChunkPos 已改为 record，随后按目标源码修正读取方法）；0.1.8 通过构建、数据检查和实际双区域测试。0.1.9 仅比 0.1.8 多一行 YAML 世界覆盖示例注释及版本元数据，业务 class 完全一致。

本次核验也发现此前安装说明漏写了本引导器需要的 -Dpaperclip.extraClasspathUrls=server.jar。只加 Mixin 开关时，新旧插件均在核心启动阶段找不到 CallbackInfo 类资源；补全参数后正常启动。README 已明确要求两项参数，未通过打包第三方类绕过核心环境问题。

## 0.1.10 修改前记录（自然生成参数显示具体数值）

目标核心仍为 Shiroha 26.3@54e3c14。用户要求自然生成参数不用负数，保留每种生物单独配置；remove 完全不变；默认保持核心原行为。

| 分类 | 入口与调用链 | 当前上下文 / 所有者 | 跨边界值 | 生命周期 | 处理与规则 |
| --- | --- | --- | --- | --- | --- |
| must_fix（新增约束） | YAML 数字和独立开关 → PluginConfiguration.readWorld → 原不可变策略 → 现有区域注入 | 解析在启动/异步重载；注入仍在原 owner | 仅数值快照，不新增实体引用 | 原配置发布/关闭路径 | 开关关闭折算原“不额外限制/继承”语义；兼容旧配置；1、2、3、6、7、8 |
| must_fix（说明约束） | 默认 YAML → 管理员编辑启用 | 文件，无 live owner | 预填数量与开关 | 不覆盖已有用户文件 | 明确 Bukkit 分类默认值与本插件每区域固定阈值的区别；不得声称存在原版逐类型区域上限 |
| defer | remove、清理预算/保护、Mixin、调度层 | 原 owner 路径 | 不改变 | 原生命周期 | 本次保持，不引入与需求无关改动 |

### 0.1.10 修改后三轮审查

1. 功能与范围：仅新增配置读取辅助方法 optionalNaturalValue，读取 limit-enabled、interval-enabled、natural-limit-enabled。新默认资源用非负具体数值和关闭开关表达原有行为；没有这些开关的旧配置仍接受原格式。93 处 remove 数值（92 类型加回退）与清理配置均通过前后比较确认不变。没有修改指令、权限、Mixin、调度、AI 或 remove 业务代码。
2. Folia 与性能：新逻辑仅在启动/异步读取 YAML 时执行，发布结果仍为既有不可变快照，不添加共享可变集合或 live 状态访问。新增开关折算为现有核心读取语义，区域调用链没有增加额外工作；默认不会建立类型计数。旧 Mixin/区域调度约束保持不变。
3. 生命周期与资源：沿用既有创建默认文件、异步读取、原子发布、失败保留旧值、关闭阻止重新发布的路径；无新任务/资源/缓存。新默认文件不覆盖已有用户配置，更新格式需要手动合并或使用发布的配置模板。

本次参考数核实自匹配核心隔离服 bukkit.yml（分类上限与生成间隔）和核心 EntityTypes 注册源码（每类型分类）。没有把原版分类参数错误地宣称为原版逐类型区域硬上限。具体类型预填数量仅用于可启用参考；默认开关 false 保留原有生成规则。
