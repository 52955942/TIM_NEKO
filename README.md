# TIM 猫娘聊天助手 · NekoChat 🐱

[![Build Debug APK](https://github.com/52955942/TIM_NEKO/actions/workflows/build-apk.yml/badge.svg)](https://github.com/52955942/TIM_NEKO/actions/workflows/build-apk.yml)

一个用 **Kotlin + WebView** 写的 Android 小工具：把「TIM 猫娘聊天助手」单页前端装进手机，
**以悬浮窗形式常驻在屏幕上**，和 TIM 同时显示，不用来回切 App。

悬浮小球 → 点开是猫娘面板 → 选人设、调浓度、输入一句话 → 生成猫娘腔回复 → 一键复制粘贴进 TIM。
面板可以拖动、可以一直开着，TIM 该聊天聊天。

| 项目 | 值 |
| --- | --- |
| 包名 | `com.nekochat.timhelper` |
| 版本 | 1.1-overlay |
| 最低版本 | Android 7.0（API 24） |
| 目标版本 | Android 14（API 34） |
| 技术栈 | Kotlin 1.9.24 · AGP 8.5.2 · Gradle 8.7 · JDK 17 |

## 怎么用

1. 安装 APK，打开 App，点 **开启悬浮窗**。
2. 系统会问「显示在其他应用上层」，允许它（Android 8 以下叫「悬浮窗」权限）。
3. 回到桌面或打开 TIM，屏幕边上会挂着一个蓝色小猫球 🐱。
4. 点小猫球 → 面板展开；面板顶部的蓝色条可以拖动位置，点 **✕** 收起。
5. 生成好回复后点「复制」，切到 TIM 粘贴即可 —— 全程不用退出 TIM。

通知栏里也有常驻通知，可以直接 **展开/收起** 或 **关闭** 悬浮窗。
App 里还保留了原来的 **全屏模式** 入口。

## 目录结构

```
.
├── .github/workflows/build-apk.yml        # GitHub Actions：自动编译 debug APK
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml            # 悬浮窗权限、前台服务声明
│       ├── assets/index.html              # 全部界面与逻辑（单文件，含内嵌资源）
│       ├── java/com/nekochat/timhelper/
│       │   ├── MainActivity.kt            # 权限引导 / 开关悬浮窗
│       │   ├── OverlayService.kt          # 悬浮球 + 悬浮面板 + 前台服务
│       │   └── FullScreenActivity.kt      # 原全屏界面（备用）
│       └── res/values/strings.xml
├── gradle/wrapper/                        # Gradle Wrapper 8.7
├── build.gradle.kts · settings.gradle.kts · gradle.properties
└── README.md
```

## 方式一：GitHub Actions 云端出 APK（无需安装 Android Studio）

1. 打开仓库的 **Actions** 标签页，选 `Build Debug APK`，点 **Run workflow**（或直接 push 触发）。
2. 跑完（约 1~2 分钟）后进入这次运行记录，页面底部 **Artifacts** 下载 `tim-neko-chat-debug-apk`。
3. 解压得到 `app-debug.apk`，传到手机安装。

> debug 包使用 Android 默认调试签名，只能自己侧载安装，不要用于上架。

## 方式二：本地打包

### Android Studio

1. `File → Open` 选择本文件夹，等待 Gradle Sync 完成。
2. `Build → Build Bundle(s) / APK(s) → Build APK(s)`。
3. 产物在 `app/build/outputs/apk/debug/app-debug.apk`。

### 命令行

需要 JDK 17 与 Android SDK（Platform 34），SDK 路径写在 `local.properties`：

```properties
sdk.dir=C\:\\Users\\你的用户名\\AppData\\Local\\Android\\Sdk
```

```bash
./gradlew assembleDebug        # macOS / Linux / Git Bash
gradlew.bat assembleDebug      # Windows CMD / PowerShell
```

## 实现说明

* **悬浮球**：`WindowManager` + `TYPE_APPLICATION_OVERLAY`，`DragTapListener` 区分拖动和点击，位置存 `SharedPreferences`。
* **面板**：同一个 overlay 窗口里放 `WebView`，加载 `file:///android_asset/index.html?overlay=1`；
  页面识别 `overlay=1` 后隐藏页头、隐藏聊天预览、收成单列布局，适合 360dp 左右的小窗。
* **常驻**：`OverlayService` 是前台服务（`foregroundServiceType="specialUse"`），Android 14 也符合要求。
* **退出**：面板上的 ✕ 只收起；真正退出走通知栏「关闭」或 App 里的「停止悬浮窗」。
* 界面里的 Tailwind、Lucide、字体来自 CDN，联网时样式最佳；纯离线时主体逻辑仍然可用。
* 想改文案或加句子，直接编辑 `app/src/main/assets/index.html`，重新打包即可，无需改 Kotlin。
