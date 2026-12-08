# 验证记录

日期：2026-12-01。成品：CloudSpawnControl 0.1.6。目标核心：Shiroha 26.3-DEV-ver/26.3@54e3c14；API 26.3.local-SNAPSHOT；Windows / Java 25.0.4。

## 构建与数据测试

Gradle 9.4.1 的 check、policyTest、jar 成功。测试覆盖继承、类型通配符、世界覆盖、不可变快照、策略对象复用、嵌套作用域 finally 清理、四线程共 80000 轮发布/读取、间隔叠加、核心禁用优先和关闭状态。

成品审计：28 个 class，全部属于 com/cloudxmc；没有第三方实现类。plugin.yml 和 leaves-plugin.json 版本均为 0.1.6。编译依赖保存在 lib，不加入成品。没有为文档整理再次构建或增加版本。

## 双区域隔离服

独立测试目录 work/integration-final，端口 25692，新建世界，2 个实际 Folia 区域调度线程；未修改用户正式运行服。测试辅助插件源码位于 tests/integration，不打入发布 Jar。

测试参数：每区域 monster 自然生成上限 2，间隔 1；僵尸 AI 间隔 4、移除阈值 3；每 20 区域 tick 检查、每次最多移除 1，只为测试将最小年龄设为 0 并关闭持久化保护，命名保护保持开启。

| 检查 | 观察结果 |
| --- | --- |
| 实际区域隔离 | chunk 0 与 chunk 128 分属不同 region identity，分别在区域线程 #0、#1 执行 |
| 自然生成分类门槛 | A 区域自然计数 5 时 monsterAllowed=false；B 计数 1 时 true，没有共用数量池 |
| 超量移除 | 100 区域 tick 后，A 僵尸从 6 到 3；B 原有 2 仍为 2 |
| 命名保护 | 两区域命名哨兵均存活 |
| AI 降频 | 两个哨兵的自定义 Goal 在测试窗口均运行 24 次；间隔配置为 4 |
| 注入检查 | hooks=7；三组启动检查标记全部命中 |
| 在线重载 | cap 改为 0、AI 改为 1、remove 改为 -1 后发布 revision=2，两个区域随后均 monsterAllowed=false |
| 错误配置 | limit: invalid 被拒绝，保持 revision=2 和此前行为 |
| 在线关闭覆盖 | enabled:false 发布 revision=3，两个区域 monsterAllowed=true，返回核心判定 |
| 关闭 | 17:13:03 正常 stop，插件停用、全部世界保存，进程退出码 0 |

关键日志见 [integration-evidence.txt](integration-evidence.txt)。此测试使用真实区域实体和 SpawnState 分类过滤检查，没有测量真实玩家持续刷怪吞吐量。每候选 canSpawn 注入通过运行时匹配及源代码审查，不能由此推导生产服吞吐率。

## Bukkit/Paper 配置共存

在线重载前后比较以下文件 SHA256，四项均一致：bukkit.yml、spigot.yml、config/paper-global.yml、config/paper-world-defaults.yml。结果附在证据文件末尾。

自然生成上限为额外区域门槛，原核心分类、每玩家数量、距离、环境等条件继续检查；插件不能突破核心上限。间隔 -1 继承，否则取核心与插件较慢的一项；任一为 0 就停止该分类。本插件不写回核心参数或缓存。AI/remove 与其他插件的同类限制仍可能叠加，尤其需要核对 Kaiiju。

## 未覆盖范围

- 没有真实玩家登录、多插件生产组合、连续自然刷怪吞吐或带宽基准；不承诺带宽节省百分比。
- 区域拆分/合并、大量跨区域传送、全部实体类型和第三方自定义 AI 未逐项压测。
- 命名保护经过运行验证，其余保护根据目标核心方法核验，未逐种运行测试。
- 缺少 Mixin 启动参数的禁用提示分支经过静态审查，未单独开服测试。
- 测试日志含核心 OSHI Windows 性能计数器错误/警告和默认平坦世界预设警告；不能声称整个服务端日志完全无错误。已保留与本插件相关的成功、失败重载和关闭证据。

