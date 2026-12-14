# Modon MC — مدون MC

تطبيق أندرويد صغير لاستيراد حزم ماينكرافت بيدروك (`.mcpack` / `.mcaddon` / `.mcworld`)
من الموبايل، وتسليمها للعبة، والاحتفاظ بمكتبة تقدر ترجعلها في أي وقت.

A small Android app that imports Minecraft Bedrock packs from the phone, hands
them to the game, and keeps a library you can go back to.

---

## بالعربي

### التطبيق بيعمل إيه

- **المكتبة:** قايمة بكل الحزم اللي استوردتها، بكل واحدة اسمها ونوعها وحجمها وتاريخ
  استيرادها وحالتها (اتسلمت للعبة ولا لسه). اضغط على أي حزمة وهيترجع تتبعت لماينكرافت
  من غير نت. من القايمة تقدر تمسحها من المكتبة.
- **استيراد:** تختار الملف من التنزيلات أو مدير الملفات، التطبيق ينسخه جوه مخزنه
  الخاص، يسجله في المكتبة، وبعدين يبعته لماينكرافت. ولو ماينكرافت مش متسطّبة، بيقولك
  كده بوضوح والحزمة تفضل محفوظة في المكتبة.
- **الإعدادات:** اللغة (عربي / إنجليزي / حسب النظام)، المظهر (فاتح / غامق / حسب
  النظام)، المساحة اللي المكتبة واخداها، مسح الملفات القديمة، وصف فيه الإصدار
  ولينك المستودع.

### ليه المكتبة سجل خاص بالتطبيق؟

أندرويد 11 (وما بعده) بيمنع أي تطبيق من القراءة أو الكتابة في مجلد ماينكرافت
(`Android/data/com.mojang.minecraftpe`). يعني مستحيل تطبيق يستورد الحزمة مباشرة
جوه اللعبة، أو يعرف إيه اللي اللعبة مسطّبته فعلاً.

الطريقة الوحيدة المدعومة إن التطبيق يبعت ملف للعبة بـ `ACTION_VIEW` مع رابط
`content://` من نوع FileProvider، وشرط إن الرابط ده ينتهي باسم الملف الحقيقي
وامتداده:

```
content://com.modonmc.app.fileprovider/packs/desert_creatures_v1.2.mcaddon
```

رابط MediaStore العادي مش بينفع لأنه مش بيحمل الاسم بالشكل ده. عشان كده التطبيق
بيحفظ نسخته الخاصة جوه `filesDir/packs` وبيشاركها مع اللعبة من مكانه.

معنى كده إن **المكتبة هي سجل التطبيق، مش مراية لماينكرافت شايفه**. لو مسحت حزمة من
هنا، اللي جوه اللعبة مش بيتأثر. ولو عايز تعرف الحزمة اتفعّلت ولا لأ، ده بيحصل جوه
اللعبة: افتح العالم ← تعديل ← الحزم ← فعّل.

### إزاي تبني الـ APK على GitHub (من غير لابتوب)

1. اعمل ريبو جديد اسمه `Modon-MC` على GitHub، وارفع محتويات الفولدر ده.
2. افتح تاب **Actions** في الريبو.
3. تشغيل `Build APK` بيبدأ لوحده مع كل push (أو دوس **Run workflow** يدوي).
4. لما يخلص، نزّل الـ APK من **Artifacts**:
   - `modon-mc-debug-apk` ← ده اللي تسطّبه على الموبايل.
   - `modon-mc-release-apk` ← نسخة release موقعة بمفتاح debug للتجربة بس (مش للنشر
     على Play).
5. على الموبايل: افتح الـ APK واسمح بالتثبيت من مصدر غير معروف.

مفيش Gradle wrapper متعمّد في الريبو. الـ workflow بيستخدم
`gradle/actions/setup-gradle` بنسخة Gradle مثبّتة (9.6.0) وبعدها بينادي `gradle`
مباشرة، عشان ما تحتاجش ترفع `gradle-wrapper.jar`.

### المواصفات

| | |
|---|---|
| اللغة | Kotlin + Jetpack Compose + Material 3 |
| الموديولات | موديول واحد `:app`، باكدج `com.modonmc.app` |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37 (أندرويد 17، أحدث نسخة مستقرة) |
| AGP / Gradle / Kotlin | 9.5.3 / 9.6.0 / 2.2.10 (Kotlin المدمج في AGP 9) |
| التخزين | ملف JSON واحد في مخزن التطبيق (`filesDir/library.json`) + نسخ الحزم في `filesDir/packs` |
| الخط | IBM Plex Sans Arabic مرفق في `res/font` (رخصة OFL) |

