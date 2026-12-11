# CopyCopy Desktop（PC 版）

基于原 Android 项目 CopyCopy（Kotlin + Jetpack Compose）移植的 **Windows 原生桌面阅读器**。
技术栈：Kotlin 2.5.0 + Compose Multiplatform 1.13.0 + Gradle 9.5.0。

## 已实现功能（核心可读 MVP）

- **首页**：横屏 Banner 轮播 + 分板块（推荐 / 最新 / 热门 / 完结）折叠与「更多」无限分页
- **分类**：漫画 / 轻小说主题筛选 + 地区 + 排序
- **排行**：日 / 周 / 月 / 总榜 + 男频 / 女频
- **搜索**：漫画 / 轻小说关键词搜索
- **详情**：封面、简介、标签、分组目录、加入书架、续读 / 开始阅读
- **漫画阅读器**：条漫竖滑（无缝衔接下一话）、左→右 / 右→左翻页、双击 / 滚轮缩放、章节目录、进度续读
- **轻小说阅读器**：上下滚动 / 左右平移 / 覆盖翻页、5 套护眼主题、字号 / 行距 / 边距调节、繁转简、卷内目录
- **本地书架**：本地收藏、阅读进度记录、追更检查（红点提醒）
- **设置**：浅色 / 深色 / 跟随系统、全局与轻小说正文繁转简

## 环境要求

- Windows x64
- JDK 17 或更高版本

## 如何运行

先生成可运行 JAR，再双击 `run.bat` 启动；也可以手动运行：

```bat
gradlew.bat packageUberJarForCurrentOS
run.bat

:: 或直接启动 JAR
java -jar build\compose\jars\CopyCopy-windows-x64-1.0.0.jar
```

## 如何构建

```bat
:: 编译
gradlew.bat compileKotlin

:: 打包为可运行 fat jar（推荐，最快）
gradlew.bat packageUberJarForCurrentOS

:: 打包为包含运行时的便携应用目录
gradlew.bat createDistributable

:: 可选：打包为 Windows 安装器
gradlew.bat packageExe
```

便携目录位于 `build\compose\binaries\main\app\CopyCopy\`，运行 `CopyCopy.exe` 时请保留同目录的 `app` 和 `runtime` 文件夹。安装器打包还需要 WiX 工具集。

> 说明：由于本机为国内网络环境，`settings.gradle.kts` 已配置阿里云 Maven 镜像、
> `gradle-wrapper.properties` 已配置腾讯云 Gradle 镜像，依赖下载会走国内加速。

## 架构说明（相对 Android 版的改动）

| Android 原实现 | 桌面版替换 |
| --- | --- |
| Hilt 依赖注入 | 手工 `AppContainer`（`di/AppContainer.kt`） |
| Room 数据库 | JSON 文件持久化（`data/repository/LibraryRepository.kt`） |
| DataStore 偏好设置 | JSON 文件 + StateFlow（`core/datastore/AppPreferences.kt`） |
| Coil 图片加载 | 自研 OkHttp + Skia 加载器（`ui/components/RemoteImage.kt`） |
| Navigation Compose | 轻量手动导航栈（`ui/App.kt`） |
| WorkManager 离线下载 | 未实现（MVP 范围外） |
| WebView 兜底解析 | 移除（桌面无 WebView） |
| 音量键翻页 | 键盘方向键 / PageUp / PageDown 翻页 |

网络层（OkHttp 多节点 + 智能 DNS + 熔断）、拷贝漫画双通道解析器（HOT 镜像 / 官方 API / 网页 AES 解密）、
简繁转换引擎、轻小说分页器均为纯 Kotlin，原样复用。
