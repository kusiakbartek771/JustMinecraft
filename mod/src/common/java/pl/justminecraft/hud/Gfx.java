package pl.justminecraft.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Rysowanie niezależne od wersji (różnice API Minecrafta są tylko tutaj). */
public final class Gfx {
    public final GuiGraphics g;
    public final Font font;
    public float alpha = 1f;
    /** cień tekstu (zależy od ustawienia i motywu) */
    public boolean shadow;
    /** tekst wielkimi literami (opcja widżetu) */
    public boolean upper;
    /** tęczowy tekst (opcja widżetu) – dotyczy tekstu w głównym kolorze widżetu */
    public boolean chroma;

    public Gfx(GuiGraphics g) {
        this.g = g;
        this.font = Minecraft.getInstance().font;
        this.shadow = JustHud.config().shadow;
    }

    /** Kolor z przezroczystością całego widżetu. */
    public int a(int argb) {
        int al = Math.round(((argb >>> 24) & 0xFF) * alpha);
        return (Math.max(0, Math.min(255, al)) << 24) | (argb & 0xFFFFFF);
    }

    public void fill(int x1, int y1, int x2, int y2, int argb) {
        if (x2 <= x1 || y2 <= y1) return;
        g.fill(x1, y1, x2, y2, a(argb));
    }

