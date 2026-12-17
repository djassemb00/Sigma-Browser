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
./gradlew :app:bundleRelease       # AAB للنشر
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
