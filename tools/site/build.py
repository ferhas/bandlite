"""Builds the three-language website in docs/. Usage: python tools/site/build.py"""
import html, json, math, random
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SITE = "https://ferhas.github.io/bandlite/"
REPO = "https://github.com/ferhas/bandlite"
PATHS = {"en": "", "zh-CN": "zh/", "ja": "ja/"}
SHOTS = {"en": "en", "zh-CN": "zh", "ja": "ja"}
MODELS = "Huawei Band 2 Pro, 3 Pro, 4 Pro, 6, 7, 8, 9, 10, 11, 11 Pro · Honor Band 3, 4, 5, 6, 7, 9, 10"

T = {
"en": dict(
  lang="English", name="BandLite",
  title="BandLite: a simple open source app for Huawei Band",
  desc="Open source Android app for Huawei Band and Honor Band. Large, clear heart rate, sleep and steps. No account, no ads, no internet permission. Based on Gadgetbridge.",
  h1="Heart rate, |sleep and steps. |That is the whole app.",
  lead="BandLite is an open source Android app for Huawei and Honor bands, with very large numbers and nothing to sign up for.",
  get="Download the APK", src="View the source",
  dial_h="A whole day on one dial",
  dial=[("Outer lines", "Your heart rate, every ten minutes for 24 hours. Midnight is at the top. A longer line is a faster heartbeat."),
        ("Purple arc", "The hours you were asleep."),
        ("Centre", "Your latest heart rate, large enough to read at arm's length.")],
  shots_h="Big numbers on every screen", shots=[("today", "Today: heart rate and sleep on one dial"), ("details", "Sleep stages and steps"), ("trends", "Trends: the last 7 or 30 days"), ("settings", "Settings: only the switches you need")],
  priv_h="Your data stays on your phone",
  priv=["There is no account and no cloud.", "The app does not have Android's internet permission, so it cannot send your data out over the network.", "You can export everything to a zip file and import it again, including a backup from Gadgetbridge."],
  big_h="Made for reading without glasses",
  big="Key numbers are two to four times the size of normal text. The layout stays intact when Android's font size is set to double. Charts and buttons carry descriptions for TalkBack, and there is a dark and a light theme.",
  face_h="A watch face to match", face="BigHeart is a watch face for the Huawei Band 8 with the heart rate as large as the screen allows and a small clock above it. It is installed with Gadgetbridge and fits the Band 8 only.", face_get="Get the watch face",
  bands_h="Which bands", bands="The Bluetooth code comes unchanged from Gadgetbridge 2026.11.1, which recognises these models. BandLite is tested on a Huawei Band 8. Reports about other models are welcome.",
  start_h="Getting started",
  start=["Install the APK and allow Bluetooth.", "Already using Gadgetbridge? Export a backup there, import it in BandLite, then stop Gadgetbridge. Only one app can hold the band.", "New to this? Tap Find band and follow the steps. A band that is still paired with Huawei Health has to be released first."],
  pair="Pairing notes from Gadgetbridge",
  foot="BandLite is an independent project. It is not made or endorsed by Huawei, Honor or the Gadgetbridge team. The names are used only to say which bands it is for. It is not a medical device.",
  lic="Free software under AGPL-3.0."),
"zh-CN": dict(
  lang="中文", name="简单手环",
  title="简单手环 BandLite：华为手环的极简开源应用",
  desc="适用于华为手环、荣耀手环的开源安卓应用。大字显示心率、睡眠和步数，不用注册账号，没有广告，没有联网权限。基于 Gadgetbridge。",
  h1="心率、|睡眠、|步数，|就这三样。",
  lead="简单手环（BandLite）是给华为手环和荣耀手环用的开源安卓应用。数字特别大，不用注册账号。",
  get="下载安装包", src="查看源代码",
  dial_h="一天都在一个表盘上",
  dial=[("外圈的线", "全天 24 小时的心率，每 10 分钟一根，零点在正上方。线越长，心跳越快。"),
        ("紫色弧线", "睡着的时段。"),
        ("正中间", "最近一次心率，伸直手臂也看得清。")],
  shots_h="每一页都是大字", shots=[("today", "今天：心率和睡眠在一个表盘上"), ("details", "睡眠分段和步数"), ("trends", "趋势：近 7 天或近 30 天"), ("settings", "设置：只留用得上的开关")],
  priv_h="数据只留在你的手机里",
  priv=["没有账号，也没有云端。", "应用没有安卓的联网权限，无法通过网络把你的数据传出去。", "所有数据可以导出成一个 zip 文件，也可以再导入，包括 Gadgetbridge 的备份。"],
  big_h="不戴眼镜也能看清",
  big="关键数字是普通文字的两到四倍大。系统字体放大到两倍，版式也不会乱。图表和按钮都带有读屏说明，深色和浅色界面都有。",
  face_h="手环上也是大字", face="“大字心率”是给华为手环 8 配的表盘：心率占大半个屏幕，时间缩在上面。用 Gadgetbridge 安装，只适合手环 8。", face_get="获取大字表盘",
  bands_h="支持哪些手环", bands="蓝牙连接部分原样来自 Gadgetbridge 2026.11.1，它能识别下面这些型号。简单手环在华为手环 8 上测试过，欢迎反馈其他型号的使用情况。",
  start_h="开始使用",
  start=["安装应用，允许使用蓝牙。", "用过 Gadgetbridge：先在那边导出备份，再到简单手环里导入，然后停用 Gadgetbridge。手环一次只能由一个应用连接。", "第一次使用：点“搜索手环”，按提示配对。手环如果还连着华为运动健康，要先在那边解绑。"],
  pair="Gadgetbridge 的配对说明（英文）",
  foot="简单手环是独立的开源项目，与华为、荣耀和 Gadgetbridge 团队没有隶属或授权关系，提到这些名称只是为了说明适用的手环。本应用不是医疗器械。",
  lic="自由软件，采用 AGPL-3.0 许可。"),
"ja": dict(
  lang="日本語", name="BandLite",
  title="BandLite：HUAWEI Band向けのシンプルなオープンソースアプリ",
  desc="HUAWEI BandとHonor Band向けのオープンソースAndroidアプリ。心拍数、睡眠、歩数を大きな文字で表示。アカウント不要、広告なし、通信権限なし。Gadgetbridgeベース。",
  h1="心拍数、|睡眠、|歩数。|それだけの|アプリ。",
  lead="BandLiteは、HUAWEIとHonorのバンドで使えるオープンソースのAndroidアプリです。数字がとても大きく、登録は不要です。",
  get="APKをダウンロード", src="ソースコードを見る",
  dial_h="1日をひとつの文字盤に",
  dial=[("外側の線", "24時間の心拍数を10分ごとに表示します。真上が午前0時で、線が長いほど心拍が速いことを示します。"),
        ("紫の弧", "眠っていた時間帯です。"),
        ("中央", "最新の心拍数。腕を伸ばした距離でも読める大きさです。")],
  shots_h="どの画面も大きな文字", shots=[("today", "今日：心拍数と睡眠を1つの文字盤に"), ("details", "睡眠の内訳と歩数"), ("trends", "推移：直近7日または30日"), ("settings", "設定：必要な項目だけ")],
  priv_h="データは端末の中だけに",
  priv=["アカウントもクラウドもありません。", "Androidの通信権限を持たないため、ネットワーク経由でデータを送信できません。", "すべてのデータをzipファイルに書き出し、読み込めます。Gadgetbridgeのバックアップにも対応しています。"],
  big_h="眼鏡がなくても読める大きさ",
  big="主要な数字は通常の文字の2〜4倍の大きさです。Androidの文字サイズを2倍にしてもレイアウトは崩れません。グラフとボタンにはTalkBack用の説明があり、ダークとライトの両テーマに対応しています。",
  face_h="バンドの画面も大きな文字で", face="BigHeartはHUAWEI Band 8用の文字盤です。心拍数を画面いっぱいに、時刻をその上に小さく表示します。インストールにはGadgetbridgeを使い、Band 8専用です。", face_get="文字盤を入手",
  bands_h="対応バンド", bands="Bluetooth通信部分はGadgetbridge 2026.11.1のコードをそのまま使っており、以下の機種を認識します。BandLiteはHUAWEI Band 8で動作を確認しています。ほかの機種の動作報告を歓迎します。",
  start_h="はじめかた",
  start=["APKをインストールし、Bluetoothを許可します。", "Gadgetbridgeを使っている場合は、バックアップを書き出してBandLiteで読み込み、その後Gadgetbridgeを停止します。バンドに接続できるアプリは一度に1つだけです。", "はじめて使う場合は「バンドを検索」を押し、案内に従います。HUAWEI Healthとペアリング中のバンドは、先に解除が必要です。"],
  pair="Gadgetbridgeのペアリング説明（英語）",
  foot="BandLiteは独立したプロジェクトで、Huawei、Honor、Gadgetbridgeチームとの提携や承認関係はありません。名称は対応バンドを示すためだけに使用しています。医療機器ではありません。",
  lic="AGPL-3.0ライセンスのフリーソフトウェアです。"),
}


