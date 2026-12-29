<p align="center"><a href="https://ferhas.github.io/bandlite/zh/"><img src="docs/img/social-zh.png" alt="简单手环 BandLite，华为手环的极简开源应用" width="100%"></a></p>

[English](README.md) · **中文** · [日本語](README.ja.md)

# 简单手环 BandLite

简单手环是给华为手环和荣耀手环用的开源安卓应用。它用特别大的字显示心率、睡眠和步数，其他功能一概不放。不用华为账号，没有广告，也没有联网权限。

[官网](https://ferhas.github.io/bandlite/zh/) · [下载](https://github.com/ferhas/bandlite/releases) · [反馈问题](https://github.com/ferhas/bandlite/issues)


<p align="center">
  <img src="docs/img/zh-today.webp" width="31%" alt="今天页：24 小时表盘，显示心率和睡眠">
  <img src="docs/img/zh-details.webp" width="31%" alt="大字显示的睡眠分段和步数">
  <img src="docs/img/zh-trends.webp" width="31%" alt="趋势页：近 7 天的心率">
</p>

## 有什么功能

- **今天：** 一个 24 小时的表盘，外圈是心率，弧线是睡眠时段，正中间是最近一次心率。下面是睡眠分段和步数。
- **趋势：** 近 7 天或近 30 天的平均、最高和最低。
- **设置：** 步数目标、自动同步、睡眠监测、抬手亮屏、全天测心率。
- **备份：** 所有数据可以导出成 zip 文件，也可以导入 Gadgetbridge 的备份。
- **看得清：** 关键数字特别大，系统字体放大到两倍版式也不乱，图表带读屏说明，深色和浅色界面都有。
- **语言：** 中文、英文、日文。

来电和消息提醒、天气、定位、云同步都没有。

## 隐私

数据只存在你的手机里。应用不申请安卓的联网权限，无法通过网络传出任何内容。可以在[清单文件](app/src/main/AndroidManifest.xml)里核对。

## 支持的手环

蓝牙连接部分原样来自 Gadgetbridge 2026.11.1，能识别这些型号：

- **华为手环：** 2 Pro、3 Pro、4 Pro、6、7、8、9、10、11、11 Pro
- **荣耀手环：** 3、4、5、6、7、9、10

简单手环在华为手环 8 上测试过。用的是其他型号，欢迎[告诉我们效果](https://github.com/ferhas/bandlite/issues)。Gadgetbridge 支持的其他设备也可能连得上，但设置页里的手环开关是为华为和荣耀做的。不支持三星 Galaxy Fit 和 Galaxy Watch。

## 安装

1. 从[发布页](https://github.com/ferhas/bandlite/releases)下载安装包，在手机上打开。需要安卓 6.0 或更高版本。
2. 允许使用蓝牙。
3. 接上手环：
   - **用过 Gadgetbridge：** 先在那边导出备份，再到简单手环里导入，然后停用 Gadgetbridge。手环一次只能由一个应用连接。
   - **第一次使用：** 点“搜索手环”，按提示配对。手环如果还连着华为运动健康，要先在那边解绑。详见 [Gadgetbridge 的华为和荣耀说明（英文）](https://gadgetbridge.org/gadgets/wearables/huawei-honor/)。

## 大字表盘

<img src="docs/img/watchface.png" width="150" align="right" alt="大字心率表盘，黄色大数字心率，上方是小时间">

[BigHeart.hwt](watchface/BigHeart.hwt) 是给**华为手环 8** 配的“大字心率”表盘，心率特别大，时间缩在上面。用 Gadgetbridge 安装：先在那边连上手环，再用 Gadgetbridge 打开这个 `.hwt` 文件，点“安装”。简单手环本身没有安装表盘的功能。表盘按手环 8 的 194 × 368 屏幕制作，请不要装到其他型号上。

想改样子，可以修改并运行 [build_face.py](watchface/build_face.py)。需要 Python 和 Pillow，字体用的是 Windows 自带的 Bahnschrift。

## 自己编译

需要 JDK 21 和 Android SDK。

```sh
git clone https://github.com/ferhas/bandlite.git
cd bandlite
./gradlew :app:assembleMainlineDebug
./gradlew :app:testMainlineDebugUnitTest --tests '*lite*'
```

在 Windows 上，项目路径里不要有中文。代码结构和正式版签名见 [AGENTS.md](AGENTS.md)。

## 致谢和许可

简单手环是 [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) 的修改版，与手环通信这件最难的事，是它的[贡献者们](CONTRIBUTORS.rst)完成的。本仓库的第一个提交就是未经改动的 Gadgetbridge 源码，用 `git diff` 可以看到全部改动。需要更多功能或设备，请直接使用 Gadgetbridge，也欢迎[资助它](https://liberapay.com/Gadgetbridge/donate)。简单手环的问题请在这里反馈，不要去找 Gadgetbridge 团队。

采用 [AGPL-3.0](LICENSE) 许可。图片素材的许可见 [LICENSE.artwork](LICENSE.artwork)。表盘的文件格式参考了 [Hammerbird](https://github.com/dotMavriQ/hammerbird)（MIT 许可）。数字字体是 Barlow，采用 [SIL 开放字体许可](app/src/mainline/assets/licenses/Barlow-OFL.txt)。

简单手环是独立项目，与华为、荣耀和 Gadgetbridge 团队没有隶属或授权关系，提到这些名称只是为了说明适用的手环。本应用不是医疗器械。
