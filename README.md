# کوچیک · Kuchik

کاهش‌دهندهٔ حجم عکس و ویدیو، کاملاً آفلاین، با رابط فارسی و Material 3 Expressive.

> هر کاری که این اپ می‌کند روی گوشی خودت انجام می‌شود. هیچ مجوز اینترنتی وجود ندارد، هیچ آنالیتیکی نصب نیست و `allowBackup=false` است — یعنی داده‌ای برای ترک کردن دستگاه وجود ندارد.

---

## ساختار پروژه

| ماژول | مسئولیت |
|---|---|
| `:app` | اکتیویتی، ناوبری، تزریق وابستگی دستی (`Container`)، manifest |
| `:design` | تم، تایپوگرافی، شکل‌ها، حرکت، هپتیک، کامپوننت‌های مشترک، کاراکتر «کوچی» |
| `:core:model` | مدل‌های دامنه، `Format`، اعداد فارسی، تقویم جلالی، سریالایزرها |
| `:core:media` | موتور عکس (Bitmap/EXIF/HEIF/WebP) و ویدیو (Media3 Transformer)، حرارت، خطاها |
| `:core:data` | Room، DataStore، صف کار، MediaStore، WorkManager، نوتیفیکیشن، inbox |
| `:feature:home` | خانه، آنبوردینگ، انتخاب فایل |
| `:feature:image` | ویرایش/فشرده‌سازی یک عکس، برش، مقایسهٔ قبل‌وبعد |
| `:feature:video` | تنظیمات ویدیو، برش، HDR→SDR، برآورد حجم |
| `:feature:queue` | صف زنده، نتیجه |
| `:feature:settings` | زبان، تم، ارقام، پریست پیش‌فرض |
| `:feature:pro` | داشبورد، ابزارها (صدا/GIF/PDF/پوشه)، پریست‌های سفارشی |
| `:baselineprofile` | پروفایل پایه برای شروع سریع‌تر |

## وابستگی‌های کلیدی

AGP 9.5.3 · Kotlin 2.5.0 · Compose BOM 2026.12.00 (Material3 1.5.0) · Media3 1.11.1 · Room 2.8.5 · DataStore 1.3.0 · WorkManager 2.12.0 · Navigation 2.10.2 · KSP 2.3.16 · JDK 21

`compileSdk 37` · `targetSdk 37` · `minSdk 26`

## ساخت

```bash
export ANDROID_HOME=$HOME/.cache/android-sdk
./gradlew :app:assembleDebug
./gradlew :core:model:testDebugUnitTest
```

## سلامت پروژه — چیزهایی که عمداً انجام شده‌اند

- **۶ مجوز**، همه با دلیل: `FOREGROUND_SERVICE` (+`DATA_SYNC`, `MEDIA_PROCESSING`)، `POST_NOTIFICATIONS`، `RECEIVE_BOOT_COMPLETED`، `WAKE_LOCK`. هیچ مجوز اینترنت/مخاطبین/مکان.
- **۲۰۴ رشته** در ۹ ماژول با هم‌ارزی کامل `values`/`values-fa` و صفر کلید یتیم.
- **مهاجرت واقعی Room**: `MIGRATION_1_2` از روی schemaهای export‌شده نوشته شده؛ fallback مخرب فقط برای *downgrade* فعال است.
- **inbox**: فایل انتخاب‌شده پیش از صف‌شدن در حافظهٔ خصوصی کپی می‌شود تا مجوز موقت Photo Picker هرگز وسط کار از دست نرود.
- **کاراکتر «کوچی»**: صفر دارایی بیت‌مپی، فقط `Canvas`؛ انیمیشن‌ها فقط فاز draw را باطل می‌کنند و با Reduce motion یخ می‌زنند.
- **۱۵ تست واحد** برای منطق خالص (قالب‌بندی، اعداد، تقویم، سریالایزرها) — `:core:model:testDebugUnitTest`.
- **صفر** `!!`، `GlobalScope`، `runBlocking`، `TODO`، متن UI هاردکد.

## پیش‌نمایش

`preview/ui.html` یک بازسازی تک‌فایل و تعاملی از رابط است (۱۱ صفحه × ۳ تم × ۲ زبان) که بدون امولاتور هم می‌شود ظاهر را دید. `preview/screens.png` کانتکت‌شیت آن است.

## مستندات

- `PROGRESS.md` — تاریخ مرحله‌به‌مرحله (۰ تا ۱۷) با جزئیات هر باگ و رفعش
- `REPORT.md` — گزارش فنی، جدول باگ‌ها و تصمیم‌های معماری
- `QA.md` — چک‌لیست ۱۰ دقیقه‌ای تست دستی روی دستگاه واقعی
