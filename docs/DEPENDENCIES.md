# 第三方材料与重建

自有代码采用 GPL-3.0-only。下表中的数据和二进制组件各自保留原许可。应用内随附的[声明和许可全文目录](../app/src/main/assets/)以及 [Full 专用声明](../app/src/full/assets/)按版本随 APK 提供。

| 材料 | 用途与来源 | 处理方式 |
| --- | --- | --- |
| [Rime 袖珍简化字拼音](https://github.com/rime/rime-pinyin-simp/tree/615f87326eb3a03bc529c1e0c63b2f6bd30fa456) | Apache-2.0，源自 Android Pinyin IME | 从[固定版本词典](../upstream/rime-pinyin-simp/)提取多字词并重建拼音和九键索引，见[修改记录](../app/src/main/assets/PinyinSimp-NOTICE.txt) |
| [PaddleOCR PP-OCRv5 mobile rec](https://huggingface.co/PaddlePaddle/PP-OCRv5_mobile_rec_onnx/tree/ed152b8b495f84de93cda5709d768548a9127622) | Apache-2.0，仅 Full 用于整字图像识别 | 准备脚本下载原始 ONNX 权重和配置，按 CTC 类别顺序生成索引 |
| [ONNX Runtime Android 1.22.0](https://github.com/microsoft/onnxruntime/tree/v1.22.0) | MIT，含第三方声明 | 从 Maven Central 下载 AAR，仅 Full 包含与目标架构匹配的 arm64-v8a 或 x86_64 原生库 |
| [Make Me a Hanzi](https://github.com/skishore/makemeahanzi) | Arphic Public License，轻量识别 | 仅取 graphics.txt，用 ink.py 生成独立笔迹数据，保留原料、许可及生成工具 |
| [Unihan 16](https://www.unicode.org/Public/16.0.0/ucd/Unihan.zip) 与 [CLDR 47](https://github.com/unicode-org/cldr/tree/release-47/common/annotations) | Unicode License v3，读音与符号搜索 | 原始文件在 upstream，转换所得非官方数据 |
| [SCOWL 2020.12.07](https://deb.debian.org/debian/pool/main/s/scowl/) | 英文词表，各部分许可见源包 | english.py 过滤并同时生成署名文件 |
| [OpenCC 1.1.9](https://github.com/BYVoid/OpenCC/tree/ver.1.1.9) | Apache-2.0，简繁转换 | STCharacters 与 STPhrases，保留作者和 NOTICE |
| [Material Icons](https://github.com/google/material-design-icons) | Apache-2.0，工具栏 | 见 upstream/Material-sources.txt |

## 词库与离线资源

两个版本共用同一份中文词库。原始词典、AUTHORS、LICENSE 和 AOSP-NOTICE 在 upstream/rime-pinyin-simp，准备脚本校验它们的 SHA-256。单字使用 Unihan 读音和对应频次，多字词与[项目补充词表](../upstream/basic.tsv)合并。保留 [Android 版权声明](../app/src/main/assets/PinyinSimp-AOSP-NOTICE.txt)和 [Apache-2.0 许可全文](../app/src/main/assets/Apache-2.0.txt)。

构建 Full 时，[准备脚本](../tools/prepare.py)还会校验模型、配置、索引与运行库的 SHA-256。缓存位于 build/inputs，可将相同版本的三个文件预置到此处。首次构建还需获取 Gradle 和 Android 依赖。应用运行时不下载模型。

升级时应同步核查模型卡、运行库第三方声明、数据修改说明及再分发条件。权重的许可标注不能代替对全部训练材料来源的核实。项目不附带用户导入的词典，也没有将外部词库统一改授 GPL。
