# البناء والتشغيل | Build & run

## المتطلبات

| الأداة | الإصدار |
|---|---|
| Android Studio | أحدث إصدار مستقر (يدعم API 36) |
| JDK | 17 |
| Android SDK Platform | 36 |
| Gradle | عبر الـ wrapper (8.14.3) — لا تحتاج تثبيته |

## الأوامر

```bash
./gradlew :core:engine:testDebugUnitTest   # اختبارات UrlParser
./gradlew testDebugUnitTest                # كل الاختبارات
./gradlew assembleDebug                    # بناء APK
./gradlew installDebug                     # تثبيت على جهاز/محاكي
./gradlew lintDebug                        # فحص Lint
```

## ما يعمل الآن (v0.7.0)

- هيكل Gradle متعدد الوحدات: `:app` · `:core:designsystem` · `:core:data` · `:core:engine` · `:feature:browser` · `:feature:library` · `:feature:settings`.
- محرك GeckoView مع جلسة لكل تبويب، تبويب خاص، وتتبع حالة التحميل/العنوان.
- سجل ومفضلة دائمة في SQLite محلي، مع شاشات بحث/حذف/مسح.
- نجمة المفضلة في شريط العنوان، وقائمة المتصفح (خصوصي/سجل/مفضلة/إعدادات).
- حجب الإعلانات عبر WebExtension مدمجة: `core/engine/src/main/assets/blocker/`.
- إعدادات محرك البحث تُستخدم فعليًا في تحويل نص شريط العنوان.
- `UrlParser` + `SearchEngine` + `ThemeMode` + `PermissionMapper` + `BookmarkBackup` مع 22 اختبار وحدة (منها 3 لحالة واجهة المتصفح).
- أذونات المواقع (الموقع الجغرافي/الإشعارات) عبر نافذة موافقة؛ الأوتوبلاي المسموع صامت مسموح، وغير المعروف يُرفض.
- استعادة الجلسة: تُحفظ روابط التبويبات غير الخاصة عند `onStop` وتُعاد عند الإقلاع (بلا سجل رجوع بعد).
- المظهر: حسب النظام/فاتح/داكن من الإعدادات، ويُطبَّق فورًا.
- فتح الروابط من تطبيقات أخرى عبر `VIEW http/https`، مع حفظ الرابط إن وصل قبل اكتمال الاستعادة.
- التحميلات عبر `DownloadManager` إلى مجلد Downloads العام، مع اسم ملف آمن يحفظ الحروف العربية، ومدخل «التحميلات» في القائمة يفتح واجهة النظام.
- إغلاق كل التبويبات من شاشة التبويبات.
- اقتراحات محلية أثناء الكتابة من السجل والمفضلة (بلا خدمة اقتراحات خارجية، بلا إرسال ما تكتبه).
- تراجع عن إغلاق التبويب عبر `Snackbar` (لا يُسجَّل للتبويبات الخاصة).
- قائمة «آخر الزيارات» في الصفحة الرئيسية، تُحدَّث بعد كل زيارة.
- تصدير/استيراد المفضلة بصيغة Netscape HTML عبر SAF (`CreateDocument`/`OpenDocument`)، بلا أذونات تخزين، مع تنقية التكرار وتجاهل غير http(s).
- وضع سطح المكتب لكل تبويب عبر `GeckoSessionSettings.userAgentMode` ثم إعادة تحميل. القيمة لا تُحفظ بعد إعادة تشغيل التطبيق (مقصود: سلوك مؤقت لكل جلسة).
- فشل التحميل يُبلَّغ عبر `ProgressDelegate.onPageStop(success=false)` ثم Snackbar بـ«إعادة المحاولة»؛ الإيقاف اليدوي مميّز في المحرك ولا يُعدّ خطأً. **لا صفحة خطأ مخصصة بعد** (Gecko يعرض صفحته).
- «نسخ الرابط» عبر ClipboardManager من النظام.
- CI يبني ويشغّل الاختبارات على كل دفعة.

## ما لم يُنجز بعد (بترتيب الأولوية)

1. **اختبار البناء على toolchain حقيقي** — لم يُتحقق منه في بيئة الإعداد (لا JDK/Android SDK ولا وصول إلى Maven). أول خطوة محلية: `./gradlew assembleDebug`.
2. أذونات الكاميرا/الميكروفون (تتطلب `onAndroidPermissionsRequest` + طلب إذن وقت التشغيل من Activity).
3. استعادة الحالة الكاملة للتبويبات (سجل الرجوع) عبر `GeckoSession.SessionState` بدل الروابط فقط.
4. عدّاد العناصر المحجوبة لكل صفحة (الحجب يعمل، لكن الرقم غير معروض بعد).
5. وضع القارئ، المجموعات، وإدارة التحميلات داخل التطبيق (تقدم/إيقاف/إعادة).
6. تحديث العنوان عند تنقل SPA (نستخدم `onPageStart` فقط حاليًا).
7. التوقيع وإعداد Play Console.

## مصفوفة الإصدارات

كل الإصدارات في `gradle/libs.versions.toml`. نقاط حساسة:

