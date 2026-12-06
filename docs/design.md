# Xərc izləyici (Android) — dizayn sənədi

Tarix: 2026-12-06. Sahib: Saleh. **Status: Saleh təsdiqlədi (2026-12-06).** Qərarların mənbəyi: [[Qerarlar]] (`projects/xerc-izleyici/Qerarlar.md`).
Vizual dizayn: Google Stitch layihəsi https://stitch.withgoogle.com/projects/17174524538426966638 (7 ekran: dizayn sistemi, Başlanğıc — Büdcə, Ana səhifə, Ərzaq — Xərclər, Nağd xərc, Abunəliklər, Ayarlar). Rənglər və tərtibat oradan götürülür; bu sənəd ilə ziddiyyət olarsa, bu sənəd keçərlidir.

İşarələr: **[Saleh]** = Saleh özü dedi/təsdiqlədi. **[Claude]** = mənim qərarım (Saleh dəyişə bilər).

## 1. Niyə

Saleh pulunun hara getdiyini görmək istəyir: gündəlik xərclər, neyə nə qədər. Kartla ödənişlər telefonda Google Wallet ilə edilir; onları əllə yazmaq yorucudur, ona görə avtomatik düşməlidir. Nağd xərclər və abunəliklər əllə əlavə olunur. Aylıq büdcəyə qarşı "nə qədər qaldı" sualına bir baxışda cavab lazımdır.

## 2. Məqsədlər
- Wallet ilə edilən hər ödəniş avtomatik xərc kimi yazılsın (məbləğ, mağaza, vaxt). [Saleh]
- Nağd xərci 2–3 toxunuşla əlavə etmək; Samsung-da arxaya 2 dəfə vurma ilə birbaşa nağd xərc formu. [Saleh]
- Aylıq büdcə; əsas ekranda büdcə / xərclənən / qalan və kateqoriyalar üzrə dairəvi diaqram. [Saleh]
- Abunəliklər (aylıq, ayın müəyyən günü) özü çıxılsın. [Saleh]

## 3. Qeyri-məqsədlər (v1-də yoxdur)
- Bank bildirişləri və SMS oxumaq (yalnız Wallet). [Saleh]
- iPhone, veb, bulud sinxronizasiyası, hesab/giriş. [Saleh: hələlik yalnız Android]
- Gəlir izləmə, valyuta çevirmə, çox istifadəçi.

## 4. Anti-məqsədlər (texniki işləsə də uğursuzluq sayılır)
- Wallet ödənişi **səssizcə** itəndə (oxuyucu söndü, amma istifadəçi bilmir).
- Eyni ödənişin **iki dəfə** sayılması (Wallet + abunəlik, və ya bildiriş təkrarı).
- Məlumatın telefondan çıxması. Tətbiqin `INTERNET` icazəsi olmayacaq. [Claude]
- Nağd xərci yazmaq üçün çox addım (kilid, menyu) tələb olunması.

## 5. Məhdudiyyətlər
- Google Wallet başqa tətbiqlərə tranzaksiya API-si vermir; yeganə yol Android `NotificationListenerService` ilə Wallet bildirişlərini oxumaqdır (paket `com.google.android.apps.walletnfcrel`).
- Wallet bildirişinin dəqiq mətn formatı **bilinmir** (Azərbaycan, AZN, dil Saleh-in telefon dilindən asılıdır). Parser dözümlü olmalı, xam mətn saxlanmalıdır. [Saleh: təsdiqlədi]
- Telefon: Samsung (model bilinmir). Batareya optimallaşdırması fon xidmətini öldürə bilər.
- Good Lock / RegiStar Azərbaycanda Galaxy Store-da mövcud olmaya bilər (yoxlanmayıb).
- Bütün UI Azərbaycan dilində. Valyuta ₼, format `1 234,56 ₼`.
- İnkişaf mühiti: Windows, Android Studio və Android SDK qurulub (`%LOCALAPPDATA%\Android\Sdk`).

