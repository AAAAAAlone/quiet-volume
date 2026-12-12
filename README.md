# 音量调节助手·轻音 ｜ Quiet Volume Control

手机调到第一格还是太响？用 10%～100% 微调音量，保留原有音量键。免费，无广告，离线可用。

**[下载 Android 安装包 v1.1](https://github.com/AAAAAAlone/quiet-volume/releases/download/v1.1/Quiet-Volume-v1.1.apk)**　·　[版本说明](https://github.com/AAAAAAlone/quiet-volume/releases/tag/v1.1)　·　Android 15 及以上　·　[源码与构建](#build)

<p>
  <img src="images/cn.png" width="31%" alt="简体中文，媒体音量第一格，轻音设为 10%">
  <img src="images/tw.png" width="31%" alt="繁體中文，音量調整助手選擇 25%">
  <img src="images/en.png" width="31%" alt="Quiet Volume Control at 26 percent">
</p>

## 睡前听播客，把第一格再调轻一点

1. 下载上方 APK，在手机上点开安装。已安装轻音 v1.0 的用户可直接升级。
2. 把媒体音量调到第一格，打开轻音，选 **10%**，点「开启轻音」。
3. 切回音乐或视频应用，用手机音量键照常调节。想精细一点，回到轻音点 ＋ 或 −，每次改变一个百分点。
4. 想恢复原音量，先调低手机音量，再从通知栏或应用里点「关闭轻音」。

10% 会将每一格的音频信号幅度降到原来的十分之一。也可以直接选 25%、50% 或 100%。100% 保留原音量。实际听感因耳机和扬声器而异。

## 选择适合你的模式

- **全局模式**会调低经过系统混音的声音，闹钟和提示音也可能变轻。需要闹钟时，建议改用播放器模式或在睡前关闭轻音。
- **播放器模式**只处理支持音效会话的播放器。先开启轻音，再重新打开播放器。如果一直显示等待，可试试全局模式。
- 部分蓝牙设备、投屏和独占输出会绕过音效。切换设备、关闭应用或音效中断后，音量可能恢复，建议先把媒体音量调低。

## 隐私与权限

音量处理在手机上完成。轻音无需登录，不联网、不录音，不收集或分享个人数据。音量比例、模式和通知提示偏好保存在本机。通知用于查看运行状态和停止音效，前台服务用于切换到其他应用后继续调节。

<a id="build"></a>

## 源码与构建

[界面与音量处理](app/src/main/java/cn/quiet/volume) · [图标与多语言文案](app/src/main/res) · [音量测试](tests/GainTest.java) · [构建脚本](build.sh)

轻音用 Android 的 `DynamicsProcessing` 调节输入增益。想看 10% 为什么对应 −20 dB，可以从 [Gain.java](app/src/main/java/cn/quiet/volume/Gain.java) 读起。

在 macOS 或 Linux 上准备 JDK 17、Android SDK Platform 36、Build Tools 36.1.0、Bash、zip 和 OpenSSL。将 `JAVA_HOME` 指向 JDK 17，`ANDROID_HOME` 指向 SDK，在仓库根目录运行

```bash
./build.sh
```

脚本先测试 10% 到 100% 的 91 档音量及上下限，再生成并验证本地测试包 `build/Quiet-Volume-test.apk`。每次运行都使用新的临时签名，建议在干净的 Android 15 或更高版本模拟器上测试。日常使用或覆盖升级请下载上方正式版。

## 音量調整助手·輕音

手機音量調到第一格還是太大？選 10%，點「開啟輕音」，再用音量鍵微調。免費、無廣告，支援離線使用。全域模式也可能降低鬧鐘音量，睡前可關閉輕音或使用播放器模式。

## Quiet Volume Control for Android

Still too loud at the lowest volume setting? Start at the first media step, select **10%** and tap **Start**. Keep using the phone’s volume keys, or adjust the scale one percentage point at a time. Free, offline and ad-free. Android 15 or later.

Global mode can also quiet alarms and notifications. Use Player mode with compatible apps or stop the effect before sleep. Turn down media volume before changing routes or stopping the effect. Some Bluetooth and casting outputs bypass audio effects.

[Download the signed APK](https://github.com/AAAAAAlone/quiet-volume/releases/download/v1.1/Quiet-Volume-v1.1.apk) · [Source and local build](#build)
