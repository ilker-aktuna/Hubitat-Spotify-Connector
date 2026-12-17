# Hubitat Spotify Connector

[English](README.md)

Spotify hesabınızı Hubitat Elevation'da sanal bir cihaz olarak kullanın: ne çaldığını ve nerede çaldığını görün, çalmayı kontrol edin, arama yapıp seçtiğiniz cihazda çalın.

## Özellikler

- Durum: `playing` / `paused` / `stopped`
- Çalan cihaz, şarkı, şarkıcı ve albüm bilgisi
- Play, pause, stop, next, previous
- Şarkı, şarkıcı ve albüm araması (her biri en fazla 5 sonuç)
- Arama sonucunu ve çalınacak cihazı komut sayfasından seçme

## Dosyalar

| Dosya | Hubitat'ta yeri |
|---|---|
| `SpotifyConnectorDevice.groovy` | Drivers Code |
| `SpotifyConnectorApp.groovy` | Apps Code |

## Gereksinimler

- İnternete bağlı ve Hubitat hesabınıza kayıtlı bir Hubitat Elevation hub
- **Spotify Premium** hesabı
- Spotify Developer Dashboard erişimi

## 1. Spotify Developer Dashboard

1. https://developer.spotify.com/dashboard adresine Spotify hesabınızla girin.
2. **Create app** butonuna basın.
3. Formu doldurun:
   - **App name:** örneğin `Hubitat Connector`
   - **App description:** kısa bir açıklama
   - **Redirect URI:** aşağıdaki adresi yazıp **Add** butonuna basın
     ```
     https://cloud.hubitat.com/oauth/stateredirect
     ```
     Adres birebir aynı olmalı (`https`, sonunda `/` yok).
   - **Which API/SDKs are you planning to use?:** **Web API**
4. Kullanım koşullarını kabul edip **Save** deyin.
5. App'in **Settings** sayfasından **Client ID** değerini kopyalayın, **View client secret** ile **Client Secret** değerini alın.
6. Hubitat'ta bağlayacağınız hesap app sahibinden farklıysa, **User Management** sekmesinden o kullanıcının adını ve e-postasını ekleyin.

> Development Mode'da bir app en fazla 5 yetkili kullanıcıyla çalışır ve app sahibinin Premium olması gerekir.
>
> Client Secret'ı kimseyle paylaşmayın ve repo'ya eklemeyin. Kod içine yazmanız gerekmez, app ayarlarına girilir.

## 2. Hubitat kurulumu

### Driver

1. **Drivers Code → + New Driver**
2. `SpotifyConnectorDevice.groovy` içeriğini yapıştırın ve **Save** deyin.

### App

1. **Apps Code → + New App**
2. `SpotifyConnectorApp.groovy` içeriğini yapıştırın ve **Save** deyin.

### OAuth'u etkinleştirme (zorunlu)

1. App kodu editörde açıkken sağ üstteki **⋮** menüsünden **OAuth**'u seçin (eski arayüzde doğrudan **OAuth** butonu vardır).
2. **Enable OAuth in App** deyin.
3. Üretilen değerleri değiştirmeden **Update** ile kaydedin.

Buradaki OAuth Client ID/Secret **Hubitat'a aittir**. App ayarlarına bunları değil, **Spotify** Dashboard'dan aldıklarınızı gireceksiniz.

### App'i ekleme ve Spotify'a bağlanma

1. **Apps → + Add User App → Spotify Connector**
2. Spotify **Client ID** ve **Client Secret** değerlerini girin.
3. **Spotify'a bağlan / yeniden bağlan** bağlantısına basın.
4. Açılan Spotify sayfasında izinleri onaylayın. "Spotify bağlandı" yazısını görünce sekmeyi kapatın.
5. App sayfasında **Done** deyin.

**Devices** altında `Spotify` adlı cihaz otomatik oluşur.

### App ayarları

| Ayar | Açıklama |
|---|---|
| Sorgulama aralığı | Durumun kaç saniyede bir okunacağı (5–59, varsayılan 10) |
| Varsayılan cihaz adı | Cihaz seçilmemişken ve aktif cihaz yokken kullanılır |

## 3. Kullanım

### Komutlar

| Komut | İşlev |
|---|---|
| `play` | Çalar veya devam ettirir |
| `pause` | Duraklatır |
| `stop` | Duraklatıp şarkıyı başa sarar |
| `nextTrack` | Sıradaki şarkı |
| `previousTrack` | Önceki şarkı |
| `search` | Girilen metni arar |
| `playResult` | Seçilen sonucu (`song1`, `artist2`, `album3` gibi) çalar |
| `selectDevice` | Çalınacak cihazı (`device1`–`device20` veya `default`) kaydeder |
| `refresh` | Durumu ve cihaz listesini yeniler |

### Arayıp çalma

1. `search` kutusuna metni yazıp komutu çalıştırın.
2. Sonuçlar **Current States** bölümünde `song1`–`song5`, `artist1`–`artist5`, `album1`–`album5` olarak görünür.
3. `playResult` listesinden karşılık gelen kodu seçip çalıştırın.

Hubitat komut listeleri sabit olduğu için listede isimler yerine kodlar görünür.

### Cihaz seçme

1. Çalmak istediğiniz cihazda Spotify açık olsun ve `refresh` çalıştırın.
2. **Current States** bölümünde `device1`–`device20` karşılıklarına bakın.
3. `selectDevice` listesinden seçip çalıştırın. Seçim `selectedDevice` alanında görünür.

Seçim siz değiştirene kadar saklanır; `play` ve `playResult` bu cihazda çalar. Seçmek tek başına çalmayı başlatmaz. Cihaz çevrimdışıysa komut çalışmaz ve log'a uyarı yazılır.

Hiç seçim yapılmadıysa veya `default` seçildiyse Spotify'daki aktif cihaz kullanılır. Aktif cihaz yoksa app ayarındaki varsayılan cihaz, o da yoksa listedeki ilk cihaz kullanılır.

### Attribute'lar (Rule Machine, dashboard)

`transportStatus`, `playingDevice`, `trackName`, `artistName`, `albumName`, `song1`–`song5`, `artist1`–`artist5`, `album1`–`album5`, `device1`–`device20`, `selectedDevice`

Bilgi yoksa değer `-` olur.

## Sorun giderme

| Belirti | Kontrol |
|---|---|
| `INVALID_CLIENT: Invalid redirect URI` | Dashboard'daki Redirect URI birebir aynı mı? |
| App sayfasında access token hatası | App kodunda OAuth etkin mi? |
| `403` hatası | Premium aktif mi, kullanıcı User Management'ta ekli mi? Zaten duraklatılmışken `pause` da 403 verebilir. |
| Cihaz listede yok | Cihazda Spotify'ı açın ve `refresh` çalıştırın. |
| `429` uyarısı | Sorgulama aralığını artırın. |

Ayrıntılar için Hubitat **Logs** sayfasına bakın.

## Sınırlamalar

- Spotify API'de gerçek bir stop komutu yoktur.
- Durum sorgulamayla alındığı için birkaç saniye gecikebilir.
- Bazı Spotify Connect cihazları API üzerinden kontrol edilemez ve listede görünmez.
- Aynı ada sahip iki cihaz varsa ilki kullanılır.

Bu proje Spotify veya Hubitat ile bağlantılı resmi bir ürün değildir.
