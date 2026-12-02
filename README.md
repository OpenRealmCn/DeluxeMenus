# NMS188

Minecraft 1.8.8 插件工程模板：CodeMC NMS 仓库 + run-paper。

## 版本矩阵

| 项目 | 值 |
| --- | --- |
| Minecraft | 1.8.8 |
| NMS 包名 | `net.minecraft.server.v1_8_R3` |
| CraftBukkit 包名 | `org.bukkit.craftbukkit.v1_8_R3` |
| 构建/编译 JDK | 21（toolchain） |
| 产物字节码 | Java 8（`options.release = 8`，class file version 52） |
| 服务端运行 JDK | 8（`runServer` 单独指派，Paper 1.8.8 不能在 21 上启动） |
| Gradle | 9.9.2（wrapper） |
| run-paper | 3.1.0 |
| 插件版本 | 见 `gradle.properties` 的 `version` |

## 命令

```bash
./gradlew build             # 编译 + 单测 + 字节码版本校验，产出 build/libs/NMS188-<version>.jar
./gradlew test              # 只跑单元测试
./gradlew checkBytecodeVersion  # 单独校验 class file version 不超过 52
./gradlew runServer         # 下载 Paper 1.8.8 build 445 起服务端，自动加载本插件
./gradlew :verify:runServer # 集成验证：起真服跑 NMS 断言，失败则构建失败
```

`runServer` 的工作目录是 `run/`。任务会先生成 `run/eula.txt`（`eula=true`），否则 Paper 会拒绝启动。

`gradle.properties` 里开了 configuration cache 和 parallel。若改了构建脚本后遇到行为异常，先 `./gradlew --stop` 清一次缓存。

## 集成验证（`verify/` 子工程）

单测只能覆盖纯逻辑，NMS 转换必须跑在真服务端上。`verify/` 是独立的 harness 插件，由 `:verify:runServer` 驱动：

1. 先构建根工程 jar
2. 起 Paper 1.8.8，把 jar 放进 `plugins/`
3. harness 在服务端线程上调用 `serverVersion()` 和 `setDisplayName()`
4. 断言 NBT 里的 `display` 标签、颜色码翻译、`Lore`
5. 写 `harness-result.txt` 并按结果让 Gradle 成功或失败

已验证它在断言被破坏时确实会失败（把期望值改成 `v9_9_R9`，得到 `failures=1` 且构建失败），不是只报成功。

`sendTitle()` 不在覆盖范围内：它需要带活动 `playerConnection` 的真实 `CraftPlayer`，无网络连接造不出来。改动它之后应手动连服跑一次 `/nms188 title`。

## 插件命令

| 命令 | 作用 |
| --- | --- |
| `/nms188 title` | 用 `PacketPlayOutTitle` 发标题（默认子命令） |
| `/nms188 rename` | 用手上物品走 NBT `display` 标签改名 |
| `/nms188 version` | 打印当前服务端 NMS 版本 |

后两个直接走 NMS，是给二次开发抄写用的最小样板。`rename` 写的名字绕过了 Bukkit `ItemMeta`，用 API 读不到，这点在迁移到 1.13+ 的 `PersistentDataContainer` 时要特别注意。

## 依赖

```kotlin
repositories {
    maven("https://repo.codemc.io/repository/nms/")
    mavenCentral()
}

dependencies {
    compileOnly("org.spigotmc:spigot:1.8.8-R0.1-SNAPSHOT")
}
```

版本号与 Spigot API 相同，见 CodeMC 文档。这个 artifact 是完整服务端 jar（含 NMS 与 CraftBukkit），不是纯 API，所以 `compileOnly` 就够，无需 BuildTools 本地构建。

## 目录

- `src/main/java/com/supercat/nms188/nms/` — NMS 抽象层
  - `NmsAccessor.java`：版本无关接口
  - `v1_8_R3/NmsAccessor_v1_8_R3.java`：1.8.8 实现（`PacketPlayOutTitle`、`CraftItemStack`、NBT `display` 标签）
- `src/main/java/com/supercat/nms188/util/` — 不依赖 Bukkit / NMS 的纯逻辑，因此可单测
  - `ServerVersion.java`：从 CraftBukkit 包名提取 `vX_YZ_RN`，没有版本段时返回 `null`
  - `JsonText.java`：JSON 字符串转义，1.8.8 走裸 JSON 构造聊天组件
- `src/main/java/com/supercat/nms188/NMS188Plugin.java` — 入口，启动时打印服务端 NMS 版本并按需绑定
- `src/main/resources/plugin.yml` — `version` 由 Gradle 展开
- `src/test/java/` — JUnit 5 单元测试
- `verify/` — 集成验证子工程，起真 Paper 1.8.8 跑 NMS 断言
- `.github/workflows/build.yml` — 推送到 `main` / PR 时跑单元测试与字节码校验；集成验证需下载服务端，单独手动触发

## 可维护性护栏

**字节码版本**：`checkBytecodeVersion` 任务读取每个 `.class` 的 major version，超过 52 直接让构建失败，并列出违规文件。这道检查挂在 `check` 上，所以 `build` 和 CI 都会跑。理由是 Spigot 1.8.8 拒绝加载高于 52 的类，而这个错误只在服务端启动时才暴露，排查成本高。

**版本号单一来源**：`version` 和 `group` 只在 `gradle.properties` 里写一次，`build.gradle.kts` 不再重复声明，jar 名与 release tag 因此不会漂移。

**单元测试**：所有不依赖服务端运行时的逻辑都放在 `util/` 下并覆盖。MockBukkit 最低只支持 1.13+，在 1.8.8 工程里不可用，所以测试策略是「把纯逻辑从 NMS 代码里挤出来」，而不是模拟服务端。

**已知验证边界**：`sendTitle()` 需要带活动 `playerConnection` 的真实 `CraftPlayer`，没有网络连接就造不出来，所以只在 `javap` 层面核对过它的字节码引用（`CraftPlayer.getHandle`、`EntityPlayer.playerConnection`、`PlayerConnection.sendPacket`、`PacketPlayOutTitle` 两个构造器）都与 spigot-1.8.8 jar 的实际签名一致，`IChatBaseComponent` 的 JSON 构造部分由 `JsonText` 单测覆盖。其余 NMS 路径由 `./gradlew :verify:runServer` 在真服务端上覆盖。

## 关于根目录的反编译源码

`com/`、`META-INF/`、`*.yml` 是目录里原有的 DeluxeMenus 1.13.3 反编译源码，不在 `src/` 下，**不参与构建**，且已被 `.gitignore` 排除。它们用的是 1.13+ API（`NamespacedKey`、`PersistentDataType`、`v1_12_R1`…`v1_16_R2`），在 1.8.8 下编译不过，仅作参考保留。

## 加新版本支持

1. 在 `nms/` 下按 `vX_Y_RZ` 建包，实现 `NmsAccessor`
2. 在 `NMS188Plugin.onEnable()` 里用 `ServerVersion.nmsVersionOf(...)` 拿到版本串再匹配绑定
3. 注意 1.8.x 的 NMS 用 Spigot 映射（`getHandle()`、`playerConnection`），1.17+ 换成 Mojang 映射后写法完全不同

## 发版

1. 改 `gradle.properties` 里的 `version`
2. `./gradlew clean build`
3. `git tag -a v<version> -m "..." && git push origin v<version>`
4. `gh release create v<version> build/libs/NMS188-<version>.jar --generate-notes`
