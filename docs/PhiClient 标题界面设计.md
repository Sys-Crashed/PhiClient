# PhiClient 标题界面设计定稿

> 标题屏（Title Screen）最终参数汇总（2026-12-05 两轮实机修正后定稿），供后续对话直接引用。
> 全局形状/颜色体系见 `docs/PhiClient UI设计.md`；本文档记录标题屏的精确几何、例外规则与扩展点。

---

## 一、架构与渲染顺序

| 组件 | 文件 | 职责 |
|---|---|---|
| 总控 | `gui/screen/GuiPhiTitleScreen.java` | 背景、场景注册表、全局覆盖层、输入派发 |
| 场景基类 | `gui/screen/title/PhiTitleScene.java` | `initScene` / `onSceneClosed` / `drawScreen` / 输入回调 |
| 主场景 | `gui/screen/title/scene/MainTitleScene.java` | 品牌块 + SMO 三键布局 |
| 按钮组件 | `gui/screen/title/PhiTitleButton.java` | 圆角斜形按钮 + 斜形命中 + `PhiSheen` 扫光 |
| 背景 | `gui/screen/title/PhiTitleBackground.java` | 曲绘 cover + 视差 + 遮罩 |

每帧顺序：背景 → 当前场景 → 全局覆盖层。其他约定：

- 场景存于 `List<PhiTitleScene>`，`setCurrentScene` 切换，`getSceneByClass` 取回。
- 覆盖层指针命中先于场景。
- 入场淡入 400 ms，ease-out cubic（`1 − (1 − p)³`），经 `nvg.setGlobalAlpha` 作用于全部绘制。
- 主菜单替换：`MixinMinecraft` 将 `GuiMainMenu` 换成 `GuiPhiTitleScreen`；无世界时 `displayGuiScreen(null)` 经 `IMixinMinecraft.running` 防护回投标题屏（判定 `mc.currentScreen instanceof GuiPhiTitleScreen`）。**此判定不要改。**

## 二、坐标系与"固定像素"约定

- 全部布局使用 **scaled 坐标**（`getScaledWidth()` / `getScaledHeight()`）。设计基准：1920×1080 + GUI Scale 2 ⇒ 960×540。
- 标题屏尺寸是**固定 scaled 像素**，不乘以 `PhiMetrics.uiScale`：窗口越小，UI 占比越大。这是定稿行为，不要"修正"。
- `MainTitleScene.drawScreen` 仍接收 `uiScale`（接口统一），布局与圆角均不使用。

## 三、品牌块（Logo + 字样）

| 项目 | 值 |
|---|---|
| logo 资源 | `/assets/phiclient/images/phi_logo.png` |
| logo 顶边 | `max(8, H/2 − 132)` |
| logo 边长 | `clamp(min(W, H) × 0.18, 72, 120)` |
| logo 水平 | 居中：`W/2 − side/2` |
| 字样 | `PhiClient`，20 px，`#FFFFFF`，阴影 `0x73000000`（+1 px 偏移） |
| 字样位置 | logo 下方 14 px，水平居中 |

高矮窗口兜底：`wordmarkTop + 20 > buttonTop − 7` 时整块上移（logo 顶边最低 8）；仍放不下则压缩 logo 边长（最低 24）。

## 四、SMO 三键斜列（核心定稿）

> 缩写：Singleplayer / Multiplayer / Options 合称 **SMO 三键**（沿用用户原话）。

| 项目 | 值 |
|---|---|
| 按钮尺寸 | 180 × 20 scaled px |
| 步进 | 26 px（`BUTTON_STEP`） |
| 首个按钮 top | `buttonTop = H/2 + 6` |
| 虚拟组高 | `GROUP_HEIGHT = 3×20 + 2×26 = 112` |
| 组偏斜 | `offset(112) ≈ 30.010` |
| 按钮圆角 | `20 × 0.4 = 8`（见第五节） |

几何契约（`gui/layout/PhiSkew.java`）：

