# Twilight World Variations / 暮色森林世界变种

基于废案和高版本内容的暮色森林的世界生成附属模组，提供可配置的世界变种：**SKYLANDS 浮空岛世界**、**LIMITED_MAP 预设“超级维度大陆”**，以及其他功能。

- 当前版本：**0.2.1-1.7.10**（仅 Minecraft 1.7.10；高版本 1.20.1 / 1.21.1 的 LIMITED_MAP 见[路线图](#路线图与当前状态)，尚未开始）


## v0.2.1-1.7.10 更新内容

- 修复 `mobGriefing=true` 时娜迦仍然不破坏方块：`NagaSkillHandler.nagaMayDestroyBlocks` 改为以主世界 `GameRules` 的 `mobGriefing`（`/gamerule` 命令读写、HUD 显示的值）为权威，不再被暮色维度独立规则副本残留的 `false` 覆盖；主世界 `false` 时仍禁止所有破坏形式，`naga.griefing=false` 时仍始终不破坏。同时移除 `breakBlocksInNagaBox`/`crumbleBelowTarget` 中重复读取暮色维度本地 `mobGriefing` 的检查。
- 新增配置 **`naga.anywhereDamage`（默认 `true`）**：控制“玩家是否能从任何位置正常伤害娜迦”。启用时玩家近战（含命中娜迦身体节段）与玩家箭矢/投掷物可正常伤害娜迦——模组只在攻击当次 tick 临时把娜迦的家园判定位置指向攻击者，使暮色森林固定家园范围（X/Z ±46、Y ±7）不再拒绝伤害，并在该 tick 结束立即恢复原 `Home` 坐标与半径，不修改娜迦 AI 目标筛选（目标仍用原庭院家园范围）；关闭时完全保留暮色森林原版家园范围伤害限制，不做任何临时覆盖。配置项不持久化改写娜迦实体数据。
- **娜迦伤害统一为普通物理攻击 + 难度攻击力表**：所有娜迦来源伤害改为 `DamageSource.causeMobDamage(naga)` 普通 `mob` 物理伤害，正常经过护甲/抗性/附魔/盾牌结算；移除愤怒冲撞的自定义无视护甲/难度/格挡伤害源。攻击力：头部（普通近战、普通冲撞、愤怒冲撞命中/破盾）简单 **4** / 普通 **6** / 困难 **9**；身躯节段碰撞简单 **2** / 普通 **3** / 困难 **4**。凝视不直接造成伤害。
- **全部娜迦配置项合并到单一 `naga { ... }` 配置块**：统一键名为 `charge`、`gaze`、`regeneration`、`angryCharge`、`griefing`、`anywhereDamage`（路径 `naga.<键>`）。旧的分项配置块 `nagaCharge`/`nagaGaze`/`nagaRegeneration`/`nagaAngryCharge`/`nagaGriefing`/`nagaAnywhereDamage` 与已废弃的 `nagaShieldStun` 在启动时自动迁移并移除，保留原值；无需手动编辑。
- 新增测试辅助 `/twv nagastun tfruleoff` / `tfruleon`（仅设置暮色维度本地 `mobGriefing` 以验证权威规则来源）；`/twv nagastun status` 增加 `nagaGriefingConfig=` 与已有的 `mobGriefingTF=`/`mobGriefingOW=` 一同显示。

## v0.2-1.7.10 更新内容

- **娜迦愤怒冲撞改为确定性血量阈值**：生命值低于 75% 时冲撞必定变为愤怒冲撞，绝不使用普通冲撞（不再按血量/难度概率触发）；正好 75% 及以上只使用普通冲撞。`naga.angryCharge=false` 时低于 75% 不发动冲撞（不退回普通冲撞）；普通冲撞进行中血量跌破 75% 会立即升级为愤怒冲撞（配置禁用则中止冲锋）。
- **新增 `naga.griefing` 配置（默认 `true`）**：启用时娜迦破坏方块遵循 `mobGriefing`——`mobGriefing=false` 时不以任何形式破坏方块（冲撞破块、凝视拆方块、树叶破坏等全部禁用），`true` 时恢复正常；以主世界 `GameRules` 的 `mobGriefing`（`/gamerule` 命令读写的值）为准，不再受暮色维度独立规则副本残留值的影响（0.2-1.7.10 及更早版本只读暮色维度本地规则或要求两边都为 true，会导致主世界 true 时仍不破坏方块）。关闭该配置项时无论 `mobGriefing` 如何娜迦都不破坏方块。
- **娜迦庭院不再生成洞穴（全变体 + 旧存档修复）**：新增 `NagaCourtyardCaveCleaner`，在 `NORMAL`、`SKYLANDS`、`LIMITED_MAP` 的庭院区块加载时（含已生成旧存档）把地下残余洞穴空气回填为石头并保存；`LIMITED_MAP` 新生成区块继续通过无操作 `NoopCaves`/`NoopRavines` 从源头抑制洞穴与峡谷。
- **修复 LIMITED_MAP 娜迦庭院误显示的绿色保护结界**：新增 `PresetStructureProtection`，按实际预设布局的 feature 与真实结构包围盒发送正确的保护/清除数据包；娜迦庭院（无前置成就）不再出现绿色结界，已解锁结构也不显示，真正未解锁的其它 Boss 结构仍正常保护。
- **新增 LIMITED_MAP “超级维度大陆”外围**：`limitedMap.outerRingEnabled`（默认 `false`）与 `limitedMap.outerRingThickness`（默认 `256`，范围 `16–8192`）。启用后把原无限海洋改为环绕大陆的可调粗海洋环，环外为无限的普通暮色森林世界且所有带 Boss 的群系与结构都被过滤（无 Boss）；关闭时保持原版大陆+海洋生成。
- **新增审计与测试辅助命令**：`/twv outerring`（外围环分区、群系、结构统计）、`/twv courtyard`（庭院范围、保护谓词与洞穴清理统计，支持所有世界变体）、`/twv nagastun setupautolow` / `setupautohigh`（74% 与 75% 血量冲撞类型验证）等。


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
- **可选外围（`limitedMap.outerRingEnabled`，默认 `false`）**：打开后把“无边无际的海洋”改为环绕大陆的粗海洋环（`limitedMap.outerRingThickness` 可调，默认 256 格），环外是无限的原版暮色森林世界；环外不生成任何带 Boss 的群系或结构（详见下文“超级维度大陆外围”）。关闭时保持原来的无限海洋与有限世界边界行为。
- **世界树**：位于大陆中心，包含巨型主干、入土板根、主枝与次生枝、叶冠、垂叶帘与发光果实/发光原木斑点；树底入口、树内螺旋楼梯主枝顶面的木板走道；树下可配置花草。
- **世界树内容**：原木可斧剥皮掉树皮，树皮可造纸。
- **极光环**：环绕世界树的 7 条渐变极光带。
- **传送落点**：从其他维度进入暮色森林时落在中央大陆的自然地面。
- **魔法地图图标**：修复 LIMITED_MAP 下 TF 魔法地图图标不显示的问题（非 `(0,0)` 中心的地图会被服务端 tick 重居中到大陆中心一次，随后图标随探索出现）；并给群系查询加了精确坐标缓存以减轻地图展开卡顿。

### “超级维度大陆”外围（仅 1.7.10）

- 配置开关：`limitedMap.outerRingEnabled`（默认 `false`）与 `limitedMap.outerRingThickness`（默认 `256` 格，范围 16–8192）。
- 仅在 `worldVariation=LIMITED_MAP` 时生效；关闭时完全保持旧版行为（大陆海岸线外全部是海，受 `limitedMap.sizeChunks` 有限世界边界约束）。
- 打开后：
  - 大陆实际噪声海岸线（640 + `edgeForestWidth` ± `coastRoughness` 格）向外延伸 `outerRingThickness` 格为**海洋粗环**：环内每个方块列仍是海面 Y=30 的海洋，不 populate 任何 TF 结构或装饰；
  - 环外的区块重新变为**无限世界**：继续使用原版暮色森林的群系 GenLayer、地形、洞穴、装饰与结构生成，不再被 `sizeChunks` 限制；
  - 环外的**群系**先经 Boss 过滤：带 Boss 的群系（`highlands`、`highlandsCenter`、`thornlands`、`glacier`、`tfSnow`、`fireSwamp`、`tfSwamp`、`darkForest`、`darkForestCenter`）统一替换为普通暮色森林 `twilightForest`；其余普通群系（暮色森林/茂密暮色森林、蘑菇森林、深邃蘑菇、萤火森林、魔法森林、暮光湖、空地、橡木稀树草原、溪流等）照常生成；
  - 环外的**结构**只保留无 Boss 白名单：小型/中型/大型空心山丘（Hollow Hill）、树篱迷宫（Hedge Maze）、任务岛（Quest Island）、任务树林（Quest Grove）、蘑菇塔（Mushroom Tower）；所有带 Boss 的结构（娜迦庭院、巫妖塔、冰塔/极光宫殿、九头蛇巢穴、牛头人迷宫、黑暗塔、骑士要塞、雪怪巢穴、巨魔洞穴、终焉城堡等）在结构查询阶段被过滤为 `nothing`，不会在环外生成；
  - 实现不修改 TwilightForest 类：`PresetBiomeManager` 为外围维护一份未修改的 `TFWorldChunkManager` 群系层，按方块坐标把大陆/海洋环/外围的群系数组、降雨、装饰可用性、结构查询与特征白名单混合路由；`PresetOceanTransformer` 跳过外围方块列；`VariationChunkProvider.populate` 对环外区块交还原版 `delegate.populate` 并继续使用过滤后的结构/群系。
- 仅影响新生成区块；已生成区块不会重写。`/twv outerring` 可审计分区、海洋环与环外群系/结构白名单。

### 最终 Boss 占位（仅 1.7.10）

- 配置开关：`finalBoss.enabled`（默认 `false`）。
- 打开后，在终焉高原城堡的紫色力场亭（TF 原生 `ComponentTFFinalCastleBossGazebo`，主堡屋顶的“Final Boss Here”告示牌所在房间）的告示牌正上方放置一个 **Final Boss Spawner**：
  - 方块为 `TFBlocks.bossSpawner`、元数据 `9`（显示为 `tile.TFBossSpawner:9`）；附带 `TileEntityFinalBossSpawner`（继承暮色森林 `TileEntityTFBossSpawner`，注册名 `twv_final_boss_spawner`）。
  - 每 tick 检测存活玩家靠近（距生成器 9 格内、不高于其下方 4 格）；非 Peaceful 难度时在生成器方块中心生成一只命名 `Final Boss`、1024 点生命值的狗头人（`EntityFinalBoss extends EntityTFKobold`，始终显示名称牌、持久不消失），随后生成器方块自行移除；Peaceful 难度不生成并保留生成器。
  - 每世界放置一次（`WorldSavedData` 标记）；打开开关后玩家在暮色维度靠近/加载到该区域时由服务端 tick 处理器约每 32 tick 检查并自动放置；`/twv boss gen` 可对 LIMITED_MAP 或 SKYLANDS 强制生成城堡区域并放置，`/twv boss simulate` 可用临时假玩家验证靠近生成。
  - 适用于存在终焉城堡的任意世界变体（LIMITED_MAP / SKYLANDS / NORMAL）；渲染沿用 TF 的 `ModelTFKobold` / `RenderTFKobold`。

### 娜迦技能（仅 1.7.10，模仿高版本）

1.7.10 原版娜迦只具备形式上的停顿与寻路加速，没有高版本完整的冲撞/凝视/再生/愤怒冲撞。本模组在服务端接管 `EntityTFNaga` 的更新（参考高版本 TeamTwilight 的 `Naga`、`NagaMovementPattern`、`NagaSmashGoal`），实现以下四个独立技能，每项在 `main.cfg` 中都有单独开关（默认均开启）：

- **方块破坏策略（最新）**：由配置项 `naga.griefing`（默认 `true`）控制：启用时娜迦遵循 `mobGriefing` 规则——`mobGriefing=false` 时不以任何形式破坏方块（冲撞破块、凝视拆方块、树叶破坏、原版破块路径全部禁用），`mobGriefing=true` 时恢复正常（冲撞破坏路径上可破坏方块含黑曜石、凝视破坏玩家脚周围及正下方方块、碰撞破坏树叶）；关闭该配置项时娜迦无论 `mobGriefing` 如何都不以任何形式破坏方块。1.7.10 中 `/gamerule mobGriefing` 读写的为主世界 GameRules，而暮色维度可能保留独立的规则副本（可能残留与主世界相反的旧值）；本模组以主世界 `mobGriefing` 作为全局权威值：主世界为 `false` 时禁止娜迦以任何形式破坏方块，主世界为 `true` 且配置项启用时恢复正常破坏，不再被暮色维度残留的 `false` 阻挡。其余冲撞击退/盾牌格挡击晕/暴击粒子/凝视状态/再生/愤怒冲撞等行为不受影响。

- **伤害类型与攻击力**：所有来源为娜迦的伤害统一为**普通物理攻击**（`DamageSource.causeMobDamage(naga)`，`mob` 类型），按原版物理伤害结算，正常受护甲、抗性、附魔、盾牌格挡等影响；原先愤怒冲撞的自定义“无视护甲/难度缩放/绝对伤害/不可格挡”伤害源已移除。攻击力随难度：**头部（简单 4 / 普通 6 / 困难 9）**（普通近战、普通冲撞、愤怒冲撞、愤怒破盾命中均按头部）；**身躯节段碰撞（简单 2 / 普通 3 / 困难 4）**；凝视不直接造成伤害。
- **冲撞** `naga.charge`：绕圈后短暂停住，把面部快速转向玩家（30°/tick），随后沿锁定方向快速直线冲锋（0.85 格/tick），`mobGriefing=true` 时破坏路径上可破坏方块（含黑曜石；基岩/液体/空气等不可破坏物除外）；`mobGriefing=false` 时不以任何形式破坏方块（见下方方块破坏策略）。只有娜迦处于冲撞状态且是头部冲撞命中时才会触发盾牌击晕；普通近战和身体节段攻击不算冲撞。 **冲撞类型按血量决定**：生命值低于 75% 时只允许愤怒冲撞，绝不使用普通冲撞（`naga.angryCharge=false` 时低于 75% 不发动冲撞，不会退回普通冲撞）；75% 及以上只使用普通冲撞。
  - 玩家用 **Tinkers' Defense** 盾牌（Heater Shield / Round Shield，经 Battlegear2 / Backhand）成功格挡冲撞时：娜迦沿远离玩家方向被击退（7 tick 滑动，合计约 2.08 格）；受到 **4 点伤害**并**眩晕 3 秒（60 tick）**，眩晕期间无法移动/攻击/伤害玩家，头顶每 2 tick 出现一圈 **16 个 `crit` 暴击粒子**（共 31 圈）；玩家被朝远离娜迦方向**击退但不受伤害**；盾牌恰好消耗 **5 点耐久**（生存模式按格挡前 `InfiTool.Damage` 归一化为 +5，创造模式不扣）。
- **凝视** `naga.gaze`：短暂停顿结束时，如果玩家位于娜迦头顶上方（玩家 `boundingBox.minY` 高于娜迦 `boundingBox.maxY`），娜迦停在原地凝视，同时娜迦周围出现 `crit` 粒子；`mobGriefing=true` 时隔空破坏玩家脚周围及正下方的方块，`mobGriefing=false` 时不破坏任何方块（见下方方块破坏策略）；凝视结束后进入冲撞。
- **再生** `naga.regeneration`：30 秒（600 tick）内未受到伤害后，每 20 tick 恢复 1 点生命值，并随生命值上升按高版本公式缓慢增长身体节段（生成新节段）；关闭后不会自动回血或再生增长。
- **愤怒冲撞** `naga.angryCharge`：**生命值低于 75% 时，娜迦的冲撞必定变为愤怒冲撞，绝不使用普通冲撞**；生命值在 75% 及以上时只使用普通冲撞。严格按 `health / maxHealth < 0.75` 判断（正好 75% 仍是普通冲撞），不再使用掷骰/概率公式。若 `naga.angryCharge=false`，生命值低于 75% 时娜迦不会发动冲撞（不会退回普通冲撞）；`naga.charge=false` 时所有冲撞都不发动。普通冲撞进行中若血量跌破 75%，立即转为愤怒冲撞（愤怒冲撞被配置关闭时则中止冲撞）；停顿或凝视结束时也按当时实际血量决定冲撞类型。`愤怒期间娜迦保持红色受伤高亮（近似高版本头部红温，作用于整个娜迦模型含头部）并在头顶每 2 tick 散发 `angryVillager` 愤怒粒子。愤怒冲撞**无法被盾牌格挡**；若玩家举盾格挡，玩家仍受到**头部普通物理伤害（简单 4 / 普通 6 / 困难 9）**，盾牌被破盾（额外损失 10 点 Tinkers 原始耐久、破盾音效与粒子，并在屏幕下方物品栏上方显示红色文字提示与秒数倒计时（不发送聊天栏消息）），并且 **10 秒（200 tick）内无法使用盾牌**（期间服务端持续清除其格挡状态，任何伤害都无法用该盾牌格挡）；未举盾时被愤怒冲撞命中同样受到头部普通物理伤害（简单 4 / 普通 6 / 困难 9）并被击退。
- 兼容性：不修改 TwilightForest 类文件；通过 Forge `LivingUpdateEvent` 接管娜迦服务端更新，死亡、和平模式交还原版处理（保留掉落、trophy、死亡动画与和平重生生成器），身体节段通过反射调用原版 `setSegmentsPerHealth` / `ensureBodySegments` / `moveSegments` 更新。未安装 Tinkers' Defense / Battlegear2 / Backhand 时反射自动失效，模组仍正常加载，只是盾牌相关反馈不可用。

### 娜迦庭院：保护结界、禁止娜迦破坏与无洞穴

- **保护结界的原因**：暮色森林 `TFTickHandler.updateStructureProtection` 在每 100 tick/玩家进入周边时用静态 `TFFeature.getFeatureForRegion(...)` 判断“附近的未解锁 Boss 结构”，该方法走原版特征网格，不经过 LIMITED_MAP 的 `PresetBiomeManager`。在预设大陆里这样算出的 feature 与实际摆放的“娜迦庭院”不一致（常误判为需要成就解锁的结构），于是 TF 向客户端发送 `STRUCTURE_PROTECTION` 包显示绿色保护框/结界。但真正的方块破坏判定（`TFEventListener.breakBlock` → `isAreaProtected`）走 `PresetBiomeManager.getFeatureAt`：实际的娜迦庭院 `requiredAchievement=null`（不需要解锁）故不会阻止玩家挖掘，于是表现为“看起来有保护结界，但实际上可以破坏方块”。这只影响 LIMITED_MAP 预设布局。
- **修复**：新增 `world/PresetStructureProtection`（注册在 FML `PlayerTickEvent`，优先级 `LOWEST`，在 TF 自带 tick 处理器之后运行）。每 100 tick（与 TF 同节拍）及保护状态变化时，它通过 `ChunkProviderTwilightForest.getFullSBBNear` 获取玩家附近实际结构的 SBB，再通过 `PresetBiomeManager.getActualFeatureNear` 找到预设布局中实际放置的 feature：若该 feature `hasProtectionAura` 且玩家尚未获得其前置成就，则发送与其真实 SBB 对应的保护包；否则发送清除包（`TFGenericPacketHandler.makeStructureProtectionClearPacket`）。娜迦庭院（无前置成就）在庭院内不会再收到绿色结界；已经解锁的结构也不显示；尚未解锁的其它预设 Boss 结构仍按真实 SBB 正常保护。
- **娜迦按 mobGriefing 破坏方块**：`NagaSkillHandler.nagaMayDestroyBlocks(world)` 以主世界 `MinecraftServer.worldServers[0].getGameRules()` 的 `mobGriefing`（即 `/gamerule` 命令读写、HUD 显示的值）为权威：`true` 且 `naga.griefing=true` 时恢复正常破坏（冲撞破块、凝视拆方块、树叶破坏等）；主世界为 `false` 时 `breakBlocksInNagaBox`、`crumbleBelowTarget`、`destroyBlockForNaga` 全部直接返回，不以任何形式破坏方块；`naga.griefing=false` 时无论规则如何都不破坏。只有在没有服务端主世界可读时才回退到当前维度自身的 GameRules。此前的“要求暮色维度与主世界都为 true”判定会让暮色维度残留的 `false` 在主世界已设为 `true` 时仍然阻止破坏，已修正为只认主世界（`/gamerule`）的值。
- **不在娜迦庭院生成洞穴（全变体 + 旧存档修复）**：
  - LIMITED_MAP 新生成区块：`VariationChunkProvider.provideChunk` 对与预设娜迦庭院相交的区块（中心区块换算中心方块坐标，按 `ComponentTFNagaCourtyardMain` 包围盒 ±44/49 格再加 8 格安全边距）临时把 TF `ChunkProviderTwilightForest` 的 `caveGenerator`/`ravineGenerator` 替换为无操作 `NoopCaves`/`NoopRavines`，finally 恢复；
  - NORMAL / SKYLANDS / 已生成旧存档：新增 `world/NagaCourtyardCaveCleaner`（监听 Forge `ChunkEvent.Load`，只处理暮色维度服务端）。任何变体的庭院区块加载时，按实际庭院范围（LIMITED_MAP 取预设布局的庭院；NORMAL/SKYLANDS 按原版 16 区块特征网格向周围 3×3 区域探测 `TFFeature.nagaCourtyard` 并只匹配与当前区块相交的庭院，避免相邻区域多个庭院误配）把地下残余空气回填为石头：从 y=80 向下扫描，遇到自然地形方块（石头/泥土/草/沙/砂砾/粘土/菌丝/砂岩）后其下方的空气全部回填，且范围内 y≤29 的空气无条件回填；开放庭院内部（地面以上）空气及建筑/树木不填。清理后 `generateSkylightMap()` 与 `setChunkModified()` 会保存修复结果。
  - 之前“娜迦庭院里仍有洞穴”的原因：前面版本只抑制 LIMITED_MAP 的新生成区块，而 test3 当前使用 `worldVariation=NORMAL`，且旧存档中已生成的庭院区块本来就带着洞穴；现在全变体与旧存档加载时都会回填清理。
- 审计命令：`/twv courtyard` 输出实际庭院中心/SBB、真实 feature、`requiredAchievement`、修正后的保护状态，并生成庭院 5×5 区块与旁边 5×5 对照区块统计 Y=1..22 地下空气（洞穴）数量。


---

## 安装与运行要求

| 项 | 要求 |
|---|---|
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 |
| Java | JDK 8（运行与构建） |
| 前置模组 | **GTNH 版 Twilight Forest**（`after:TwilightForest`；开发与编译基于 2.8.9，实机验证用 2.8.8/GTNH 版） |
| 许可证 | LGPL v2.1（见 [LICENSE](LICENSE)、[NOTICE.md](NOTICE.md)） |

把 [`dist/twilight_world_variations-0.2.1-1.7.10.jar`](dist/twilight_world_variations-0.2.1-1.7.10.jar) 放入 `mods/`，并确保已安装 GTNH Twilight Forest。首次进入世界后生成 `config/twilight_world_variations/main.cfg`；修改配置后**需要新建世界**。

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
| `limitedMap` | `outerRingEnabled` | `false` | 把 LIMITED_MAP 的无限海洋改为环绕大陆的粗海洋环，环外是无限世界且群系与结构均不生成带 Boss 的（仅在 LIMITED_MAP 生效） |
| `limitedMap` | `outerRingThickness` | `256` | 海洋粗环的厚度（格，范围 16–8192）；从实际噪声海岸线向外延伸，超出部分进入无限外围世界 |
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
| `naga` | `charge` | `true` | 冲撞：短暂停顿并转向玩家后快速直线冲锋；mobGriefing=true 时破坏路径上可破坏方块（含黑曜石），mobGriefing=false 时不以任何形式破坏方块；命中造成头部普通物理伤害（简单 4 / 普通 6 / 困难 9）；被 Tinkers' Defense 盾牌格挡时娜迦被击退、受 4 点伤害并眩晕 3 秒、头顶每 2 tick 一圈 16 个暴击（crit）粒子；玩家被击退但不受伤；盾牌恰好消耗 5 点耐久（仅冲撞命中被挡时击晕，普通近战不击晕） |
| `naga` | `gaze` | `true` | 凝视：玩家在娜迦上方较高处时，娜迦停在原地凝视并出现 crit 粒子；mobGriefing=true 时破坏玩家脚周围及正下方方块，mobGriefing=false 时不破坏任何方块 |
| `naga` | `regeneration` | `true` | 再生：30 秒未受伤后每 20 tick 回复 1 点生命值，并随生命值缓慢增长身体节段；关闭后不回血、不增长 |
| `naga` | `angryCharge` | `true` | 愤怒冲撞：血量**低于 75%** 时冲撞必定变为愤怒冲撞、**不使用普通冲撞**（正好 75% 及以上只用普通冲撞；不再按概率）；关闭时低于 75% 不发动冲撞（不退回普通冲撞）；红色高亮 + 头顶愤怒粒子；不可盾挡（举盾仍会被破盾并禁用 10 秒），命中造成头部普通物理伤害（简单 4 / 普通 6 / 困难 9，受护甲/抗性等正常结算） |
| `naga` | `griefing` | `true` | 启用时娜迦破坏方块遵循主世界 `mobGriefing`（`/gamerule` 命令读写的值）：`false` 时不以任何形式破坏方块，`true` 时冲撞破块/凝视拆方块/碰撞破叶恢复正常；关闭该项则无论 mobGriefing 如何娜迦都不破坏方块 |
| `naga` | `anywhereDamage` | `true` | 控制玩家是否能从任何位置正常伤害娜迦。`true`：玩家近战（含节段）与玩家箭矢/投掷物忽略暮色森林原版家园范围伤害拒绝（攻击当次 tick 临时覆盖、tick 末恢复原 Home，不改目标筛选）；`false`：保留原版家园范围限制（原版 Home X/Z ±46、Y ±7，超出则伤害被拒绝） |

## 命令（OP / 服务端控制台）

`/twv <子命令>`：

| 子命令 | 作用 |
|---|---|
| `info` | 显示版本、当前变体、活动生成器与关键参数 |
| `probe <chunkX> <chunkZ> [radius≤16]` | 强制生成并 populate 暮色维度区块邻域，输出中心区块统计、结构 SBB、`failures` |
| `coast` / `lake` / `water` / `oak` | LIMITED_MAP 岸线/水面/湖/暮色橡树审计 |
| `courtyard` | LIMITED_MAP 娜迦庭院审计：实际庭院中心/SBB/feature/前置成就/修正保护状态，以及庭院与对照区域各 5×5 区块的 Y=1..22 地下空气（洞穴）统计 |
| `outerring` | LIMITED_MAP 外围环审计：报告大陆海岸位置、环内海洋样本/顶部方块、环外无限世界样本/地形、289 个环外群系样本（Boss 群系数）、4225 个区块的结构查询结果（Boss 结构数、允许的无 Boss 结构统计） |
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
# 产物：dist/twilight_world_variations-0.2.1-1.7.10.jar
```

- 仓库内 `libs/` 自带编译所需的两份依赖 jar（见 [libs/README.md](libs/README.md)），离线构建可用（首次或清理缓存后 ForgeGradle 仍可能需要下载 Forge/FML 依赖，需要联网或本地 Gradle 缓存）。
- 实机试玩（需图形环境）：`./gradlew runClient --offline`。本仓库开发环境无图形客户端，自动化验收主要基于 `runServer` 与控制台命令日志。
- 发布产物是 reobf 后的 `dist/twilight_world_variations-0.2.1-1.7.10.jar`（`build/libs` 下的同名 jar 可能被后续任务覆盖为开发映射版本，请使用 `dist/` 中的发布包）。

## 路线图与当前状态

- 已完成（Minecraft 1.7.10，0.2.1-1.7.10）：NORMAL / SKYLANDS / LIMITED_MAP 三种世界变体；LIMITED_MAP 预设大陆、世界树与极光环、世界树方块/花草/楼梯走道、传送落点、魔法地图图标与性能优化；SKYLANDS 保留 TF 特征网格的浮岛世界（特殊格 + 附属结构、禁裂谷/溪流/湖泊群系、保留小水洼、树与结构裁剪修复、边缘树保护与悬浮树木/悬浮石块清理）；`finalBoss.enabled` 开关：终焉高原城堡紫色力场亭告示牌上方放置 Final Boss Spawner（`tile.TFBossSpawner:9`），玩家靠近时生成命名 `Final Boss`、1024 点生命值的狗头人（每世界一次）；`naga.charge`、`naga.gaze`、`naga.regeneration`、`naga.angryCharge` 四个独立技能开关（默认均开启）：冲撞（停顿转向→快速直线冲锋，`mobGriefing=true` 时可破坏路径方块含黑曜石；被 Tinkers' Defense 盾牌格挡时娜迦击退约 2.08 格、受 4 点伤害并眩晕 3 秒、头顶 16 个 crit 粒子环共 31 圈，玩家被击退但不受伤害，盾牌恰好消耗 5 点耐久；仅冲撞命中被挡时击晕）、凝视（玩家在头顶高处时隔空破坏其脚下与周围方块）、再生（30 秒未受伤后每 20 tick 回复 1 点生命值并缓慢增长身体节段）、愤怒冲撞（**生命值低于 75% 时冲撞必定为愤怒冲撞、不使用普通冲撞**；75% 及以上只用普通冲撞；红色高亮与愤怒粒子，不可盾挡，举盾仍受 4 点伤害且破盾并禁用盾牌 10 秒）；`naga.griefing`（默认 true）：启用时遵循 `mobGriefing`（暮色维度与主世界任一 false → 任何形式不破坏；均 true → 正常破坏），关闭时始终不破坏；`limitedMap.outerRingEnabled`/`outerRingThickness`：“超级维度大陆”外围可调粗海洋环，环外恢复无限暮色森林世界且过滤全部带 Boss 群系与结构；娜迦庭院：修正 LIMITED_MAP 下 TF 误报的绿色保护结界（按实际预设 feature 发送正确保护/清除包），并在 NORMAL / SKYLANDS / LIMITED_MAP 及旧存档的娜迦庭院范围内禁止/清理洞穴与峡谷。
- **计划后续（高版本，尚未开始）**：Forge 1.20.1 / Neoforge 1.21.1，仅包含 LIMITED_MAP（按[需求文档](需求文档.md)）。
- **未实现/待定（1.7.10 需求中遗留）**：蘑菇城堡内饰/居民、湖心探索、新版巫妖塔等。
- **已知限制**：材质需要人工重画；开发阶段没有图形客户端全程验收，部分观感/可走性（如楼梯朝向、极光渲染、浮岛树冠边缘）依赖实机确认；世界树只在新建世界时生成。

## 许可证与代码使用声明

- 第三方组件、参考项目与修改说明见 [NOTICE.md](NOTICE.md) 与 [libs/README.md](libs/README.md)，包括：
  - **GTNH Twilight Forest**（TeamTwilight / GTNewHorizons，LGPL-2.1）——运行前置与编译依赖；
  - **JvmDowngrader Java API**（William Gray，LGPL-2.1 / 商业双许可）——编译期依赖；
  - **BigTrees**（Vidar Johansen，MIT）——世界树分枝/叶团设计的思路参考；
  - **OreCruncher/BetterRain**（OreCruncher）——极光渲染思路参考；
  - **Minecraft Forge / FML** 许可证文件原样保留在仓库根目录。
