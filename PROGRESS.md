# کوچیک (Kuchik) — فشرده‌سازی عکس و ویدیو

وضعیت پیشرفت مرحله‌به‌مرحله. هر مرحله با بیلد سبز تمام می‌شود.

## مرحله ۰ — پایه پروژه ✅

- [x] ۱۰ ماژول + `settings.gradle.kts` + version catalog (`gradle/libs.versions.toml`)
- [x] AGP 9.5.3 · Gradle 9.9.4 · Kotlin 2.5 · Compose BOM 2026.12.00 · material3 1.5.0 · minSdk 26 · compile/target 37
- [x] بیلد release: `isMinifyEnabled` + `isShrinkResources` + `proguard-android-optimize.txt` + `abiFilters` (arm64-v8a، armeabi-v7a)
- [x] `localeFilters = ["fa","en"]` (حذف زبان‌های دیگر از منابع)
- [x] SplashScreen رسمی (`Theme.SplashScreen`)، `Application` بدون `onCreate`، همه‌چیز `by lazy`
- [x] فونت Vazirmatn variable با `pyftsubset`: ۲۴۱KB → **۱۷۲KB**، محور `wght` ۱۰۰..۹۰۰ حفظ شد، ۸۹۱ گلیف
- [x] DataStore: `language`, `theme`, `proMode`, `persianDigits`, `defaultPreset`, `dynamicColor`
- [x] Navigation Compose با routeهای type-safe (`@Serializable`) + `SharedTransitionLayout` در ریشه
- [x] `android:enableOnBackInvokedCallback="true"`

تصمیم‌های حجم: `material-icons-extended`، Coil/Glide، Hilt، Firebase استفاده نشد؛ فونت ساب‌ست شد؛ `buildConfig=false`؛ R8 full mode + shrinkResources.

## مرحله ۱ — سیستم طراحی (`:design`) ✅

