<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="src/main/resources/assets/phiclient/images/phi_logo_dark.png">
    <source media="(prefers-color-scheme: light)" srcset="src/main/resources/assets/phiclient/images/phi_logo.png">
    <img src="src/main/resources/assets/phiclient/images/phi_logo.png" alt="PhiClient Logo" width="180">
  </picture>
</p>

# PhiClient

PhiClient 是一个基于 **Minecraft 1.8.9** 的自定义客户端：替换原版启动画面与主菜单，并提供游戏内中心 Hub（主题、音乐、ChangeLog、快捷操作等）。它不是 Forge mod，无需安装 Forge 或 OptiFine——发布包已自带 Java 8 运行时与 OptiFine，**解压双击 `start.bat` 即可游玩**。

- 项目仓库：<https://github.com/Sys-Crashed/PhiClient>
- 当前开发版本：`PhiClient v0.6.0 for Minecraft 1.8.9`

## 主要功能

- **自定义标题界面**：启动画面与主菜单完全替换，支持单人 / 多人 / 选项，背景图可切换、可导入，文件夹内图片实时生效。
- **标题界面账号**：支持离线账号与 Microsoft 设备代码正版登录。Microsoft refresh token 保存到 Windows Credential Manager，启动时恢复会话；验证完成前阻止进入游戏，Minecraft Services 访问需等待 Mojang AppID allowlist 审批。
- **游戏内 Hub**：游戏中按 `Right-Shift` 打开，包含 Home / Modules / Music / Settings / Profile 五个分页；导航栏底部另有独立 HUD Editor 入口。
  - **Home**：玩家卡片、可切换的 Tip、ChangeLog、复制服务器 IP / 坐标、明暗主题切换、GitHub 入口。
  - **Modules**：浏览、搜索与分类筛选 FPS、CPS、Fullbright、KeyStroke，查看预览并持久化模块开关与独立设置。
  - **Music**：本地音乐播放器，支持搜索、收藏、播放列表、音量与循环模式；关闭 Hub 后音乐继续播放。
  - **Settings**：分组式外观与语言页面；主题切换使用实际调色板预览并持久化，HUD 圆角由统一开关控制。
  - **Profile**：保存、重命名、删除、应用、导出和导入命名配置快照；导入先做严格 JSON、版本、checksum 和语义校验，应用前显示逐项 diff，失败时回滚运行时与配置文件。
- **HUD 与 HUD Editor**：FPS、CPS、Fullbright 与 KeyStroke 均为实时模块；全屏 HUD Editor 支持点击选中、空白取消、拖拽与吸附、滚轮缩放，以及方向键 / WASD 单像素微调。
- **多语言**：English / 简体中文 / 日本語，设置中即时切换。
- **中文输入**：内置 Windows IME 支持，解决原版 1.8.9 无法输入中文的问题。
- **Toast 提示**：复制、切换等操作有屏幕反馈。
- **性能优化（v0.2.0）**：默认启用实体遮挡剔除，降低世界渲染开销；缓存 GUI 文本、排版与事件分发；强制开启 VBO，世界帧率不设上限、GUI 上限 60 FPS；启动器可请求 Windows 高性能 GPU（独显）。

## 快速开始（玩家）

1. 从仓库的 [Releases](https://github.com/Sys-Crashed/PhiClient/releases) 下载 `PhiClient-v0.5.2-windows-64x.zip`。
2. 解压到任意目录（`start.bat` 与 `java/`、`minecraft/`、`libraries/` 等需保持同级）。
3. 双击 `start.bat`。

发布包自带 Java 8、OptiFine 与资源文件，无需安装 Java、无需第三方启动器。首次启动需在标题界面左上角创建离线账号后才能进入游戏；离线账号**不能连接要求正版验证的服务器**。

### 常用操作

| 操作 | 说明 |
| --- | --- |
| `Right-Shift` | 游戏中打开 / 关闭 Hub（需已进入世界） |
| 标题界面 `单人 / 多人 / 选项` | 与原版入口一致 |
| 标题界面右上角图片按钮 | 切换 / 导入主屏背景 |
| 标题界面左上角 | 管理离线账号 |
| Hub 内鼠标点击 / 滚轮 | 切换分页、滚动列表、操作控件 |
| Hub 导航栏底部按钮 | 打开全屏 HUD Editor |
| HUD Editor 内方向键 / WASD | 将选中的 HUD 微调一个像素 |
| `F11` / `F2` | 保留原版全屏 / 截图快捷键 |

### 常见问题

- **双击后闪退、看不到报错**：用文本编辑器打开 `start.bat`，把 `set DEBUG=false` 改为 `true`，会弹出控制台并在退出时暂停，便于查看日志。
- **觉得卡顿**：`start.bat` 中 `set MEMORY=2` 是分配给游戏的内存（GB），可按机器配置调高。
- **Java 版本**：PhiClient 只能在 Java 8 下运行；发布包已自带，缺失时脚本会自动在本机查找 Java 8。
- **音乐与背景放哪**：所有用户数据都在游戏目录的 `PhiClient/` 下，`music/` 放本地音乐，`backgrounds/` 放自定义背景图；语言、主题、播放列表等配置也保存在这里。

## 从源码构建

### 环境要求

- **JDK 8（必须）**：Gradle 4.7、ForgeGradle 2.1 与 LaunchWrapper 1.11 在 Java 9+ 下无法运行。
- Windows（发布包启动脚本是 Windows 批处理）。

构建前请确保 `JAVA_HOME` 指向 JDK 8，或在用户级 `~/.gradle/gradle.properties` 中配置
`org.gradle.java.home`。仓库不再保存机器相关的绝对 JDK 路径。

### IDE 初始化

在 PowerShell 中执行：

```powershell
.\gradlew.bat setupdecompworkspace
.\gradlew.bat eclipse          # Eclipse
.\gradlew.bat genIntellijRuns  # IntelliJ IDEA
```

### 构建命令

| 命令 | 用途 |
| --- | --- |
| `.\gradlew.bat build --offline` | 编译并生成重混淆后的 `build/libs/PhiClient-Release.jar` |
| `.\gradlew.bat checkAll --offline` | 运行版本控制的客户端回归检查并输出英文结果 |
| `.\gradlew.bat makeRelease` | 组装自启动发布包到 `build/release/PhiClient/` |
| `.\gradlew.bat packageRelease` | 打包为 `build/release/PhiClient-v0.6.0-windows-64x.zip` |
| `.\gradlew.bat runClient` | 开发环境启动（SRG 名，仅调试用） |
| `.\gradlew.bat runRelease` | 用真实混淆客户端 + OptiFine 启动，验证发布效果 |

可选参数：`-PskipAssets` 跳过资源复制、`-PskipJava` 不自带 Java 运行时、`-PbundleOptifine=false` 不内置 OptiFine（默认检测到 OptiFine jar 时内置）。

> 注意：OptiFine 的补丁按混淆类名匹配，`runClient` 的 SRG 环境看不到 OptiFine 效果；要验证请运行 `runRelease` 或使用 `start.bat`。

## 许可证

见 [LICENSE](LICENSE)。OptiFine 归其原作者所有，二次分发前请自行确认授权条款。
