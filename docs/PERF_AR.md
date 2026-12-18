# الأداء والحجم | Performance & size

هذا الملف يوثّق **كيف يُقاس** الأداء في Sigma Browser، وما الذي تغيّر في 0.17.0، وحدود الحجم المفروضة في CI.

## 1. الإقلاع البارد (Cold start)

التطبيق يستدعي `reportFullyDrawn()` بعد رسم أول إطارين من الشاشة الرئيسية، لا بعد إنشاء الـ Activity. لذلك:

- **Play Vitals** يقرأ هذا المؤشّر مباشرة.
- على الجهاز، الأمر التالي يعطي الزمن حتى «مرسومة بالكامل»:

```bash
adb shell am start -W -n app.sigma.browser/.MainActivity
adb logcat -d | grep -i "Fully drawn"
```

في الإصدارات التجريبية، `am start -W` يطبع:

```
TotalTime: 842
WaitTime: 905
```

`TotalTime` هو الزمن حتى أول إطار، و`Fully drawn` في اللوجكات هو الزمن حتى اكتمال الشاشة الرئيسية. **المطلوب على جهاز متوسط (Android 12، أربع سنوات): أقل من 1500 مللي ثانية.**

## 2. ما تغيّر ولماذا

| التغيير | الأثر المتوقّع | كيف تتحقق |
|---|---|---|
| `reportFullyDrawn()` بعد إطارين | لا يسرّع التطبيق نفسه، لكنه يجعل الزمن **قابلًا للقياس** بدل التخمين | `am start -W` + logcat |
| نقل حالة حقل البحث إلى داخل `SearchCard` | كل ضغطة مفتاح كانت تعيد تركيب شبكة الاختصارات وقائمة آخر الزيارات؛ الآن يُعاد تركيب البطاقة وحدها | `Layout Inspector → Recomposition counts` عند الكتابة |
| `Semaphore(4)` في `FaviconCache` | الشاشة الرئيسية تطلب 8 أيقونات + آخر الزيارات + التبويبات معًا؛ بلا حدّ تُفتح عشرات السوكيتات وتزاحم الصفحة التي تنتظرها | عدد الطلبات المتزامنة في `chrome://net-export` غير متاح هنا، راقب `logcat` وزمن ظهور الأيقونات |
| `StrictMode` في بناء Debug فقط | أي قراءة/كتابة قرص أو شبكة على الخيط الرئيسي تظهر في logcat بدل أن تتحوّل إلى إطار متجمّد في الإنتاج | `adb logcat -s StrictMode` |
| تقليص اللغات إلى `ar` + `en` | إزالة ترجمات AndroidX/Material غير المستخدمة من `resources.arsc` | فرق حجم `sigma-lite.apk` |

## 3. الحجم وحدوده

CI يطبع لكل ملف APK:

```
::notice title=app-lite-arm64-v8a-release.apk::1.5 MB on disk — classes.dex 2.1 MB, res 0.7 MB …
```

ويفشل البناء إذا تُجاوزت **ميزانية الحجم**:

| النكهة | الميزانية | السبب |
|---|---|---|
| `lite` | 3 MiB | وعد «يُنزَّل في ثانية» |
| `gecko` | 100 MiB | السقف العملي مع `libxul.so` (~63 MiB) |

الميزانية ليست هدفًا جماليًا: هي إنذار مبكّر. إذا ظهرت مكتبة جديدة ترفع lite من 1.5 إلى 1.8 MiB يجب أن يكون القرار واعيًا، لا حادثًا.

### ما لا يمكن تقليصه
- `libxul.so` في نسخة Gecko: محرك التخطيط وJavaScript كاملًا.
- `classes.dex` (~2.1 MiB): Compose + AndroidX + كود التطبيق بعد R8.

### ما يقلّصه 0.17.0
- `resourceConfigurations = [ar, en]` — لا تُشحن ترجمات لا تظهر أبدًا.
- استثناءات `META-INF/*.version` و`META-INF/*.kotlin_module` و`kotlin/**` و`DebugProbesKt.bin`.
- `dependenciesInfo.includeInApk = false`.

## 4. القياس على جهاز ضعيف

المطلوب قبل قرار الإطلاق (SIG-072):

1. جهاز بذاكرة 2–3 GB، Android 9–11.
2. فتح 10 تبويبات، التنقل بينها، والعودة للرئيسية.
3. تسجيل: `am start -W` ثلاث مرات باردة (`adb shell am force-stop` بينها).
4. `adb shell dumpsys gfxinfo app.sigma.browser framestats` بعد تمرير 30 ثانية، والنظر إلى `Janky frames`.

هذه الأرقام تُسجَّل في تقرير الإطلاق، لا تُخمَّن.
