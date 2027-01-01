# 构建、验证与发布

## 本地开发

在仓库根目录执行。使用 JDK 17、Android SDK Platform 35、Build Tools 35.0.0、Python 3.10+。配置 `JAVA_HOME` 和 `ANDROID_HOME`。Windows PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。Android Studio 用户也要在首次构建前执行相应的数据准备脚本。

### Lite

```sh
python tools/prepare.py lite
./gradlew :app:testLiteDebugUnitTest :app:lintLiteDebug :app:assembleLiteDebug
python tools/verify_package.py --edition lite
```

产物为 `app/build/outputs/apk/lite/debug/app-lite-debug.apk`。Lite 不下载模型或运行库，无需安装 PyYAML。

### Full

准备好 curl，并执行

```sh
python -m pip install PyYAML==6.0.3
python tools/prepare.py full
./gradlew -PfullAbi=arm64-v8a :app:testFullDebugUnitTest :app:lintFullDebug :app:assembleFullDebug
python tools/verify_package.py --edition full --abi arm64-v8a
```

产物为 `app/build/outputs/apk/full/debug/app-full-debug.apk`。在 x86_64 模拟器上测试时，把构建与检查命令中的 `arm64-v8a` 都换成 `x86_64`。单独执行 Gradle 时两种架构会写入相同路径，切换前先保存上一份产物。

Debug 使用本机调试签名。与已安装的正式包签名不同，建议在独立测试设备上安装，或先按[分支说明](../CONTRIBUTING.md)更换应用 ID。

## 发布前验证

1. 在 `app/build.gradle.kts` 确认 `versionName`，每次新发行递增 `versionCode`。三个包使用同一版本编号。稳定版发布前移除候选版本后缀，并检查应用内署名版本。
2. 运行 `python tools/build_release.py`。脚本分别准备数据、执行 Debug 单元测试和 Lint、生成未签名 Release 包并检查权限、架构、资源和许可。仅构建一种版本可追加 `lite` 或 `full`。测试和 Lint 报告位于 `app/build/reports/`。
3. 在专用模拟器上执行 `./gradlew :app:connectedLiteDebugAndroidTest` 或 `./gradlew -PfullAbi=x86_64 :app:connectedFullDebugAndroidTest`。测试会切换输入法并写入测试数据。另在 ARM64 设备验证断网冷启动、三键导航、手势、词库备份与恢复、密码框，以及手写模式切换和连笔候选。
4. 在干净的源码目录复查依赖和[第三方许可](DEPENDENCIES.md)。确认没有本机配置、签名私钥、个人输入记录或未授权词库。核对模板截图只含演示数据。

[自动检查工作流](../.github/workflows/android.yml)在推送至 main 或手动触发时验证 Lite 和两种 Full 架构的 Debug 构建。它不读取发行密钥，也不会上传 APK。

## 签名和交付

`build/unsigned/` 中有三份待签名文件。签名前确认构建来源可信，签名后不要再修改 APK。密钥及密码保存在仓库外。独立发行者使用自己的私钥。以下示例假定 Android Build Tools 已加入 PATH，密码由签名工具交互读取。

```sh
apksigner sign --ks /path/to/release.p12 --ks-key-alias leve-release --out Leve-lite.apk build/unsigned/Leve-lite-universal-unsigned.apk
apksigner verify --verbose --print-certs Leve-lite.apk
python tools/verify_package.py Leve-lite.apk --edition lite
```

两个 Full 包同样使用该证书签名，分别核对以下文件。每个包都要执行 `apksigner verify --verbose --print-certs`。

| 未签名文件 | 签名后示例文件名 | verify_package.py 附加参数 |
| --- | --- | --- |
| Leve-lite-universal-unsigned.apk | Leve-lite.apk | `--edition lite` |
| Leve-full-arm64-v8a-unsigned.apk | Leve-full-arm64-v8a.apk | `--edition full --abi arm64-v8a` |
| Leve-full-x86_64-unsigned.apk | Leve-full-x86_64.apk | `--edition full --abi x86_64` |

- 比对[发行证书指纹](../SECURITY.md)，测试首次安装、从旧版升级和同签名 Lite 与 Full 互换。
- 对**签名后的文件**生成 SHA-256 校验值。在 Releases 提供 APK、校验值、变更说明以及同一版本的完整对应源码和构建材料。
- 私钥和恢复密码应分开离线备份。保留上一版 APK 供升级测试使用。
