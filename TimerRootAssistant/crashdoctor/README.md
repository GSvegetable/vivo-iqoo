# GsRoot Crash Doctor

独立于 GsRoot 主应用的 Android 崩溃诊断器。

## 当前功能
- Shizuku 授权后启动 Logcat 实时采集（main / system / crash buffers）。
- 采集启动后自动打开已安装的 GsRoot；复现崩溃后返回并停止采集。
- 导入 Android bugreport ZIP 或 TXT / LOG 文件。
- 本地识别 Java FATAL EXCEPTION、Native fatal signal、ANR、tombstone 等线索。
- 导出包含异常上下文和原始日志的 TXT 报告。
- 日志不自动上传网络。

## 限制与隐私
普通 Android 应用无法无授权读取其他应用或全系统的完整 Logcat。实时采集需要 Shizuku 服务已启动，且用户明确授予本工具权限。日志可能包含其他应用或系统的敏感内容；分享前请检查报告。ZIP 导入只提取其中的文本日志文件。

## 构建
在 TimerRootAssistant 目录执行：gradle :crashdoctor:assembleDebug

APK 输出：crashdoctor/build/outputs/apk/debug/crashdoctor-debug.apk
