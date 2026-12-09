# TIM 猫娘聊天助手 · NekoChat 🐱

[![Build Debug APK](https://github.com/52955942/TIM_NEKO/actions/workflows/build-apk.yml/badge.svg)](https://github.com/52955942/TIM_NEKO/actions/workflows/build-apk.yml)

一个用 **Kotlin + WebView** 封装的小巧 Android App：把 `app/src/main/assets/index.html`
里那份「TIM 猫娘聊天助手」单页前端装进手机，离线可用、无需后端。

前端是一个**本地回复生成器**：选择人设（甜妹 / 傲娇 / 元气 / 大小姐）、调节撒娇强度、
切换场景（办公、日常、撒娇、开黑），就能一键生成猫娘腔的句子并复制粘贴到 TIM 里，
附带模板库、颜文字、收藏与复制历史（localStorage 持久化）。

| 项目 | 值 |
| --- | --- |
| 包名 | `com.nekochat.timhelper` |
| 最低版本 | Android 7.0（API 24） |
| 目标版本 | Android 14（API 34） |
| 技术栈 | Kotlin 1.9.24 · AGP 8.5.2 · Gradle 8.7 · JDK 17 |

## 目录结构

```
.
├── .github/workflows/build-apk.yml   # GitHub Actions：自动编译 debug APK
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/index.html         # 全部界面与逻辑（单文件，含内嵌资源）
│       ├── java/com/nekochat/timhelper/MainActivity.kt   # WebView 壳
│       └── res/values/strings.xml
├── gradle/wrapper/                   # Gradle Wrapper 8.7
├── build.gradle.kts · settings.gradle.kts · gradle.properties
└── README.md
```

## 方式一：GitHub Actions 云端出 APK（无需安装 Android Studio）

1. 打开仓库的 **Actions** 标签页，左侧选 `Build Debug APK`。
2. 等一分钟左右跑完（或点 **Run workflow** 手动触发）。
3. 进这次运行记录，页面底部 **Artifacts** 里下载 `tim-neko-chat-debug-apk`
   （是一个 zip，解压后得到 `app-debug.apk`，传到手机安装即可）。

> debug 包使用 Android 默认调试签名，只能自己侧载安装，不要用于上架。

## 方式二：本地打包

### Android Studio（推荐新手）

1. `File → Open` 选择本文件夹，等待 Gradle Sync 完成。
2. `Build → Build Bundle(s) / APK(s) → Build APK(s)`。
3. 生成的 APK 在 `app/build/outputs/apk/debug/app-debug.apk`。

### 命令行

需要 JDK 17 与 Android SDK（Platform 34）。SDK 路径写在 `local.properties`：

```properties
sdk.dir=C\:\\Users\\你的用户名\\AppData\\Local\\Android\\Sdk
```

然后：

```bash
./gradlew assembleDebug        # macOS / Linux / Git Bash
gradlew.bat assembleDebug      # Windows CMD / PowerShell
```

产物同样在 `app/build/outputs/apk/debug/app-debug.apk`。

## 说明

* 首次在本地构建时 Gradle Wrapper 会下载 Gradle 8.7 与依赖，需要联网。
* 界面里的 Tailwind、Lucide、字体来自 CDN，联网时样式/图标最佳；纯离线时主体逻辑仍然可用。
* 想改文案或加句子，直接编辑 `app/src/main/assets/index.html` 后重新打包，无需改 Kotlin。
* `INTERNET` 权限仅供 WebView 加载 CDN 资源，App 不上传任何数据。
