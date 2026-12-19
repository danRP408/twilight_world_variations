# Twilight World Variations（暮色森林世界变种）

Minecraft **1.7.10 / Forge 10.13.4.1614** 的世界生成附加模组，为 [GTNH Twilight Forest](https://github.com/GTNewHorizons/twilightforest)（暮色森林）提供可配置的世界变种：**SKYLANDS 浮空岛世界**、**LIMITED_MAP 预设“超级维度大陆”**，以及不改变世界生成的 NORMAL 模式。许可证：[LGPL-2.1](LICENSE)（见下方[许可证与代码使用声明](#许可证与代码使用声明)）。

- 仓库：<https://github.com/danRP408/twilight_world_variations>
- 需求文档：[需求文档.md](需求文档.md)
- 当前版本：**0.1.0**（仅 Minecraft 1.7.10；高版本 1.20.1 / 1.21.1 的 LIMITED_MAP 见[路线图](#路线图与当前状态)，尚未开始）

> 本项目是暮色森林的**非官方附加模组**，与 TeamTwilight / GTNewHorizons 无隶属关系。

---

## 功能概览

通过 `config/twilight_world_variations/main.cfg` 的 `general.worldVariation` 选择：

| 值 | 说明 |
|---|---|
| `NORMAL`（默认） | 不接管暮色森林世界生成，保持原版 |
| `SKYLANDS` | 真正的浮空岛世界：保留原版暮色森林群系层与 **16×16 区块特征网格**，每个特征格按概率保留为一座不规则浮岛或整格消失成虚空 |
| `LIMITED_MAP` | “超级维度大陆”：80×80 区块预设大陆（5×5 主题包随机布局，每类 Boss 结构一处）、外围海洋与可配置海岸、中心世界树与极光环 |

### SKYLANDS

- **按特征格生成浮岛**：`rx = floorDiv(chunkX + 8, 16)`、`rz = floorDiv(chunkZ + 8, 16)`；每格用世界种子确定性哈希决定保留（`skylands.islandChance`，默认 85%，即 15% 格消失为虚空）还是消失。群系分布、特征位置保持暮色森林原版（不重排）。
- **特殊格永不消失，并各带一个附属结构**：
  - 九头蛇巢穴（feature 12）→ 牛头人迷宫（13）
  - 黑暗高塔（14）→ 骑士要塞（15）
  - 极光宫殿 / `iceTower`（7）→ 雪怪洞窟（17）
  - 终焉高原城堡（19）→ 巨魔洞穴（18，含云上小屋组件）
- **浮岛形态**：保留格以原版特征中心为岛心，水平半径 `radiusMin..radiusMax`（默认 76–104 格），不规则圆轮廓；岛内保留地表并向下收分（`islandDepth`，默认 12，另有 2 层基础厚度），底部用石头封底；岛外与消失格整列清空为空气（虚空）。
- **结构保护**：所有 TF 主要结构的外接盒（SBB）都获得更大的平滑结构岛（半径 `(halfDiagonal+14)/0.80`），SBB 内列深切到底（保留地下结构部件）；主结构与特殊格的附属结构都真实生成。
- **环境清理（SKYLANDS 专属）**：关闭裂谷/峡谷生成；完全禁用溪流群系（id 46）与湖泊群系（id 40），都不再生成；populate 阶段的小水洼保留其水/岩浆/冰与池边；自然装饰树完整保留，岛缘悬出的树冠不截断；足迹不在岛内的巨型空心暮色橡树不生成；populate 之后对区块及其 ±1 已加载邻块重新裁剪，清除岛底以下写入的树根/树干并恢复封底。
- **魔法地图**：管理器仍为 `TFWorldChunkManager` 子类并覆写 `isInFeatureChunk / getFeatureAt / getFeatureID` → 保留格显示原版图标、特殊格额外显示附属结构图标、消失格无图标。

### LIMITED_MAP

- 80×80 区块预设内容（5×5 个 16×16 区块格，四角主题包 + 中部结构随机布局，每类 Boss 结构恰好一处），可由 `limitedMap.sizeChunks` 扩展到最小 129 区块的海洋世界；外围是“无边无际的海洋”与可调噪声海岸（`edgeForestWidth`、`coastRoughness`）。
- **世界树**（`worldTree.enabled` 默认开）：位于大陆中心，包含巨型主干、14 条入土板根、10 条主枝（各 2 条次生枝）、叶冠、40 条垂叶帘与发光果实/发光原木斑点；树底入口、树内 24 格方形环螺旋楼梯（每级正交相邻、逐级升 1）、通向第一主枝顶面的木板走道；树下可配置花草（原版花 + 星辉花 + 萤光草 + 月光长花）。
- **世界树内容**：`worldTreeLog / worldTreeGlowLog / strippedWorldTreeLog / worldTreePlanks / worldTreeLeaves / worldTreeFruit / worldTreeHangingLeaves / worldTreeStairs / starBloom / glowGrass / moonLily / worldTreeBark`；原木可斧剥皮掉树皮，树皮可造纸。
- **极光环**：暮色维度 LIMITED_MAP 中环绕世界树的 7 条渐变极光带（`aurora.ringRadius`、`aurora.visibleRange`，仅客户端渲染）。
- **传送落点**：从其他维度进入暮色森林时落在中央大陆的自然地面。
- **魔法地图图标**：修复 LIMITED_MAP 下 TF 魔法地图图标不显示的问题（非 `(0,0)` 中心的地图会被服务端 tick 重居中到大陆中心一次，随后图标随探索出现）；并给群系查询加了精确坐标缓存以减轻地图展开卡顿。

---

## 安装与运行要求

| 项 | 要求 |
|---|---|
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 |
| Java | JDK 8（运行与构建） |
| 前置模组 | **GTNH 版 Twilight Forest**（`after:TwilightForest`；开发与编译基于 2.8.9，实机验证用 2.8.8/GTNH 版） |
| 许可证 | LGPL v2.1（见 [LICENSE](LICENSE)、[NOTICE.md](NOTICE.md)） |

把 [`dist/twilight_world_variations-0.1.0.jar`](dist/twilight_world_variations-0.1.0.jar) 放入 `mods/`，并确保已安装 GTNH Twilight Forest。首次进入世界后生成 `config/twilight_world_variations/main.cfg`；修改配置后**需要新建世界**（世界变种在暮色维度加载时决定，旧世界不会改变）。

## 配置（`config/twilight_world_variations/main.cfg`）

所有配置项都有默认值，每次加载会补全缺失的键并写回带 `Default` 的注释。主要项：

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

## 构建（开发环境）

```bash
# 需要 JDK 8；Gradle wrapper 5.6.4 + ForgeGradle 1.2
./gradlew clean build release --offline --console=plain
# 产物：dist/twilight_world_variations-0.1.0.jar
```

- 仓库内 `libs/` 自带编译所需的两份依赖 jar（见 [libs/README.md](libs/README.md)），离线构建可用（首次或清理缓存后 ForgeGradle 仍可能需要下载 Forge/FML 依赖，需要联网或本地 Gradle 缓存）。
- 实机试玩（需图形环境）：`./gradlew runClient --offline`。本仓库开发环境无图形客户端，自动化验收主要基于 `runServer` 与控制台命令日志。
- 发布产物是 reobf 后的 `dist/twilight_world_variations-0.1.0.jar`（`build/libs` 下的同名 jar 可能被后续任务覆盖为开发映射版本，请使用 `dist/` 中的发布包）。

## 目录结构

```text
src/main/java/danrp408/twilight_world_variations/
├─ TwilightWorldVariations.java        模组入口（配置、内容注册、事件、网络）
├─ config/  ModConfig, WorldVariation  配置与变体枚举
├─ content/ WorldTreeContent           世界树方块/物品/配方注册
├─ block/   世界树原木、去皮原木、木板、楼梯、树叶、果实、垂叶、花草
├─ client/  WorldTreeAuroraRenderer    极光客户端渲染
├─ command/ CommandTwilightVariations  /twv 命令
├─ network/ TwvNetwork, MessageTreeCentre  世界树中心同步
└─ world/
   ├─ VariationProviderSwitcher        世界加载时包装暮色维度区块生成器
   ├─ VariationChunkProvider           包装 TF ChunkProvider，应用变体/裁剪/populate
   ├─ PresetBiomeManager, PresetOceanTransformer, CoastNoise   LIMITED_MAP 预设群系/海洋/海岸
   ├─ GuardedCanopyTreeGenerator, LimitedMapArrival, LimitedMapMagicMapFix
   ├─ WorldTreeGenerator, WorldTreeClearing  世界树生成、保护圈清树
   ├─ SkylandsBiomeManager, SkylandsTransformer, SkylandsStructureSupport   SKYLANDS 浮岛世界
   └─ ChunkBlockStorage                原始区块方块写入工具
src/main/resources/  mcmod.info、en_US.lang、zh_CN.lang、方块/物品贴图（程序生成）
libs/                 构建用依赖 jar（见 libs/README.md）
dist/                 发布包 twilight_world_variations-0.1.0.jar
```

## 路线图与当前状态

- **已完成（Minecraft 1.7.10，0.1.0）**：NORMAL / SKYLANDS / LIMITED_MAP 三种世界变体；LIMITED_MAP 预设大陆、世界树与极光环、世界树方块/花草/楼梯走道、传送落点、魔法地图图标与性能优化；SKYLANDS 保留 TF 特征网格的浮岛世界（特殊格 + 附属结构、禁裂谷/溪流/湖泊群系、保留小水洼、树与结构裁剪修复）。
- **计划后续（高版本，尚未开始）**：Forge 1.20.1 / Neoforge 1.21.1，仅包含 LIMITED_MAP（按[需求文档](需求文档.md)）。
- **未实现/待定（1.7.10 需求中遗留）**：“最终 Boss”占位实体（1022+ 生命值狗头人）、大陆外围“粗环”可调开关（当前为海洋+海岸）、蘑菇城堡内饰/居民、湖心探索、新版巫妖塔等。
- **已知限制**：开发阶段没有图形客户端全程验收，部分观感/可走性（如楼梯朝向、极光渲染、浮岛树冠边缘）依赖实机确认；世界树只在新建世界时生成；旧存档已有区块不会按新变体重生成。完整历史验收记录（seed、命令输出）保存在内部开发文档中，未随本仓库公开。

## 许可证与代码使用声明

- 本模组源代码以 **GNU Lesser General Public License v2.1**（LGPL-2.1）发布，全文见 [LICENSE](LICENSE)；分发/修改请保留本声明与许可证。
- 第三方组件、参考项目与修改说明见 [NOTICE.md](NOTICE.md) 与 [libs/README.md](libs/README.md)，包括：
  - **GTNH Twilight Forest**（TeamTwilight / GTNewHorizons，LGPL-2.1）——运行前置与编译依赖；
  - **JvmDowngrader Java API**（William Gray，LGPL-2.1 / 商业双许可）——编译期依赖；
  - **BigTrees**（Vidar Johansen，MIT）——世界树分枝/叶团设计的思路参考；
  - **OreCruncher/BetterRain**（OreCruncher）——极光渲染思路参考；
  - **Minecraft Forge / FML** 许可证文件原样保留在仓库根目录。
- 本项目**不是**上述任何项目的官方发行版，也未修改它们的源码（`libs/` 中对 Twilight Forest 开发 jar 的 FML 兼容清理见 [libs/README.md](libs/README.md)）。