    /** Prostokąt z zaokrąglonymi rogami (1 px), jak panele w JustMusic. */
    public void panel(int x, int y, int w, int h, int argb) {
        fill(x + 1, y, x + w - 1, y + h, argb);
        fill(x, y + 1, x + 1, y + h - 1, argb);
        fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    /** Zaokrąglony prostokąt (promień w pikselach GUI) – jak karty w JustMusic. */
    public void round(int x, int y, int w, int h, int r, int argb) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            fill(x + in, y + i, x + w - in, y + i + 1, argb);
            fill(x + in, y + h - 1 - i, x + w - in, y + h - i, argb);
        }
        fill(x, y + r, x + w, y + h - r, argb);
    }

    /** Obramowanie zaokrąglonego prostokąta (1 px). */
    public void roundBorder(int x, int y, int w, int h, int r, int argb) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        int in0 = inset(r, 0);
        fill(x + in0, y, x + w - in0, y + 1, argb);
        fill(x + in0, y + h - 1, x + w - in0, y + h, argb);
        fill(x, y + r, x + 1, y + h - r, argb);
        fill(x + w - 1, y + r, x + w, y + h - r, argb);
        for (int i = 1; i <= r && r > 0; i++) {
            int in = i == r ? 0 : inset(r, i), prev = inset(r, i - 1);
            int a0 = in, a1 = Math.max(in + 1, prev);           // [a0, a1)
            fill(x + a0, y + i, x + a1, y + i + 1, argb);
            fill(x + w - a1, y + i, x + w - a0, y + i + 1, argb);
            fill(x + a0, y + h - 1 - i, x + a1, y + h - i, argb);
            fill(x + w - a1, y + h - 1 - i, x + w - a0, y + h - i, argb);
        }
    }

    private static int inset(int r, int row) {
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    /** Pionowy gradient (np. okładka w kolorach Just: fiolet → róż). */
    public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        g.fillGradient(x1, y1, x2, y2, a(top), a(bottom));
    }

    /** Mały tekst (75%) – podpisy i czasy jak w JustMusic. */
    public void small(String s, float x, float y, int argb) {
        push(x, y, 0.75f);
        text(s, 0, 0, argb);
        pop();
    }

    public int smallWidth(String s) { return Math.round(font.width(up(s)) * 0.75f); }

    public void outline(int x, int y, int w, int h, int argb) {
        fill(x, y, x + w, y + 1, argb);
        fill(x, y + h - 1, x + w, y + h, argb);
        fill(x, y + 1, x + 1, y + h - 1, argb);
        fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    private String up(String s) { return upper && s != null ? s.toUpperCase(java.util.Locale.ROOT) : s; }

    public int text(String s, int x, int y, int argb) {
        s = up(s);
        int c = a(argb);
        if (((c >>> 24) & 0xFF) < 8) return x + font.width(s);
        if (chroma && (argb & 0xFFFFFF) == (Widgets.TEXT & 0xFFFFFF)) {
            // tęcza przesuwa się po literach (jak chroma w Lunar)
            float t = (Anim.now() % 3000L) / 3000f;
            int cx = x;
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                String ch = new String(Character.toChars(cp));
                int col = (c & 0xFF000000) | Anim.hue(t - cx / 160f, 0.6f);
                draw(ch, cx, y, col);
                cx += font.width(ch);
                i += Character.charCount(cp);
            }
            return cx;
        }
        draw(s, x, y, c);
        return x + font.width(s);
    }

    private void draw(String s, int x, int y, int c) {
        //#if MC >= 26.3
        g.text(font, s, x, y, c, shadow);
        //#else
        g.drawString(font, s, x, y, c, shadow);
        //#endif
    }

    public int width(String s) { return font.width(up(s)); }

    /** Tekst przycięty do szerokości (z „…”). */
    public String fit(String s, int max) {
        if (s == null) return "";
        s = up(s);
        if (font.width(s) <= max) return s;
        String dots = "…";
        int w = max - font.width(dots);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (font.width(b.toString() + s.charAt(i)) > w) break;
            b.append(s.charAt(i));
        }
        return b.toString().trim() + dots;
    }

    public void item(ItemStack stack, int x, int y) {
        //#if MC >= 26.3
        g.item(stack, x, y);
        g.itemDecorations(font, stack, x, y);
        //#else
        g.renderItem(stack, x, y);
        g.renderItemDecorations(font, stack, x, y);
        //#endif
    }

    /** Ikona efektu mikstury (Holder albo MobEffect – zależnie od wersji); false = brak ikony. */
    public boolean effect(Object effect, int x, int y, int size) {
        if (effect == null) return false;
        try {
            //#if MC >= 26.3
            @SuppressWarnings("unchecked")
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) effect;
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.client.gui.Hud.getMobEffectSprite(h), x, y, size, size);
            //#elif MC >= 1.21.6
            @SuppressWarnings("unchecked")
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) effect;
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.client.gui.Gui.getMobEffectSprite(h), x, y, size, size);
            //#elif MC >= 1.20.5
            @SuppressWarnings("unchecked")
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) effect;
            g.blit(x, y, 0, size, size, Minecraft.getInstance().getMobEffectTextures().get(h));
            //#else
            g.blit(x, y, 0, size, size, Minecraft.getInstance().getMobEffectTextures().get((net.minecraft.world.effect.MobEffect) effect));
            //#endif
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Okrąg o promieniu r (grubość t) – z poziomych odcinków, bez tekstur. */
    public void ring(int cx, int cy, float r, int t, int argb) {
        float ro = r + 0.5f, ri = Math.max(0, r + 0.5f - t);
        int R = (int) Math.ceil(ro);
        for (int dy = -R; dy < R; dy++) {
            float yc = dy + 0.5f;
            float xo = (float) Math.sqrt(Math.max(0, ro * ro - yc * yc));
            float xi = yc * yc < ri * ri ? (float) Math.sqrt(ri * ri - yc * yc) : -1;
            int o = Math.round(xo);
            if (o <= 0) continue;
            if (xi < 0) { fill(cx - o, cy + dy, cx + o, cy + dy + 1, argb); continue; }
            int i = Math.round(xi);
            fill(cx - o, cy + dy, cx - i, cy + dy + 1, argb);
            fill(cx + i, cy + dy, cx + o, cy + dy + 1, argb);
        }
    }

    /**
     * Okrąg o środku (cx2/2, cy2/2) – środek może wypadać w połowie piksela. ro = promień zewnętrzny, t = grubość.
     * Każdy wiersz jest symetryczny względem środka (bez zaokrągleń „w jedną stronę”).
     */
    public void ring2(int cx2, int cy2, float ro, float t, int argb) {
        float cy = cy2 / 2f, ri = Math.max(0, ro - t);
        int y0 = (int) Math.floor(cy - ro), y1 = (int) Math.ceil(cy + ro);
        for (int y = y0; y < y1; y++) {
            float yc = y + 0.5f - cy;
            if (yc * yc >= ro * ro) continue;
            int xo = half(cx2, (float) Math.sqrt(ro * ro - yc * yc));
            if (xo <= 0) continue;
            int L = (cx2 - xo) / 2, R = (cx2 + xo) / 2;
            if (yc * yc < ri * ri) {
                int xi = half(cx2, (float) Math.sqrt(ri * ri - yc * yc));
                int il = (cx2 - xi) / 2, ir = (cx2 + xi) / 2;
                if (il <= L || ir >= R) { fill(L, y, R, y + 1, argb); continue; }
                fill(L, y, il, y + 1, argb);
                fill(ir, y, R, y + 1, argb);
            } else fill(L, y, R, y + 1, argb);
        }
    }

    /** Podwojona połowa szerokości wiersza, zaokrąglona do parzystości cx2 (żeby brzegi były w pełnych pikselach). */
    private static int half(int cx2, float x) {
        int p = cx2 & 1;
        int v = Math.round((2 * x - p) / 2f) * 2 + p;
        return Math.max(p, v);
    }

    public void push(float x, float y, float scale) {
        //#if MC >= 1.21.6
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        //#else
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        //#endif
    }

    public void pop() {
        //#if MC >= 1.21.6
        g.pose().popMatrix();
        //#else
        g.pose().popPose();
        //#endif
    }

    /** Następna warstwa: wszystko narysowane dalej przykryje to, co już jest (także tekst). */
    public void layer() {
        //#if MC >= 1.21.6
        g.nextStratum();
        //#else
        g.flush();
        //#endif
    }

    public int screenW() { return g.guiWidth(); }
    public int screenH() { return g.guiHeight(); }
}
