<p align="center"><img src="Leve-icon.svg" width="96" alt="青叶"></p>

# 青叶输入法 · Leve

一款轻量、离线的 Android 中文输入法。青叶源于我在搜狗输入法上养成的两个习惯，九键打拼音，在整个字母键区滑动光标。我想保留这份手感，也让键盘的布局、手势和词库都能按自己的需要调整。

<p align="center">
  <img src="docs/screenshots/nine.png" width="24%" alt="九键拼音，左侧可选具体读音">
  <img src="docs/screenshots/qwerty.png" width="24%" alt="26 键全拼">
  <img src="docs/screenshots/ink.png" width="24%" alt="混合手写识别和多音字读音">
  <img src="docs/screenshots/emoji.png" width="24%" alt="表情键盘">
</p>

## 安装与更新

支持 Android 8.0 及以上。应用不申请网络权限，所有词典和手写识别均在设备上运行。安装后无需下载额外资源。

| 发行包 | 适用设备 | 手写模式 |
| --- | --- | --- |
| **Full · arm64-v8a** | 大多数现代 Android 手机和平板 | 轻量、智能、混合 |
| **Full · x86_64** | 使用 x86_64 的设备或模拟器 | 轻量、智能、混合 |
| **Lite · 通用** | 不需要模型手写，或使用 32 位 Android 系统 | 轻量 |

从 [GitHub Releases](https://github.com/Whoks/Leve/releases/latest) 选择一份 APK。安装后打开「青叶输入法」，按照首页提示启用并切换，在试打框里试试。两个版本的拼音、英文、词库和手势功能一致。

青叶不在应用内检查更新。下载同一签名的新版本即可手动覆盖安装。Lite 和 Full 共用应用 ID，可在同一发行渠道切换。若从自行编译的版本换到正式版，请先[备份词库](DICTIONARIES.md#备份和换机)，再核对[签名与安装来源](SECURITY.md)。

## 输入与编辑

- **滑动光标**　在字母键区域左右滑动即可移动正文光标。想在选词前修改拼音，可在设置中另行开启「横滑移动拼音光标」。
- **滑删与恢复**　有未上屏拼音时，左滑退格键清空拼音。没有拼音时，左滑逐字删除正文，手指保持按下并向右回滑就能逐字恢复。停在边缘可连续删除或恢复。光标和删除的灵敏度可以分别调节。
- **九键与全键**　九键输入时，从左侧列表指定读音可缩小候选范围。工具栏的键盘按钮可切换中文九键、全拼、英文和手写。另有符号、表情和剪贴板面板。
- **词库与学习**　内置 Rime 袖珍简化字拼音的多字词、Unicode Unihan 读音与字频数据，以及青叶自编词表。支持自定义短语、自动学习、动态调频、候选置顶和本地备份。还可导入 TXT、Rime 拼音词表和常见 SCEL 文件。详见[词库说明](DICTIONARIES.md)。

## 手写识别

每次写一个汉字。选字后，拼音栏会显示读音，多音字可显示多个读音。Full 版可以直接点手写区右侧的模式按钮，用同一份笔迹比较候选。

| 模式 | 识别方式 |
| --- | --- |
| 轻量 | 按笔画位置和形状匹配模板，适合逐笔书写。Lite 默认使用此模式。 |
| 智能 | 用内置 PaddleOCR 模型识别整字形状，可以尝试连笔。 |
| 混合 | 合并两种结果并去重。Full 默认使用此模式。 |

Lite 选择智能或混合模式时会提示安装 Full。Full 加载模型失败时会提示并回退到轻量模式。

## 空闲拼音栏自定义

没有拼音或快捷粘贴提示时，键盘顶部这一行可以放时钟、统计，甚至养一只靠打字喂饱的电子宠物。

在「关于 → 空闲拼音栏」开启「显示自定义内容」，点选「统计」或「宠物」，选择居中并保存模板，就能得到下图的效果。截图中的数字是演示数据。

| 输入统计 | 电子宠物 |
| :---: | :---: |
| <img src="docs/screenshots/idle-stats.png" width="320" alt="空闲拼音栏显示今日、本周和累计输入数"> | <img src="docs/screenshots/idle-pet.png" width="320" alt="空闲拼音栏显示猫咪颜文字和饱腹值"> |
| 从开启后开始累计，上屏时增加 | 打字喂食，点按消耗饱腹值 |

模板支持左右分区、数字缩写、条件判断、随机选择、事件和持久化变量。可以从[模板示例](IDLE-TEMPLATES.md)开始修改。统计与变量保存在本机，模板无法读取输入正文。

## 从源码构建

准备 JDK 17、Android SDK Platform 35、Build Tools 35.0.0 和 Python 3.10 或更高版本。设置 `JAVA_HOME` 和 `ANDROID_HOME`。工程提供 Gradle Wrapper。首次构建通常需要联网获取工具和依赖。

只构建 Lite，无需 PaddleOCR、ONNX Runtime 或 PyYAML。

```sh
python tools/build_release.py lite
```

构建全部三个发行包还需要 curl 和 PyYAML。只构建 Full 时在最后一条命令后加 `full`。

```sh
python -m pip install PyYAML==6.0.3
python tools/build_release.py
```

脚本会准备词库、执行单元测试与 Lint，并检查生成的 APK。`build/unsigned/` 中的产物尚未签名，不能直接安装。想在自己的手机上试用，请按[构建与发布指南](docs/RELEASE.md)生成 Debug 包。

## 维护方式与许可

这是一个个人项目，开发方向和优先级由我自己的使用需求决定。目前不接收功能请求、常规问题工单或外部 PR。欢迎按许可证自行 fork，修改成适合自己的版本。

- [维护说明](CONTRIBUTING.md) · [隐私与数据](PRIVACY.md) · [安全说明](SECURITY.md)
- [构建、签名与发布](docs/RELEASE.md) · [第三方材料](docs/DEPENDENCIES.md)
- 自有代码采用 [GPL-3.0-only](COPYING)。第三方词表、笔画数据、图标、模型和运行库各自保留原许可。详见[许可与致谢](app/src/main/assets/THIRD_PARTY_NOTICES.txt)及 [Full 附加声明](app/src/full/assets/OCR-NOTICE.txt)。