```java
offset(h)                   = h / tan(75°)                      // ≈ 0.268h，上底右移量
leftEdgeAt(x, y, h, pointY) = x + offset(h) * (y + h - pointY) / h
// pointY 在底边时 t = 0，顶边时 t = 1

float groupHeight = 3 * 20 + 2 * 26;                              // 112
// 居中锚点：Multiplayer（中间键）的平行四边形形心落在 W/2
float multiplayerLeft = W / 2 - 90 - offset(20) / 2;              // offset(20) ≈ 5.357
float groupX = multiplayerLeft - offset(112) * (112 - 26) / 112;  // ≈ W/2 - 115.72

// 第 i 个按钮（i = 0 Singleplayer / 1 Multiplayer / 2 Options）
float top  = buttonTop + 26 * i;
float left = leftEdgeAt(groupX, buttonTop, 112, top);
```

**居中定稿（用户 2026-12-05 明确）**：整组视觉居中 = **Multiplayer 键居中**，判据是中间键的**平行四边形形心**落在屏幕竖直中线上，**不是**虚拟组包围盒居中。
校验式：`multiplayerLeft + 90 + offset(20)/2 = W/2`（精确成立；形心 = bbox 中心 + `offset(20)/2`）。

按钮视觉与交互：

| 项目 | 值 |
|---|---|
| 填充 | `rgba(230,230,230,0.35)`（`0x59E6E6E6`） |
| 文字 | 9.5 px，`#FFFFFF`，中心比 bbox 中心右移 `offset(20)/2` |
| hover | `PhiSheen` 沿斜轴扫光（260 ms）+ `HoverTint` 120 ms 进 / 420 ms 出 |
| 命中 | `PhiSkew.contains`（斜形，非矩形） |
| 动作 | Singleplayer → `GuiSelectWorld`；Multiplayer → `GuiMultiplayer`；Options → `GuiOptions` |

## 五、圆角自适应（标题页专属规则，定稿）

**问题**：旧实现 `radius = PhiMetrics.CORNER_RADIUS(16) × uiScale`。`uiScale` 随窗口缩放，而标题页元素高度固定 ⇒ 圆角/高度比例随窗口变化（小窗口接近直角，大窗口接近胶囊）。

**规则**：标题页圆角只与元素自身尺寸成比例，与窗口大小无关。

| 元素 | 公式 | 实际值（scaled px） |
|---|---|---|
| SMO 三键（高 20） | `BUTTON_HEIGHT × 0.4`（`BUTTON_RADIUS_RATIO`） | 8 |
| 20×20 方形覆盖层 | `20 × 0.35`（`OVERLAY_RADIUS_RATIO`） | 7 |

- 比例 0.4 取自 960×540 设计基准的观感（8 / 20）。
- **非标题页界面仍使用 `PhiMetrics.CORNER_RADIUS × uiScale`**，本规则仅限标题屏。
- 不要在标题页重新引入 `uiScale` 派生圆角/尺寸。

## 六、全局覆盖层

### 左上：Inner Account Changer（IAC，账号占位）

| 项目 | 值 |
|---|---|
| 尺寸 / 位置 | 20 × 20，`(6, 6)` |
| 圆角 | 7 |
| 填色 | `0x59E6E6E6`；账号面板打开时用 `0x8CE6E6E6`（激活态） |
| hover | `0x59FFFFFF` × `HoverTint`（120/420 ms），只画半透明底色，无扫光 |
| 内嵌图标 | 默认 `phi_logo.png`，14 × 14，正中；用户选中过离线账号后换 `PhiIcons.OFFLINE` |
| 命中 | 普通矩形 |
| 点击 | 打开账号面板 `AccountScene`；面板打开时再次点击返回主场景（阶段 3 已实现，详见第九节） |

**扩展预留**：后续 hover 可横向展开为矩形；当前保持正方形并保留扩展空间。

### 右上：Quit Game

| 项目 | 值 |
|---|---|
| 尺寸 / 位置 | 20 × 20，`(W − 6 − 20, 6)`，与 IAC 对称贴边 |
| 圆角 | 7 |
| 填色 / hover | 同 IAC |
| 图标 | 矢量叉号，复用 `PlaylistRowRenderer.drawCross`（无图片资源） |
| 叉号半长 | `20 × (0.20 + 0.05 × hover)` ⇒ 静态 4 px，悬停 5 px |
| 叉号颜色 | `PhiTheme.textSecondary → textPrimary` 随 hover 渐变 |
| 命中 / 动作 | 普通矩形；`mc.shutdown()` |

