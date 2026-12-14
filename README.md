# OfliSentil

Offline (cracked) hesaplar için arkadaş listesi, mesajlaşma, skin ve fotoğraf paylaşımı modu.
Minecraft **1.21.11** · Fabric · Mojang eşlemeleri · Java 21

## Klasörler

- `src/main`, `src/client`: Fabric modu (Java)
- `server/`: arka uç sunucusu (Node.js, ek paket gerekmez)

## Sunucuyu çalıştırma

```
cd server
node index.js
```

Sunucu `http://localhost:3000` adresinde açılır. Veri `server/data/users.json` dosyasında tutulur (git'e yüklenmez).

## Modu derleme

Her `git push` sonrası GitHub Actions modu derler. İndirmek için: **Actions** sekmesi, son çalışma, **Artifacts**.
Repoya tek bir `.zip` yüklersen, derlemeden önce otomatik açılır.

## Ayarlar (oyun klasöründe `config/`)

- `oflisentil.json`: `serverUrl` sunucu adresi. Telefonda `localhost` sadece sunucu aynı telefondaysa çalışır.
- `oflisentil-account.json`: ilk açılışta oluşan kimlik ve **gizli token**. Kimseyle paylaşma. Silersen yeni bir kimlik alırsın.

## Şu an çalışanlar

- İlk açılışta sunucudan `Ad#1234` biçiminde kimlik alma
- Ana menü: sol üstte hesap, sağda Davet / Sosyal / Fotoğraflar / Ayarlar, sol altta Skin, sağ üstte bağlantı durumu
- Sosyal: `Ad#1234` ile istek gönderme, kabul/reddetme, silme, online/offline durumu (duraklatma menüsünde de var)
- Hesap: kimliği kopyalama, sunucu adresini görme
- Ayarlar: isimle aranabilirlik, mesaj atabilenler, davet edebilenler (sunucuda saklanır)
- Skin: iskelet ekran (önizleme ve yükleme sonraki adımda)

## Sıradaki işler

Mesajlaşma, "arkadaşın aktif" bildirimi, davet sistemi, fotoğraf, skin paylaşımı, dünyaya bağlanma.