升级 Shiroha/Folia、修改 Mixin 引导器或增加影响同一调用链的插件后，需要重新验证。

## 0.1.9 逐类型配置验证补充

发布版本 0.1.9。业务代码与实际开服验证的 0.1.8 相同；0.1.9 仅新增默认文件的世界 natural-limit 示例注释及版本元数据。

- check/policyTest/jar 成功；自然生成类型阈值、世界继承、显式 -1 覆盖通配符和 0 禁用通过测试。
- 独立 DefaultConfigurationCheck 使用目标 Bukkit EntityType.values/isAlive 枚举全部 92 种非玩家类型，对默认资源实际解析并验证三个参数均为 -1/1/-1、分类上限/间隔均继承、cleanup=false，同时验证旧配置兼容和错误 natural-limit 拒绝。
- 独立测试服 work/integration-species，127.0.0.1:25693，新世界，两个实际 Folia 区域线程。测试辅助 Invoker 通过正式 Mixin 机制调用当前 owner 的 SpawnState.canSpawn/afterSpawn；辅助代码未打入生产 Jar。
- 僵尸 natural-limit=2、骷髅=10、怪物分类不额外限制：A 区域自然僵尸 5 → zombieAllowed=false、skeletonAllowed=true；B 区域自然僵尸 1 → 两者 true。B 成功添加一只并执行 afterSpawn 后，zombieAllowed=false，而 skeletonAllowed 仍 true。
- 100 区域 tick 后两区域僵尸均为 3、命名哨兵存活、自定义 Goal tick=24、hooks=7；验证原 AI/remove 未被本次改动破坏。
- 在线将僵尸 natural-limit 改成 0 → revision=2，两区域仅僵尸被禁止；改回 -1 → revision=3，两区域僵尸与骷髅均允许。填 invalid → 拒绝重载，仍 revision=3、此前行为保留。
- 18:11:23 正常 stop，全部世界保存，进程退出码 0。关键日志见 integration-species-evidence.txt。
- 本次首次测试因未补全 extraClasspathUrls 参数而在核心引导期失败；对照旧 0.1.6 也相同。两项启动参数均设置后成功，安装说明已修正。原有 OSHI/世界预设警告仍存在，不属于插件业务断言失败。

此测试覆盖普通 NaturalSpawner 路径，不能当作所有特殊生成器、自然刷怪吞吐量或生产服带宽收益证明。其余未覆盖范围沿用上文。原四份核心配置未被插件写入的哈希证据来自 0.1.6，未把旧测试误标为新版本重复验证。

## 0.1.10 自然生成数值模板与开关

- check/policyTest/jar 成功。
- DefaultConfigurationCheck 成功：目标 API 的 92 种非玩家类型全部列出，默认 natural-limit 均为非负数、独立开关 false、有效快照仍为原有行为；验证分类与类型开关启用、世界策略关闭默认上限、字段继承、旧配置兼容、错误开关/负数/启用但缺数值拒绝。
- 前后逐项比较，93 处 remove（含通配回退）的值完全一致，cleanup 段内容逐字节一致。新的自然生成和 AI 数字字段没有负数。
- 分类预填值来自匹配核心默认 bukkit.yml：70/10/15/5/20/5/5；creature 间隔 400，其余分类 1。逐类型取所属分类参考数，MISC 取 0，默认不开启额外限制。它们不代表原版存在逐种生物的固定区域上限。
- 与 0.1.9 成品比较所有 class：仅 PluginConfiguration.class 变化；Mixin、区域统计、AI、清理、调度及生命周期业务类保持一致。本次没有重新开服，也没有把 0.1.8 隔离服结果当作 0.1.10 新运行证据；新配置解析与策略语义由独立检查覆盖。
- 发布配置可直接查看；已有服务端配置不会被 Jar 更新覆盖。替换 Jar 需要正常重启，之后使用 cloudspawn reload 重载。