> 叉号比例定稿 `CLOSE_CROSS_RATIO = 0.20`（初版 0.28 实机偏大，已下调）。

### 底部两行

| 项目 | 值 |
|---|---|
| 字号 / 字体 | 9 px / `Fonts.REGULAR` |
| 颜色 | `#FFFFFF` + 1 px 阴影 `0x73000000` |
| 版本行 | `(4, H − 12)`：`PhiClient v<version> for Minecraft <mc_version>` |
| 版权行 | 右对齐 `x = W − 4 − textWidth(...)`，`y = H − 12`：`Copyright Mojang AB. Do not distribute!` |
| 版权行让位 | 背景选择器打开时整行左移、不淡出不隐藏：`right = W − 4 − (186 + 4) × progress`，即右端停在面板左缘外 8 px，与面板同一 `progress` 同步挤开 |
| 重叠兜底 | 可用宽度 = `right − (版本行右端 + 8)`；用 `nvg.limitText` 从尾部截断并加省略号，仍右对齐，只要放得下一个省略号就照常显示；只有极端窄窗口才返回空串（整行省略） |

## 七、输入与状态要点

1. 覆盖层（IAC、Quit）命中优先于场景按钮。
2. 斜形元素用 `PhiSkew.contains`，方形覆盖层用普通矩形命中；`mouseClicked` 与绘制必须同源（同一批常量），否则视觉与点击区错位。
3. `doesGuiPauseGame()` 返回 `false`。
4. 主菜单帧率上限：vanilla 在「无世界 + 有界面」时把 `Minecraft#getLimitFramerate()` 固定返回 30，`runGameLoop` 再用 `Display.sync(30)` 限帧，因此标题页永远只有 30 FPS，任何渲染优化的收益都看不出来。`MixinMinecraft#phi$titleScreenFramerate` 在 `GuiPhiTitleScreen` 显示期间改为返回 `gameSettings.limitFramerate`（滑条拉到最大时不加 `Display.sync`，等同无限制），与游戏内一致。

## 八、背景参数（阶段 1 定稿）

| 常量 | 值 | 说明 |
|---|---|---|
| `RESOURCE` | `title_background.png` | 曲绘《心の記憶》 |
| `OVERSCAN_X` / `OVERSCAN_Y` | 21 / 20（下限） | 视差留边；实际取 `max(下限, 逻辑尺寸 × GUI scale ÷ 90 + 2)`，留边必须不小于指针能产生的最大位移 |
| `SPEED` | 16 | Soar 视差速度（精确移植） |
| `PARALLAX_DIVISOR` / `STEP_FACTOR` / `SNAP` | 90 / 0.035 / 0.03 | 鼠标驱动的视差与吸附 |
| `SCRIM` | `0x4D08090C` | `rgba(8,9,12,0.30)` 遮罩 |

## 九、离线账户（阶段 3 定稿）

一期只做离线账户：**新建、删除、选择**，三者都立刻落盘并在下次启动后继续生效。Microsoft 登录只保留枚举位（`PhiAccountType.MICROSOFT`），当前 UI 不可创建。

### 9.1 入口（IAC）

| 项目 | 值 |
|---|---|
| 命中 | `(6, 6, 20, 20)` 普通矩形 |
| 点击 | 打开 `AccountScene`；面板打开时再次点击返回 `MainTitleScene` |
| 激活底色 | 面板打开时 `OVERLAY_FILL_ACTIVE`（`0x8CE6E6E6`） |
| 内嵌图标 | 默认 `phi_logo.png`；用户选中过离线账号后换 `PhiIcons.OFFLINE`（14 px，`textSecondary → textPrimary` 随 hover） |
| 键盘 | `ESC` 返回主场景（输入框聚焦时先失焦，再按一次才退出） |
| 关闭 | 再次点击 IAC、按 `ESC`、**点击面板外的空白处**（空白点击既不创建也不选择账号） |

