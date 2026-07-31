# 同频 Tongpin Live

同频是一款只面向两个人使用的 Android 实时陪伴应用：双方可以在明确授权后查看对方当前使用的 App、双设备状态、电量、充电状态、在线时间和位置地图。

![同频首页预览](docs/assets/home-preview.svg)

## 功能

- 实时播报前台 App、锁屏和亮屏状态
- 双设备状态：手机/平板、电量、充电、最后在线时间
- 位置共享与地图查看，支持缩放、回中、刷新定位和按需显示路线
- 一次性配对码，配对关系由双方确认
- 私密 App 列表：只播报“打开了私密 App”
- 24 小时状态与位置历史
- Android Compose 前端和 Node.js/WebSocket 服务端

## 项目结构

```text
android/    Android 客户端（Kotlin + Jetpack Compose）
server/     Node.js HTTP + WebSocket 服务端
deploy/     Linux systemd/nginx 部署模板
docs/       开源说明和视觉预览
```

## 本地运行服务端

需要 Node.js 16+。在 `server` 目录执行：

```bash
npm install
set PAIRING_PEPPER=replace-with-a-random-secret-at-least-24-characters
npm start
```

Windows PowerShell 使用 `$env:PAIRING_PEPPER="..."` 设置环境变量。

Linux/macOS 可使用：

```bash
PAIRING_PEPPER="$(openssl rand -hex 32)" npm start
```

服务端默认监听 `127.0.0.1:18443`，健康检查地址为 `/tongpin/health`。生产环境请使用 HTTPS/WSS，并把 `PAIRING_PEPPER` 放在环境变量或 systemd EnvironmentFile 中，不要提交到 Git。

## 构建 Android

项目使用 Android Studio/Gradle，要求 JDK 17、Android SDK 34。由于不同部署环境的服务器地址不同，构建时通过 Gradle 属性传入：

```powershell
cd android
..\.tools\gradle-8.7\bin\gradle.bat lintDebug assembleDebug `
  -PtongpinServerBaseUrl="https://your-domain.example/tongpin" --no-daemon
```

如果服务端使用自签名证书，需要同步替换 `android/app/src/main/res/raw/tongpin_server.crt` 和 `network_security_config.xml` 中的域名配置。公开部署建议使用受信任的正式证书。

## 部署

`deploy/` 提供 systemd 和 nginx 模板。部署前请修改 `nginx.conf` 中的域名、证书路径和反向代理配置，并自行生成唯一的 `PAIRING_PEPPER`。不要把服务器私钥、数据库文件或线上环境变量上传到 GitHub。

## 隐私边界

该项目只应在双方知情并同意的情况下使用。Android 的前台 App 读取依赖用户手动开启 Accessibility Service，位置共享依赖系统定位权限和前台服务；项目不包含隐藏运行、绕过权限或偷偷定位逻辑。

## 测试

```bash
cd server
npm test
npm run test:sqlite
```

`npm run test:sqlite` 需要系统中可执行的 `sqlite3` 命令；没有该命令时可先运行不依赖 SQLite CLI 的 `npm test`。

远程 HTTPS/WSS 测试不会默认指向任何生产服务器，需要显式设置 `TONGPIN_REMOTE_BASE` 后再运行：

```powershell
$env:TONGPIN_REMOTE_BASE = "https://your-domain.example/tongpin"
npm run test:remote
```
