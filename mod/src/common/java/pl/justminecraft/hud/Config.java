package pl.justminecraft.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ustawienia JustHUD (config/justhud.json). Wszystko zmienia się w edytorze w grze (domyślnie klawisz J). */
public class Config {
    public static final int[] ACCENTS = { 0xFF7C5CFF, 0xFF5B8CFF, 0xFF38BDF8, 0xFF14B8A6, 0xFF4ADE80, 0xFFA3E635, 0xFFFACC15, 0xFFFF9F43, 0xFFFF7A45, 0xFFFF3D5E, 0xFFFF4FD8, 0xFFC084FC };
    public static final float[] BACKGROUNDS = { 0f, 0.25f, 0.4f, 0.55f, 0.7f, 0.85f, 1f };
    /** kolory tekstu i celownika: biały, czarny, szary + akcenty */
    public static final int[] COLORS = { 0xFFFFFFFF, 0xFF111111, 0xFF9AA0B2, 0xFFFF3D5E, 0xFFFF9F43, 0xFFFACC15, 0xFF4ADE80, 0xFF14B8A6, 0xFF38BDF8, 0xFF5B8CFF, 0xFF7C5CFF, 0xFFFF4FD8 };

    public static class WidgetCfg {
        public boolean on = true;
        /** 0 lewy-górny … 8 prawy-dolny (siatka 3×3) */
        public int anchor;
        public int x;
        public int y;
        public float scale = 1f;
        public int style;
        /** motyw tylko dla tego widżetu ("" = globalny) */
        public String theme = "";
        /** kolor tekstu (0 = z motywu) */
        public int textColor;
        /** przezroczystość tła (-1 = globalna) */
        public float background = -1f;
        /** kolor tła RGB (0 = z motywu) */
        public int bgColor;
        /** obramowanie: -1 z motywu, 0 brak, 1 jest */
        public int border = -1;
        /** kolor obramowania (0 = z motywu / akcent) */
        public int borderColor;
        /** zaokrąglenie rogów (-1 = z motywu) */
        public int radius = -1;
        /** cień tekstu: -1 globalny, 0 nie, 1 tak */
        public int shadow = -1;
        /** tekst w nawiasach [ ] jak w Lunar */
        public boolean brackets;
        /** krycie całego widżetu 0.1..1 */
        public float opacity = 1f;
        /** kolor akcentu tylko dla tego widżetu (0 = globalny) */
        public int accent;
        /** tęczowy tekst (chroma jak w Lunar) */
        public boolean chroma;
        /** tekst wielkimi literami */
        public boolean upper;
        /** cień pod kartą */
        public boolean cardShadow;
        /** opcje własne widżetu (np. format 12h, sekundy, pasek) */
        public Map<String, Integer> opts = new LinkedHashMap<>();

        public int opt(String key, int def) {
            if (opts == null) opts = new LinkedHashMap<>();
            Integer v = opts.get(key);
            return v == null ? def : v;
        }

        public boolean flag(String key, boolean def) { return opt(key, def ? 1 : 0) != 0; }

        WidgetCfg() {}
        WidgetCfg(boolean on, int anchor, int x, int y, int style) { this.on = on; this.anchor = anchor; this.x = x; this.y = y; this.style = style; }
    }

    public boolean enabled = true;
    public int accent = ACCENTS[0];
    public float background = 0.55f;
    public boolean shadow = true;
    public boolean animations = true;
    public boolean hideMusicWhenIdle = false;
    public String theme = "just";
    /** jasny panel edytora */
    public boolean editorLight = false;
    /** przyciąganie do krawędzi, środka ekranu i innych widżetów przy przeciąganiu */
    public boolean snap = true;
    /** przycisk JustHUD w menu pauzy */
    public boolean pauseButton = true;
    /** pozycja panelu edytora (lewy górny róg; -1 = na środku) */
    public int panelX = -1, panelY = -1;

