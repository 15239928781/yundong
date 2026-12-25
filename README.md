# 跃动 · 运动监测 App（第一版）

这是「跃动」的第一版可调试实现，按需求文档中的 P0 主流程来做，并补上了若干容易落地的 P1 能力。界面语言为简体中文，视觉风格对齐原型：深绿 + 亮绿，运动中和暂停页使用深色界面，底部导航为「首页、记录、运动、统计、我的」，中间「运动」是主按钮。

本仓库包含：

- `android/`：原生 Android 应用，语言为 Kotlin
- `backend/`：Java 后端，提供运动记录、目标、个人资料等 REST 接口
- `sql/`：MySQL 建库建表脚本和示例数据
- `dist/yuedong-debug.apk`：已编译好的调试安装包，试用时不必安装 Android Studio

文档和原型里的姓名、日期、运动数据都是示例。`sql/seed.sql` 写入的也是示例数据，并用 `sample_data = 1` 标记。

## 你需要准备什么

在自己的 Windows 电脑上：

1. MySQL 8.x
2. JDK 17 或更高版本，命令行能运行 `java -version`
3. 一部 Android 8.0 及以上的手机
4. 手机和电脑连接同一个 Wi-Fi

后端默认监听 `0.0.0.0:8080`，数据库名是 `yuedong`。

## 1. 创建 MySQL 数据库

用管理员账号登录 MySQL 后执行：

```bat
mysql -u root -p < sql\init-local.sql
mysql -u root -p < sql\schema.sql
mysql -u root -p < sql\seed.sql
```

`init-local.sql` 会创建本地调试账号：

- 用户名：`yuedong`
- 密码：`yuedong_dev`
- 数据库：`yuedong`

这组账号只用于本机调试，不要放到公网。

如果只想建空库、不导入示例数据，执行前两个脚本即可。后端第一次启动时，如果库是空的，也会自动建表，并在没有任何用户时写入同一份示例数据。

## 2. 在 Windows 上启动 Java 后端

先确认 MySQL 已启动，并且 `backend/src/main/resources/application.properties` 里的地址、库名、用户名、密码与本机一致。默认值就是：

- 主机：`127.0.0.1`
- 端口：`3306`
- 数据库：`yuedong`
- 用户：`yuedong`
- 密码：`yuedong_dev`

然后在仓库根目录执行：

```bat
cd backend
start.bat
```

`start.bat` 会在缺少 jar 时自动编译，然后启动服务。看到类似 `Tomcat started on port 8080` 即表示成功。

也可以手动编译：

```bat
cd backend
mvnw.cmd -DskipTests package
java -jar target\yuedong-server.jar
```

本机检查：

```bat
curl http://127.0.0.1:8080/api/health
```

正常时会返回 `ok: true`，数据库名为 `yuedong`。

如果 Windows 防火墙拦截了 8080 端口，需要允许 Java 或该端口的入站访问，否则手机连不上电脑。

## 3. 安装 APK

调试包位置：

```text
dist/yuedong-debug.apk
```

把这个文件发到手机后直接安装。若系统提示“未知来源”，按手机自己的安装提示允许本次安装即可。

如果要自己重新编译，电脑需要 Android SDK，并设置 `ANDROID_HOME`。在 `android` 目录执行：

```bat
gradlew.bat assembleDebug
```

生成的文件在：

```text
android\app\build\outputs\apk\debug\app-debug.apk
```

重新编译不是试用所必需的。

## 4. 让手机连上电脑后端

1. 在电脑上查看局域网 IP，例如 `ipconfig` 里的 IPv4 地址，常见形式是 `192.168.x.x`。
2. 确认后端已经启动，并且手机浏览器能打开 `http://电脑IP:8080/api/health`。
3. 打开 App，进入「我的」→「设置」。
4. 填写服务器地址，例如 `http://192.168.1.8:8080`，不要填 `127.0.0.1`。手机上的 `127.0.0.1` 指的是手机自己。
5. 点「测试连接」。成功后再到「我的」里点「数据同步」。

没有填写服务器，或者电脑暂时连不上时，运动记录仍会保存在手机本地。后端恢复后，再手动同步即可。

App 使用设备号识别用户，第一版没有做手机号登录。每台手机第一次打开时会生成本地设备号。

## 5. 建议的真机调试顺序

1. 首次打开后进入首页。
2. 点底部中间的「运动」，选择户外跑步、室内跑步、步行、骑行或徒步。
3. 室内调试时，打开「模拟定位（仅调试）」。这个开关会明确标明轨迹不是真实 GPS。
4. 开始后会先倒计时 3 秒，再进入深色的运动中页面。
5. 点暂停，再长按「结束」约 1.5 秒。
6. 查看总结、历史记录、详情轨迹、统计和目标页。

户外真实记录需要授予定位权限。如果拒绝定位，App 会说明原因，并允许改用室内跑步。室内距离按步数和步幅估算，并标注为估算值。

没有心率设备时，心率显示 `--`，不会编造心率数字。

## 接口摘要

请求除健康检查外，都需要请求头 `X-Device-Id`。

- `GET /api/health`
- `GET/PUT /api/profile`
- `GET/PUT /api/goals`
- `GET/POST /api/workouts`
- `GET/DELETE /api/workouts/{id}`
- `GET /api/stats?period=week|month|year|all`
- `GET/POST /api/sync`
- `PUT /api/steps`
- `DELETE /api/data`

## 和完整需求文档相比，这一版还缺什么

这一版优先保证能在真机上跑通主流程，下面这些还没有按完整 PRD 做完：

- 锁屏后长时间后台记录依赖 Android 前台服务和厂商后台策略。已经做了前台服务和常驻通知，但不同手机的省电限制仍可能导致记录中断，需要在目标机型上实测。
- 没有接入真实地图 SDK。轨迹画在示意底图上，能看路线形状和起终点，但不是高德、百度或其他合规地图。
- 没有接入蓝牙心率设备，也没有接入系统健康平台。
- 没有做手机号验证码登录、第三方登录和正式账号体系。
- 语音播报已接系统中文 TTS，但播报文案和间隔还比较简单。
- 久坐提醒目前只保存开关，没有做持续的后台活动检测。
- 分享目前是文字分享，还没有生成带轨迹的分享图片。
- 轨迹过滤只做了精度和跳点的基础处理，还没有完整的漂移平滑。
- 单位切换、帮助反馈、日历视图等后续项还没有做完。
- 后端当前按本地调试设计，使用设备号识别用户，没有上线级鉴权和 HTTPS。

## 目录

```text
android/     Android 工程
backend/     Java 后端
sql/         MySQL 脚本
dist/        调试 APK
```
