# Twilight World Variations / 暮色森林世界变种

基于废案和高版本内容的暮色森林的世界生成附属模组，提供可配置的世界变种：**SKYLANDS 浮空岛世界**、**LIMITED_MAP 预设“超级维度大陆”**，以及其他功能。

- 当前版本：**0.1.1-1.7.10**（仅 Minecraft 1.7.10；高版本 1.20.1 / 1.21.1 的 LIMITED_MAP 见[路线图](#路线图与当前状态)，尚未开始）

---

## 功能概览

通过 `config/twilight_world_variations/main.cfg` 的 `general.worldVariation` 选择：

| 值 | 说明 |
|---|---|
| `NORMAL`（默认） | 不接管暮色森林世界生成，保持原版 |
| `SKYLANDS` | 真正的浮空岛世界：保留原版暮色森林群系层与 **16×16 区块特征网格**，每个特征格按概率保留为一座不规则浮岛或整格消失成虚空 |
| `LIMITED_MAP` | “超级维度大陆”：80×80 区块预设大陆（5×5 主题包随机布局，每类 Boss 结构一处）、外围海洋与可配置海岸、中心世界树与极光环 |

### SKYLANDS

- **特殊格 100% 生成，并各带一个附属结构**：
  - 九头蛇巢穴 → 牛头人迷宫
  - 黑暗高塔 → 骑士要塞
  - 极光宫殿 → 雪怪洞窟
  - 终焉高原城堡 → 巨魔洞穴（含云上小屋）
- **浮岛形态**：保留格以原版特征中心为岛心，不规则圆轮廓；岛内保留地表并向下收分底部用石头封底；岛外与消失格整列清空为空气（虚空）。
- **结构保护**：所有 TF 主要结构的外接盒（SBB）都获得更大的平滑结构岛，SBB 内列深切到底（保留地下结构部件）；主结构与特殊格的附属结构都真实生成。
- **环境清理**：关闭裂谷/峡谷生成；完全禁用溪流群系与湖泊群系；populate 阶段的小水洼保留其水/岩浆/冰与池边；足迹不在岛内的巨型空心暮色橡树不生成；暮色大橡树/苍穹树与替代树冠（巨型树冠蘑菇）仅在完整占地（以树干为中心 ±9 格）全部位于岛内时才生成；岛轮廓之外只保留小水洼的自然方块，所有树木装饰（原木、树叶、藤蔓、花草、蘑菇等）一律清除；populate 后按初始记录的岛底高度重新裁剪并恢复封底，不再把地表废墟/石笋误当地形而留下悬空石块，同时清理新填充区块及邻块内所有没有实体/不透明支撑的悬浮木质与树叶连通组。
- **魔法地图**：保留格显示原版图标、特殊格额外显示附属结构图标、消失格无图标。

### LIMITED_MAP

- **80×80 区块预设内容**：5×5 个 16×16 区块格，四角主题包 + 中部结构随机布局，每类 Boss 结构恰好一处，可扩展到最小 129 区块的海洋世界；外围是无边无际的海洋与可调噪声海岸。
- **世界树**：位于大陆中心，包含巨型主干、入土板根、主枝与次生枝、叶冠、垂叶帘与发光果实/发光原木斑点；树底入口、树内螺旋楼梯主枝顶面的木板走道；树下可配置花草。
- **世界树内容**：原木可斧剥皮掉树皮，树皮可造纸。
- **极光环**：环绕世界树的 7 条渐变极光带。
- **传送落点**：从其他维度进入暮色森林时落在中央大陆的自然地面。
- **魔法地图图标**：修复 LIMITED_MAP 下 TF 魔法地图图标不显示的问题（非 `(0,0)` 中心的地图会被服务端 tick 重居中到大陆中心一次，随后图标随探索出现）；并给群系查询加了精确坐标缓存以减轻地图展开卡顿。

### 最终 Boss 占位（仅 1.7.10）

- 配置开关：`finalBoss.enabled`（默认 `false`）。
- 打开后，在终焉高原城堡的紫色力场亭（TF 原生 `ComponentTFFinalCastleBossGazebo`，主堡屋顶的“Final Boss Here”告示牌所在房间）的告示牌正上方放置一个 **Final Boss Spawner**：
  - 方块为 `TFBlocks.bossSpawner`、元数据 `9`（显示为 `tile.TFBossSpawner:9`）；附带 `TileEntityFinalBossSpawner`（继承暮色森林 `TileEntityTFBossSpawner`，注册名 `twv_final_boss_spawner`）。
  - 每 tick 检测存活玩家靠近（距生成器 9 格内、不高于其下方 4 格）；非 Peaceful 难度时在生成器方块中心生成一只命名 `Final Boss`、1024 点生命值的狗头人（`EntityFinalBoss extends EntityTFKobold`，始终显示名称牌、持久不消失），随后生成器方块自行移除；Peaceful 难度不生成并保留生成器。
  - 每世界放置一次（`WorldSavedData` 标记）；打开开关后玩家在暮色维度靠近/加载到该区域时由服务端 tick 处理器约每 32 tick 检查并自动放置；`/twv boss gen` 可对 LIMITED_MAP 或 SKYLANDS 强制生成城堡区域并放置，`/twv boss simulate` 可用临时假玩家验证靠近生成。
  - 适用于存在终焉城堡的任意世界变体（LIMITED_MAP / SKYLANDS / NORMAL）；渲染沿用 TF 的 `ModelTFKobold` / `RenderTFKobold`。

### 娜迦技能（仅 1.7.10，模仿高版本）

1.7.10 原版娜迦只具备形式上的停顿与寻路加速，没有高版本完整的冲撞/凝视/再生/愤怒冲撞。本模组在服务端接管 `EntityTFNaga` 的更新（参考高版本 TeamTwilight 的 `Naga`、`NagaMovementPattern`、`NagaSmashGoal`），实现以下四个独立技能，每项在 `main.cfg` 中都有单独开关（默认均开启）：

- **冲撞** `nagaCharge.enabled`：绕圈后短暂停住，把面部快速转向玩家（30°/tick），随后沿锁定方向快速直线冲锋（0.85 格/tick），冲撞路径上**破坏任何可破坏方块**（包括黑曜石；基岩、液体、空气等不可破坏物质除外，遵循 `mobGriefing`）。只有娜迦处于冲撞状态且是头部冲撞命中时才会触发盾牌击晕；普通近战和身体节段攻击不算冲撞。
  - 玩家用 **Tinkers' Defense** 盾牌（Heater Shield / Round Shield，经 Battlegear2 / Backhand）成功格挡冲撞时：娜迦沿远离玩家方向被击退（7 tick 滑动，合计约 2.08 格）；受到 **4 点伤害**并**眩晕 3 秒（60 tick）**，眩晕期间无法移动/攻击/伤害玩家，头顶每 2 tick 出现一圈 **16 个 `crit` 暴击粒子**（共 31 圈）；玩家被朝远离娜迦方向**击退但不受伤害**；盾牌恰好消耗 **5 点耐久**（生存模式按格挡前 `InfiTool.Damage` 归一化为 +5，创造模式不扣）。
- **凝视** `nagaGaze.enabled`：短暂停顿结束时，如果玩家位于娜迦头顶上方（玩家 `boundingBox.minY` 高于娜迦 `boundingBox.maxY`），娜迦停在原地凝视，隔空随机破坏玩家脚周围以及**双脚正下方的方块**（高处平台会被拆掉使玩家坠落），同时娜迦周围出现 `crit` 粒子；凝视结束后进入冲撞。
- **再生** `nagaRegeneration.enabled`：30 秒（600 tick）内未受到伤害后，每 20 tick 恢复 1 点生命值，并随生命值上升按高版本公式缓慢增长身体节段（生成新节段）；关闭后不会自动回血或再生增长。
- **愤怒冲撞** `nagaAngryCharge.enabled`：生命值低于 75% 时，娜迦在停顿阶段按高版本公式掷骰决定本次冲撞是否变为愤怒冲撞：`chance = clamp((1 - health/maxHealth - 0.25) + difficultyId * 0.05, 0, 0.5)`，当 `random * 0.75 < chance` 时触发；75% 及以上概率为 0，血量越低（以及难度越高）概率越大，最高 50%。愤怒期间娜迦保持红色受伤高亮（近似高版本头部红温，作用于整个娜迦模型含头部）并在头顶每 2 tick 散发 `angryVillager` 愤怒粒子。愤怒冲撞**无法被盾牌格挡**；若玩家举盾格挡，玩家仍受到 **4 点伤害**，盾牌被破盾（额外损失 10 点 Tinkers 原始耐久、破盾音效与粒子，并在屏幕下方物品栏上方显示红色文字提示与秒数倒计时（不发送聊天栏消息）），并且 **10 秒（200 tick）内无法使用盾牌**（期间服务端持续清除其格挡状态，任何伤害都无法用该盾牌格挡）；未举盾时被愤怒冲撞命中同样受到 4 点伤害并被击退。
- 兼容性：不修改 TwilightForest 类文件；通过 Forge `LivingUpdateEvent` 接管娜迦服务端更新，死亡、和平模式交还原版处理（保留掉落、trophy、死亡动画与和平重生生成器），身体节段通过反射调用原版 `setSegmentsPerHealth` / `ensureBodySegments` / `moveSegments` 更新。未安装 Tinkers' Defense / Battlegear2 / Backhand 时反射自动失效，模组仍正常加载，只是盾牌相关反馈不可用。

---

## 安装与运行要求

| 项 | 要求 |
|---|---|
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 |
| Java | JDK 8（运行与构建） |
| 前置模组 | **GTNH 版 Twilight Forest**（`after:TwilightForest`；开发与编译基于 2.8.9，实机验证用 2.8.8/GTNH 版） |
| 许可证 | LGPL v2.1（见 [LICENSE](LICENSE)、[NOTICE.md](NOTICE.md)） |

把 [`dist/twilight_world_variations-0.1.1-1.7.10.jar`](dist/twilight_world_variations-0.1.1-1.7.10.jar) 放入 `mods/`，并确保已安装 GTNH Twilight Forest。首次进入世界后生成 `config/twilight_world_variations/main.cfg`；修改配置后**需要新建世界**。

## 配置（`config/twilight_world_variations/main.cfg`）

主要项：

| 类别 | 键 | 默认 | 说明 |
|---|---|---:|---|
| `general` | `worldVariation` | `NORMAL` | `NORMAL` / `SKYLANDS` / `LIMITED_MAP` |
| `general` | `debugLogging` | `false` | 输出详细生成/岛屿/海岸调试日志 |
| `worldTree` | `enabled` | `true` | 在 LIMITED_MAP 大陆中心生成世界树（NORMAL/SKYLANDS 无效） |
| `limitedMap` | `sizeChunks` | `129` | 有限地图总尺寸（区块，最小 129；大陆内容 80） |
| `limitedMap` | `edgeForestWidth` | `148` | 大陆外围普通暮色森林环宽度（格） |
| `limitedMap` | `coastRoughness` | `28` | 海岸线分形噪声幅度（格） |
| `skylands` | `cellSizeChunks` | `8` | 已废弃/忽略（保留兼容；当前使用 TF 原版 16×16 区块特征网格） |
| `skylands` | `radiusMin` / `radiusMax` | `76` / `104` | 保留格浮岛的水平半径范围（格） |
| `skylands` | `islandChance` | `85` | 每个 TF 特征格**保留为浮岛的概率 %**（其余格消失；特殊四格恒保留） |
| `skylands` | `islandDepth` | `12` | 岛心地表以下最多保留层数（边缘收分） |
| `aurora` | `ringRadius` | `24` | 最内层极光带基础半径（仅客户端渲染） |
| `aurora` | `visibleRange` | `320` | 极光最远可见距离 |
| `worldTreeFlora` | `enabled` | `true` | 世界树下花草总开关 |
| `worldTreeFlora` | `vanillaFlowerWeight` / `starBloomWeight` / `glowGrassWeight` / `moonLilyWeight` | `30` / `20` / `14` / `14` | 世界树下花草权重（0 禁用该种类） |
| `worldTreeFlora` | `plantsPerTree` | `450` | 每棵世界树地面花草目标数量（0–2000，半径 8–70 格自然地面） |
| `finalBoss` | `enabled` | `false` | 打开后在终焉高原城堡紫色力场亭的“Final Boss Here”告示牌上方放置 Final Boss Spawner（`tile.TFBossSpawner:9`）；玩家靠近时（非和平难度）生成命名 `Final Boss`、1024 点生命值的狗头人并移除生成器；每世界放置一次 |
| `nagaCharge` | `enabled` | `true` | 冲撞：短暂停顿并转向玩家后快速直线冲锋，破坏路径上任何可破坏方块（含黑曜石）；被 Tinkers' Defense 盾牌格挡时娜迦被击退、受 4 点伤害并眩晕 3 秒、头顶每 2 tick 一圈 16 个暴击（crit）粒子；玩家被击退但不受伤；盾牌恰好消耗 5 点耐久（仅冲撞命中被挡时击晕，普通近战不击晕） |
| `nagaGaze` | `enabled` | `true` | 凝视：玩家在娜迦上方较高处时，娜迦停在原地隔空破坏玩家脚周围及正下方的方块，使玩家坠落 |
| `nagaRegeneration` | `enabled` | `true` | 再生：30 秒未受伤后每 20 tick 回复 1 点生命值，并随生命值缓慢增长身体节段；关闭后不回血、不增长 |
| `nagaAngryCharge` | `enabled` | `true` | 愤怒冲撞：血量低于 75% 时按概率（血量越低/难度越高越大，最高 50%）将冲撞变为愤怒冲撞；红色高亮 + 头顶愤怒粒子；不可盾挡，举盾仍受 4 点伤害且盾牌被破盾并禁用 10 秒 |

## 命令（OP / 服务端控制台）

`/twv <子命令>`：

| 子命令 | 作用 |
|---|---|
| `info` | 显示版本、当前变体、活动生成器与关键参数 |
| `probe <chunkX> <chunkZ> [radius≤16]` | 强制生成并 populate 暮色维度区块邻域，输出中心区块统计、结构 SBB、`failures` |
| `coast` / `lake` / `water` / `oak` | LIMITED_MAP 岸线/水面/湖/暮色橡树审计 |
| `arrive` / `clearing` / `entrance` | LIMITED_MAP 落点、世界树保护区、入口/楼梯/枝顶走道审计 |
| `skylands [搜索格半径≤24] [验证特殊格数≤8]` | SKYLANDS 特征格保留统计、特殊格/附属结构映射、保留/消失样本、结构 SBB 验证 |
| `strip <x> <y> <z>` / `recipe` | 剥皮诊断 / 无序配方统计 |
| `mapaudit` | 魔法地图特征/图标审计（LIMITED_MAP） |
| `nagastun <setup\|setupcharge\|setupmelee\|setupbreak\|setupangry\|setupgaze\|setupregen\|setupnature\|chance\|status\|cleanup>` | 娜迦技能服务端集成测试辅助：`setup` 强制普通冲撞命中举盾测试玩家，`setupmelee` 普通近战被挡不击晕，`setupbreak` 冲撞穿过 3×3 含黑曜石墙验证破块，`setupangry` 愤怒冲撞举盾破盾测试，`setupgaze` 高处平台凝视拆脚下方块，`setupregen` 再生回血与节段增长，`setupnature` 从默认状态观察自然 AI 循环（绕圈→停顿转向→凝视/冲撞），`chance` 打印不同血量比例下的愤怒冲撞概率，`status` 输出状态机/血量/耐久/击退/粒子计数，`cleanup` 清理测试实体 |
| `boss [gen\|simulate]` | Final Boss Spawner 审计：`[twv boss] enabled=… gazeboFound=… signFound=… sign=(…) spawnerPos=(…) spawnerBlock=tile.TFBossSpawner:9 tileEntity=TileEntityFinalBossSpawner tileEntityOk=… placedNow=… alreadyPlaced=… reason=…`；`gen` 强制生成城堡力场亭区域并放置；`simulate` 用临时假玩家靠近生成器并 tick 一次验证生成 |
| `boss pregen` / `boss ticktest` | `pregen` 仅生成/填充终焉城堡力场亭区块（不放置，LIMITED_MAP 或 SKYLANDS）；`ticktest` 用临时假玩家向 FML 总线发送 ServerTickEvent 验证自动放置路径 |
| `skyfloat <chunkX> <chunkZ> <radius>` | SKYLANDS 边缘树/木质审计：扫描半径内 `Material.wood` 的 26 邻接连通组，报告木质方块总数、岛外木块数、悬空木/叶组 |
| `floatall <chunkX> <chunkZ> <radius>` | SKYLANDS 悬浮方块审计：扫描半径内全部非空气方块，报告不触边的小连通组（≤250 块）数量、方块类型与位置 |

## 构建（开发环境）

```bash
# 需要 JDK 8；Gradle wrapper 5.6.4 + ForgeGradle 1.2
./gradlew clean build release --offline --console=plain
# 产物：dist/twilight_world_variations-0.1.1-1.7.10.jar
```

- 仓库内 `libs/` 自带编译所需的两份依赖 jar（见 [libs/README.md](libs/README.md)），离线构建可用（首次或清理缓存后 ForgeGradle 仍可能需要下载 Forge/FML 依赖，需要联网或本地 Gradle 缓存）。
- 实机试玩（需图形环境）：`./gradlew runClient --offline`。本仓库开发环境无图形客户端，自动化验收主要基于 `runServer` 与控制台命令日志。
- 发布产物是 reobf 后的 `dist/twilight_world_variations-0.1.1-1.7.10.jar`（`build/libs` 下的同名 jar 可能被后续任务覆盖为开发映射版本，请使用 `dist/` 中的发布包）。

## 路线图与当前状态

- 已完成（Minecraft 1.7.10，0.1.1-1.7.10）：NORMAL / SKYLANDS / LIMITED_MAP 三种世界变体；LIMITED_MAP 预设大陆、世界树与极光环、世界树方块/花草/楼梯走道、传送落点、魔法地图图标与性能优化；SKYLANDS 保留 TF 特征网格的浮岛世界（特殊格 + 附属结构、禁裂谷/溪流/湖泊群系、保留小水洼、树与结构裁剪修复、边缘树保护与悬浮树木/悬浮石块清理）；`finalBoss.enabled` 开关：终焉高原城堡紫色力场亭告示牌上方放置 Final Boss Spawner（`tile.TFBossSpawner:9`），玩家靠近时生成命名 `Final Boss`、1024 点生命值的狗头人（每世界一次）；`nagaCharge.enabled`、`nagaGaze.enabled`、`nagaRegeneration.enabled`、`nagaAngryCharge.enabled` 四个独立开关（默认均开启）：冲撞（停顿转向→快速直线冲锋，可破坏任何可破坏方块，含黑曜石；被 Tinkers' Defense 盾牌格挡时娜迦击退约 2.08 格、受 4 点伤害并眩晕 3 秒、头顶 16 个 crit 粒子环共 31 圈，玩家被击退但不受伤害，盾牌恰好消耗 5 点耐久；仅冲撞命中被挡时击晕）、凝视（玩家在头顶高处时隔空破坏其脚下与周围方块）、再生（30 秒未受伤后每 20 tick 回复 1 点生命值并缓慢增长身体节段）、愤怒冲撞（血量低于 75% 后按血量与难度概率触发，红色高亮与愤怒粒子，不可盾挡，举盾仍受 4 点伤害且破盾并禁用盾牌 10 秒）。
- **计划后续（高版本，尚未开始）**：Forge 1.20.1 / Neoforge 1.21.1，仅包含 LIMITED_MAP（按[需求文档](需求文档.md)）。
- **未实现/待定（1.7.10 需求中遗留）**：大陆外围“粗环”可调开关（当前为海洋+海岸）、蘑菇城堡内饰/居民、湖心探索、新版巫妖塔等。
- **已知限制**：材质需要人工重画；开发阶段没有图形客户端全程验收，部分观感/可走性（如楼梯朝向、极光渲染、浮岛树冠边缘）依赖实机确认；世界树只在新建世界时生成。

## 许可证与代码使用声明

- 第三方组件、参考项目与修改说明见 [NOTICE.md](NOTICE.md) 与 [libs/README.md](libs/README.md)，包括：
  - **GTNH Twilight Forest**（TeamTwilight / GTNewHorizons，LGPL-2.1）——运行前置与编译依赖；
  - **JvmDowngrader Java API**（William Gray，LGPL-2.1 / 商业双许可）——编译期依赖；
  - **BigTrees**（Vidar Johansen，MIT）——世界树分枝/叶团设计的思路参考；
  - **OreCruncher/BetterRain**（OreCruncher）——极光渲染思路参考；
  - **Minecraft Forge / FML** 许可证文件原样保留在仓库根目录。
