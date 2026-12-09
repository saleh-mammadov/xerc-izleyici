# Xərc izləyici: bank bildirişlərindən avtomatik qeyd (dizayn)

Tarix: 2026-12-09. Status: **təsdiqləndi** (Saleh, 2026-12-09).
Əsas dizayn: `2026-12-06-xerc-izleyici-design.md` (bölmə 7.2 bu sənədlə yenilənir). Qərarlar: `Qerarlar.md`. Real nümunələr: `bank-bildiris-numuneleri.md`.
Kod: `C:\Users\USER\AndroidStudioProjects\XercIzleyici` (v0.2.1, Room v2, 203 test).

İşarələr: **[Saleh]** = Saleh dedi və ya seçdi. **[Claude]** = mənim qərarım, Saleh düzəldə bilər.

## 1. Niyə

Telefonda sınaqda tətbiq heç bir xərci tutmadı. Səbəblər (2026-12-09, adb ilə yoxlanıb):

- Google Wallet köçürmələrdə heç vaxt bildiriş vermir. Mağaza ödənişlərində də verib-vermədiyi sübut olunmayıb. Tarixçəsini başqa tətbiq oxuya bilmir (API yoxdur).
- Birbank və Leobank hər əməliyyatda bildiriş göndərir (bu gün Birbank 7, Leobank 1).
- Tətbiq yenilənəndən sonra bildiriş dinləyicisi qopdu və 31 saat qoşulmadı (7 dek 23:12 → 9 dek 06:08). Tətbiq açılana qədər heç nə tutulmurdu.

Məqsəd: Saleh hansı bankla ödəsə, xərc özü yazılsın. Öz pulunun yerini dəyişməsi isə xərc kimi sayılmasın.

## 2. Məqsədlər, məqsəd olmayanlar

Məqsədlər:
1. Bank tətbiqlərinin bildirişləri oxunur. [Saleh]
2. Öz kartlar arası köçürmə və nağdlaşdırma xərc sayılmır, amma xərclərin altında ayrıca göstərilir. [Saleh]
3. Yeni bank tətbiqi iki yolla tanınır və hər ikisi ayarlardan açılıb bağlanır [Saleh]:
   - **B. Ağıllı tanıma:** bank mesajına oxşayan bildiriş gələndə bir dəfə "oxunsun?" soruşulur.
   - **C. Əllə seçim:** ayarlarda tətbiq siyahısından bankları özün işarələyirsən.
4. Dinləyici qopanda tətbiqin açılmasını gözləmədən özü yenidən qoşulur. [Claude: kök səbəbin düzəlişi]

Məqsəd olmayanlar:
- SMS oxumaq (READ_SMS icazəsi). Bank SMS-i görünmədi, Saleh təsdiqləmədi. Sonra lazım olarsa, Mesajlar tətbiqi B/C ilə mənbə kimi əlavə oluna bilər. [Claude]
- Gələn pulu (maaş, gələn köçürmə) gəlir kimi saymaq. Büdcə yalnız xərci izləyir. [Saleh: əvvəlki qərar]
- İnternet, bank API-si və ya hesaba giriş. Tətbiq internetsiz qalır. [Saleh: əvvəlki qərar]

Uğursuzluq sayılan hallar (texniki işləsə belə):
- Öz köçürmə xərc kimi düşür və büdcəni yeyir.
- Eyni ödəniş iki dəfə yazılır (bank və Wallet ayrı-ayrı).
- WhatsApp kimi şəxsi mesajların mətni tətbiqin bazasına yazılır.

## 3. Yanaşmalar

| | Necə | Üstünlüyü | Çatışmazlığı |
|---|---|---|---|
| A. Hazır siyahı | Bank paketlərinin sabit siyahısı | Sadədir, səhv tanıma olmur | Siyahıda olmayan bank tətbiq yenilənənə qədər görünmür |
| **B. Ağıllı tanıma** | Bildirişin mətni bank mesajına oxşayırsa, bir dəfə soruşur | İstənilən yeni bankı tanıyır | Hər yeni tətbiq üçün bir sual |
| **C. Əllə seçim** | Ayarlarda tətbiq siyahısı və açarlar | Tam nəzarət | Avtomatik deyil |