## 6. Yanaşmalar (nəzərdən keçirilən)
1. **Kotlin + Jetpack Compose, yerli Android tətbiqi** — seçildi. [Saleh təsdiqlədi] Bildiriş oxumaq Android-in öz API-sidir, ən etibarlı yol; alətlər artıq qurulub; diaqram Compose Canvas ilə kitabxanasız.
2. Flutter — iPhone imkanı verir, amma bildiriş dinləyicisi yenə yerli Android kodu tələb edir və Flutter qurulu deyil; qazanc yoxdur.
3. Veb/PWA — bildirişləri oxuya bilmir; əsas funksiya işləmir. Rədd edildi.

## 7. Funksiyalar

### 7.1 Büdcə və ay
- İlk açılışda "Aylıq büdcəni daxil et" ekranı: məbləğ + "Başla". [Saleh]
- Ay hər ayın **1-dən** başlayır; başlanğıc günü Ayarlardan dəyişdirilə bilir (1–28). [Saleh] (28-dən yuxarı icazə verilmir ki, fevral problemi olmasın. [Claude])
- Yeni ay başlayanda büdcə eyni məbləğlə yenidən başlayır; qalıq keçmir. [Claude, Saleh etiraz etmədi]
- Büdcə məbləği Ayarlardan dəyişir; dəyişiklik cari aydan başlayaraq keçərlidir, keçmiş aylar öz məbləğini saxlayır. [Claude]
- Başlanğıc günü dəyişəndə cari və keçmiş dövrlər öz sərhədlərini saxlayır; yeni gün **növbəti dövrdən** tətbiq olunur. Model: hər dövr ayrıca qeyd (başlanğıc, bitmə, büdcə məbləği); dövr bitəndə növbəti dövr cari ayarlarla yaradılır. [Claude]
- Qalan = aylıq büdcə − həmin ayın xərcləri. Mənfi olsa qırmızı göstərilir. [Saleh/Claude]

### 7.2 Avtomatik qeyd (Wallet)
- `NotificationListenerService` yalnız Wallet paketinin bildirişlərini emal edir; digərlərinə baxmır. [Saleh]
- Hər bildirişdən: məbləğ, valyuta, mağaza adı, vaxt (bildirişin `postTime`) + xam mətn (title, text, bigText, subText). [Saleh]
- Paket: bəzi versiyalarda Wallet ödəniş bildirişini Google Play services (`com.google.android.gms`) göstərir. Filtr hər ikisini qəbul edir, `gms`-dən yalnız Wallet/ödənişə aid olanları. Dəqiq qayda ilk mərhələdə təsdiqlənir. [Claude]
- **İlk mərhələ:** əvvəlcə yalnız bildirişləri tutub xam mətni göstərən minimal versiya Saleh-in telefonuna qurulur; 1–2 real Wallet ödənişindən sonra paket və format təsdiqlənir, parser ona görə yazılır. Wallet heç bildiriş verməsə, bank bildirişinə keçmək Saleh-in qərarıdır. [Claude]
- Təkrar qoruması: eyni bildiriş (paket + key + postTime) ikinci dəfə yazılmır. Eyni məbləğ + mağaza 2 dəqiqə ərzində gələrsə **silinmir**: hər ikisi yazılır, ikincisi "Ola bilsin təkrardır" kimi "Yoxlanmalı"ya düşür (iki kofe real ola bilər). [Claude]
- Oxuna bilməyən bildiriş (məbləğ tapılmadı) xərc kimi yazılmır; "Yoxlanmalı" siyahısına düşür, əsas ekranda kiçik banner: "1 Wallet bildirişi oxunmadı". İstifadəçi oradan xərcə çevirir və ya silir. [Claude]
- Valyuta AZN deyilsə: xərc yazılır, "₼ məbləğini daxil et" işarəsi ilə; AZN məbləği daxil edilənə qədər cəmlərə daxil edilmir. [Claude]
- Geri qaytarma (refund) bildirişləri v1-də avtomatik emal olunmur; xam mətn kimi "Yoxlanmalı"ya düşür. [Claude]
- Parser ayrıca, test olunan modul olsun; bir neçə real bildirişdən sonra format dəqiqləşəcək. Debug üçün Ayarlarda "Son Wallet bildirişləri (xam)" ekranı. [Claude]

