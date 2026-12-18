# 绘图水族馆

【PICO Space Program 参赛作品】

画一条鱼，捏住纸上的线条向上提。松手时，它会带着你画的颜色游进房间。

绘图水族馆是使用 PICO Spatial SDK 开发的混合现实创作应用。当前版本为 0.1，构建号 21，Android 包名为 `com.inkreef.aquarium`。

## 第一次放生

1. 打开应用并允许使用空间数据。环顾房间，识别地面后记录空间。
2. 在立体调色板的 16 种蜡笔色里选一种，用指尖画出闭合的鱼身、尾巴和眼睛。可以换色添加条纹。
3. 点击「完成」，确认识别类别。用拇指和食指捏住鱼身向上提，模型离开画布后松手。
4. 打开「作品库」，点选已保存的预览，取回同一张画再放生。试试投食，观察附近的游动物体。

还可以导入一张纸面手绘照片，捏住不同的图案分别放生。鱼、乌龟、章鱼、海草、珊瑚和人物有不同的造型与运动方式。场景保留房间透视，按房间地面布置海床和气泡，在头顶呈现水面。

## 在本地构建

使用 JDK 17、Android SDK 35、Build Tools 36.0.0 及随仓库提供的 Gradle 8.13 Wrapper。通过环境变量 `ANDROID_HOME` 或本地 `local.properties` 指定 Android SDK。首次构建需要访问 Google Maven、Maven Central、Gradle 及 PICO Spatial SDK 所在的 Volcengine Maven 仓库。

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:assembleRelease
```

Windows 可使用 `gradlew.bat`。调试 APK 输出到 `app/build/outputs/apk/debug/`。发布构建不包含开发者私钥。支持 arm64-v8a 和 x86_64。

## 数据与验证范围

- 绘画识别、网格生成、蜡笔上色及作品库在本地运行。可选语音提醒使用麦克风和本地中文模型。允许空间数据用于房间对齐和布局。
- 源码包包含 30 项本地单元测试，覆盖多图识别、视角、网格、调色板、捏提、海床布局、游动和启动图标等。运行画面来自 PICO Emulator。实机跟踪精度、家具贴合度和持续性能有待实机验证。
- 如果运行时无法读取家具遮挡材质，应用会跳过不兼容的网格遮挡。请在兼容的系统版本上检查家具遮挡效果。

## 启动图标

PICO 空间桌面从清单中的 `icon.3d.list` 和 `icon.sdf.list` 读取前景、背景及相应的轮廓。两组资源均按前景在前的顺序配置。Vibe Lab 使用的图标原文件为 `app/src/main/res/drawable/ic_launcher_foreground.png`，普通及圆形启动图标沿用同一幅画。更换图标后请同步生成空间图层和轮廓，并运行 `LauncherIconTest` 检查实际合成结果。

## 组件与素材

项目使用 PICO Spatial SDK（BOM 6.1.9）、Vosk Android 0.3.75、vosk-model-small-cn-0.22 与 JNA 5.18.1。第三方组件按各自许可使用，语音模型及说明见 [Speech-Notices.txt](app/src/main/assets/Speech-Notices.txt) 与 [Apache-2.0.txt](app/src/main/assets/Apache-2.0.txt)。海洋纹理、界面美术和部分测试样本使用 AI 辅助制作。
