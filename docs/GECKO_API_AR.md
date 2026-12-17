# جرد واجهات GeckoView المستخدمة

> ✅ **تم التحقق بالبناء الفعلي** (GeckoView `150.0.20260415192539`, commit `e5f7935`).
> ما يلي يعكس ما نجح فعليًا، وليس تقديرًا.

الهدف: إذا فشل `./gradlew assembleDebug` بسبب عدم تطابق API، فإن هذا الملف يحدّد **أين** تبدأ. كل صف يشير إلى الاستخدام الفعلي في الكود، مع احتمال المخاطرة (لم يُصرَّف المشروع في بيئة التطوير لغياب JDK/Android SDK).

الإصدار المثبّت: `150.0.20260415192539` — انظر `gradle/libs.versions.toml`.

## 1. التهيئة والتشغيل

| API | الموضع | ملاحظات |
|---|---|---|
| `GeckoRuntime.create(context)` | `GeckoBrowserEngine.runtime` | موجود في كل إصدارات GeckoView |
| `runtime.webExtensionController.installBuiltIn(url)` | `GeckoBrowserEngine` | يحتاج GeckoView حديثًا؛ الإضافات المدمجة لا تحتاج توقيع Mozilla |
| `GeckoSession(GeckoSessionSettings)` | `GeckoBrowserEngine.createTab` | ✅ |
| `GeckoSessionSettings.Builder(context)` + `build()` | `GeckoBrowserEngine.createTab` | ✅ |
| `session.open(runtime)` / `session.close()` | `GeckoTab.open/close` | ✅ |
| `session.loadUri(uri)` / `reload()` / `stop()` / `goBack()` / `goForward()` | `GeckoTab` | ✅ |

## 2. عرض الصفحة

| API | الموضع | ملاحظات |
|---|---|---|
| `GeckoView(context)` + `setSession` + `releaseSession` | `BrowserViewport` | ✅ |
| `GeckoSession.setActive(Boolean)` | `BrowserViewport` | ✅ (يُستدعى عبر setSession/releaseSession في Compose) |

## 3. الندّابات (Delegates)

| الندّاب | الاستخدام |
|---|---|
| `ProgressDelegate.onPageStart/onPageStop/onProgress/onSecurityChange` | العنوان، التحميل، القفل |
| `NavigationDelegate.onCanGoBack/onCanGoForward` | أزرار الرجوع/التقدّم |
| `ContentDelegate.onTitleChange/onCloseRequest` | العنوان وإغلاق `window.close()` |
| `ContentDelegate.onExternalResponse(session, WebResponse)` | التحميلات (الاسم/النوع من ترويسات `webresponseinfo-*`) |
| `PermissionDelegate.onContentPermissionRequest` | أذونات المواقع |

## 4. أذونات المواقع

- `PermissionDelegate.ContentPermission.permission` (نص) و`ContentPermission.uri` (قد يكون `null` — عولج بـ `?: ""`).
- `ContentPermission.permission` هو **int** (وليس String).
- `onContentPermissionRequest(session, perm)` يعيد `GeckoResult<Int>`؛ القبول/الرفض عبر `ContentPermission.VALUE_ALLOW` / `VALUE_DENY`، ويُكمل النتيجة لاحقًا عند قرار المستخدم (`GeckoResult.complete`).
- الثوابت المستخدمة: `PERMISSION_GEOLOCATION`, `PERMISSION_DESKTOP_NOTIFICATION`, `PERMISSION_AUTOPLAY_AUDIBLE`, `PERMISSION_AUTOPLAY_INAUDIBLE`.

## 5. التحميلات

- `WebResponseInfo.uri/filename/contentType` — موجودة في الإصدارات الحديثة؛ `contentLength` غير مستخدم.
- `DownloadManager` من نظام أندرويد (ليس GeckoView).

## 6. أخطاء واجهة واجهناها وأُصلحت

| الخطأ | الصواب |
|---|---|
| `onContentPermissionRequest(session, permission, callback)` | `onContentPermissionRequest(session, perm): GeckoResult<Int>` مع `ContentPermission.VALUE_ALLOW/VALUE_DENY` |
| `ContentPermission.permission` كـ String | هو **int** (`PERMISSION_GEOLOCATION` …) |
| `onProgress` | `onProgressChange` |
| `GeckoSession.WebResponseInfo` | `org.mozilla.geckoview.WebResponse` |
| `GeckoView.setSession(null)` | `releaseSession()` |
| `GeckoSessionSettingsSettings` | خطأ استيراد مكرر — لا تُكرر الاستيرادات |

## 7. وضع سطح المكتب

- `session.settings.userAgentMode` (خاصية Kotlin من `setUserAgentMode/getUserAgentMode`).
- `GeckoSessionSettings.USER_AGENT_MODE_DESKTOP` و`USER_AGENT_MODE_MOBILE`.
- **أعلى نقطة مخاطرة في الإصدار 0.6.0**: إذا اختلف الاسم، فالسطر في `GeckoBrowserEngine.setDesktopMode` هو أول ما يُصلَح.

## 7. إن فشل البناء

1. اقرأ أول خطأ `Unresolved reference` وحدّد الصف هنا.
2. راجع Javadoc الإصدار المثبّت: `https://mozilla.github.io/geckoview/javadoc/` (اختر نفس رقم الإصدار).
3. بدائل جاهزة:
   - `userAgentMode` ↔ `userAgentOverride` (نص UA كامل).
   - `onExternalResponse` ↔ `ContentDelegate.onDownload` في الإصدارات الأحدث.
4. بعد الإصلاح: `python3 tools/check_scaffold.py` ثم `./gradlew assembleDebug`.