Seçim: **B + C**, ikisi də ayarlardan açılıb bağlanır. [Saleh] Telefonda olan Birbank, Leobank və m10 başlanğıcda sualsız açıq olur (A-nın kiçik bir hissəsi). [Claude]

## 4. Necə işləyir

### 4.1 Mənbələr

- Hər paketin vəziyyəti üç cürdür: `ALLOWED` (oxunur), `DENIED` (heç vaxt soruşulmur), yoxdursa naməlum.
- Başlanğıcda `ALLOWED`:
  - Birbank `az.kapitalbank.mbanking`
  - Leobank `com.ftfarm.leo`
  - m10 `com.m10`
  - Google Wallet `com.google.android.apps.walletnfcrel`
  - `com.google.android.gms` (indiki kimi, ongoing olanlar xaric)
- **ALLOWED paket:** bildirişi xam halda `raw_notification`-a yazılır və emal olunur (4.3).
- **Naməlum paket:** yalnız B açıqdırsa, bildiriş yaddaşda yoxlanır.
  - Bank mesajına oxşamırsa, heç nə yazılmadan atılır.
  - Oxşayırsa, Saleh-ə bildiriş gəlir: "Yeni bank tapıldı: {tətbiq adı}. Bildirişləri oxunsun?", düymələri [Bəli] [Yox].
    - "Bəli": paket `ALLOWED` olur. Həmin bildiriş də emal olunur (yaddaşda saxlanılır, sual açıq qalana qədər).
    - "Yox": paket `DENIED` olur.
- **Tətbiqin öz paketi** (`app.xercizleyici`) və sistem paketləri heç vaxt yoxlanmır. [Claude]

"Bank mesajına oxşayır" qaydası [Claude, ilk versiya; real nümunələrlə dəqiqləşir]:
- Mətndə məbləğ və valyuta olmalıdır: indiki parser regex-i, `₼`/AZN/USD/EUR və s.
- Və aşağıdakılardan ən azı biri olmalıdır:
  - kart maskası: `\*{2,}\d{4}`, `••\d{4}`, `・\d{4}`;
  - söz: Balans, Məbləğ, Kart, Hesab, Balance, Card, Bakiye, Tutar.

### 4.2 Ayarlar ekranı: "Bank tətbiqləri"

Ayarlarda yeni sətir açılır və bu ekrana aparır:

```
Bank tətbiqləri
  Yeni bankları avtomatik tanı            [açar]   (B)
  Bankları əllə seç                       [açar]   (C)
  ─ Oxunan tətbiqlər ─
  Birbank                                 [açar]
  Leobank                                 [açar]
  m10                                     [açar]
  Google Wallet                           [açar]
  ─ Telefondakı digər tətbiqlər ─  (yalnız C açıq olanda)
  Unibank                                 [açar]
  ...
  ─ Kartlarım ─
  Birbank ••5501, ••5502, ••5503 · Leobank ••5504   [+ əlavə et]
```

- C bağlı olanda "Telefondakı digər tətbiqlər" siyahısı gizlənir. Artıq oxunan tətbiqlərin açarları görünməyə davam edir. [Claude: "C-ni bağlamaq" belə başa düşüldü]
- Tətbiq siyahısı üçün manifestə `<queries>` ilə launcher intent əlavə olunur. `QUERY_ALL_PACKAGES` əlavə olunmur. [Claude]
- B və C-nin hər ikisi başlanğıcda açıqdır. [Claude]

### 4.3 Bildirişin növü

ALLOWED paketdən gələn hər bildiriş parserdən sonra beş növdən birinə düşür:

