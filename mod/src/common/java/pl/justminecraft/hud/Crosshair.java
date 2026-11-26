package pl.justminecraft.hud;

import net.minecraft.client.Minecraft;

/** Własny celownik (zastępuje zwykły, gdy włączony w edytorze → Celownik). */
public final class Crosshair {
    public static final int STYLES = 9;

    public static String styleName(int s) {
        switch (s) {
            case 0: return T.t("krzyż", "cross");
            case 1: return T.t("krzyż z kropką", "cross with dot");
            case 2: return T.t("kropka", "dot");
            case 3: return T.t("okrąg", "circle");
            case 4: return T.t("okrąg z kropką", "circle with dot");
            case 5: return "T";
            case 6: return T.t("nawiasy", "brackets");
            case 7: return "X";
            default: return T.t("plus (bez przerwy)", "plus (no gap)");
        }
    }

    /** Czy zastąpić zwykły celownik (wołane z mixina / zdarzenia loadera). */
    public static boolean replacesVanilla() {
        try {
            Config c = JustHud.config();
            return c.enabled && c.crosshair;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Rysuje celownik na środku ekranu w grze. */
    static void renderHud(Gfx g) {
        Minecraft mc = Minecraft.getInstance();
        if (!replacesVanilla() || mc.player == null) return;
        if (!mc.options.getCameraType().isFirstPerson()) return;
        if (mc.player.isSpectator() && mc.crosshairPickEntity == null) return;
        Config c = JustHud.config();
        boolean entity = c.chEntity && mc.crosshairPickEntity != null;
        draw(g, g.screenW() / 2, g.screenH() / 2, c, entity ? c.chEntityColor : c.chColor);
        if (c.chCooldown) {
            float p = mc.player.getAttackStrengthScale(0f);
            if (p < 1f) {
                int w = Math.max(10, c.chSize * 2 + c.chGap * 2), x = g.screenW() / 2 - w / 2, y = g.screenH() / 2 + c.chSize + c.chGap + 5;
                g.fill(x - 1, y - 1, x + w + 1, y + 2, 0x90000000);
                g.fill(x, y, x + Math.round(w * p), y + 1, c.chColor);
            }
        }
    }

    /** Rysuje celownik o środku w (cx, cy) – także podgląd w edytorze. */
    static void draw(Gfx g, int cx, int cy, Config c, int color) {
        if (c.chOutline) pass(g, cx, cy, c, 0xB0000000, 1);
        pass(g, cx, cy, c, color, 0);
    }

    private static void pass(Gfx g, int cx, int cy, Config c, int col, int o) {
        int s = Math.max(1, c.chSize), gap = c.chStyle == 8 ? 0 : Math.max(0, c.chGap), t = Math.max(1, c.chThick);
        int a = cx - t / 2, b = cy - t / 2; // lewy górny róg środkowego kwadratu t×t
        switch (c.chStyle) {
            case 0: case 1: case 8: case 5: {
                if (c.chStyle != 5) rect(g, a, b - gap - s, t, s, col, o);   // góra
                rect(g, a, b + t + gap, t, s, col, o);                        // dół
                rect(g, a - gap - s, b, s, t, col, o);                        // lewo
                rect(g, a + t + gap, b, s, t, col, o);                        // prawo
                if (c.chStyle == 8 && gap == 0) rect(g, a, b, t, t, col, o);
                if (c.chStyle == 1) rect(g, a, b, t, t, col, o);
                break;
            }
            case 2: {
                int d = Math.max(2, t + 1);
                rect(g, cx - d / 2, cy - d / 2, d, d, col, o);
                break;
            }
            case 3: case 4: {
                g.ring(cx, cy, s + gap + o, t + 2 * o, col);
                if (c.chStyle == 4) rect(g, a, b, t, t, col, o);
                break;
            }
            case 6: {
                int d = gap + s / 2 + 2, l = Math.max(2, s / 2 + 1);
                // cztery narożniki „[ ]”
                rect(g, cx - d, cy - d, l, t, col, o); rect(g, cx - d, cy - d, t, l, col, o);
                rect(g, cx + d - l, cy - d, l, t, col, o); rect(g, cx + d - t, cy - d, t, l, col, o);
                rect(g, cx - d, cy + d - t, l, t, col, o); rect(g, cx - d, cy + d - l, t, l, col, o);
                rect(g, cx + d - l, cy + d - t, l, t, col, o); rect(g, cx + d - t, cy + d - l, t, l, col, o);
                break;
            }
            case 7: {
                for (int i = gap + 1; i <= gap + s; i++) {
                    rect(g, cx + i - t / 2, cy + i - t / 2, t, t, col, o);
                    rect(g, cx - i - t / 2, cy + i - t / 2, t, t, col, o);
                    rect(g, cx + i - t / 2, cy - i - t / 2, t, t, col, o);
                    rect(g, cx - i - t / 2, cy - i - t / 2, t, t, col, o);
                }
                break;
            }
            default: break;
        }
    }

    private static void rect(Gfx g, int x, int y, int w, int h, int col, int o) {
        g.fill(x - o, y - o, x + w + o, y + h + o, col);
    }

    private Crosshair() {}
}
