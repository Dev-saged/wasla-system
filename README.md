<div align="center">

<img src="docs/media/cover.jpg" alt="منظومة مخيمات النزوح: شاشات المخيمات والرئيسية وملف المستفيد" width="100%">

# منظومة مخيمات النزوح
### Gaza Refugee Camps System — GRCS

**إدارة كشوف الأسر والأفراد في مخيمات النزوح: تطبيق Android أصلي + نسخة ويب مطابقة، يعملان بلا إنترنت ويتزامنان بين كل الأجهزة**

<p>
<a href="https://github.com/Dev-saged/wasla-system/releases/latest"><img src="https://img.shields.io/github/v/release/Dev-saged/wasla-system?style=for-the-badge&color=0E7490&label=%D8%A7%D9%84%D8%A5%D8%B5%D8%AF%D8%A7%D8%B1" alt="release"></a>
<img src="https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-0F2B52?style=for-the-badge&logo=android&logoColor=white" alt="Android">
<img src="https://img.shields.io/badge/Web-PWA%20%2B%20iOS-1E293B?style=for-the-badge&logo=pwa&logoColor=white" alt="PWA">
</p>
<p>
<img src="https://img.shields.io/badge/Offline-First-D97706?style=flat-square" alt="Offline First">
<img src="https://img.shields.io/badge/Firestore-REST-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firestore">
<img src="https://img.shields.io/badge/Cloudflare-Workers-F38020?style=flat-square&logo=cloudflare&logoColor=white" alt="Cloudflare">
<img src="https://img.shields.io/badge/UI-Arabic%20RTL-0891B2?style=flat-square" alt="RTL">
<img src="https://img.shields.io/badge/minSdk-23-059669?style=flat-square" alt="minSdk">
</p>