- **`compileSdk = 36` / `targetSdk = 36`**: المتطلب الحالي لـ Google Play (منذ 31 أغسطس 2026). الإصدارات الأحدث من GeckoView قد تطلب `compileSdk 37`؛ عندها ارفع AGP وcompileSdk معًا (Android Studio Upgrade Assistant).
- **`geckoview`**: مثبّت على `150.0.20260415192539`. للتحقق من الأحدث:
  ```bash
  curl -s https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview/maven-metadata.xml | tail -20
  ```
  ثم حدّث القيمة، وأعد بناء واختبار التبويبات والتحميل والوضع الخاص.
- **`agp` / `kotlin`**: يجب أن يتوافقا؛ استخدم Upgrade Assistant بدل التعديل اليدوي.
- إذا فشل التزامن بسبب إصدار غير موجود، افتح المشروع في Android Studio واقبل اقتراح التحديث — لا تغيّر `compileSdk` وحده.

## لماذا لا يوجد Hilt/Room؟

المشروع يتعمّد أصغر عدد من معالجات الشيفرة (annotation processors) ليبقى البناء بسيطًا وقابلًا للتحقق. الحقن يدوي عبر `SigmaApplication`، والتخزين عبر `SQLiteOpenHelper` خلف واجهات `HistoryRepository` / `BookmarkRepository`. عند الحاجة إلى استعلامات أعقد أو مزامنة، الترحيل إلى Room + KSP يقتصر على `:core:data` دون لمس الواجهات.

## حاجب الإعلانات

- يقع في `core/engine/src/main/assets/blocker/` (manifest + background.js).
- يُثبَّت كإضافة مدمجة عند إنشاء `GeckoRuntime`: `installBuiltIn("resource://android/assets/blocker/")`.
- القائمة الحالية بذرة محافظة (~55 نطاقًا معروفًا). التوسّع يتم بتحديث الملف وإصدار نسخة جديدة، أو لاحقًا بتنزيل قوائم موقّعة.
- لتجربته: افتح موقعًا إخباريًا مزدحمًا بالإعلانات وقارن زمن التحميل/البيانات مع متصفح آخر.
- لا يحتاج الإذن `geckoViewAddons` لأنه لا يستخدم native messaging بعد.
- اختبار قواعد الحجب: `node tools/blocker_test.js` (يعمل في CI).

## فحص السقالة

`tools/check_scaffold.py` يتحقق من: syntax-adjacent structure, الحزم والاستيراد عبر الوحدات، مراجع الموارد في اللغتين، تطابق أسماء الوسائط المسماة مع تعريفات الدوال/data classes، وتكرار أسماء الوسائط في التعريف نفسه — وهذا الأخير كشف خطأً حقيقيًا قبل التصريف.

إذا فشل البناء بسبب API: راجع [`GECKO_API_AR.md`](GECKO_API_AR.md) — جرد كل واجهة GeckoView مستخدمة وأين تُصلَح.

## التحميلات

- تُعالج في `GeckoBrowserEngine.onExternalResponse` عبر `DownloadManager` (لا خادم وسيط).
- **لا تعمل مع الملفات المحمية بكوكيز/تسجيل دخول** بعد: `DownloadManager` لا يشارك كوكيز GeckoView. الحل المقبل: تنزيل عبر محرك Gecko + حفظ تدفّق.
- **التبويبات الخاصة لا تُنزّل** إطلاقًا — قرار خصوصية مقصود، موثّق في الكود.
- الاسم يُنظَّف من المحارف غير الصالحة مع إبقاء الحروف العربية (`\p{L}`).
- بلا إذن تخزين: على Android 10+ تُكتب الملفات في Downloads العام، وعلى 8/9 في مجلد التطبيق الخاص (بدل طلب إذن تخزين واسع).

## أذونات المواقع

- `PermissionMapper` يحوّل أسماء أذونات Gecko (`geolocation`, `desktop-notification`, `autoplay-*`) إلى أذونات المنتج.
- الأوتوبلاي يُمنح صامتًا؛ الموقع الجغرافي والإشعارات يظهران في `AlertDialog` مع اسم النطاق.
- ما لا نعرضه (كاميرا/ميكروفون/موقع دقيق عبر أندرويد) يُرفض افتراضيًا — أأمن من الموافقة الصامتة.

## استكشاف الأخطاء

| العرض | السبب المرجّح | الحل |
|---|---|---|
| `Could not resolve org.mozilla.geckoview` | مستودع Mozilla غير مُضاف أو الشبكة | تحقق من `settings.gradle.kts` → `maven.mozilla.org` |
| `Dependency requires compileSdk 37` | GeckoView أحدث من compileSdk | ارفع compileSdk/AGP أو اخفض إصدار GeckoView |
| `Duplicate class ...` | تعارض في Compose BOM | استخدم BOM واحدًا في كل الوحدات |
| شاشة سوداء عند التصفح | تعذّر إنشاء `GeckoRuntime` | تحقق من مساحة التخزين وABI الجهاز (arm64) |
