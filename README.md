# 风铃工作室 Android App

风铃工作室官网的安卓客户端。用原生 Android（Java）写的外壳，内部用 WebView 加载官网；在网页之外增加了原生启动页、底部导航、主题同步、B站 App 跳转、下拉刷新和版本更新检查。

## 功能

- 原生启动页
- 底部 7 标签导航（首页 / 介绍 / 团队 / 业务 / 历程 / 联系 / 小说）
- 状态栏、导航栏、底部标签栏跟随网页深浅色主题变化
- 点击成员的 B站主页时优先拉起哔哩哔哩 App（未安装则提示「取消 / 打开网页版」）
- 下拉刷新（顶部下拉，显示「下拉刷新 / 松开刷新 / 刷新中」提示）
- 「小说」标签在应用内打开独立的风铃小说网站，其他标签仍回到官网对应页面
- 启动自动检查更新（读取官网 `version.json`），「历程」页可手动检查
- 更新时在 App 内用 DownloadManager 后台下载 APK，下载完成后弹出安装提示（用户点一下进入系统安装）
- App 专属的更新日志（只影响 App 内展示，不修改网站）
- 断网错误页与「重新加载」
- 外部链接交给系统浏览器打开

## 环境要求

- JDK 17
- Android SDK：`build-tools`（含 d8、apksigner）、`platforms/android-34`
- 不需要 Gradle

### 构建

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh
```

输出：`dist/fengling-studio-1.6.4.apk`

> 说明：脚本使用 `aapt2`（Android SDK 自带版本仅提供 Linux x86_64 预编译）。如果在 ARM64 设备（例如手机上的 Termux）构建，可以用 Termux 的 `aapt2` 包，并通过 `AAPT2` 环境变量指定路径，同时设置 `LD_LIBRARY_PATH`。

### 签名

仓库**不包含签名密钥**，`build.sh` 第一次运行会生成一把测试用的 `keystore.jks`（默认密码 `fengling`，仅用于本地测试/自用分发）。正式发布请替换成自己的密钥并妥善保管，否则后续版本无法覆盖安装。`keystore.jks` 已在 `.gitignore` 中。

## 更新机制

App 启动时会请求：

```
https://fengling-studio.surge.sh/version.json
```

格式：

```json
{
  "version": "1.6.4",
  "url": "https://fengling-studio.surge.sh/app/",
  "apk": "https://fengling-studio.surge.sh/app/fengling-studio-1.6.4.apk",
  "notes": "更新说明"
}
```

- `version` 大于当前 App 版本时弹窗提示更新
- 同一版本只提示一次
- App 会优先使用 `apk` 字段在后台下载安装包；旧版 App 不使用该字段，会改为打开 `url`
- 首次使用需要用户在系统设置里允许「安装未知应用」；之后下载完成只需点「安装」
- 发新版流程：改 `AndroidManifest.xml` 的 `versionName`/`versionCode` → 构建 → 把 APK 上传到官网 `/app/`（覆盖 `fengling-studio.apk`）→ 更新 `version.json`（含 `apk` 字段）

## 隐私

App 不包含统计或广告 SDK，不收集用户数据，不申请除网络外的权限。网页内容来自官网；B站 Cookie 等敏感信息不在 App 内。

## 开源协议

[MIT](LICENSE)