### 7.3 Kateqoriyalar
- Başlanğıc 8 kateqoriya + Kateqoriyasız: Ərzaq, Kafe və restoran, Nəqliyyat, Abunəliklər, Əyləncə, Sağlamlıq, Geyim, Digər. Adlar dəyişdirilə bilər. [Claude]
- Mağaza → kateqoriya öyrənmə: istifadəçi bir xərcin kateqoriyasını dəyişəndə həmin mağaza (normallaşdırılmış ad: kiçik hərf, boşluq/simvol təmizlənmiş) üçün qayda yaranır; sonrakı xərclər avtomatik o kateqoriyaya düşür. Tanınmayan → Kateqoriyasız. [Saleh]
- Abunəlik xərcləri avtomatik "Abunəliklər" kateqoriyasına.

### 7.4 Əllə xərc (nağd və digər)
- "Nağd xərc" formu: böyük məbləğ klaviaturası, kateqoriya çipləri, qeyd sahəsi, tarix (default indi), "Yadda saxla". [Saleh/Stitch]
- Mənbə sahəsi: Wallet / Nağd / Abunəlik (siyahıda ikon). [Claude]
- Forma 3 yolla açılır [Saleh: arxaya vurma; Claude: digərləri]:
  1. Ayrıca launcher girişi "Nağd xərc" (activity-alias, öz ikonu) — Samsung RegiStar "arxaya 2 dəfə vur → proqram aç" ilə seçilir. Nəticə: tətbiq siyahısında 2 ikon.
  2. Tətbiq ikonunu basıb saxlayanda statik qısayol.
  3. Vidcetdəki "+ Nağd" düyməsi.
- Bu forma barmaq izi kilidi **soruşmur** (yalnız yeni xərc yazır, mövcud məlumatı göstərmir). [Claude]

### 7.5 Abunəliklər
- Siyahı: ad, məbləğ, ayın günü (1–31; ayda o gün yoxdursa ayın son günü). Əlavə/düzəliş/silmə. [Saleh]
- Ödəniş günü gələndə xərc avtomatik yazılır (WorkManager gündəlik iş). [Saleh]
- Təkrar sayılmasın [Saleh]: abunəlik xərci ilə Wallet xərci **eyni məbləğ** və mağaza adında abunəlik adı (və ya əksinə, kiçik hərflə "contains") olarsa və tarix fərqi ≤ 3 gündürsə, bir xərc sayılır: Wallet əvvəl gəlibsə avtomatik abunəlik xərci yazılmır; abunəlik əvvəl yazılıbsa, gələn Wallet xərci onunla birləşdirilir (Wallet məlumatı saxlanır, ikinci xərc yaranmır). [Claude: qayda]
- Xatırlatma: ödənişdən 1 gün əvvəl bildiriş (Ayarlarda açıb-söndürmək). [Saleh]

### 7.6 Əsas ekran (Stitch "Ana səhifə")
- Qara fon `#000000`. [Saleh]
- Başlıq: "Aylıq büdcə" **ağ**, "Xərclənən" **qırmızı** `#ff5c5c`, "Qalan" **yaşıl** `#3ddc84` (mənfi olanda qırmızı). [Saleh]
- Dövr çipləri: Bu həftə / Bu ay / Hamısı (default "Bu ay"). [Saleh]
  - "Bu ay": diaqramda ağ "qalan" dilimi + kateqoriyalar. [Saleh]
  - "Bu həftə" və "Hamısı": büdcəyə nisbət mənasız olduğundan ağ dilim yoxdur, yalnız kateqoriya bölgüsü; mərkəzdə cəm xərc. [Claude]