账号面板是**场景**（`PhiTitleScene`），不是浮层：它与主场景互相替换而不叠加。背景选择器是浮层（chrome），两者互斥——账号面板打开时点击背景图标会先退回主场景。滚轮由屏幕同时转发给背景选择器与当前场景，谁在指针下谁响应。

### 9.2 面板几何（固定像素，不按 `uiScale` 派生）

| 常量 | 值 | 说明 |
|---|---|---|
| `PANEL_WIDTH` | 240 | 面板**最大**宽；实际宽 = `min(240, 窗口宽 − 2 × 16)`，不小于 150 |
| `PANEL_MARGIN` | 16 | 面板与窗口边缘的最小间距 |
| `PANEL_RADIUS` | 12 | 面板圆角（同心嵌套 12 / 8 / 6） |
| `PANEL_OPACITY` | 0.92 | `PhiTheme.level1()` 的透明度 |
| `CONTENT_PADDING` | 10 | 内边距 |
| 可见行数 | ≤ 6 | 按窗口高度自适应：`floor((可用高 − 面板固定部分) / 22)`，最少 1 行 |
| 垂直位置 | 居中，夹在 `32 … H − 24` | 避开顶部覆盖层与底部版本行 |
| `TITLE_SIZE` / `TITLE_HEIGHT` | 14 / 18 | 标题行 `"Accounts"` |
| `ROW_HEIGHT` / `ROW_GAP` / `ROW_RADIUS` | 20 / 2 / 8 | 账号行 |
| `ICON_SIZE` | 14 | Offline 图标 |
| `NAME_SIZE` | 9.5 | 账号名 |
| `HINT_SIZE` | 9 | 提示行 |
| `INPUT_HEIGHT` / `INNER_RADIUS` | 20 / 6 | 输入行与「+」按钮 |
| `ADD_SIZE` | 20 | 「+」按钮边长 |
| `MAX_VISIBLE_ROWS` | 6 | 列表视口高 130 |

面板层级全部由主题色阶表达，**不使用描边**：

- 面板底：`PhiTheme.level1()` × 0.92
- 当前账号行：`PhiTheme.level5()`（选中）
- 悬停行：`PhiTheme.level4()` × hover
- 输入行底：`PhiTheme.level2()` × 0.92，聚焦时左侧 2 px `textPrimary` 细条
- 「+」按钮底：`PhiTheme.level3()`，悬停 `level4()` × hover

### 9.3 账号行

- 左侧 Offline 图标（`PhiIcons.OFFLINE`：**Fluent 的 cloud-offline 资源**——云朵加一条斜杠，24×24 的 SVG 按 2 倍超采样栅格化后用状态色着色），图标中心 `行左 + 12`
- 名字从 `行左 + 24` 起，`nvg.limitText` 截断到 `行右 − 20`（为删除叉留位）
- 当前账号用 `textPrimary`，其余用 `textSecondary`
- 删除叉只在**非当前行**且 `hover > 0.5` 时出现（复用 `PlaylistRowRenderer.drawCross`，叉半长 `9 × 0.25`，命中区 14 × 14），当前账号永远不显示叉
- 点击叉优先于点击行，删除不会误触切换

### 9.4 命名规则

`^[A-Za-z0-9_\u4e00-\u9fa5]{1,31}$`：1–31 位，字母、数字、下划线与中文，**不允许空格及其它特殊符号**。名字大小写敏感（与 MC 用户名一致），重名拒绝。空名、超长、非法字符、重名都会在提示行给出原因（`!` 前缀，`PhiTheme.danger()`），且**不创建**。

### 9.5 会话替换

- 离线 UUID 用 `UUID.nameUUIDFromBytes("OfflinePlayer:" + name)`，与离线服务器的推导逐字节一致（`OfflinePlayer:Notch` → `b50ad385-829d-3141-a216-7e7d7539ba7f`），避免多个离线账号共用同一份单机 `playerdata`（背包/坐标互相覆盖）
- 写路径：`IMixinMinecraft.setSession` → `MixinMinecraft` 的 `@Shadow @Mutable` 镜像字段（`Minecraft.session` 是 `private final`，`@Mutable` 由变换期剥离 `final`）
- `new Session(name, uuid, "0", "mojang")`：token 为 `"0"` 只能进离线服务器/单人，属预期（提示行常驻 "Offline accounts only"）
- `applied` 标记：首启只用启动器账号**播种**（沿用启动器 UUID，不替换 session，`applied=false`），用户点选过离线账号后才 `applied=true`，此后每次启动都替换 session——避免「用正版启动一次就被降级成离线」
- 播种账号沿用启动器的 playerID（发布脚本为全 0），既有单机存档不因换 UUID 而丢角色

