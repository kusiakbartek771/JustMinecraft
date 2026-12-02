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
                int ty = fit(Math.max(1, c.chThick) * u, cy2);
                int oy = Math.floorDiv(cy2 - ty, 2);
                int bw = fit(Math.max(10, c.chSize * 2 + c.chGap * 2) * u, cx2);
                int bx = Math.floorDiv(cx2 - bw, 2), by = oy + ty + (c.chSize + c.chGap + 4) * u;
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

    /**
     * Rozmiar n dopasowany do parzystości podwojonego środka c2: element o tym rozmiarze da się wtedy postawić
     * dokładnie na środku (bez pół piksela w którąś stronę). W razie potrzeby powiększa o 1 px.
     */
    static int fit(int n, int c2) { return ((c2 - n) & 1) == 0 ? n : n + 1; }

    private static void pass(Gfx g, int cx2, int cy2, Config c, int col, int o, int u, int extraGap) {
        int s = Math.max(1, c.chSize) * u;
        int gap = (c.chStyle == 8 ? 0 : Math.max(0, c.chGap) + extraGap) * u;
        int T = Math.max(1, c.chThick) * u;
        // grubość osobno w poziomie i w pionie (szerokość i wysokość ekranu mogą mieć inną parzystość)
        int tx = fit(T, cx2), ty = fit(T, cy2);
        // lewy górny róg środkowego kwadratu tx×ty – jego środek to dokładnie środek ekranu
        int ox = Math.floorDiv(cx2 - tx, 2), oy = Math.floorDiv(cy2 - ty, 2);
        switch (c.chStyle) {
            case 0: case 1: case 5: case 8: {
                if (c.chStyle != 5) rect(g, ox, oy - gap - s, tx, s, col, o);   // góra
                rect(g, ox, oy + ty + gap, tx, s, col, o);                        // dół
                rect(g, ox - gap - s, oy, s, ty, col, o);                         // lewo
                rect(g, ox + tx + gap, oy, s, ty, col, o);                        // prawo
                if (c.chStyle == 8 && gap == 0) rect(g, ox, oy, tx, ty, col, o);
                break;
            }
            case 2: {
                int d = Math.max(2, Math.max(1, c.chDotSize)) * u;
                square(g, cx2, cy2, d, col, o);
                break;
            }
            case 3: case 4: {
                // okrąg wokół dokładnego (także ułamkowego) środka – współśrodkowy z kropką
                g.ring2(cx2, cy2, s + gap + 0.5f + o, T + 2 * o, col);
                break;
            }
            case 6: {
                int D = gap + s / 2 + 2 * u, l = Math.max(2 * u, s / 2 + u);
                int L = ox - D, R = ox + tx + D, Tp = oy - D, B = oy + ty + D;
                rect(g, L, Tp, l, ty, col, o); rect(g, L, Tp, tx, l, col, o);
                rect(g, R - l, Tp, l, ty, col, o); rect(g, R - tx, Tp, tx, l, col, o);
                rect(g, L, B - ty, l, ty, col, o); rect(g, L, B - l, tx, l, col, o);
                rect(g, R - l, B - ty, l, ty, col, o); rect(g, R - tx, B - l, tx, l, col, o);
                break;
            }
            case 7: {
                for (int i = gap + 1; i <= gap + s; i++) {
                    rect(g, ox + i, oy + i, tx, ty, col, o);
                    rect(g, ox - i, oy + i, tx, ty, col, o);
                    rect(g, ox + i, oy - i, tx, ty, col, o);
                    rect(g, ox - i, oy - i, tx, ty, col, o);
                }
                break;
            }
            case 9: {
                int D = gap + s;
                rect(g, ox - D, oy - D, 2 * D + tx, ty, col, o);
                rect(g, ox - D, oy + D, 2 * D + tx, ty, col, o);
                rect(g, ox - D, oy - D, tx, 2 * D + ty, col, o);
                rect(g, ox + D, oy - D, tx, 2 * D + ty, col, o);
                break;
            }
            case 10: {
                for (int i = 0; i <= s; i++) {
                    rect(g, ox - i, oy + gap + i, tx, ty, col, o);
                    rect(g, ox + i, oy + gap + i, tx, ty, col, o);
                }
                break;
            }
            default: {
                rect(g, ox - gap - s, oy, s, ty, col, o);
                rect(g, ox + tx + gap, oy, s, ty, col, o);
                break;
            }
        }
        // kropka na środku: style „z kropką” albo opcja „Kropka na środku”
        if ((c.chStyle == 1 || c.chStyle == 4 || c.chDot) && c.chStyle != 2) {
            int d = Math.max(1, c.chDotSize) * u;
            if (c.chStyle == 1) d = Math.max(d, T); // w krzyżu kropka co najmniej tak gruba jak ramiona
            square(g, cx2, cy2, d, col, o);
        }
    }

    /** Kwadrat d×d dokładnie na środku. */
    private static void square(Gfx g, int cx2, int cy2, int d, int col, int o) {
        int dx = fit(d, cx2), dy = fit(d, cy2);
        rect(g, Math.floorDiv(cx2 - dx, 2), Math.floorDiv(cy2 - dy, 2), dx, dy, col, o);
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