[**تنزيل التطبيق**](https://github.com/Dev-saged/wasla-system/releases/latest) · [**نسخة الويب**](https://dev-saged.github.io/wasla-system/) · [**سجل الإصدارات**](docs/releases) · [**الإبلاغ عن مشكلة**](https://github.com/Dev-saged/wasla-system/issues)

</div>

---

<div dir="rtl">

## نبذة

**GRCS** منظومة لإدارة كشوف الأسر والأفراد في مخيمات النزوح بقطاع غزة. صُمّمت لبيئة ميدانية حقيقية: إنترنت متقطّع، انقطاع كهرباء، هواتف متوسطة الإمكانيات، ومستخدمون بأدوار مختلفة يعملون على نفس البيانات في الوقت نفسه.

| | |
|:--|:--|
| **تطبيق Android** | Kotlin + Jetpack Compose، يُبنى ويُوقَّع ويُنشر تلقائياً من GitHub Actions، ويحدّث نفسه من داخل التطبيق |
| **نسخة الويب** | ملف `index.html` واحد، يُثبَّت كتطبيق على أي متصفح وعلى iPhone و iPad |
| **التطابق** | كل ميزة تُضاف للتطبيق تُضاف للويب في الدفعة نفسها ويُنشر الاثنان معاً |

## الشاشات

<div align="center">
<img src="docs/media/camp.png" width="19%" alt="لوحة المخيم"> <img src="docs/media/people.png" width="19%" alt="كشف الأفراد"> <img src="docs/media/person.png" width="19%" alt="تفاصيل الفرد ومؤشر الهشاشة"> <img src="docs/media/export.png" width="19%" alt="تصدير الكشوف"> <img src="docs/media/dark.png" width="19%" alt="الوضع الليلي">
</div>

> **شمس الاكتمال:** في صدر الرئيسية ترتفع الشمس فوق الخيام بقدر اكتمال بيانات المخيم، من الأفق عند 0% إلى القمة عند 100%. الضغط على النسبة يفتح مركز الجودة. كل الأسماء والأرقام في الصور تجريبية.

## المزايا الأساسية

<table>
<tr>
<td width="50%" valign="top">

**العمل الميداني**
- يعمل كاملاً بلا إنترنت بعد أول دخول، وترفع التعديلات تلقائياً عند عودة الشبكة
- مزامنة بنبض الخادم: فحص كل 45 ثانية أثناء الفتح، ومزامنة خلفية كل 6 ساعات
- استيراد ذكي لأي كشف Excel عربي، ومطابقة السجل الوطني للملفات الضخمة بالتدفق

</td>
<td width="50%" valign="top">

**الكشوف والتقارير**
- كشف الأسر الكامل بصف واحد لكل أسرة، أو أرباب الأسر فقط
- Excel منسّق وCSV وطباعة، بالخلفية مع شريط تقدّم وإشعار وإلغاء
- «ملفاتي»: كل الكشوف المحفوظة مع فتح ومشاركة وحذف

</td>
</tr>
<tr>
<td valign="top">

**المتابعة والإدارة**
- مؤشر الهشاشة وجودة البيانات لكل مخيم، قابلان للضغط والتعمّق
- تنبيه المخيمات الراكدة، وآخر تعديل، والتعديلات بانتظار الرفع
- سجل نشاط، سلة محذوفات، نسخ احتياطي يومي

</td>
<td valign="top">

**التواصل**
- رسائل المخيم والمستفيدين والرسائل العامة، مع صادر يُرسل تلقائياً
- إشعار فوري لكل رسالة يصل لأصحابها فقط حتى والتطبيق مغلق، ونافذة «إصدار جديد» عند الدخول
- تنزيل التحديث بالخلفية على الواي فاي، والتحقق من توقيعه قبل التثبيت

</td>
</tr>
</table>

## الأدوار والصلاحيات

| الدور | ما يستطيع فعله |
|:--|:--|
| **المسؤول العام** | كل المخيمات والحسابات · لوحة المؤشرات الموحّدة · التقارير والتصدير الشامل · مطابقة السجل الوطني · سجل النشاط · حذف وإفراغ المخيمات |
| **مندوب المخيم** | أسر وأفراد مخيمه · الاستيراد والتصدير · معلومات المخيم · طلبات المستفيدين · المراسلة |
| **مدخل البيانات** | إضافة وتعديل الأفراد واستيراد الكشوف لمخيمه · الرسائل |
| **المستفيد (رب الأسرة)** | ملف أسرته وأفرادها · طلبات المساعدة · التواصل مع إدارة المخيم · مزامنة تلقائية |

> حساب المستفيد يُنشأ تلقائياً عند الاستيراد: **اسم المستخدم = رقم الهوية**، ويُطلب تغيير كلمة المرور عند أول دخول.

## التثبيت

| الجهاز | الطريقة |
|:--|:--|
| **Android** | نزّل ملف `GRCS-vX.Y.Z-bN.apk` من [آخر إصدار](https://github.com/Dev-saged/wasla-system/releases/latest). التحديثات اللاحقة تصل من داخل التطبيق |
| **iPhone / iPad** | افتح [نسخة الويب](https://dev-saged.github.io/wasla-system/) ← زر المشاركة ← «إضافة إلى الشاشة الرئيسية» (يعمل من Safari وChrome وEdge) |
| **كمبيوتر** | افتح نسخة الويب في Chrome أو Edge واضغط «تثبيت» |

## المعمارية

```
Android (Kotlin/Compose)          Web (index.html)
   │  FamCache (SQLite)              │  IndexedDB
   │  WorkManager: sync · msgs · update
   └──────────────┬───────────────────┘
                  ▼
        Firestore REST  ◄── sync/pulse (عدّادات تغيّر لكل مخيم)
                  ▲
        Cloudflare Worker (عمليات الإدارة فقط)
```

- **الرصيد والإحصاءات مشتقة دائماً** من البيانات، والحذف ناعم إلى سلة المحذوفات.
- **قواعد Firestore** تفرض عزل المخيمات والأدوار على الخادم؛ فحوص الواجهة تجميلية فقط.
- **الهوية البصرية** في مكان واحد: `config/BrandConfig.kt` للتطبيق وكتلة الألوان في `index.html` للويب.

## بنية المستودع

```
android/                  تطبيق Android
  app/src/main/java/dev/saged/grcs/
    config/               BrandConfig: الاسم، الألوان، الضبط
    auth/                 الدخول والجلسة
    data/                 المزامنة، الاستيراد، التصدير، الرسائل، التحديث
    ui/                   الشاشات حسب المجال + components + motion + theme
index.html  sw.js         نسخة الويب (PWA)
backend/worker/           Cloudflare Worker: الدخول، الإشعارات، النسخ الاحتياطي
docs/
  README.md               فهرس التوثيق
  releases/               ملاحظات كل إصدار (الإضافات / المميزات / الإصلاحات)
  repo-map.md             خريطة الميزات والملفات والقرارات والأخطاء المحلولة
  ARCHITECTURE.md         تفاصيل المعمارية
  web-spec/               مواصفة الويب وأدوات اللقطات والمقارنة
  media/  archive/        صور README · خطط قديمة
tools/                    ui_audit.py · repomap.py
prototype/                اتجاهات التصميم والهوية
.github/workflows/        بناء APK ونشر الإصدارات
```

## البناء والنشر

```bash
cd android
./gradlew testDebugUnitTest assembleDebug     # اختبارات + بناء محلي
python3 ../tools/ui_audit.py                   # تدقيق الواجهة
```

- كل push إلى `main` يبني APK موقّعاً، وينشر نسخة الويب على GitHub Pages.
- الإصدار يُنشر من تشغيل يدوي للـworkflow بالمدخل `publish=true`، بوسم `vX.Y.Z-bN`.
- رقم الإصدار موحّد بين `android/gradle.properties` و`version.json` و`APP_VERSION` في الويب.

## التوثيق

- [فهرس التوثيق](docs/README.md) · [خريطة المستودع](docs/repo-map.md) · [المعمارية](docs/ARCHITECTURE.md) · [سجل الإصدارات](docs/releases)

---

<div align="center">

تطوير: **المهندس ساجد العبادلة** — غزة

</div>

</div>