### 9.6 持久化

`<game dir>/PhiClient/accounts.properties`（UTF-8，`java.util.Properties`）：

```
version=1
count=2
current=Steve
applied=true
name.0=Steve
uuid.0=00000000-0000-0000-0000-000000000000
type.0=offline
name.1=小白
uuid.1=<derived>
type.1=offline
```

读取顺序：`count` → 逐索引读 `name`/`uuid`/`type`（缺项跳过并缩排）→ `current` 不存在则取第一项 → `applied` 缺失视为 `false`。文件缺失/损坏则静默重建播种账号，只记一条 `PhiLogger.warn`。只在内存变更时写盘，渲染帧不读盘。

### 9.7 与 SoarClient 的四处有意偏差

| 项 | SoarClient | PhiClient | 原因 |
|---|---|---|---|
| 离线 UUID | 字面 `"0"` | `UUID.nameUUIDFromBytes("OfflinePlayer:"+name)` | 同一 UUID 会让所有离线账号共用一份 `playerdata` |
| 配色 | `rgba(230,230,230,120)` | `PhiTheme.level1()` × 0.92 + 主题文字色 | 跟随主题，沿用标题页材质语言 |
| 会话覆盖时机 | 启动即应用 | 额外持久化 `applied` 标记 | 首启不降级正版账号 |
| 持久化格式 | Gson `Account.json` | `java.util.Properties` + 索引键 | 对齐 `PhiTitleBackgroundLibrary`；索引键避免名字含分隔符 |

### 9.8 输入与 IME

- 标题页固定像素排版，**不复用** `PhiSearchField`（斜形 + 按 `uiScale` 派生）；新建 `PhiAccountField`（20 px 高 / 圆角 6 / 9.5 px 字）
- 只接受 `typedChar >= 32 && typedChar != 127`，`KEY_BACK` 删除，`KEY_RETURN` 提交，`KEY_ESCAPE` 失焦
- 必须上报 `Win32ImeBridge.setCaretGuiPosition(caretX, caretY)`（失焦传 `(-1,-1)`），否则中文无法输入
- `Keyboard.enableRepeatEvents(true)` 在 `initScene()` 打开、`onSceneClosed()` 关闭（回车/退格需要重复事件）
- 失焦**不提交**：只有回车与「+」按钮创建账号，点错地方不会凭空造号

### 9.9 动效

| 项 | 值 |
|---|---|
| 面板入场 | 240 ms ease-out cubic，透明度淡入 + 上移 6 px（逐色 `withAlpha`，不动全局 alpha） |
| 行 hover | `HoverTint`（120 ms 进 / 420 ms 出） |
| 删除叉 | 随行 hover 淡入（`hover > 0.5` 才出现，`alpha = (hover − 0.5) × 2`） |
| 输入框聚焦 | 120 ms 进 / 200 ms 出，光标呼吸式脉动 |

### 9.10 文字对齐与字体图集（两条易错约定）

1. **NanoVG 的文本 y 是顶边，不是基线。** `NvgTextRenderer` 用 `NVG_ALIGN_LEFT | NVG_ALIGN_TOP` 绘制，所以「把文字在行里居中」的正确算法是 `y = 行顶 + (行高 − 字号) / 2`。按基线写会多下移约 `0.78 × 字号`（曾因此让面板标题压到账号行上）。`FittedText.draw` 的 y 同样是顶边。
2. **新字形当帧不更新纹理。** 字形在文本通道结束前才上传到纹理图集，同一帧内首次出现的字符会渲染出**别的字形**（曾把标题 `Accounts` 渲染成 `Arcnunts`）。`NvgTextRenderer` 因此在文本含新字形时绘制两遍，第二遍才是正确的。