- Ay naviqasiyası (tarixçə): "‹ Dekabr 2026 ›" ilə keçmiş aylara baxmaq. [Claude]
- Diaqram: **nazik halqa** (donut), seqmentlər arasında kiçik boşluq, qalan pul **ağ**. Mərkəzdə "Qalan / 612,40 ₼ / büdcənin 77%-i". [Saleh]
- Kateqoriya rəngləri (sabit, kateqoriyaya bağlı, sıraya yox) [Claude; qara fonda rəng korluğu yoxlamasından keçib]: Ərzaq `#338ced`, Kafe və restoran `#e76624`, Nəqliyyat `#00a888`, Abunəliklər `#d28e05`, Əyləncə `#e24d8b`, Sağlamlıq `#0aac23`, Geyim `#9887ef`, Digər `#eb6263`, Kateqoriyasız `#8a8a8a`. Kateqoriya sayı 8-dən çox ola bilməz (yeni kateqoriya əlavə etmək v1-də yoxdur, yalnız ad dəyişmək). [Claude]
- Diaqramın altında: kateqoriya siyahısı (rəngli nöqtə, ad, məbləğ, böyükdən kiçiyə). Toxunanda kateqoriya ekranı açılır. [Saleh]
- Xəbərdarlıq bannerləri: "Avtomatik qeyd işləmir — düzəlt" (7.8), "N Wallet bildirişi oxunmadı" (7.2).
- "+ Xərc" üzən düymə → Nağd xərc formu.
- Alt naviqasiya: Ana səhifə / Abunəliklər / Ayarlar (Stitch belə təklif etdi). [Claude: qəbul]

### 7.7 Kateqoriya ekranı
- Seçilmiş dövrün xərcləri: mağaza/qeyd, tarix-saat, mənbə (Wallet/Nağd/Abunəlik), məbləğ. Toxunanda redaktə vərəqi: məbləğ, kateqoriya, qeyd, tarix; silmək. [Saleh]

### 7.8 Etibarlılıq (oxuyucu sönəndə xəbərdarlıq) [Saleh]
- Tətbiq hər açılanda yoxlayır: bildiriş girişi verilibmi, servis qoşuludurmu (`requestRebind`). Deyilsə banner + Ayarlar ekranına keçid.
- İlk qurulumda: bildiriş girişi icazəsi və batareya optimallaşdırmasından istisna istənir (Samsung "Sleeping apps" üçün izah mətni).
- Son Wallet bildirişinin vaxtı Ayarlarda göstərilir ("Son avtomatik qeyd: bu gün 18:40").

### 7.9 Büdcə xəbərdarlığı [Saleh]
- Ayın xərci büdcənin 80%-nə çatanda və 100%-i keçəndə hər biri ayda bir dəfə bildiriş.

### 7.10 Ehtiyat nüsxə [Saleh]
- Ayarlar → "Fayla çıxar": bütün məlumat bir JSON faylına (Android fayl seçicisi ilə yer seçilir). "Fayldan yüklə": təsdiqdən sonra mövcud məlumatı əvəz edir. Format versiyalı olsun. [Claude: JSON, əvəzetmə]

### 7.11 Barmaq izi kilidi [Saleh]
- Ayarlarda açılıb-söndürülür (default: sönük). Açıqdırsa tətbiq (əsas hissə) açılanda və 1 dəqiqədən çox fonda qalıb qayıdanda BiometricPrompt; barmaq izi alınmasa telefon PIN-i ilə. Nağd xərc formu istisnadır (7.4). [Claude: vaxt və fallback]

### 7.12 Vidcet [Saleh]
- Əsas ekran vidceti: bu ayın qalığı (rəngli) + "+ Nağd" düyməsi. Qalıq vidcetdə görünür, kilid açıq olsa belə (vidcet kilidi tətbiq etmir). [Claude]

### 7.12a Keçən ayla müqayisə [Saleh]
- Əsas ekranın kateqoriya siyahısında hər kateqoriyanın yanında keçən dövrün eyni kateqoriyasına görə fərq: "+15%" (qırmızı) / "−8%" (yaşıl). Keçən ay xərci 0 olubsa, göstərilmir. Yalnız "Bu ay" görünüşündə. [Claude: rəng və qaydalar]

### 7.12b Ay sonu xülasəsi [Saleh]
- Yeni dövr başlayanda bir bildiriş: "Noyabr: 742 ₼ xərcləndi, büdcədən 58 ₼ qaldı, ən çox Ərzaq." Toxunanda keçən dövr açılır. Ayarlarda söndürmək olur. [Claude: mətn]

