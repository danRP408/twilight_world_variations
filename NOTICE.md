# NOTICE / 代码使用声明与第三方致谢

Twilight World Variations（`twilight_world_variations`）  
Copyright (c) 2026 danRP408  
本项目源代码以 **GNU Lesser General Public License v2.1** 发布，全文见 [LICENSE](LICENSE)。

本项目是 Minecraft 1.7.10 暮色森林（Twilight Forest）的**非官方附加模组**，与 TeamTwilight、GTNewHorizons、Vidar Johansen、OreCruncher 等项目没有隶属、背书或赞助关系。

## 运行/编译依赖

### GTNH Twilight Forest（暮色森林）

- 项目：<https://github.com/GTNewHorizons/twilightforest>（上游：<https://github.com/TeamTwilight/twilightforest>、<https://github.com/Benimatic/twilightforest>）
- 作者：Benimatic、TeamTwilight、GTNewHorizons 及贡献者
- 许可证：GNU LGPL v2.1（上游仓库 LICENSE）
- 使用方式：
  - 本模组以 GTNH Twilight Forest 为**运行前置**（`after:TwilightForest`），通过其公开 API 进行扩展；本仓库 `src/` 中不包含 Twilight Forest 的源文件。
  - 开发过程中参考了 Twilight Forest 2.8.8（实机版本，经 `javap` 检查字节码）与 GTNH 2.8.9 参考源码，以保持对其方块的渲染/群系与特征查询/结构生成（`TFFeature`、`TFWorldChunkManager`、`ChunkProviderTwilightForest`、`TFMagicMapData` 等）以及魔法地图数据流程的兼容；相关兼容逻辑为本项目自行编写。
  - `libs/TwilightForest-2.8.9-fml-runtime.jar` 是编译用依赖，亦是对 GTNH Twilight Forest 2.8.9 dev jar 的**修改副本**：删除了 `META-INF/versions/**` 多版本类并从 `MANIFEST.MF` 去掉 `Multi-Release` 标志，使 Forge 1.7.10 的 FML 7.99/ASM 5.0.3 能正常加载（详见 [libs/README.md](libs/README.md)）。该修改副本同样遵循 LGPL v2.1，仅用于编译与开发；部署到游戏时请使用整合包自带的 GTNH Twilight Forest，勿把此编译用副本当作正式前置。按 LGPL v2.1 要求，原项目源码可从上述仓库获取。

### JvmDowngrader Java API

- 文件：`libs/jvmdowngrader-java-api-1.3.5-downgraded-8.jar`（编译期依赖）
- 项目：<https://github.com/wagyourtail/JvmDowngrader>
- 作者：Copyright (C) 2024 William Gray `<jvmdowngrader@wagyourtail.xyz>`
- 许可证：GNU LGPL v2.1 或商业支持许可双许可（非商业用途按 LGPL v2.1 使用；原件内附 `LICENSE.md`、`license/LGPLv2.1.md`、`license/COMMERCIAL.md`）。
- 说明：该 jar 为上游发布的 `downgraded-8` 工件，本仓库未修改其内容；GTNH Twilight Forest 2.8.9 的 Java 8 降级类依赖此 API 存根，用于离线编译。

## 设计思路参考（未复制源代码）

### BigTrees

- 项目：<https://github.com/vidaj/BigTrees>
- 作者：Vidar Johansen（2015）
- 许可证：MIT License
- 使用方式：世界树（`WorldTreeGenerator`）的叶节点/分枝布局思路参考了 BigTrees 的 `KWorldGenBigTree`；所有生成代码均为本项目自行编写，未复制其源代码。MIT 许可声明如下：

```text
The MIT License (MIT)

Copyright (c) 2015 Vidar Johansen

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### OreCruncher / BetterRain

- 项目：<https://github.com/OreCruncher/BetterRain>
- 使用方式：`WorldTreeAuroraRenderer`（世界树极光环）的竖直渐变光幕渲染思路参考了 BetterRain 的 `AuroraRenderer`/`Node`；渲染代码为本项目自行编写，未复制其源代码。

## Minecraft Forge / FML

仓库根目录保留 Forge MDK 自带的许可证与致谢文件：`LICENSE-fml.txt`、`CREDITS-fml.txt`、`MinecraftForge-License.txt`、`MinecraftForge-Credits.txt` 及 Forge 变更日志，原样保留。

## 本模组自身内容

- 模组新增方块/物品贴图（`src/main/resources/assets/twilight_world_variations/textures/**`）由本仓库内的程序脚本设计与生成（`tools/make_worldtree_textures.py`，不随公开发行包提供但保留于开发目录）；语言文件中英双语由本项目编写。
- 若你在合规范围外二次分发本模组或其修改版本，请遵守 LGPL-2.1 并保留本 NOTICE 与 LICENSE。
