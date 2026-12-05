package pl.justminecraft.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * JustHUD – widżety JustMusic i Minecrafta (wytrzymałość zbroi, współrzędne, FPS, zegar).
 * Dokładany automatycznie przez launcher JustMinecraft. Edytor w grze: klawisz J (zmienisz w edytorze).
 */
public final class JustHud {
    public static final String ID = "justhud";
    private static Config config;
    private static boolean started;

    public static void LOG(String s) { System.out.println("[JustHUD] " + s); }

    /** Wywoływane przez loader przy starcie klienta (wczytanie ustawień jest leniwe). */
    public static void init() {
        LOG("start");
    }

    public static Config config() {
        if (config == null) config = Config.load(Minecraft.getInstance().gameDirectory.toPath());
        return config;
    }

    public static void save() { config().save(); }

    private static void ensureStarted() {
        if (started) return;
        started = true;
        config();
        Music.start();
    }

    // ---------- FPS (liczony z klatek HUD) ----------
    private static int frames, fps;
    private static long fpsAt = Anim.now();

    public static int fps() { return fps; }

    private static void countFrame() {
        frames++;
        long n = Anim.now();
        if (n - fpsAt >= 1000) { fps = Math.round(frames * 1000f / (n - fpsAt)); frames = 0; fpsAt = n; }
    }

    public static long dayTime() {
        Minecraft mc = Minecraft.getInstance();
        //#if MC >= 26.1
        return mc.level == null ? 6000 : mc.level.getDefaultClockTime();
        //#else
        return mc.level == null ? 6000 : mc.level.getDayTime();
        //#endif
    }

    // ---------- HUD ----------
    public static void renderHud(GuiGraphics graphics) {
        ensureStarted();
        countFrame();
        Minecraft mc = Minecraft.getInstance();
        if (!config().enabled || hudHidden(mc) || screen(mc) instanceof EditorScreen) return;
        if (mc.player == null) return;
        Widgets.Clicks.poll();
        Gfx g = new Gfx(graphics);
        Crosshair.renderHud(g);
        Widgets.reset(g);
        Bench.frame(g);
        for (Widgets.Widget w : Widgets.ALL) {
            Config.WidgetCfg c = w.cfg();
            if (!c.on) continue;
            drawWidget(g, w, false);
        }
        Widgets.reset(g);
    }

    /** Otwiera edytor (klawisz, przycisk w menu pauzy). */
    public static void openEditor() {
        ensureStarted();
        setScreen(Minecraft.getInstance(), new EditorScreen());
    }

    /** Przycisk „JustHUD” do menu pauzy (dodawany przez mixin / zdarzenie loadera); null = wyłączony. */
    public static net.minecraft.client.gui.components.Button pauseButton(int screenWidth, int screenHeight) {
        try {
            if (!config().enabled || !config().pauseButton) return null;
        } catch (Throwable e) {
            return null;
        }
        return net.minecraft.client.gui.components.Button.builder(net.minecraft.network.chat.Component.literal("✎ JustHUD"), b -> openEditor())
                .bounds(6, 6, 76, 20).build();
    }