## 十、后续阶段扩展点

| 阶段 | 内容 | 落点 |
|---|---|---|
| 2 | 自定义背景 / 背景选择器 | 新增 `PhiTitleScene`，替换 `PhiTitleBackground` 资源 |
| 3 | 离线账户切换（一期仅离线；正版/Microsoft 登录为 Future Work） | **已完成**：IAC 点击 → `AccountScene`（见第九节） |
| 4 | 打磨：IAC hover 展开矩形、动效 | IAC 尺寸/命中改为可扩展宽度 |

约束：

- 新增场景必须注册进 `scenes` 并走 `setCurrentScene`。
- 不新增图片资源画叉号；不改 `MixinMinecraft` 的 `displayGuiScreen(null)` 判定。
- 标题页不要恢复 `PhiMetrics.CORNER_RADIUS × uiScale` 的圆角写法。

## 十一、变更记录

| 日期 | 轮次 | 内容 |
|---|---|---|
| 2026-12-05 | 第一轮 | IAC/Quit 方形化（20×20、贴边 6 px）、Quit 矢量叉号、右下版权行、SMO 斜列 |
| 2026-12-05 | 第二轮 | SMO 改为 Multiplayer 形心居中；叉号 0.28 → 0.20；标题页圆角改尺寸比例（按钮 0.4 / 覆盖层 0.35）；背景图替换 |
| 2026-12-05 | 第三轮 | 背景选择器：面板/选中块/缩略图 12/8/6 同心圆角、缩略图 384 降采样、GUI 内删除图片、删图/缺图回退内置并持久化、解除主菜单 30 FPS 上限 |
| 2026-12-06 | 第四轮 | 阶段 3 离线账户：账号管理器（`Properties` 持久化 + 离线 UUID + 首启播种不降级）、`IMixinMinecraft` 会话替换桥、居中账号面板（`AccountScene` + `PhiAccountField` + `PhiIcons.OFFLINE`）、IAC 入口接线与激活态、滚轮转发给场景 |
| 2026-12-06 | 第五轮 | 修标题页文字错位（NanoVG 的 y 是顶边不是基线）、输入框去掉焦点竖条只留光标、Offline 图标改为云 + 斜杠、面板随窗口尺寸自适应、点击面板外空白关闭面板、新字形双绘（修 "Accounts" → "Arcnunts"） |
| 2026-12-06 | 第四轮 | 列表内容顶部预留 `SELECT_PADDING`（首项选中块 168×98 不再被遮罩切顶）；删除叉号 12 → 10 px、叉号比例 0.30 → 0.28；版权行改为被面板挤开而非隐藏 |
| 2026-12-06 | 第五轮 | 版权行与版本行相撞改为省略号截断（不再整行消失）；遮罩顶改为 `PANEL_TOP + CONTENT_PADDING − SELECT_PADDING`、条目仍从遮罩顶下 `SELECT_PADDING` 起排，首项选中块顶边正好贴上遮罩内缘，到面板四边间距统一 6 px；删除叉号 10 → 9 px、叉号比例 0.28 → 0.25、命中区补偿 3 px |
| 2026-12-06 | 第六轮 | 图库跟随外部改动：`PhiTitleBackgroundLibrary.poll()` 每 400 ms 对比一次「绝对路径 → `length\|lastModified`」快照，在资源管理器删/加/替换图片后 0.4 s 内刷新列表；被删文件清缩略图与标签缓存并在下一帧释放纹理，同名替换只失效缓存、由重新上传时 evict 旧 handle；当前背景被删则回落内置并持久化；`PhiTitleBackground` 以 `activeStamp` 识别同名替换并重新解码 |
| 2026-12-06 | 第七轮 | 视差穿帮修复：视差目标是指针原始像素坐标，偏移 `p/90` 会随屏幕物理尺寸变大，而留边固定 21×20，大窗口下指针到边缘时左侧/底部露出黑底。改为留边 `max(21, 逻辑尺寸 × GUI scale ÷ 90 + 2)`，并把偏移夹到「只向右上」的自然方向，保证四条边始终被图覆盖 |

