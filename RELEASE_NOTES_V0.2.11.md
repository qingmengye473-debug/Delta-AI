# Delta AI V0.2.11 — CI 构建契约验收

## 本轮改动
- 版本号更新为 0.2.11，versionCode 更新为 11。
- 新增 GitHub Actions 工作流契约检查，验证 Java 17、Android SDK 35、Gradle 8.11.1、先源码验证后 APK 构建、APK artifact 上传和缺失失败策略。
- 将 CI 契约检查纳入统一源码验证入口。

## 验证边界
- 源码检查不等于 Android 编译。
- 本轮没有 Gradle Wrapper、Gradle 可执行文件或 Android SDK，未执行 assembleDebug，未生成 APK。
- 真机及 HyperOS 测试仍待执行。