    /** Numer przycisku myszy: 0 lewy, 1 prawy, 2 środkowy (w 26.x Mojang numeruje od 1). */
    static int button(int raw) {
        //#if MC >= 26.1
        if (raw == InputConstants.MOUSE_BUTTON_LEFT) return 0;
        if (raw == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
        if (raw == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
        return raw + 10;
        //#else
        return raw;
        //#endif
    }

    static final java.util.Map<String, int[]> lastSizes = new java.util.HashMap<>(), lastRects = new java.util.HashMap<>();

    /** Rysuje widżet w jego miejscu; zwraca prostokąt {x, y, w, h} na ekranie (albo null). */
    static int[] drawWidget(Gfx g, Widgets.Widget w, boolean preview) {
        int[] sz;
        try {
            Widgets.begin(w, g);
            sz = w.size(g, preview);
        } catch (Throwable e) {
            LOG("Błąd widżetu " + w.id + ": " + e);
            return null;
        }
        if (sz == null) return null;
        Config.WidgetCfg c = w.cfg();
        int[] r = place(c, sz[0], sz[1], g.screenW(), g.screenH());
        lastSizes.put(w.id, sz);
        lastRects.put(w.id, r);
        g.push(r[0], r[1], c.scale);
        try {
            Widgets.begin(w, g);
            w.render(g, sz[0], sz[1], preview);
        } catch (Throwable e) {
            LOG("Błąd widżetu " + w.id + ": " + e);
        } finally {
            g.pop();
        }
        return r;
    }

    /** Podgląd widżetu wpasowany w prostokąt (karty na liście widżetów). */
    static void drawWidgetAt(Gfx g, Widgets.Widget w, int x, int y, int maxW, int maxH) {
        int[] sz;
        try {
            Widgets.begin(w, g);
            sz = w.size(g, true);
        } catch (Throwable e) {
            sz = null;
        }
        if (sz == null || sz[0] <= 0 || sz[1] <= 0) {
            String s = w.name();
            g.small(g.fit(s, Math.round(maxW / 0.75f)), x + (maxW - Math.min(maxW, g.smallWidth(s))) / 2f, y + maxH / 2f - 3, 0xFF8B91A3);
            return;
        }
        float s = Math.min(1.25f, Math.min(maxW / (float) sz[0], maxH / (float) sz[1]));
        float dx = x + (maxW - sz[0] * s) / 2f, dy = y + (maxH - sz[1] * s) / 2f;
        g.push(dx, dy, s);
        try {
            Widgets.begin(w, g);
            w.render(g, sz[0], sz[1], true);
        } catch (Throwable e) {
            LOG("Błąd podglądu " + w.id + ": " + e);
        } finally {
            g.pop();
        }
    }

    /** Pozycja z kotwicy (siatka 3×3) i przesunięcia; widżet nie wychodzi poza ekran. */
    static int[] place(Config.WidgetCfg c, int w, int h, int sw, int sh) {
        int W = Math.round(w * c.scale), H = Math.round(h * c.scale);
        int col = c.anchor % 3, row = c.anchor / 3;
        int x = (col == 0 ? 0 : col == 1 ? (sw - W) / 2 : sw - W) + c.x;
        int y = (row == 0 ? 0 : row == 1 ? (sh - H) / 2 : sh - H) + c.y;
        x = Math.max(0, Math.min(sw - W, x));
        y = Math.max(0, Math.min(sh - H, y));
        return new int[] { x, y, W, H };
    }

    // ---------- klawisze (bez rejestracji w opcjach – działa tak samo na każdym loaderze) ----------
    private static final boolean[] wasDown = new boolean[6];

    // test automatyczny: -Djusthud.selftest=1 otwiera edytor na ekranie tytułowym i po kilku sekundach zamyka grę
    private static long selftestAt = 0;
    private static boolean selftestShot, worldShot;
    private static long worldSince;

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (Boolean.getBoolean("justhud.selftest")) {
            if (selftestAt == 0 && screen(mc) instanceof net.minecraft.client.gui.screens.TitleScreen) {
                selftestAt = Anim.now();
                // -Djusthud.selftestTab=1 / -Djusthud.selftestTheme=light – do zrzutów nowych zakładek i motywów
                EditorScreen.tab = Integer.getInteger("justhud.selftestTab", 0);
                String th = System.getProperty("justhud.selftestTheme");
                if (th != null) config().theme = th;
                if (Boolean.getBoolean("justhud.selftestLight")) config().editorLight = true;
                openEditor();
                // -Djusthud.selftestMods=all albo =<id widżetu> – lista widżetów / opcje
                String mods = System.getProperty("justhud.selftestMods");
                if (mods != null) {
                    for (String id : new String[] { "keystrokes", "cps", "fps", "clock" }) config().widget(id).on = true;
                    setScreen(mc, new ModsScreen(screen(mc), mods.equals("all") ? null : mods));
                }
                save(); // test zapisu (także do pliku wspólnego)
                LOG("selftest: edytor otwarty");
            } else if (selftestAt > 0 && !selftestShot && Anim.now() - selftestAt > 4000) {
                selftestShot = true;
                //#if MC < 26.3
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), msg -> LOG("selftest: zrzut " + msg.getString()));
                //#endif
            } else if (selftestAt > 0 && Anim.now() - selftestAt > Long.getLong("justhud.selftestMs", 12000L)) {
                LOG("selftest: OK – zamykam grę");
                mc.stop();
            }
        }
        ensureStarted();
        Presence.tick(mc);
        if (mc.player == null) { worldSince = 0; return; }
        // test: -Djusthud.worldshot=true robi zrzut ekranu z widżetami po 8 s w świecie
        if (Boolean.getBoolean("justhud.worldshot") && !worldShot) {
            if (worldSince == 0) worldSince = Anim.now();
            else if (Anim.now() - worldSince > 8000) {
                worldShot = true;
                //#if MC < 26.3
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), msg -> LOG("worldshot: " + msg.getString()));
                //#endif
            }
        }
        ensureStarted();
        Config c = config();
        int[] keys = { c.editorKey, c.playPauseKey, c.nextKey, c.prevKey, c.volUpKey, c.volDownKey };
        boolean free = screen(mc) == null;
        for (int i = 0; i < keys.length; i++) {
            // stan klawisza śledzimy zawsze (także przy otwartym ekranie) – inaczej J zamykające edytor
            // od razu otwierało go ponownie, bo po zamknięciu klawisz wciąż był wciśnięty
            boolean down = keys[i] > 0 && isDown(keys[i]);
            if (down && !wasDown[i] && free) {
                switch (i) {
                    case 0: openEditor(); break;
                    case 1: Music.command("toggle"); break;
                    case 2: Music.command("next"); break;
                    case 3: Music.command("prev"); break;
                    case 4: Music.volumeStep(0.1); break;
                    case 5: Music.volumeStep(-0.1); break;
                    default: break;
                }
            }
            wasDown[i] = down;
        }
    }

    public static net.minecraft.client.gui.screens.Screen screen(Minecraft mc) {
        //#if MC >= 26.3
        return mc.gui.screen();
        //#else
        return mc.screen;
        //#endif
    }

    static void setScreen(Minecraft mc, net.minecraft.client.gui.screens.Screen s) {
        //#if MC >= 26.3
        mc.gui.setScreen(s);
        //#else
        mc.setScreen(s);
        //#endif
    }

    static boolean hudHidden(Minecraft mc) {
        //#if MC >= 26.3
        return mc.gui.hud.isHidden();
        //#else
        return mc.options.hideGui;
        //#endif
    }

    /** Nazwa klawisza niezależna od wersji, np. „key.keyboard.j”. */
    static String keyNameOf(int key) {
        try {
            //#if MC >= 26.3
            return InputConstants.Type.KEYBOARD.getOrCreate(key).getName();
            //#else
            return InputConstants.Type.KEYSYM.getOrCreate(key).getName();
            //#endif
        } catch (Throwable e) {
            return "";
        }
    }

    /** Kod klawisza w tej wersji gry z nazwy; -1 = nieznany. */
    static int keyByName(String name) {
        try {
            return InputConstants.getKey(name).getValue();
        } catch (Throwable e) {
            return -1;
        }
    }

    static boolean isDown(int key) {
        //#if MC >= 26.3
        return InputConstants.isKeyDown(key);
        //#elif MC >= 1.21.9
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
        //#else
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);
        //#endif
    }

    private JustHud() {}
}
