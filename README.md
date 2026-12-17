# Sigma Browser

متصفح ويب لنظام أندرويد، مبني بـ Kotlin وGeckoView، موجّه للمستخدم العربي: خصوصية، توفير بيانات، وتجربة RTL أصلية.

An Android web browser built with Kotlin and GeckoView, focused on privacy, data saving, and first-class Arabic/RTL support.

## الحالة | Status

🚧 **نسخة v0.12.0** — متصفح يعمل محليًا بميزات MVP الأساسية. ✅ **يُبنى بنجاح على GitHub Actions** (اختبارات + APK + R8).

## التثبيت (بناء تجريبي)

نزّل APK من [الإصدار v0.12.0](https://github.com/djassemb00/Sigma-Browser/releases/tag/v0.12.0) — الحجم 85 ميغابايت بدل 181:

| الملف | الحجم | الأجهزة |
|---|---|---|
| `app-arm64-v8a-release.apk` | 85.1 MB | معظم الهواتف الحديثة (موصى به) |
| `app-armeabi-v7a-release.apk` | 82.7 MB | أجهزة 32-بت |
| `app-x86_64-release.apk` | 89.6 MB | المحاكيات |

**عن الحجم:** 63.5 من الـ 85 ميغابايت هي `libxul.so` — محرك GeckoView كاملًا (تخطيط + JavaScript + WebRender + وسائط). كود التطبيق نفسه 1.7 ميغابايت فقط. الضغط داخل APK (`useLegacyPackaging`) خفّض التنزيل من 181 إلى 85 ميغابايت.

الملفات موقّعة بمفتاح CI للتجربة فقط — ليست للنشر على Google Play (انظر [`docs/RELEASE_AR.md`](docs/RELEASE_AR.md)).

**يعمل الآن:**
- Gradle متعدد الوحدات: `:app` · `:core:designsystem` · `:core:data` · `:core:engine` · `:feature:browser` · `:feature:library` · `:feature:settings`
- محرك GeckoView: جلسة لكل تبويب، تبويب خاص، تتبّع العنوان/التحميل/التنقل
- **سجل ومفضلة دائمة** (SQLite محلي) مع شاشات بحث وحذف ومسح كامل
- **حجب إعلانات ومتتبعات مدمج** (WebExtension يعمل داخل المحرك، بلا خادم)
- **أذونات المواقع**: نافذة موافقة للموقع الجغرافي والإشعارات (الكاميرا/الميكروفون مرفوضة افتراضيًا)
- **استعادة الجلسة**: تُعاد روابط التبويبات غير الخاصة بعد إغلاق التطبيق
- **المظهر**: حسب النظام · فاتح · داكن
- **التحميلات**: تُنزَّل عبر نظام أندرويد إلى مجلد Downloads (التبويبات الخاصة لا تُنزّل)
- **اقتراحات محلية** أثناء الكتابة من السجل والمفضلة — بلا إرسال ما تكتبه إلى أي خدمة
- **إذن واحد فقط**: الإنترنت. لا تخزين، ولا موقع، ولا كاميرا في البيان
- **إغلاق كل التبويبات** من شاشة التبويبات
- **تراجع عن إغلاق تبويب** عبر شريط سفلي مؤقت
- **آخر الزيارات** في الصفحة الرئيسية (بلا رفع لأي خادم)
- **تصدير/استيراد المفضلة** بصيغة Netscape HTML — تعمل مع Chrome وFirefox
- **وضع سطح المكتب** لكل تبويب (تبديل فوري UA + إعادة تحميل)
- **صفحة خطأ عربية** فوق العرض: شرح، الرابط، «إعادة المحاولة»، وإغلاق (والإيقاف اليدوي لا يُعدّ خطأً)
- **نسخ الرابط** من قائمة المتصفح
- **المجموعات**: احفظ الصفحة في مجموعة من القائمة، وتصفّح المجموعات من تبويب في المكتبة (التبويبات الخاصة لا تُحفظ)
- **إعدادات محرك البحث**: DuckDuckGo · Google · Bing · Startpage · Brave · Ecosia
- واجهة Compose: شريط عنوان موحّد بنجمة المفضلة، صفحة بداية عربية، تبويبات، قائمة
- `UrlParser` + `SearchEngine` + `ThemeMode` + `BookmarkBackup` + `CollectionNames` + حالة الواجهة مع 21 اختبار وحدة
- فتح روابط `http/https` من تطبيقات أخرى
- CI: فحص بنية + اختبارات + بناء APK

**قادم:** أذونات الكاميرا/الميكروفون، استعادة سجل الرجوع، عدّاد الحجب، إدارة التحميلات داخل التطبيق، وضع القارئ، التوقيع والنشر. التفاصيل في [`docs/BUILD.md`](docs/BUILD.md).

## البناء | Build

```bash
tools/preflight.sh             # فحص JDK/SDK/التوقيع قبل البناء
./gradlew assembleDebug        # بناء APK
./gradlew testDebugUnitTest    # اختبارات الوحدة
./gradlew installDebug         # تثبيت على جهاز
```

المتطلبات ومصفوفة الإصدارات واستكشاف الأخطاء: [`docs/BUILD.md`](docs/BUILD.md).

## البنية | Structure

```
app/                     التطبيق، التنقل، Activity، نقطة تجميع التبعيات
core/designsystem/       الثيم، الألوان، الخطوط العربية
core/data/               SQLite (السجل/المفضلة/الجلسة/المجموعات) + إعدادات محرك البحث
core/engine/             واجهة المحرك + GeckoView + UrlParser + حاجب الإعلانات
feature/browser/         شاشة التصفح، التبويبات، القائمة، الصفحة الرئيسية
feature/library/         شاشات السجل والمفضلة
feature/settings/        إعدادات محرك البحث والخصوصية
docs/                    الخطة، البناء، سياسة الخصوصية
tools/                   فحوصات بنية المشروع
```

## الوثائق | Documentation

| الوثيقة | الوصف |
|---|---|
| [`docs/PLAN_AR.md`](docs/PLAN_AR.md) | خطة العمل التفصيلية: النطاق، المعمارية، المراحل، الميزانية، المخاطر |
| [`docs/BUILD.md`](docs/BUILD.md) | البناء، مصفوفة الإصدارات، الحالة والمتبقي |
| [`docs/RELEASE_AR.md`](docs/RELEASE_AR.md) | التوقيع، R8، وقائمة النشر على Google Play |
| [`docs/GECKO_API_AR.md`](docs/GECKO_API_AR.md) | جرد واجهات GeckoView المستخدمة ونقاط المخاطرة عند البناء |
| [`docs/backlog.csv`](docs/backlog.csv) | 57 مهمة قابلة للاستيراد إلى Linear/Jira |
| [`docs/PRIVACY_AR.md`](docs/PRIVACY_AR.md) | مسودة سياسة الخصوصية |

## القرارات الأساسية | Key decisions

- **المحرك:** GeckoView (مستقل عن نظام الجهاز، يدعم حجب الإعلانات والإضافات).
- **الواجهة:** Jetpack Compose + Material 3، تصميم RTL أولًا.
- **الحد الأدنى:** `minSdk 26` · **المستهدف:** `targetSdk 36` (متطلب Google Play منذ 31 أغسطس 2026).
- **الحقن:** يدوي عبر `SigmaApplication` في هذه المرحلة؛ Hilt وRoom عند إضافة التخزين.
- **الخلفية:** Supabase + Vercel، وبلا خادم دائم في MVP.

## المساهمة | Contributing

اقرأ [`CONTRIBUTING.md`](CONTRIBUTING.md) و[`SECURITY.md`](SECURITY.md). لا تفتح Issue عامًا لثغرة أمنية.

## الترخيص | License

سيُحدَّد قبل أول إصدار عام — المرشّح: MPL-2.0 (متوافق مع GeckoView). حتى ذلك الحين، جميع الحقوق محفوظة.
