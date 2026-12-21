# Twilight World Variations / 暮色森林世界变种

基于废案与高版本内容的暮色森林世界生成附属模组。支持 **SKYLANDS 浮空岛**、**LIMITED_MAP 预设“超级维度大陆”** 以及若干可选功能。

- 当前版本：**0.3.0-1.7.10**（Minecraft 1.7.10；已开始高版本内容移植）

## 功能概览

通过 `config/twilight_world_variations/main.cfg` 的 `general.worldVariation` 选择世界变体：

| 值 | 说明 |
|---|---|
| `NORMAL`（默认） | 不接管暮色森林世界生成，保持原版 |
| `SKYLANDS` | 浮空岛世界：保留原版群系层与 16×16 区块特征网格，每个特征格按概率保留为不规则浮岛或消失为虚空 |
| `LIMITED_MAP` | 预设“超级维度大陆”：80×80 区块大陆（5×5 主题包随机布局，每类 Boss 结构一处）、海岸、中心世界树与极光环 |

### SKYLANDS

- 四个特殊特征格必定生成，并各自附带一个结构（九头蛇巢穴→牛头人迷宫、黑暗高塔→骑士要塞、极光宫殿→雪怪洞窟、终焉高原城堡→巨魔洞穴）。
- 保留格为带岛底封口的浮岛，岛外清空为虚空；主要结构获得完整结构岛，主结构与附属结构均真实生成。
- 禁用峡谷与湖泊群系；限制大树与树冠只在岛内完整生成，清理岛外树木及悬浮的木/叶/石块。

### LIMITED_MAP

- 80×80 区块预设内容：5×5 个 16×16 区块格，四角主题包 + 中部随机布局，每类 Boss 结构恰好一处；外围为海洋与可调噪声海岸。
- 世界树：矩形主干、板根、枝叶、垂叶帘与发光果实；支持树皮剥皮、木板走道、树下花草。
- 极光环：环绕世界树的 7 条渐变极光带（仅客户端渲染）。
- 从其他维度进入时落在中央大陆自然地面；修复魔法地图图标显示并优化群系查询性能。
- **可选外围**：`limitedMap.outerRingEnabled`（默认 `false`）打开后，大陆海岸线外生成 `limitedMap.outerRingThickness` 格宽的海洋粗环（默认 `256`），环外为无限暮色森林世界，群系与结构均过滤掉所有带 Boss 的内容。

### 最终 Boss 占位

- `finalBoss.enabled`（默认 `false`）：在终焉高原城堡紫色力场亭告示牌上方放置 Final Boss Spawner（`tile.TFBossSpawner:9`）；玩家靠近时在非和平难度生成名为 `Final Boss`、1024 点生命值的狗头人，每世界一次。

### 娜迦技能（模仿高版本）

默认开启，配置都在 `naga` 块中：

- **冲撞** `naga.charge`：停顿转向后快速直线冲锋；`mobGriefing=true` 时破坏路径上可破坏方块（含黑曜石）；被 Tinkers' Defense 盾牌格挡时娜迦被击退、受 4 点伤害并眩晕 3 秒，玩家只被击退。
- **凝视** `naga.gaze`：玩家位于娜迦上方较高处时，娜迦原地凝视并破坏玩家脚周围及正下方方块。
- **再生** `naga.regeneration`：30 秒未受伤后每 20 tick 回复 1 点生命值，并缓慢增长身体节段。
- **愤怒冲撞** `naga.angryCharge`：生命值**低于 75%** 时冲撞必定为愤怒冲撞（不使用普通冲撞），75% 及以上只使用普通冲撞；愤怒冲撞不可被盾牌格挡，举盾会被破盾并禁用盾牌 10 秒。关闭该技能时低于 75% 不发动冲撞。
- **伤害**：所有娜迦来源伤害均为普通物理攻击（`mob`），正常受护甲、抗性、附魔、盾牌格挡影响。攻击力：头部简单 4 / 普通 6 / 困难 9；身躯节段碰撞简单 2 / 普通 3 / 困难 4；凝视不直接造成伤害。
- **方块破坏** `naga.griefing`：启用时遵循主世界 `mobGriefing`（`/gamerule` 读写的值）——`false` 时任何形式都不破坏，`true` 时正常破坏；关闭该配置则始终不破坏。
- **任意位置伤害** `naga.anywhereDamage`：`true` 时玩家近战与箭矢/投掷物可从任意位置正常伤害娜迦（攻击当次 tick 临时绕过原版家园范围限制，之后恢复）；`false` 时保留原版家园范围限制。

