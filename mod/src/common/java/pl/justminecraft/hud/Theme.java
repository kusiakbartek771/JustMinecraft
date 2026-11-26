package pl.justminecraft.hud;

import java.util.Arrays;
import java.util.List;

/**
 * Motywy kart widżetów. Ciemne (Just, Lunar, Neon…) i jasne (Jasny, Szkło, Papier, Pastel…).
 * Kolor tła bierze przezroczystość z ustawienia „Tło” (globalnie albo dla widżetu).
 */
public final class Theme {
    public final String id, pl, en;
    public final boolean light;
    /** tło RGB (0xRRGGBB); -1 = kolor akcentu; -2 = akcent rozjaśniony (pastel) */
    final int bg;
    /** obramowanie ARGB; 0 = brak; 1 = kolor akcentu */
    final int border;
    /** promień rogów; -1 = domyślny widżetu; 99 = pigułka */
    final int radius;
    final int text, dim;
    /** pasek akcentu z lewej */
    final boolean bar;
    /** mnożnik przezroczystości tła (szkło jest bardziej przezroczyste) */
    final float bgMul;
    /** czy cień tekstu ma sens (na jasnym tle wygląda źle) */
    final boolean shadow;
    final boolean fill;

    private Theme(String id, String pl, String en, boolean light, int bg, int border, int radius, int text, int dim, boolean bar, float bgMul, boolean shadow, boolean fill) {
        this.id = id; this.pl = pl; this.en = en; this.light = light; this.bg = bg; this.border = border; this.radius = radius;
        this.text = text; this.dim = dim; this.bar = bar; this.bgMul = bgMul; this.shadow = shadow; this.fill = fill;
    }

    public String name() { return T.t(pl, en); }

    public static final List<Theme> ALL = Arrays.asList(
            // ---- ciemne ----
            new Theme("just", "Just", "Just", false, 0x15171D, 0xFF262A35, -1, 0xFFEEF0F6, 0xFF8B91A3, false, 1f, true, true),
            new Theme("lunar", "Lunar", "Lunar", false, 0x000000, 0, 0, 0xFFFFFFFF, 0xFFAAAAAA, false, 0.75f, true, true),
            new Theme("pill", "Pigułka", "Pill", false, 0x101218, 0, 99, 0xFFFFFFFF, 0xFF9AA0B2, false, 1f, true, true),
            new Theme("neon", "Neon", "Neon", false, 0x0A0A12, 1, 4, 0xFFFFFFFF, 0xFFA5A9C2, false, 1f, true, true),
            new Theme("stripe", "Pasek", "Stripe", false, 0x111318, 0, 0, 0xFFFFFFFF, 0xFF9AA0B2, true, 1f, true, true),
            new Theme("accent", "Akcent", "Accent", false, -1, 0, 4, 0xFFFFFFFF, 0xDDFFFFFF, false, 1f, true, true),
            new Theme("outline", "Kontur", "Outline", false, 0x000000, 1, 4, 0xFFFFFFFF, 0xFFC9CDD8, false, 0f, true, false),
            new Theme("clear", "Bez tła", "Clear", false, 0x000000, 0, 0, 0xFFFFFFFF, 0xFFD0D3DC, false, 0f, true, false),
            // ---- jasne ----
            new Theme("light", "Jasny", "Light", true, 0xF7F8FB, 0xFFD9DCE5, -1, 0xFF1B1E26, 0xFF6B7183, false, 1f, false, true),
            new Theme("lunar_light", "Lunar jasny", "Lunar light", true, 0xFFFFFF, 0, 0, 0xFF101010, 0xFF5C5C5C, false, 0.85f, false, true),
            new Theme("glass", "Szkło", "Glass", true, 0xFFFFFF, 0x88FFFFFF, 6, 0xFFFFFFFF, 0xFFE8ECF5, false, 0.38f, true, true),
            new Theme("paper", "Papier", "Paper", true, 0xFBF6EA, 0xFFE8DFC8, 2, 0xFF3A3326, 0xFF8A7D63, false, 1f, false, true),
            new Theme("pastel", "Pastel", "Pastel", true, -2, 1, 6, 0xFF1F1A2E, 0xFF5E5872, false, 1f, false, true),
            new Theme("snow", "Śnieg", "Snow", true, 0xFFFFFF, 0, 0, 0xFF111111, 0xFF6E6E6E, true, 0.92f, false, true),
            new Theme("light_pill", "Jasna pigułka", "Light pill", true, 0xFFFFFF, 0xFFE3E5EC, 99, 0xFF15171D, 0xFF6B7183, false, 0.95f, false, true),
            new Theme("mint", "Mięta", "Mint", true, 0xE9FBF3, 0xFFBFEBD7, 5, 0xFF0F3B2B, 0xFF4E7D6B, false, 1f, false, true),
            new Theme("sky", "Niebo", "Sky", true, 0xEAF4FF, 0xFFC3DCF7, 5, 0xFF0E2A47, 0xFF52708F, false, 1f, false, true),
            new Theme("peach", "Brzoskwinia", "Peach", true, 0xFFF0E8, 0xFFF5D2C1, 5, 0xFF4A2316, 0xFF91604E, false, 1f, false, true)
    );

    public static Theme get(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ALL.get(0);
    }

    public static int index(String id) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id.equals(id)) return i;
        return 0;
    }

    /** Kolor tła z przezroczystością (0..1). */
    int bgColor(float alpha, int accent) {
        int rgb = bg == -1 ? accent & 0xFFFFFF : bg == -2 ? Anim.lerpColor(0xFFFFFFFF, accent, 0.16f) & 0xFFFFFF : bg;
        // jasne karty przy niskim tle robią się szare – podnosimy krycie
        float k = light && bgMul >= 0.5f && alpha > 0 ? 0.4f + alpha * 0.6f : alpha;
        int a = Math.round(Math.max(0, Math.min(1, k * bgMul)) * 255);
        return (a << 24) | rgb;
    }

    int borderColor(float alpha, int accent) {
        if (border == 0) return 0;
        int c = border == 1 ? (bg == -2 ? Anim.lerpColor(0xFFFFFFFF, accent, 0.45f) : accent) : border;
        // obramowanie zanika razem z tłem, ale kontur i neon zostają widoczne zawsze
        float k = fill && bgMul > 0 ? Math.max(0.35f, Math.min(1, alpha * 1.4f)) : 1f;
        return (Math.round(((c >>> 24) & 0xFF) * k) << 24) | (c & 0xFFFFFF);
    }
}
