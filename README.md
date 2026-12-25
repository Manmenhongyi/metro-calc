# METRO CALC

**简体中文** | [English](README.en.md)

参考 Windows Phone 经典计算器改造的 Metro 风格 Android 原生 Java 计算器，支持竖屏标准模式与横屏科学模式。

![实机截图](docs/screenshot_calc.jpg)

## 功能与设计

| 维度 | 实现 |
| --- | --- |
| 视觉风格 | 纯黑背景、深灰按键（`#262626` / `#333333`）、白色大字、绿色 `=` 强调键（`#8BC34A`）；纯色块、正交网格、零圆角/阴影/渐变/边框；四则运算符与功能键同色调，按钮间距 6dp |
| 排版 | `sans-serif-condensed` 粗体、句首字母大写（一级标题小写：`metro calc`、`settings`）、右对齐大号显示区、字号阶梯 56 / 40 / 28 / 18 / 16 / 14 sp；结果小数精简（最多 6 位、11 字符预算），超大/极小数字用 `1.2×10⁶` 科学计数法（UI 层用 `SuperscriptSpan` + `RelativeSizeSpan` 渲染上标，避免字体错位），显示区自动缩放防换行 |
| 算式区 | 算式预览下沉紧贴结果数字、右对齐贴底，与结果之间预留 12dp 避让 3D 翻转动画，上方保留 WP8.1 风格留白 |
| 竖屏比例 | 按键采用正方形单元格（`squareCells`），剩余竖向空间全部归上方计算区，适配全面屏长屏 |
| 连续算式 | 支持连续输入四则运算式，按标准优先级实时计算预览值；预览值以虚化数字静默显示，按 `=` 后确定结果以 Y 轴 3D 翻转闪入；负数用前导减号表示 |
| 竖屏标准模式 | 4×5 网格（移除记忆键后空出一行），`C / ⌫ / % / ÷`、四则运算，`0` 为 2×1 磁贴 |
| 横屏科学模式 | `layout-land` 8×5 网格：科学区 3 列（`Deg/Rad/Grad`、`Sin/Cos/Tan`、`Ln/Log/10^x`、`n!/√/x²`、`π/e/x^y`）+ 中间一整列空位分隔 + 常规区 4 列；紧凑磁贴保证符号完整显示；显示区与键盘各占一半可用高度（weight 平分），格子高度按分到的高度均分 5 行，任何机型横屏都不会溢出或裁切 |
| 精确常量 | `π`、`e` 以符号常量参与运算；`ln(e)=1` 精确，弧度制下 π 有理倍数的 `sin/cos/tan` 用 `a+b·π` 有理数解析 + π/12 特殊角表精确求值，无浮点漂移 |
| 历史记录 | 整个上方计算区向下滑动展开历史抽屉；上滑关闭（不影响长列表滚动）、按任意按键或系统返回键退回计算页；历史经本地 SQLite 数据库（`HistoryStore`，上限 200 条）持久化，重启应用后不丢失；长按结果数字复制到剪贴板（Toast 提示）；点击任意历史条目将该次计算恢复到计算器界面（含科学计数法大数/小数结果），可从结果继续运算 |
| 页面导航 | 单 Activity 双页面：顶部 WP8 pivot 式并列标题 `calc` / `settings`（当前页白色、另一页灰色，点击切换，切换时标题颜色 160ms 渐变高亮；两页均常驻渲染，首次切换无闪入卡顿）；页面切换带方向性滑动过渡（去 settings 时设置页从右滑入、calc 向左滑出，返回时反向），280ms 减速曲线；calc 页为计算器，settings 页为 Windows 8 Metro 风格设置面板（强调色分组标签、全宽磁贴行、Win8 矩形开关（白边黑轨 + 填充色跟随 `=` 键取色 + 白色矩形滑块，自绘 `MetroToggle`，支持点击与在开关上左右拖动）与按压缩放反馈）；开关可选择 Android 12+ 系统壁纸主色，开启后统一应用于所有强调元素（`=` 键、General/History/About 分组标签、Developer 链接、关于页 Version 横幅，关闭时固定经典绿）；设置面板分 `General` / `History` / `About` 三个分组（About 置于最底部，其下附 Developer 磁贴行：GitHub 主页与 QQ 加好友跳转），`Clear history` 磁贴行清空全部历史（弹对话框二次确认，Cancel 白色 / Clear 红色，弹窗固定深色主题、不受系统浅色模式影响）；关于页（圆环齿轮图标入口）含更新日志与开源库声明 |
| 动效 | 显示区呼吸式 Live Tile 刷新、Y 轴 3D 翻转、按键 0.95→1.0 缩放回弹、历史抽屉滑入滑出 |
| 全面屏适配 | 通过 `WindowInsets` 处理状态栏、导航栏与刘海，网格按可用宽高铺满，适配多种屏幕比例 |