### 7.12c Avtomatik həftəlik ehtiyat nüsxə [Saleh]
- Ayarlarda istifadəçi bir dəfə qovluq seçir (Android fayl seçicisi, daimi icazə). WorkManager həftədə bir dəfə həmin qovluğa 7.10-dakı JSON formatında fayl yazır; son 4 nüsxə saxlanır, köhnələri silinir. Uğursuz olsa (qovluq silinib, icazə itib) Ayarlarda və əsas ekranda xəbərdarlıq. İnternet istifadə edilmir. [Claude: say, xəbərdarlıq]

### 7.12d İstifadə rahatlığı [Saleh seçdi]
1. **Tez seçim:** Nağd xərc formunun yuxarısında son/ən çox yazılan 3–4 xərc (təsvir + məbləğ + kateqoriya) düymə kimi; bir toxunuşla yazılır. Sıralama: son 30 gündə istifadə sayı, bərabər olsa ən sonuncu. [Claude: qayda]
2. **Wallet bildirişində kateqoriya düymələri:** avtomatik yazılan hər xərc üçün tətbiqin öz bildirişi: "Bravo 23,40 ₼ → Ərzaq". Mağaza tanınmırsa (Kateqoriyasız) bildirişdə ən çox istifadə olunan 3 kateqoriya düyməsi; seçim həm xərcə, həm mağaza qaydasına yazılır, tətbiq açılmır. Tanınan mağazada bildiriş səssiz (aşağı prioritet) olur. Ayarlarda söndürülə bilir. [Claude: səssizlik, sönmə]
3. **Bildiriş pərdəsində "Nağd xərc" plitəsi** (Quick Settings tile) → Nağd xərc formu. Good Lock olmasa arxaya vurmanın əvəzi.
4. **Kalkulyator məbləğ sahəsi:** "12+3,5" kimi + və − qəbul olunur, nəticə canlı göstərilir.
5. **"Dünən" çipi** tarix sahəsinin yanında (default "indi").
6. **Saxlayanda qısa titrəmə və forma özü bağlanır.**
7. **Sürüşdürmə:** xərc sətri sola → sil, sağa → kateqoriya seçimi.
8. **"Geri al":** silmə/dəyişiklikdən sonra 5 saniyəlik snackbar.
9. **Diaqram diliminə toxunmaq:** dilim önə çıxır, mərkəzdə həmin kateqoriyanın məbləği və faizi; yenidən toxunanda və ya boş yerə toxunanda qalığa qayıdır.
10. **Tək əl:** əsas əməliyyat düymələri ekranın aşağı yarısında; kateqoriya çiplərində son seçilən birinci.
- Rədd edildi: məbləğləri gizlətmək. [Saleh]