| Növ | Necə tanınır (ilk qaydalar) | Nə olur |
|---|---|---|
| Alış | Məbləğ var, başqa növə uyğun gəlmir | İndiki kimi xərc yazılır (kateqoriya qaydası, abunəlik, dublikat) |
| Öz köçürmə | Köçürmə sözü və alan kart Saleh-in kartıdır, və ya cüt qaydası (aşağıda) | Xərc deyil, "Xərcə daxil deyil" siyahısına düşür |
| Başqasına köçürmə | Köçürmə sözü, alan kart tanınmır | "Yoxlanmalı"ya düşür. Saleh seçir: xərc / borc / xərc deyil |
| Nağdlaşdırma | Nağdlaşdırma, ATM, nağd pul, cash withdrawal | Xərc deyil, "Xərcə daxil deyil" siyahısına düşür |
| Gələn pul | 🤑, mədaxil, daxil oldu, + işarəsi, received | Heç nə yazılmır (yalnız xam qeyd qalır) |

Tanınmayan və ya şübhəli bildiriş "Yoxlanmalı"ya düşür (indiki `UNPARSED` yolu).

Gələn pul açar sözləri (🤑-dan başqa: mədaxil, daxil oldu, +, received) təxmindir, real nümunə ilə yoxlanmayıb. [Claude]

**Növü bilinməyən, amma məbləği olan bank bildirişi:** xərc kimi yazılır və işarələnir (bölmə 7).

Başqasına köçürmə [Claude]:
- Saleh seçənə qədər cəmə daxil deyil.
- Seçimlər:
  - "Xərc": `kind = EXPENSE` olur.
  - "Borc": mövcud borc forması məbləğlə açılır, adı Saleh yazır, qeyd `NOT_EXPENSE` olur.
  - "Xərc deyil": `kind = NOT_EXPENSE` olur.

Cüt qaydası saxlama [Claude]:
- Gələn pul da `expense` cədvəlinə `kind = INCOMING` ilə yazılır. Bu sətir heç bir siyahıda və cəmdə görünmür, yalnız cütləmə üçündür.
- Bu, qaydanı hər iki istiqamətdə sadələşdirir:
  - Çıxan tərəf əvvəl gəlibsə və xərc kimi yazılıbsa, sonra `OWN_TRANSFER`-ə çevrilir.
  - Gələn tərəf əvvəl gəlibsə, çıxan tərəf onu tapır.
- `expense` cədvəlinə iki sütun əlavə olunur: `fromAccount` (məs. "Birbank ••5503") və `toAccount` (məs. "Leobank ••5504"; kart yoxdursa yalnız tətbiq adı).

Mənbə dəyəri [Claude]:
- Bank xərcləri üçün yeni dəyər: `ExpenseSource.BANK`.
- Dublikat və abunəlik yoxlamaları həm `WALLET`, həm `BANK` mənbəyini əhatə edir.

- Birbank nümunəsi "Köçürmə / Kart: …5503 / Məbləğ: 1.0 AZN / Köçürməni alan Leobank・5504" öz köçürmə kimi tanınmalıdır.
- Leobank-ın "🤑 1 ₼ / Google Pay" bildirişi gələn pul kimi tanınmalıdır.
- Bu ikisi testdə nümunə kimi işlənir.

Öz kartların siyahısı [Claude]:
- Bank bildirişində göndərən kimi görünən kart (`Kart: 411111******5503`) avtomatik "kartlarım"a əlavə olunur.
- Saleh ayarlarda əlavə edə və silə bilər. Başlanğıcda siyahı boşdur: kartlar bank bildirişlərindən öyrənilir (real kart nömrələri koda yazılmır). Sənəddəki nömrələr nümunədir.

Cüt qaydası (ehtiyat) [Claude]:
- Bir paketdən çıxan məbləğ, 5 dəqiqə ərzində başqa paketə eyni məbləğdə gələn pul kimi düşürsə, çıxan tərəf öz köçürmə sayılır.
- Bu qayda, alan kart yazılmayanda öz köçürməni tutur.
- Hər iki istiqamətdə işləyir, çünki Leobank bildirişi Birbank-dan 11 saniyə əvvəl gəldi.