def dial():
    """The app's day dial with invented data: 144 heart rate lines and one sleep arc."""
    rnd, out = random.Random(8), []
    for i in range(144):
        h = i / 6
        bpm = 54 if h < 7 else 76 + 10 * math.sin((h - 7) / 3) + (38 if 18 <= h < 19 else 0)
        level = min(1, max(.04, (bpm + rnd.gauss(0, 5) - 46) / 78))
        a = math.radians((i + .5) / 144 * 360 - 90)
        r = 120 + 36 * level
        out.append(f'<line x1="{115*math.cos(a):.1f}" y1="{115*math.sin(a):.1f}" x2="{r*math.cos(a):.1f}" y2="{r*math.sin(a):.1f}" style="opacity:{.5+.5*min(1,level*1.6):.2f};--i:{i}"/>')
    p = lambda hour: (100 * math.cos(math.radians(hour * 15 - 90)), 100 * math.sin(math.radians(hour * 15 - 90)))
    (x0, y0), (x1, y1) = p(23.4), p(7)
    marks = "".join(f'<text class="h" x="{x}" y="{y}">{t}</text>' for t, x, y in ((0, 0, -78), (6, 80, 5), (12, 0, 88), (18, -80, 5)))
    return (f'<svg class="dial" viewBox="-160 -160 320 320" aria-hidden="true"><g class="hr">{"".join(out)}</g>'
            f'<circle r="100" class="ring"/><path class="sleep" d="M{x0:.1f} {y0:.1f}A100 100 0 0 1 {x1:.1f} {y1:.1f}"/>{marks}'
            f'<text class="n" y="30">72</text></svg>')


