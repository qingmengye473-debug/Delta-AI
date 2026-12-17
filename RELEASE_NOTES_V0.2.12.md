# Delta AI V0.2.12 — Android 构建交接与验证复核

## 本轮实际改动
- 版本号更新为 0.2.12，versionCode 更新为 12。
- 新增 Android Studio / GitHub Actions 构建交接说明，明确构建步骤、Artifact 路径和手机安装验收步骤。
- 更新发布元数据检查器，使其验证本版本号与 versionCode。
- 复核 V0.2.11 工程的源码检查。

## 验证结果
- 已分别执行并通过价格比较、CSV、文本解析、扫描状态机、OCR Stub、设置目录、SQLite schema、价格记忆接线、OCR 接线、交易行 UI、SAF、采集生命周期、设备适配、版本元数据和 CI 契约检查。
- OCR Stub 只验证模拟 ML Kit API 的回调，不等同真实 OCR。
- 本轮没有 Android SDK、Gradle 或 Gradle Wrapper，未执行 assembleDebug，未生成 APK，未进行真机测试。
- 统一 verify_all.sh 在执行窗口内未完整结束；各组件检查分开运行并验证。
