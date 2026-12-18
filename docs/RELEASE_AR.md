# إصدار Sigma Browser

## 1. مفتاح التوقيع (مرة واحدة)

```bash
keytool -genkeypair -v \
  -keystore sigma-release.jks \
  -alias sigma \
  -keyalg RSA -keysize 4096 -validity 10000
```

- احفظ `sigma-release.jks` خارج المستودع، وكلمة المرور في مدير أسرار.
- عند رفع AAB مع **Play App Signing**، هذا الملف هو *upload key* ويمكن استبداله لاحقًا دون فقدان التحديثات.

## 2. `keystore.properties`

```properties
storeFile=sigma-release.jks
storePassword=…
keyAlias=sigma
keyPassword=…
```

- `storeFile` يُحسب من جذر المشروع.
- الملف و`*.jks` مستثنيان في `.gitignore`. النموذج: `keystore.properties.example`.
- إن لم يوجد الملف: يُوقَّع `release` بمفتاح debug **للاختبار المحلي فقط**، ولا يحذّرك Gradle تلقائيًا — **Google Play يرفض** هذا الأثر عند الرفع.

## 3. البناء

```bash
./gradlew :app:assembleRelease     # APK
./gradlew :app:bundleRelease -PsigmaBundle=true   # AAB للنشر (بلا ABI splits)
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## 4. R8

- `isMinifyEnabled` و`isShrinkResources` مفعّلان في `release`.
- قواعد GeckoView تأتي من AAR نفسه (consumer rules)؛ `app/proguard-rules.pro` يحتوي فقط `SourceFile/LineNumberTable`.
- CI يشغّل `:app:assembleRelease` في كل دفعة لاكتشاف مشاكل shrinker مبكرًا.

## 5. قائمة Google Play

| البند | الحالة المطلوبة |
|---|---|
| `targetSdk` | 36 — إلزامي للتحديثات الجديدة من 31 أغسطس 2026 (تمديد إلى 1 نوفمبر 2026 عند الحاجة) |
| Data safety | لا خادم ولا جمع بيانات: السجل/المفضلة/المجموعات/الجلسة محلية. صرّح بذلك بدقة |
| سياسة الخصوصية | رابط منشور مبني على `docs/PRIVACY_AR.md` |
| الإعلانات | لا |
| الأذونات | `INTERNET` فقط — يجب أن تطابق تصريح Data safety |
| App access | لا يوجد تسجيل دخول |
| التصنيف العمري | استبيان Play |
| اختبار مغلق | الحسابات الشخصية الجديدة تحتاج 12 مختبرًا لمدة 14 يومًا قبل الإنتاج |
| صفحة المتجر | SIG-080: عنوان، وصف، 8 لقطات، أيقونة، فيديو 30ث |

## 6. الإصدارات

- `versionCode` يزيد في كل رفع (الحالي 9).
- `versionName` دلالي (`0.9.0`).
- لا ترفع أبدًا أثرًا موقّعًا بمفتاح debug.

## 5. AAB للنشر على Play

```bash
./gradlew :app:bundleRelease -PsigmaBundle=true
# الناتج: app/build/outputs/bundle/geckoRelease/app-gecko-release.aab
```

- Play يرفض `applicationId` مسجّلًا سابقًا، ويرفض أيضًا AAB موقّعًا بمفتاح debug.
- فعّل **Play App Signing** عند أول رفع؛ حينها `sigma-release.jks` يصبح *upload key* فقط ويمكن استبداله عند الفقدان.
- `versionCode` يجب أن يزيد في كل رفع، و`versionName` لا يهمّ Play.

## 6. خريطة بقية الإصدار

| المرحلة | الملف |
|---|---|
| الاختبار المغلق و14 يومًا | [`CLOSED_TESTING_AR.md`](CLOSED_TESTING_AR.md) |
| نصّ صفحة المتجر واللقطات | [`STORE_LISTING_AR.md`](STORE_LISTING_AR.md) |
| Data safety وتقييم المحتوى | [`DATA_SAFETY_AR.md`](DATA_SAFETY_AR.md) |
| معايير Go/No-Go والإطلاق التدريجي | [`GO_NO_GO_AR.md`](GO_NO_GO_AR.md) |
| سياسة الخصوصية | [`PRIVACY_AR.md`](PRIVACY_AR.md) |
| الأداء والقياس | [`PERF_AR.md`](PERF_AR.md) |
| الأخطاء ومستوياتها | [`ERRORS_AR.md`](ERRORS_AR.md) |