    // ---------- celownik ----------
    public boolean crosshair = false;
    /** 0 krzyż, 1 krzyż z kropką, 2 kropka, 3 okrąg, 4 okrąg z kropką, 5 T, 6 nawiasy, 7 X, 8 plus pełny */
    public int chStyle = 0;
    public int chSize = 5;
    public int chGap = 2;
    public int chThick = 1;
    public int chColor = 0xFFFFFFFF;
    public boolean chOutline = true;
    /** inny kolor, gdy celujesz w stworzenie */
    public boolean chEntity = true;
    public int chEntityColor = 0xFFFF3D5E;
    /** wskaźnik ładowania ataku pod celownikiem */
    public boolean chCooldown = true;
    /** krycie celownika 0..1 */
    public float chOpacity = 1f;
    /** kropka na środku przy każdym kształcie */
    public boolean chDot = false;
    public int chDotSize = 1;
    /** grubość obrysu (w połówkach piksela GUI) i jego kolor (0 = półprzezroczysta czerń) */
    public int chOutlineThick = 2;
    public int chOutlineColor = 0;
    /** tęczowy celownik */
    public boolean chChroma = false;
    /** rozszerza się przy ruchu */
    public boolean chDynamic = false;
    /** widoczny także w trzeciej osobie */
    public boolean chThirdPerson = false;
    public int editorKey = com.mojang.blaze3d.platform.InputConstants.KEY_J;
    public int playPauseKey = -1;
    public int nextKey = -1;
    public int prevKey = -1;
    public int volUpKey = -1;
    public int volDownKey = -1;
    public Map<String, WidgetCfg> widgets = new LinkedHashMap<>();

    static Config defaults() {
        Config c = new Config();
        // domyślnie z dala od powiadomień (prawy górny róg), paska bossa (środek u góry) i czatu (lewy dół)
        c.widgets.put("music", new WidgetCfg(true, 0, 6, 6, 0));
        c.widgets.put("coords", new WidgetCfg(true, 0, 6, 60, 0));
        c.widgets.put("effects", new WidgetCfg(true, 0, 6, 104, 0));
        c.widgets.put("armor", new WidgetCfg(true, 5, -6, 0, 0));
        c.widgets.put("ammo", new WidgetCfg(true, 7, 150, -4, 0));
        c.widgets.put("speed", new WidgetCfg(false, 8, -6, -6, 0));
        c.widgets.put("fps", new WidgetCfg(false, 2, -6, 6, 0));
        c.widgets.put("clock", new WidgetCfg(false, 1, 0, 6, 0));
        c.widgets.put("compass", new WidgetCfg(false, 1, 0, 24, 0));
        c.widgets.put("ping", new WidgetCfg(false, 2, -6, 24, 0));
        c.widgets.put("keystrokes", new WidgetCfg(false, 6, 6, -40, 0));
        c.widgets.put("cps", new WidgetCfg(false, 6, 6, -24, 0));
        c.widgets.put("memory", new WidgetCfg(false, 2, -6, 42, 0));
        c.widgets.put("server", new WidgetCfg(false, 2, -6, 60, 0));
        c.widgets.put("food", new WidgetCfg(false, 8, -6, -24, 0));
        c.widgets.put("session", new WidgetCfg(false, 2, -6, 78, 0));
        return c;
    }

    public WidgetCfg widget(String id) {
        WidgetCfg w = widgets.get(id);
        if (w == null) {
            w = defaults().widgets.getOrDefault(id, new WidgetCfg());
            widgets.put(id, w);
        }
        return w;
    }

    // ---------- zapis / odczyt ----------
    /**
     * Wspólne ustawienia dla wszystkich instancji (i między reinstalacjami): plik poza folderem gry.
     * false = ta instancja ma własne ustawienia (tylko config/justhud.json).
     */
    public boolean shared = true;
    /** klawisze zapisane nazwami („key.keyboard.j”) – kody liczbowe różnią się między wersjami (26.x ma inne) */
    public Map<String, String> keyNames = new LinkedHashMap<>();
    /** kod klawisza J w wersji, która zapisała plik – po nim poznajemy, czy kody liczbowe pasują do tej wersji */
    public int keyBase;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file;

