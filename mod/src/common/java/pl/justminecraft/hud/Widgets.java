package pl.justminecraft.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Widżety HUD w stylu JustMusic: zaokrąglone ciemne karty z cienkim obramowaniem, okładka w gradiencie Just,
 * cienkie paski postępu, małe szare podpisy. Każdy widżet zna swój rozmiar (do kotwiczenia) i rysuje się od (0,0).
 */
public final class Widgets {
    // kolory zależą od motywu widżetu – ustawia je begin() przed rysowaniem każdego widżetu
    public static int TEXT = 0xFFEEF0F6, DIM = 0xFF8B91A3, GOOD = 0xFF4ADE80, WARN = 0xFFFACC15, BAD = 0xFFFF3D5E;
    public static final int PINK = 0xFFF0509F;
    static int TRACK = 0x33FFFFFF;
    static Theme theme = Theme.ALL.get(0);
    static float bgAlpha = 0.55f;
    static Config.WidgetCfg cur = new Config.WidgetCfg();
    static final int R = 4; // promień kart (jak --radius-sm w JustMusic)

    /** Motyw i kolory dla widżetu (globalne albo jego własne). */
    static void begin(Widget w, Gfx g) {
        Config c = JustHud.config();
        Config.WidgetCfg wc = w.cfg();
        cur = wc;
        theme = Theme.get(wc.theme == null || wc.theme.isEmpty() ? c.theme : wc.theme);
        bgAlpha = wc.background >= 0 ? wc.background : c.background;
        boolean lightBg = wc.bgColor != 0 ? lum(wc.bgColor) > 0.6f && bgAlpha >= 0.2f : theme.light && theme.bgMul > 0.5f && bgAlpha >= 0.2f;
        boolean darkCustom = wc.bgColor != 0 && !lightBg;
        TEXT = wc.textColor != 0 ? wc.textColor : darkCustom ? 0xFFFFFFFF : wc.bgColor != 0 ? 0xFF15171D : lightBg || !theme.light ? theme.text : 0xFFFFFFFF;
        DIM = wc.textColor != 0 ? (0xB0 << 24) | (wc.textColor & 0xFFFFFF) : darkCustom ? 0xFFC9CDD8 : wc.bgColor != 0 ? 0xFF5E6475 : lightBg || !theme.light ? theme.dim : 0xFFD8DCE6;
        GOOD = lightBg ? 0xFF16A34A : 0xFF4ADE80;
        WARN = lightBg ? 0xFFCA8A04 : 0xFFFACC15;
        BAD = lightBg ? 0xFFE11D48 : 0xFFFF3D5E;
        TRACK = lightBg ? 0x26000000 : 0x33FFFFFF;
        g.shadow = wc.shadow == 1 || (wc.shadow < 0 && c.shadow && (theme.shadow || !lightBg));
        g.alpha = Math.max(0.1f, Math.min(1f, wc.opacity <= 0 ? 1f : wc.opacity));
        g.upper = wc.upper;
        g.chroma = wc.chroma;
    }

    /** Akcent widżetu: własny albo globalny. */
    static int acc() { return cur.accent != 0 ? cur.accent : JustHud.config().accent; }

    static float lum(int rgb) {
        return (0.299f * ((rgb >> 16) & 255) + 0.587f * ((rgb >> 8) & 255) + 0.114f * (rgb & 255)) / 255f;
    }

    /** Tekst w nawiasach, gdy widżet ma włączone „[ ]”. */
    static String br(String s) { return cur.brackets ? "[" + s + "]" : s; }

    // ---------- opcje widżetów ----------
    public static final int CAT_MUSIC = 0, CAT_PVP = 1, CAT_INFO = 2, CAT_PLAYER = 3;

    public static String categoryName(int c) {
        switch (c) {
            case CAT_MUSIC: return T.t("Muzyka", "Music");
            case CAT_PVP: return "PvP";
            case CAT_INFO: return T.t("Informacje", "Info");
            default: return T.t("Gracz", "Player");
        }
    }

    /** Opcja własna widżetu: przełącznik (values == null) albo wybór z listy. */
    public static final class Opt {
        public final String key, pl, en;
        public final String[] vpl, ven;
        public final int def;
        Opt(String key, String pl, String en, int def, String[] vpl, String[] ven) { this.key = key; this.pl = pl; this.en = en; this.def = def; this.vpl = vpl; this.ven = ven; }
        public String name() { return T.t(pl, en); }
        public boolean isBool() { return vpl == null; }
        public int count() { return vpl == null ? 2 : vpl.length; }
        public String value(int v) { return vpl == null ? (v != 0 ? T.t("tak", "on") : T.t("nie", "off")) : T.t(vpl[Math.floorMod(v, vpl.length)], ven[Math.floorMod(v, ven.length)]); }
    }

    static Opt bool(String key, String pl, String en, boolean def) { return new Opt(key, pl, en, def ? 1 : 0, null, null); }

    static Opt choice(String key, String pl, String en, int def, String[] vpl, String[] ven) { return new Opt(key, pl, en, def, vpl, ven); }

    /** Kolory panelu edytora i innych miejsc poza widżetami. */
    static void reset(Gfx g) {
        TEXT = 0xFFEEF0F6; DIM = 0xFF8B91A3; GOOD = 0xFF4ADE80; WARN = 0xFFFACC15; BAD = 0xFFFF3D5E; TRACK = 0x33FFFFFF;
        theme = Theme.ALL.get(0);
        cur = new Config.WidgetCfg();
        g.shadow = JustHud.config().shadow;
        g.alpha = 1f;
        g.upper = false;
        g.chroma = false;
    }

    public abstract static class Widget {
        public final String id;
        protected Widget(String id) { this.id = id; }
        public abstract String name();
        public int styles() { return 1; }
        public String styleName(int style) { return ""; }
        /** null = nic do pokazania (widżet jest ukryty poza edytorem) */
        public abstract int[] size(Gfx g, boolean preview);
        public abstract void render(Gfx g, int w, int h, boolean preview);
        public Config.WidgetCfg cfg() { return JustHud.config().widget(id); }
        public int category() { return CAT_INFO; }
        public String description() { return ""; }
        public List<Opt> options() { return java.util.Collections.emptyList(); }
        protected boolean flag(String key, boolean def) { return cfg().flag(key, def); }
        protected int opt(String key, int def) { return cfg().opt(key, def); }
    }

    public static final List<Widget> ALL = Arrays.asList(new MusicW(), new ArmorW(), new EffectsW(), new AmmoW(), new KeystrokesW(), new CpsW(), new CoordsW(), new CompassW(),
            new FpsW(), new PingW(), new ClockW(), new SessionW(), new ServerW(), new MemoryW(), new SpeedW(), new FoodW());

    public static Widget byId(String id) {
        for (Widget w : ALL) if (w.id.equals(id)) return w;
        return null;
    }

    // ---------- wygląd kart ----------
    static void card(Gfx g, int w, int h) { card(g, w, h, R); }

