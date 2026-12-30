<div align="center">

# دفتر حساب کافه · CafeLedger

**دفتر نسیهٔ فارسی برای کافه‌های کوچک**

ثبت سفارش، پرداخت و تسویه روی یک گوشی اندرویدی، بدون اینترنت و ساخت حساب کاربری

[**دانلود مستقیم نسخهٔ ۱.۳.۱ برای اندروید**](https://github.com/Ali-Nikdel/CafeLedger/releases/download/v1.3.1/CafeLedger-1.3.1.apk) · [همهٔ نسخه‌ها](https://github.com/Ali-Nikdel/CafeLedger/releases)

</div>

<table dir="rtl">
<tr><th>حساب مشتری‌ها</th><th>ریز حساب</th><th>ثبت پرداخت</th><th>بستانکاری</th></tr>
<tr>
<td><img src="docs/screenshots/home.png" alt="جمع طلب‌ها و بستانکاری مشتریان" width="220"></td>
<td><img src="docs/screenshots/account.png" alt="سفارش‌های سارا با مانده ۳۰۰ هزار تومان" width="220"></td>
<td><img src="docs/screenshots/payment.png" alt="پرداخت ۳۵۰ هزار تومان و پیش‌نمایش مانده" width="220"></td>
<td><img src="docs/screenshots/credit.png" alt="۵۰ هزار تومان اعتبار برای سفارش بعدی" width="220"></td>
</tr>
</table>

<div dir="rtl">

در این نمونه سارا ۳۰۰ هزار تومان بدهکار است. با پرداخت ۳۵۰ هزار تومان، ۵۰ هزار تومان اعتبار برایش می‌ماند. سفارش بعدی از این اعتبار کم می‌شود. نام‌ها و مبالغ تصاویر ساختگی‌اند.

## شروع کار

۱. از «افزودن مشتری» یک حساب با نام مشتری بسازید.

۲. برای ثبت سفارش «افزایش بدهی» را بزنید و مبلغ را به تومان وارد کنید. توضیح اختیاری است.

۳. برای دریافت پول «کاهش بدهی» یا «تسویه کامل» را انتخاب کنید. اگر مشتری پیش‌پرداخت دارد، از «ثبت بستانکاری» استفاده کنید.

۴. برای اصلاح مبلغ یا حذف یک ثبت، تراکنش را در ریز حساب لمس کنید. حذف مشتری، تمام تاریخچهٔ او را هم پاک می‌کند.

## امکانات

- جست‌وجو و فیلتر حساب‌های بدهکار، بستانکار و تسویه‌شده
- مرتب‌سازی بر اساس نام، مبلغ و زمان آخرین تراکنش
- تاریخ شمسی، ارقام فارسی و نمایش مانده پیش از ثبت
- نمایش جداگانهٔ کل طلب کافه و اعتبار مشتریان
- قفل اختیاری با رمز عددی ۶ تا ۱۲ رقمی و بیومتریک در دستگاه‌های سازگار از اندروید ۹
- ذخیره و بازیابی فایل JSON و امکان ارسال آن به تلگرام با انتخاب کاربر

## نصب و نگهداری اطلاعات

حداقل نسخهٔ اندروید ۸ است. نصب و به‌روزرسانی روی شبیه‌ساز اندروید ۱۰ آزمایش شده است. اگر نسخهٔ قبلی «دفتر کافه» را دارید، ابتدا بکاپ بگیرید و فایل نصب جدید را بدون حذف نسخهٔ قدیمی باز کنید.

اطلاعات روی گوشی می‌ماند. از منوی بالای صفحه، «ذخیره نسخه پشتیبان» را انتخاب کنید و فایل را در جای امنی نگه دارید. **بازیابی فایل، همهٔ حساب‌های فعلی را جایگزین می‌کند.**

رمز برنامه قابل بازیابی نیست. قفل ورود فایل پشتیبان را رمزگذاری نمی‌کند. این فایل شامل نام مشتری‌ها و ریز حساب آن‌هاست. فایل واقعی را در مخزن یا گزارش خطا منتشر نکنید.

</div>

## Build on Windows

CafeLedger is a single-user Persian café ledger. The Android shell uses Java and a local WebView. The APK requests no internet permission.

Use PowerShell 7, JDK 17, Android SDK Platform 36 and Build Tools 36.0.0. Set JAVA_HOME to the JDK directory and ANDROID_HOME to the Android SDK directory.

~~~powershell
./build.ps1
~~~

The script builds and verifies CafeLedger-1.3.1.apk. A fresh checkout creates a local signing key in signing/. Keep that directory private and backed up. Local builds use a different key from the published APK and cannot update it in place.

The Android package ID remains ir.saleh.cafebook for compatibility with earlier releases. The bundled Vazirmatn font is distributed under the [SIL Open Font License](assets/OFL.txt).
