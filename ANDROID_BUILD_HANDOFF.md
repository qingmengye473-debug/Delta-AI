# Android APK 构建交接（V0.2.12）

## 工程要求
- JDK 17
- Android SDK Platform 35、Build Tools 35.0.0
- Android Gradle Plugin 8.9.2
- Gradle 8.11.1
- 项目根目录包含 `settings.gradle.kts`，应用模块为 `:app`

## GitHub Actions 构建
1. 将此 ZIP 解压后，把 `delta211`（本包根目录下工程目录）中的**全部内容**上传到 GitHub 仓库根目录。不要只上传 `app/`。
2. 默认分支使用 `main`。
3. 打开仓库的 **Actions**，选择 **Build Delta AI APK**。
4. 选择 **Run workflow**，分支选 `main`，执行。也可以向 `main` 推送提交自动触发。
5. 必须等待工作流绿色完成；红色失败时先打开失败步骤，保存完整 Gradle 日志，不要把源码检查通过当作构建成功。
6. 成功后打开该次运行页面底部 **Artifacts**，下载 `DeltaAI-debug-apk`，解压得到 `app-debug.apk`。Artifact 保留 14 天。

## Android Studio 本地构建
1. 用 Android Studio 打开包含 `settings.gradle.kts` 的工程根目录。
2. 配置 JDK 17，等待 Gradle Sync 完成。
3. 安装 Android SDK Platform 35 与 Build Tools 35.0.0。
4. 在 Terminal 执行 `gradle assembleDebug`。
5. 只有命令成功且文件存在时，APK 才位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 手机安装验收
1. 将 APK 传到 Redmi Note 13 Pro，安装前确认 Android 来源安装权限。
2. 首次打开先检查设置开关及依赖提示；不要为了测试随意开启所有模块。
3. 测试屏幕采集时由用户主动发起 MediaProjection 授权。系统停止授权或应用点击停止后，确认通知消失、采集停止。
4. 在允许的交易行界面测试 OCR 预览；确认候选价格前不得自动写入价格记忆。
5. 记录 HyperOS 版本、设备 RAM、应用版本、构建日志和问题截图。当前设备 SKU（4G/5G）与 RAM 未经确认，不据此预设性能参数。

## 交付边界
- 当前工作流构建配置已做静态检查，但本轮没有远程 GitHub Actions 执行结果。
- OCR Stub 不代表真实 ML Kit 识别质量。
- 未取得绿色构建记录和 APK 文件前，状态必须保持“APK 未生成/未验证”。
