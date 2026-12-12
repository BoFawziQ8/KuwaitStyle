<div align="center">
<img src="docs/media/banner.png" alt="KuwaitStyle">
<h1>KuwaitStyle</h1>
<b>A free, open-source launcher for Android car screens</b><br>
<b>واجهة سيارة مجانية ومفتوحة المصدر</b>
<br><br>
<a href="https://github.com/BoFawziQ8/KuwaitStyle/releases/latest"><img src="https://img.shields.io/github/v/release/BoFawziQ8/KuwaitStyle?color=CE1126&label=release"></a>
<a href="https://github.com/BoFawziQ8/KuwaitStyle/releases"><img src="https://img.shields.io/github/downloads/BoFawziQ8/KuwaitStyle/total?color=CE1126&label=downloads"></a>
<img src="https://img.shields.io/badge/Android-4.1%2B-007A3D?logo=android&logoColor=white">
<a href="LICENSE"><img src="https://img.shields.io/github/license/BoFawziQ8/KuwaitStyle?label=license"></a>
<br>
<a href="#english">English</a> · <a href="#العربية">العربية</a>
</div>

---

> [!IMPORTANT]
> **KuwaitStyle is free. It has no purchases, no premium locks and no ads.**
> The only official sources are this repository and its [Releases](https://github.com/BoFawziQ8/KuwaitStyle/releases) page.
>
> **كويت ستايل مجاني: لا مشتريات، ولا ميزات مقفلة، ولا إعلانات.**
> المصدران الرسميان الوحيدان هما هذا المستودع وصفحة [الإصدارات](https://github.com/BoFawziQ8/KuwaitStyle/releases).

---

## English

**KuwaitStyle** is a fork of [StradaOS](https://github.com/lordnordic-debug/StradaOS) (GPL-3.0) made for Kuwait: a launcher for Android car head units that installs like any app, without flashing or rooting. It keeps everything good from the original and adds prayer times, Android widgets in place of the live map, and full Arabic support.

<p align="center">
<img src="docs/media/icon.png" width="96" alt="KuwaitStyle icon">
</p>

### Screenshots

| English | العربية |
|---|---|
| <img src="docs/media/home-en.png" alt="Home in English"> | <img src="docs/media/home-ar.png" alt="Home in Arabic"> |
| <img src="docs/media/settings-en.png" alt="Settings in English"> | <img src="docs/media/settings-ar.png" alt="Settings in Arabic"> |

### What KuwaitStyle adds

- 🕌 **Prayer times on the home screen:** the music card becomes a live prayer table (Fajr, sunrise, Dhuhr, Asr, Maghrib, Isha) with the next prayer highlighted. Calculation method (Kuwait 18°/17.5° by default), Asr (standard or Hanafi) and location (Kuwait city, GPS or custom coordinates) are set in **Settings → System → Prayer times**.
- 🌙 **Prayer times on the screensaver:** next to the clock and the GPS speed, with the same settings.
- 🧩 **Widgets instead of the live map:** pick any installed Android widget (clock, weather, prayer app…) to fill the center card. If the widget is removed or its app uninstalled, KuwaitStyle tells you instead of showing an empty box.
- 🇰🇼 **Arabic-first support:** right-to-left layout for dialogs, lists and the prayer table, and Latin digits for times and numbers.
- 🤲 **Islamic greeting at startup:** “السلام عليكم” with your name, an optional voice greeting, and an optional dua audio you choose from your own files.
- 🆓 **Nothing is sold:** every theme and every feature that used to be premium is open in this fork. No accounts, no keys, no purchases.

### Everything from the original

Live and **offline maps** (download your country inside the app), optional turn-by-turn navigation, themes (Classic, Aurora, Cobalto, Faro, Carbono, Cards, Cockpit, Mirage Glass), an optional OBD-II panel with voice alerts and explained trouble codes, Android Auto and CarPlay buttons, Bluetooth and Android Auto media cards, speedometer, weather, oil change reminder, customizable layout, light/dark/auto themes, keyboard-free dialogs and settings backup.

### Install

1. Download **`KuwaitStyle-1.0.0.apk`** from [Releases](https://github.com/BoFawziQ8/KuwaitStyle/releases/latest) and copy it to the head unit (over USB, copy it to internal memory first).
2. Enable **Settings → Security → Unknown sources** and install it.
3. Press **Home** and choose **KuwaitStyle → Always**.

**Updates:** open **Settings → About → Updates** and tap **Check for updates**. The update channel is this repository's [Releases](https://github.com/BoFawziQ8/KuwaitStyle/releases) page; new versions install on top of the old one with the same signature.

### Compatibility

| Minimum | Tested |
|---|---|
| Android 4.1 (API 16), any horizontal screen | Android 4.2 (Autochips AC8227, 1024×600), Android 10, Android 17 |

### Privacy

No accounts, no ads, no analytics. Location stays on the device. Details in [PRIVACY.md](PRIVACY.md).

### Build

Java 17 and the Android SDK are required. The release build is signed from environment variables (`STRADAOS_KEYSTORE`, `STRADAOS_KEYSTORE_PASSWORD`, `STRADAOS_KEY_ALIAS`, `STRADAOS_KEY_PASSWORD`); see [.github/workflows/android.yml](.github/workflows/android.yml).

```
./gradlew assembleRelease
```

### Credits and license

KuwaitStyle is a fork of **StradaOS** by [lordnordic-debug](https://github.com/lordnordic-debug/StradaOS), licensed under **GNU GPL v3.0**; the original work and credit belong to its author. Maps © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), OpenTopoMap and Esri; offline maps use a reader adapted from [mapsforge](https://github.com/mapsforge/mapsforge) (LGPL-3.0). Weather: [Open-Meteo](https://open-meteo.com). Android Auto with [Open Headunit](https://github.com/andreknieriem/headunit-revived) (GPL-3.0). QR by [Project Nayuki](https://github.com/nayuki/QR-Code-generator) (MIT). Icons: [Material Symbols](https://fonts.google.com/icons) (Apache 2.0).

KuwaitStyle is an independent project, not affiliated with Google, Apple, the Kuwaiti government or any car manufacturer. *Android Auto* is a trademark of Google LLC and *CarPlay* of Apple Inc. Do not use the app while driving.

---

## العربية

**كويت ستايل** هو فرع (fork) من [StradaOS](https://github.com/lordnordic-debug/StradaOS) برخصة GPL-3.0، مصنوع للكويت: واجهة (launcher) لشاشات أندرويد في السيارات، تُثبَّت كأي تطبيق عادي دون تفليش أو روت. يحتفظ بكل مزايا الأصل ويضيف مواقيت الصلاة، وودجات أندرويد مكان الخريطة المباشرة، ودعمًا كاملًا للعربية.

### لقطات الشاشة

| English | العربية |
|---|---|
| <img src="docs/media/home-en.png" alt="الواجهة بالإنجليزية"> | <img src="docs/media/home-ar.png" alt="الواجهة بالعربية"> |
| <img src="docs/media/settings-en.png" alt="الإعدادات بالإنجليزية"> | <img src="docs/media/settings-ar.png" alt="الإعدادات بالعربية"> |

### ما يضيفه كويت ستايل

- 🕌 **مواقيت الصلاة في الواجهة:** تتحول بطاقة الموسيقى إلى جدول مواقيت حيّ (الفجر، الشروق، الظهر، العصر، المغرب، العشاء) مع تمييز الصلاة القادمة. يُضبط الحساب (الكويت 18°/17.5° افتراضيًا)، والعصر (عادي أو حنفي)، والموقع (مدينة الكويت أو GPS أو إحداثيات مخصصة) من **الإعدادات ← النظام ← الصلاة**.
- 🌙 **مواقيت الصلاة في شاشة السكون:** بجانب الساعة وسرعة GPS، وبنفس الإعدادات.
- 🧩 **ودجات بدل الخريطة المباشرة:** اختر أي ودجت مثبّت في أندرويد (ساعة، طقس، تطبيق صلاة…) لملء البطاقة الوسطى. وإذا حُذف الودجت أو أُزيل تطبيقه ينبّهك كويت ستايل بدل إظهار مربع فارغ.
- 🇰🇼 **دعم عربي كامل:** تخطيط من اليمين إلى اليسار للنوافذ والقوائم وجدول الصلاة، وأرقام لاتينية في الأوقات والأعداد.
- 🤲 **تحية إسلامية عند التشغيل:** «السلام عليكم» مع اسمك، وتحيات صوتية اختيارية، ودعاء صوتي اختياري تختاره من ملفاتك.
- 🆓 **لا يُباع شيء:** كل الثيمات وكل المزايا التي كانت مدفوعة مفتوحة في هذا الفرع. لا حسابات، ولا مفاتيح، ولا مشتريات.

### كل ما في الأصل

خرائط مباشرة و**دون اتصال** (نزّل خريطة بلدك من التطبيق)، وتنقّل اختياري خطوة بخطوة، وثيمات (كلاسيك، أورورا، كوبالتو، فارو، كاربونو، كاردز، كوكبيت، ميراج جلاس)، ولوحة OBD-II اختيارية بتنبيهات صوتية وشرح أكواد الأعطال، وأزرار Android Auto وCarPlay، وبطاقات موسيقى البلوتوث وAndroid Auto، وعدّاد سرعة، وطقس، وتذكير تغيير الزيت، وتخطيط قابل للتخصيص، وثيمات فاتحة/داكنة/تلقائية، ونوافذ بلا لوحة مفاتيح، ونسخ احتياطي للإعدادات.

### التثبيت

1. نزّل **`KuwaitStyle-1.0.0.apk`** من صفحة [الإصدارات](https://github.com/BoFawziQ8/KuwaitStyle/releases/latest) وانسخه إلى الشاشة (عبر USB انسخه أولًا إلى الذاكرة الداخلية).
2. فعّل **الإعدادات ← الأمان ← مصادر غير معروفة** ثم ثبّته.
3. اضغط **الرئيسية** واختر **KuwaitStyle ← دائمًا**.

**التحديثات:** افتح **الإعدادات ← حول ← التحديثات** واضغط **البحث عن تحديثات**. قناة التحديث هي صفحة [الإصدارات](https://github.com/BoFawziQ8/KuwaitStyle/releases) لهذا المستودع، وتُثبَّت النسخ الجديدة فوق القديمة بنفس التوقيع.

### التوافق

| الحد الأدنى | المجرَّب |
|---|---|
| Android 4.1 (API 16)، أي شاشة أفقية | Android 4.2 (Autochips AC8227، 1024×600)، Android 10، Android 17 |

### الخصوصية

لا حسابات، ولا إعلانات، ولا تحليلات. يبقى الموقع على الجهاز. التفاصيل في [PRIVACY.md](PRIVACY.md).

### البناء

يلزم Java 17 وAndroid SDK. تُوقَّع نسخة الإصدار من متغيرات البيئة (`STRADAOS_KEYSTORE` و`STRADAOS_KEYSTORE_PASSWORD` و`STRADAOS_KEY_ALIAS` و`STRADAOS_KEY_PASSWORD`)؛ انظر [.github/workflows/android.yml](.github/workflows/android.yml).

```
./gradlew assembleRelease
```

### الحقوق والترخيص

كويت ستايل فرع من **StradaOS** للمطوّر [lordnordic-debug](https://github.com/lordnordic-debug/StradaOS) تحت رخصة **GNU GPL v3.0**؛ العمل الأصلي وحقوقه لصاحبه. الخرائط © [مساهمو OpenStreetMap](https://www.openstreetmap.org/copyright)، وOpenTopoMap وEsri؛ وتستخدم الخرائط دون اتصال قارئًا مقتبسًا من [mapsforge](https://github.com/mapsforge/mapsforge) (LGPL-3.0). الطقس: [Open-Meteo](https://open-meteo.com). Android Auto مع [Open Headunit](https://github.com/andreknieriem/headunit-revived) (GPL-3.0). رمز QR من [Project Nayuki](https://github.com/nayuki/QR-Code-generator) (MIT). الأيقونات: [Material Symbols](https://fonts.google.com/icons) (Apache 2.0).

كويت ستايل مشروع مستقل، غير تابع لـGoogle أو Apple أو الحكومة الكويتية أو أي شركة سيارات. *Android Auto* علامة تجارية لـGoogle LLC و*CarPlay* لـApple Inc. لا تستخدم التطبيق أثناء القيادة.
