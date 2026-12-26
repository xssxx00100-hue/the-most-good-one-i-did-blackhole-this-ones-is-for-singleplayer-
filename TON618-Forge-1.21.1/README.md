# TON 618 — Forge mod for Minecraft Java 1.21.1

## Tek başına oynarken
Ek karakter yok. TON 618’i kullanınca hemen çekilmezsin: kara delik büyür, gemiyle uzaya çıkarsın,
atlarsın, kara deliğin içinde uyanırsın, Donmuş Dünya ve Ölü Venüs’ü gezersin.
Donarsan: hileler açıksa sohbete `/ton618 thaw` yaz. Hileler kapalıysa donuk kalırsın.

## 1. Get the .jar (pick one)

**A) Online, nothing to install**
1. Make a free GitHub account and a new repository.
2. Upload everything in this folder (keep the `.github` folder, it is hidden on some computers).
3. Open the **Actions** tab, wait for the green check, open the run and download **ton618-mod**.

**B) On your computer**
1. Install **Java 21 (JDK)**.
2. Open a terminal in this folder and run `gradlew.bat build` (Windows) or `./gradlew build` (Mac/Linux).
3. The mod is in `build/libs/`. The first build is slow because it downloads Minecraft.

## 2. Install
Install **Forge 1.21.1** (52.1.x), put the .jar in the `mods` folder.
Use a **new world**: the black hole really destroys blocks (`/gamerule mobGriefing false` stops that).

## 3. How it plays
- Creative menu → **TON 618** tab: the TON 618 item and the Mini Ship Key (the key can also be crafted:
  glass on top; iron, redstone block, iron in the middle; blaze powder, ender pearl, blaze powder below).
- Use TON 618: the black hole appears. Playing alone, you are not taken at once. (With 2+ players,
  whoever used it is pulled in first and arrives **frozen solid**.) Using it again: "The world is already dead..."
- It grows for one Minecraft day. After 3 min the air gets thin (survival mode).
  After about 8 min players under open sky start floating up. Roofs, elytra and ships help.
- **Ship:** right-click the key. Look + W to fly, S back, Shift to get out. Above height 400 = space.
  Click the chat menu to fly to Earth / Mars / Venus / Space.
- In space the black hole drags the ship. Shift = smash the window and jump. You lie on your back,
  pass out and wake up inside the black hole, next to your upside-down ship.
- Use the key next to a frozen friend to put them in the ship. Visit Frozen Earth and Dead Venus,
  but stay near your ship: about 2 minutes away from it and you freeze too.
- **Frozen:** no moving, talking, chat, commands, inventory or actions, and you can't die.

## Commands (need cheats)
`/ton618 give` · `/ton618 skip` (+5 minutes, for testing) · `/ton618 thaw` · `/ton618 reset`
A frozen player can't use them; a second player must thaw them (alone in a world you can type `/ton618 thaw`).

---

## Türkçe kısa kurulum
1. **.jar dosyasını al:** Klasörün tamamını GitHub'a yükle → **Actions** sekmesi → **ton618-mod** dosyasını indir.
   (Ya da Java 21 kur ve bu klasörde `gradlew.bat build` çalıştır; dosya `build/libs/` içinde olur.)
2. **Forge 1.21.1** kur, .jar dosyasını `mods` klasörüne koy. 
3. **Yeni bir dünya** aç. Yaratıcı menüde **TON 618** sekmesi var.

Bu mod henüz Minecraft içinde derlenip test edilmedi. Hata alırsan hata yazısını aynen gönder.