## 项目配置

| 项目 | 值 |
| --- | --- |
| 语言 | Java 17 |
| 应用包名 | `com.mmhy.metrocalc` |
| Android Gradle Plugin | 8.7.3 |
| Gradle | 9.7.1（Wrapper） |
| compileSdk / targetSdk | 35 |
| minSdk | 24（Android 7.0） |

## 主要文件

- `app/src/main/java/com/mmhy/metrocalc/CalculatorEngine.java` — 纯 Java 引擎（递归下降优先级解析、实时预览、科学函数、历史、状态快照）
- `MetroGridLayout.java` / `MetroTile.java` — 自适应正交网格与纯色磁贴（呼吸/翻转/缩放/虚化）
- `MainActivity.java` — 单 Activity 双页面（pivot 切换 calc/settings）、双布局绑定、预览与确定结果、下拉历史
- `AboutActivity.java` / `HistoryStore.java` / `ThemeHelper.java` / `InsetsHelper.java` — 关于、历史 SQLite 持久化、壁纸取色、全面屏适配
- `app/src/main/res/layout/activity_main.xml` — 竖屏标准布局
- `app/src/main/res/layout-land/activity_main.xml` — 横屏科学布局
- `app/src/test/java/com/mmhy/metrocalc/ExampleUnitTest.java` — 25 项单元测试

## 本地构建

需要 JDK 17 与 Android SDK Platform 35（build-tools 35.0.0）。`local.properties` 已配置 `sdk.dir`，命令行构建需设置 `JAVA_HOME` 指向 JDK 17：

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

APK 位于 `app\build\outputs\apk\debug\app-debug.apk`。

## 说明

- 项目目录含中文字符，`gradle.properties` 已设置 `android.overridePathCheck=true` 以通过 AGP 路径检查。
- 已在本机用 JDK 17 + Android SDK 35 完成 `assembleDebug` 与 `testDebugUnitTest`：APK 生成成功，25 项单元测试全部通过。

## 更新日志

- **1.8** — 壁纸取色统一应用于所有强调元素（分组标签、开发者链接、关于页横幅）；修复科学计数法结果的历史条目点击无法恢复的问题；清除历史弹窗固定深色主题，浅色系统模式下仍清晰可读；启用各密度 PNG 启动图标；关于页返回箭头与小写标题；项目改用 GPL 许可证。
- **1.7** — 按 `=` 后算式行不再重复显示结果；点击历史条目恢复该次计算；新应用图标；修复浅色模式下历史文字不可见。
- **1.6** — SQLite 历史持久化、清空历史二次确认、长按复制结果。
- 更早版本详见应用内"关于"页面更新日志。

## 许可证

本项目采用 **GNU General Public License v3.0（GPL-3.0）** 许可证发布。详见根目录 `LICENSE` 文件。

在遵守 GPL-3.0 条款的前提下，你可以自由使用、修改与再分发本项目；衍生作品须同样以 GPL-3.0 开源。本项目按"原样"提供，不附带任何担保。
