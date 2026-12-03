# JustMinecraft ⛏️🎵

Launcher Minecrafta do modów – **Vanilla, Fabric, Quilt, Forge i NeoForge**, mody / modpacki / resource packi /
shadery / datapacki z **Modrinth**, paczki z **Google Drive** dla wszystkich i integracja z **[JustMusic](https://github.com/kusiakbartek771/JustMusic)**.
Działa na **Windows, Linux i macOS**. Aktualizuje się sam – jednym kliknięciem.

> Wcześniej: **JustLauncher** – stare wersje same zaktualizują się do JustMinecraft, ustawienia i instancje zostają.

## Funkcje

| | |
|---|---|
| 🎮 **Wszystkie loadery** | Vanilla (od 1.5 do najnowszych), Fabric, Quilt, Forge (1.7.10 → najnowszy) i NeoForge (także 1.20.1). Forge/NeoForge instalują się bez okna instalatora. |
| ☕ **Java sama** | launcher pobiera dokładnie tę Javę, której potrzebuje wersja gry (8, 17, 21, 25…) – od Mojang, a gdy jej brak, Eclipse Temurin. Można też wskazać własną. |
| 📦 **Instancje** | osobne instalacje z własnymi modami i światami, ikony (emoji/obraz), okładki, kolory, grupy, ulubione, duplikowanie, import folderu `.minecraft` lub innego launchera, wybór folderu instalacji |
| 🧩 **Modrinth i CurseForge** | wyszukiwarka modów, modpacków, resource packów, shaderów i datapacków; automatyczne zależności; shadery same doinstalowują Iris/Oculus; sprawdzanie i instalacja aktualizacji; rozpoznawanie ręcznie dodanych modów po SHA1 |
| ⚡ **Wydajność** | równoległe pobieranie z weryfikacją SHA1, profile JVM (G1GC / ZGC / słaby PC), automatyczny dobór RAM do liczby modów, „Pakiet wydajności” jednym kliknięciem (Sodium/Embeddium, Lithium, FerriteCore, ModernFix, EntityCulling…), GameMode i dedykowana karta graficzna na Linuksie |
| 🖥️ **JustHUD – widżety w grze** | wbudowane w launcher, w stylu JustMusic: muzyka z JustMusic (okładka z korektorem, pasek z czasem, głośność), wytrzymałość zbroi, efekty mikstur z czasem, strzały/totemy/bloki, współrzędne, prędkość, FPS, zegar; w grze **J** albo przycisk w menu pauzy otwiera edytor (przeciąganie z przyciąganiem, 18 motywów ciemnych i jasnych, własny celownik, ustawienia każdego widżetu, ikony efektów, kompas, ping, klawisze muzyki) |
| 🩺 **Sprawdzanie modów** | przed startem: brakujące zależności, mody na inny loader lub inną wersję gry, duplikaty, znane niezgodne pary – „Napraw i graj” doinstalowuje, podmienia albo wyłącza |
| 🌍 **Światy** | mapa z góry (przesuwanie, powiększanie, gracz, spawn, Nether/End), seed, tryb, czas gry, statystyki; automatyczne kopie po wyjściu z gry i przywracanie jednym kliknięciem |
| 🤝 **Ze znajomymi** | „Graj ze znajomymi” przez e4mc (bez przekierowania portów – adres trafia do schowka), kod paczki `JUST1-…` do wklejenia u znajomego, eksport `.mrpack` i całej instancji `.zip` |
| 📸 **Galeria i test wydajności** | zrzuty ekranu ze wszystkich instancji (okładka, kopiowanie, usuwanie); test FPS/pamięci w grze z podpowiedziami (RAM, pakiet wydajności, profil JVM) |
| ☁️ **Google Drive** | import modów z publicznego folderu/pliku; „Paczki autora” widoczne dla wszystkich; synchronizacja pobiera tylko zmiany |
| 🎵 **JustMusic** | muzyka sama startuje z grą (playlista / wznowienie), ciszej podczas gry, pauza po wyjściu, „teraz gra” w launcherze, uruchamianie Minecrafta z JustMusic |
| 🛠️ **Bez błędów** | czytelne komunikaty, okno awarii z podpowiedziami (pamięć, Java, konflikty modów), konsola na żywo, raporty awarii, „Napraw instalację” |
| 🎨 **Customizacja** | 47 motywów (w tym wszystkie z JustMusic i EvenMoreColors), kolor akcentu, tło (gradient / obraz z rozmyciem), efekt szkła, zaokrąglenia, czcionki, rozmiar tekstu, gęstość, panel po lewej/prawej, kompaktowy panel, animacje, własny CSS, polski i angielski |
| 🔄 **Aktualizacje** | z GitHub Releases – w tle albo jednym kliknięciem |

Skróty: <kbd>Ctrl</kbd>+<kbd>N</kbd> nowa instancja, <kbd>Ctrl</kbd>+<kbd>F</kbd> szukaj, <kbd>Ctrl</kbd>+<kbd>,</kbd> ustawienia, <kbd>Ctrl</kbd>+<kbd>1…5</kbd> sekcje.
Pliki `.jar`/`.zip`/`.mrpack` można przeciągnąć do okna.

## Instalacja

Pobierz z [Releases](https://github.com/kusiakbartek771/JustMinecraft/releases/latest):

- **Windows** – `JustMinecraft-Setup-x.y.z.exe` (możesz wybrać folder instalacji) albo wersja `portable`
- **Linux** – `JustMinecraft-x86_64.AppImage` (aktualizuje się sam; wymaga FUSE 2: Arch `sudo pacman -S fuse2`, Ubuntu `sudo apt install libfuse2`), `.deb` albo `.pacman`
- **macOS** – `.dmg` (Intel i Apple Silicon). Aplikacja nie jest podpisana: przy pierwszym uruchomieniu kliknij prawym → Otwórz.

> Na Linuksie stare wersje (LWJGL 2, np. 1.12.2) potrzebują programu `xrandr` (Arch: `sudo pacman -S xorg-xrandr`, Ubuntu: `sudo apt install x11-xserver-utils`). Launcher sam o tym przypomni.

## CurseForge

Zakładka **Odkrywaj → CurseForge** i import modpacków `.zip`. CurseForge wymaga klucza API:
załóż go za darmo na <https://console.curseforge.com> i wpisz w **Ustawienia → Pobieranie**
(albo dodaj sekret `CURSEFORGE_API_KEY` w repozytorium – trafi do wydań dla wszystkich).
Pliki, których autorzy zablokowali pobieranie poza stroną CurseForge, launcher pokazuje z linkiem do pobrania ręcznie.

## JustHUD (widżety w grze)

Launcher sam dokłada JustHUD do instancji Fabric, Quilt, Forge i NeoForge (Minecraft 1.20.1, 1.20.6, 1.21.1, 1.21.11, 26.3).
Wyłączysz go w ustawieniach instancji albo globalnie (Ustawienia → Gra i wydajność).

Edytor otworzysz w świecie klawiszem **J** albo przyciskiem **✎ JustHUD** w lewym górnym rogu menu pauzy (Esc).
- przeciągnij widżet, żeby go przesunąć (przyciąga się do krawędzi, środka i innych widżetów; Shift wyłącza przyciąganie), strzałki przesuwają o 1 px
- **lista widżetów jak w Lunar** (przycisk „Wszystkie widżety i opcje”): kategorie (Muzyka, PvP, Informacje, Gracz, Włączone), wyszukiwarka, karty z podglądem i przyciskiem WŁĄCZONY / WYŁĄCZONY
- kliknij widżet (na ekranie albo zębatkę na karcie), żeby otworzyć jego opcje: styl, rozmiar (suwak), motyw, przezroczystość i kolor tła, obramowanie i jego kolor, zaokrąglenie, kolor i cień tekstu, nawiasy [ ], a także opcje własne widżetu (np. format 12h i sekundy w zegarze, przelicznik Nether w współrzędnych, km/h w prędkości)
- 16 widżetów: muzyka, zbroja, efekty, strzały/totemy/bloki, klawisze WASD + myszka, CPS, współrzędne, kompas, FPS, ping, zegar, czas gry, serwer, pamięć RAM, prędkość, głód i nasycenie
- kółko myszy zmienia rozmiar, prawy przycisk przełącza styl, Tab chowa panel; panel przesuniesz za nagłówek
- **Wygląd**: 18 motywów – ciemne (Just, Lunar, Pigułka, Neon, Pasek, Akcent, Kontur, Bez tła) i jasne (Jasny, Lunar jasny, Szkło, Papier, Pastel, Śnieg, Jasna pigułka, Mięta, Niebo, Brzoskwinia), akcent, tło, jasny panel edytora
- **Celownik** (też na liście widżetów, znajdziesz go wyszukiwarką): 12 kształtów, dokładnie na środku ekranu przy każdej skali GUI, długość, przerwa, grubość, krycie, kolor, tęcza, obrys, kropka, inny kolor na stworzeniu, wskaźnik ataku, rozszerzanie przy ruchu
- efekty mikstur z ikonami (5 stylów)
- **ustawienia zapisują się poza instancją** – wspólne dla wszystkich instancji i wersji Minecrafta, zostają po usunięciu instancji i reinstalacji launchera
  (Windows `%APPDATA%\JustHUD\justhud.json`, macOS `~/Library/Application Support/JustHUD/`, Linux `~/.config/justhud/`); klawisze zapisują się nazwami, więc działają też między 26.x a starszymi wersjami.
  Wygląd → „Wspólne we wszystkich instancjach” wyłączone = ta instancja ma własne ustawienia.

Kod moda jest w [`mod/`](mod) – `npm run mod:build` buduje wszystkie wersje i kopiuje je do `assets/justhud/`.

## Konta

Launcher używa kont offline – wystarczy wpisać nick. Działa singleplayer, LAN i serwery z `online-mode=false`.

## Paczki z Google Drive dla wszystkich

1. Wrzuć mody do folderu na Google Drive (opcjonalnie podfoldery `mods`, `config`, `resourcepacks`, `shaderpacks`).
2. *Udostępnij* → **Każda osoba mająca link**.
3. Dopisz paczkę do [`packs/packs.json`](packs/packs.json) (wzór jest w pliku) i wypchnij zmianę –
   pojawi się każdemu w zakładce **Paczki i Drive** bez wydawania nowej wersji.

Każdy może też wkleić dowolny link w „Import z linku Drive”. Gdy zmienisz zawartość folderu, gracze klikają **Synchronizuj** – pobierają się tylko zmiany, a usunięte pliki znikają.

## JustMusic

1. Zainstaluj [JustMusic](https://github.com/kusiakbartek771/JustMusic).
2. W launcherze: **JustMusic → Zainstaluj wtyczkę** (albo w JustMusic: Ustawienia → Pluginy → sklep → „Minecraft (JustMinecraft)”).
3. Włącz wtyczkę w JustMusic – połączenie (lokalnie, `127.0.0.1:47851`) nawiąże się samo.

Wtyczka jest w folderze [`justmusic-plugin/`](justmusic-plugin).

## Rozwój

```bash
npm install
npm start                 # uruchom
npm run dev               # z narzędziami deweloperskimi
node scripts/test-install.mjs fabric 1.21.1 --launch   # test rdzenia: instalacja + start gry bez GUI
node scripts/test-content.mjs                          # test Modrinth / zawartości / .mrpack
npm run dist:linux        # paczki lokalnie
```

### Wydanie nowej wersji

1. Podbij `version` w `package.json`, commit.
2. `git tag v1.3.0 && git push origin main v1.3.0`
3. GitHub Actions zbuduje Windows/macOS/Linux i opublikuje wydanie – launchery użytkowników same się zaktualizują.

### Struktura

```
src/main/core/     rdzeń: sieć, ZIP, wersje Mojang, Java, loadery, uruchamianie
src/main/          okno, IPC, instancje, zawartość, Modrinth, Google Drive, konta, JustMusic, aktualizacje
src/renderer/      interfejs (bez frameworka): widoki, motywy, tłumaczenia
justmusic-plugin/  wtyczka „Minecraft” dla JustMusic
packs/packs.json   polecane paczki (pobierane z GitHuba przy starcie)
```

---
Nie jest to oficjalny produkt Minecrafta. Nie jest zatwierdzony przez Mojang ani Microsoft ani z nimi powiązany.
