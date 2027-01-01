<p align="center"><img src="Leve-icon.svg" width="96" alt="青叶"></p>

# 青叶输入法 · Leve

一款轻量离线的 Android 中文输入法。 源于作者对搜狗输入法部分交互习惯的偏好，希望在开源、离线和高度可自定义的前提下，保留熟悉的输入体验。

偏重九键拼音与光标的滑动控制体验，辅以26 键中英文，手写输入，表情符号键盘等输入模式，以一个输入法覆盖日用输入需求。

<p align="center">
  <img src="docs/screenshots/nine.png" width="24%" alt="九键拼音">
  <img src="docs/screenshots/qwerty.png" width="24%" alt="全键拼音">
  <img src="docs/screenshots/ink.png" width="24%" alt="手写输入">
  <img src="docs/screenshots/emoji.png" width="24%" alt="表情键盘">
</p>


## 运行要求

最低 Android 8.0。

## 安装与更新

应用不申请网络权限，所有词典和手写识别均在设备上运行。安装后无需下载额外资源。

| 发行包 | 适用设备 | 手写模式 |
| --- | --- | --- |
| **Full · arm64-v8a** | 大多数现代 Android 手机和平板 | 轻量、智能、混合 |
| **Full · x86_64** | 使用 x86_64 的设备或模拟器 | 轻量、智能、混合 |
| **Lite · 通用** | 不需要模型手写，或使用 32 位 Android 系统 | 轻量 |

从 [GitHub Releases](https://github.com/Whoks/Leve/releases/latest) 选择一份 APK。安装后打开「青叶输入法」，按照首页提示启用并切换，在试打框里试试。两个版本的拼音、英文、词库和手势功能一致。

青叶不在应用内检查更新。下载同一签名的新版本即可手动覆盖安装。Lite 和 Full 共用应用 ID，可在同一发行渠道切换。若从自行编译的版本换到正式版，请先[备份词库](DICTIONARIES.md#备份和换机)，再核对[签名与安装来源](SECURITY.md)。

## 输入与编辑
- 在在键盘的字母键区域（而非只有空格键）上左右滑动就能移动光标。
- 退格键按住左滑即可逐字删除内容，保持手指不松开往右滑就能逐字恢复。停留在边缘可连续删除或恢复。
- 正文光标和退格手势可分别调节。
- 中文九键、全拼和英文补全。九键输入时可从左侧列表选定精确读音，缩小候选范围。
- 支持自定义短语、自动学习、候选置顶、调频、本地词库备份。可导入 TXT、Rime 拼音词表和常见 SCEL 文件。详见[词库说明](DICTIONARIES.md)。

## 手写识别

| 模式 | 识别方法 |
| --- | --- |
| 轻量 | 按笔画位置和形状匹配模板，适合逐笔书写 |
| 智能 | 将整字笔迹栅格化，交给本地 PaddleOCR 模型，支持尝试连笔 |
| 混合 | 默认选项，合并两种结果并去重 |

每次识别一个汉字。智能模式使用文字行识别模型。模型加载失败时会提示并回退到轻量模式。
全量版内置PaddleOCR ，Lite 版不包含神经网络手写识别模型，其他功能与 Full 版一致。

## 空闲拼音栏自定义
 可显示自定义文本。通过模板语言支持普通文字、变量、函数嵌套、条件判断、随机选择、事件和持久化状态，能够实现时钟、输入统计等进阶内容的常驻显示。详见[模板语法](IDLE-TEMPLATES.md)。

在「关于 → 空闲拼音栏」开启「显示自定义内容」，点选「统计」或「宠物」，选择居中并保存模板，就能得到下图的效果。截图中的数字是演示数据。

| 输入统计 | 电子宠物 |
| :---: | :---: |
| <img src="docs/screenshots/idle-stats.png" width="320" alt="空闲拼音栏显示今日、本周和累计输入数"> | <img src="docs/screenshots/idle-pet.png" width="320" alt="空闲拼音栏显示猫咪颜文字和饱腹值"> |
| 从开启后开始累计，上屏时增加 | 打字喂食，点按消耗饱腹值 |

## 构建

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

内置中文词库基于 Rime 袖珍简化字拼音、Unicode Unihan 读音与字频数据，以及 Leve 自有补充词表构建，支持动态调频、自动学习和外部词库导入。所有词典均在本地运行。

## 维护方式与许可

这是个人维护的项目，开发方向和优先级由维护者的使用需求决定。暂时恕不接受功能请求和外部 PR，欢迎按许可证自行 fork。详见[维护说明](CONTRIBUTING.md)。

- [隐私与数据](PRIVACY.md) · [安全说明](SECURITY.md)
- [构建、验证与发布清单](docs/RELEASE.md) · [第三方材料](docs/DEPENDENCIES.md)
- 自有代码采用 [GPL-3.0-only](COPYING)。第三方字体数据、词表、模型和运行库保留各自许可，详见[许可与致谢](app/src/main/assets/THIRD_PARTY_NOTICES.txt)。
- [Full 附加声明](app/src/full/assets/OCR-NOTICE.txt)
