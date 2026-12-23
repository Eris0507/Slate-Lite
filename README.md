<p align="center"><img src="docs/mark.svg" width="68" alt="澄映 Lite 播放图标"></p>

<h1 align="center">澄映 Lite</h1>

<p align="center">
  非官方 Jable 安卓客户端，适配手机与平板。<br>
  按标签找影片，收藏喜欢的作品和演员，从上次停下的地方继续看。
</p>

<p align="center">
  <strong><a href="https://github.com/Eris0507/Slate-Lite/releases/latest">下载 Android 版 · 1.0（构建 4）</a></strong>
  &nbsp; · &nbsp; <a href="https://github.com/Eris0507/Slate-Lite/releases">全部版本与校验值</a>
  &nbsp; · &nbsp; <a href="LICENSE">MIT 许可</a>
</p>

<p align="center">Android 8.0 及以上 · 仅限年满 18 岁、达到当地法定年龄且有权访问的用户</p>

<p align="center">
  <img src="docs/portrait.png" width="29%" alt="竖屏热门榜单，底部可切换历史、收藏、标签、搜索与设置">
  <img src="docs/landscape.png" width="66%" alt="横屏三列影片卡片，左侧为导航栏，顶部可切换榜单时间范围">
</p>

<p align="center"><sub>上图为平板布局。手机竖屏使用双列卡片。示意图根据截图重绘，已遮盖封面和片名。</sub></p>

## 第一次打开

**1.0（构建 4）** 修复了点击全屏后画面仍保持竖屏的问题。已安装构建 3 的用户可直接覆盖更新，无需卸载。

1. 下载并安装 `Slate-Lite-1.0.apk`。如果从发布页下载，请在 **Assets** 中选择 APK。
2. 阅读隐私说明，确认符合年龄和访问条件后进入，无需输入网址。

## 浏览与播放

手机竖屏下，热门、标签、搜索、演员作品、历史、收藏和详情推荐采用紧凑双列。窗口过窄时自动调整。

| 想做什么 | 怎么操作 |
| --- | --- |
| 换个榜单 | 在热门页切换今日、本周、本月或所有时间 |
| 缩小搜索范围 | 用多个标签和时长筛选已加载的结果，再按观看量或收藏量排序 |
| 继续观看 | 从最近 7 天的播放历史中打开影片。想长期保留入口，可以收藏影片或演员 |
| 横屏播放 | 点右下角的全屏按钮，播放器会请求横屏。左右翻转手机可切换横屏方向 |
| 退出全屏 | 点左上角返回、右下角收起或使用系统返回键。锁定时第一次按系统返回键会先解锁 |
| 调整画面 | 底栏左侧切换适应或填满，右侧选择画质和倍速。小窗下点顶部的「工具」展开选项 |
| 快速定位 | 横滑预览目标时间，松手跳转。双击画面左侧快退，右侧快进 |
| 临时调速 | 长按画面，上下滑动调速，松手恢复原速 |

<p align="center">
  <img src="docs/detail.png" width="47%" alt="影片详情页，左侧可继续播放，右侧展示相关推荐">
  <img src="docs/actor.png" width="47%" alt="演员作品页，支持按更新时间、观看量和收藏量排序">
</p>

<p align="center"><sub>左图为影片详情与相关推荐，右图为演员作品与排序。均为打码示意图。</sub></p>

## 数据与隐私

搜索记录、收藏、播放进度和偏好保存在本机，可在 **设置 → 网络与隐私 → 隐私与数据** 中清除。

浏览、搜索和播放会连接来源站点及媒体服务，服务商可获取 IP 地址和相关请求。请勿在公开反馈中附上个人资料、浏览记录或带签名参数的媒体链接。

本项目不托管影片，也不提供访问凭据。请遵守当地法律及来源站点条款。第三方站点变更可能导致部分功能失效。

<details>
<summary><strong>从源码构建与测试</strong></summary>

使用 JDK 17、Android SDK 37 和仓库自带的 Gradle Wrapper。应用 ID 为 `dev.slate.lite`。

Windows：

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
```

macOS / Linux：

```sh
chmod +x gradlew
./gradlew assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
```

`assembleDebugAndroidTest` 只编译测试包。连接专用测试设备后，用同一 Gradle Wrapper 运行 `connectedDebugAndroidTest`。

</details>

## 开源许可

原创代码采用 [MIT 许可](LICENSE)。Inter 字体遵循 [SIL OFL 1.1](Inter-OFL.txt)。Gradle Wrapper 的[许可证](Gradle-LICENSE.txt)和[声明](Gradle-NOTICE.txt)随仓库提供。第三方依赖与站点内容的权利归各自权利人。
