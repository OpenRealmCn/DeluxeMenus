# NMS188

Minecraft 1.8.8 插件工程模板：CodeMC NMS 仓库 + run-paper。

## 版本矩阵

| 项目 | 值 |
| --- | --- |
| Minecraft | 1.8.8 |
| NMS 包名 | `net.minecraft.server.v1_8_R3` |
| CraftBukkit 包名 | `org.bukkit.craftbukkit.v1_8_R3` |
| 构建/编译 JDK | 21（toolchain） |
| 产物字节码 | Java 8（`options.release = 8`，major version 52） |
| 服务端运行 JDK | 8（`runServer` 单独指派，Paper 1.8.8 不能在 21 上启动） |
| Gradle | 9.9.2（wrapper） |
| run-paper | 3.1.0 |

## 命令

```bash
./gradlew build        # 编译打包到 build/libs/NMS188-1.0.0.jar
./gradlew runServer    # 下载 Paper 1.8.8 build 445 并起服务端，自动加载本插件
```

`runServer` 的工作目录是 `run/`。任务会先生成 `run/eula.txt`（`eula=true`），否则 Paper 会拒绝启动。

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
- `src/main/java/com/supercat/nms188/NMS188Plugin.java` — 入口，启动时打印服务端 NMS 版本并按需绑定
- `src/main/resources/plugin.yml` — `version` 由 Gradle 展开

## 关于根目录的反编译源码

`com/`、`META-INF/`、`*.yml` 是目录里原有的 DeluxeMenus 1.13.3 反编译源码，不在 `src/` 下，**不参与构建**。它们用的是 1.13+ API（`NamespacedKey`、`PersistentDataType`、`v1_12_R1`…`v1_16_R2`），在 1.8.8 下编译不过，仅作参考保留。

## 加新版本支持

1. 在 `nms/` 下按 `vX_Y_RZ` 建包，实现 `NmsAccessor`
2. `NMS188Plugin.onEnable()` 里用 `Bukkit.getServer().getClass().getPackage().getName().split("\\.")[3]` 匹配后绑定
3. 注意 1.8.x 的 NMS 用 Spigot 映射（`getHandle()`、`playerConnection`），1.17+ 换成 Mojang 映射后写法完全不同
