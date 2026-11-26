package pl.justminecraft.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//#if MC >= 1.21.9
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif

import java.util.ArrayList;
import java.util.List;

/**
 * Edytor JustHUD w grze. Przeciąganie widżetów (z przyciąganiem), klik = ustawienia widżetu,
 * kółko = rozmiar, prawy przycisk = styl, strzałki = przesunięcie o 1 px.
 * Panel z zakładkami: Widżety, Wygląd (motywy), Celownik, Klawisze. Panel można przesuwać za nagłówek.
 */
public class EditorScreen extends Screen {
    private static final int PW = 212, ROW = 13;
    private boolean panelHidden;
    private Widgets.Widget dragging, hovered;
    private int dragDX, dragDY;
    private double pressX, pressY;
    private boolean moved;
    private int listening = -1; // który klawisz ustawiamy
    private final long openedAt = Anim.now();
    private final List<Row> rows = new ArrayList<>();
    static int tab = 0;                  // pamiętana między otwarciami
    private String selected;              // id widżetu w ustawieniach (null = zakładki)
    private Widgets.Widget lastTouched;   // strzałki przesuwają ten widżet
    private int guideX = -1, guideY = -1; // linie przyciągania
    // przesuwanie panelu
    private boolean panelDrag;
    private double panelDX, panelDY;
    private double clickX, clickY;

    private interface Action { void run(int button); }

    private static final class Row {
        final int x, y, w, h;
        final Action action;
        Row(int x, int y, int w, int h, Action a) { this.x = x; this.y = y; this.w = w; this.h = h; this.action = a; }
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    public EditorScreen() {
        super(Component.literal("JustHUD"));
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        JustHud.save();
        super.onClose();
    }

    //#if MC >= 1.20.2
    @Override
    //#if MC >= 26.3
    public void extractBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {}
    //#else
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {}
    //#endif
    //#endif

    // ---------- kolory panelu (ciemny / jasny) ----------
    private int pBg, pBorder, pText, pDim, pHover, pChip;

    private void panelColors() {
        if (JustHud.config().editorLight) {
            pBg = 0xF5F7F8FB; pBorder = 0xFFD9DCE5; pText = 0xFF1B1E26; pDim = 0xFF6B7183; pHover = 0x14000000; pChip = 0xFFE6E8EF;
        } else {
            pBg = 0xF215171D; pBorder = 0xFF262A35; pText = 0xFFEEF0F6; pDim = 0xFF8B91A3; pHover = 0x22FFFFFF; pChip = 0xFF22252E;
        }
    }

    @Override
    //#if MC >= 26.3
    public void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
    //#else
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
    //#endif
        Gfx g = new Gfx(graphics);
        panelColors();
        Config c = JustHud.config();
        float open = Anim.easeOut(Anim.progress(openedAt, 280));
        g.fill(0, 0, width, height, ((int) (0x55 * open) << 24));
        if (dragging != null) onDrag(mouseX, mouseY);
        if (panelDrag) {
            c.panelX = (int) Math.round(mouseX - panelDX);
            c.panelY = (int) Math.round(mouseY - panelDY);
        }

