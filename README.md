# SuhbatYoz — qo'ng'iroqlarni avtomatik yozib olish (Android)

Qo'ng'iroq boshlanishi bilan suhbatni o'zi yozadi (kiruvchi ham, chiquvchi ham).
Yozish davomida telefon tepasida **ovozsiz va tebranishsiz** "🔴 Suhbat yozib olinmoqda"
bildirishnomasi turadi (raqam va taymer bilan). Qo'ng'iroq tugashi bilan bildirishnoma yo'qoladi.

## v2.0 — nima o'zgardi
Ilova endi **Accessibility (Maxsus imkoniyatlar)** xizmatini ishlatmaydi. O'rniga standart
`PHONE_STATE` qabul qiluvchi + faqat qo'ng'iroq davomida ishlaydigan foreground xizmat ishlatiladi.
Shu tufayli Google Play Protect ilovani "yuqori xavf" deb qattiq bloklamaydi.

## APK olish (Android Studio shart emas)
1. GitHub repo: `xusniddin-del/suhbatyoz`.
2. **Actions** → "APK yig'ish" 3–5 daqiqada tugaydi.
3. **Releases** bo'limida `SuhbatYoz.apk` paydo bo'ladi — telefondan to'g'ridan-to'g'ri yuklab oling.

## Telefonda sozlash (bir marta)
1. APK'ni o'rnating ("Noma'lum manbalar"ga ruxsat bering).
2. Ilovani oching → **Ruxsat berish**.
3. **Batareya cheklovini o'chirish** (Xiaomi/Redmi'da qo'shimcha: Avtoishga tushirish → SuhbatYoz → yoqing).
4. **Avto-yozish** tugmasi yoqilganiga ishonch hosil qiling. Tamom — qo'ng'iroqlar o'zi yoziladi.

## Imkoniyatlar
- Avtomatik yozish (yoqish/o'chirish tugmasi bor)
- Ovozsiz holat bildirishnomasi + Android'ning yashil mikrofon belgisi
- Ro'yxat: raqam, sana, kiruvchi/chiquvchi, davomiylik, jami statistika
- Eshitish, Telegram'ga yuborish, o'chirish
- Format: `.m4a` (AAC 64 kbps — 1 daqiqa ≈ 0,5 MB)

## Muhim
- Android 10+ oddiy ilovalarga qo'ng'iroq liniyasini to'g'ridan-to'g'ri yozishni yopgan.
  Ilova mikrofon orqali yozadi: o'z ovozingiz har doim aniq, suhbatdosh ovozi telefon modeliga bog'liq.
  Ishonchsiz bo'lsa — dinamikni yoqing.
- Qo'ng'iroq holatini ushlash uchun ilova kamida bir marta ochilgan bo'lishi kerak.
- Bildirishnoma faqat ilova o'rnatilgan telefonda chiqadi.
- Ba'zi davlatlarda suhbatni yozib olish uchun suhbatdoshni ogohlantirish talab qilinadi.