Mətn təmizlənməsi:
- Parserdən əvvəl görünməz istiqamət simvolları silinir: U+200E, U+200F, U+202A–U+202E, U+2066–U+2069.

Bir ödəniş, iki mənbə [Claude]:
- Eyni ödəniş həm bankdan, həm Wallet-dən gələ bilər.
- 2 dəqiqə ərzində fərqli paketdən gələn eyni məbləğ və valyuta yeni xərc yaratmır, xam qeyd mövcud xərcə bağlanır.
- Bu qayda indiki "ola bilsin dublikatdır" yoxlamasından (eyni mağaza) əvvəl işləyir.
- İkinci bildiriş daha yaxşı mağaza adı gətirirsə, mövcud xərcin mağazası onunla əvəzlənir. Wallet-in mağaza adı üstündür, çünki kateqoriya qaydaları ona bağlıdır. Mağaza dəyişəndə kateqoriya qaydası yenidən tətbiq olunur, amma yalnız xərc hələ "Kateqoriyasız"dırsa. [Claude]

### 4.4 Ana ekranda "Xərcə daxil deyil"

Kateqoriya siyahısının altında, yalnız seçilmiş dövrdə belə qeyd varsa görünür [Saleh: "altında qeyd etsin"; yerləşmə Claude]:

```
Xərcə daxil deyil
  Köçürmə   Birbank ••5503 → Leobank ••5504     1,00 ₼
  Nağdlaşdırma   Birbank ••5501 · ATM            50,00 ₼
  Öz kartların arasında köçürmə və nağdlaşdırma xərc sayılmır.
```

- Sətrə toxunanda detal açılır.
- Detalda "Bu xərcdir" düyməsi var. Səhv tanınma olarsa, qeyd xərcə çevrilir.
- Cəm, donut və büdcə bu qeydləri saymır.

Saxlama [Claude]:
- `expense` cədvəlinə yeni `kind` sütunu əlavə olunur: `EXPENSE` (standart), `OWN_TRANSFER`, `CASH_WITHDRAWAL`.
- Cəm sorğuları `kind = 'EXPENSE'` şərti alır.
- Ayrıca cədvəl açılmır, çünki "bu xərcdir" düyməsi sadəcə `kind` sahəsini dəyişir. Ehtiyat nüsxə formatı da az dəyişir.

### 4.5 Dinləyici özü bərpa olunur

- `MY_PACKAGE_REPLACED` və `BOOT_COMPLETED` hadisələrində `requestRebind` çağırılır. Kök səbəb budur: yenilənmədən sonra qopma.
- Periodik iş (WorkManager, 15 dəq): dinləyici icazəlidir, amma son qoşulma son qopmadan köhnədirsə, `requestRebind` çağırılır. [Claude]
- Ana ekrandakı "Avtomatik qeyd işləyir" sətri qopuq vəziyyəti də göstərir.

### 4.6 Ödənişi böl

Saleh bəzən ödənişin hamısını özü edir, sonra yoldaşları öz paylarını qaytarır. Xərc yalnız onun payı olmalıdır, qalanı yox. [Saleh]

- **Harada** [Claude]:
  - Xərcin redaktə pəncərəsində (`EditExpenseSheet`) "Ödənişi böl" düyməsi.
  - Avtomatik yazılmış xərcin bildirişində "Böl" düyməsi. Restoranda bildiriş gələndə dərhal bölmək üçündür. Android bildirişdə 3 düymə icazə verir; yer yoxdursa "Böl" kateqoriya düymələrindən birinin yerini tutur.
- **Pəncərə:**

```
Ödənişi böl                     36,00 ₼
Sənin payın neçədir?
  [ 12,00 ₼ ]
Kim qaytaracaq? (istəyə bağlı)  [ ad ]          [Claude]
                         [ Yadda saxla ]
```

