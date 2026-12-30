# 定时录音（Scheduled Recorder）

面向 **红米 K70 / 小米澎湃 OS（Android 14）** 的定制安卓录音软件。
核心能力：**按「工作日 / 非工作日 / 法定节假日 / 周末 / 自定义星期」自动在指定时间段开始、停止录音**，节假日与调休日期由用户自己维护。

> 包名 `com.yg.schrecorder`，应用名「定时录音」，minSdk 26（Android 8.0），targetSdk 34。

---

## 一、功能

| 功能 | 说明 |
| --- | --- |
| 多条录音规则 | 每条规则可单独启用/禁用、命名 |
| 适用日期 | 工作日（含调休上班日）、非工作日（周末+法定节假日）、法定节假日、周末、自定义星期 |
| 多个时间段 | 一条规则可包含多个时间段，例如 `09:00–10:00`、`14:00–15:30` |
| 特殊日期表 | 自行添加「法定节假日（非工作日）」或「调休上班日（工作日）」，未列出的日期按周一至周五=工作日、周六周日=周末判断 |
| 到点自动录 / 停 | 常驻前台服务每 10 秒检查一次 + AlarmManager 在切换点唤醒（双保险） |
| 录音格式 | AAC / m4a，44.1kHz，128kbps，单声道，保存到 `音乐/定时录音`（Android 10+） |
| 录音文件页 | 列表、播放、分享、删除 |
| 保活引导 | 一键跳转小米自启动、电池优化（无限制）、悬浮窗、应用详情 |
| 开机恢复 | 监听 `BOOT_COMPLETED`，尝试恢复服务（受 Android 14 限制，见下） |

### 规则示例

- 规则 A：适用「工作日」，时间段 `09:00–10:00`、`14:00–15:00` → 工作日（含调休上班日、排除法定节假日）这两个时段自动录音。
- 规则 B：适用「非工作日」，时间段 `10:00–11:00` → 周末和法定节假日自动录音。
- 规则 C：适用「自定义星期」，勾选「三、六」，时间段 `20:00–21:00`。

> 特殊日期表中标记为「法定节假日」的日期，会从「工作日」里剔除，并归入「非工作日 / 法定节假日」；
> 标记为「调休上班日」的日期，即使落在周六周日也按「工作日」处理。

---

## 二、GitHub 现有项目调研结论

做这个项目之前查过的同类开源项目：

