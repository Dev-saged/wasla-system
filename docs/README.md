<div dir="rtl">

# فهرس التوثيق

| الملف | متى تفتحه |
|:--|:--|
| [repo-map.md](repo-map.md) | خريطة كل ميزة وملفها، القرارات، والأخطاء المحلولة. ابدأ منها |
| [code-index.md](code-index.md) | فهرس الرموز بأسطرها، يُولَّد تلقائياً |
| [NATIVE.md](NATIVE.md) | قرارات تطبيق أندرويد الأصلي |
| [ARCHITECTURE.md](ARCHITECTURE.md) | معمارية نسخة الويب |
| [releases/](releases) | ملاحظات كل إصدار |
| [web-spec/](web-spec) | مواصفة الويب، وأدوات اللقطات والمقارنة بين النسختين |
| [media/](media) | صور README، ملتقطة من التطبيق ببيانات تجريبية |
| [archive/](archive) | خطط قديمة منتهية، للرجوع فقط |

## لقطات الشاشات

```bash
sh docs/web-spec/shoot-kt.sh /tmp/app                          # شاشات التطبيق لكل دور
GRCS_DARK=1 sh docs/web-spec/shoot-kt.sh /tmp/app-dark          # الوضع الليلي
node docs/web-spec/shoot-web.js index.html /tmp/web light       # شاشات الويب بالبيانات نفسها
```

</div>