### 娜迦庭院修复

- 修复 LIMITED_MAP 下娜迦庭院误显示绿色保护结界的问题（按实际预设结构发送保护/清除包，不影响其它未解锁 Boss 结构的正常保护）。
- 娜迦庭院（NORMAL / SKYLANDS / LIMITED_MAP 及旧存档）不生成洞穴与峡谷：新生成区块从源头抑制，已加载区块自动回填清理。

### 幽魂森林与月相罗盘（G2）

- 幽魂森林群系（NORMAL / SKYLANDS 随机群系）：秋色草叶、紫雾与边界渐变、暮色橡树/大型暮色橡树/无叶枯树冠、五月苹果、蜘蛛网，以及高版本墓地结构（陷阱箱使用墓地战利品表、TNT 陷阱、刷怪笼）。
- 月相罗盘：由墓地战利品表产出，Tooltip 显示当前月相。
- Rising Zombie：墓地刷怪笼生成，玩家注视后从地下升起并最终变为原版僵尸。

## 安装与运行要求

| 项 | 要求 |
|---|---|
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 |
| Java | JDK 8 |
| 前置 | GTNH 版 Twilight Forest（开发基于 2.8.9，实机验证 2.8.8/GTNH 版） |
| 许可证 | LGPL v2.1（见 [LICENSE](LICENSE)、[NOTICE.md](NOTICE.md)） |

把 [`dist/twilight_world_variations-0.3.0-1.7.10.jar`](dist/twilight_world_variations-0.3.0-1.7.10.jar) 放入 `mods/`。首次进入世界后生成 `config/twilight_world_variations/main.cfg`；修改配置后需要新建世界。

## 配置（`config/twilight_world_variations/main.cfg`）

| 类别 | 键 | 默认 | 说明 |
|---|---|---:|---|
| `general` | `worldVariation` | `NORMAL` | `NORMAL` / `SKYLANDS` / `LIMITED_MAP` |
| `general` | `debugLogging` | `false` | 输出详细生成调试日志 |
| `general` | `spawnInTwilightForest` | `false` | 新玩家出生及无床重生直接送入暮色森林 |
| `worldTree` | `enabled` | `true` | LIMITED_MAP 大陆中心世界树 |
| `limitedMap` | `sizeChunks` / `edgeForestWidth` / `coastRoughness` | `129` / `148` / `28` | 有限地图尺寸、外围森林宽度、海岸噪声幅度 |
| `limitedMap` | `outerRingEnabled` / `outerRingThickness` | `false` / `256` | 粗海洋环开关与厚度（16–8192） |
| `skylands` | `cellSizeChunks` | `8` | 已废弃/忽略（保留兼容） |
| `skylands` | `radiusMin` / `radiusMax` / `islandChance` / `islandDepth` | `76` / `104` / `85` / `12` | 浮岛半径范围、保留概率 %、岛底深度 |
| `aurora` | `ringRadius` / `visibleRange` | `24` / `320` | 极光环基础半径与可见距离 |
| `worldTreeFlora` | `enabled` | `true` | 世界树下花草总开关 |
| `worldTreeFlora` | `vanillaFlowerWeight` / `starBloomWeight` / `glowGrassWeight` / `moonLilyWeight` | `30` / `20` / `14` / `14` | 花草权重 |
| `worldTreeFlora` | `plantsPerTree` | `450` | 每棵世界树花草目标数量 |
| `finalBoss` | `enabled` | `false` | Final Boss Spawner 占位开关 |
| `naga` | `charge` / `gaze` / `regeneration` / `angryCharge` | `true` | 四个娜迦技能开关 |
| `naga` | `griefing` | `true` | 娜迦破坏方块是否遵循 `mobGriefing` |
| `naga` | `anywhereDamage` | `true` | 玩家是否可从任意位置正常伤害娜迦 |