### 7.12e Əlavə funksiyalar (ikinci tur) [Saleh seçdi]
1. **İlk qurulum bələdçisi:** büdcə ekranından sonra 3 addım: bildiriş girişi, batareya istisnası (Samsung "Sleeping apps"dan çıxarmaq izahı ilə), bildiriş icazəsi (`POST_NOTIFICATIONS`). Hər addımda bir cümlə izah + "Ayarlara keç"; addım keçilə bilər, keçilənlər 7.8-dəki bannerlə xatırladılır. [Claude: keçilə bilər]
2. **Axşam xatırlatması:** gün ərzində heç bir nağd xərc yazılmayıbsa saat 21:00-da "Bu gün nağd xərcin olub?" bildirişi, düymə Nağd xərc formunu açır. Vaxt Ayarlarda dəyişir, söndürmək olur.
3. **Abunəlik qiyməti dəyişdi:** Wallet xərci bir abunəliyə uyğun gəlirsə (7.5 qaydası, məbləğ şərti olmadan: ad uyğunluğu + tarix ±3 gün) və məbləğ fərqlidirsə: "Spotify 9,99 → 11,99 ₼. Yenilənsin?" bildirişi; "Yenilə" abunəliyin məbləğini dəyişir. Bu halda Wallet xərci abunəlik xərci sayılır, ikinci xərc yaranmır. [Claude: uyğunluq qaydası]
4. **Borc:** "Borc verdim / Borc aldım": şəxs, məbləğ, tarix, qeyd. Ayrıca "Borclar" siyahısı (Ayarlar və ya Ana səhifədən), "Qaytarıldı" ilə bağlanır. Borc büdcəyə **təsir etmir** (xərc deyil), əsas ekranda açıq borc varsa kiçik sətir: "Sənə borclu: 20 ₼ · Sənin borcun: 0 ₼". [Claude: büdcəyə təsir etmir — Saleh dəyişə bilər]
5. **Etiketlər:** xərcə bir və ya bir neçə sərbəst etiket (#səyahət). Formda etiket sahəsi (əvvəlki etiketlərdən təklif). Etiketə toxunanda həmin etiketli bütün xərclər və cəmi. Kateqoriyanı əvəz etmir. [Claude]
- Rədd/sonraya: xərci bölmək, qəbz şəkli, CSV, nağd/kart ayrı sətri. [Saleh seçmədi]

### 7.13 Ayarlar (Stitch "Ayarlar")
Aylıq büdcəni dəyiş · Ayın başlanğıc günü · Kateqoriya adları · Büdcə xəbərdarlığı (80%) · Abunəlik xatırlatması · Ay sonu xülasəsi · Axşam xatırlatması (vaxt) · Borclar · Wallet xərc bildirişləri (kateqoriya düymələri) · Avtomatik ehtiyat qovluğu + son nüsxənin vaxtı · Barmaq izi kilidi · Bildiriş girişi vəziyyəti + son avtomatik qeyd · Son Wallet bildirişləri (xam) · Fayla çıxar / Fayldan yüklə.

## 8. Texniki qərarlar [Claude]
- Kotlin, Jetpack Compose, Material 3 (qara tema, dinamik rəng yox). minSdk 26, target = qurulu ən son SDK.
- Saxlama: Room (xərclər, kateqoriyalar, mağaza qaydaları, abunəliklər, büdcə tarixçəsi, xam bildirişlər); ayarlar DataStore-da. Pul məbləğləri qəpiklə tam ədəd (`Long`) saxlanır, float yox.
- Fon işləri: WorkManager (abunəlik, xatırlatma, ay keçidi yoxlaması).
- Vidcet: Jetpack Glance.
- Kilid: `androidx.biometric`.
- İcazələr: notification listener (istifadəçi verir), `POST_NOTIFICATIONS`, `USE_BIOMETRIC`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. `INTERNET` yox.
- Kod qovluğu: `C:\Users\USER\AndroidStudioProjects\XercIzleyici` (git ilə). Bu sənəd ora `docs/` altına da kopyalanır.
- Yeniləmələr məlumatı silməməlidir: tətbiq həmişə **eyni imza açarı** (release keystore) ilə imzalanır; açar və parolu kod qovluğundan kənarda, ehtiyat nüsxə ilə saxlanır (itsə, yeniləmə üçün tətbiqi silmək və məlumatı ehtiyat nüsxədən qaytarmaq lazım gələr). Room sxemi dəyişəndə həmişə miqrasiya yazılır, `fallbackToDestructiveMigration` istifadə edilmir. [Claude]
- Testlər: parser, büdcə/ay hesabı, abunəlik-təkrar qaydası, mağaza normallaşdırması üçün unit testlər. Telefonda əllə yoxlama: USB debugging ilə quraşdırma (və ya APK).

- Stitch ekranları: qurucu (Claude) layihəni brauzerdə aça bilir; hər ekranın şəkli repo-da `docs/stitch/` altına qoyulur. [Claude]

## 9. Qurucuya qalanlar
- Ekranların piksel detalları (Stitch-ə uyğun), animasiyalar, ikonlar, tətbiq ikonu.
- Parser regex-ləri (ilk real bildirişlərdən sonra dəqiqləşir).
- Room sxeminin dəqiq quruluşu, paket strukturu, DI (lazım olsa yüngül, əl ilə).
- Boş vəziyyət mətnləri, xəta mətnləri (Azərbaycan dilində).

## 10. Açıq qalan
- Telefon modeli və Good Lock/RegiStar-ın olub-olmaması (arxaya vurma yolunu təsdiqləmək üçün; launcher girişi hər halda qurulur).
- Real Wallet bildirişinin mətni (ilk ödənişdən sonra xam qeyddən götürüləcək).
