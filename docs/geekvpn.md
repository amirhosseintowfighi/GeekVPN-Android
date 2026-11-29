# GeekVPN-Android: راهنمای فورک

این ریپو فورک [v2rayNG](https://github.com/2dust/v2rayNG) است. قوانین upstream
(`AGENTS.md`) سر جایشان هستند. این فایل فقط چیزهایی را می‌گوید که GeekVPN اضافه
یا عوض کرده است.

## اصل کار

- هسته‌ی شبکه‌ی v2rayNG (`service/`، `fmt/`، `core/`) تا جای ممکن دست نمی‌خورد.
  کد GeekVPN زیر `V2rayNG/app/src/main/java/com/geekvpn/` زندگی می‌کند و از
  بالای کد v2rayNG صدایش می‌زند.
- `namespace` همان `com.v2ray.ang` مانده است (کلاس `R` و JNI کتابخانه‌ی hev به
  آن بسته‌اند). فقط `applicationId` عوض شده است: `com.geekvpn.app`
  (و `com.geekvpn.app.staging`).
- لایسنس GPL-3.0 است، مثل upstream.

## sync با upstream

```bash
git remote add upstream https://github.com/2dust/v2rayNG.git   # یک بار
git fetch upstream master
git merge upstream/master          # merge، نه rebase: تاریخچه‌ی upstream دست‌نخورده می‌ماند
git submodule update --init --recursive
```

جاهایی که conflict محتمل است، چون عمداً عوض شده‌اند:

| فایل | تغییر GeekVPN |
|---|---|
| `V2rayNG/app/build.gradle.kts` | applicationId، نسخه، flavorهای `staging`/`prod`، غیرفعال‌کردن F-Droid، `ndkVersion` از property |
| `.github/workflows/build.yml` | کاملاً بازنویسی شده (پایین را ببین) |
| `res/values*/strings.xml` | `app_name` و چند برچسب برند |
| آیکن‌ها (`mipmap-*`، `drawable-*dpi/ic_stat_*`) | خروجی `branding/gen_icons.py`؛ بعد از merge دوباره اجرایش کن |
| `res/xml/shortcuts.xml` | `targetPackage`؛ میانبر «اسکن QR» حذف شده |
| `AndroidManifest.xml` | مجوز `CAMERA` با `tools:node="remove"` حذف شده (اسکن QR v2rayNG از هیچ جای UI در دسترس نیست)؛ `REQUEST_INSTALL_PACKAGES` برای به‌روزرسانی |
| `core/CoreConfigContextBuilder.kt` | یک خط: پروفایل قبل از ساخت کانفیگ از `IpOverrides.apply` رد می‌شود (اسکنر) |
| `service/RealPingWorkerService.kt` | یک خط: پیش‌تست TCP هم به IP تمیز (override) می‌رود، نه آدرس خود کانفیگ |
| `core/CoreServiceManager.kt` | `FailoverMonitor` بعد از شروع هسته ساخته و قبل از توقفش متوقف می‌شود (`startFailoverMonitor`) |
| `AngApplication.kt` | یک خط: `V2rayScreens.install` (هیچ صفحه‌ی v2rayNG نشان داده نمی‌شود) |
| `service/QSTileService.kt`، `receiver/WidgetProvider.kt`، `ui/shortcut/ScStartActivity.kt`، `ScSwitchActivity.kt` | یک خط: با «سرور: خودکار» شروع از بیرون اپ به `QuickConnect` می‌رود |
| `util/Utils.kt` (`receiverFlags`) | receiverهای زمان اجرا (فرمان هسته، وضعیت Home و کاشی) همیشه `RECEIVER_NOT_EXPORTED`؛ upstream از API 33 آن‌ها را exported می‌کند و هر اپی می‌توانست VPN را قطع کند یا وضعیت دروغ نشان دهد |
| `receiver/WidgetProvider.kt` | کلیک ویجت v2rayNG به `InfoWidgetToggle` (exported نیست) می‌رود؛ action `widget.click` از manifest و `onReceive` حذف شده |
| `AndroidManifest.xml` (Tasker) | `TaskerActivity` و `TaskerReceiver` غیرفعال‌اند: صفحه‌ی تنظیمش بسته است و receiver بدون مجوز اجازه می‌داد هر اپی VPN را روشن یا خاموش کند |
| `core/LauncherManager.kt` | هشدار TLS بدون بررسی گواهی متن GeekVPN (`geek_toast_insecure_tls`) را دارد و دیگر clipboard را بازنویسی نمی‌کند |

بعد از merge، اگر `AndroidLibXrayLite` جلو رفته باشد، CI خودش AAR را دوباره می‌سازد
(کلید cache به gitlink submodule بسته است).

## flavorها و تنظیمات

دو بُعد flavor داریم: `distribution` (فقط `playstore`؛ `fdroid` تعریف شده ولی
variantهایش ساخته نمی‌شوند) و `env` (`staging`، `prod`). variantهای واقعی:
`playstoreStagingDebug`، `playstoreProdDebug` و نسخه‌های release آن‌ها.

آدرس API در `BuildConfig.API_BASE` است و از یکی از این‌ها خوانده می‌شود، به همین
ترتیب: `-P`، متغیر محیطی، یا `V2rayNG/local.properties`:

```properties
GEEK_API_BASE_STAGING=https://...
GEEK_API_BASE_PROD=https://...
```

اگر مقدار نباشد، یک host با پسوند `.invalid` جایش می‌نشیند. آدرسی که `https://`
نباشد بیلد را می‌شکند. هیچ آدرس واقعی در ریپو commit نمی‌شود. در CI همین دو اسم
GitHub Secret هستند.

### رسیدن به API وقتی فیلتر است (`com.geekvpn.api.ApiRoutes`)

- `GEEK_API_FALLBACKS_STAGING` و `GEEK_API_FALLBACKS_PROD` (اختیاری، از همان جاها و در CI
  از GitHub Secrets): فهرست آدرس‌های mirror همان بک‌اند، جداشده با ویرگول، همه `https://`.
  آدرس می‌تواند مسیر هم داشته باشد (`https://mirror.example/geek`).
- `ApiFailover` هر درخواست را روی آدرس اصلی می‌سازد و اگر جواب نیاید یا چیزی غیر از
  API جواب بدهد (صفحه‌ی فیلتر، captive portal: هر جوابی که JSON نیست) به آدرس بعدی
  می‌برد. آخرین آدرسی که جواب داده تا پایان عمر پروسه اول امتحان می‌شود.
- GET همیشه جابه‌جا می‌شود. بقیه (خرید، refresh توکن که با هر استفاده عوض می‌شود) فقط وقتی
  که درخواست ثابت‌شده به بک‌اند نرسیده: خطای DNS، اتصال یا TLS، یا جواب غیر API زیر ۵۰۰.
  ۵xx یک CDN ممکن است بعد از اجرای درخواست آمده باشد و تکرار نمی‌شود (`ApiFailoverPolicy`، با تست).
- خود اپ از VPN مستثناست، پس `CoreProxySelector` وقتی هسته بالاست API را از proxy محلی HTTP
  هسته می‌فرستد و بعد مستقیم؛ OkHttp فقط وقتی اتصال به proxy نشود سراغ مسیر مستقیم می‌رود.
  بالا بودن هسته با وصل شدن به پورت آن روی localhost معلوم می‌شود (۳ ثانیه به خاطر می‌ماند)،
  چون پروسه‌ی اصلی دید دیگری به پروسه‌ی VPN ندارد.

## `libv2ray.aar` چطور ساخته می‌شود

upstream این AAR را از release‌های `2dust/AndroidLibXrayLite` دانلود می‌کند. ما
از سورس می‌سازیمش، چون اسکنر IP کلادفلر (`cfscan/`، Go) باید داخل همان AAR باشد:
هر AAR ساخته‌شده با gomobile runtime Go و کلاس‌های `go.*` خودش را دارد و دو تا از
آن‌ها در یک APK با هم تداخل می‌کنند.

`scripts/build-libv2ray.sh`:

1. یک کپی موقت از submodule `AndroidLibXrayLite` می‌گیرد (خود submodule دست نمی‌خورد).
2. داده‌های geo را مثل workflow خود upstream دانلود می‌کند (`gen_assets.sh`).
3. `go mod tidy` را اجرا می‌کند. بعد ماژول `cfscan` را با یک `replace` محلی به
   گراف ماژول هسته اضافه می‌کند تا هر دو با یک نسخه از وابستگی‌ها ساخته شوند.
4. `xray-core` را با همان نسخه‌ای که `go.mod` می‌گوید کپی می‌کند، patchهای
   `scripts/xray-patches/` را رویش اعمال می‌کند، تست‌های همان پوشه را اجرا می‌کند و
   با یک `replace` جای ماژول اصلی می‌گذارد. patchی که دیگر اعمال نشود بیلد را می‌شکند.
   فعلاً یک patch داریم: VLESS بدون TLS را دوباره مجاز می‌کند، چون سرویس‌های تونل
   هنوز این شکل را دارند و Xray جدید ردش می‌کند (توضیح و شرط حذفش در README همان پوشه).
5. `gomobile bind -androidapi 24 ./ <cfscan>` را اجرا می‌کند و خروجی را در
   `V2rayNG/app/libs/libv2ray.aar` می‌گذارد. قبل و بعد از bind بررسی می‌کند که هر سه
   فایل geo (`geosite.dat`، `geoip.dat`، `geoip-only-cn-private.dat`) در AAR باشند؛
   v2rayNG هر قانون `geoip:private` را به فایل سوم می‌برد و بدون آن مسیریابی Xray
   ساخته نمی‌شود (`failed to build routing configuration`).

در کاتلین، هسته `libv2ray.Libv2ray` است و اسکنر `cfscan.Cfscan`. فقط
`com.geekvpn.scanner.CfScanNative` به `cfscan.*` دست می‌زند.

برای ساخت محلی به Go، `gomobile` و `gobind` با همان نسخه‌ی `golang.org/x/mobile`
که در `AndroidLibXrayLite/go.mod` آمده، `jq`، و متغیرهای `ANDROID_HOME` و
`ANDROID_NDK_HOME` نیاز داری. بعدش `libhevtun` را با `compile-hevtun.sh` بساز و
`libs/` را در `V2rayNG/app/` کپی کن، مثل CI.

## CI

`.github/workflows/build.yml` روی هر push اجرا می‌شود:

- `libv2ray`: AAR را می‌سازد (یا از cache برمی‌دارد) و تست‌های `cfscan` را اجرا می‌کند.
- `app`: `./gradlew lint test assembleDebug assembleRelease` را اجرا می‌کند و APKهای
  debug را آپلود می‌کند: `arm64-v8a`، `armeabi-v7a` و `universal`. اگر کلید
  release تنظیم شده باشد، APKهای امضاشده‌ی `prod` و `mapping.txt` هم زیر اسم
  `release` آپلود می‌شوند (بخش «release» پایین را ببین).

- `device-smoke`: روی Emulator با API 24، 30، 35 و 37 اول APK `universal` debug و
  بعد همان APK release (با R8) را نصب و اجرا می‌کند (`scripts/ci/device-smoke.sh`).
  نتیجه‌ی release در پوشه‌ی `apiNN-release` است. API 37 فعلاً غیرمسدودکننده است:
  image آن روی رانرهای GitHub در لایه‌ی گرافیک emulator (gfxstream) crash می‌کند و
  system_server را پایین می‌آورد، پس با `-gpu guest` اجرا می‌شود و قرمز شدنش کل
  action را قرمز نمی‌کند. job قرمز می‌شود اگر:
  - اپ crash کند؛
  - صفحه‌ی «درباره» نسخه‌ی `cfscan` را نشان ندهد؛
  - `scripts/ci/a11y-check.py` روی صفحه‌های GeekVPN چیزی پیدا کند: هر چیز
    قابل لمس باید حداقل ۴۴dp باشد و متن یا contentDescription داشته باشد.
    گزارشش `a11y.txt` است.
- محدودیت‌ها: job `app` حداکثر ۴۵ دقیقه است (اجرای عادی ۸ تا ۱۵ دقیقه). Gradle با `-Xmx6g` و
  `--max-workers=3` اجرا می‌شود، چون دو بار R8 و lint دو variant release در daemon چهار گیگی
  یک ساعت بی‌صدا ماندند، و هر دو دقیقه مصرف حافظه‌ی رانر و پروسه‌های java در log می‌آید.
  image هر Emulator قبل از action با سه بار تلاش نصب می‌شود (دانلود نیمه‌کاره «Premature EOF»).
- `publish-screenshots`: اسکرین‌شات‌ها، dump صفحه و logcat هر API را در branch
  `ci/screenshots` زیر پوشه‌ای به اسم branch منبع می‌گذارد (`/` به `_` تبدیل
  می‌شود) و با هر اجرا جایگزینشان می‌کند. `RUN.txt` می‌گوید از کدام commit و run آمده‌اند.

## release

- build release با R8 کوچک و obfuscate می‌شود (`isMinifyEnabled`،
  `isShrinkResources`). قانون‌ها در `V2rayNG/app/proguard-rules.pro` هستند. کد
  v2rayNG، bindingهای gomobile (`go.*`، `libv2ray.*`، `cfscan.*`) و MMKV کامل نگه
  داشته می‌شوند. از کد GeekVPN فقط فیلدها و constructorها می‌مانند، چون همه‌ی
  مدل‌های API و MMKV با Gson خوانده می‌شوند و اسم فیلدها همان فرمت ذخیره است.
- `versionCode` شماره‌ی run در CI است و `versionName` اسم tag (بدون `v`).
- کلید امضا فقط از GitHub Secrets می‌آید، هیچ‌وقت از ریپو:

  | Secret | مقدار |
  |---|---|
  | `GEEK_RELEASE_KEYSTORE` | فایل `.jks` به base64 (`base64 -w0 release.jks`) |
  | `GEEK_RELEASE_STORE_PASSWORD` | رمز keystore |
  | `GEEK_RELEASE_KEY_ALIAS` | alias کلید |
  | `GEEK_RELEASE_KEY_PASSWORD` | رمز کلید |

  ساخت کلید (یک بار، روی سیستم خودت؛ فایل و رمزها را جای امن نگه دار، بدون آن‌ها
  آپدیت اپ ممکن نیست):

  ```bash
  keytool -genkeypair -v -keystore release.jks -alias geekvpn \
    -keyalg RSA -keysize 4096 -validity 10000
  ```

  برای بیلد محلی همین چهار اسم در `V2rayNG/local.properties` می‌آیند، با
  `GEEK_RELEASE_STORE_FILE=<مسیر فایل>` به‌جای base64.
- بدون کلید، release با کلید debug امضا می‌شود تا CI بتواند نسخه‌ی R8 را روی
  Emulator تست کند. این APK آپلود یا منتشر نمی‌شود.
- انتشار: یک tag `v*` push کن (مثلاً `git tag v1.0.0 && git push origin v1.0.0`).
  اگر کلید تنظیم شده باشد و همه‌ی تست‌ها سبز باشند، job `publish-release` یک
  GitHub Release با APKهای امضاشده‌ی `prod` می‌سازد. متن release از
  `docs/release-notes/<tag>.md` می‌آید اگر باشد (همان «تغییرات» پنجره‌ی به‌روزرسانی).

## به‌روزرسانی از داخل اپ (`com.geekvpn.update`)

- اپ در Google Play نیست، پس خودش نسخه‌ی جدید را پیدا می‌کند. `AppUpdater` هر بار
  که `HomeActivity` جلو می‌آید (حداکثر هر ۶ ساعت یک بار) `GET /api/app/version` را از
  بک‌اند می‌پرسد. بک‌اند آخرین GitHub Release همین ریپو را می‌خواند
  (`APP_RELEASE__GITHUB_REPO`)، cache می‌کند و برای هر ABI آدرس APK و SHA-256 آن را
  برمی‌گرداند. `APP_RELEASE__MIRROR_BASE_URL` فایل‌ها را از یک mirror داخل ایران
  می‌دهد و `APP_RELEASE__MIN_VERSION` نسخه‌های قدیمی‌تر را «اجباری» می‌کند (بنر
  بسته نمی‌شود).
- انتخاب APK و مقایسه‌ی نسخه در `UpdatePlan` است (خالص، با تست): ABI گوشی به ترتیب
  `Build.SUPPORTED_ABIS`، وگرنه `universal`؛ فقط `https`.
- دانلود در cache (`cache/updates`)، بعد SHA-256 چک می‌شود و با
  `getPackageArchiveInfo` بررسی می‌شود که همین پکیج با همان نسخه باشد. نصب با
  نصب‌کننده‌ی خود اندروید از طریق FileProvider موجود (`${applicationId}.cache`). اگر
  «نصب برنامه‌های ناشناس» برای اپ روشن نباشد، صفحه‌ی همان تنظیم باز می‌شود.
- فقط build `prod` و release خودش را به‌روز می‌کند؛ debug و staging کلید یا پکیج
  دیگری دارند.
- UI: بنر بالای خانه، ردیف «به‌روزرسانی برنامه» در حساب، و پنجره‌ی
  `ui/update/UpdateSheet`.

## گزارش مشکل (`com.geekvpn.support`، `ui.support.ReportActivity`)

- «حساب ← گزارش مشکل»: کاربر مشکل را می‌نویسد و اپ یک گزارش فنی ضمیمه می‌کند:
  نسخه‌ی اپ و اندروید، مدل گوشی، نوع شبکه (برای موبایل MCC-MNC اپراتور)، حالت،
  مسیر، هسته، شکل کانفیگ انتخاب‌شده (پروتکل، transport، امنیت، پورت، نوع سرویس)،
  آخرین خطای شروع اتصال (`ConnectionPrefs.lastFailure`) و آخرین خط‌های logcat خود اپ.
- قبل از ارسال `ProblemReport.redact` لینک‌ها، UUID، IPv4/IPv6، hostها، ایمیل و
  رشته‌های کلیدمانند را با placeholder عوض می‌کند (با تست). کاربر گزارش فنی را قبل
  از ارسال می‌بیند.
- ارسال با `POST /api/miniapp/tickets` (همان تیکت مینی‌اپ، دسته‌ی `connection`)؛
  ادمین در پنل و ربات جواب می‌دهد. کاربر مهمان حساب ندارد، پس گزارش کپی می‌شود و
  ربات باز می‌شود.

## نوتیفیکیشن از Firebase (`com.geekvpn.push`)

- Firebase Cloud Messaging بدون `google-services.json` و بدون plugin گوگل وصل می‌شود:
  مقدارها از `-P`، متغیر محیطی یا `local.properties` می‌آیند و در CI از GitHub Secrets.
  اگر یکی خالی باشد push خاموش است و اپ اصلاً به Firebase دست نمی‌زند.

  | اسم | از کجای کنسول Firebase (Project settings ← General ← Your apps) |
  |---|---|
  | `GEEK_FIREBASE_APP_ID` | «App ID» اپ اندروید با پکیج `com.geekvpn.app` |
  | `GEEK_FIREBASE_APP_ID_STAGING` | اختیاری: همان برای `com.geekvpn.app.staging` |
  | `GEEK_FIREBASE_API_KEY` | «Web API Key» |
  | `GEEK_FIREBASE_PROJECT_ID` | «Project ID» |
  | `GEEK_FIREBASE_SENDER_ID` | «Project number» (Cloud Messaging ← Sender ID) |

- هر نصب عضو topic `all` می‌شود؛ از کنسول (Messaging ← New campaign ← Notifications)
  می‌شود به اپ یا به topic `all` پیام داد. اگر اپ پشت صحنه باشد خود Firebase
  نوتیفیکیشن را روی کانال «اطلاعیه‌ها» نشان می‌دهد، جلوی صحنه `GeekMessagingService`.
  فیلد داده‌ی `url` (فقط https) با زدن نوتیفیکیشن باز می‌شود.
- Firebase هنگام باز شدن اپ (`LaunchActivity`، `HomeActivity`) و در `GeekMessagingService`
  راه می‌افتد، نه با androidx.startup: `LogUtil` به MMKV نیاز دارد و MMKV در
  `AngApplication.onCreate` آماده می‌شود.
- جواب پشتیبانی به تیکت هم push می‌شود: اپ بعد از ورود توکن FCM را به
  `POST /api/miniapp/push-token` می‌دهد (`PushRegistration`، فقط وقتی توکن یا حساب
  عوض شده) و موقع خروج `push-token/forget` را صدا می‌زند. بک‌اند
  (`PUSH__FCM_SERVICE_ACCOUNT`) یک پیام فقط-داده با `type=ticket` می‌فرستد؛
  `GeekMessagingService` آن را روی کانال «پاسخ پشتیبانی» نشان می‌دهد و زدنش همان
  گفتگو را در `TicketsActivity` (`EXTRA_TICKET_ID`) باز می‌کند. پیام تلگرام مثل قبل
  هم می‌رود.
- تحویل push به سرویس‌های گوگل روی گوشی بستگی دارد؛ در ایران وقتی VPN قطع است
  ممکن است دیر برسد.

## تیکت‌های من (`support.Tickets`، `ui.support.TicketsActivity`)

- «حساب ← تیکت‌های من» (فقط برای کاربر واردشده) همان تیکت‌های ربات و مینی‌اپ را
  نشان می‌دهد: فهرست، گفتگوی هر تیکت، جواب دادن و ثبت تیکت جدید با موضوع‌های ربات.
  API همان مینی‌اپ است: `GET/POST /api/miniapp/tickets` و
  `GET/POST /api/miniapp/tickets/{id}/messages`.
- صفحه‌ی باز هر ۲۰ ثانیه تازه می‌شود و با برگشتن به صفحه هم فوراً. جواب پشتیبانی
  مثل قبل در ربات هم می‌آید. تیکت بسته جواب نمی‌گیرد.
- حداقل طول پیام همان ۱۰ حرف ربات است.
- ردیف «تیکت‌های من» در حساب تعداد جواب‌های نخوانده را نشان می‌دهد (`unreadCount`، هر بار که
  `HomeActivity` جلو می‌آید).

## دعوت از دوستان (`account.Referral`، `ui.referral.ReferralActivity`)

- «حساب ← دعوت از دوستان» (فقط کاربر واردشده) از `GET /api/miniapp/referral` می‌خواند:
  کد، تعداد دعوت‌شده و خریدار، درآمد و درآمد در انتظار، و شرط‌ها (هدیه‌ی عضویت و درصد
  خرید اول و خریدهای بعدی؛ bps از سرور، چون ادمین آن‌ها را عوض می‌کند).
- لینک همان deep link ربات است: `https://t.me/<GEEK_BOT_USERNAME>?start=ref_<code>`.

## مصرف روزانه (`com.geekvpn.usage.DailyUsage`، `ui.usage.UsageActivity`)

- بک‌اند فقط مصرف کل هر سرویس را نگه می‌دارد، پس تاریخچه‌ی روزانه روی خود گوشی ساخته
  می‌شود: `FailoverMonitor` در پروسه‌ی `:daemon` هر ۳۰ ثانیه (و موقع شروع و توقف)
  شمارنده‌های `TrafficStats` همان UID اپ را می‌خواند و تفاوت را به روز محلی اضافه می‌کند
  (MMKV `GEEK_USAGE`، ۴۵ روز). سوکت‌های هسته و تونل مال همین UID هستند، پس این عدد
  همان ترافیک به سرور است.
- «حساب ← مصرف روزانه» نمودار ۷ یا ۳۰ روز، مجموع، میانگین و پرمصرف‌ترین روز را نشان
  می‌دهد. «این گوشی» سهم دستگاه‌های دیگرِ همان سرویس را ندارد.
- برای کاربر واردشده، هر سرویس حساب هم یک گزینه است: بک‌اند هر بار که مصرف را از پنل
  می‌خواند آخرین عدد هر روز (به وقت تهران) را در `subscription_usage_days` نگه می‌دارد
  (۶۲ روز) و `GET /api/miniapp/subscriptions/{id}/usage-days?days=` مصرف هر روز را
  از تفاضل روزها می‌دهد؛ همه‌ی دستگاه‌های سرویس با هم. کم شدن عدد یعنی پنل شمارنده
  را صفر کرده (تمدید). اولین روز ثبت‌شده فقط مبناست.
- «سقف مصرف» (`usage.DataCap`، `DataCapPolicy`، با تست) در همان صفحه، فقط برای «این گوشی»:
  یک سقف روزانه یا ماهانه (ماه تقویمی) روی همان عدد `DailyUsage`. `CapNotifier` بعد از هر
  نمونه‌ی ۳۰ ثانیه‌ای در `FailoverMonitor` چک می‌کند: در ۸۰٪ یک نوتیفیکیشن، در سقف یکی دیگر
  (هر کدام یک بار برای هر دوره و هر عدد سقف). با «قطع اتصال»، VPN فقط وقتی قطع می‌شود که
  همین اتصال از سقف رد شده باشد؛ اتصال دوباره بعد از آن یعنی کاربر می‌خواهد ادامه بدهد.
  تنظیم در MMKV `GEEK_USAGE` است. اسکرین‌شات: `preview-usage-cap`.

## تاریخچه‌ی اتصال (`connection.ConnectionHistory`، `ui.history.HistoryActivity`)

- «حساب ← تاریخچه‌ی اتصال»: هر اتصال از بالا آمدن تا توقف هسته، با سرور، ساعت، مدت، حجم،
  تعداد تعویض سرور (failover) و دلیل پایان اگر عادی نبوده (سقف مصرف، یا «ناتمام» وقتی پروسه‌ی
  VPN بدون توقف هسته مرده). ۳۰ روز و حداکثر ۲۰۰ مورد.
- `FailoverMonitor` در `:daemon` می‌نویسد: شروع، هر ۳۰ ثانیه همراه نمونه‌ی مصرف (`lastSeenAt`
  و حجم)، failover و توقف. اتصالی که باز مانده با شروع بعدی در همان `lastSeenAt` بسته می‌شود
  (`HistoryLog`، خالص، با تست). MMKV `GEEK_HISTORY`، JSON با Gson؛ اسم فیلدها فرمت ذخیره است.
- اسکرین‌شات: `preview-history`.

## DNS (`routing.DnsPresets`، `ui.dns.DnsActivity`)

- «حساب ← DNS» چند سرویس DNS over HTTPS را برای DNS راه دور خود v2rayNG (`PREF_REMOTE_DNS`)
  پیشنهاد می‌کند: پیش‌فرض v2rayNG، کلادفلر با IP، گوگل، Quad9، AdGuard (تبلیغ و ردیاب) و
  Family کلادفلر. تنظیم همان تنظیم v2rayNG است و از `MmkvSettingsStore` می‌گذرد، پس «تنظیمات
  پیشرفته» همان را نشان می‌دهد و اتصال در حال اجرا با برگشتن به Home دوباره ساخته می‌شود.
  مقداری که هیچ‌کدام نباشد «دستی» نشان داده می‌شود و دست نمی‌خورد تا کاربر یکی را بزند.
- DNS داخلی (سایت‌های مستقیم) عوض نمی‌شود. اسکرین‌شات: `preview-dns`.

## تست سرعت (`com.geekvpn.speedtest`، `ui.speedtest.SpeedTestActivity`)

- «حساب ← تست سرعت»: پینگ (میانه‌ی ۵ بار)، دانلود و آپلود با `speed.cloudflare.com`.
  هر مرحله حداکثر ۱۰ ثانیه است (دانلود تا ۵۰ و آپلود تا ۲۰ مگابایت).
- اپ از VPN خودش مستثناست، پس وقتی وصل است تست از proxy محلی هسته می‌رود (مثل IP
  خروجی) و سرعت VPN را می‌سنجد؛ وقتی قطع است سرعت شبکه‌ی خود گوشی را.

## عیب‌یاب اتصال (`com.geekvpn.diagnose`، `ui.diagnose.DiagnoseActivity`)

- «حساب ← عیب‌یاب اتصال» با باز شدن این‌ها را به ترتیب بررسی می‌کند: شبکه‌ی گوشی، سایت‌های
  داخلی (آپارات، دیجی‌کالا)، سایت‌های خارجی (کلادفلر، check-host)، سرور انتخاب‌شده (resolve
  و اتصال TCP به همان آدرسی که اتصال واقعی استفاده می‌کند، یعنی با IP تمیز اسکنر اگر اعمال
  شود)، فقط وقتی وصل است ترافیک از proxy محلی هسته، و API خود GeekVPN.
- خود اپ از VPN مستثناست، پس همه‌ی بررسی‌ها به‌جز «ترافیک از VPN» شبکه‌ی خود گوشی را می‌بینند،
  حتی وقتی وصل است. برای Hysteria و WireGuard (UDP) فقط resolve شدن نام چک می‌شود.
- نامی که فقط به آدرس خصوصی resolve شود (جواب معمول فیلتر) «فیلتر» حساب می‌شود.
- `Diagnosis.verdict` (خالص، با تست) از نتیجه‌ها یک حکم می‌سازد، به ترتیب اهمیت: شبکه نیست،
  اینترنت نیست، سروری انتخاب نشده، سرور فیلتر است، اینترنت بین‌الملل قطع است (سایت‌های داخلی
  باز می‌شوند ولی خارجی نه؛ توصیه: سرویس تونل)، سرور جواب نمی‌دهد، تونل ترافیک رد نمی‌کند،
  فقط API در دسترس نیست، یا مشکلی نیست. هر حکم یک توصیه‌ی فارسی دارد.
- «ارسال به پشتیبانی» «گزارش مشکل» را با حکم و یک خط فنی بدون آدرس
  (`diagnosis: server_down (network=ok …)`) باز می‌کند (`ReportActivity.EXTRA_DESCRIPTION`).
  اسکرین‌شات: `preview-diagnose`.

## اشتراک VPN با دستگاه دیگر (`com.geekvpn.share`، `ui.share.ShareActivity`)

- «حساب ← اشتراک VPN با دستگاه دیگر» همان تنظیم «اشتراک‌گذاری پروکسی در شبکه محلی» خود v2rayNG
  (`PREF_PROXY_SHARING`) را روشن می‌کند. با آن inbound محلی SOCKS هسته روی همه‌ی آدرس‌ها گوش
  می‌دهد. inbound SOCKS در Xray روی همان پورت HTTP هم می‌فهمد. تغییر از `MmkvSettingsStore` می‌گذرد،
  مثل «تنظیمات پیشرفته»، تا اتصال در حال اجرا با برگشتن به Home دوباره ساخته شود.
- صفحه برای هر آدرس IPv4 خصوصی گوشی روی وای‌فای، هات‌اسپات (`ap*`، `swlan*`) یا USB
  (`rndis*`) یک کارت با `IP:پورت`، QR `socks5://…` و دکمه‌ی کپی نشان می‌دهد (`LanShare.pick`،
  با تست). آدرس اپراتور (CGNAT) و تونل خود VPN کنار گذاشته می‌شوند. اگر نام کاربری SOCKS در
  تنظیمات پیشرفته باشد، صفحه می‌گوید proxy آن را می‌خواهد.
- هشدار: مصرف دستگاه‌های دیگر از حجم همان سرویس است. اسکرین‌شات: `preview-share`.

## اتصال خودکار و Kill Switch (`com.geekvpn.autoconnect`، `ui.autoconnect.AutoConnectActivity`)

- «حساب ← اتصال خودکار و Kill Switch». «با روشن شدن گوشی» همان تنظیم `PREF_IS_BOOTED`
  خود v2rayNG است (`BootReceiver`).
- «روی وای‌فای ناشناس»: یک network callback با PendingIntent برای Wi-Fi ثبت می‌شود
  (`AutoConnect.sync`)، پس هیچ سرویسی لازم نیست زنده بماند. `WifiJoinReceiver` در
  پروسه‌ی `:daemon` اجرا می‌شود، چون فقط آنجا معلوم است هسته روشن است یا نه. اگر شبکه
  در فهرست «مورد اعتماد» نباشد، VPN روشن می‌شود. شبکه‌ها مثل اسکنر از روی DNS و
  domain که DHCP داده شناخته می‌شوند (SSID مجوز location می‌خواهد)، پس دو شبکه با
  تنظیمات پیش‌فرض یکسان روتر ممکن است یکی دیده شوند.
- «روی داده‌ی موبایل»: همان سازوکار برای شبکه‌ی موبایل (`ACTION_MOBILE`). تصمیم روی شبکه‌ی
  فعال گرفته می‌شود، پس وقتی وای‌فای مورد اعتماد هم وصل است VPN روشن نمی‌شود.
- «زمان‌بندی روزانه» (`autoconnect.Schedule`، با تست): هر روز سر ساعت شروع وصل و سر ساعت پایان
  قطع می‌کند؛ بازه می‌تواند از نیمه‌شب رد شود. alarm غیردقیق (`setWindow`، پنجره‌ی ۵ دقیقه)
  است و مجوز exact alarm نمی‌خواهد. `ScheduleReceiver` در `:daemon` است و بعد از هر alarm
  alarm بعدی را می‌گذارد. boot و `HomeActivity.onCreate` هم آن را دوباره می‌گذارند. شروع
  مثل وای‌فای: اگر از پس‌زمینه مجاز نباشد یک اعلان «وقت اتصال است» می‌آید.
- از API 31، شروع foreground service از پس‌زمینه فقط وقتی مجاز است که بهینه‌سازی باتری
  برای اپ خاموش باشد. در غیر این صورت یک اعلان «اتصال» می‌آید که Home را با
  `EXTRA_CONNECT` باز می‌کند. اگر مجوز VPN هنوز داده نشده باشد هم همین اتفاق می‌افتد.
- callback بعد از reboot، به‌روزرسانی اپ و force-stop از بین می‌رود. `AutoConnectBootReceiver`
  و `HomeActivity.onCreate` آن را دوباره ثبت می‌کنند.
- Kill Switch را اپ خودش نمی‌تواند روشن کند. صفحه قدم‌ها را توضیح می‌دهد و تنظیمات VPN
  اندروید را باز می‌کند («VPN همیشه روشن» + «مسدود کردن اتصال‌های بدون VPN»).

## ویجت صفحه‌ی اصلی (`com.geekvpn.widget.InfoWidget`)

- ویجت «GeekVPN: وضعیت سرویس» (۴×۱): اسم سرویس، حجم و روزهای مانده با نوار، وضعیت اتصال
  و دکمه‌ی اتصال/قطع. سرویس همان سرویسِ سرور انتخاب‌شده است و اگر لینک دستی انتخاب شده
  باشد اولین سرویس فعال (`WidgetInfo`، با تست).
- مثل ویجت خود v2rayNG در پروسه‌ی `:daemon` است تا broadcast وضعیت هسته را بشنود. داده را
  از همان MMKV حساب (`GEEK_ACCOUNT`) می‌خواند و بعد از هر sync حساب یا خروج،
  `AccountSync` آن را دوباره می‌کشد. اتصال با «سرور: خودکار» از `QuickConnect` می‌رود.
- دکمه‌ی اتصال/قطع به `InfoWidgetToggle` می‌رود که exported نیست؛ receiver خود ویجت باید
  exported باشد (launcher به آن broadcast می‌دهد) و قبلاً هر اپی می‌توانست با همان action
  VPN را روشن یا خاموش کند.

## از ربات: وضعیت سرورها، سؤالات متداول، اعلان‌ها، لینک جدید (`ui.info`)

برای کاربر واردشده، همان API مینی‌اپ:

- «حساب ← وضعیت سرورها» (`ServerStatusActivity`): `GET /api/miniapp/servers`، سلامت و بار هر
  سرور مثل دکمه‌ی «وضعیت سرورها»ی ربات.
- «حساب ← سؤالات متداول» (`FaqActivity`): `GET /api/miniapp/faq`، همان متن ربات
  (`faq_content.py`)، هر سؤال با زدن باز می‌شود.
- «حساب ← اعلان‌ها» (`NotificationsActivity`): `GET/POST /api/miniapp/preferences`، پنج کلید
  تنظیمات ربات (پایان زمان، کم شدن حجم، تخفیف‌ها، اخبار، ساعات سکوت). هر تغییر فوراً ذخیره
  می‌شود و اگر نشد کلید برمی‌گردد. هشدارهای محلی اپ (`UsageAlerts`) به این‌ها وابسته نیستند.
- «ساخت لینک جدید» در پنجره‌ی «لینک و QR سرویس»: بعد از تأیید
  `POST /api/miniapp/subscriptions/{id}/rotate`؛ پنل اعتبار جدید می‌دهد و لینک قبلی از کار
  می‌افتد، بعد حساب sync می‌شود تا همین گوشی لینک جدید را بگیرد. ۴۰۹ یعنی پنل آن سرویس این
  کار را بلد نیست.
- دکمه‌ی مداد روی کارت هر سرویس (`account.ServiceOwnerViewModel`، `ui.services.OwnerDialogs`، با تست)
  سه دکمه‌ی صاحب سرویس ربات را دارد؛ هر سه همان `ServiceOwnership` ربات را صدا می‌زنند، پس
  کلیدهای فروشگاه، گزارش به ادمین و پیام به گیرنده همان‌اند:
  - «تغییر نام»: `POST /api/miniapp/subscriptions/{id}/name`. اسم خالی یا `-` اسم پلن را برمی‌گرداند،
    حداکثر ۳۲ حرف بعد از فشرده شدن فاصله‌ها (`OwnerInput`، همان قاعده‌ی ربات). اسم (`displayName`)
    جای اسم پلن روی کارت و تب گروه v2rayNG می‌نشیند (`SubscriptionPlan.remarksOf`)؛ لینک عوض نمی‌شود.
  - «انتقال به کاربر دیگر»: آیدی عددی تلگرام (رقم فارسی هم)، بعد تأیید ربات «مطمئنی؟».
    `POST …/transfer` فوری و برگشت‌ناپذیر است؛ لینک و حجم همان می‌ماند و تمدید خودکار خاموش می‌شود.
  - «برگشت وجه»: اول `GET …/refund` (مبلغ و مهلت، یا دلیل رد)، بعد `POST …/refund`. فقط سرویس فعال،
    خریداری‌شده و بدون مصرف، در مهلت فروشگاه؛ مبلغ فوراً به کیف پول برمی‌گردد.
  هر ردّ سرور یک کد دارد (`title`) و اپ برای کدهای شناخته‌شده جمله‌ی خودش را نشان می‌دهد
  (`ownerFailure`)، چون `message_fa` سرور برای بعضی کدها همان جمله‌ی کلی است. بعد از هر تغییر
  حساب sync می‌شود (سرویس منتقل‌شده یا برگشت‌خورده از گوشی پاک می‌شود)، بعد از برگشت وجه موجودی هم.
- «حساب ← دستگاه‌های واردشده» (`ui.devices.DevicesActivity`، با تست): `GET /api/miniapp/devices`،
  همان «دستگاه‌های متصل» ربات (فقط ورودهای اپ). «خروج» برای دستگاه دیگر
  `POST /api/miniapp/devices/{id}/revoke` است و refresh بعدی آن دستگاه رد می‌شود. برای همین گوشی
  (`current`) همان خروج معمولی اپ اجرا می‌شود تا توکن push قبل از بسته شدن نشست فراموش شود.
- پرداخت با Telegram Stars فقط داخل تلگرام است.

## تبلت و Android TV

- `GeekBackdrop` پس‌زمینه را تمام‌صفحه می‌کشد ولی محتوای هر صفحه را حداکثر ۶۰۰dp پهن و وسط
  نگه می‌دارد (`ui.common.contentWidth`)، پس روی تبلت و تلویزیون کارت‌ها کش نمی‌آیند.
- روی TV (`DeviceKind.isTv`) تلگرام نیست: صفحه‌ی انتظار ورود با تلگرام QR لینک ربات را از
  اول نشان می‌دهد تا با گوشی اسکن شود؛ روی گوشی دکمه‌ی «ورود با گوشی (QR)» همان را باز
  می‌کند. sheet صفحه‌های ورود اسکرول می‌خورد تا روی صفحه‌ی کوتاه افقی دکمه‌ها گم نشوند.
  اسکرین‌شات: `preview-wait-qr`.
- ورودی leanback و بنر TV از قبل در manifest هستند.

## قفل برنامه (`com.geekvpn.lock`)

- «حساب ← قفل برنامه» با اثر انگشت، چهره یا قفل صفحه‌ی خود گوشی (`androidx.biometric`،
  `BIOMETRIC_WEAK | DEVICE_CREDENTIAL`). اگر گوشی قفل صفحه نداشته باشد روشن نمی‌شود.
- `AppLock.install` با `ActivityLifecycleCallbacks` صفحه‌های `com.geekvpn.*` پروسه‌ی اصلی را
  می‌پاید: اولین بار و بعد از بیش از یک دقیقه در پس‌زمینه `LockActivity` رویشان می‌آید
  (`LockClock`، با تست). رفتن به تلگرام برای تأیید ورود یا به درگاه بانک قفل نمی‌کند.
- VPN، کاشی و ویجت به قفل کاری ندارند؛ دکمه‌ی back روی قفل اپ را به پس‌زمینه می‌برد.

## زبان (`ui.account.AppLanguage`)

- «حساب ← زبان»: فارسی، English یا زبان گوشی، همان زبان‌هایی که اپ دارد (`localeFilters`). انتخاب
  از `AppLocaleManager.setApplicationLanguage` خود v2rayNG می‌گذرد که آن را در `PREF_LANGUAGE`
  ذخیره می‌کند و صفحه‌ها را دوباره می‌سازد. چیزی ذخیره نشده باشد فارسی است. زبان دیگری که v2rayNG
  ذخیره کرده باشد «زبان گوشی» نشان داده می‌شود.

## هشدار تمام شدن سرویس (`account.UsageAlerts`، `UsageNotifier`)

- وقتی ۸۰٪ حجم یک سرویس مصرف شده یا ۳ روز یا کمتر مانده، یک نوتیفیکیشن با دکمه‌ی
  «تمدید» می‌آید که تمدید همان سرویس را در فروشگاه باز می‌کند
  (`HomeActivity.EXTRA_RENEW`).
- بعد از هر sync حساب چک می‌شود، و هر ۱۲ ساعت هم یک worker در پروسه‌ی `:bg`
  همان داده‌ی ذخیره‌شده را چک می‌کند (API فقط مال پروسه‌ی اصلی است). هشدار زمان
  همیشه دقیق است؛ هشدار حجم به تازگی آخرین sync است.
- هر هشدار یک بار فرستاده می‌شود؛ کلیدش حجم یا تاریخ انقضا را دارد، پس بعد از
  تمدید دوباره فعال می‌شود.

## ورود و حساب (`com.geekvpn.auth`، `com.geekvpn.account`)

- ورودی لانچر `com.geekvpn.ui.login.LaunchActivity` است، نه `MainActivity`. اگر
  کاربر وارد شده باشد یا «شروع سریع» را زده باشد، مستقیم `HomeActivity` را باز
  می‌کند؛ وگرنه صفحه‌ی ورود (`Main.html`) را نشان می‌دهد.
- ورود با تلگرام: `POST /api/app/auth/link/start` یک لینک `t.me` می‌دهد، اپ تلگرام
  را با `tg://resolve` باز می‌کند و `link/poll` را long-poll می‌کند تا کاربر در ربات
  «تایید و اتصال» را بزند. «ساخت حساب» همین مسیر است، چون ربات حساب را با `/start`
  می‌سازد.
- «نام کاربری»: کاربر نام کاربری و رمز را در ربات می‌سازد (پروفایل ← «ورود به اپ با
  نام کاربری») و اپ `POST /api/app/auth/password` را صدا می‌زند. جواب همان شکل
  `link/poll` تأییدشده را دارد و بقیه‌ی مسیر (ذخیره‌ی توکن، sync) یکی است.
- توکن‌ها با کلید AES-GCM داخل Android Keystore رمز می‌شوند و در یک MMKV جدا زیر
  `files/geek_mmkv` می‌مانند. جدا بودن عمدی است: بکاپ v2rayNG
  (`MMKV.backupAllToDirectory`) هر چه در پوشه‌ی پیش‌فرض MMKV باشد را zip می‌کند.
- فقط پروسه‌ی اصلی اپ API را صدا می‌زند. refresh token با هر استفاده عوض می‌شود و
  بک‌اند استفاده‌ی دوباره را سرقت حساب می‌کند؛ دو پروسه با هم refresh کنند، کاربر
  بیرون می‌افتد.
- هر سرویس حساب یک subscription در v2rayNG می‌شود با GUID `geek-<subscriptionId>`
  (`SubscriptionPlan`). سرویس منقضی غیرفعال می‌شود، سرویس حذف‌شده پاک می‌شود و
  لینک‌هایی که کاربر دستی اضافه کرده دست نمی‌خورند. به‌روزرسانی خودکار خود v2rayNG
  سرورها را تازه نگه می‌دارد. اگر سرور refresh را رد کند (مثلاً دستگاه از ربات
  قطع شده)، سرویس‌های حساب از گوشی پاک می‌شوند و کاربر خارج می‌شود.
- دکمه‌ی refresh (کارت سرویس و صفحه‌ی «سرورها») فهرست سرویس‌ها را از API می‌خواند و بعد
  سرورهای **همه‌ی** سرویس‌های حساب را دوباره دانلود می‌کند (`AccountSync.sync(refetchAll)`)،
  نه فقط سرویس‌های تغییرکرده. اگر API خوانده نشود، سرورهای سرویس‌های موجود باز هم دانلود
  می‌شوند (`refetchLocal`) و پیام دلیل خطا را می‌گوید (`RefreshOutcome`، `ApiFailureKind`:
  در دسترس نبودن سرور، ورود نامعتبر، ۴۲۹، کد ۵xx، جواب غیر API). همان دلیل در log هست،
  پس «گزارش مشکل» آن را با خودش می‌برد.
- smoke test روی Emulator دکمه‌ی «ورود با تلگرام» را هم می‌زند. API از رانرهای
  GitHub (خارج از ایران) در دسترس نیست و 502 یا خطای شبکه برمی‌گرداند، پس این
  تست فقط ثابت می‌کند که مسیر خطا crash نمی‌کند. صفحه‌ی انتظار و «در حال دریافت
  سرویس‌ها» را `ScreenPreviewActivity` (فقط debug) با داده‌ی نمونه نشان می‌دهد و
  اسکرین‌شاتشان از همان‌جا می‌آید. تست اتصال واقعی به API باید از شبکه‌ی ایران
  باشد (رانر `iran` یا گوشی واقعی).

## صفحه‌های اصلی (`com.geekvpn.ui.home` و بقیه)

- `HomeActivity` چهار تب طراحی را دارد: خانه، سرویس‌ها، فروشگاه و حساب. صفحه‌ی «سرورها» و sheet «مسیر ترافیک» روی همین activity
  باز می‌شوند.
- «حساب ← تنظیمات پیشرفته» دیگر خود v2rayNG (`MainActivity`) را باز نمی‌کند:
  `com.geekvpn.ui.advanced.AdvancedActivity` همان تنظیمات `SettingsActivity` v2rayNG
  را با طراحی GeekVPN نشان می‌دهد. کلیدهای MMKV، پیش‌فرض‌ها، شرط‌های فعال بودن و
  وابستگی‌ها (`AdvancedSettings`) عین v2rayNG است. گزینه‌های مخصوص ظاهر خود v2rayNG
  (چیدمان لیست، تم و رنگ پویا) حذف شده‌اند. بعد از merge با upstream، اگر
  `SettingsActivity` گزینه‌ی جدیدی گرفت، باید به `AdvancedSettings.sections` هم اضافه
  شود. هر تغییر `SettingsChangeManager` را خبر می‌کند و `HomeActivity` در `onStart`
  اتصال در حال اجرا را دوباره می‌سازد.
- بقیه‌ی صفحه‌هایی که قبلاً از v2rayNG باز می‌شدند هم طراحی GeekVPN دارند و منطق
  خود v2rayNG را صدا می‌زنند: «تونل تفکیکی برنامه‌ها» (`ui.perapp.PerAppActivity` روی
  `PerAppProxyViewModel`)، افزودن و ویرایش لینک اشتراک (`ui.links.LinkEditActivity`
  با همان بررسی‌های `SubEditActivity`؛ لینک جدید بلافاصله سرورهایش را می‌گیرد) و
  «درباره» (`ui.about.AboutActivity`، با نسخه‌ی هسته و cfscan و attribution
  پروژه‌های متن‌باز). ردیف «پروفایل‌ها» حذف شد؛ لینک‌های دستی در تب «سرویس‌ها» هستند
  و هر کدام دکمه‌ی ویرایش دارد. هیچ مسیری از UI به صفحه‌های خود v2rayNG نمی‌رسد.
- مسیرهایی هم که از بیرون UI به v2rayNG می‌رسند بسته‌اند: `com.geekvpn.guard.V2rayScreens` (از
  `AngApplication.onCreate`) هر activity زیر `com.v2ray.ang.ui.` را قبل از اولین فریم می‌بندد و
  `LaunchActivity` را باز می‌کند؛ مثلاً زدن نوتیفیکیشن اتصال، نگه داشتن کاشی Quick Settings،
  لینک `v2rayng://` بعد از import، و صفحه‌ی تنظیم Tasker. فقط trampolineهای بی‌UI
  (`ScStart`، `ScStop`، `ScSwitch`، `UrlSchemeActivity`) اجرا می‌شوند. smoke test خود
  `MainActivity` را باز می‌کند و اگر صفحه‌ی v2rayNG دیده شود قرمز می‌شود.
- «برنامه‌های ایرانی مستقیم» در تونل تفکیکی، حالت bypass را روشن می‌کند و دقیقاً
  برنامه‌های ایرانی نصب‌شده را انتخاب می‌کند (`perapp.IranianApps`: پیشوند `ir.`،
  `com.tosan.`، `cab.snapp.` و یک فهرست کوتاه). این برنامه‌ها VPN را نمی‌بینند، پس
  برنامه‌های بانکی کار می‌کنند. تغییر از `toggle` خود v2rayNG می‌گذرد تا همان فهرست
  ذخیره‌شده و همان سیگنال restart بماند. قبل از جایگزینی انتخاب فعلی می‌پرسد.
- «پروفایل‌ها» در همان صفحه (`perapp.AppProfiles`، `AppProfileList`، با تست): حالت (bypass یا
  proxy) و فهرست فعلی با یک اسم ذخیره می‌شود (MMKV `GEEK_PERAPP`، حداکثر ۱۲) و با یک لمس برمی‌گردد،
  از همان `toggle`‌های v2rayNG. پروفایلی که دقیقاً با انتخاب فعلی یکی باشد سفید نشان داده می‌شود و
  دکمه‌ی حذف دارد. اسم تکراری (بدون توجه به حروف بزرگ و کوچک) پروفایل قبلی را جایگزین می‌کند.
- کاری که صفحه‌ی اصلی v2rayNG موقع باز شدن می‌کند، اینجا `HomeViewModel` انجام
  می‌دهد و هر اتصال منتظرش می‌ماند: کپی `geosite.dat` و `geoip.dat` (بدون آن‌ها Xray
  قانون‌های `geosite:ir` مسیر هوشمند را نمی‌سازد و بالا نمی‌آید) و زمان‌بندی
  به‌روزرسانی خودکار اشتراک‌ها.
- اتصال فقط از `LauncherManager` شروع و قطع می‌شود و وضعیت daemon از
  `MainRepository` خود v2rayNG می‌آید؛ سرویس VPN دست نخورده است.
  `ConnectionLogic` تصمیم می‌گیرد هر پیام daemon وضعیت را به کجا ببرد.
- «سرور: خودکار» یعنی اتصال هوشمند و failover (بخش پایین).
- کاشی دوم Quick Settings، «مسیر» (`quick.RouteTileService`، در پروسه‌ی اصلی): هر بار زدن مسیر را
  بین هوشمند و سراسری عوض می‌کند (از مستقیم به هوشمند؛ `RouteTile`، با تست) با همان
  `RouteMode.apply` صفحه‌ی مسیر. اگر وصل باشی هسته restart می‌شود؛ اگر نه فقط تنظیم عوض می‌شود.
  Home مسیر را در `onForeground` دوباره از `ConnectionPrefs` می‌خواند.
- صفحه‌ی «سرورها» می‌تواند به ترتیب اشتراک، «کمترین پینگ» (آخرین تست) یا «پایدارترین» مرتب
  شود؛ ستاره‌دارها همیشه بالا هستند.
- «پایدارترین» و خط زیر اسم هر سرور («میانه … · ٪ موفق در … تست») از `connection.ServerStats`
  می‌آیند (`ServerStatsLog`، با تست): نتیجه‌ی هر real-delay test (دکمه‌ی تست، اتصال هوشمند و
  failover پروسه‌ی VPN) با `ProfileKey` در MMKV `GEEK_STATS` ذخیره می‌شود، ۳۰ نمونه‌ی آخر در
  ۱۴ روز. ترتیب: سرورهایی که حداقل ۳ تست دارند، اول به درصد جواب و بعد به میانه؛ بقیه بعد.
  نتیجه‌ی ۰ (تست لغوشده) شمرده نمی‌شود.
- کارت هر سرویس یک دکمه‌ی «لینک و QR سرویس» دارد: QR لینک اشتراک برای راه‌اندازی روی
  دستگاه دیگر، با کپی و اشتراک‌گذاری و هشدار که لینک از حجم همان سرویس مصرف می‌کند.
- وقتی اتصالی که Home دیده قطع شود (حداقل یک دقیقه)، یک پیام کوتاه مدت و حجم آن را
  می‌گوید (حجم از `TrafficStats` همان UID از لحظه‌ی وصل شدن).
- ستاره‌ی کنار هر سرور در صفحه‌ی «سرورها» آن را به بالای فهرست می‌برد. علاقه‌مندی‌ها با
  `ProfileKey` (مثل override اسکنر) در `ConnectionPrefs.favorites` ذخیره می‌شوند، نه با
  GUID، تا بعد از refresh اشتراک بمانند.
- «اتصالات» (فقط وقتی وصل است، جای پینگ): هسته با `scripts/xray-patches/connection-count.patch`
  هر اتصال خروجی در حال اجرا را می‌شمارد و `Libv2ray.activeConnections()` آن را می‌دهد.
  `FailoverMonitor` در پروسه‌ی VPN هر ۲ ثانیه (با صفحه‌ی روشن) عدد را در
  `ConnectionPrefs.activeConnections` می‌نویسد و Home همراه سرعت آن را می‌خواند.
  اتصال‌های داخل یک جلسه‌ی mux یکی شمرده می‌شوند.
- سرعت دانلود و آپلود از `TrafficStats` برای UID خود اپ خوانده می‌شود: سوکت‌های
  هسته مال همین UID است و daemon راهی برای فرستادن آمار به UI ندارد.
- IP خروجی از `check-host.net/ip` می‌آید؛ وقتی وصل است از proxy محلی هسته، وقتی
  قطع است مستقیم (خود اپ از VPN مستثناست). کشور از صفحه‌ی `ip-info` همان سایت
  خوانده می‌شود و اگر پیدا نشد فقط IP نشان داده می‌شود.
- «مسیر»: هوشمند = preset `WHITE_IRAN` خود v2rayNG، سراسری = `GLOBAL`، مستقیم =
  یک ruleset که همه چیز را direct می‌فرستد. قانون‌های قفل‌شده‌ی کاربر می‌مانند.
- «حساب ← سایت‌های استثنا» (`routing.SiteRules`، با تست؛ `ui.sites.SitesActivity`): دو فهرست
  دامنه، «همیشه مستقیم» و «همیشه از VPN». هر فهرست یک ruleset قفل‌شده‌ی v2rayNG با id ثابت
  (`geekvpn-sites-direct`، `geekvpn-sites-proxy`) اول فهرست قانون‌هاست، پس بر قانون‌های مسیر
  می‌چربد و با عوض کردن مسیر می‌ماند (v2rayNG ruleset قفل‌شده را نگه می‌دارد). ورودی به دامنه‌ی
  ASCII ساده تبدیل می‌شود (scheme، مسیر، پورت و `www.` حذف، IDN به punycode) و `domain:` همه‌ی
  زیردامنه‌ها را می‌گیرد. هر دامنه فقط در یک فهرست است. هر تغییر `makeRestartService` می‌زند تا
  Home در `onStart` اتصال را دوباره بسازد. اسکرین‌شات: `preview-sites`.
- راهنمای اولین اجرا (`ui.onboarding.OnboardingActivity`): سه صفحه‌ی کوتاه درباره‌ی «سرور: خودکار»،
  مسیر هوشمند و سایت‌های استثنا، و عیب‌یاب و اسکنر. `HomeActivity.onCreate` آن را فقط یک بار باز
  می‌کند (`ConnectionPrefs.onboardingSeen`، با باز شدن ثبت می‌شود). گوشی‌ای که قبلاً Home را باز
  کرده (مسیر دارد) جدید حساب نمی‌شود و شروع از کاشی یا ویجت (`EXTRA_CONNECT`) هم آن را نشان
  نمی‌دهد. smoke test بعد از «شروع سریع» آن را می‌بیند (`onboarding.png`)، back می‌زند و بعد Home
  را چک می‌کند. اسکرین‌شات: `preview-onboarding`.
- `GEEK_BOT_USERNAME` (property یا repository variable در CI، بدون @) لینک
  پشتیبانی را به ربات وصل می‌کند؛ خالی باشد این ردیف پنهان است.
- `ScreenPreviewActivity` (فقط debug) همه‌ی تب‌ها را با داده‌ی نمونه نشان می‌دهد
  (`--es screen home-on` و …) تا smoke test از آن‌ها اسکرین‌شات بگیرد.

## فروشگاه و کیف پول (`com.geekvpn.shop`، `com.geekvpn.ui.shop`)

- همه‌چیز از API مینی‌اپ می‌آید (`/api/miniapp/*`، با توکن اپ): `storefront`،
  `quote`، `coupon/preview`، `payment-methods`، `checkout/wallet|card|gateway`،
  `wallet/topup`، `wallet/transactions`، `payments/pending`. قیمت نهایی را فقط
  `quote` می‌گوید؛ اپ حساب نمی‌کند.
- سوییچ بالای کارت نوع سرویس است (مستقیم / تونل / ویژه). برای هر نوع، محصول
  featured آن نوع نشان داده می‌شود و «مدت» و «حجم» از پلن‌های همان محصول
  ساخته می‌شوند (`ShopCatalog`). حجم دلخواه نداریم، چون فروشگاه محصول ثابت دارد.
- «پرداخت» یک sheet روش پرداخت باز می‌کند: کیف پول، کارت به کارت و هر درگاهی
  که سرور برگرداند. کیف پول مستقیم سرویس را می‌سازد و تب «سرویس‌ها» باز می‌شود.
  «تمدید» روی کارت سرویس، خرید بعدی را `renewsSubscriptionId` همان سرویس می‌کند.
- کارت به کارت: کارت مقصد و مبلغ دقیق (با رقم‌های شناسایی) نشان داده می‌شود.
  «واریز کردم» photo picker سیستم را باز می‌کند (بدون مجوز). عکس تا ۱۶۰۰ پیکسل
  کوچک و JPEG می‌شود و به `payments/{id}/receipt-photo` می‌رود. بک‌اند آن را در چت
  ربات می‌فرستد تا ادمین مثل رسید ربات بررسی‌اش کند.
- درگاه آنلاین در Custom Tab باز می‌شود. صفحه‌ی برگشت بک‌اند، برای پرداختی که از
  اپ شروع شده، `geekvpn://payment/result?result=…` را باز می‌کند.
  `PaymentReturnActivity` (exported، بدون UI) فقط یک کلمه‌ی شناخته‌شده را به
  `HomeActivity` می‌دهد. برگشت با دکمه‌ی back هم همان refresh را اجرا می‌کند.
  نتیجه‌ی واقعی را همیشه سرور می‌گوید.
- «تمدید خودکار از کیف پول» روی کارت هر سرویس (`account.AutoRenewViewModel`، با تست):
  `GET/PUT /api/miniapp/subscriptions/{id}/auto-renew`. worker بک‌اند هر ۱۵ دقیقه
  سرویس‌هایی را که کمتر از یک روز یا کمتر از ۳٪ حجم (حداقل ۱۰۰ مگ) مانده با همان
  checkout کیف پول و `renews_subscription_id` تمدید می‌کند. تلاش ناموفق (موجودی کم،
  پلن حذف‌شده) تا ۱۲ ساعت تکرار نمی‌شود و دلیلش زیر کلید نشان داده می‌شود. فقط
  سرویس‌های خود پلتفرم (نه نماینده‌ها) و فقط سرویسی که پلن دارد.
- تست رایگان (`/api/miniapp/trial`) فقط برای کاربر واردشده است و یک بار برای هر
  حساب داده می‌شود: ۵۰ مگابایت و ۲ روز، یک سرویس تونل و یک سرویس مستقیم.
- مهمان در فروشگاه فقط دکمه‌ی ورود را می‌بیند.
- بنر پیشنهاد (`promo.Promos`، `ui.promo.PromoBanner`): ادمین در تنظیمات پنل
  `app.promo_title_fa`، `app.promo_body_fa`، `app.promo_coupon` و `app.promo_until`
  را پر می‌کند؛ اپ از `GET /api/app/promo` (عمومی) حداکثر هر ۳۰ دقیقه می‌خواند و بالای
  خانه و فروشگاه نشانش می‌دهد. زدنش فروشگاه را باز می‌کند و کد روی هر پلنی که نشان
  داده شود اعمال می‌شود (قیمت را همچنان `quote` می‌گوید). بستنش همان پیشنهاد را پنهان
  می‌کند؛ عنوان، کد یا تاریخ عوض شود، پیشنهاد جدید حساب می‌شود.

## اسکنر IP تمیز کلادفلر (`cfscan/`، `com.geekvpn.scanner`)

- موتور در Go است (`cfscan/`) و منطقش از cf-scanner (MIT) آمده است: ping،
  TCP، uTLS با fingerprint کروم، درخواست `GET /cdn-cgi/trace` با SNI و Host
  دامنه‌ی خود کانفیگ (جواب باید ۲۰۰ و `Server: cloudflare` باشد، `colo` از همین
  جواب خوانده می‌شود)، jitter و تست دانلود اختیاری. API برای gomobile ساخته شده
  است: `NewScanner()`، `Start(configJSON, ranges, Listener)`، `Stop()`.
- هر اسکن حداکثر ۳۰۰ IP را امتحان می‌کند که به‌صورت تصادفی و به نسبت اندازه‌ی
  رنج‌ها از `assets/cfscan/ipv4.txt` انتخاب می‌شوند. با پیدا شدن ۵ IP سالم تمام
  می‌شود. IPهایی که اسکن قبلی پیدا کرده اول دوباره تست می‌شوند.
- IPv6: اگر گوشی روی یک interface غیر از تونل آدرس IPv6 سراسری (`2000::/3`) داشته باشد
  (`NetworkIdentity.hasGlobalIpv6`)، `assets/cfscan/ipv6.txt` هم فرستاده می‌شود و حداکثر ۳۰٪
  IPها (`ipv6Share`، سقف ۵۰٪) از رنج‌های IPv6 کلادفلر با بیت‌های host تصادفی انتخاب و با IPv4
  یکی‌درمیان تست می‌شوند. ping فقط برای IPv4 است. بدون IPv6 هیچ آدرس IPv6 ای، حتی از اسکن
  قبلی، امتحان نمی‌شود.
- اگر ping روی دستگاه اجرا نشود، یا بعد از ۳۰ بار هیچ جوابی نیاید، ping برای بقیه‌ی
  اسکن کنار گذاشته می‌شود و فقط TCP و TLS می‌ماند.
- `protect()` لازم نیست: `CoreVpnService` همیشه پکیج خود اپ را از VPN بیرون
  می‌گذارد، پس سوکت‌های اسکنر مستقیم روی شبکه‌ی گوشی می‌روند، چه VPN وصل باشد
  چه نباشد.
- اسکن در یک foreground service کوتاه (`ScanService`، نوع `dataSync`) در پروسه‌ی
  اصلی اجرا می‌شود و از نوتیفیکیشن قابل توقف است. WorkManager خود v2rayNG در
  پروسه‌ی `:bg` است و پیشرفت اسکن را به صفحه نمی‌رساند.
- اسکنر فقط برای سرویس `direct` حساب یا لینک دستی است. tier هر سرویس از جواب
  API می‌آید و `AccountSync` فهرست GUID سرویس‌های `direct` را در `GEEK_SCAN` می‌نویسد
  (`ScanStore.directServices`)، چون پروسه‌ی VPN هم آن را می‌خواند. تصمیم بر اساس
  subscription خود کانفیگ است، نه سرویسی که الان انتخاب شده. `IpOverrides.apply`،
  اسکن دستی، اتصال هوشمند و failover همه همین را چک می‌کنند؛ پس override قدیمی روی
  سرویس تونل هم دیگر اعمال نمی‌شود. کارت و گزینه‌ی اسکنر هم فقط وقتی نشان داده
  می‌شود که کانفیگ پشت CDN باشد (`CdnTarget`): transport یکی از ws،
  grpc، xhttp یا httpupgrade، امنیت TLS، و SNI و Host یک دامنه.
- شکل کانفیگ کافی نیست: قبل از هر اسکن و هر override، دامنه‌های SNI و Host resolve
  می‌شوند و باید در رنج‌های کلادفلر (`ipv4.txt`) باشند (`CloudflareCheck`). جواب
  `/cdn-cgi/trace` روی هر IP کلادفلر برای هر دامنه‌ای می‌آید، پس خود اسکن نمی‌تواند
  تشخیص بدهد. نتیجه در `GEEK_SCAN` ذخیره می‌شود و `IpOverrides.apply` فقط برای دامنه‌ی
  تأییدشده override را اعمال می‌کند. اگر DNS جواب خصوصی بدهد (دامنه‌ی فیلترشده)،
  حکمی ثبت نمی‌شود. اسکنی که خود کاربر زده و IP پیدا کرده، دامنه را تأییدشده حساب می‌کند.
  اتصال هوشمند فقط برای دامنه‌ی تأییدشده خودکار اسکن می‌کند.
- بهترین IP خودکار اعمال می‌شود، ولی نه با عوض کردن کانفیگ: یک override برای هر
  کانفیگ و هر شبکه در MMKV (`GEEK_SCAN`) ذخیره می‌شود. کلید کانفیگ از subscription،
  نام، آدرس و پورت اصلی ساخته می‌شود تا بعد از refresh اشتراک هم بماند. در
  `CoreConfigContextBuilder` آدرس با IP عوض می‌شود و SNI و Host دامنه می‌مانند. این
  برای اتصال و real-delay test یکسان است. «بازگشت به IP اصلی» override را پاک
  می‌کند. اگر وصل باشی، اتصال دوباره ساخته می‌شود.
- شبکه: موبایل با MCC+MNC (بدون مجوز). Wi-Fi با DNS و domain که DHCP داده است،
  چون SSID مجوز location می‌خواهد. نتیجه‌ها بعد از ۲۴ ساعت کهنه حساب می‌شوند.
- `CFSCAN_LIVE=1 go test ./...` (در CI روشن است) یک اسکن واقعی روی edge
  کلادفلر از رانر انجام می‌دهد.

## رانرها

- همه‌ی بیلدها و Emulatorها روی رانرهای GitHub (`ubuntu-latest`) اجرا می‌شوند.
- رانر self-hosted با برچسب `iran` روی یک سرور داخل ایران است و فقط برای تست‌هایی
  است که باید از شبکه‌ی ایران انجام شوند: اسکن IP تمیز، اتصال واقعی و دسترسی به API.
  روی آن Android SDK و KVM نیست.
- **هیچ workflow ای که روی `[self-hosted, iran]` اجرا می‌شود نباید trigger
  `pull_request` یا `pull_request_target` داشته باشد.** فقط `push` به branchهای
  خود ریپو، `workflow_dispatch` یا `schedule` مجاز است. دلیلش این است که کد یک PR
  از فورک یا Dependabot نباید روی آن سرور اجرا شود.

## برند

طراحی «Dark Swiss» است. `design/` مرجع آن است: `screens/` سورس HTML دقیق صفحه‌های موبایل،
Foundations و لوگو؛ `img/` اسکرین‌شات‌هایشان؛ `assets/logo.svg` نشان (دو عدسی و یک پل،
۲۴۰×۱۲۰)؛ `canvas.json` فهرست همه‌ی artboardها، با صفحه‌های نسخه‌ی دسکتاپ. طراحی قبلی
(«Sky Lens») در `design/legacy/` است و فقط آیکن‌هایی که طراحی جدید ندارد از آنجا می‌آیند
(`branding/gen_icons_kt.py` اول `screens/` و بعد `legacy/` را می‌گردد).

آیکن لانچر، پس‌زمینه‌ی adaptive، بنر TV و آیکن‌های نوتیفیکیشن را این دستور می‌سازد:

```bash
pip install cairosvg pillow
python3 branding/gen_icons.py
```

- رنگ‌ها یک پالت تیره دارند (`theme/GeekColors.kt`): زمینه‌ی تقریباً مشکی، سفید توپر برای
  اکشن و حالت انتخاب‌شده با متن سرمه‌ای، شیشه‌ی مات آبی برای کنترل‌های اصلی، خط‌های ۲۲٪ سفید
  و آبی `#4D8DFF` برای کلمه‌ی تأکیدی. طراحی نسخه‌ی روشن ندارد، پس `GeekTheme` تنظیم
  روشن/تیره‌ی v2rayNG را نمی‌خواند و انتخاب ظاهر از حساب حذف شده است.
- هر صفحه نور خودش را دارد (`GeekBackdrop(layout = …)`): `Moon` (خانه‌ی قطع، فروشگاه)،
  `Ribbon` (خانه‌ی وصل)، `Horizon` (سرورها، اسکنر، وضعیت سرورها)، `Blob` (سرویس‌ها)، `Bars`
  (حساب و صفحه‌های آن)، `Column` (ورود). blurهای طراحی با gradient و خط‌های روی هم کشیده
  می‌شوند و به RenderEffect نیاز ندارند؛ عوض شدن نور crossfade می‌شود.
- اجزای مشترک: `Eyebrow` (ریزمتن لاتین بالای تیترها، از string resource، برای TalkBack
  خوانده نمی‌شود)، `Hairline`، `IndexRow` (ردیف با کد دوحرفی لاتین)، `GeekSegmented`،
  `ChoicePill`، دکمه‌ی اصلی سفید و دکمه‌های شیشه‌ای همه pill.

انیمیشن‌ها در `ui/components/Motion.kt` هستند: جابه‌جایی تب‌ها و صفحه‌ها در جهت
خواندن (در فارسی صفحه‌ی بعدی از چپ می‌آید)، pill سفید نوار پایین با فنر، sheetها از پایین،
و کارت‌هایی که با حالت اتصال می‌آیند و می‌روند. با وصل شدن، دایره‌ی داخل دکمه‌ی اتصال سفید
می‌شود و ستونی از نور آبی زیرش بالا می‌آید، بعد یک موج کم‌رنگ بیرون می‌رود. نوار پایین مثل
طراحی فقط اسم تب انتخاب‌شده را نشان می‌دهد؛ بقیه آیکن هستند و TalkBack اسمشان را می‌خواند.
همه با تنظیم «حذف انیمیشن‌ها»ی سیستم خاموش می‌شوند.

### فونت

- متن فارسی Yekan Bakh (نسخه‌ی FaNum) است: `res/font/yekan_bakh_{light,regular,medium,bold,extrabold,black}.ttf`،
  ساخته‌شده از woffهای اصلی با fontTools (`flavor=None`). عددهای داخل متن فارسی همیشه رقم فارسی‌اند.
- عددها و ریزمتن لاتین Space Grotesk هستند (OFL). Vazirmatn هنوز در `res/font` هست ولی در UI
  GeekVPN استفاده نمی‌شود.

## اتصال هوشمند و failover (`com.geekvpn.smartconnect`)

- کل منطق در `SmartConnectUseCase` است و از UI و سرویس VPN جداست. هر چیزی که
  لازم دارد از `SmartConnectPorts` می‌گیرد، پس با unit test پوشش داده می‌شود.
- دکمه‌ی اتصال با «سرور: خودکار» این کارها را انجام می‌دهد:
  1. برای کانفیگ‌هایی که اسکنر رویشان کار می‌کند، IPهای تمیز تازه‌ی همین شبکه را
     برمی‌دارد. اگر IP تازه‌ای نباشد، یک اسکن کوتاه ۲۰ ثانیه‌ای اجرا می‌کند
     (`ScanController.quickScan`، همان `ScanService`).
  2. real-delay test خود v2rayNG را اجرا می‌کند (`CoreTestService`، همروندی از
     `PREF_REAL_PING_CONCURRENCY`). دور اول همه‌ی کانفیگ‌ها با آدرس خودشان تست
     می‌شوند، بعد برای هر IP تمیز یک دور، حداکثر ۳ IP. override برای هر کانفیگ است،
     پس هر دور فقط با یک IP تست می‌شود. IP تمیز فقط جایی می‌ماند که از آدرس خود
     کانفیگ بهتر جواب داده باشد.
  3. با بهترین گزینه وصل می‌شود. اگر هسته بالا نیاید یا تست تأخیر خود v2rayNG
     روی اتصال زنده (`MSG_MEASURE_DELAY`) جواب ندهد، گزینه‌ی بعدی را امتحان
     می‌کند. حداکثر ۳ تلاش انجام می‌شود و بعد پیام فارسی نشان داده می‌شود.
- حالت ضد فیلتر خودکار: اگر هیچ تلاشی وصل نشود، Fragment خود v2rayNG
  (`PREF_FRAGMENT_ENABLED`) خاموش باشد و حداقل یک کانفیگ TLS یا REALITY باشد (فقط همین‌ها
  fragment می‌شوند)، `SmartConnectUseCase` آن را روشن می‌کند و تست و تلاش‌ها را یک بار دیگر
  انجام می‌دهد. Home در این دور «تلاش دوباره با حالت ضد فیلتر» می‌نویسد. اگر وصل شد Fragment
  روشن می‌ماند و یک پیام می‌گوید از «تنظیمات پیشرفته» خاموش می‌شود؛ اگر نشد دوباره خاموش
  می‌شود. تنظیم مستقیم در MMKV نوشته می‌شود، نه از `SettingsChangeManager`، تا اتصال در حال
  ساخت restart نشود. failover پروسه‌ی VPN به این تنظیم دست نمی‌زند.
- اگر سرویس انتخاب‌شده `direct` باشد و هیچ تلاشی وصل نشود، و حساب یک سرویس فعال
  تونل یا ویژه داشته باشد، Home بعد از قطع شدن تلاش قبلی همان سرویس را انتخاب و یک بار
  دیگر اتصال هوشمند را اجرا می‌کند (`ConnectionLogic.tunnelFallback`، با تست) و پیامش را
  نشان می‌دهد. سرویس انتخاب‌شده بعد از آن همان تونل می‌ماند.
- هر مرحله روی Home نوشته می‌شود و با زدن دوباره‌ی دکمه لغو می‌شود. لغو، اسکن و
  تست را متوقف می‌کند و اگر اتصالی شروع شده بود آن را قطع می‌کند.
- با «سرور: خودکار» خاموش، همان سرور انتخاب‌شده بدون تست وصل می‌شود.
- کاشی Quick Settings، ویجت و میانبرهای لانچر در پروسه‌ی VPN هستند و اتصال هوشمند
  آنجا اجرا نمی‌شود. پس با «سرور: خودکار» روشن، شروع اتصال از این‌ها `HomeActivity` را با
  `EXTRA_CONNECT` باز می‌کند (`com.geekvpn.quick.QuickConnect`). Home منتظر می‌ماند تا
  سرورها خوانده شوند و بعد همان مسیر دکمه‌ی اتصال را اجرا می‌کند (مجوز VPN را هم می‌پرسد).
  قطع کردن همان مسیر مستقیم خود v2rayNG است.
- failover در پروسه‌ی VPN (`:daemon`) اجرا می‌شود، چون پروسه‌ی اپ ممکن است وقتی
  VPN وصل است بسته شده باشد. عمرش دقیقاً با هسته یکی است. هر ۳۰ ثانیه (با صفحه‌ی
  خاموش هر ۲ دقیقه) تأخیر اتصال زنده را از خود هسته می‌پرسد. `FailoverPolicy`
  تصمیم می‌گیرد: دو بار پشت سر هم بد، یعنی failover. «بد» یعنی خطا، یا کندتر از
  آستانه. بعد از هر failover یک cooldown می‌آید که از ۲ دقیقه شروع می‌شود و تا
  ۳۰ دقیقه دو برابر می‌شود.
- موقع failover، سرورهای همان سرویس با `RealPingWorkerService` در همان پروسه
  تست می‌شوند و IPهای تمیز تازه هم امتحان می‌شوند، ولی اسکن جدید انجام نمی‌شود.
  بعد هسته با `reloadCore` روی سرور جدید دوباره ساخته می‌شود؛ تونل پایین نمی‌آید.
  اگر هیچ سروری جواب ندهد، مشکل از شبکه‌ی گوشی حساب می‌شود و سرور عوض نمی‌شود.
- آستانه در صفحه‌ی «سرورها» زیر «سرور: خودکار» تنظیم می‌شود: هرگز، فقط قطعی، ۱،
  ۲ (پیش‌فرض) یا ۳ ثانیه. در `ConnectionPrefs` ذخیره می‌شود؛ MMKV آن
  multi-process است و پروسه‌ی VPN هم آن را می‌خواند.