    static void card(Gfx g, int w, int h, int r) {
        Theme t = theme;
        int acc = acc();
        Config.WidgetCfg wc = cur;
        int tr = wc.radius >= 0 ? wc.radius : t.radius;
        int rr = tr < 0 ? r : tr >= 99 ? Math.min(w, h) / 2 : tr;
        if (wc.cardShadow) {
            g.round(1, 2, w, h, rr, 0x30000000);
            g.round(0, 1, w + 1, h + 1, rr, 0x22000000);
        }
        if (wc.bgColor != 0) {
            if (bgAlpha > 0) g.round(0, 0, w, h, rr, (Math.round(bgAlpha * 255) << 24) | (wc.bgColor & 0xFFFFFF));
        } else if (t.fill && bgAlpha > 0 && t.bgMul > 0) g.round(0, 0, w, h, rr, t.bgColor(bgAlpha, acc));
        boolean border = wc.border >= 0 ? wc.border == 1 : t.border != 0 && (bgAlpha > 0 || !t.fill);
        if (border) {
            int bc = wc.borderColor != 0 ? wc.borderColor : t.border != 0 ? t.borderColor(Math.max(bgAlpha, 0.6f), acc) : acc;
            g.roundBorder(0, 0, w, h, rr, bc);
        }
        if (t.bar) g.fill(0, rr > 0 ? rr : 0, 2, h - (rr > 0 ? rr : 0), acc);
    }

    /** Cienki pasek postępu jak w odtwarzaczu JustMusic. */
    static void bar(Gfx g, int x, int y, int w, float p, int color) {
        g.round(x, y, w, 2, 1, TRACK);
        int fw = Math.round(w * Math.max(0, Math.min(1, p)));
        if (fw > 0) g.round(x, y, fw, 2, 1, color);
    }

    static String time(double s) {
        if (s < 0 || Double.isNaN(s)) s = 0;
        int t = (int) s;
        return t / 60 + ":" + String.format("%02d", t % 60);
    }

    static int accent() { return theme.bg == -1 ? 0xFFFFFFFF : acc(); }

    static ItemStack stack(Item item) {
        try { return new ItemStack(item); } catch (Throwable e) { return null; }
    }

    // ---------- JustMusic: teraz gra ----------
    static final class MusicW extends Widget {
        String lastKey = null;
        long changedAt = 0;
        float shownProgress = 0, shownVolume = 1;
        long lastFrame = Anim.now();

        MusicW() { super("music"); }
        public int category() { return CAT_MUSIC; }
        public String description() { return T.t("Co gra w JustMusic", "What JustMusic is playing"); }
        public List<Opt> options() { return Arrays.asList(bool("bar", "Pasek postępu", "Progress bar", true), bool("eq", "Animowany korektor", "Animated equalizer", true), bool("times", "Czasy utworu", "Track times", true)); }
        public String name() { return T.t("Muzyka (JustMusic)", "Music (JustMusic)"); }
        public int styles() { return 2; }
        public String styleName(int s) { return s == 0 ? T.t("karta", "card") : T.t("kompaktowy", "compact"); }

        public int[] size(Gfx g, boolean preview) {
            Music.State st = Music.state();
            if (!preview && !st.hasTrack() && (JustHud.config().hideMusicWhenIdle || !st.launcher)) return null;
            return cfg().style == 1 ? new int[] { 156, 22 } : new int[] { 184, 48 };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            Music.State st = Music.state();
            boolean sample = preview && !st.hasTrack();
            String title = sample ? "Never Gonna Give You Up" : st.hasTrack() ? st.title : "JustMusic";
            String artist = sample ? "Rick Astley" : st.hasTrack() ? (st.artist == null ? "" : st.artist)
                    : !st.launcher ? T.t("uruchom launcher JustMinecraft", "start JustMinecraft launcher")
                    : !st.connected ? T.t("włącz JustMusic", "start JustMusic") : T.t("nic nie gra", "nothing playing");
            boolean playing = sample || st.playing;
            String key = title + "|" + artist;
            if (!key.equals(lastKey)) { if (lastKey != null) changedAt = Anim.now(); lastKey = key; }
            long nowMs = Anim.now();
            float dt = Math.min(0.1f, (nowMs - lastFrame) / 1000f);
            lastFrame = nowMs;
            boolean compact = cfg().style == 1;

            card(g, w, h, compact ? 3 : R);
            int sq = compact ? 14 : 34, pad = compact ? 4 : 7;

            // okładka: gradient Just + korektor; przy zmianie utworu „wskakuje” (npcover z JustMusic)
            float pop = Anim.spring(Anim.progress(changedAt, 420));
            float s = changedAt == 0 ? 1 : 0.82f + 0.18f * pop;
            g.push(pad + sq / 2f, pad + sq / 2f, s);
            int half = sq / 2;
            g.round(-half, -half, sq, sq, compact ? 2 : 3, accent());
            g.gradient(-half + 1, -half + (compact ? 1 : 2), half - 1, half - (compact ? 1 : 2), 0x00000000, (0xB0 << 24) | (PINK & 0xFFFFFF));
            int bars = 4, bw = compact ? 2 : 3, gap = compact ? 1 : 2;
            int total = bars * bw + (bars - 1) * gap;
            double tt = nowMs / 1000.0;
            int base = half - (compact ? 3 : 7), maxH = sq - (compact ? 6 : 14);
            for (int i = 0; i < bars; i++) {
                float k = playing && JustHud.config().animations && flag("eq", true) ? (float) (0.5 + 0.5 * Math.sin(tt * (2 * Math.PI / 0.9) + i * 1.3)) : (i % 2 == 0 ? 0.3f : 0.5f);
                int bh = Math.max(2, Math.round(2 + (maxH - 2) * k));
                int bx = -total / 2 + i * (bw + gap);
                g.fill(bx, base - bh, bx + bw, base, 0xF2FFFFFF);
            }
            g.pop();

            // tekst wjeżdża z lewej (nptext)
            float tp = changedAt == 0 ? 1 : Anim.easeOut(Anim.progress(changedAt + 60, 360));
            float oldAlpha = g.alpha;
            g.alpha = oldAlpha * tp;
            int tx = pad + sq + 7 - Math.round(10 * (1 - tp));
            int tw = w - tx - (playing ? 7 : 16);
            boolean vol = nowMs - Music.volumeShownAt() < 1600 && Music.volumeShownAt() > 0;
            shownVolume = Anim.approach(shownVolume, (float) st.volume, 14f, dt);
            if (compact) {
                g.text(g.fit(vol ? T.t("Głośność ", "Volume ") + Math.round(st.volume * 100) + "%" : title + (artist.isEmpty() ? "" : " · " + artist), tw), tx, 7, TEXT);
            } else {
                g.text(g.fit(title, tw), tx, 8, TEXT);
                if (vol) {
                    g.small(T.t("Głośność ", "Volume ") + Math.round(st.volume * 100) + "%", tx, 20, DIM);
                } else g.text(g.fit(artist, tw), tx, 19, DIM);
            }
            g.alpha = oldAlpha;

            // pasek postępu + czasy (jak w odtwarzaczu JustMusic)
            double dur = sample ? 213 : st.duration;
            double pos = sample ? 77 + (nowMs / 1000.0) % 100 : st.position();
            float target = vol ? shownVolume : dur > 0 ? (float) Math.min(1, pos / dur) : 0;
            shownProgress = Math.abs(target - shownProgress) > 0.25f ? target : Anim.approach(shownProgress, target, 8f, dt);
            boolean showBar = flag("bar", true) || vol;
            if (!showBar) { /* bez paska */ }
            else if (compact) {
                if (dur > 0 || vol) bar(g, tx, h - 4, w - tx - 5, shownProgress, vol ? 0xFFFFFFFF : accent());
            } else if (dur > 0 || vol) {
                int bx = tx, bw2 = w - tx - 8;
                bar(g, bx, 32, bw2, shownProgress, vol ? 0xFFFFFFFF : accent());
                if (!vol && flag("times", true)) {
                    g.small(time(pos), bx, 37, DIM);
                    String d = time(dur);
                    g.small(d, bx + bw2 - g.smallWidth(d), 37, DIM);
                }
            }
            if (!playing && st.hasTrack()) {
                int px = w - 10, py = compact ? 7 : 8;
                g.fill(px, py, px + 2, py + 7, DIM);
                g.fill(px + 4, py, px + 6, py + 7, DIM);
            }
        }
    }

