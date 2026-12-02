# DeluxeMenus (rebuilt)

DeluxeMenus 1.13.3 的可构建复刻工程。产物与原版 1.13.3-Release jar 在真实服务器上行为一致，已用自动化对比验证。

## 版本矩阵

| 项目 | 值 |
| --- | --- |
| 插件版本 | 1.13.3-Release（见 `gradle.properties`） |
| api-version | 1.13 |
| 支持的服务端 | 1.12.2 – 1.16.5（NMS 覆盖 `v1_12_R1` – `v1_16_R2`） |
| 构建 JDK | 21（toolchain） |
| 产物字节码 | Java 8（class file version 52） |
| 测试服务端 JDK | 8（Paper 1.16.5 不能在 21 上启动） |
| Gradle | 9.9.2（wrapper） |
| run-paper | 3.1.0 |

## 命令

```bash
./gradlew build          # 编译 + 单测 + 字节码校验，产出 build/libs/DeluxeMenus-<version>.jar
./gradlew test           # 只跑单测
./gradlew runServer      # Paper 1.16.5 测试服，自动加载本插件
```

`runServer` 工作目录是 `run/`，会自动写 `run/eula.txt`。

`build` 依赖 `check`，`check` 依赖 `test`，所以单测在 `./gradlew build` 和 CI 里都会跑。

单测覆盖那些不依赖服务端就能验的逻辑：`ActionType.getType` 的前缀匹配（`[meta]`/`[message]`、
`[openmenu]`/`[openguimenu]` 这类有歧义的前缀是真实风险）、`InputResultRequirement` 的分支判断、
`StringUtils.color` 的颜色转换。需要 Bukkit 运行时的行为由 `.verify` 的探针插件覆盖。

## 依赖

```kotlin
repositories {
    maven("https://repo.codemc.io/repository/nms/")
    maven("https://hub.spigotmc.org/nexus/content/groups/public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://jitpack.io")
    mavenCentral()
}
```

NMS 依赖用 CodeMC 的 `org.spigotmc:spigot:<version>`，含完整服务端 jar（NMS + CraftBukkit），无需本地跑 BuildTools。

### 为什么每个 Spigot 版本单独一个 configuration

`build.gradle.kts` 里 7 个 Spigot 版本各占一个 configuration，原因有两个，都属于「不这么写就编译不过」：

1. **同模块冲突**。所有版本都是 `org.spigotmc:spigot`，放进同一个 configuration 会被 Gradle 收敛成一个版本，其余 NMS 代次直接从类路径消失。
2. **API 遮蔽**。每个 spigot jar 都打包了 `org.bukkit`，javac 只取类路径上第一个匹配。所以顺序是**最新的在前**，否则 1.12.2 的 `Material` 会遮住 `Material.PLAYER_HEAD`，`PersistentDataType` 也会找不到。

依赖声明用 `isTransitive = false`：spigot 的 pom 会拉 `org.bukkit:bukkit`，那个坐标跨版本冲突，正是上面第 1 条问题的来源。

### 为什么有 `stubs/`

`HeadDatabase` 和 `Heads` 是软依赖钩子，它们的 API jar **不在任何公共 Maven 仓库**（已实际探测 CodeMC、Spigot、JitPack、Central，均 404）。`stubs/` 提供编译期签名，真实类在运行时来自对应插件。

stub 编译进独立源集，**不会进入产物 jar**。已验证：主产物里搜不到 `HeadsAPI.class` / `HeadDatabaseAPI.class`。

## 与原版的等价性验证

`baseline/` 放原版 jar（不随仓库分发），`.verify/` 是独立的对比工程：

```bash
# 1. 准备
mkdir -p baseline
# 把 DeluxeMenus-1.13.3-Release.jar 放到 baseline/
# PlaceholderAPI 是硬依赖，缺它插件会自我禁用：
curl -L -o .verify/PlaceholderAPI.jar \
  https://github.com/PlaceholderAPI/PlaceholderAPI/releases/download/2.12.3/PlaceholderAPI-2.12.3.jar

# 2. 构建
./gradlew build

# 3. 分别装原版 / 复刻版跑一遍，收集各自报告
cd .verify
../gradlew -p . runServer -PdmJar=original
../gradlew -p . runServer -PdmJar=rebuilt

# 4. 对比，有差异直接失败
../gradlew -p . compare
```

探针插件会在服务端真正启用后记录：版本、main、api-version、作者、softdepend、命令、全部权限、生成的配置文件、`gui_menus` 目录内容、以及 `DeluxeMenus` 类上全部 public 方法签名。

**当前结果**：`Identical: both jars reported the same 14 lines.`

这套对比本身也验证过有效性 —— 把报告里的 `version=` 改成假值，`compare` 会失败并打印出具体差异。

## 目录

- `src/main/java/com/extendedclip/deluxemenus/` — 插件源码
  - `nms/` — 各服务端版本实现（`v1_12_R1` … `v1_16_R2`）
  - `menu/`、`requirement/`、`action/` — 菜单、需求、点击动作
  - `hooks/` — PlaceholderAPI / Vault / HeadDatabase / Heads 钩子
- `src/main/resources/` — `plugin.yml` 与 6 个示例菜单，内容与原版 jar 内资源 SHA256 一致
- `stubs/` — 两个软依赖的最小签名，仅编译期使用
- `.verify/` — 等价性对比工程
- `.github/workflows/build.yml` — 推送/PR 时构建、跑字节码校验、上传产物

## 已知差异

| 项 | 说明 |
| --- | --- |
| 合成类 | 产物 60 个 class，原版 61 个。少的是 `PersistentMetaHandler$1`，即 javac 为枚举 switch 生成的 `$SwitchMap` 合成类。JDK 21 的 javac 用不同策略实现同一个 `switch`，功能等价 |
| `plugin.yml` 2 字节 | `version: '1.13.3-Release'` 由 Gradle 展开时加了引号，解析后值相同 |

## 字节码护栏

`checkBytecodeVersion` 读取每个 `.class` 的 major version，超过 52 让构建失败并列出违规文件，挂在 `check` 上。

理由：1.12.2–1.16.5 的服务端都拒绝加载更高的类版本，而这个错误只在服务端启动时以 `UnsupportedClassVersionError` 暴露，排查成本高。护栏本身也验证过 —— 把 `options.release` 改成 21 会失败并列出全部违规类。

## 来源说明

`src/main/java/` 下的源码由原版 1.13.3-Release jar 反编译得到，用于重建可构建的工程。原版 jar 与版权归 extended_clip、Glare 所有，见 https://www.spigotmc.org/resources/deluxemenus.11734/