| 项目 | 能做到 | 与本需求的差距 |
| --- | --- | --- |
| [ksf55401784/timed-recorder](https://github.com/ksf55401784/timed-recorder) | 多组定时、每天/工作日/周末重复、到点录固定时长（AlarmManager 唤醒 + 麦克风前台服务） | 只有「每天/工作日/周末」，没有法定节假日与调休概念，不能按时间段自动停止 |
| [zhangBHN/VadRecorder](https://github.com/zhangBHN/VadRecorder) / [AlexQlynn/VadRecorder-LocalShare](https://github.com/AlexQlynn/VadRecorder-LocalShare) | 多条定时任务（精确到秒）、按周重复或指定日期一次、开始/切段/停止三种动作；7×24 后台录音 + VAD | 定时以「星期 / 具体日期」为单位，没有「工作日 / 节假日」语义，也没有用户可维护的节假日+调休日历 |
| [ritesh270/scheduled-voice-recorder](https://github.com/ritesh270/scheduled-voice-recorder) | AlarmManager 每日定时的最小样例 | 仅每日重复，无日期类型，无自动停止 |
| [rczyfc/me-diary](https://github.com/rczyfc/me-diary) | 语音日记类应用 | 非定时录音方向 |

**结论**：没有找到「内置工作日/法定节假日/调休语义 + 用户自定义特殊日期 + 多时间段自动开始/停止」的现成录音应用，因此自研本项目；定时/前台服务/MediaRecorder 的实现思路参考了上面几个项目。

---

## 三、使用步骤（红米 K70）

1. 安装 APK，打开「定时录音」。
2. 允许 **麦克风**、**通知** 权限。
3. 点「特殊日期」，把当年的法定节假日、调休上班日加进去（可选，不加时只按周末判断）。
4. 点「＋ 新建规则」：填名称 → 选适用日期 → 添加时间段 → 保存。
5. 回到首页，点「开启定时录音」。会弹出一个常驻通知「定时录音运行中」。
6. 点「保活设置」，按提示在小米系统里设置：
   - 自启动：允许（MIUI 安全中心 → 自启动管理）
   - 省电策略：无限制（应用信息 → 省电策略）
   - 最近任务卡片下拉「锁定」本应用
   - 显示在其他应用上层：允许（可选项，提升 Android 14 后台唤醒成功率）
7. 锁屏等待到点即可自动录音；到时间段结束自动停止。

---

## 四、Android 14 / 小米的注意事项

- 本应用使用 `foregroundServiceType="microphone"` 的常驻前台服务。**Android 14 禁止从后台启动麦克风类型的前台服务**，所以：
  - 首次必须手动点「开启定时录音」；
  - 手机重启后若系统不允许自动拉起，打开一次 App 点「开启定时录音」即可（服务开启状态会保留，App 回到前台时会自动尝试重新拉起服务）。
- 小米系机型对后台管控较严：**自启动 + 省电无限制 + 锁定后台** 三项都设置后可靠性最高，否则可能被系统杀掉导致漏录。
- 录音在系统「来电」期间可能被系统打断，属正常现象。
- 时间段必须 `开始 < 结束`（最晚 23:59），暂不支持跨零点时段（例如 23:00–01:00）—— 可拆成两条规则（23:00–23:59 和 00:00–01:00）。
- Android 12+ 精确闹钟需要「闹钟和提醒」特殊权限；未授予时自动回退为 `setAndAllowWhileIdle`，另有 10 秒轮询兜底。

---

## 五、构建

本工程为标准的 Android Gradle 项目（Kotlin，AGP 8.7.3，Gradle 8.9，JDK 17）。

### 方式 A：Android Studio（推荐）

1. 安装 Android Studio（Ladybug 或更新版本），首次启动会自动装好 SDK 与 JDK 17。
2. 用 Android Studio 打开本目录 `scheduled-recorder`。
3. 等待 Gradle Sync 完成（首次会下载依赖）。
4. 菜单 **Build → Build App Bundle(s) / APK(s) → Build APK(s)**。
5. 产物在 `app/build/outputs/apk/debug/app-debug.apk`，传到手机安装即可。

> 项目里没有提交 `gradle-wrapper.jar`。如果 Android Studio 提示缺少 wrapper，可在
> **Settings → Build, Execution, Deployment → Build Tools → Gradle** 中把
> 「Gradle distribution」选为 *Local installation*（使用 Android Studio 自带的 Gradle），
> 或在项目根目录执行 `gradle wrapper --gradle-version 8.9` 生成 wrapper 后再同步。

命令行构建（本机已装 Gradle 8.9 + Android SDK + JDK 17）：

```bash
gradle :app:assembleDebug
```

### 方式 B：GitHub Actions 云端出包（不用装任何东西）

1. 在 GitHub 新建一个仓库，把本目录内容 push 上去。
2. 仓库的 **Actions** 页会运行 `Build APK` 工作流（`.github/workflows/build.yml`）。
3. 运行结束后在本次运行的 **Artifacts** 里下载 `scheduled-recorder-debug`，解压得到 `app-debug.apk`。

也可以手动在 Actions 页点 **Run workflow**。

### 方式 C：Windows 脚本

需要本机已装 JDK 17 + Gradle 8.9 + Android SDK，并设置 `JAVA_HOME`、`ANDROID_HOME`。
双击 `build.bat`，成功后会打印 APK 路径。

### 方式 D：在 GitHub Codespaces 终端里直接编译

把 `scheduled-recorder.zip` 上传到 Codespaces 根目录并解压后，在终端运行：

```bash
bash build-in-codespace.sh
```

脚本会自动装好 JDK 17、Android SDK（platform 34 / build-tools 34.0.0）、Gradle 8.9，
然后编译出 `app/build/outputs/apk/debug/app-debug.apk`。
在左侧文件树里对该文件右键 → 下载，即可拿到 APK。

---

## 六、工程结构

```
scheduled-recorder/
├─ app/src/main/
│  ├─ AndroidManifest.xml
│  ├─ java/com/yg/schrecorder/
│  │  ├─ data/        Models.kt（规则/特殊日期/录音元数据）、ScheduleStore.kt（SharedPreferences+JSON 持久化）
│  │  ├─ core/        ScheduleEngine.kt（是否该录、下次切换点）
│  │  ├─ service/     RecorderService.kt（前台服务+MediaRecorder）、AlarmScheduler/AlarmReceiver、BootReceiver
│  │  ├─ ui/          MainActivity、RuleEditActivity、SpecialDatesActivity、RecordsActivity、RuleAdapter
│  │  └─ util/        TimeUtil.kt
│  └─ res/            layout / values / drawable / mipmap / xml(file_paths)
├─ .github/workflows/build.yml
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
└─ build.bat
```

核心调度逻辑在 `core/ScheduleEngine.kt`，录音由 `service/RecorderService.kt` 执行：

- 服务每 10 秒读一次规则，`ScheduleEngine.currentRule()` 判断当前是否在某个启用规则的时间段内 → 决定开始/停止录音；
- 同时 `AlarmScheduler` 用 AlarmManager 在下一个开始/结束时间点唤醒服务；
- 声音用 `MediaRecorder`（AAC/m4a）；Android 10+ 写入 MediaStore 的 `Music/定时录音`，旧系统写入应用私有目录并通过 FileProvider 播放/分享。

---

## 七、权限

| 权限 | 用途 |
| --- | --- |
| `RECORD_AUDIO` | 录音（运行时申请） |
| `POST_NOTIFICATIONS` | 前台服务常驻通知（Android 13+ 运行时申请） |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | 常驻前台服务 |
| `RECEIVE_BOOT_COMPLETED` | 开机恢复 |
| `SCHEDULE_EXACT_ALARM` | 精确闹钟（可选） |
| `WAKE_LOCK` | 闹钟唤醒 |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | 引导「电池优化 → 无限制」 |