    // ---------- zbroja i przedmioty w rękach ----------
    static final class ArmorW extends Widget {
        ArmorW() { super("armor"); }
        public int category() { return CAT_PVP; }
        public String description() { return T.t("Wytrzymałość zbroi i narzędzi", "Armor and tool durability"); }
        public List<Opt> options() { return Arrays.asList(bool("hands", "Przedmioty w rękach", "Held items", true), bool("bars", "Paski wytrzymałości", "Durability bars", true)); }
        public String name() { return T.t("Wytrzymałość zbroi", "Armor durability"); }
        public int styles() { return 3; }
        public String styleName(int s) { return s == 0 ? T.t("procenty", "percent") : s == 1 ? T.t("wartości", "values") : T.t("poziomo", "horizontal"); }

        List<ItemStack> items(boolean preview) {
            List<ItemStack> out = new ArrayList<>();
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
                    ItemStack s = p.getItemBySlot(slot);
                    if (!s.isEmpty()) out.add(s);
                }
                if (flag("hands", true) && p.getMainHandItem().isDamageableItem()) out.add(p.getMainHandItem());
                if (flag("hands", true) && p.getOffhandItem().isDamageableItem()) out.add(p.getOffhandItem());
            }
            if (out.isEmpty() && preview) {
                // przykład do edytora (bez świata część wersji nie pozwala tworzyć przedmiotów)
                try {
                    out.add(damaged(new ItemStack(Items.DIAMOND_HELMET), 0.15f));
                    out.add(damaged(new ItemStack(Items.DIAMOND_CHESTPLATE), 0.55f));
                    out.add(damaged(new ItemStack(Items.IRON_LEGGINGS), 0.85f));
                    out.add(new ItemStack(Items.NETHERITE_BOOTS));
                } catch (Throwable e) {
                    out.clear();
                }
            }
            return out;
        }

        static ItemStack damaged(ItemStack s, float frac) {
            s.setDamageValue(Math.round(s.getMaxDamage() * frac));
            return s;
        }

        static float frac(ItemStack s) {
            return s.isDamageableItem() ? (s.getMaxDamage() - s.getDamageValue()) / (float) s.getMaxDamage() : 1f;
        }

        static String label(ItemStack s, int style) {
            if (!s.isDamageableItem()) return s.getCount() > 1 ? "×" + s.getCount() : "";
            int left = s.getMaxDamage() - s.getDamageValue();
            return style == 1 ? String.valueOf(left) : Math.round(100f * left / s.getMaxDamage()) + "%";
        }

        static int color(ItemStack s) {
            if (!s.isDamageableItem()) return TEXT;
            float f = frac(s);
            int c = f > 0.5f ? Anim.lerpColor(WARN, GOOD, (f - 0.5f) * 2) : Anim.lerpColor(BAD, WARN, f * 2);
            if (f < 0.1f && JustHud.config().animations) {
                float pulse = (float) (0.55 + 0.45 * Math.sin(Anim.now() / 160.0));
                c = (Math.round(255 * pulse) << 24) | (c & 0xFFFFFF);
            }
            return c;
        }

        public int[] size(Gfx g, boolean preview) {
            List<ItemStack> it = items(preview);
            if (it.isEmpty()) return preview ? new int[] { g.width(name()) + 14, 17 } : null;
            int style = cfg().style;
            if (style == 2) return new int[] { 6 + it.size() * 22, 34 };
            int tw = 26;
            for (ItemStack s : it) tw = Math.max(tw, g.width(label(s, style)));
            return new int[] { 6 + 16 + 5 + tw + 7, 6 + it.size() * 19 };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            List<ItemStack> it = items(preview);
            int style = cfg().style;
            card(g, w, h);
            if (it.isEmpty()) { g.text(name(), 7, 5, DIM); return; }
            for (int i = 0; i < it.size(); i++) {
                ItemStack s = it.get(i);
                if (style == 2) {
                    int x = 6 + i * 22;
                    g.item(s, x + 1, 4);
                    String l = label(s, 0);
                    g.small(l, x + 9 - g.smallWidth(l) / 2f, 22, color(s));
                    if (s.isDamageableItem() && flag("bars", true)) bar(g, x + 1, 29, 16, frac(s), color(s) | 0xFF000000);
                } else {
                    int y = 4 + i * 19;
                    g.item(s, 6, y);
                    int tx = 6 + 16 + 5;
                    g.text(label(s, style), tx, y + 2, color(s));
                    if (s.isDamageableItem() && flag("bars", true)) bar(g, tx, y + 12, w - tx - 7, frac(s), color(s) | 0xFF000000);
                }
            }
        }
    }

    // ---------- efekty mikstur z czasem do końca ----------
    static final class EffectsW extends Widget {
        EffectsW() { super("effects"); }
        public int category() { return CAT_PVP; }
        public String description() { return T.t("Efekty z ikonami i czasem", "Effects with icons and time"); }
        public List<Opt> options() { return Arrays.asList(bool("hideInf", "Ukryj nieskończone", "Hide infinite", false), bool("names", "Nazwy efektów", "Effect names", true),
                bool("time", "Czas do końca", "Time left", true), bool("blink", "Miganie przy końcu", "Blink when ending", true)); }
        public String name() { return T.t("Efekty mikstur", "Potion effects"); }
        public int styles() { return 5; }
        public String styleName(int s) {
            switch (s) {
                case 0: return T.t("ikony + lista", "icons + list");
                case 1: return T.t("kolorowe kropki", "color dots");
                case 2: return T.t("tylko ikony", "icons only");
                case 3: return T.t("z paskiem czasu", "with time bar");
                default: return T.t("ikony w kolumnie", "icon column");
            }
        }

        /** najdłuższy czas widziany dla efektu – do paska czasu */
        final java.util.Map<String, Integer> maxTicks = new java.util.HashMap<>();

        static final class E {
            final String name; final int color; final int ticks; final boolean infinite; final Object icon;
            E(String n, int c, int t, boolean inf, Object icon) { name = n; color = c; ticks = t; infinite = inf; this.icon = icon; }
        }

        List<E> effects(boolean preview) {
            List<E> out = new ArrayList<>();
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                for (MobEffectInstance e : p.getActiveEffects()) {
                    //#if MC >= 1.20.5
                    net.minecraft.world.effect.MobEffect eff = e.getEffect().value();
                    Object icon = e.getEffect();
                    //#else
                    net.minecraft.world.effect.MobEffect eff = e.getEffect();
                    Object icon = eff;
                    //#endif
                    String n = eff.getDisplayName().getString() + (e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "");
                    out.add(new E(n, 0xFF000000 | eff.getColor(), e.getDuration(), e.isInfiniteDuration(), icon));
                }
            }
            if (out.isEmpty() && preview) {
                out.add(sample(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 20 * 95));
                out.add(sample(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 8));
            }
            if (flag("hideInf", false)) out.removeIf(e -> e.infinite);
            for (E e : out) if (!e.infinite) maxTicks.merge(e.name, e.ticks, Math::max);
            return out;
        }

        //#if MC >= 1.20.5
        static E sample(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h, int ticks) {
            return new E(h.value().getDisplayName().getString(), 0xFF000000 | h.value().getColor(), ticks, false, h);
        }
        //#else
        static E sample(net.minecraft.world.effect.MobEffect m, int ticks) {
            return new E(m.getDisplayName().getString(), 0xFF000000 | m.getColor(), ticks, false, m);
        }
        //#endif

        static String roman(int n) { return n >= 1 && n <= 10 ? new String[] { "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X" }[n - 1] : String.valueOf(n); }

        static String left(E e) { return e.infinite ? "∞" : time(e.ticks / 20.0); }

        public int[] size(Gfx g, boolean preview) {
            List<E> l = effects(preview);
            if (l.isEmpty()) return null;
            int style = cfg().style;
            if (style == 2) return new int[] { 6 + l.size() * 22, 30 };
            if (style == 4) return new int[] { 28, 6 + l.size() * 24 };
            int w = 40;
            boolean names = flag("names", true);
            for (E e : l) w = Math.max(w, (names ? g.width(e.name) + 8 : 0) + g.width("88:88"));
            int lead = style == 1 ? 10 : 13;
            int row = style == 3 ? 17 : style == 0 ? 13 : 12;
            return new int[] { w + 10 + lead, 5 + l.size() * row };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h);
            List<E> l = effects(preview);
            int style = cfg().style;
            for (int i = 0; i < l.size(); i++) {
                E e = l.get(i);
                boolean ending = !e.infinite && e.ticks < 200;
                float oldA = g.alpha;
                if (ending && JustHud.config().animations && flag("blink", true)) g.alpha = oldA * (float) (0.55 + 0.45 * Math.sin(Anim.now() / 140.0));
                String t = left(e);
                if (style == 2 || style == 4) {
                    int x = style == 2 ? 6 + i * 22 : 5, y = style == 2 ? 3 : 3 + i * 24;
                    if (!g.effect(e.icon, x + 1, y, 18)) g.round(x + 5, y + 4, 10, 10, 3, e.color);
                    if (flag("time", true)) g.small(t, x + 10 - g.smallWidth(t) / 2f, y + 19, ending ? WARN : DIM);
                } else {
                    int row = style == 3 ? 17 : style == 0 ? 13 : 12;
                    int y = 4 + i * row;
                    int tx;
                    if (style == 1) { g.round(6, y + 1, 6, 6, 2, e.color); tx = 16; }
                    else { if (!g.effect(e.icon, 5, y - 1, 10)) g.round(6, y + 1, 7, 7, 2, e.color); tx = 19; }
                    if (flag("names", true)) g.text(e.name, tx, y, TEXT);
                    if (flag("time", true)) g.text(t, w - 7 - g.width(t), y, ending ? WARN : DIM);
                    if (style == 3 && !e.infinite) {
                        int max = Math.max(e.ticks, maxTicks.getOrDefault(e.name, e.ticks));
                        bar(g, tx, y + 11, w - tx - 7, max > 0 ? e.ticks / (float) max : 0, e.color);
                    }
                }
                g.alpha = oldA;
            }
        }
    }

    // ---------- strzały, totemy i bloki w ręce ----------
    static final class AmmoW extends Widget {
        AmmoW() { super("ammo"); }
        public int category() { return CAT_PVP; }
        public String description() { return T.t("Liczniki przedmiotów", "Item counters"); }
        public List<Opt> options() { return Arrays.asList(bool("arrows", "Strzały", "Arrows", true), bool("totems", "Totemy", "Totems", true), bool("blocks", "Bloki w ręce", "Blocks in hand", true),
                bool("pearls", "Perły Kresu", "Ender pearls", true), bool("gapples", "Złote jabłka", "Golden apples", true), bool("rockets", "Fajerwerki (elytra)", "Firework rockets", false)); }
        public String name() { return T.t("Strzały, totemy, bloki", "Arrows, totems, blocks"); }

        static int count(LocalPlayer p, Item... items) {
            int n = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                for (Item it : items) if (s.getItem() == it) n += s.getCount();
            }
            return n;
        }

        List<Object[]> entries(boolean preview) {
            List<Object[]> out = new ArrayList<>();
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                int arrows = count(p, Items.ARROW, Items.SPECTRAL_ARROW, Items.TIPPED_ARROW);
                Item main = p.getMainHandItem().getItem();
                boolean bow = main == Items.BOW || main == Items.CROSSBOW || p.getOffhandItem().getItem() == Items.BOW || p.getOffhandItem().getItem() == Items.CROSSBOW;
                if ((arrows > 0 || bow) && flag("arrows", true)) out.add(new Object[] { new ItemStack(Items.ARROW), arrows });
                int totems = count(p, Items.TOTEM_OF_UNDYING);
                if (totems > 0 && flag("totems", true)) out.add(new Object[] { new ItemStack(Items.TOTEM_OF_UNDYING), totems });
                int pearls = count(p, Items.ENDER_PEARL);
                if (pearls > 0 && flag("pearls", true)) out.add(new Object[] { new ItemStack(Items.ENDER_PEARL), pearls });
                int gapples = count(p, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE);
                if (gapples > 0 && flag("gapples", true)) out.add(new Object[] { new ItemStack(Items.GOLDEN_APPLE), gapples });
                int rockets = count(p, Items.FIREWORK_ROCKET);
                if (rockets > 0 && flag("rockets", false)) out.add(new Object[] { new ItemStack(Items.FIREWORK_ROCKET), rockets });
                if (main instanceof BlockItem && flag("blocks", true)) out.add(new Object[] { new ItemStack(main), count(p, main) });
            }
            if (out.isEmpty() && preview) {
                ItemStack a = stack(Items.ARROW), t = stack(Items.TOTEM_OF_UNDYING);
                if (a != null) out.add(new Object[] { a, 64 });
                if (t != null) out.add(new Object[] { t, 2 });
            }
            return out;
        }

        public int[] size(Gfx g, boolean preview) {
            List<Object[]> l = entries(preview);
            if (l.isEmpty()) return null;
            int w = 6;
            for (Object[] e : l) w += 16 + 3 + g.width(String.valueOf(e[1])) + 8;
            return new int[] { w, 24 };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h);
            int x = 6;
            for (Object[] e : entries(preview)) {
                g.item((ItemStack) e[0], x, 4);
                String n = String.valueOf(e[1]);
                int c = ((Integer) e[1]) == 0 ? BAD : TEXT;
                g.text(n, x + 19, 8, c);
                x += 16 + 3 + g.width(n) + 8;
            }
        }
    }

    // ---------- współrzędne i kierunek ----------
    static final class CoordsW extends Widget {
        CoordsW() { super("coords"); }
        public String description() { return T.t("X Y Z i kierunek", "X Y Z and facing"); }
        public List<Opt> options() { return Arrays.asList(bool("nether", "Przelicznik Nether ↔ świat", "Nether ↔ overworld", false), bool("label", "Nagłówek POZYCJA", "POSITION header", true),
                bool("dir", "Kierunek", "Facing", true), bool("axes", "Litery X Y Z", "X Y Z letters", false),
                choice("dec", "Dokładność", "Precision", 0, new String[] { "bloki", "0.0", "0.00" }, new String[] { "blocks", "0.0", "0.00" })); }
        public String name() { return T.t("Współrzędne", "Coordinates"); }
        public int styles() { return 2; }
        public String styleName(int s) { return s == 0 ? T.t("z kierunkiem", "with facing") : T.t("jedna linia", "single line"); }

        String[] lines() {
            LocalPlayer p = Minecraft.getInstance().player;
            int x = 0, y = 64, z = 0;
            double fx = 0.5, fy = 64, fz = 0.5;
            String dir = "north";
            if (p != null) { x = p.getBlockX(); y = p.getBlockY(); z = p.getBlockZ(); fx = p.getX(); fy = p.getY(); fz = p.getZ(); dir = p.getDirection().getName(); }
            int dec = Math.floorMod(opt("dec", 0), 3);
            boolean ax = flag("axes", false);
            String xyz = (ax ? "X " : "") + num(fx, x, dec) + "  " + (ax ? "Y " : "") + num(fy, y, dec) + "  " + (ax ? "Z " : "") + num(fz, z, dec);
            String other = null;
            if (flag("nether", false)) {
                boolean nether = false;
                try { nether = Minecraft.getInstance().level != null && Minecraft.getInstance().level.dimension() == net.minecraft.world.level.Level.NETHER; } catch (Throwable ignored) {}
                other = nether ? T.t("Świat: ", "World: ") + (x * 8) + "  " + (z * 8) : "Nether: " + Math.floorDiv(x, 8) + "  " + Math.floorDiv(z, 8);
            }
            List<String> out = new ArrayList<>();
            out.add(xyz);
            if (cfg().style != 1 && flag("dir", true)) out.add(facing(dir));
            if (other != null) out.add(other);
            return out.toArray(new String[0]);
        }

        static String num(double v, int block, int dec) {
            if (dec == 0) return String.valueOf(block);
            return String.format(java.util.Locale.ROOT, dec == 1 ? "%.1f" : "%.2f", v);
        }

        static String facing(String d) {
            switch (d) {
                case "north": return T.t("Północ (−Z)", "North (−Z)");
                case "south": return T.t("Południe (+Z)", "South (+Z)");
                case "east": return T.t("Wschód (+X)", "East (+X)");
                case "west": return T.t("Zachód (−X)", "West (−X)");
                default: return d;
            }
        }

        public int[] size(Gfx g, boolean preview) {
            String[] l = lines();
            int w = g.smallWidth("XYZ");
            for (String s : l) w = Math.max(w, g.width(s));
            boolean head = cfg().style != 1 && flag("label", true);
            return new int[] { w + 16, (head ? 15 : 8) + l.length * 10 - (head ? 0 : 2) };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h);
            String[] l = lines();
            boolean head = cfg().style != 1 && flag("label", true);
            if (head) {
                g.small(T.t("POZYCJA", "POSITION"), 8, 5, DIM);
                g.round(w - 9, 5, 3, 3, 1, accent());
            }
            for (int i = 0; i < l.length; i++) g.text(l[i], 8, (head ? 13 : 4) + i * 10, i == 0 ? TEXT : DIM);
        }
    }

    // ---------- prędkość ----------
    static final class SpeedW extends Widget {
        double lx, ly, lz;
        boolean has;
        float speed;
        long lastTick;

        SpeedW() { super("speed"); }
        public int category() { return CAT_PLAYER; }
        public String description() { return T.t("Prędkość ruchu", "Movement speed"); }
        public List<Opt> options() { return Arrays.asList(choice("unit", "Jednostka", "Unit", 0, new String[] { "m/s", "km/h" }, new String[] { "m/s", "km/h" }), bool("bar", "Pasek", "Bar", true),
                bool("label", "Nagłówek PRĘDKOŚĆ", "SPEED header", true), bool("horiz", "Tylko w poziomie", "Horizontal only", false)); }
        public String name() { return T.t("Prędkość", "Speed"); }

        void sample() {
            LocalPlayer p = Minecraft.getInstance().player;
            long now = Anim.now();
            if (p == null) { has = false; return; }
            if (now - lastTick < 50) return;
            float dt = (now - lastTick) / 1000f;
            if (has && dt < 1) {
                double dx = p.getX() - lx, dz = p.getZ() - lz, dy = flag("horiz", false) ? 0 : p.getY() - ly;
                float v = (float) (Math.sqrt(dx * dx + dz * dz + dy * dy) / dt);
                speed = Anim.approach(speed, v, 6f, dt);
            }
            lx = p.getX(); ly = p.getY(); lz = p.getZ(); has = true; lastTick = now;
        }

        public int[] size(Gfx g, boolean preview) { return new int[] { 80, flag("label", true) ? 26 : 18 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            sample();
            card(g, w, h);
            float v = preview && !has ? 5.6f : speed;
            boolean head = flag("label", true);
            if (head) g.small(T.t("PRĘDKOŚĆ", "SPEED"), 8, 5, DIM);
            g.text(opt("unit", 0) == 1 ? String.format("%.1f km/h", v * 3.6f) : String.format("%.1f m/s", v), 8, head ? 13 : 4, TEXT);
            if (flag("bar", true)) bar(g, 8, h - 3, w - 16, Math.min(1, v / 20f), accent());
        }
    }

    // ---------- FPS ----------
    static final class FpsW extends Widget {
        FpsW() { super("fps"); }
        public String name() { return "FPS"; }
        public String description() { return T.t("Klatki na sekundę", "Frames per second"); }
        public List<Opt> options() { return Arrays.asList(bool("dot", "Kolorowa kropka", "Color dot", true), bool("label", "Napis FPS", "FPS label", true), bool("color", "Kolorowa liczba", "Colored number", false)); }

        String label() { return br(JustHud.fps() + (flag("label", true) ? " FPS" : "")); }

        public int[] size(Gfx g, boolean preview) { return new int[] { g.width(label()) + (flag("dot", true) ? 20 : 12), 15 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h, 6);
            int fps = JustHud.fps();
            int c = fps >= 60 ? GOOD : fps >= 30 ? WARN : BAD;
            boolean dot = flag("dot", true);
            if (dot) g.round(7, 5, 5, 5, 2, c);
            g.text(label(), dot ? 15 : 6, 4, flag("color", false) ? c : TEXT);
        }
    }

    // ---------- zegar i dzień w grze ----------
    static final class ClockW extends Widget {
        ClockW() { super("clock"); }
        public String description() { return T.t("Godzina i dzień w grze", "Time and game day"); }
        public List<Opt> options() { return Arrays.asList(bool("h12", "Format 12-godzinny", "12-hour format", false), bool("sec", "Sekundy", "Seconds", false), bool("date", "Data", "Date", false)); }
        public String name() { return T.t("Zegar i dzień", "Clock & day"); }
        public int styles() { return 2; }
        public String styleName(int s) { return s == 0 ? T.t("godzina + dzień w grze", "time + game day") : T.t("tylko godzina", "time only"); }

        String real() {
            LocalTime t = LocalTime.now();
            int hh = t.getHour();
            String suf = "";
            if (flag("h12", false)) { suf = hh < 12 ? " AM" : " PM"; hh = hh % 12 == 0 ? 12 : hh % 12; }
            String s = flag("sec", false) ? String.format("%02d:%02d:%02d", hh, t.getMinute(), t.getSecond()) : String.format("%02d:%02d", hh, t.getMinute());
            return br(s + suf);
        }

        String game() {
            long dt = JustHud.dayTime();
            long day = dt / 24000L + 1, tod = (dt + 6000) % 24000;
            return String.format("%s %d · %02d:%02d", T.t("Dzień", "Day"), day, tod / 1000, (tod % 1000) * 60 / 1000);
        }

        List<String> sub() {
            List<String> l = new ArrayList<>();
            if (cfg().style == 0) l.add(game());
            if (flag("date", false)) {
                java.util.Locale loc = java.util.Locale.forLanguageTag(T.t("pl-PL", "en-GB"));
                l.add(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d.MM.yyyy", loc)));
            }
            return l;
        }

        public int[] size(Gfx g, boolean preview) {
            int w = Math.round(g.width(real()) * 1.5f);
            List<String> sub = sub();
            for (String s : sub) w = Math.max(w, g.smallWidth(s));
            return new int[] { w + 16, 19 + sub.size() * 7 };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h);
            String r = real();
            float rw = g.width(r) * 1.5f;
            g.push((w - rw) / 2f, 4, 1.5f);
            g.text(r, 0, 0, TEXT);
            g.pop();
            List<String> sub = sub();
            for (int i = 0; i < sub.size(); i++) g.small(sub.get(i), (w - g.smallWidth(sub.get(i))) / 2f, 18 + i * 7, DIM);
        }
    }

    // ---------- kompas (pasek z kierunkami jak w Lunar) ----------
    static final class CompassW extends Widget {
        CompassW() { super("compass"); }
        public String description() { return T.t("Pasek kierunków", "Direction strip"); }
        public String name() { return T.t("Kompas", "Compass"); }
        public List<Opt> options() {
            return Arrays.asList(bool("north", "Czerwona północ", "Red north", true), bool("ticks", "Kreski co 15°", "15° ticks", true),
                    choice("width", "Szerokość", "Width", 1, new String[] { "wąski", "średni", "szeroki" }, new String[] { "narrow", "medium", "wide" }));
        }
        public int styles() { return 3; }
        public String styleName(int s) { return s == 0 ? T.t("pasek", "strip") : s == 1 ? T.t("pasek ze stopniami", "strip with degrees") : T.t("tekst", "text"); }

        static float heading() {
            LocalPlayer p = Minecraft.getInstance().player;
            float yaw = p == null ? 180f : p.getYRot();
            float h = (yaw + 180f) % 360f;
            return h < 0 ? h + 360f : h;
        }

        static String dir(float h) {
            String[] n = { T.t("Pn", "N"), T.t("Pn-Wsch", "NE"), T.t("Wsch", "E"), T.t("Pd-Wsch", "SE"), T.t("Pd", "S"), T.t("Pd-Zach", "SW"), T.t("Zach", "W"), T.t("Pn-Zach", "NW") };
            return n[Math.round(h / 45f) % 8];
        }

        public int[] size(Gfx g, boolean preview) {
            int style = cfg().style;
            if (style == 2) return new int[] { g.width(T.t("Pn-Wsch", "NE") + " 360°") + 16, 15 };
            return new int[] { new int[] { 110, 150, 200 }[Math.floorMod(opt("width", 1), 3)], style == 1 ? 26 : 18 };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h);
            float hd = heading();
            int style = cfg().style;
            if (style == 2) {
                String s = dir(hd) + " " + Math.round(hd) % 360 + "°";
                g.text(s, (w - g.width(s)) / 2, 4, TEXT);
                return;
            }
            String[] lab = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
            float ppd = (w - 16) / 180f; // 180° widoczne
            int cx = w / 2;
            for (int d = 0; d < 360; d += 15) {
                float off = d - hd;
                while (off > 180) off -= 360;
                while (off < -180) off += 360;
                if (Math.abs(off) > 88) continue;
                int x = Math.round(cx + off * ppd);
                float fade = 1f - Math.abs(off) / 90f;
                float oa = g.alpha;
                g.alpha = oa * Math.max(0.15f, fade);
                if (d % 45 == 0) {
                    String l = lab[d / 45];
                    int c = d == 0 && flag("north", true) ? BAD : d % 90 == 0 ? TEXT : DIM;
                    g.text(l, x - g.width(l) / 2, 4, c);
                } else if (flag("ticks", true)) g.fill(x, 6, x + 1, 10, DIM);
                g.alpha = oa;
            }
            g.fill(cx, 1, cx + 1, 3, accent());
            g.fill(cx - 1, 1, cx + 2, 2, accent());
            if (style == 1) {
                String s = Math.round(hd) % 360 + "°";
                g.small(s, cx - g.smallWidth(s) / 2f, 16, DIM);
            }
        }
    }

    // ---------- ping ----------
    static final class PingW extends Widget {
        PingW() { super("ping"); }
        public String name() { return "Ping"; }
        public String description() { return T.t("Opóźnienie do serwera", "Server latency"); }
        public List<Opt> options() { return Arrays.asList(bool("bars", "Kreski sygnału", "Signal bars", true), bool("color", "Kolorowa liczba", "Colored number", false)); }

        static int ping() {
            Minecraft mc = Minecraft.getInstance();
            try {
                if (mc.player == null || mc.getConnection() == null) return -1;
                net.minecraft.client.multiplayer.PlayerInfo pi = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                return pi == null ? -1 : pi.getLatency();
            } catch (Throwable e) {
                return -1;
            }
        }

        static String label(boolean preview) {
            int p = ping();
            if (p < 0 && preview) p = 42;
            return br(p < 0 ? "— ms" : p + " ms");
        }

        public int[] size(Gfx g, boolean preview) { return new int[] { g.width(label(preview)) + (flag("bars", true) ? 20 : 12), 15 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h, 6);
            int p = ping();
            if (p < 0 && preview) p = 42;
            int c = p < 0 ? DIM : p < 80 ? GOOD : p < 180 ? WARN : BAD;
            // trzy kreski sygnału
            int bars = p < 0 ? 0 : p < 80 ? 3 : p < 180 ? 2 : 1;
            boolean sb = flag("bars", true);
            if (sb) for (int i = 0; i < 3; i++) g.fill(6 + i * 2, 10 - (i + 1) * 2, 7 + i * 2, 10, i < bars ? c : TRACK);
            g.text(label(preview), sb ? 15 : 6, 4, flag("color", false) ? c : TEXT);
        }
    }

    // ---------- klawisze WASD + myszka (keystrokes) ----------
    static final class KeystrokesW extends Widget {
        final float[] lvl = new float[7];
        long last = Anim.now();
        KeystrokesW() { super("keystrokes"); }
        public String name() { return T.t("Klawisze (WASD)", "Keystrokes"); }
        public int category() { return CAT_PVP; }
        public String description() { return T.t("Wciśnięte klawisze i myszka", "Pressed keys and mouse"); }
        public List<Opt> options() {
            return Arrays.asList(bool("mouse", "Przyciski myszy", "Mouse buttons", true), bool("space", "Spacja", "Space bar", true),
                    bool("cps", "CPS na przyciskach", "CPS on buttons", true), choice("size", "Wielkość klawiszy", "Key size", 1, new String[] { "mała", "średnia", "duża" }, new String[] { "small", "medium", "large" }));
        }

        int k() { return new int[] { 14, 18, 22 }[Math.floorMod(opt("size", 1), 3)]; }

        public int[] size(Gfx g, boolean preview) {
            int k = k(), gap = 2;
            int h = 2 * k + gap + k;
            if (flag("mouse", true)) h += gap + k;
            if (flag("space", true)) h += gap + Math.max(8, k / 2);
            return new int[] { 3 * k + 2 * gap, h };
        }

        static String keyLabel(net.minecraft.client.KeyMapping m, String def) {
            try {
                String s = m.getTranslatedKeyMessage().getString();
                if (s.isEmpty()) return def;
                return s.length() > 3 ? s.substring(0, 3) : s;
            } catch (Throwable e) { return def; }
        }

        void key(Gfx g, int x, int y, int w, int h, int i, boolean down, String label, String sub) {
            long now = Anim.now();
            float dt = Math.min(0.1f, (now - last) / 1000f);
            lvl[i] = JustHud.config().animations ? Anim.approach(lvl[i], down ? 1f : 0f, down ? 30f : 9f, dt) : (down ? 1f : 0f);
            g.push(x, y, 1f);
            card(g, w, h, 3);
            if (lvl[i] > 0.01f) {
                int a = Math.round(lvl[i] * 0xE6);
                g.round(0, 0, w, h, 3, (a << 24) | (accent() & 0xFFFFFF));
            }
            int tc = lvl[i] > 0.5f ? 0xFFFFFFFF : TEXT;
            if (sub == null) g.text(label, (w - g.width(label)) / 2, (h - 8) / 2 + 1, tc);
            else {
                g.text(label, (w - g.width(label)) / 2, h / 2 - 7, tc);
                g.small(sub, (w - g.smallWidth(sub)) / 2f, h / 2f + 2, lvl[i] > 0.5f ? 0xFFFFFFFF : DIM);
            }
            g.pop();
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            Minecraft mc = Minecraft.getInstance();
            net.minecraft.client.Options o = mc.options;
            boolean free = JustHud.screen(mc) == null;
            int k = k(), gap = 2, y = 0;
            key(g, k + gap, y, k, k, 0, free && o.keyUp.isDown(), keyLabel(o.keyUp, "W"), null);
            y += k + gap;
            key(g, 0, y, k, k, 1, free && o.keyLeft.isDown(), keyLabel(o.keyLeft, "A"), null);
            key(g, k + gap, y, k, k, 2, free && o.keyDown.isDown(), keyLabel(o.keyDown, "S"), null);
            key(g, 2 * (k + gap), y, k, k, 3, free && o.keyRight.isDown(), keyLabel(o.keyRight, "D"), null);
            y += k + gap;
            if (flag("mouse", true)) {
                int mw = (w - gap) / 2;
                boolean cps = flag("cps", true) && k >= 18;
                key(g, 0, y, mw, k, 4, free && o.keyAttack.isDown(), T.t("LPM", "LMB"), cps ? Clicks.cps(true) + " CPS" : null);
                key(g, mw + gap, y, w - mw - gap, k, 5, free && o.keyUse.isDown(), T.t("PPM", "RMB"), cps ? Clicks.cps(false) + " CPS" : null);
                y += k + gap;
            }
            if (flag("space", true)) {
                int sh = Math.max(8, k / 2);
                key(g, 0, y, w, sh, 6, free && o.keyJump.isDown(), "", null);
                g.fill(w / 2 - 8, y + sh / 2, w / 2 + 8, y + sh / 2 + 1, lvl[6] > 0.5f ? 0xFFFFFFFF : DIM);
            }
            last = Anim.now();
        }
    }

    /** Liczenie kliknięć (CPS) – próbkowane co klatkę HUD. */
    static final class Clicks {
        static final java.util.ArrayDeque<Long> L = new java.util.ArrayDeque<>(), R = new java.util.ArrayDeque<>();
        static boolean wasL, wasR;

        static void poll() {
            Minecraft mc = Minecraft.getInstance();
            boolean free = mc.player != null && JustHud.screen(mc) == null;
            boolean l = free && mc.options.keyAttack.isDown(), r = free && mc.options.keyUse.isDown();
            long now = Anim.now();
            if (l && !wasL) L.addLast(now);
            if (r && !wasR) R.addLast(now);
            wasL = l; wasR = r;
            while (!L.isEmpty() && now - L.peekFirst() > 1000) L.pollFirst();
            while (!R.isEmpty() && now - R.peekFirst() > 1000) R.pollFirst();
        }

        static int cps(boolean left) {
            long now = Anim.now();
            java.util.ArrayDeque<Long> q = left ? L : R;
            int n = 0;
            for (long t : q) if (now - t <= 1000) n++;
            return n;
        }
    }

    // ---------- CPS ----------
    static final class CpsW extends Widget {
        CpsW() { super("cps"); }
        public String name() { return "CPS"; }
        public int category() { return CAT_PVP; }
        public String description() { return T.t("Kliknięcia na sekundę", "Clicks per second"); }
        public List<Opt> options() { return Arrays.asList(bool("right", "Prawy przycisk", "Right button", true), bool("label", "Napis CPS", "CPS label", true)); }

        String label() {
            String s = String.valueOf(Clicks.cps(true));
            if (flag("right", true)) s += " | " + Clicks.cps(false);
            return br(s + (flag("label", true) ? " CPS" : ""));
        }

        public int[] size(Gfx g, boolean preview) { return new int[] { g.width(label()) + 12, 15 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h, 6);
            g.text(label(), 6, 4, TEXT);
        }
    }

    // ---------- czas sesji ----------
    static final class SessionW extends Widget {
        static long start;
        SessionW() { super("session"); }
        public String name() { return T.t("Czas gry", "Session time"); }
        public String description() { return T.t("Jak długo grasz w tym świecie", "Time in this world"); }
        public List<Opt> options() { return Arrays.asList(bool("sec", "Sekundy", "Seconds", true), bool("icon", "Ikona", "Icon", true)); }

        String text() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) start = 0;
            else if (start == 0) start = Anim.now();
            long s = start == 0 ? 754 : (Anim.now() - start) / 1000;
            return flag("sec", true) ? String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : String.format("%d h %02d min", s / 3600, (s / 60) % 60);
        }

        public int[] size(Gfx g, boolean preview) { return new int[] { g.width(br(text())) + (flag("icon", true) ? 22 : 12), 15 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h, 6);
            boolean icon = flag("icon", true);
            if (icon) {
                g.ring(10, 7, 3, 1, DIM);
                g.fill(10, 5, 11, 8, DIM);
            }
            g.text(br(text()), icon ? 16 : 6, 4, TEXT);
        }
    }

    // ---------- adres serwera ----------
    static final class ServerW extends Widget {
        ServerW() { super("server"); }
        public String name() { return T.t("Serwer", "Server"); }
        public String description() { return T.t("Adres serwera, na którym grasz", "Address of the server"); }
        public List<Opt> options() { return Arrays.asList(bool("sp", "Pokazuj w grze jednoosobowej", "Show in singleplayer", true), choice("what", "Pokazuj", "Show", 0, new String[] { "adres", "nazwę" }, new String[] { "address", "name" }), bool("icon", "Ikona", "Icon", true)); }

        String text(boolean preview) {
            Minecraft mc = Minecraft.getInstance();
            net.minecraft.client.multiplayer.ServerData d = mc.getCurrentServer();
            if (d == null) return mc.player == null && preview ? "play.example.net" : flag("sp", true) ? T.t("Jeden gracz", "Singleplayer") : null;
            return opt("what", 0) == 1 && d.name != null && !d.name.isEmpty() ? d.name : d.ip;
        }

        public int[] size(Gfx g, boolean preview) {
            String t = text(preview);
            return t == null ? null : new int[] { g.width(br(t)) + (flag("icon", true) ? 22 : 12), 15 };
        }

        public void render(Gfx g, int w, int h, boolean preview) {
            String t = text(preview);
            if (t == null) return;
            card(g, w, h, 6);
            boolean icon = flag("icon", true);
            if (icon) { g.fill(6, 4, 13, 6, accent()); g.fill(6, 7, 13, 9, accent()); g.fill(6, 10, 13, 12, DIM); }
            g.text(br(t), icon ? 16 : 6, 4, TEXT);
        }
    }

    // ---------- pamięć ----------
    static final class MemoryW extends Widget {
        MemoryW() { super("memory"); }
        public String name() { return T.t("Pamięć RAM", "Memory"); }
        public String description() { return T.t("Ile pamięci zużywa gra", "Game memory usage"); }
        public List<Opt> options() { return Arrays.asList(bool("bar", "Pasek", "Bar", true), bool("gb", "Pokaż GB", "Show GB", true), bool("label", "Napis RAM", "RAM label", true)); }

        static long[] mem() {
            Runtime r = Runtime.getRuntime();
            return new long[] { r.totalMemory() - r.freeMemory(), r.maxMemory() };
        }

        String text() {
            long[] m = mem();
            int pct = (int) (m[0] * 100 / Math.max(1, m[1]));
            String s = (flag("label", true) ? "RAM " : "") + pct + "%";
            if (flag("gb", true)) s += String.format(" · %.1f/%.1f GB", m[0] / 1073741824.0, m[1] / 1073741824.0);
            return br(s);
        }

        public int[] size(Gfx g, boolean preview) { return new int[] { g.width(text()) + 12, flag("bar", true) ? 19 : 15 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h, 5);
            long[] m = mem();
            float p = m[0] / (float) Math.max(1, m[1]);
            g.text(text(), 6, 4, TEXT);
            if (flag("bar", true)) bar(g, 6, h - 5, w - 12, p, p > 0.85f ? BAD : p > 0.65f ? WARN : accent());
        }
    }

    // ---------- głód i nasycenie ----------
    static final class FoodW extends Widget {
        FoodW() { super("food"); }
        public String name() { return T.t("Głód i nasycenie", "Hunger & saturation"); }
        public int category() { return CAT_PLAYER; }
        public String description() { return T.t("Ukryte nasycenie jako liczba", "Hidden saturation as a number"); }
        public List<Opt> options() { return Arrays.asList(bool("bar", "Pasek nasycenia", "Saturation bar", true), bool("sat", "Liczba nasycenia", "Saturation number", true), bool("icon", "Ikona", "Icon", true)); }

        public int[] size(Gfx g, boolean preview) { return new int[] { (flag("icon", true) ? 26 : 6) + g.width(flag("sat", true) ? "20 · 20.0" : "20") + 8, 22 }; }

        public void render(Gfx g, int w, int h, boolean preview) {
            card(g, w, h);
            LocalPlayer p = Minecraft.getInstance().player;
            int food = p == null ? 18 : p.getFoodData().getFoodLevel();
            float sat = p == null ? 5.2f : p.getFoodData().getSaturationLevel();
            boolean ic = flag("icon", true);
            ItemStack icon = ic ? stack(Items.COOKED_BEEF) : null;
            if (icon != null) g.item(icon, 5, 3);
            int tx = ic ? 6 + 16 + 4 : 6;
            g.text(String.valueOf(food), tx, 4, food <= 6 ? BAD : TEXT);
            if (flag("sat", true)) g.text(String.format("· %.1f", sat), tx + g.width(String.valueOf(food)) + 3, 4, DIM);
            if (flag("bar", true)) bar(g, tx, 15, w - tx - 7, sat / 20f, WARN);
        }
    }

    private Widgets() {}
}