        // linie środka ekranu i przyciągania
        if (dragging != null) {
            g.fill(width / 2, 0, width / 2 + 1, height, 0x22FFFFFF);
            g.fill(0, height / 2, width, height / 2 + 1, 0x22FFFFFF);
            if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, c.accent);
            if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, c.accent);
        }

        // podgląd celownika na środku ekranu
        if (c.crosshair || tab == 2) {
            Widgets.reset(g);
            Crosshair.draw(g, width / 2, height / 2, c, c.chColor);
        }

        // widżety
        hovered = null;
        for (Widgets.Widget w : Widgets.ALL) {
            if (!w.cfg().on) continue;
            int[] r = JustHud.drawWidget(g, w, true);
            if (r == null) continue;
            boolean hot = dragging == w || (dragging == null && !panelDrag && !inPanel(mouseX, mouseY) && mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3]);
            if (hot) hovered = w;
            boolean sel = w.id.equals(selected);
            g.outline(r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, hot || sel ? c.accent : 0x66FFFFFF);
        }
        Widgets.reset(g);
        if (hovered != null && dragging == null) {
            int[] r = JustHud.lastRects.get(hovered.id);
            if (r != null) {
                String info = hovered.name() + (hovered.styles() > 1 ? " · " + hovered.styleName(hovered.cfg().style) : "") + " · " + Math.round(hovered.cfg().scale * 100) + "%";
                int ty = r[1] + r[3] + 3 + 10 > height ? r[1] - 12 : r[1] + r[3] + 3;
                g.layer();
                g.panel(r[0], ty - 1, g.width(info) + 6, 11, 0xE00D0E12);
                g.text(info, r[0] + 3, ty, 0xFFEEF0F6);
            }
        }

        // panel (na osobnej warstwie – przykrywa widżety)
        g.layer();
        rows.clear();
        g.shadow = false;
        if (!panelHidden) drawPanel(g, mouseX, mouseY, open);
        else {
            String s = T.t("Tab – pokaż panel", "Tab – show panel");
            g.panel(6, 6, g.width(s) + 10, 14, pBg);
            g.text(s, 11, 9, pDim);
            rows.add(new Row(6, 6, g.width(s) + 10, 14, b -> panelHidden = false));
        }

        String hint = T.t("Przeciągnij: przesuń · klik: ustawienia · kółko: rozmiar · PPM: styl · strzałki: 1 px · Shift: bez przyciągania · Tab: panel · Esc: wyjdź",
                "Drag: move · click: settings · scroll: size · right click: style · arrows: 1 px · Shift: no snapping · Tab: panel · Esc: exit");
        float hs = Math.min(0.75f, (width - 16f) / Math.max(1, g.width(hint)));
        float hw = g.width(hint) * hs;
        g.panel(Math.round((width - hw) / 2 - 5), height - 14, Math.round(hw + 10), 11, 0xD00D0E12);
        g.push((width - hw) / 2f, height - 11.5f, hs);
        g.text(hint, 0, 0, 0xFF8B91A3);
        g.pop();
        g.shadow = c.shadow;
    }

    private boolean inPanel(double mx, double my) {
        for (Row r : rows) if (r.hit(mx, my)) return true;
        return !panelHidden && mx >= px && mx < px + PW * ps && my >= py && my < py + ph * ps;
    }

    // ---------- panel ----------
    // pozycja i skala na ekranie (rysujemy w lokalnych współrzędnych)
    private float px, py, ps = 1f;
    private int ph = 200;
    private boolean dry;   // przebieg „na sucho” – tylko liczy wysokość
    private int cy, lmx, lmy;
    private Gfx g;

    private void drawPanel(Gfx gfx, int smx, int smy, float open) {
        g = gfx;
        Config c = JustHud.config();
        // 1) wysokość treści
        dry = true;
        cy = 0;
        content(c);
        ph = cy + 6;
        dry = false;
        // 2) pozycja i skala
        ps = Math.min(1f, (height - 22f) / ph);
        float pw = PW * ps, phs = ph * ps;
        if (c.panelX < 0 || c.panelY < 0) {
            px = (width - pw) / 2f;
            py = Math.max(4f, (height - 18 - phs) / 2f);
        } else {
            px = Math.max(0, Math.min(width - pw, c.panelX));
            py = Math.max(0, Math.min(height - 16 - phs, c.panelY));
        }
        py += (1 - open) * 12;
        g.push(px, py, ps);
        lmx = Math.round((smx - px) / ps);
        lmy = Math.round((smy - py) / ps);
        g.round(0, 0, PW, ph, 6, pBg);
        g.roundBorder(0, 0, PW, ph, 6, pBorder);
        g.round(6, 0, PW - 12, 2, 1, c.accent);
        cy = 0;
        content(c);
        g.pop();
    }

    private void content(Config c) {
        // nagłówek (za niego przesuwa się panel)
        cy += 6;
        text("JustHUD", 6, cy, c.accent);
        String hide = T.t("ukryj (Tab)", "hide (Tab)");
        int hw = g.width(hide);
        if (!dry) rows.add(screenRow(0, 0, PW - hw - 12, 18, b -> {
            if (b == 2 || b == 1) { c.panelX = -1; c.panelY = -1; JustHud.save(); return; } // PPM: wyśrodkuj
            panelDrag = true;
            panelDX = clickX - px;
            panelDY = clickY - py;
        }));
        click(PW - hw - 6, cy, hw, hide, pDim, b -> panelHidden = true);
        String grip = "⠿";
        text(grip, 6 + g.width("JustHUD") + 5, cy, pDim);
        cy += 14;

        if (selected != null && Widgets.byId(selected) != null) { widgetPage(c, Widgets.byId(selected)); return; }

        // zakładki
        String[] tabs = { T.t("Widżety", "Widgets"), T.t("Wygląd", "Look"), T.t("Celownik", "Crosshair"), T.t("Klawisze", "Keys") };
        int tw = (PW - 12) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            int x = 6 + i * tw;
            boolean on = tab == i;
            if (!dry) {
                boolean hot = lmx >= x && lmx < x + tw && lmy >= cy && lmy < cy + 14;
                g.round(x + 1, cy, tw - 2, 14, 3, on ? c.accent : hot ? pHover : pChip);
                String s = g.fit(tabs[i], tw - 6);
                g.text(s, x + (tw - g.width(s)) / 2, cy + 3, on ? 0xFFFFFFFF : pText);
                rows.add(screenRow(x, cy, tw, 14, b -> { tab = idx; listening = -1; }));
            }
        }
        cy += 19;

        switch (tab) {
            case 0: widgetsTab(c); break;
            case 1: lookTab(c); break;
            case 2: crosshairTab(c); break;
            default: keysTab(c); break;
        }
        cy += 3;
        row(T.t("Gotowe", "Done"), c.accent, b -> onClose());
    }

    private void widgetsTab(Config c) {
        header(T.t("WIDŻETY", "WIDGETS"));
        for (Widgets.Widget w : Widgets.ALL) {
            Config.WidgetCfg wc = w.cfg();
            String gear = T.t("ustaw ›", "edit ›");
            int gw = g.width(gear);
            click(6, cy, PW - 12 - gw - 8, (wc.on ? "■ " : "□ ") + w.name(), wc.on ? pText : pDim, b -> { wc.on = !wc.on; JustHud.save(); });
            click(PW - 6 - gw, cy, gw, gear, pDim, b -> selected = w.id);
            cy += ROW;
        }
        cy += 2;
        small(T.t("Kliknij widżet na ekranie, żeby go ustawić.", "Click a widget on screen to edit it."));
    }

    private void lookTab(Config c) {
        header(T.t("MOTYW", "THEME"));
        // dwie kolumny: ciemne | jasne
        int colW = (PW - 12) / 2;
        List<Theme> dark = new ArrayList<>(), light = new ArrayList<>();
        for (Theme t : Theme.ALL) (t.light ? light : dark).add(t);
        small2(T.t("ciemne", "dark"), 6, cy);
        small2(T.t("jasne", "light"), 6 + colW, cy);
        cy += 9;
        int rowsN = Math.max(dark.size(), light.size());
        for (int i = 0; i < rowsN; i++) {
            if (i < dark.size()) themeChip(c, dark.get(i), 6, cy, colW - 2);
            if (i < light.size()) themeChip(c, light.get(i), 6 + colW, cy, colW - 2);
            cy += 12;
        }
        cy += 4;
        header(T.t("AKCENT", "ACCENT"));
        swatches(Config.ACCENTS, c.accent, false, col -> c.accent = col);
        cy += 3;
        row(T.t("Tło: ", "Background: ") + Math.round(c.background * 100) + "%", pText, b -> {
            c.background = cycleBg(c.background, b, false);
            JustHud.save();
        });
        toggle(T.t("Cień tekstu", "Text shadow"), c.shadow, v -> c.shadow = v);
        toggle(T.t("Animacje", "Animations"), c.animations, v -> c.animations = v);
        toggle(T.t("Przyciąganie przy przesuwaniu", "Snap when dragging"), c.snap, v -> c.snap = v);
        toggle(T.t("Jasny panel edytora", "Light editor panel"), c.editorLight, v -> c.editorLight = v);
        toggle(T.t("Przycisk w menu pauzy", "Button in pause menu"), c.pauseButton, v -> c.pauseButton = v);
        toggle(T.t("Muzyka tylko gdy gra", "Music only when playing"), c.hideMusicWhenIdle, v -> c.hideMusicWhenIdle = v);
        cy += 3;
        row(T.t("Przywróć domyślne", "Reset to defaults"), Widgets.BAD, b -> {
            Config d = Config.defaults();
            c.widgets = d.widgets; c.accent = d.accent; c.background = d.background; c.shadow = d.shadow; c.animations = d.animations;
            c.theme = d.theme; c.snap = d.snap;
            JustHud.save();
        });
    }

    private void themeChip(Config c, Theme t, int x, int y, int w) {
        boolean on = t.id.equals(c.theme);
        if (!dry) {
            boolean hot = lmx >= x && lmx < x + w && lmy >= y - 1 && lmy < y + 11;
            if (on || hot) g.round(x, y - 1, w, 12, 3, on ? (c.accent & 0x00FFFFFF) | 0x44000000 : pHover);
            // mała próbka karty
            int sw = 12, sh = 8, sx = x + 3, sy = y + 1;
            int fillC = t.fill && t.bgMul > 0 ? t.bgColor(Math.max(0.6f, c.background), c.accent) | 0xFF000000 : 0x00000000;
            if (!t.fill || t.bgMul == 0) g.round(sx, sy, sw, sh, 2, 0x55808080);
            else g.round(sx, sy, sw, sh, t.radius >= 99 ? 4 : Math.min(2, Math.max(0, t.radius < 0 ? 2 : t.radius)), fillC);
            if (t.border != 0) g.roundBorder(sx, sy, sw, sh, 2, t.borderColor(1f, c.accent));
            if (t.bar) g.fill(sx, sy, sx + 1, sy + sh, c.accent);
            g.fill(sx + 3, sy + 3, sx + sw - 3, sy + 4, t.light && t.bgMul > 0.5f ? t.text : 0xFFFFFFFF);
            g.text(g.fit(t.name(), w - sw - 10), sx + sw + 4, y + 1, on ? pText : pDim);
            rows.add(screenRow(x, y - 1, w, 12, b -> { c.theme = t.id; JustHud.save(); }));
        }
    }

    private void crosshairTab(Config c) {
        toggle(T.t("Własny celownik", "Custom crosshair"), c.crosshair, v -> c.crosshair = v);
        // podgląd
        int bh = 44;
        if (!dry) {
            g.round(6, cy, PW - 12, bh, 4, 0xFF5A7FA8);
            g.gradient(6, cy + bh / 2, PW - 6, cy + bh - 1, 0x00000000, 0x553A2A1A);
            g.fill(6, cy + bh - 12, PW - 6, cy + bh - 1, 0xFF4E7A3A);
            g.push(PW / 2f, cy + bh / 2f, 2f);
            Crosshair.draw(g, 0, 0, c, c.chColor);
            g.pop();
            if (c.chEntity) {
                g.push(PW - 26, cy + bh / 2f, 1f);
                Crosshair.draw(g, 0, 0, c, c.chEntityColor);
                g.pop();
            }
        }
        cy += bh + 4;
        row(T.t("Kształt: ", "Shape: ") + Crosshair.styleName(c.chStyle), pText, b -> { c.chStyle = cycle(c.chStyle, Crosshair.STYLES, b); JustHud.save(); });
        row(T.t("Długość: ", "Length: ") + c.chSize + "   " + T.t("(LPM +, PPM −)", "(LMB +, RMB −)"), pText, b -> { c.chSize = clamp(c.chSize + (b == 1 ? -1 : 1), 1, 14); JustHud.save(); });
        row(T.t("Przerwa: ", "Gap: ") + c.chGap, pText, b -> { c.chGap = clamp(c.chGap + (b == 1 ? -1 : 1), 0, 10); JustHud.save(); });
        row(T.t("Grubość: ", "Thickness: ") + c.chThick, pText, b -> { c.chThick = clamp(c.chThick + (b == 1 ? -1 : 1), 1, 4); JustHud.save(); });
        toggle(T.t("Obrys", "Outline"), c.chOutline, v -> c.chOutline = v);
        cy += 2;
        header(T.t("KOLOR", "COLOR"));
        swatches(Config.COLORS, c.chColor, false, col -> c.chColor = col);
        cy += 3;
        toggle(T.t("Inny kolor na stworzeniu", "Different color on mobs"), c.chEntity, v -> c.chEntity = v);
        if (c.chEntity) swatches(Config.COLORS, c.chEntityColor, false, col -> c.chEntityColor = col);
        toggle(T.t("Wskaźnik ładowania ataku", "Attack cooldown bar"), c.chCooldown, v -> c.chCooldown = v);
    }

    private void keysTab(Config c) {
        header(T.t("KLAWISZE  (PPM – usuń)", "KEYS  (right click – clear)"));
        String[] names = { T.t("Edytor", "Editor"), T.t("Play / pauza", "Play / pause"), T.t("Następny utwór", "Next track"), T.t("Poprzedni utwór", "Previous track"), T.t("Głośniej", "Volume up"), T.t("Ciszej", "Volume down") };
        int[] keys = { c.editorKey, c.playPauseKey, c.nextKey, c.prevKey, c.volUpKey, c.volDownKey };
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            String val = listening == i ? T.t("> naciśnij klawisz <", "> press a key <") : keyName(keys[i]);
            row(names[i] + ": " + val, listening == i ? c.accent : pText, b -> listening = b == 1 && idx > 0 ? clearKey(idx) : idx);
        }
        cy += 2;
        small(T.t("Edytor otworzysz też z menu pauzy (przycisk w lewym górnym rogu).", "You can also open the editor from the pause menu (top-left button)."));
    }

    // ---------- ustawienia jednego widżetu ----------
    private void widgetPage(Config c, Widgets.Widget w) {
        Config.WidgetCfg wc = w.cfg();
        click(6, cy, PW - 12, "‹ " + T.t("Wróć", "Back"), pDim, b -> selected = null);
        cy += ROW;
        text(w.name(), 6, cy, pText);
        cy += 13;
        toggle(T.t("Widoczny", "Visible"), wc.on, v -> wc.on = v);
        if (w.styles() > 1) row(T.t("Styl: ", "Style: ") + w.styleName(wc.style), pText, b -> { wc.style = cycle(wc.style, w.styles(), b); JustHud.save(); });
        String th = wc.theme == null || wc.theme.isEmpty() ? T.t("jak wszystkie (", "global (") + Theme.get(c.theme).name() + ")" : Theme.get(wc.theme).name();
        row(T.t("Motyw: ", "Theme: ") + th, pText, b -> {
            int n = Theme.ALL.size() + 1;
            int cur = wc.theme == null || wc.theme.isEmpty() ? 0 : Theme.index(wc.theme) + 1;
            cur = cycle(cur, n, b);
            wc.theme = cur == 0 ? "" : Theme.ALL.get(cur - 1).id;
            JustHud.save();
        });
        row(T.t("Tło: ", "Background: ") + (wc.background < 0 ? T.t("jak wszystkie", "global") : Math.round(wc.background * 100) + "%"), pText, b -> {
            wc.background = cycleBg(wc.background, b, true);
            JustHud.save();
        });
        row(T.t("Rozmiar: ", "Size: ") + Math.round(wc.scale * 100) + "%   " + T.t("(LPM +, PPM −)", "(LMB +, RMB −)"), pText, b -> {
            wc.scale = Math.max(0.5f, Math.min(2.5f, Math.round((wc.scale + (b == 1 ? -0.1f : 0.1f)) * 10) / 10f));
            JustHud.save();
        });
        cy += 2;
        header(T.t("KOLOR TEKSTU", "TEXT COLOR"));
        swatches(Config.COLORS, wc.textColor, true, col -> wc.textColor = col);
        cy += 3;
        row(T.t("Wyśrodkuj w poziomie", "Center horizontally"), pText, b -> {
            int row = wc.anchor / 3;
            wc.anchor = row * 3 + 1;
            wc.x = 0;
            JustHud.save();
        });
        row(T.t("Przywróć pozycję i wygląd", "Reset position and look"), Widgets.BAD, b -> {
            Config.WidgetCfg d = Config.defaults().widgets.get(w.id);
            if (d != null) { wc.anchor = d.anchor; wc.x = d.x; wc.y = d.y; }
            wc.scale = 1f; wc.style = 0; wc.theme = ""; wc.textColor = 0; wc.background = -1f;
            JustHud.save();
        });
        cy += 3;
        row(T.t("Gotowe", "Done"), c.accent, b -> selected = null);
    }

    // ---------- elementy panelu ----------
    private void text(String s, int x, int y, int color) { if (!dry) g.text(s, x, y, color); }

    private void header(String s) {
        if (!dry) g.small(s, 6, cy, pDim);
        cy += 9;
    }

    private void small(String s) {
        if (!dry) g.small(g.fit(s, Math.round((PW - 12) / 0.75f)), 6, cy, pDim);
        cy += 9;
    }

    private void small2(String s, int x, int y) { if (!dry) g.small(s, x, y, pDim); }

    private void row(String s, int color, Action a) {
        click(6, cy, PW - 12, s, color, a);
        cy += ROW;
    }

    private interface BoolSet { void set(boolean v); }

    private void toggle(String label, boolean value, BoolSet set) {
        if (!dry) {
            int x = PW - 6 - 16, y = cy;
            int acc = JustHud.config().accent;
            g.round(x, y, 16, 9, 4, value ? acc : pChip);
            g.round(value ? x + 8 : x + 1, y + 1, 7, 7, 3, 0xFFFFFFFF);
        }
        click(6, cy, PW - 12, label, pText, b -> { set.set(!value); JustHud.save(); });
        cy += ROW;
    }

    private interface IntSet { void set(int v); }

    private void swatches(int[] colors, int current, boolean withDefault, IntSet set) {
        int x = 6, size = 10, step = 13;
        if (withDefault) {
            final int sx = x;
            if (!dry) {
                g.panel(sx, cy, size, size, pChip);
                g.fill(sx + 2, cy + size - 3, sx + size - 2, cy + size - 2, 0xFFFF3D5E);
                if (current == 0) g.outline(sx - 1, cy - 1, size + 2, size + 2, pText);
                rows.add(screenRow(sx, cy, size, size, b -> { set.set(0); JustHud.save(); }));
            }
            x += step;
        }
        for (int col : colors) {
            final int cc = col, sx = x;
            if (!dry) {
                g.panel(sx, cy, size, size, col);
                if (col == current) g.outline(sx - 1, cy - 1, size + 2, size + 2, pText);
                else if ((col & 0xFFFFFF) == 0xFFFFFF || (col & 0xFFFFFF) == 0x111111) g.outline(sx, cy, size, size, 0x40808080);
                rows.add(screenRow(sx, cy, size, size, b -> { set.set(cc); JustHud.save(); }));
            }
            x += step;
        }
        cy += size + 3;
    }

    private void click(int x, int y, int w, String s, int color, Action a) {
        if (dry) return;
        Row local = new Row(x - 2, y - 2, w + 4, ROW - 1, a);
        if (local.hit(lmx, lmy)) g.round(local.x, local.y, local.w, local.h, 2, pHover);
        g.text(g.fit(s, w), x, y, color);
        rows.add(screenRow(local.x, local.y, local.w, local.h, a));
    }

    /** Wiersz panelu w lokalnych współrzędnych → prostokąt na ekranie. */
    private Row screenRow(int x, int y, int w, int h, Action a) {
        return new Row(Math.round(px + x * ps), Math.round(py + y * ps), Math.max(1, Math.round(w * ps)), Math.max(1, Math.round(h * ps)), a);
    }

    private static int cycle(int v, int n, int button) { return ((v + (button == 1 ? -1 : 1)) % n + n) % n; }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    /** Następne tło z listy; withGlobal dodaje „jak wszystkie” (-1). */
    private static float cycleBg(float cur, int button, boolean withGlobal) {
        int n = Config.BACKGROUNDS.length + (withGlobal ? 1 : 0);
        int i = 0;
        if (withGlobal && cur < 0) i = 0;
        else for (int k = 0; k < Config.BACKGROUNDS.length; k++) if (Math.abs(Config.BACKGROUNDS[k] - cur) < 0.01f) i = k + (withGlobal ? 1 : 0);
        i = cycle(i, n, button);
        if (withGlobal) return i == 0 ? -1f : Config.BACKGROUNDS[i - 1];
        return Config.BACKGROUNDS[i];
    }

    private int clearKey(int idx) {
        Config c = JustHud.config();
        if (idx == 1) c.playPauseKey = -1;
        if (idx == 2) c.nextKey = -1;
        if (idx == 3) c.prevKey = -1;
        if (idx == 4) c.volUpKey = -1;
        if (idx == 5) c.volDownKey = -1;
        JustHud.save();
        return -1;
    }

    static String keyName(int key) {
        if (key <= 0) return "—";
        try {
            //#if MC >= 26.3
            return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
            //#else
            return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
            //#endif
        } catch (Throwable e) {
            return "#" + key;
        }
    }

    // ---------- obsługa myszy i klawiatury (wspólna dla wszystkich wersji) ----------
    private boolean onClick(double mx, double my, int button) {
        clickX = mx;
        clickY = my;
        for (Row r : new ArrayList<>(rows)) {
            if (r.hit(mx, my)) { r.action.run(button); return true; }
        }
        if (hovered != null) {
            lastTouched = hovered;
            if (button == 1) {
                Config.WidgetCfg c = hovered.cfg();
                c.style = (c.style + 1) % Math.max(1, hovered.styles());
                JustHud.save();
                return true;
            }
            if (button == 2) { selected = hovered.id; panelHidden = false; return true; }
            if (button == 0) {
                int[] r = rect(hovered);
                if (r != null) {
                    dragging = hovered;
                    dragDX = (int) mx - r[0];
                    dragDY = (int) my - r[1];
                    pressX = mx;
                    pressY = my;
                    moved = false;
                }
                return true;
            }
        }
        return false;
    }

    private int[] rect(Widgets.Widget w) { return JustHud.lastRects.get(w.id); }

    private boolean onDrag(double mx, double my) {
        if (panelDrag) return true;
        if (dragging == null) return false;
        if (Math.abs(mx - pressX) + Math.abs(my - pressY) > 2) moved = true;
        if (!moved) return true;
        Config.WidgetCfg c = dragging.cfg();
        int[] sz = lastSize(dragging);
        if (sz == null) return true;
        int W = Math.round(sz[0] * c.scale), H = Math.round(sz[1] * c.scale);
        int left = Math.max(0, Math.min(width - W, (int) mx - dragDX));
        int topY = Math.max(0, Math.min(height - H, (int) my - dragDY));
        guideX = -1;
        guideY = -1;
        if (JustHud.config().snap && !JustHud.isDown(InputConstants.KEY_LSHIFT) && !JustHud.isDown(InputConstants.KEY_RSHIFT)) {
            // kandydaci: {nowa_lewa_krawędź, x linii}
            List<int[]> xs = new ArrayList<>(), ys = new ArrayList<>();
            xs.add(new int[] { 0, 0 }); xs.add(new int[] { width - W, width - 1 }); xs.add(new int[] { (width - W) / 2, width / 2 });
            ys.add(new int[] { 0, 0 }); ys.add(new int[] { height - H, height - 1 }); ys.add(new int[] { (height - H) / 2, height / 2 });
            for (Widgets.Widget o : Widgets.ALL) {
                if (o == dragging || !o.cfg().on) continue;
                int[] r = rect(o);
                if (r == null) continue;
                xs.add(new int[] { r[0], r[0] }); xs.add(new int[] { r[0] + r[2] - W, r[0] + r[2] });
                xs.add(new int[] { r[0] + r[2] + 2, r[0] + r[2] + 1 }); xs.add(new int[] { r[0] - W - 2, r[0] - 1 });
                ys.add(new int[] { r[1], r[1] }); ys.add(new int[] { r[1] + r[3] - H, r[1] + r[3] });
                ys.add(new int[] { r[1] + r[3] + 2, r[1] + r[3] + 1 }); ys.add(new int[] { r[1] - H - 2, r[1] - 1 });
            }
            int best = 5;
            for (int[] k : xs) if (Math.abs(k[0] - left) < best) { best = Math.abs(k[0] - left); left = k[0]; guideX = k[1]; }
            best = 5;
            for (int[] k : ys) if (Math.abs(k[0] - topY) < best) { best = Math.abs(k[0] - topY); topY = k[0]; guideY = k[1]; }
            left = Math.max(0, Math.min(width - W, left));
            topY = Math.max(0, Math.min(height - H, topY));
        }
        setPos(c, left, topY, W, H);
        return true;
    }

    /** Zapisuje pozycję względem najbliższej kotwicy (siatka 3×3). */
    private void setPos(Config.WidgetCfg c, int left, int topY, int W, int H) {
        int cx = left + W / 2, cyy = topY + H / 2;
        int col = cx < width / 3 ? 0 : cx < 2 * width / 3 ? 1 : 2;
        int row = cyy < height / 3 ? 0 : cyy < 2 * height / 3 ? 1 : 2;
        c.anchor = row * 3 + col;
        c.x = left - (col == 0 ? 0 : col == 1 ? (width - W) / 2 : width - W);
        c.y = topY - (row == 0 ? 0 : row == 1 ? (height - H) / 2 : height - H);
    }

    private boolean onRelease() {
        if (panelDrag) {
            panelDrag = false;
            JustHud.save();
            return true;
        }
        if (dragging == null) return false;
        if (!moved) { selected = dragging.id; panelHidden = false; } // klik bez przesuwania = ustawienia widżetu
        dragging = null;
        guideX = guideY = -1;
        JustHud.save();
        return true;
    }

    private boolean onScroll(double amount) {
        if (hovered == null) return false;
        Config.WidgetCfg c = hovered.cfg();
        c.scale = Math.max(0.5f, Math.min(2.5f, Math.round((c.scale + (amount > 0 ? 0.1f : -0.1f)) * 10) / 10f));
        JustHud.save();
        return true;
    }

    private boolean onKey(int key) {
        if (listening >= 0) {
            Config c = JustHud.config();
            if (key != InputConstants.KEY_ESCAPE) {
                if (listening == 0) c.editorKey = key;
                if (listening == 1) c.playPauseKey = key;
                if (listening == 2) c.nextKey = key;
                if (listening == 3) c.prevKey = key;
                if (listening == 4) c.volUpKey = key;
                if (listening == 5) c.volDownKey = key;
                JustHud.save();
            }
            listening = -1;
            return true;
        }
        if (key == InputConstants.KEY_TAB) { panelHidden = !panelHidden; return true; }
        if (key == InputConstants.KEY_ESCAPE && selected != null) { selected = null; return true; }
        // strzałki: przesunięcie zaznaczonego / ostatnio dotkniętego widżetu o 1 px
        Widgets.Widget t = selected != null ? Widgets.byId(selected) : hovered != null ? hovered : lastTouched;
        if (t != null) {
            int dx = key == InputConstants.KEY_LEFT ? -1 : key == InputConstants.KEY_RIGHT ? 1 : 0;
            int dy = key == InputConstants.KEY_UP ? -1 : key == InputConstants.KEY_DOWN ? 1 : 0;
            if (dx != 0 || dy != 0) {
                int[] r = rect(t);
                if (r != null) {
                    setPos(t.cfg(), Math.max(0, Math.min(width - r[2], r[0] + dx)), Math.max(0, Math.min(height - r[3], r[1] + dy)), r[2], r[3]);
                    JustHud.save();
                }
                return true;
            }
        }
        // klawisz edytora zamyka (ale nie zaraz po otwarciu – przytrzymany klawisz powtarza naciśnięcie)
        if (key == JustHud.config().editorKey) {
            if (Anim.now() - openedAt > 350) onClose();
            return true;
        }
        return false;
    }

    // rozmiary widżetów z ostatniej klatki (do przeciągania)
    private int[] lastSize(Widgets.Widget w) {
        return JustHud.lastSizes.get(w.id);
    }

    //#if MC >= 1.21.9
    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        return onClick(e.x(), e.y(), JustHud.button(e.button())) || super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        return onRelease() || super.mouseReleased(e);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        return onDrag(e.x(), e.y()) || super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        return onKey(e.key()) || super.keyPressed(e);
    }
    //#else
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return onClick(mx, my, JustHud.button(button)) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return onRelease() || super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return onDrag(mx, my) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return onKey(key) || super.keyPressed(key, scan, mods);
    }
    //#endif

    //#if MC >= 1.20.2
    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        return onScroll(v) || super.mouseScrolled(mx, my, h, v);
    }
    //#else
    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        return onScroll(amount) || super.mouseScrolled(mx, my, amount);
    }
    //#endif
}