def phrases(s):
    """Keeps the parts between | on one line where they fit."""
    return "".join(f"<span>{html.escape(x)}</span>" for x in s.split("|"))


def page(code):
    t, e = T[code], html.escape
    up = "" if code == "en" else "../"
    url = SITE + PATHS[code]
    alts = "".join(f'<link rel="alternate" hreflang="{c}" href="{SITE}{p}">\n' for c, p in PATHS.items())
    nav = "".join(f'<a href="{up}{p or "./"}" lang="{c}" hreflang="{c}"{" aria-current=page" if c == code else ""}>{T[c]["lang"]}</a>' for c, p in PATHS.items())
    ld = json.dumps({"@context": "https://schema.org", "@type": "SoftwareApplication", "name": "BandLite", "alternateName": "简单手环",
        "description": t["desc"], "url": url, "inLanguage": code, "operatingSystem": "Android 6.0+", "applicationCategory": "HealthApplication",
        "downloadUrl": REPO + "/releases", "license": "https://www.gnu.org/licenses/agpl-3.0.html", "isAccessibleForFree": True,
        "image": SITE + "img/social.png", "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"}}, ensure_ascii=False)
    shots = "".join(f'<figure><img src="{up}img/{SHOTS[code]}-{k}.webp" width="720" height="1560" loading="lazy" alt="{e(c)}"><figcaption>{e(c)}</figcaption></figure>' for k, c in t["shots"])
    return f'''<!doctype html>
<html lang="{code}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{e(t["title"])}</title>
<meta name="description" content="{e(t["desc"])}">
<link rel="canonical" href="{url}">
{alts}<link rel="alternate" hreflang="x-default" href="{SITE}">
<meta property="og:type" content="website">
<meta property="og:site_name" content="BandLite">
<meta property="og:title" content="{e(t["title"])}">
<meta property="og:description" content="{e(t["desc"])}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{SITE}img/social.png">
<meta name="twitter:card" content="summary_large_image">
<meta name="theme-color" content="#000000">
<link rel="icon" type="image/svg+xml" href="{up}img/icon.svg">
<link rel="stylesheet" href="{up}style.css">
<script type="application/ld+json">{ld}</script>
</head>
<body>
<header><a class="brand" href="./"><img src="{up}img/icon.svg" width="40" height="40" alt="">{t["name"]}</a><nav>{nav}</nav></header>
<main>
<section class="hero">
<div><h1>{phrases(t["h1"])}</h1><p class="lead">{e(t["lead"])}</p>
<p class="acts"><a class="btn main" href="{REPO}/releases">{e(t["get"])}</a><a class="btn" href="{REPO}">{e(t["src"])}</a></p></div>
{dial()}
</section>
<section class="split"><h2>{e(t["dial_h"])}</h2><dl>{"".join(f"<div><dt>{e(a)}</dt><dd>{e(b)}</dd></div>" for a, b in t["dial"])}</dl></section>
<section><h2>{e(t["shots_h"])}</h2><div class="shots">{shots}</div></section>
<section class="split"><h2>{e(t["priv_h"])}</h2><ul>{"".join(f"<li>{e(x)}</li>" for x in t["priv"])}</ul></section>
<section class="split"><h2>{e(t["big_h"])}</h2><p>{e(t["big"])}</p></section>
<section class="split face"><img src="{up}img/watchface.png" width="582" height="1104" loading="lazy" alt=""><div><h2>{e(t["face_h"])}</h2><p>{e(t["face"])}</p><p><a href="{REPO}/tree/main/watchface">{e(t["face_get"])}</a></p></div></section>
<section class="split"><h2>{e(t["bands_h"])}</h2><div><p>{e(t["bands"])}</p><p class="models">{MODELS}</p></div></section>
<section class="split"><h2>{e(t["start_h"])}</h2><div><ol>{"".join(f"<li>{e(x)}</li>" for x in t["start"])}</ol><p><a href="https://gadgetbridge.org/gadgets/wearables/huawei-honor/">{e(t["pair"])}</a></p></div></section>
</main>
<footer><p>{e(t["foot"])}</p><p>{e(t["lic"])} <a href="{REPO}">GitHub</a> · <a href="https://gadgetbridge.org/">Gadgetbridge</a></p></footer>
</body>
</html>
'''


if __name__ == "__main__":
    docs = ROOT / "docs"
    for c, p in PATHS.items():
        (docs / p).mkdir(parents=True, exist_ok=True)
        (docs / p / "index.html").write_text(page(c), encoding="utf-8", newline="\n")
    links = "".join(f'<xhtml:link rel="alternate" hreflang="{c}" href="{SITE}{p}"/>' for c, p in PATHS.items())
    (docs / "sitemap.xml").write_text('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">\n'
        + "".join(f"<url><loc>{SITE}{p}</loc>{links}</url>\n" for p in PATHS.values()) + "</urlset>\n", encoding="utf-8", newline="\n")
    (docs / ".nojekyll").write_text("")