旧版分散的娜迦配置类别会在启动时自动迁移到 `naga` 块并保留原值。

## 命令（OP / 服务端控制台）

`/twv <子命令>`：

| 子命令 | 作用 |
|---|---|
| `info` | 显示版本、当前变体与关键参数 |
| `probe <chunkX> <chunkZ> [radius]` | 生成并统计暮色维度区块邻域 |
| `coast` / `lake` / `water` / `oak` | LIMITED_MAP 岸线/水面/湖/暮色橡树审计 |
| `courtyard` | 娜迦庭院范围、保护状态与洞穴清理统计 |
| `outerring` | LIMITED_MAP 外围海洋环与环外群系/结构白名单审计 |
| `arrive` / `clearing` / `entrance` | LIMITED_MAP 落点、世界树保护区与走道审计 |
| `skylands` / `skyfloat` / `floatall` | SKYLANDS 特征格、边缘树木/悬浮方块审计 |
| `mapaudit` / `strip` / `recipe` | 魔法地图、剥皮与配方诊断 |
| `boss [gen\|simulate]` / `boss pregen` / `boss ticktest` | Final Boss Spawner 审计与测试 |
| `nagastun <模式>` | 娜迦技能服务端集成测试（`setup*`、`chance`、`status`、`cleanup` 等） |
| `spooky <radius> [searchChunks]` | 幽魂森林与墓地生成统计 |
| `rising` | Rising Zombie 服务端生成诊断 |

## 构建（开发环境）

```bash
# 需要 JDK 8；Gradle wrapper 5.6.4 + ForgeGradle 1.2
./gradlew clean build release --offline --console=plain
# 产物：dist/twilight_world_variations-0.3.0-1.7.10.jar
```

- 仓库 `libs/` 自带编译依赖（见 [libs/README.md](libs/README.md)），离线构建可用（首次/清理缓存仍可能需要联网下载 Forge/FML 依赖）。
- 开发期无图形客户端，验收主要基于 `runServer` 与控制台日志；实机客户端用 `./gradlew runClient --offline`。
- 发布请使用 `dist/` 中 reobf 后的 jar（`build/libs` 下可能被开发映射版本覆盖）。

## 路线图与当前状态

- 已完成：`NORMAL` / `SKYLANDS` / `LIMITED_MAP` 世界变体、世界树与极光环、魔法地图、Final Boss 占位、LIMITED_MAP 外围环、娜迦技能与庭院修复、幽魂森林与月相罗盘（G2）。
- 计划后续：Forge 1.20.1 / NeoForge 1.21.1（仅 LIMITED_MAP，尚未开始）。
- 待定：蘑菇城堡内饰/居民、湖心探索、新版巫妖塔等。
- 已知限制：材质需人工重画；世界树只在新建世界时生成；部分观感/可走性依赖实机确认。

## 许可证与第三方声明

第三方组件、参考项目与修改说明见 [NOTICE.md](NOTICE.md) 与 [libs/README.md](libs/README.md)：GTNH Twilight Forest（LGPL-2.1，运行前置与编译依赖）、JvmDowngrader Java API（LGPL-2.1/商业双许可，编译期依赖）、BigTrees（MIT，世界树思路参考）、OreCruncher/BetterRain（极光思路参考）。Minecraft Forge / FML 许可证文件原样保留在仓库根目录。