### هيكل المشروع

```
app/src/main/java/com/modonmc/app/
├── MainActivity.kt          // النافيجيشن، اللغة، المظهر
├── data/
│   ├── PackItem.kt          // موديل الحزمة وأنواعها
│   ├── LibraryStore.kt      // قراءة/كتابة library.json + المساحة
│   ├── SettingsStore.kt     // اللغة والمظهر
│   └── PackImporter.kt      // النسخ + FileProvider + ACTION_VIEW
└── ui/
    ├── LibraryScreen.kt     ├── ImportScreen.kt
    ├── SettingsScreen.kt    ├── HelpDialog.kt
    ├── Components.kt        └── theme/Theme.kt
```

### حدود النسخة الأولى

- مفيش تحميل من لينك، ومفيش قراءة لبيانات جوه الحزمة (نوعها ونسختها). النوع
  بيتحدد من الامتداد بس.
- شاشة تفاصيل الحزمة وشاشة "إيه اللي حصل" مش موجودين في النسخة دي.
- منتقي الملفات بيعرض كل الملفات، لأن أندرويد بيفلتر بنوع الملف (MIME) مش بالامتداد،
  وملفات `.mcpack` عادة بتتعرف كـ `application/octet-stream`. التطبيق بيتحقق من
  الامتداد بنفسه وبيرفض أي حاجة مش حزمة.
- التفعيل والمسح جوه اللعبة، زي ما الشرح فوق.

### الرخصة

MIT — شوف ملف [LICENSE](LICENSE).

---

## In English

### What it does

- **Library:** every imported pack with its name, type, size, import date and
  whether it has been handed to the game. Tap a row to send it to Minecraft
  again, offline. A row menu deletes it from the library.
- **Import:** pick a file from Downloads or a file manager. The app copies it
  into its own storage, records it in the library, then hands it to Minecraft.
  If Minecraft is not installed you get a clear message and the pack stays in
  the library.
- **Settings:** language (Arabic / English / follow system), theme (light /
  dark / follow system), the space the library uses, a clear-old-files action,
  and an About row with the version and the repository link.

### Why the library is the app's own record

Android 11 and later block every app from the Minecraft folder
(`Android/data/com.mojang.minecraftpe`). An app cannot install a pack into the
game directly, and cannot see what the game has installed.

The only supported route is an `ACTION_VIEW` intent carrying a `content://` URI
from a FileProvider, and that URI must end with the real filename and its
extension:

```
content://com.modonmc.app.fileprovider/packs/desert_creatures_v1.2.mcaddon
```

A plain MediaStore URI does not carry the name that way, which is why the app
keeps its own copy under `filesDir/packs` and shares it from there.

So **the library is the app's record, not a mirror of the game**. Deleting an
entry here does not touch anything inside Minecraft, and whether a pack is
actually enabled is only visible in the game: open the world, Edit, Packs,
Enable.

### Building the APK on GitHub (no laptop needed)

1. Create a repo named `Modon-MC` on GitHub and push this folder.
2. Open the **Actions** tab.
3. `Build APK` runs on every push, or start it with **Run workflow**.
4. When it finishes, download the APK from **Artifacts**:
   - `modon-mc-debug-apk` — this is the one to install.
   - `modon-mc-release-apk` — a release build signed with the debug key, for
     testing only (not for Play).
5. On the phone, open the APK and allow installing from unknown sources.

There is deliberately no committed Gradle wrapper. The workflow uses
`gradle/actions/setup-gradle` with a pinned Gradle version (9.6.0) and then
calls `gradle` directly, so no `gradle-wrapper.jar` has to be committed.

### Stack

| | |
|---|---|
| Language | Kotlin + Jetpack Compose + Material 3 |
| Modules | single `:app` module, package `com.modonmc.app` |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37 (Android 17, current stable) |
| AGP / Gradle / Kotlin | 9.5.3 / 9.6.0 / 2.2.10 (AGP 9 built-in Kotlin) |
| Storage | one JSON file in app storage (`filesDir/library.json`) plus copies in `filesDir/packs` |
| Font | IBM Plex Sans Arabic bundled in `res/font` (OFL) |

### Limits in this version

- No download-from-link and no reading of pack metadata inside the file; the
  type comes from the extension.
- The pack detail screen and the "what happened" screen are not included yet.
- The file picker shows all files: Android filters by MIME type, not extension, and
  `.mcpack` files usually report `application/octet-stream`. The app checks the
  extension itself and rejects anything that is not a pack.
- Enabling and uninstalling stay inside the game.

### Licence

MIT — see [LICENSE](LICENSE).
