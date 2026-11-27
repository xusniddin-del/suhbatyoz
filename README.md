# SuhbatYoz — qo'ng'iroqlarni avtomatik yozib olish (Android)

Qo'ng'iroq boshlanishi bilan suhbatni o'zi yozadi (kiruvchi ham, chiquvchi ham).
Yozish davomida telefon tepasida **ovozsiz va tebranishsiz** "🔴 Suhbat yozib olinmoqda"
bildirishnomasi turadi (raqam va taymer bilan). Qo'ng'iroq tugashi bilan bildirishnoma yo'qoladi.

## APK olish (Android Studio shart emas)
1. GitHub'da yangi repo oching (masalan `suhbatyoz`).
2. Shu papkadagi barcha fayllarni repo'ga yuklang (`.github` papkasi bilan birga!).
3. **Actions** bo'limida "APK yig'ish" 3–5 daqiqada tugaydi.
4. **Releases** bo'limida `SuhbatYoz.apk` paydo bo'ladi — telefondan to'g'ridan-to'g'ri yuklab oling.

## Telefonda sozlash (bir marta)
1. APK'ni o'rnating ("Noma'lum manbalar"ga ruxsat bering).
2. Ilovani oching → **Ruxsat berish**.
3. **Xizmatni yoqish** → Maxsus imkoniyatlar → SuhbatYoz → Yoqish.
   - Android 13+ da "Cheklangan sozlama" chiqsa: Ilova haqida → ⋮ → **Cheklangan sozlamalarga ruxsat berish**, keyin qayta yoqing.
4. **Batareya cheklovini o'chirish** (Xiaomi/Redmi'da qo'shimcha: Avtoishga tushirish → SuhbatYoz → yoqish).

## Imkoniyatlar
- Avtomatik yozish (yoqish/o'chirish tugmasi bor)
- Ovozsiz holat bildirishnomasi + Android'ning yashil mikrofon belgisi
- Ro'yxat: raqam, sana, kiruvchi/chiquvchi, davomiylik, jami statistika
- Eshitish, Telegram'ga yuborish, o'chirish
- Format: `.m4a` (AAC 64 kbps — 1 daqiqa ≈ 0,5 MB)

## Muhim
- Android 10+ oddiy ilovalarga qo'ng'iroq liniyasini to'g'ridan-to'g'ri yozishni yopgan.
  Ilova mikrofon orqali yozadi: o'z ovozingiz har doim aniq, suhbatdosh ovozi telefon modeliga bog'liq
  (ko'p Samsung/Xiaomi/Tecno'larda yaxshi eshitiladi, ayrimlarida past). Ishonchsiz bo'lsa — dinamikni yoqing.
- Bildirishnoma faqat ilova o'rnatilgan telefonda chiqadi.
- Ba'zi davlatlarda suhbatni yozib olish uchun suhbatdoshni ogohlantirish talab qilinadi.