    /** Plik wspólny: Windows %APPDATA%\\JustHUD, macOS ~/Library/Application Support/JustHUD, Linux ~/.config/justhud. */
    static Path sharedFile() {
        String override = System.getProperty("justhud.sharedConfig");
        if (override != null && !override.isEmpty()) return java.nio.file.Paths.get(override);
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", ".");
        Path dir;
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            dir = appData != null ? java.nio.file.Paths.get(appData, "JustHUD") : java.nio.file.Paths.get(home, "AppData", "Roaming", "JustHUD");
        } else if (os.contains("mac")) {
            dir = java.nio.file.Paths.get(home, "Library", "Application Support", "JustHUD");
        } else {
            String xdg = System.getenv("XDG_CONFIG_HOME");
            dir = xdg != null && !xdg.isEmpty() ? java.nio.file.Paths.get(xdg, "justhud") : java.nio.file.Paths.get(home, ".config", "justhud");
        }
        return dir.resolve("justhud.json");
    }

    private static Config read(Path f) {
        try {
            if (!Files.exists(f)) return null;
            Config c = GSON.fromJson(new String(Files.readAllBytes(f), StandardCharsets.UTF_8), Config.class);
            if (c == null) return null;
            Config d = defaults();
            if (c.widgets == null) c.widgets = new LinkedHashMap<>();
            if (c.theme == null) c.theme = "just";
            if (c.keyNames == null) c.keyNames = new LinkedHashMap<>();
            for (WidgetCfg w : c.widgets.values()) if (w != null) { if (w.theme == null) w.theme = ""; if (w.opts == null) w.opts = new LinkedHashMap<>(); }
            for (Map.Entry<String, WidgetCfg> e : d.widgets.entrySet()) c.widgets.putIfAbsent(e.getKey(), e.getValue());
            return c;
        } catch (Exception e) {
            JustHud.LOG("Nie udało się wczytać " + f + ": " + e);
            return null;
        }
    }

    static Config load(Path gameDir) {
        file = gameDir.resolve("config").resolve("justhud.json");
        Config local = read(file);
        Config c;
        if (local != null && !local.shared) {
            c = local;                                   // ta instancja ma własne ustawienia
        } else {
            Config global = read(sharedFile());
            if (global != null) { c = global; c.shared = true; }
            else if (local != null) { c = local; c.shared = true; c.save(); JustHud.LOG("ustawienia przeniesione do pliku wspólnego " + sharedFile()); }
            else c = defaults();
        }
        c.applyKeyNames();
        JustHud.LOG("ustawienia: " + (c.shared ? "wspólne " + sharedFile() : "tylko ta instancja " + file) + ", motyw " + c.theme
                + ", klawisz edytora " + JustHud.keyNameOf(c.editorKey) + " (" + c.editorKey + ")");
        return c;
    }

    private static final String[] KEY_IDS = { "editor", "playPause", "next", "prev", "volUp", "volDown" };

    private int[] keys() { return new int[] { editorKey, playPauseKey, nextKey, prevKey, volUpKey, volDownKey }; }

    private void setKey(int i, int v) {
        switch (i) {
            case 0: editorKey = v; break;
            case 1: playPauseKey = v; break;
            case 2: nextKey = v; break;
            case 3: prevKey = v; break;
            case 4: volUpKey = v; break;
            default: volDownKey = v; break;
        }
    }

    /** Nazwy klawiszy → kody tej wersji gry (plik mógł zapisać inny Minecraft). */
    private void applyKeyNames() {
        int here = com.mojang.blaze3d.platform.InputConstants.KEY_J;
        boolean foreign = keyBase != 0 && keyBase != here;   // plik zapisany przez wersję z innymi kodami klawiszy
        for (int i = 0; i < KEY_IDS.length; i++) {
            String n = keyNames == null ? null : keyNames.get(KEY_IDS[i]);
            if (n != null && n.isEmpty()) { setKey(i, -1); continue; }
            int k = n == null ? -1 : JustHud.keyByName(n);
            if (k > 0) setKey(i, k);
            else if (foreign) setKey(i, i == 0 ? here : -1);  // nieprzetłumaczalny kod z innej wersji – domyślny
        }
        keyBase = here;
    }

    private void storeKeyNames() {
        if (keyNames == null) keyNames = new LinkedHashMap<>();
        int[] k = keys();
        for (int i = 0; i < KEY_IDS.length; i++) keyNames.put(KEY_IDS[i], k[i] > 0 ? JustHud.keyNameOf(k[i]) : "");
        keyBase = com.mojang.blaze3d.platform.InputConstants.KEY_J;
    }

    private static void write(Path f, String json) throws Exception {
        Files.createDirectories(f.getParent());
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
        Files.write(tmp, json.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    void save() {
        if (file == null) return;
        storeKeyNames();
        String json = GSON.toJson(this);
        try {
            write(file, json);                                   // kopia w instancji (zawsze)
        } catch (Exception e) {
            JustHud.LOG("Nie udało się zapisać ustawień: " + e);
        }
        if (shared) {
            try {
                write(sharedFile(), json);                       // wspólne dla wszystkich instancji
            } catch (Exception e) {
                JustHud.LOG("Nie udało się zapisać wspólnych ustawień " + sharedFile() + ": " + e);
            }
        }
    }
}
