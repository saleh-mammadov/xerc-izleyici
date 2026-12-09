# Bank bildirişlərinin real nümunələri

Mənbə: Saleh-in telefonu (SM-S938B), `adb shell dumpsys notification --noredact`, 2026-12-09. Balans rəqəmləri burada `X` ilə əvəz edilib, format dəyişməyib.

## Öz kartlar arası köçürmə, 2026-12-09 16:23 (1 AZN, Birbank ••5503 → Leobank ••5504, Google Pay ilə)

Birbank (`az.kapitalbank.mbanking`, kanal `birbank_jingle`, 16:23:57):
```
title: Köçürmə
text:
Kart: 411111******5503
Məbləğ: 1.0 AZN
Köçürməni alan Leobank・5504
Balans: X AZN
```

Leobank (`com.ftfarm.leo`, kanal `other_channel`, 16:23:46, gələn pul):
```
title: ‎🤑 1 ₼
text:
‎Google Pay 
Balans X ₼
```

Qeydlər:
- Google Wallet bu köçürmə üçün bildiriş göndərmədi.
- Leobank mətnlərinin əvvəlində görünməz LRM simvolu (U+200E) var, parser onu silməlidir.
- Birbank məbləği nöqtə ilə yazır (`1.0`), Leobank `₼` işarəsi ilə.
- Alış (mağaza) nümunəsi hələ yoxdur: hər iki bankdan lazımdır.

## Saleh-in kartları (Wallet-dən)
Birbank Cashback ••5501, ••5502, ••5503; Leobank Visa ••5504. Telefonda m10 da var.

## Öz kartlar arası köçürmə, 2026-12-09 22:07 (79,60 AZN, Birbank ••5503 → Leobank ••5504) — v0.3.0 sınağı

Ardıcıllıq: Leobank 22:07:02 → Birbank reklam 22:07:03 → Birbank köçürmə 22:07:06 → Birbank boş qrup bildirişi 22:07:07.

Leobank (gələn pul): `title: ‎🤑 79.6 ₼`, `text: ‎Google Pay \nBalans X ₼`
Birbank (köçürmə): `title: Köçürmə`, `text: Kart: 411111******5503\nMəbləğ: 79.6 AZN\nKöçürməni alan Leobank・5504\nBalans: X AZN`
Birbank (REKLAM, əməliyyat deyil):
```
title: Ödənişi karta qaytaraq? 🙃
text: Debet kartınızla etdiyiniz 79.60 ₼ ödənişi Birbank Taksit kartınızla 22 ayadək hissələrə bölün. Məbləğ kartınıza geri qayıtsın, siz isə aylıq ödəyin. Təklif 24 saat keçərlidir. Tələsin ⏳
```
Birbank (boş): title və text yoxdur (qrup xülasəsi).

Nəticə v0.3.0: büdcəyə heç nə düşmədi (düzgün). Səhv: reklam alış kimi oxundu, Leobank-ın gələn pulu ilə cütləşib ikinci "Birbank → Leobank" köçürməsi kimi göründü. Cüt olmasaydı, 79,60 xərc kimi sayılardı. Reklamda kart maskası, "Məbləğ:" və "Balans" sətri yoxdur.
