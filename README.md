<p align="center">
  <img src=".github/assets/cloudxmc.png" width="112" alt="CloudXmc">
</p>

<h1 align="center">CloudSpawnControl</h1>

<p align="center"><strong>面向特定 Shiroha 构建的区域刷怪、AI 间隔与数量控制。</strong></p>

<p align="center">
  <img src=".github/assets/cloudxmc-project.svg" alt="服务端插件">
  <img src=".github/assets/cloudxmc-status.svg" alt="源码迁移">
</p>

<p align="center">
  <a href="https://github.com/CloudXmc">组织首页</a> ·
  <a href="docs/organization/MIGRATION.md">来源与整理记录</a> ·
  <a href="docs/organization/CONTRIBUTING.zh-CN.md">参与贡献</a>
</p>

---

为本地已核验的 Shiroha 26.3（54e3c14）编写的 Leaves Mixin 插件，Java 25。
编译工具链和服务端运行环境为 Java 25；插件自身字节码采用引导服务支持的 Java 21 等级。
作者 xWtree；组织 https://github.com/CloudXmc 。

三项功能全部以当前实际 Folia 区域为单位：

- 每种生物的自然生成数量上限，以及分类总上限和尝试间隔。默认配置逐项列出目标核心 92 种非玩家 LivingEntity 类型，每种均可独立设置 natural-limit、ai-interval、remove。
- 按生物注册类型配置 AI 更新间隔；使用 Mob.serverAiStep 和继承的 inactiveTick 目标选择路径。没有 Mob AI 的实体不执行 AI 降频；玩家不受影响。
- 按生物类型设置区域数量移除阈值，分批移除超过阈值的合格实体。默认关闭。

默认均保留核心行为。配置按世界提供不同策略，但每个世界的每个区域独立统计，不把世界当作同一个数量池。区域拆分或合并后使用当前区域实体集合重新统计，不保存易失效的区域 ID。

## 安装

1. 正常停服，将发布 Jar 放进 plugins。
2. 在 Java 启动参数中、-jar 之前加入 `-Dleavesclip.enable.mixin=true -Dpaperclip.extraClasspathUrls=server.jar`。第二项须与实际核心启动 Jar 文件名/路径一致；此核验版本的引导器需要它读取 Mixin 回调类资源。已有参数不重复添加。
3. 启动生成配置，编辑 plugins/CloudSpawnControl/config.yml。
4. 使用 /cloudspawn reload 在线发布后续配置。首次安装、更新或移除 Mixin Jar 需要重启。

这是面向已核验核心的插件，不是通用 Bukkit 插件。Mixin 及命令注册依赖核心公开的 Leaves/Paper 入口；升级核心后需要重新核验注入目标。folia-supported: true 仅表示允许加载。

## 配置示例

修改已有 defaults 节点下的对应项目，不要重复添加同名顶级节点：

```yaml
# 启用覆盖；布尔值。
enabled: true
defaults:
  spawning:
    monster:
      # 启用额外分类上限；布尔值。
      limit-enabled: true
      # 每个实际区域的额外自然生成上限，0..1000000，0 停止此分类。
      limit: 40
      # 启用额外生成间隔；布尔值。
      interval-enabled: true
      # 尝试间隔，单位区域 tick；0 停止，1..72000，越大越慢。
      interval: 2
  entities:
    "minecraft:zombie":
      # 单独启用僵尸的自然生成区域上限；布尔值。
      natural-limit-enabled: true
      # 每个实际区域的僵尸自然生成上限；0 禁止，1..1000000。
      natural-limit: 30
      # AI 更新间隔，1..1200；1 保持原速。
      ai-interval: 3
      # 每区域僵尸移除阈值；-1 关闭，0 清理全部合格者，最高 1000000。
      remove: 100
cleanup:
  # 启用超量移除；默认 false，只有此处 true 才执行 remove。
  enabled: true
```

完整取值范围、保护选项和世界覆盖规则见附带 config.yml 中文注释。

附带默认文件的自然生成参数全部使用具体数字，独立启用开关默认 false，AI 间隔保持 1；remove 仍为 -1、cleanup.enabled 仍为 false。自然生成开关关闭时保留当前核心（包括 Bukkit/Paper 配置）的行为，预填数字不参与限制。上面的示例展示如何开启限制，不是默认启用状态。

具体参考值来自匹配核心默认 bukkit.yml：分类 monster=70、creature=10、ambient=15、water_creature=5、water_ambient=20、underground_water_creature=5、axolotls=5；生成间隔 creature=400 tick，其他分类=1 tick。Bukkit 原分类上限还会由核心按参与生成的区块/玩家计算，本插件的 limit 则是固定每区域额外阈值，两者不能视作完全相同。