- [x] `Motion`: `spatialFast/Default/Slow`، `effectsFast/Default`، `countUp` + نسخه‌های `Dp` و `Color` (همه انیمیشن‌های اپ فقط از این توکن‌ها)
- [x] تم روشن/تاریک/AMOLED (#000) + dynamic color در ۱۲+ و پالت ثابت پایین‌تر؛ `MaterialExpressiveTheme` + `MotionScheme.expressive()`
- [x] تایپوگرافی Vazirmatn variable در کل اسکیل (Display/Headline/Title/Body/Label)
- [x] شکل‌ها: `KuchikShapes` + `MaterialShapes.Cookie9Sided` (دکمه اصلی)، `Cookie4Sided` (چیپ انتخاب‌شده)، `SoftBurst`
- [x] کامپوننت‌ها: `PrimaryAction`، `SoftCard`، `SegmentedChoice`، `PillSlider` (مقدار زنده + هپتیک هر پله)، `ResultBadge`، `ProgressWave`، `BottomPanel`
- [x] فشردن: `Modifier.pressScale` (۰.۹۶ با `spatialFast` و برگشت فنری)
- [x] پس‌زمینه AGSL (`RuntimeShader` ۱۳+) با fallback `Brush.linearGradient`، گلو دکمه اصلی با بلور + آلفا در `graphicsLayer`
- [x] ریپل سفارشی با `IndicationNodeFactory` (بدون کتابخانه)
- [x] هپتیک: `SegmentFrequentTick` با fallback `TextHandleMove` زیر API 30، و `Confirm` برای اتمام
- [x] Reduce Motion بر اساس `ANIMATOR_DURATION_SCALE` با `ContentObserver` (شیدر/گلو/فشردن خاموش، تغییر حالت فوری)
- [x] خواندن state انیمیشن فقط داخل `graphicsLayer {}` / `drawBehind {}` / `semantics`

## مرحله ۲ — موتور عکس ✅

- [x] `probe` با `inJustDecodeBounds` (بدون دیکود کامل): ابعاد، mime، حجم، orientation، وجود GPS
- [x] دیکود هدف‌دار: `ImageDecoder.setTargetSize` در ۲۸+، `inSampleSize` توان ۲ پایین‌تر، مقیاس پله‌ای半分
- [x] عکس > ۶۴ مگاپیکسل: `BitmapRegionDecoder` با تایل ۲۰۴۸×۲۰۴۸ و بازتولید تکه‌ای
- [x] انکودرها: JPEG، WebP lossy/lossless (۳۰+ و fallback `WEBP`)، PNG، HEIC با `HeifWriter` فقط در صورت وجود انکودر سخت‌افزاری HEVC
- [x] حجم هدف: جستجوی باینری کیفیت (۱..۱۰۰، حداکثر ۷ تکرار) + کاهش ابعاد ×۰.۹ تا ۴ دور؛ پذیرش در بازه ≤هدف
- [x] تخمین حجم: کراپ مرکزی ۵۱۲×۵۱۲ + extrapolate با نسبت مساحت (`estimate`)
- [x] پیشنهاد هوشمند (`suggest`): شمارش رنگ → گرافیک/اسکرین‌شات ⇒ WebP lossless؛ عکس طبیعی ⇒ کیفیت با SSIM ≥ ۰.۹۵ روی کانال روشنایی (پیاده‌سازی SSIM دست‌نویس)
- [x] resize: پیکسل/پریست (۱۰۸۰p، ۲۰۴۸، ۴K) + کراپ و چرخش و فلیپ در `ImageTransforms`
- [x] EXIF: `KEEP_ALL` / `STRIP_GPS` / `STRIP_ALL` با کپی تگ‌های مجاز و ریست orientation
- [x] پیش‌نمایش قبل/بعد: `CompareCanvas` با clipRect متحرک، `TransformState` مشترک برای zoom/pan، و `RegionPreview` با `BitmapRegionDecoder` در zoom پیکسلی
- [x] کراپ با نسبت‌های آزاد/۱:۱/۴:۳/۱۶:۹، دسته‌های ۴۸dp کشیدنی و snap فنری (`Motion.spatialDefaultRect`)
- [x] اجرا روی `Dispatchers.Default.limitedParallelism(min(cores/2, 4))` با `ensureActive()` بین مراحل و آزادسازی Bitmapها

## مرحله ۳ — موتور ویدیو ✅

- [x] `probe` با `MediaMetadataRetriever` + `MediaExtractor`: کدک، رزولوشن، fps، بیت‌ریت، مدت، چرخش، HDR (color-transfer)، تعداد ترک صدا
- [x] `supportedCodecs()` از `MediaCodecList` (فقط انکودر غیرنرم‌افزاری) + سقف ارتفاع از `videoCapabilities`
- [x] `Transformer.Builder` با `setVideoMimeType` و `DefaultEncoderFactory` + `VideoEncoderSettings` (CBR/VBR) و `setEnableFallback(false)`
- [x] افکت‌ها: `Presentation.createForHeight`، `Crop` (NDC)، `ScaleAndRotateTransformation`، `FrameDropEffect`، `SpeedChangeEffect`
- [x] حجم هدف: `videoKbps = (target*8*0.96/dur)/1000 − audioKbps` و تکرار خودکار با بیت‌ریت ×۰.۹ اگر خروجی از هدف بزرگ‌تر شد
- [x] تخمین: فرمول بیت‌ریت + `estimateBySample` (انکود ۳ ثانیه میانی و extrapolate)
- [x] صدا: حذف / حفظ / AAC ۶۴-۹۶-۱۲۸ با `AudioEncoderSettings` + `SonicAudioProcessor` برای تغییر سرعت
- [x] Trim با `ClippingConfiguration`؛ تایم‌لاین فریم با `getScaledFrameAtTime(OPTION_CLOSEST_SYNC)` و `LruCache` ی‌هشتم رم
- [x] HDR→SDR با `Composition.setHdrMode(HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)`
- [x] اجرا: `CoroutineWorker` + `setForeground` (نوع `mediaProcessing` در ۳۵+ و `dataSync` پایین‌تر)، Transformer روی looper اصلی و `ProgressHolder` هر ۲۰۰ms
- [x] نوتیفیکیشن پیشرفت + ETA + دکمه لغو (`BroadcastReceiver` → `cancelWorkById`) و نوتیفیکیشن پایان با اشتراک‌گذاری/نمایش
- [x] Room (KSP) برای وضعیت Job، `requeueStale()` برای بازگردانی `RUNNING`→`QUEUED` و حذف فایل نیمه‌کاره در شکست/لغو
- [x] حرارت: `ThermalMonitor` با `addThermalStatusListener`؛ `SEVERE` → تک‌رشته، `CRITICAL` → مکث و `Result.retry()` با پیام ساده

## مرحله ۴ — صف و دسته‌ای ✅

- [x] `JobQueue` با `Channel` (سیگنال) + `Semaphore`: عکس = `min(cores/2, 4)` و ویدیو = ۱ (ویدیو از طریق WorkManager با `await`)
- [x] اولویت واقعی با `PriorityQueue`: کاربر > دسته‌ای > پوشه تحت نظر (`JobPriority.USER/BATCH/WATCHED`)
- [x] بازیابی پس از kill: `requeueStale()` + بارگذاری مجدد Jobهای `QUEUED` از Room داخل صف
- [x] انتخاب چندتایی با `rememberMediaPicker` (`PickMultipleVisualMedia`) و انتخاب کل آلبوم با `AlbumQuery` روی MediaStore
- [x] ذخیره با `MediaStore`: `RELATIVE_PATH = Pictures|Movies/Kuchik`، `IS_PENDING=1` هنگام نوشتن و `0` پس از پایان؛ برای API<29 نوشتن در `files/exports` + `FileProvider`
- [x] جایگزینی اصل با `MediaStore.createWriteRequest` / `createDeleteRequest` (فقط API 30+) و صرفاً پس از چک سلامت خروجی (دیکود تصویر / مدت ویدیو > 0)
- [x] الگوی نام‌گذاری با `{name}`، `{date}`، `{index}`، `{preset}` + پاک‌سازی نام
- [x] `ResultSummary` + `List<Job>.summary()` (قبل/بعد، درصد، تعداد، مدت)
- [x] خطاها: `Reason` → پیام فارسی/انگلیسی با `messageRes()`، پیشنهاد «تنظیمات امن‌تر» و متد `retry(id)` در صف
- [x] حرارت در صف: `SEVERE` → پردازش سریال با گیت، `CRITICAL` → مکث با تأخیر تا خنک شدن

## مرحله ۵ — رابط ساده ✅

- [x] صفحه اصلی سه‌کارتی («فضای آزادشده»، عکس‌ها، ویدیوها) روی پس‌زمینهٔ Aurora + پرش سریع به صف و تنظیمات
- [x] «کوچک‌کن خودکار»: فایل‌هایی که از قبل کوچک‌اند (`AutoShrink`) رد می‌شوند و تعدادشان به کاربر اعلام می‌شود
- [x] پریست‌ها: شش پریست مشترک عکس/ویدیو (`Presets`) با انتخاب سریع در خانه و انتخاب پیش‌فرض در تنظیمات
- [x] صفحه تنظیمات یک‌صفحه‌ای: زبان، ظاهر (شامل AMOLED)، رنگ پویا، ارقام فارسی، حالت حرفه‌ای، پریست پیش‌فرض و یادداشت حریم خصوصی
- [x] تخمین زنده: صفحهٔ عکس با مقایسهٔ قبل/بعد، اسلایدر کیفیت ۴۰–۱۰۰ و تخمین حجم با debounce ۲۲۰ms
- [x] Share Sheet: `ACTION_SEND`، `ACTION_SEND_MULTIPLE` و `ACTION_VIEW` برای `image/*` و `video/*` (uvr های اشتراکی مستقیم به صف می‌روند)
- [x] صفحه نتیجهٔ متحرک با count-up (`Motion.countUp`) و `ResultBadge` برای قبل/بعد/زمان
- [x] Shared element: کارت «فضای آزادشده» بین خانه و صفحهٔ نتیجه (`NavSharedScope` + `Modifier.sharedKey`)
- [x] آنبوردینگ سه‌صفحه‌ای (`HorizontalPager`) با ذخیرهٔ وضعیت در DataStore
- [x] حالت خالی/خطا: `EmptyState`، `ErrorNote` و دکمهٔ «دوباره تلاش کن» بر پایهٔ `Reason` در صف
- [x] UDF در همهٔ صفحه‌ها: `ViewModel` + `StateFlow<UiState>` + `sealed interface Intent` (خانه، عکس، صف، نتیجه، تنظیمات)
- اعتبارسنجی مرحله ۵: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` (شامل intent-filterهای Share) BUILD SUCCESSFUL.

## مرحله ۶ — حرفه‌ای ✅

- [x] کلید حالت حرفه‌ای در تنظیمات؛ با روشن‌شدن آن پنل‌های پیشرفته و نقشهٔ «داشبورد/ابزارها/پریست‌ها» در خانه ظاهر می‌شوند
- [x] پنل پیشرفتهٔ عکس: فرمت (WebP/JPEG/WebP بی‌اتلاف/PNG)، سیاست متادیتا، متن و جای واترمارک (اعمال در `WatermarkPainter` پیش از کدگذاری)
- [x] پنل پیشرفتهٔ ویدیو: کدک (H.264/HEVC)، رزولوشن، بیت‌ریت، صدا، سرعت و HDR→SDR با تخمین زنده
- [x] پریست سفارشی در Room (`presets`، نسخهٔ ۲ دیتابیس) + خروجی/ورود JSON و اشتراک فایل متنی
- [x] استخراج صدا با Media3 (`setRemoveVideo(true)`, AAC 128) و ذخیره در `Downloads/Kuchik`
- [x] GIF دست‌نویس: کوانتیزهٔ median-cut (`GifPalette`) + LZW و بلوک‌بندی GIF (`GifLzw`) + هدر/تأخیر/لوپ (`GifEncoder`) از ۱۶ فریم ویدیو
- [x] عکس‌ها به PDF با `PdfDocument` (صفحهٔ A4، جای‌گذاری متناسب)
- [x] پوشهٔ تحت نظر: `FolderWatchWorker` تناوبی ۳۰ دقیقه‌ای + `WorkScheduler` و اجرای خودکار با اولویت `WATCHED`
- [x] داشبورد فضای آزادشده: مجموع، درصد، قبل/بعد، تعداد و آخرین نتیجه‌ها
- [x] ویجت/QSTile: به‌دلیل هزینهٔ حجم و نگهداری اضافه نشد (طبق «فقط اگر ارزان بود»)
- اعتبارسنجی مرحله ۶: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` با Room نسخهٔ ۲ و ماژول جدید `:feature:pro` BUILD SUCCESSFUL.

## مرحله ۷ — سرعت و حجم ✅

- [x] ماژول `:baselineprofile` با `com.android.test` + پلاگین `androidx.baselineprofile` و `BaselineProfileGenerator` (دو سناریوی startup و مسیر تنظیمات) — تنها کد تست پروژه، دقیقاً همان استثنای مجاز
- [x] اتصال مصرف‌کننده در `:app`: `baselineProfile { saveInSrc = true }`، بیلدتایپ `benchmark` (initWith release) و `profileinstaller`
- [x] `app/src/main/baseline-prof.txt` به‌عنوان starter profile (توسط generator بازنویسی می‌شود)
- [x] `@Immutable` روی همهٔ `UiState`ها (خانه، عکس، ویدیو، صف، نتیجه، داشبورد، پریست، ابزارها) برای پایدارسازی خوانش‌های Compose
- [x] `key` + `contentType` در همهٔ `LazyColumn`ها (صف و داشبورد)
- [x] کش پیش‌نمایش با `LruCache` به اندازهٔ یک‌هشتم RAM (عکس: `ImageEngineImpl.previews`، ویدیو: `TimelineFrames` با `sizeOf` بایتی)
- [x] جریان‌بخشی و کاشی‌بندی: کپی بافری در همهٔ مسیرهای فایل + `BitmapRegionDecoder` برای پیش‌نمایش ناحیه‌ای
- [x] لغو واقعی کارها: `JobQueue.cancel()` (حذف از صف، `cancelWorkById` برای ویدیو، کنسل کردن coroutine در حال اجرا و ثبت `Reason.CANCELLED`) + دکمهٔ «لغو» در صف
- [x] قواعد R8: نگه‌داشتن serializerهای kotlinx، موجودیت‌های Room، Worker/Receiverهای WorkManager، حذف `Log.v/d/i` در نسخهٔ release، `-dontwarn` موجه برای Media3/Compose
- [x] دارایی‌ها فقط وکتور: پروژه هیچ PNG/WebP ندارد (آیکون تطبیقی + `ic_logo` برداری، `ic_notification` برداری)
- اعتبارسنجی مرحله ۷: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL و `:baselineprofile:compileNonMinifiedReleaseKotlin` هم BUILD SUCCESSFUL.

## مرحله ۸ — دسترس‌پذیری و محلی‌سازی ✅

- [x] RTL کامل: `supportsRtl`، تأمین `LocalLayoutDirection` فارسی در `LocalizedContent`، همهٔ چیدمان‌ها با `start/end`، هدر مشترک `KuchikHeader` و آینه‌شدن کامل `PillSlider` (کشیدن، پر شدن و دستگیره)
- [x] `formatNumber()` مرکزی: `Numbers` + `Formatters` (bytes/duration/percent/count/date) و `LocalPersianDigits` از تنظیمات؛ همهٔ اعداد رابط کاربری از این مسیر می‌گذرند و رشته‌های عددی به `%1$s` تغییر کردند
- [x] تاریخ شمسی: `PersianCalendar` (تبدیل میلادی→جلالی، نام ماه‌ها fa/en، `format` و `short`) و نمایش تاریخ امروز در داشبورد
- [x] TalkBack: `ResultBadge` با `contentDescription` ادغام‌شده، `ProgressWave` و `PillSlider` با `progressBarRangeInfo`/`setProgress`، عنوان‌ها با `heading()`
- [x] هدف لمسی ۴۸dp: `Modifier.tapTarget()` روی دکمه‌های هدر، صف و ترتیب‌های صفحه
- [x] فونت ۲۰۰٪: اسکرول عمودی در همهٔ صفحه‌ها، بدون ارتفاع ثابت برای متن‌ها، برچسب اسلایدر `labelSmall` تا با بزرگ‌ترین مقیاس هم نبرد
- [x] کنتراست ۴.۵:۱: اندازه‌گیری همهٔ جفت‌های متن/زمینهٔ اصلی — کمینه ۵.۳۵:۱ (روشن: primary/surface) و ۷.۰۴:۱ (تیره: onPrimaryContainer/primaryContainer)
- اعتبارسنجی مرحله ۸: `:app:compileDebugKotlin` (به‌همراه `:design` و `:feature:pro` که دوباره کامپایل شدند) BUILD SUCCESSFUL.

## مرحله ۹ — حریم خصوصی و پایداری ✅

- [x] کمینه‌سازی مجوزها — مجموعهٔ نهایی فقط ۶ مورد، همه در حال استفاده:
  - `POST_NOTIFICATIONS` → اعلان پیشرفت/پایان خروجی (فقط هنگام شروع کار پرسیده می‌شود)
  - `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROCESSING` + `FOREGROUND_SERVICE_DATA_SYNC` → `setForeground` در `VideoExportWorker`
  - `WAKE_LOCK` و `RECEIVE_BOOT_COMPLETED` → مورد نیاز خودِ WorkManager (اجرای کار پس‌زمینه و باززمان‌بندی پوشهٔ تحت نظر بعد از ری‌استارت)
- [x] حذف مجوز بی‌استفاده: `ACCESS_NETWORK_STATE` (از کتابخانه‌ها merge می‌شد) با `tools:node="remove"` حذف شد و `INTERNET` هم به‌صورت تضمینی remove شده تا هیچ وابستگی آینده‌ای نتواند آن را اضافه کند
- [x] `allowBackup="false"` + `usesCleartextTraffic="false"`؛ بدون هیچ مجوز حافظه/موقعیت/دوربین — دسترسی رسانه فقط با Photo Picker و URI موقت
- [x] بازیابی کارها: `requeueStale()` روی اجراهای نیمه‌کاره، بارگذاری مجدد صف `QUEUED` از Room و ادامهٔ کار پس از kill شدن فرایند
- [x] پاک‌سازی کش: `Maintenance.tidy()` در استارت (فایل‌های `kuchik*` قدیمی‌تر از ۲۴ ساعت در کش داخلی/خارجی) + نگه‌داشتن فقط ۳۰ روز تاریخچهٔ Room + آزادسازی کش پیش‌نمایش با `onTrimMemory`
- [x] بدون لاگ حساس: هیچ `Log`/`println` در کد نیست و قواعد R8 همهٔ `Log.v/d/i` را در release حذف می‌کند
- [x] یادداشت حریم خصوصی در تنظیمات + عدم وجود تحلیلگر/تبلیغات/بکاپ ابری
- اعتبارسنجی مرحله ۹: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL؛ manifest ادغام‌شده فقط همان ۶ مجوز را دارد.

## مرحله ۱۰ — پولیش ✅

- [x] شبکهٔ ۴dp: یکسان‌سازی همهٔ فاصله‌ها/پدینگ‌ها/اندازه‌ها (فقط ضخامت خط‌ها ۱ و ۲dp باقی ماند)
- [x] سه اندازهٔ `WindowSizeClass`: `COMPACT/MEDIUM/EXPANDED` با شکست ۶۰۰/۸۴۰dp، پدینگ تطبیقی ۲۰/۳۲/۴۸ و چیدمان دوستونی کارت‌ها در پنجرهٔ بزرگ
- [x] مرور حالت خطا: نگهبان مسیر خالی در صفحهٔ عکس/ویدیو، پیام خطای «همه شکست خوردند» در نتیجه، `EmptyState`/`ErrorNote` در همهٔ صفحه‌ها
- [x] گزارش نهایی در `REPORT.md`: ساختار، آمار (۱۰۵ فایل / ۸٫۸۸۴ خط)، فونت ۱۷۲KB، صفر دارایی غیربرداری، جدول مجوزها، ۱۴ تصمیم کاهش حجم و محدودیت ساخت APK در این محیط
- اعتبارسنجی مرحله ۱۰: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL.

## مرحله ۱۱ — واژه‌سازی و باگ‌گیری سراسری ✅

- [x] واژه‌سازی: «کوچک‌کردن» از کل رابط حذف شد؛ جای آن «کاهش حجم» و در پریست‌ها «نهایت فشرده‌سازی»
  - `home_images_title` → «کاهش حجم عکس‌ها»، `home_videos_title` → «کاهش حجم ویدیوها»
  - `image_compress` → «حجم این عکس را کم کن»، `video_compress` → «حجم این ویدیو را کم کن»
  - `preset_smallest` (در `feature/home`، `feature/image`، `feature/settings`) → «نهایت فشرده‌سازی»
  - `pro_dash_percent` → «٪ کمتر از فایل‌های اصلی»، متن خالی داشبورد/پوشهٔ تحت نظر/راهنمای صف/آنبوردینگ/`home_skipped` هم‌سو شد
  - انگلیسی هم‌زمان: `Reduce photo size` / `Reduce video size` / `Max compression` / `%1$s%% less than the originals`
- [x] اعلان‌ها با زبان اپ هماهنگ شدند — `ExportNotifications.applySettings()` از `SettingsStore` تغذیه می‌شود (قبلاً Worker بیرون از `LocalizedContent` با زبان سیستم متن می‌ساخت)
- [x] ارقام و واحد اعلان: `sizeSavedText()` برای فایل‌های زیر ۱ مگابایت کیلوبایت نشان می‌دهد (قبلاً «0 MB») و با `Numbers.toPersian` ارقام فارسی می‌شود؛ واحد ۱۰۰۰-پایه مثل `Format.bytes`
- [x] `export_done_text` از `%1$d` به `%1$s` رفت؛ در کل پروژه دیگر هیچ `%d` نیست (خطر `IllegalFormatConversionException` برای ارقام فارسی از بین رفت)
- [x] `SegmentedChoice`: `maxLines` از ۱ به ۲ رفت و با `IntrinsicSize.Min` ارتفاع همهٔ قطعه‌ها یکسان ماند (برچسب بلند «نهایت فشرده‌سازی» و «مشکی آمولد» دیگر بریده نمی‌شود)
- [x] ۱۰ رشتهٔ مرده حذف شد (`back`، `home_title`، `home_actions`، `open_queue`، `open_settings`، `action_retry`، `action_safer`، `pro_back`، `queue_back`، `settings_back`)؛ الان ۲۰۳ رشته در ۹ ماژول
- [x] صحت تقویم شمسی با ۸ تاریخ مرجع تأیید شد (۲۱ مارس ۲۰۲۶ = ۱ فروردین ۱۴۰۵؛ ۱۱ فوریه ۱۹۷۹ = ۲۲ بهمن ۱۳۵۷؛ ۱ ژانویه ۲۰۰۰ = ۱۱ دی ۱۳۷۸ …)
- [x] بازبینی‌های خودکار: هم‌ارزی کلیدهای fa/en (۲۰۳/۲۰۳)، هم‌خوانی `%n$s` بین دو زبان، فهرست رشته‌های بی‌ارجاع، شبکهٔ ۴dp، نبود `!!`/`GlobalScope`/`runBlocking`/`TODO`، و ماندگاری همان ۶ مجوز در manifest
- اعتبارسنجی مرحله ۱۱: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL.

## مرحله ۱۲ — باگ‌گیری عمیق رسانه و صف ✅

- [x] **چرخش عکس‌های بزرگ**: مسیر `decodeTiled` (عکس‌های بالای ۶۴ مگاپیکسل) روی API 28+ چرخش EXIF را اعمال نمی‌کرد چون `upright()` زودتر return می‌شد؛ حالا مسیر ImageDecoder و مسیر کاشی‌ای جدا شده‌اند (عکس ۱۰۸ مگاپیکسلی سامسونگ دیگر کج ذخیره نمی‌شود)
- [x] **سقف حافظهٔ رمزگشایی کاشی‌ای**: خروجی با بودجهٔ ۱۶ مگاپیکسل محدود شد؛ قبلاً پانورامای ۱۲۰۰۰×۹۰۰۰ تا ۲۰۰ مگابایت ARGB در یک بیت‌مپ می‌ساخت (OOM)
- [x] **کرش برش لبه‌ای**: `cropAndFlip` اگر ناحیهٔ برش به لبه می‌چسبید عرض/ارتفاع صفر می‌ساخت و `Bitmap.createBitmap` استثنا می‌داد؛ حالا مختصات قبل از ساخت کلمپ می‌شوند
- [x] **WebP بدون‌اتلاف روی اندروید ۸–۱۰**: `WEBP_LOSSLESS` در API<30 در واقع lossy بود؛ حالا در آن نسخه‌ها PNG تولید می‌شود تا وعدهٔ «بدون افت» درست بماند
- [x] **نشتی HeifWriter**: اگر `addBitmap/stop` شکست می‌خورد، نویسندهٔ HEIC بسته نمی‌شد؛ حالا در `finally` بسته می‌شود
- [x] **نشتی بیت‌مپ‌ها**: مسیر فشرده‌سازی/تخمین/جست‌وجوی کیفیت و فریم‌های GIF بیت‌مپ‌های میانی را آزاد نمی‌کردند (پردازش دسته‌ای چند ده مگابایتی)؛ همه در `finally` آزاد می‌شوند. پیشرفت جست‌وجوی کیفیت هم دیگر از ۱۰۰٪ رد نمی‌شود
- [x] **نسبت تصویر GIF**: فریم‌ها با ارتفاع ثابت ۹/۱۶ گرفته می‌شدند و ویدیوی عمودی کشیده می‌شد؛ حالا نسبت واقعی (با در نظر گرفتن چرخش) محاسبه می‌شود
- [x] **کرش خواندن نرخ فریم**: `getInteger("frame-rate")` روی دستگاه‌هایی که Float/String برمی‌گردانند استثنا می‌داد؛ حالا با `runCatching` و fallback امن خوانده می‌شود
- [x] **پایداری کدک ویدیو**: اگر انکودر دستگاه CBR را قبول نکند، همان تلاش یک‌بار با VBR تکرار می‌شود (به‌جای خطای «کدک پشتیبانی نمی‌شود»)
- [x] **بار نوشتن Room**: `VideoExportWorker` هر بار پیشرفت را در دیتابیس می‌نوشت (۵ نوشتن در ثانیه)؛ حالا فقط با فاصلهٔ ۵۰۰ms نوشته می‌شود
- [x] **مسابقهٔ لغو/پایان**: `JobQueue.cancel` دیگر نتیجهٔ کارِ تمام‌شده را با «لغو شد» بازنویسی نمی‌کند
- [x] **ورودی نامطمئن JSON**: پریست‌های واردشده سانیتایز می‌شوند (کیفیت ۱–۱۰۰، ارتفاع ۱۴۴–۴۳۲۰، سرعت ۰٫۲۵–۴، تریم معکوس حذف، چرخش نرمال‌شده)
- [x] **پوشهٔ تحت نظر**: اولین اجرا پس از فعال‌سازی هیچ کاری نمی‌کرد (چون `watchSince = 0`)؛ حالا یک دوره (۳۰ دقیقه) عقب را پوشش می‌دهد
- اعتبارسنجی مرحله ۱۲: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL؛ ۶ مجوز و ۲۰۳ رشته بدون تغییر.

## مرحله ۱۳ — پاس ظاهری لاکچری و باگ‌گیری بصری ✅

- [x] **پالت تازهٔ برند**: بنفش سلطنتی `#5A34D6` + طلایی شامپاینی `#C9A227`، سطح کرم `#FBF8F3`، بنفش روشن `#CEBCFF` برای تم تاریک، و نسخهٔ AMOLED کاملاً سیاه؛ همهٔ نقش‌های `surfaceContainer*`، `error` و `inverse` برای هر سه تم تعریف شدند
- [x] **`KuchikAccents`**: یک `data class` + `LocalKuchikAccents` که گرادیان طلایی، گرادیان کارت، خط مویی (hairline) و هالهٔ بنفش را به همهٔ کامپوننت‌ها می‌دهد (طلا = لهجه، بنفش = عمل)
- [x] **رنگ پویا پیش‌فرض خاموش شد** (`dynamicColor = false` در `Settings.kt` و `SettingsStore.kt`): تا والپیپر کاربر هویت برند را به خاکستری تبدیل نکند
- [x] **دکمهٔ اصلی**: گرادیان سه‌ایستگاهی + خط مویی + هالهٔ بنفش + `letterSpacing` ریز؛ بازخورد فشردن ۰٫۹۷۵
- [x] **کارت‌ها**: گرادیان عمودی ملایم + خط مویی + هایلایت ۱px در لبهٔ بالا (حس شیشهٔ مات)
- [x] **هدر**: دکمهٔ بازگشت به شکل قرص با `surfaceContainerHigh` نیم‌شفاف، عنوان با `letterSpacing -0.2sp`
- [x] **بَج نتیجه**: لهجهٔ طلایی با حاشیهٔ ۳۵٪ طلا و متن `onTertiaryContainer`؛ اندازهٔ متن به `titleSmall` با `maxLines=2` و `Ellipsis` تا ستون «ابعاد ۴۰۳۲×۳۰۲۴» سه‌خطی نشود و ارتفاع سه کارت برابر بماند
- [x] **`SegmentedChoice`**: قرص انتخاب‌شده گرادیان بنفش→هاله، ریل با خط مویی و پدینگ ۶dp (`IntrinsicSize.Min` حفظ شد)
- [x] **`PillSlider` — دو باگ واقعی RTL**: (۱) طول پرشدگی `1 - fraction` حساب می‌شد، یعنی در فارسی اسلایدر از ۱۰۰٪ شروع می‌کرد؛ (۲) شستی با `translationX` مثبت از لبهٔ راست بیرون می‌زد. حالا پرشدگی از لبهٔ شروع (راست در RTL) با گرادیان بنفش→هاله کشیده می‌شود و شستی به سمت داخل حرکت می‌کند. خط مویی دور شیار هم اضافه شد
- [x] **`ProgressWave`**: خط مویی دور موج تا در پس‌زمینهٔ همرنگ گم نشود
- [x] **`BottomPanel`**: گرادیان کارت + خط مویی + دستگیرهٔ طلایی؛ `SoftDivider` از `hairline` استفاده می‌کند
- [x] **اقدام‌های مخرب**: «لغو» در صف و «حذف» در پریست‌ها با نقش `error` نمایش داده می‌شوند (قبلاً رنگ اصلی و بی‌تفاوت به خطر بودند)
- [x] **اعداد شاخص طلایی**: درصد «کم شد» در صفحهٔ نتیجه (`displayMedium` با `-1.2sp`)، درصد پیشرفت صف و درصدهای داشبورد
- [x] **پیش‌نمایش بازسازی‌شده** (`preview/ui.html`، ۲۷۵KB، تک‌فایل، فونت وزیرمتن درون‌خطی): ۱۰ صفحه × ۳ تم × ۲ زبان؛ رفع باگ‌های بصری: متن طلایی که روی دکمهٔ طلایی نامرئی می‌شد، کلیپ‌شدن «۴۰۳۲×۳۰۲۴»، هالهٔ بنفش افراطی پس‌زمینه، اسلایدر/تاگل ناخوانا در تم تاریک، و `٪` فارسی که در چیدمان انگلیسی جابه‌جا می‌شد (`pct()` دو‌زبانه)
- [x] `npm`-سواپ: `node --check` روی JS تعبیه‌شده و اسکرین‌شات Puppeteer هر ۱۰ صفحه بدون خطای کنسول (`errors: []`)
- اعتبارسنجی مرحله ۱۳: `:design:compileDebugKotlin` و `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL؛ ۶ مجوز، ۲۰۳ رشته (fa/en هم‌ارز)، صفر TODO.

## مرحله ۱۴ — کاراکتر زندهٔ «کوچی» و جلای ۲۰۲۷ ✅

پژوهش (دسامبر ۲۰۲۶): ترندهای ۲۰۲۷ روی سه چیز توافق دارند — **میکرو‌تعامل‌های کارکردی** (حرکت باید چیزی را *بگوید*، نه فقط تزئین کند)، **هیبرید وکتور/پروسیجرال به‌جای Lottie/Rive برای کاراکترهای زنده** (مثل «Dots» اوپن‌ای‌آی که کامل روی دستگاه رندر می‌شود)، و **احترام اجباری به Reduce motion**. منبع الهام ما همان است: کاراکتر نباید فایل باشد، باید *ریاضیات* باشد.

- [x] **`KuchikCompanion.kt` (۵۵۷ خط، صفر دارایی بیت‌مپی)**: «کوچی» — یک سنگ صیقلی بنفش با هالهٔ شامپاینی. همه‌چیز در یک `Canvas` کشیده می‌شود: بدنهٔ squircle با گرادیان، هایلایت سقفی، سایهٔ تماس، دو چشم کپسولی، دهان، حلقهٔ طلایی و جرقه‌های چهارپر. هیچ PNG/SVG/Lottie‌ای اضافه نشد؛ حجم APK **صفر** بایت تغییر کرد.
- [x] **۶ حالت احساسی**: `Idle` (نفس + پلک تصادفی)، `Curious` (کج‌شدن + برق طلایی در چشم)، `Working` (تپش تند + حلقهٔ پیشرفت)، `Happy` (چشم‌های خندان + حلقهٔ کامل)، `Oops` (چشم ضربدری، دهان نارنجی‑قرمز)، `Sleepy` (چشم بسته، نفس آرام).
- [x] **واکنش به کاربر**: نگاه با کشیدن انگشت روی کاراکتر دنبال می‌کند (spring)، ضربه → **جمع‌شدن (squash)** + هپتیک + سه جرقهٔ طلایی؛ تغییر حالت → یک «جهش» کوچک؛ شادی → یک حلقهٔ طلایی که یک‌بار باز می‌شود.
- [x] **اتصال به حالت واقعی اپ**: خانه (`Working` اگر صفی در جریان است، `Curious` اگر هنوز چیزی کم نشده، وگرنه `Happy`)، آنبوردینگ (صفحهٔ ۱ کنجکاو → ۲ در حال کار → ۳ شاد)، نتیجه (شاد با حلقهٔ درصد، یا `Oops` اگر خطا داشته)، صف (کاراکتر ۵۲dp با حلقهٔ پیشرفت زنده)، و **همهٔ EmptyStateها** خودکار خواب‌آلود می‌شوند.
- [x] **کارایی**: مقادیر انیمیشن فقط داخل فاز draw خوانده می‌شوند؛ نه recomposition، نه layout، نه تغییر اندازه. دو ساعت مشترک (`breath`, `orbit`) + یک `Animatable` برای squash. با `LocalReduceMotion` کل حرکت یخ می‌زند (حالت ایستا هنوز کامل و خوانا است).
- [x] **جلای هولوگرام**: `SoftCard(sheen = true)` یک‌بار نوار نور مورب روی کارت‌های hero می‌اندازد (۱٫۱۵ ثانیه، یک‌بار، با respect به Reduce motion).
- [x] **شمارش زنده**: عدد «فضای آزادشده» در خانه حالا با `Motion.countUp` بالا می‌رود (نتیجه از قبل داشت).
- [x] **پیش‌نمایش**: صفحهٔ یازدهم «کوچی» با شش حالت، کاراکتر تعاملی (کشیدن نگاه، ضربه = جمع‌شدن + جرقه + ویبره)، و همان کاراکتر داخل خانه/آنبوردینگ/نتیجه/صف.
- اعتبارسنجی مرحله ۱۴: `:design:compileDebugKotlin` و `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL؛ همچنان **۶ مجوز** و **۲۰۳ رشته** (fa/en هم‌ارز، صفر یتیم).

## مرحله ۱۵ — چهرهٔ کوچی، دور دوم ✅

بازخورد: «رنگ‌بندی‌اش طوری است که اصلاً قیافه‌اش معلوم نیست و چهره‌اش زیادی ساده است.» درست بود و علتش قابل اندازه‌گیری بود:

- دهان با طلای تیره `#7F5C12` روی بدنهٔ بنفش `#5A34D6` کشیده می‌شد → کنتراست ≈ ۱٫۶:۱ (حد خوانایی ۳:۱). عملاً هیچ.
- چشم‌ها سفید خالص روی بنفش، بدون مردمک و بدون برق → در سایز کوچک «دو لکهٔ روشن» دیده می‌شد، نه صورت.
- هیچ ابرویی نبود، پس هیچ حالتی از چهره خوانده نمی‌شد.

- [x] **صفحهٔ صورت**: یک بیضی کرم `#FFFFFF→#E9DEFF` (۷۴٪ عرض و ۶۴٪ ارتفاع بدنه) با یک سایهٔ داخلی ملایم در لبهٔ بالا، تا صورت از بدنه «بلند» شود. حالا کنتراست چشم‌ها روی این صفحه ≈ ۱۴:۱ است.
- [x] **جوهر یکسان `#2A1B4A`**: مردمک‌ها، ابروها، دهان و بینی‌ندارد-ولی-لبخند همه با یک رنگ جوهری → در هر سه تم یکسان خوانا.
- [x] **چشم بیضی + برق (catch-light)**: مردمک بیضی + یک نقطهٔ سفید بالا-داخل. همین یک نقطه است که کاراکتر را «زنده» می‌کند.
- [x] **ابرو** با چهار حالت: عادی، کنجکاو (یک ابرو بالا)، در حال کار (شیب به داخل = تمرکز)، دلسوز (شیب به بیرون = نگرانی). در حالت شاد و خواب‌آلود ابرو حذف می‌شود (چون چشم‌ها خودشان بسته‌اند).
- [x] **گونه‌ها**: دو بیضی رزگون `#4CE28E78` — جزئیاتی که «نرمی» می‌سازد.
- [x] **دهان‌ها**: لبخند خطی، دهان پر (توپر) برای شادی، دایرهٔ کوچک برای «در حال کار»، موج قرمز برای خطا، خط صاف برای خواب.
- [x] **باگ مانت پیش‌نمایش**: صفحهٔ اول قبل از تعریف `initMascots` رندر می‌شد و canvas هیچ‌وقت وصل نمی‌شد (کاربر «ندیدمش» را دقیقاً همین بود). حالا mount بلافاصله + `MutationObserver` روی `#screen`.
- [x] تیتر صفحهٔ کاراکتر در دیکشنری گم بود (به انگلیسی «companion» می‌افتاد) → «کوچی»/«Kuchi».
- [x] داشبورد هم کاراکتر گرفت (شاد با حلقهٔ درصد، یا کنجکاو وقتی هیچ فایلی نیست).
- اعتبارسنجی: `:design:compileDebugKotlin` و `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL؛ همان ۶ مجوز و ۲۰۳ رشته؛ کنسول پیش‌نمایش `errors: []`.

## مرحله ۱۶ — ممیزی کامل کد و عملکرد ✅

پرسش: «هیچ باگ ظاهری/درونی/کدی/عملکردی دیگری ندارد؟» جواب صادقانه: **داشت**. این مرحله یک ممیزی سیستماتیک روی ۱۰۶ فایل و ۹٫۹۸۰ خط بود، نه یک نگاه سریع.

**۷ باگ واقعی که پیدا و بسته شد:**

1. **`Serializers.kt` — کرش روی دادهٔ خراب**: `Rect` با `split(',')` و ایندکس مستقیم `p[0]…p[3]` خوانده می‌شد و `LongRange` با destructuring؛ یک رشتهٔ ناقص از نسخهٔ قبلی یا ایمپورت نیمه‌کاره → `IndexOutOfBoundsException` / `NumberFormatException`. حالا: بررسی طول، `toFloatOrNull`/`toLongOrNull`، بررسی `isFinite`، کلمپ ۰..۱ و مرتب‌سازی بازه.
2. **خطای گمراه‌کنندهٔ دسترسی**: `SecurityException` به `UNKNOWN` و `ERROR_CODE_IO_NO_PERMISSION` به `CORRUPT_FILE` نگاشت می‌شد؛ یعنی وقتی اجازهٔ موقت Photo Picker بعد از مرگ پروسه باطل می‌شد، کاربر پیام «فایل خراب است» می‌دید. حالا `Reason.NO_ACCESS` با پیام «فایل در دسترس نیست — دوباره انتخابش کن» (fa/en).
3. **`FileNotFoundException`** هم به همان `NO_ACCESS` رفت (فایل پاک/جابه‌جا شده ≠ فایل خراب).
4. **`Format.bytes`**: مقدار منفی به شکل `-5 B` چاپ می‌شد و ۹۹۹٬۷۰۰ بایت «1000 KB» می‌شد. حالا کلمپ صفر + گردکردن زودهنگام در ۹۹۵.
5. **`Format.duration`**: بالای یک ساعت «75:00» می‌شد → حالا «1:15:00»؛ ورودی منفی هم کلمپ می‌شود.
6. **دو مشکل واقعی در چرخهٔ share**: `launchMode` تعریف نشده بود (هر share یک نمونهٔ تازه از اکتیویتی می‌ساخت) و `onNewIntent` هم override نشده بود (share دوم می‌توانست بی‌صدا دور ریخته شود). حالا `singleTask` + `onNewIntent` با `setIntent`.
7. **`CropOverlay`**: گارد فقط عرض viewport را چک می‌کرد؛ ارتفاع صفر → تقسیم بر صفر و `NaN` در ریاضیات برش. حالا هر دو محور.

**چیزهایی که بررسی و پاک بودند:** صفر `!!`/`GlobalScope`/`runBlocking`/`Thread.sleep`/`TODO`؛ صفر متن UI هاردکد؛ هیچ `LazyColumn` داخل `verticalScroll`؛ همهٔ Flowها با `collectAsStateWithLifecycle`؛ همهٔ `PendingIntent`ها `FLAG_IMMUTABLE`؛ `Maintenance` فقط فایل‌های `kuchik*` داخل cache را پاک می‌کند؛ کارهای «RUNNING» جامانده در استارت `requeueStale` می‌شوند؛ دیکود پریست/پارامز داخل `runCatching`؛ ساخت کانال نوتیفیکیشن idempotent؛ boot receiver زمان‌بندی را برمی‌گرداند؛ هستهٔ «while(true)»ها همه شرط پایان یا `delay` دارند.

- اعتبارسنجی: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` BUILD SUCCESSFUL؛ **۶ مجوز** (لیست merged تأیید شد)؛ **۲۰۴ رشته** با هم‌ارزی کامل fa/en.

## مرحله ۱۷ — مهاجرت واقعی Room، کپی خصوصی منبع، و شکار رگرسیون‌های پنهان ✅

دو تصمیم شما اجرا شد، ولی اجرا کردنشان دو باگ پنهان را روشن کرد که خودِ تصمیم‌ها می‌ساختند. این‌ها هم بسته شدند.

### الف) مهاجرت واقعی (بدون تخریب دیتابیس)

- [x] `KuchikMigrations.kt`: `MIGRATION_1_2` **کلمه‌به‌کلمه از روی schemaهای export‌شده** (`schemas/…/1.json` و `2.json`)، نه از حافظه:
  `CREATE TABLE IF NOT EXISTS presets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, imageJson TEXT, videoJson TEXT, createdAt INTEGER NOT NULL)`
  جدول `jobs` بین v1 و v2 دست‌نخورده بود، پس هیچ‌چیز دیگری لازم نشد — و این را با diff ماشینی دو schema ثابت کردیم.
- [x] `KuchikDatabase`: `addMigrations(*KuchikMigrations.ALL)` + `fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)`.
- [x] **`fallbackToDestructiveMigration` برای upgrade حذف شد**: از این به بعد کاربری که آپدیت می‌کند پریست‌ها و تاریخچهٔ صفش را از دست نمی‌دهد. اگر روزی DB به نسخهٔ ۳ برود و مهاجرتش نوشته نشده باشد، اپ **بلند و واضح** کرش می‌کند نه بی‌صدا پاک — این عمدی است.

### ب) کپی خصوصی فایل انتخاب‌شده (پایان اجازهٔ موقت)

- [x] `Inbox.kt`: هنگام `enqueue`، فایل از `content://` به `filesDir/inbox/job_<uuid>/<نام اصلی>` کپی می‌شود.
- [x] ترتیب: **ردیف job اول** (صف فوراً در UI دیده می‌شود) → کپی → `repo.updateUri` → بعد به `pending` فرستاده می‌شود؛ یعنی هیچ کاری روی فایلی که هنوز کامل نیست شروع نمی‌شود.
- [x] محدودیت‌ها: سقف ۱٫۵ گیگابایت برای هر فایل، بررسی فضای دیسک قبل از شروع، بافر ۱۲۸ کیلوبایتی، نوشتن در `.part` و بعد `rename` (کپی نیمه‌کاره هرگز به‌عنوان فایل سالم دیده نمی‌شود).
- [x] `Inbox.stage` **هرگز throw نمی‌کند**: اگر کپی نشد، همان URI اصلی برمی‌گردد — بدترین حالت «رفتاری مثل قبل» است، نه از دست رفتن انتخاب کاربر. `CancellationException` تنها استثناست (باید منتشر شود).
- [x] `Inbox.sweep` در `Maintenance`: فایل‌های بی‌صاحب قدیمی‌تر از ۴۸ ساعت و `.part`های قدیمی‌تر از ۱ ساعت پاک می‌شوند؛ فایل‌های jobهای زنده (QUEUED/RUNNING) با `liveUris()` محافظت می‌شوند؛ سقف کل ۱٫۵ گیگابایت با حذف قدیمی‌ترین‌ها.
- [x] نام اصلی فایل حفظ می‌شود (داخل پوشهٔ یکتای هر job) — و همینجا اولین رگرسیون پیدا شد (پایین).

### ج) دو رگرسیونی که خود این تغییر می‌ساخت (پیدا و بسته شد)

1. **نام فایل خروجی خراب می‌شد.** `NamingPattern.baseName` نام را از `OpenableColumns.DISPLAY_NAME` می‌خواند؛ برای `file://` جواب `null` می‌شد و به `lastPathSegment` می‌افتاد → خروجی می‌شد «`src_9f3a…_balanced.jpg`» به‌جای «`IMG_4821_balanced.jpg`». رفع: کپی داخل پوشهٔ مخصوص خودش نگه داشته می‌شود و **نام اصلی روی خود فایل** می‌ماند، پس `DISPLAY_NAME` و MIME sniffing و پیش‌نمایش قبل/بعد همه درست کار می‌کنند و یکتایی از پوشه می‌آید — بدون هیچ ستون جدید در دیتابیس.
2. **همهٔ اندازه‌های «قبل» منفی می‌شدند.** چهار نقطه (`JobQueue`, `VideoExportWorker`, `VideoProbe`, `ImageEngineImpl`) اندازه را با `contentResolver.openAssetFileDescriptor(...).length` می‌گرفتند؛ برای URI نوع `file://` این مقدار `UNKNOWN_LENGTH` یعنی **‑۱** است → درصد صرفه‌جویی و برآورد حجم ویدیو خراب می‌شد. رفع: `MediaBytes.of(context, uri)` در `:core:media` — سه لایه (AFD → `OpenableColumns.SIZE` → شمارش جریانی) و مسیر مستقیم `File.length()` برای `file://`.
3. **`MediaMetadataRetriever` / `MediaExtractor`** روی `file://` در بعضی OEMها به‌خاطر همان طول نامعلوم فایل را رد می‌کنند → در `VideoProbe` و `TimelineFrames` مسیر `file://` حالا با `setDataSource(path)` باز می‌شود.

### د) تست واحد (اولین بار در پروژه)

- [x] `:core:model:testDebugUnitTest` — **۱۵ تست**، همه سبز: `Format` (گردکردن واحد، منفی، درصد کلمپ‌شده، ساعت)، `Numbers` (تبدیل و رفت‌وبرگشت ارقام)، `PersianCalendar` (چهار تاریخ مرجع + کبیسهٔ ۱۴۰۳ + فرم صفرپرشده)، `Serializers` (رفت‌وبرگشت + ۷ ورودی خراب که نباید throw کنند + کلمپ + بازهٔ معکوس).
- [x] در همین مسیر یک انتظار **غلط در تست** پیدا شد (۹۹۵٬۲۰۰ بایت باید «1.0 MB» باشد نه «995 KB») و تست اصلاح شد — کد درست بود.

### ه) مستندسازی

- [x] `README.md` (نقشهٔ ماژول‌ها، نسخه‌ها، دستور ساخت، فهرست «چیزهایی که عمداً انجام شده»)، `QA.md` (چک‌لیست ۸ بخشی تست دستی روی دستگاه).

- اعتبارسنجی: `:app:compileDebugKotlin` + `:app:processDebugMainManifest` **BUILD SUCCESSFUL**؛ `:core:model:testDebugUnitTest` **BUILD SUCCESSFUL** (۱۵/۱۵)؛ ۶ مجوز؛ ۲۰۴ رشته با هم‌ارزی کامل fa/en؛ هیچ `fallbackToDestructiveMigration(` در کد نیست.

## مرحله ۱۸ — انتشار در گیت‌هاب، بیلد خودکار و امضای امن + بازبینی ریسپانسیو ✅

### الف) ریسپانسیو بودن (درخواست: «همهٔ سایزهای گوشی، هیچ تداخلی»)

نقطهٔ شروع صادقانه: `ProvideWindowSize` در پروژه بود ولی عملاً فقط `screenPadding()` را
عوض می‌کرد؛ چیدمان‌ها در عرض کم یا فونت بزرگ **می‌شکستند**. کارهایی که انجام شد:

- [x] `design/Responsive.kt` — `AdaptiveRow` + `BadgeRow`: تعداد ستون‌ها از **عرض اندازه‌گیری‌شده** حساب می‌شود و ردیف آخر با Spacerهای وزنی هم‌عرض می‌ماند. سه کارت کنار هم در ۳۲۰dp تبدیل به سه نوار ۷۸dp نمی‌شود، می‌شود دو ردیف.
- [x] `SegmentedChoice` بازنویسی شد: برچسب‌ها با `TextMeasurer` **واقعاً اندازه‌گیری** می‌شوند و کنترل به دو ستون (یا یک ستون) تا می‌خورد تا وقتی که دیگر جا نشوند. «نهایت فشرده‌سازی» دیگر هیچ‌وقت به «نهایت فش…» تبدیل نمی‌شود.
- [x] `ImageScreen`: پیش‌نمایش ۳۲۰dp ثابت → ۴۰٪ ارتفاع پنجره با کف/سقف ۱۶۰..۴۲۰dp (در لنداسکیپ و تبلت هم درست).
- [x] `PillSlider`: ارتفاع با فونت سیستم رشد می‌کند (`56dp × fontScale` با کف ۶۴dp) تا برچسب داخل دستگیره در ۲× بریده نشود.
- [x] `imePadding()` در دو صفحه‌ای که `OutlinedTextField` دارند (عکس، پریست) — با edge-to-edge و `adjustResize`، بدون این، کیبورد روی فیلد می‌افتد.
- [x] `ResultBadge` (برچسب ۲ خط + ellipsis)، `KuchikHeader` (تیتر ۲ خط)، `RecentRow` داشبورد (ستون‌های وزنی ۱:۲ + `textAlign End`) — سه جای دیگر که متن بلند فارسی می‌توانست بیرون بزند.
- [x] بررسی سیستماتیک: همهٔ ۹ صفحه `verticalScroll`/`LazyColumn` دارند، همه `statusBarsPadding` + `navigationBarsPadding`، هیچ `width/height` ثابت بالای ۱۰۰dp باقی نمانده.

### ب) گیت‌هاب

- [x] مخزن `amirrezahadipoor/kouchik` (public)، شاخهٔ `main`، ۱۸۱ فایل، ۲٫۳ مگابایت — بدون `build/`، بدون کلید.
- [x] `.gitignore` صریح: `keys/`, `*.jks`, `keystore.properties`, `local.properties`, `build/`.
- [x] Gradle wrapper تولید شد (`gradlew` + `gradle-wrapper.jar` + `distributionUrl`) تا CI به گریدل نصب‌شدهٔ ماشین وابسته نباشد.

### ج) ورک‌فلوی بیلد (`.github/workflows/android.yml`)

JDK 21 → `platforms;android-37.2` → کش گریدل → **تست واحد** → بازسازی keystore از Secret → `assembleRelease` (R8 + shrink) → **`apksigner verify`** → آپلود artifact (۳۰ روز).

- [x] اگر `KEYSTORE_BASE64` نباشد، ورک‌فلو **عمداً fail می‌شود** تا هیچ‌وقت APK بدون امضا منتشر نشود.
- [x] artifact: `kuchik-apk-<sha>-release` ≈ ۶٫۴ مگابایت، شامل `app-release.apk` و `mapping.txt`.

### د) کلید امضا

- [x] RSA 4096، PKCS12، اعتبار تا ۲۰۵۶-۱۲-۱۱، alias `kuchik`، SHA-256 `CE:E1:09:…:48:79`.
- [x] کلید در ورک‌اسپیس لوکال (`keys/kuchik-release.jks` + `keys/KEYSTORE-INFO.txt`) — **در گیت نیست**.
- [x] در گیت‌هاب فقط به‌صورت Secret رمزنگاری‌شده: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS`.
- [x] `tools/make-keystore.sh` برای ساختن کلید جایگزین + چاپ چهار مقدار secret.

### ه) باگ‌هایی که همین انتشار لو داد

1. **`baseline-prof.txt` نامعتبر بود**: خطوط `HSPLandroidx/…` — قاعدهٔ کلاس فقط پرچم `L` را قبول می‌کند، نه `H`/`S`/`P`. بیلد release با `expandReleaseArtProfileWildcards` می‌شکست (بیلد debug آن را نشان نمی‌داد). حالا `Landroidx/…`.
2. **`platforms;android-37` وجود ندارد**: پروژه با `compileSdkMinor = 2` روی `platforms;android-37.2` بیلد می‌شود؛ ورک‌فلو اول با نام اشتباه fail شد.
3. **newline در ورودی `packages`**: `setup-android` فاصله را جدا می‌کند نه خط جدید؛ نام بسته با `\n` به `sdkmanager` می‌رفت.
4. **R8 و Workerها**: قاعدهٔ اختصاصی فقط دو Worker را نگه می‌داشت؛ حالا `-keep class * extends androidx.work.ListenableWorker/CoroutineWorker` تا Worker تازه هم بعد از minify زنده بماند.

- اعتبارسنجی: اجرای گیت‌هاب **success** — تست واحد، بیلد، و `apksigner verify` با اثر انگشت مطابق کلید لوکال (v2/v3 true)؛ `:app:compileDebugKotlin` هم لوکال سبز.

## مرحله ۲۱ — کرش سراسری، زبان فارسی پیش‌فرض، و تعادل رنگ/تایپوگرافی ✅

### الف) کرش: یک باگ، همه‌جا

گزارش شما دقیق بود. ریشه پیدا شد و **یک خط** بود:

```
IllegalStateException: A MonotonicFrameClock is not available in this CoroutineContext
    at ir.kuchik.design.RippleNode$1$1$1.invokeSuspend(Ripple.kt:65)
```

`KuchikRipple` یک `IndicationNodeFactory` دست‌ساز بود که انیمیشن موج را از
`CoroutineScope(Dispatchers.Main.immediate)` اجرا می‌کرد. آن scope **ساعت فریم Compose را ندارد**،
و `Animatable.animateTo` بدون `MonotonicFrameClock` بلافاصله throw می‌کند. نتیجه: **اولین لمس
در هر صفحه** — «بعدی» آنبوردینگ، هر کارت، هر سگمنت — اپ را می‌بست. صفحه‌ها سالم باز می‌شدند،
به همین دلیل به‌نظر می‌رسید بعضی جاها کار می‌کند و بعضی جاها نه.

- [x] `Ripple.kt` بازنویسی شد: `ripple()` استاندارد Material، که موج را از ساعت فریم نود رسم می‌کند.
- [x] حس «فشرده شدن» از دست نرفت: `Modifier.pressScale` همان است و در کامپوزیشن اجرا می‌شود (ساعت فریم دارد).
- [x] جست‌وجوی سراسری برای همان الگو: تنها همین یک مورد در کل پروژه بود (`CoroutineScope(` + `Dispatchers.Main`).

**چطور پیدا شد؟** با همان چیزی که خواستید: ورک‌فلوی گیت‌هاب. یک تست Robolectric نوشتم که
رابط واقعی را روی JVM رندر می‌کند، دکمهٔ «بعدی» را **واقعاً کلیک** می‌کند و روی ۱۰ شکل دستگاه
تکرار می‌شود. هیچ تحلیل ایستایی این را نمی‌دید؛ اولین اجرای تست، همان استثنا را در **۱۰ پاس از ۱۰ پاس** داد.

### ب) زبان پیش‌فرض فارسی

- [x] `AppSettings.language` از `SYSTEM` به `PERSIAN` تغییر کرد: روی گوشی آلمانی هم اپ فارسی باز می‌شود. «سیستم» به‌عنوان یک انتخاب دستی سر جایش هست.
- [x] ارقام فارسی (پیش‌فرض true) و چیدمان RTL از همان مسیر فعال می‌شوند.

### ج) تعادل رنگ و فونت

- [x] **حذف اکسنت سوم**: `secondary` از فیروزه‌ای (`#1F6F6B`) به بنفش-خاکستری (`#5A5370` / `#C7C0DA`) رفت. قانون جدید: **بنفش = کنش، طلا = پاداش، بقیه خنثی**. سه رنگِ هم‌وزن چیزی است که «نامتعادل» حس می‌شود.
- [x] **نردبان وزن فونت**: قبلاً تقریباً همه‌چیز ۶۰۰ بود و سلسله‌مراتب تخت به‌نظر می‌رسید. حالا display **۸۰۰**، headline **۷۰۰**، title **۶۰۰**، body **۴۰۰**، label **۷۰۰**؛ و line-heightها کمی بازتر شدند.
- [x] کنتراست WCAG همهٔ جفت‌های متن/پس‌زمینه در روشن و تاریک **ماشینی** سنجیده می‌شود (`tools/audit.py`)، با آستانهٔ ۴٫۵:۱ — و همه سبزند.

### د) ورک‌فلوی «۱۰ پاس سخت‌گیر» (`.github/workflows/audit.yml`)

هر push روی `main`:
1. `tools/audit.py` — ۹ قاعدهٔ سخت: هم‌ارزی رشته‌های fa/en (و تعداد آرگومان‌های format)، متن هاردکد فارسی، `!!`/`GlobalScope`/`runBlocking`، مجوزهای manifest، پیش‌فرض زبان، کامل‌بودن مهاجرت‌های Room، اندازه‌های ثابت، کنتراست.
2. `:app:lintDebug` — **strict** (`abortOnError`), بدون `continue-on-error`.
3. `assembleDebug`.
4. **۱۰ پاس پشت سر هم** با `--rerun` (تا تسک‌ها UP-TO-DATE نشوند): قاعده‌ها + تست واحد + رندر واقعی UI روی ۱۰ دستگاه:
   ۳۲۰dp روشن، ۳۲۰dp تاریک، ۳۶۰dp، ۴۱۱dp تاریک، ۴۱۱dp AMOLED، تبلت ۶۰۰dp، لنداسکیپ ۶۴۰×۳۶۰، انگلیسی ۳۶۰dp، ۸۴۰dp بازشده، ۴۸۰×۱۰۰۰ تاریک.

- نتیجهٔ آخرین اجرا: **۱۰/۱۰ سبز** — https://github.com/amirrezahadipoor/kouchik/actions/runs/50517602438

### ه) یافته‌های lint که بسته شد

| یافته | نوع | رفع |
|---|---|---|
| `MissingClass: androidx.work.impl.foreground.SystemForegroundService` | خطا | کلاس در وابستگی گذراست؛ با دلیل مستند `tools:ignore` شد |
| `DataExtractionRules` | هشدار واقعی | `data_extraction_rules.xml`: نه بکاپ ابری، نه انتقال دستگاه‌به‌دستگاه |
| `ChromeOsAbiSupport` | هشدار واقعی | `x86_64` به `abiFilters` اضافه شد — کروم‌بوک و امولاتور |
| `RedundantLabel` / `ObsoleteSdkInt` / `UnusedAttribute` | پاکیزگی | label تکراری حذف، `mipmap-anydpi`، `tools:targetApi="33"` |

---

## مرحله ۲۲ — هستهٔ درستی: اعداد واقعی از خود فایل (فاز ۱ و ۲)

هدف این مرحله رفع «دروغ‌های عددی» بود: جایی که اپ وعدهٔ یک چیز می‌داد و چیز دیگری تحویل می‌داد. همهٔ اعداد حالا از یک لایهٔ خالص و تست‌شده می‌آیند: `core/model/.../Plan.kt`.

### الف) اصلِ محصول: خروجی هرگز بزرگ‌تر از ورودی نیست

| مورد | قبل | بعد |
|---|---|---|
| P0-1 خروجی بزرگ‌تر از ورودی | فایل فشرده می‌شد حتی اگر از اصل بزرگ‌تر درمی‌آمد | `ImageResult`/`output.length()` با اصل مقایسه می‌شود؛ در این حالت **اصل نگه داشته می‌شود** و وضعیت `Skipped` با دلیل «اصل فایل ماند» ثبت می‌شود |
| تصویر متحرک | GIF/WebP متحرک به فریم اول تبدیل می‌شد (انیمیشن گم می‌شد) | `AnimatedImages` هدر RIFF/VP8X و GIF را می‌خواند؛ فایل دست‌نخورده می‌ماند (`Reason.ANIMATED`) |
| ویدیوی از قبل کوچک | ۴۰ ثانیه انکود می‌شد و فایل بزرگ‌تر تحویل می‌داد | `VideoPlan.alreadySmall` پیش از شروع کار جواب می‌دهد؛ نوتیفیکیشن «کاری لازم نبود» |
| سقف حجم بزرگ‌تر از اصل | «۱۰ مگابایت» روی عکس ۱ مگابایتی، هدف را بالاتر از اصل می‌گذاشت | `ImagePlan.targetFor` سقف را به ۹۷٪ اصل محدود می‌کند |

### ب) اعداد مشتق‌شده به‌جای عدد جادویی

- **P0-2/P0-3 رزولوشن**: `Params.Video.height` حالا «ضلع کوتاه» است و `VideoPlan.shortSide` هرگز از منبع بزرگ‌تر نمی‌شود. کلیپ ۴۸۰p دیگر به ۱۰۸۰p بالا برده نمی‌شود. برای پرتره، عرض و ارتفاع هر دو از نسبت تصویر منبع محاسبه و با `Presentation.createForWidthAndHeight` اعمال می‌شوند (قبلاً فقط ارتفاع پین می‌شد و پرتره کشیده می‌شد).
- **P0-4 بیت‌ریت**: `Presets` دیگر `videoKbps = 4_000` ندارد. بیت‌ریت = `pixels × fps × bpp(codec, tier)` با سقف `۰٫۸ × بیت‌ریت منبع`. همان تابع (`VideoPlan.kbps`) هم در موتور، هم در کارت تخمین و هم در نمایش «خودکار» صدا زده می‌شود، پس سه عدد متفاوت روی صفحه وجود ندارد.
- **P0-5 سقف حجم**: ردیف تراشه در صفحهٔ عکس (۳۰۰ کیلوبایت، ۵۰۰ کیلوبایت، ۱ مگابایت، ۲ مگابایت، بدون سقف) و در صفحهٔ ویدیو (۱۰/۲۵/۵۰ مگابایت).
- **P0-6 کف کیفیت**: جست‌وجوی کیفیت از ۵۵ شروع می‌شود (`ImagePlan.QUALITY_FLOOR`) و وقتی بودجه با کف هم جا نشود، **پیکسل‌ها** کوچک می‌شوند، نه کیفیت تا ۱. اسلایدر هم ۵۵..۱۰۰ است نه ۴۰..۱۰۰.
- **P0-8 فرمت پیش‌فرض**: JPEG با کیفیت ۸۲ (سازگاری با تلگرام/اینستاگرام/واتساپ/چاپ). WebP و HEIC در حالت حرفه‌ای می‌مانند.

### ج) نام و نوع فایل واقعی (P0-9)

`Encoders.encode` حالا فرمتی را که **واقعاً** نوشته برمی‌گرداند (HEIC→JPEG، WebP-lossless→PNG در اندروید ۱۰ و پایین‌تر) و `JobQueue` نام و MIME را از همان می‌سازد؛ دیگر فایل `.heic` پر از بایت JPEG تحویل داده نمی‌شود.

### د) متادیتا و انیمیشن و شفافیت

- **P0-13**: `ExifSupport.applyPolicy` هرگز استثنا پرت نمی‌کند؛ تگ خراب یک فایل، کل فشرده‌سازی را نمی‌اندازد. PNG (که EXIF ندارد) رد می‌شود.
- شفافیت: PNG شفاف که به JPEG تبدیل می‌شود، روی **سفید** مسطح می‌شود نه سیاه (قبلاً سیاه می‌شد، چون JPEG کانال آلفا ندارد).

### ه) حافظه (P0-14)

- `:app` با `android:largeHeap="true"`.
- سقف ۲۴ مگاپیکسل بر هر decode (`ImageEngineImpl.MAX_DECODE_PIXELS`) و decode کاشی‌ای برای عکس‌های >۶۴MP که از قبل بود.
- `ImageTransforms.apply` همیشه crop → rotate → resize؛ قبلاً decode به اندازهٔ خروجی انجام می‌شد و بعد crop، پس ناحیهٔ crop‌شده رزولوشن کمتری داشت (P0-15). حالا `decodeLimitFor` عرض decode را به نسبت ناحیهٔ باقی‌مانده بزرگ‌تر می‌گیرد.

### و) رابط

- **V8 پرش صفحهٔ اول**: `UiState.onboarding` سه‌حالته شد (`null` = هنوز نخوانده‌ایم). قبلاً یک فریم `HomeContent` روی صفحه می‌پرید و بعد جای خود را به آنبوردینگ می‌داد.
- **U3 فاصلهٔ حروف**: `letterSpacing` منفی (که برای لاتین درست است) در فارسی، اتصال حروف را می‌شکند. حالا دو نردبان تایپوگرافی داریم و بر اساس زبان واقعیِ روی صفحه انتخاب می‌شود: فارسی صفر، لاتین تُنُک.
- **P0-11 فهرست نتیجه**: صفحهٔ نتیجه حالا نام واقعی هر فایل (از `DISPLAY_NAME` مدیاستور، نه از URI)، حجم، و دکمهٔ «باز کردن»/«اشتراک» دارد؛ به‌علاوه تعداد فایل‌هایی که عمداً دست‌نخورده ماندند.
- **P0-15 کد مرده**: `CropOverlay.kt` (۱۹۰ خط، هیچ‌جا استفاده نمی‌شد) حذف شد.

### ز) دسترسی و ذخیره‌سازی (P0-12)

- مجوز `WRITE_EXTERNAL_STORAGE` با `maxSdkVersion="28"`؛ در اندروید ۱۰+ هیچ مجوزی درخواست نمی‌شود.
- مسیر قدیمی (اندروید ۸/۹) دیگر به پوشهٔ خصوصی اپ نمی‌نویسد: فایل در `Pictures/Kuchik` یا `Movies/Kuchik` ساخته می‌شود، در مدیاستور ثبت و اسکن می‌شود، و اگر مجوز رد شده باشد مسیر FileProvider به‌عنوان پشتیبان می‌ماند.
- `uniqueTarget` هیچ‌وقت روی فایل موجود بازنویسی نمی‌کند.

### ح) تست‌های تازه (فقط منطق خالص)

`app/src/test/kotlin/ir/kuchik/app/PlanTest.kt` — ۱۸ تست: عدم بزرگ‌نمایی، حفظ نسبت پرتره، سقف fps، بیت‌ریت واقعی ۱۰۸۰p، عدم باد کردن بیت‌ریت منبع، تبدیل بودجهٔ بایت به بیت‌ریت، کف کیفیت، کلمپ سقف حجم، «اصل ماند» و نام فایل با فرمت واقعی.


### ط) شاهد CI (واقعی، نه ادعا)

- **Strict audit — اجرای `50529071052` روی `c50deb5`: موفق.** هر ۱۰ پاس سبز؛ در هر پاس `tools/audit.py` + `:core:model:testDebugUnitTest` + `:app:testDebugUnitTest` با **هر دو** سوئیت (`UiSmokeTest` و `PlanTest`). آندروید لینت strict و `:app:assembleDebug` هم پیش از آن سبز شدند.
- **Android — اجرای `50529071095` روی `c50deb5`: موفق** (APK ساین‌شده).
- نکتهٔ مهم: تا پیش از این، فیلتر `--tests` فقط `UiSmokeTest` را اجرا می‌کرد و تست‌های عددی تازه هرگز در CI اجرا نمی‌شدند. فیلتر اصلاح شد؛ حالا ۱۸ تست `PlanTest` در هر ۱۰ پاس واقعاً اجرا می‌شوند.
- **هشدار صادقانه:** هیچ‌کدام از این‌ها آزمایش روی دستگاه واقعی نیست. مسیرهای `MediaStoreSaver` (اندروید ۸/۹)، `AnimatedImages` و `Presentation.createForWidthAndHeight` هنوز روی گوشی اجرا نشده‌اند؛ چک‌لیست `QA.md` بخش ۱ برای همین نوشته شده.

---

## مرحله ۲۳ — بارگذاری واقعی و نظم بصری

### الف) بارگذاری (این چیزی بود که «کار نمی‌کرد»)

| محل | قبل | بعد |
|---|---|---|
| صفحهٔ نتیجه | `ProgressWave(progress = 0.5f)` — نوار **یخ‌زده روی ۵۰٪** مستقل از کار واقعی | عدد واقعی از `Progress.overall`؛ تا اولین اندازه‌گیری، نوار بی‌عدد (indeterminate) به‌جای عدد ساختگی |
| صفحهٔ اصلی | فقط «۲ فایل در حال کار» بدون هیچ نواری | نوار پیشرفت زنده زیر همان متن، از همان منبعی که صفحهٔ نتیجه می‌خواند |
| دکمهٔ اصلی | در حین کار فقط کم‌رنگ و بی‌صدا می‌شد (شبیه قفل‌کردن) | حالت `loading`: اسپینر + متن «در حال کاهش حجم…»، `liveRegion` برای screen reader، کلیک مسدود |
| صف | نوار صفر درصد در آغاز هر کار (شبیه گیرکردن) | نوار بی‌عدد تا اولین عدد واقعی |
| منبع عدد | هر صفحه جداگانه حدس می‌زد | `core/data/Progress.kt`: یک تابع `overall(jobs, live)` که دیتابیس (پیشرفت ویدیو) و نقشهٔ زنده (پیشرفت عکس) را با هم می‌بیند — ۷ تست در `ProgressTest.kt` |

نکتهٔ فنی: `JobState.Running.p` از دیتابیس فقط هر ۵۰۰ms برای ویدیو نوشته می‌شود، ولی `queue.liveProgress` هر فریمِ انکود عکس را دارد؛ حالا `live` بر `p` اولویت دارد و هیچ‌کدام از دو مسیر گم نمی‌شود.

### ب) رنگ، فونت، تراز

- **هالهٔ دکمه**: `BlurEffect(34f)` تمام‌عرض که بی‌وقفه نفس می‌کشید حذف شد. روی گوشی ۳ گیگابایتی این یک پاس GPU در هر فریم بود؛ حالا گرادیان شعاعی شفاف با همان ظاهر و تقریباً بدون هزینه.
- **پس‌زمینه**: `RuntimeShader` متحرک تمام‌صفحه (AGSL) حذف شد؛ یک گرادیان عمودی + دو هالهٔ خیلی کم‌رنگ که یک‌بار کشیده می‌شوند. دامنهٔ بنفش هم پایین آمد تا محتوا جلو بیفتد.
- **فاصلهٔ حروف منفی صفر شد** در همه‌جایی که فارسی رندر می‌شود: `KuchikHeader` (−۰٫۲)، `ResultScreen` (−۱٫۲ روی درصد)، `ResultBadge` (−۰٫۲)، `HomeScreen` (−۱ روی عدد آزاد‌شده). منفی‌کردن tracking برای لاتین درست است، برای خط متصل فارسی اتصال حروف را می‌شکند.
- **تراز نوری متن**: `includeFontPadding = false` + `LineHeightStyle(alignment = Center)` روی کل نردبان. این همان ۱–۲dp اختلافی است که باعث می‌شد متن در دکمه‌ها و نشان‌ها «یک پیکسل کج» به‌نظر برسد.
- **`SectionTitle` مشترک**: خط طلایی ۳dp + `titleSmall`، با فاصلهٔ یکسان بالا و پایین. قبلاً هر صفحه تیتر بخش خودش را جور دیگری می‌ساخت.
- **`ResultBadge`**: ارتفاع کمینه ۶۶dp و فاصلهٔ ۶dp، تا سه نشان کنار هم دقیقاً هم‌ارتفاع بمانند و متن دوخطی چیدمان را نشکند.
- **`preview/ui.html` از نو نوشته شد**: تمام توکن‌های `Theme.kt`/`Type.kt`، سه تم (روشن/تاریک/AMOLED)، دو زبان، و حالت‌های تازه (دکمهٔ در حال کار، نوار بی‌عدد، کارت «اصل فایل ماند»، تراشه‌های سقف حجم). دیگر ادعای «۱۱ صفحهٔ شبیه‌سازی‌شده» نیست؛ یک ورق طراحی است که با کد هم‌گام است.

### ج) شاهد CI

`Strict audit` اجرای `50534413221` و `Android` اجرای `50534413257` روی `65e6935`: هر دو **سبز** — ۱۰/۱۰ پاس با `PlanTest` (۱۸ تست)، `ProgressTest` (۷ تست) و `UiSmokeTest`، لینت strict و اسمنل کامل.

### د) خطای خودساخته‌ای که CI گرفت

`val Job.isActive` را به‌عنوان عضوِ `object Progress` نوشتم؛ از بیرون از object دیده نمی‌شد و `ProgressTest` کامپایل نشد (پاس ۱ اجرای `50532999748`). به extension سطح‌بالا تبدیل شد. این دقیقاً همان دلیلی است که تست‌ها را در CI اجرا می‌کنیم و نه فقط روی کاغذ.

### ه) باقی‌ماندهٔ صادقانه

- **P0-10 حذف اصل فایل‌ها با رضایت صریح**: هنوز پیاده نشده.
- **U1/U2/U4–U9**: بخشی از آن‌ها (tracking، تراز، هاله، پس‌زمینه، تیتر بخش، نشان‌ها، حالت بارگذاری) در همین مرحله انجام شد؛ ولی هم‌خوان‌سازی کامل انیمیشن‌های گذار بین صفحه‌ها و بازبینی جفت‌های کنتراست در ۲× فونت سیستم انجام نشده.
- **فاز ۶**: سبک‌کردن `audit.yml` (تک‌پاس + فشرده‌سازی فایل‌های نمونه) انجام نشده؛ ۱۰ پاس هنوز سر جایش است.
- **آزمایش دستگاه**: هیچ‌کدام از این‌ها روی گوشی واقعی دیده نشده. هیچ ادعای «روان» یا «اندازه‌گیری‌شده» در این گزارش نیست؛ فقط تغییر کد و سبز بودن CI.
