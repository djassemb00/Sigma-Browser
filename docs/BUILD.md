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

## ما يعمل الآن (v0.9.0)

- هيكل Gradle متعدد الوحدات: `:app` · `:core:designsystem` · `:core:data` · `:core:engine` · `:feature:browser` · `:feature:library` · `:feature:settings`.
- محرك GeckoView مع جلسة لكل تبويب، تبويب خاص، وتتبع حالة التحميل/العنوان.
- سجل ومفضلة دائمة في SQLite محلي، مع شاشات بحث/حذف/مسح.
- نجمة المفضلة في شريط العنوان، وقائمة المتصفح (خصوصي/سجل/مفضلة/إعدادات).
- حجب الإعلانات عبر WebExtension مدمجة: `core/engine/src/main/assets/blocker/`.
- إعدادات محرك البحث تُستخدم فعليًا في تحويل نص شريط العنوان.
- `UrlParser` + `SearchEngine` + `ThemeMode` + `PermissionMapper` + `BookmarkBackup` مع 21 اختبار وحدة (3 لحالة واجهة المتصفح، 2 لقواعد أسماء المجموعات).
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
- فشل التحميل يُبلَّغ عبر `ProgressDelegate.onPageStop(success=false)` ثم تُعرض `LoadErrorScreen` (عربية) فوق العرض مع «إعادة المحاولة»/«إغلاق»؛ الإيقاف اليدوي مميّز في المحرك ولا يُعدّ خطأً. صفحة Gecko الداخلية تبقى تحت الشاشة.
- «نسخ الرابط» عبر ClipboardManager من النظام.
- المجموعات: `collections` + `collection_items` (DB v3، ترحيل إضافي)، تبويب في المكتبة مع فتح/طي وحذف عناصر، وحوار «حفظ في مجموعة» في المتصفح. **التبويبات الخاصة لا تستطيع الحفظ في مجموعة** (الخيار مخفي + حارس في الـ ViewModel).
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

## حالة البناء

آخر بناء ناجح على GitHub Actions: commit `e5f7935` — مهام CI الثلاث خضراء:
- `Scaffold consistency` + `Dependency audit` + حاجب الإعلانات
- `Build & test`: **21 اختبار وحدة** + `assembleDebug` + `assembleRelease` (R8)
- الإصدار `v0.9.0` يحمل APKs مقسّمة حسب المعمارية (ABI splits).

## بناء أول مرة (خطوة بخطوة)

```bash
# 1) تحقق من المتطلبات (JDK 17 + Android SDK 36)
tools/preflight.sh

# 2) إن لم يوجد SDK، ثبّته مرة واحدة:
#    Android Studio > SDK Manager > Android 16 (API 36) + Build-Tools 36.0.0
#    أو من سطر الأوامر:
sdkmanager "platforms;android-36" "build-tools;36.0.0"

# 3) ابنِ
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

إن لم يعرف Gradle مكان الـ SDK، أنشئ `local.properties` (مستثنى من Git):

```properties
sdk.dir=/path/to/Android/Sdk
```

### أخطاء شائعة وحلولها

| الخطأ | السبب | الحل |
|---|---|---|
| `SDK location not found` | لا `ANDROID_HOME` ولا `local.properties` | أضف `sdk.dir` |
| `Unsupported class file major version` | JDK أحدث/أقدم من 17 | استخدم Temurin 17 |
| `Could not resolve androidx.*` | لا وصول إلى `google()` / `mavenCentral()` | شبكة أو وكيل يمنع مستودعات Maven |
| `Could not resolve org.mozilla.geckoview` | `maven.mozilla.org` محجوب | تحقق من الوصول للمستودع |
| `uses-sdk:minSdkVersion 26 cannot be smaller` | مكتبة تتطلب API 26 | مقصود: `minSdk = 26` |
| `Missing class org.mozilla.*` عند release | قاعدة R8 ناقصة | قواعد GeckoView تأتي من AAR؛ لا تُضِف `-keep` عشوائيًا |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | `applicationIdSuffix .debug` | أزل النسخة القديمة |
| `Keystore was tampered with` | كلمة مرور/alias خاطئة في `keystore.properties` | صحّح القيم |

### CI

`.github/workflows/android.yml` يبني ويختبر ويشغّل `assembleRelease` على GitHub Actions. يحتاج فقط أن تكون Actions مفعّلة في المستودع وأن يكون الدفع إلى GitHub يعمل. إن تعذّر الدفع، تحقق من `git remote -v` وصلاحية بيانات الاعتماد.

## تدقيق الاعتماديات

`tools/dep_audit.py` يربط استيرادات كل وحدة (`androidx.compose.*`, GeckoView, coroutines…) بما هو معلن في `build.gradle.kts`، وينبّه إلى استيراد بلا اعتمادية صريحة — كشف فعلًا نقص `compose.foundation` في `:app`.

## بوابة الاتساق

`tools/consistency_gate.py` يقارن ما تقوله الوثائق بما في المستودع: عدد صفوف `docs/backlog.csv` وحالاتها مع أرقام `README.md` و`docs/REMAINING_AR.md` و`docs/PLAN_AR.md`، والإصدار مع رابط التنزيل، ووسم الإصدار المطلوب في `workflow_dispatch` مع `versionName`. السبب مباشر: وجدت بيدي ثلاث حالات انحراف (عدد بنود قديم، رابط إصدار متأخر، سطر تقدّم لم يُعَدّ حسابه)، والبوابة تمنع تكرارها في كل دفعة.

```bash
python3 tools/consistency_gate.py                  # على أي دفعة
python3 tools/consistency_gate.py --tag v0.37.0     # قبل إطلاق إصدار
```

## فحص السقالة

`tools/check_scaffold.py` يتحقق من: syntax-adjacent structure, الحزم والاستيراد عبر الوحدات، مراجع الموارد في اللغتين، تطابق أسماء الوسائط المسماة مع تعريفات الدوال/data classes، وتكرار أسماء الوسائط في التعريف نفسه — وهذا الأخير كشف خطأً حقيقيًا قبل التصريف.

إذا فشل البناء بسبب API: راجع [`GECKO_API_AR.md`](GECKO_API_AR.md) — جرد كل واجهة GeckoView مستخدمة وأين تُصلَح.

## الإصدار والتوقيع

انظر [`RELEASE_AR.md`](RELEASE_AR.md). باختصار: `keystore.properties` (مستثنى) يزوّد مفتاح الرفع، وبدونه يُوقَّع release بمفتاح debug للاختبار فقط، وR8 مفعّل.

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