原版没有每种生物独立的 Folia 区域固定上限。因此具体类型 natural-limit 预填所属分类参考值（例如牛 10、鳕鱼 20、僵尸 70），MISC 类型预填 0；这些是待启用的参考数量，不能称作原版逐类型上限。默认开关全部关闭以避免改变原有产量。修改该类型数量并设 natural-limit-enabled: true 后才启用；没有普通自然生成路径的类型不会因此获得生成能力。
类型 natural-limit 与分类 limit 是两个独立门槛，均按当前实际区域计算。满额的僵尸不会因自己的类型上限阻止骷髅生成，但分类总上限仍可同时阻止二者。类型计数沿用目标核心的持久化、生成原因和已加载区块规则；只在正数类型上限需要时，每个 SpawnState 额外统计一次，成功生成后立即递增。全部类型的自然生成限制开关关闭时不进行这次类型统计。natural-limit 为 0 可直接拒绝该类型候选。

natural-limit 只作用于普通 NaturalSpawner 的刷怪流程，不拦截袭击、巡逻、幻翼等专用生成器，也不拦截新地形初始 CHUNK_GEN 生成；这些类型仍可配置 AI/remove。不自然生成的生物不会因为设置上限而获得生成能力。

旧 config.yml 不会被升级覆盖；旧配置没有新增开关时仍按原数值语义处理，省略 natural-limit 时默认不增加限制。新格式开关设为 true 时必须填写同节对应数字；false 时忽略该数字并保持核心行为，也可在世界策略中显式关闭默认策略的额外限制。世界未填写字段继承默认策略。全量默认文件已明确填写具体类型，因此修改 "*" 不会盖过这些显式值。

自然生成 cap 是额外门槛：不会突破核心 Bukkit/Paper 的刷怪上限、每玩家上限、环境和玩家距离等条件。提高插件 cap 并不保证提高产量；如果核心原有条件更严格，仍受原条件限制。计数沿用区域 SpawnState，与原核心的 count-all-mobs-for-spawning 等设置一致，不强制计入命名、持久化或插件生成生物。现有实体、刷怪笼、繁殖和插件生成不由此 cap 直接清理。

自然生成间隔采用核心与插件两者中较慢的一项；任一项为 0 则停止该分类生成，插件不会重新打开核心已禁用的自然生成。interval-enabled 为 false 时完整保留核心间隔。插件不写回 Bukkit/Paper 的缓存或配置文件。

remove 则统计当前区域所有已纳入本地实体集合的同类型活体生物，不限生成原因。受保护者仍占总数，但不会被删，因此区域可能仍高于阈值。默认保护命名、驯服、持久化、Boss、乘客/载具；玩家和拴绳实体始终保护。按预算渐进清理，不是严格瞬时硬上限。直接移除不产生正常击杀的物品和经验；区域合并后可能触发清理。

AI 降频只降低 AI 调用，不跳过整个实体 tick，因此不会宣称物理、网络同步或刷怪塔产出完全不变。寻路、战斗、村民工作、繁殖等可能变慢。完全重写基类流程的第三方核心或插件自定义实体需要额外核验。

建议不要同时对同种生物启用 Kaiiju 的删除/更新限制；两套阈值会叠加，造成难以判断的行为。本插件不会自动修改 Kaiiju 设置。

## 指令

- /cloudspawn reload：异步校验并读取配置，成功后发布不可变快照；失败保留旧配置。
- /cloudspawn status [世界名]：查看默认或该世界策略。显示的是每区域的策略参数，不是在线实体数量统计。hooks 预期为 7；部分类型尚未加载时可能暂未标记。
- /cloudspawn help：显示用法。

权限 cloudspawn.admin，默认 OP；控制台可用。执行器和 Tab 补全分离。消息集中在 messages.yml，使用 MiniMessage。

参数覆盖由本插件自己的配置控制，/cloudspawn reload 不会顺便重载 bukkit.yml、Paper 配置或其他插件。关闭本插件后恢复原缓存读取，不把覆盖写入核心配置。

## 构建与依赖

在 Windows 上使用 Java 25 和 PowerShell：

```powershell
.\build.ps1 -ServerRoot '你的匹配服务端绝对路径' -JavaHome '你的 Java 25 安装目录'
```

脚本集中收集编译依赖到 lib/，每次构建自动增加补丁版本，并执行校验。Gradle 可能首次下载自身运行环境。成品只含业务代码、注入代码和配置，不包含 Bukkit/Paper/Mixin/MiniMessage 等第三方实现。

核心已经通过运行时引导提供 MiniMessage、Mixin 和 MixinExtras，不重复下载/嵌入；缺少核心能力时给中文错误并停用。Vault、PlaceholderAPI 只预留 IntegrationHook 扩展契约与软依赖，没有经济或占位符功能。

验证范围与限制见 docs/REVIEW.md 和 docs/VALIDATION.md。静态检查与本地隔离服测试不能代表生产服所有插件组合或真实负载。
