# libs/ — 编译用第三方依赖

本目录包含两份仅在编译期使用的 jar（`build.gradle` 中的 `compile files(...)`）。它们**不会被打进** `dist/twilight_world_variations-0.1.0.jar`。

| 文件 | 来源 | 许可证 | 说明 |
|---|---|---|---|
| `TwilightForest-2.8.9-fml-runtime.jar` | GTNH Twilight Forest 2.8.9 的 dev jar（<https://github.com/GTNewHorizons/twilightforest>） | GNU LGPL v2.1 | **修改副本**：上游 GTNH 版 TF 2.8.9 jar 是 Multi-Release jar，其 `META-INF/versions/21` 下的 class 无法被 Forge 1.7.10 自带的 ASM 5.0.3（FML 7.99）解析，会导致 FML 忽略整个 jar。此副本仅删除了 `META-INF/versions/**` 并从 `MANIFEST.MF` 移除 `Multi-Release` 标志，使 Java 8 降级类（class 主版本 52）被使用；其余类未改动。 |
| `jvmdowngrader-java-api-1.3.5-downgraded-8.jar` | JvmDowngrader Java API 1.3.5 上游发布的 `downgraded-8` 工件（<https://github.com/wagyourtail/JvmDowngrader>） | GNU LGPL v2.1（或商业许可，双许可） | GTNH TF 2.8.9 的 Java 8 降级类依赖此 API 存根；jar 内自带 `LICENSE.md`、`license/LGPLv2.1.md`、`license/COMMERCIAL.md`。 |

部署到游戏时请不要把这两份编译依赖当作正式前置放入 `mods/`：运行环境使用整合包自带的 GTNH 暮色森林即可（本模组实际试玩验证时使用 Twilight Forest 2.8.8/GTNH 版与 Java 8）。

更多归属声明见仓库根目录 [NOTICE.md](../NOTICE.md) 与 [LICENSE](../LICENSE)。
