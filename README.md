# 澄映 Lite 1.0

一款面向 Android 8.0 及以上系统的非官方 Jable 客户端。仅限达到当地法定年龄且年满 18 岁、有权访问相应内容的用户。请遵守所在地法律及来源站点条款。项目不托管影片，不提供访问凭据。

[下载 Android 安装包](https://github.com/Eris0507/Slate-Lite/releases/latest) · 支持手机和平板

## 界面预览

竖屏使用底部导航，横屏使用左侧栏。以下示意图根据截图重绘，已隐藏封面、片名和设备状态信息。

<p align="center">
  <img src="docs/portrait.png" width="29%" alt="竖屏热门榜单与底部导航">
  <img src="docs/landscape.png" width="66%" alt="横屏三列榜单与左侧导航">
</p>

## 使用

首次启动需要输入完整的来源站点首页地址，包含 HTTPS 协议和结尾斜杠，并确认年龄与使用条件。输入在本机精确匹配，不会向输入的地址发起请求。首次校验旨在防止误入，无法验证实际年龄。清除本地数据后需要重新输入。

支持热门、标签、搜索、收藏、七天播放历史、断点续播和手势控制。第三方站点变更可能导致功能失效。

## 隐私

搜索、浏览和播放会连接来源站点及媒体服务，服务商能获取网络地址和相关请求。搜索记录、收藏、播放进度与偏好存于本机，可在设置中清除。请勿在公开问题中粘贴含签名参数的媒体地址、个人资料或浏览记录。

## 构建

使用 JDK 17、Android SDK 37 和随附的 Gradle Wrapper。Windows 下运行下面的命令，其他平台使用 ./gradlew。

    gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest

应用 ID 为 dev.slate.lite。设备测试另行运行 connectedDebugAndroidTest，请使用专用测试设备。

## 许可

项目原创代码使用 MIT 许可。Inter 字体遵循 SIL OFL 1.1，见 Inter-OFL.txt。Gradle Wrapper 见 Gradle-LICENSE.txt 与 Gradle-NOTICE.txt。第三方依赖和站点内容的权利归各自权利人。
