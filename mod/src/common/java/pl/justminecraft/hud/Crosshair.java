package pl.justminecraft.hud;

import net.minecraft.client.Minecraft;

/**
 * Własny celownik (zastępuje zwykły, gdy włączony – lista widżetów → Celownik).
 * W grze rysowany w prawdziwych pikselach ekranu, a nie w pikselach GUI: przy skali GUI 2–4 jeden piksel GUI
 * to 2–4 piksele ekranu i celownik wyrównany do siatki GUI wypadał obok środka.
 */
public final class Crosshair {
    public static final int STYLES = 12;
    /** id na liście widżetów (celownik nie jest zwykłym widżetem – nie ma pozycji ani karty) */
    public static final String ID = "crosshair";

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
            case 8: return T.t("plus (bez przerwy)", "plus (no gap)");
            case 9: return T.t("kwadrat", "square");
            case 10: return T.t("szewron ^", "chevron ^");
            default: return T.t("tylko poziomy", "horizontal only");
        }
    }

    public static String name() { return T.t("Celownik", "Crosshair"); }

    public static String description() { return T.t("Własny celownik – kształt, kolor, obrys", "Custom crosshair – shape, color, outline"); }

    /** Czy zastąpić zwykły celownik (wołane z mixina / zdarzenia loadera). */
    public static boolean replacesVanilla() {
        try {
            Config c = JustHud.config();
            return c.enabled && c.crosshair;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Skala GUI (ile pikseli ekranu na piksel GUI). */
    static float guiScale(Gfx g) {
        try {
            float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
            if (s > 0) return s;
        } catch (Throwable ignored) {}
        return 1f;
    }

    /** Rysuje celownik na środku ekranu w grze. */
    static void renderHud(Gfx g) {
        Minecraft mc = Minecraft.getInstance();
        if (!replacesVanilla() || mc.player == null) return;
        Config c = JustHud.config();
        if (!mc.options.getCameraType().isFirstPerson() && !c.chThirdPerson) return;
        if (mc.player.isSpectator() && mc.crosshairPickEntity == null) return;
        boolean entity = c.chEntity && mc.crosshairPickEntity != null;
        int extra = 0;
        if (c.chDynamic) {
            double vx = mc.player.getDeltaMovement().x, vz = mc.player.getDeltaMovement().z;
            double sp = Math.sqrt(vx * vx + vz * vz);
            extra = (int) Math.round(Math.min(3.0, sp * 14.0));
        }
        float cooldown = c.chCooldown ? mc.player.getAttackStrengthScale(0f) : 1f;
        drawScreenCenter(g, c, entity ? c.chEntityColor : c.chColor, extra, cooldown);
    }

    /** Celownik dokładnie na środku ekranu (w pikselach ekranu) – w grze i w edytorze. */
    static void drawScreenCenter(Gfx g, Config c, int color, int extraGap, float cooldown) {
        float s = guiScale(g);
        int u = Math.max(1, Math.round(s));
        int W = Math.round(g.screenW() * s), H = Math.round(g.screenH() * s);
        try {
            Minecraft mc = Minecraft.getInstance();
            W = mc.getWindow().getWidth();
            H = mc.getWindow().getHeight();
        } catch (Throwable ignored) {}
        g.push(0, 0, 1f / s);
        try {
            draw(g, W, H, c, color, u, extraGap, cooldown);
        } finally {
            g.pop();
        }
    }

    /** Podgląd (edytor, lista widżetów): środek w punkcie (x, y) w pikselach GUI. */
    static void preview(Gfx g, int x, int y, Config c, int color) {
        draw(g, x * 2, y * 2, c, color, 1, 0, 1f);
    }

    /**
     * Rysuje celownik. (cx2, cy2) to PODWOJONE współrzędne środka (pozwala trafić w środek między pikselami),
     * u – ile pikseli na jednostkę rozmiaru (skala GUI w grze, 1 w podglądzie).
     */
    static void draw(Gfx g, int cx2, int cy2, Config c, int color, int u, int extraGap, float cooldown) {
        float oldAlpha = g.alpha;
        g.alpha = oldAlpha * Math.max(0.05f, Math.min(1f, c.chOpacity));
        try {
            int col = c.chChroma ? chroma(color) : color;
            if (c.chOutline) {
                int o = Math.max(1, (u * Math.max(1, c.chOutlineThick) + 1) / 2);
                int oc = c.chOutlineColor == 0 ? 0xB0000000 : c.chOutlineColor;
                pass(g, cx2, cy2, c, oc, o, u, extraGap);
            }
            pass(g, cx2, cy2, c, col, 0, u, extraGap);
            if (cooldown < 1f) {
                int T = Math.max(1, c.chThick) * u;
                int ox = (cx2 - T) / 2, oy = (cy2 - T) / 2;
                int bw = Math.max(10, c.chSize * 2 + c.chGap * 2) * u;
                int bx = ox + T / 2 - bw / 2, by = oy + T + (c.chSize + c.chGap + 4) * u;
                g.fill(bx - u, by - u, bx + bw + u, by + 2 * u, 0x90000000);
                g.fill(bx, by, bx + Math.round(bw * cooldown), by + u, col);
            }
        } finally {
            g.alpha = oldAlpha;
        }
    }

    /** Tęczowy kolor (z zachowaniem przezroczystości). */
    static int chroma(int base) {
        return (base & 0xFF000000) | Anim.hue((Anim.now() % 4000L) / 4000f, 0.65f);
    }

    private static void pass(Gfx g, int cx2, int cy2, Config c, int col, int o, int u, int extraGap) {
        int s = Math.max(1, c.chSize) * u;
        int gap = (c.chStyle == 8 ? 0 : Math.max(0, c.chGap) + extraGap) * u;
        int T = Math.max(1, c.chThick) * u;
        // lewy górny róg środkowego kwadratu T×T – symetrycznie wokół środka
        int ox = (cx2 - T) / 2, oy = (cy2 - T) / 2;
        int dot = Math.max(1, c.chDotSize) * u;
        switch (c.chStyle) {
            case 0: case 1: case 5: case 8: {
                if (c.chStyle != 5) rect(g, ox, oy - gap - s, T, s, col, o);   // góra
                rect(g, ox, oy + T + gap, T, s, col, o);                        // dół
                rect(g, ox - gap - s, oy, s, T, col, o);                        // lewo
                rect(g, ox + T + gap, oy, s, T, col, o);                        // prawo
                if (c.chStyle == 8 && gap == 0) rect(g, ox, oy, T, T, col, o);
                break;
            }
            case 2: {
                int d = Math.max(2 * u, dot);
                rect(g, ox + (T - d) / 2, oy + (T - d) / 2, d, d, col, o);
                break;
            }
            case 3: case 4: {
                int r = s + gap;
                g.ring(ox + T / 2, oy + T / 2, r + o, T + 2 * o, col);
                break;
            }
            case 6: {
                int D = gap + s / 2 + 2 * u, l = Math.max(2 * u, s / 2 + u);
                int L = ox - D, R = ox + T + D, Tp = oy - D, B = oy + T + D;
                rect(g, L, Tp, l, T, col, o); rect(g, L, Tp, T, l, col, o);
                rect(g, R - l, Tp, l, T, col, o); rect(g, R - T, Tp, T, l, col, o);
                rect(g, L, B - T, l, T, col, o); rect(g, L, B - l, T, l, col, o);
                rect(g, R - l, B - T, l, T, col, o); rect(g, R - T, B - l, T, l, col, o);
                break;
            }
            case 7: {
                for (int i = gap + 1; i <= gap + s; i++) {
                    rect(g, ox + i, oy + i, T, T, col, o);
                    rect(g, ox - i, oy + i, T, T, col, o);
                    rect(g, ox + i, oy - i, T, T, col, o);
                    rect(g, ox - i, oy - i, T, T, col, o);
                }
                break;
            }
            case 9: {
                int D = gap + s;
                rect(g, ox - D, oy - D, 2 * D + T, T, col, o);
                rect(g, ox - D, oy + D, 2 * D + T, T, col, o);
                rect(g, ox - D, oy - D, T, 2 * D + T, col, o);
                rect(g, ox + D, oy - D, T, 2 * D + T, col, o);
                break;
            }
            case 10: {
                for (int i = 0; i <= s; i++) {
                    rect(g, ox - i, oy + gap + i, T, T, col, o);
                    rect(g, ox + i, oy + gap + i, T, T, col, o);
                }
                break;
            }
            default: {
                rect(g, ox - gap - s, oy, s, T, col, o);
                rect(g, ox + T + gap, oy, s, T, col, o);
                break;
            }
        }
        // kropka na środku: style „z kropką” albo opcja „Kropka na środku”
        if ((c.chStyle == 1 || c.chStyle == 4 || c.chDot) && c.chStyle != 2) {
            rect(g, ox + (T - dot) / 2, oy + (T - dot) / 2, dot, dot, col, o);
        }
    }

    private static void rect(Gfx g, int x, int y, int w, int h, int col, int o) {
        g.fill(x - o, y - o, x + w + o, y + h + o, col);
    }

    /** Ustawienia domyślne celownika (przycisk „Przywróć domyślne”). */
    static void reset(Config c) {
        Config d = new Config();
        c.chStyle = d.chStyle; c.chSize = d.chSize; c.chGap = d.chGap; c.chThick = d.chThick; c.chColor = d.chColor;
        c.chOutline = d.chOutline; c.chOutlineThick = d.chOutlineThick; c.chOutlineColor = d.chOutlineColor;
        c.chEntity = d.chEntity; c.chEntityColor = d.chEntityColor; c.chCooldown = d.chCooldown;
        c.chOpacity = d.chOpacity; c.chDot = d.chDot; c.chDotSize = d.chDotSize; c.chChroma = d.chChroma;
        c.chDynamic = d.chDynamic; c.chThirdPerson = d.chThirdPerson;
    }

    private Crosshair() {}
}