- "Neçəyə bölünsün" sualı və ½ ⅓ ¼ düymələri yoxdur. Yalnız sənin payın yazılır: 20 ₼ ödənişdə 8 yazırsan, xərc 8 ₼ olur. [Saleh, 2026-12-09]
- Payın 0-dan böyük olmalıdır və ümumi məbləğdən böyük ola bilməz.
- **Saxlama** [Claude]:
  - `expense` cədvəlinə `myShareMinor` sütunu əlavə olunur (boşdursa, bölünməyib).
  - `amountMinor` dəyişmir, ümumi məbləğ kimi qalır.
  - Cəm, donut, büdcə və kateqoriya cəmləri `COALESCE(myShareMinor, amountMinor)` ilə hesablanır.
- **Görünüş:**
  - Siyahıda bölünmüş xərc "12,00 ₼ · ümumi 36,00 ₼" kimi görünür.
  - Başqalarının payı (24,00 ₼) "Xərcə daxil deyil" bölməsində "Bölünmüş: başqalarının payı" kimi göstərilir. [Claude]
- **Ad yazılıbsa** [Claude]:
  - Qalan hissə üçün mövcud Borclar bölməsində "mənə borclu" (`LENT`) qeyd açılır.
  - Ad yazılmayıbsa borc açılmır, qalan hissə sadəcə xərcə daxil olmur.
- **Qaytarılan pul:** bank bildirişində gələn pul kimi gəlir və xərcə toxunmur (4.3). Ona görə iki dəfə sayılmır.
- **Bölməni dəyişmək:** sonradan dəyişmək və ya ləğv etmək olar ("Bölməni ləğv et"). Bağlı borc avtomatik silinmir, Saleh ayrıca bağlayır. [Claude]

## 5. Məhdudiyyətlər

- Room v2 → v3 (AutoMigration): `expense.kind` (default `EXPENSE`) və mənbə vəziyyəti (`source_app` cədvəli və ya DataStore). Seçim builder-indir.
- Ehtiyat nüsxə (backup JSON) yeni sahələri daşımalıdır: `kind`, `fromAccount`, `toAccount`, `myShareMinor`, mənbə vəziyyətləri (ALLOWED/DENIED), B/C açarları və "Kartlarım". Köhnə nüsxələr də oxunmalıdır. [Claude]
- UI Azərbaycan dilindədir, qara fon, mövcud kit komponentləri işlənir.
- Stitch dizaynı layihə qaydasına görə lazımdır. "Bank tətbiqləri" ekranını və "Xərcə daxil deyil" blokunu Claude planın ilk addımı kimi Stitch-də (layihə 17174524538426966638) özü hazırlayır. Builder hazır dizaynı alır. [Claude]
- Leobank və Birbank alış (mağaza) nümunəsi hələ yoxdur. Alış formatı ümumi parserlə oxunur, tanınmayan "Yoxlanmalı"ya düşür. Real alış nümunəsi gələndə qaydalar dəqiqləşir.
- minSdk 26, compileSdk 36. Bütün yeni məntiq üçün unit test yazılır (indiki üslubda, Robolectric).

## 7. Növü bilinməyən bank bildirişi

Məbləği var, amma növü bilinmir (alış nümunəsi hələ yoxdur): **xərc kimi yazılır və "Yoxlanmalı"da işarələnir.** Cəmə dərhal düşür. "Yoxlanmalı"da bir toxunuşla "xərc deyil" edilə bilər. [Saleh, 2026-12-09]
Bu, bir bankın tanınan alış formatına uyğun gəlməyən hər bildirişə aiddir. Real alış nümunələrindən sonra o format işarəsiz yazılır.

## 6. Builder-ə qalan

- Növ qaydalarının dəqiq açar sözləri və regexləri (nümunə testləri keçməlidir).
- Mənbə vəziyyətinin harada saxlanması (Room və ya DataStore).
- "Yeni bank tapıldı" bildirişinin kanalı və düymələrin receiver-i.
- Tətbiq adının və ikonasının `PackageManager`-dən alınması.
