package pl.justminecraft.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//#if MC >= 1.21.9
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif

import java.util.ArrayList;
import java.util.List;

/**
 * Lista widżetów w stylu Lunar: kategorie, wyszukiwarka, siatka kart z podglądem i przyciskiem
 * WŁĄCZONY / WYŁĄCZONY, zębatka → strona opcji widżetu (suwaki, kolory, przełączniki).
 */
public class ModsScreen extends Screen {
    private final Screen parent;
    private String sel;                 // id widżetu na stronie opcji (null = siatka)
    private int cat = -1;               // -1 wszystkie, -2 włączone, 0.. kategorie
    private String query = "";
    private float scroll, scrollTarget;
    private int contentH, viewH;
    private EditBox search;
    private final long openedAt = Anim.now();
    private final List<Row> rows = new ArrayList<>();
    private Slider active;

    // układ
    private int px, py, pw, ph, sideW = 92, headH = 28;
    // kolory
    private int pBg, pBorder, pText, pDim, pHover, pChip, pCard;

    private interface Action { void run(int button); }

    private static final class Row {
        final int x, y, w, h;
        final Action action;
        Row(int x, int y, int w, int h, Action a) { this.x = x; this.y = y; this.w = w; this.h = h; this.action = a; }
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private interface FloatSet { void set(float v); }

    private static final class Slider {
        final int x, w;
        final float min, max, step;
        final FloatSet set;
        Slider(int x, int w, float min, float max, float step, FloatSet set) { this.x = x; this.w = w; this.min = min; this.max = max; this.step = step; this.set = set; }
        void apply(double mx) {
            float p = (float) Math.max(0, Math.min(1, (mx - x) / Math.max(1, w)));
            float v = min + (max - min) * p;
            v = Math.round(v / step) * step;
            set.set(Math.max(min, Math.min(max, v)));
        }
    }

    public ModsScreen(Screen parent, String widget) {
        super(Component.literal("JustHUD"));
        this.parent = parent;
        this.sel = widget;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        layout();
        search = new EditBox(font, px + pw - 150, py + 9, 112, 11, Component.literal(""));
        search.setBordered(false);
        search.setHint(Component.literal(T.t("Szukaj…", "Search…")));
        search.setValue(query);
        search.setResponder(v -> { query = v; scrollTarget = 0; });
        addRenderableWidget(search);
    }

    private void layout() {
        pw = Math.min(width - 12, 460);
        ph = Math.min(height - 12, 300);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        sideW = pw < 360 ? 74 : 92;
    }

    @Override
    public void onClose() {
        JustHud.save();
        JustHud.setScreen(Minecraft.getInstance(), parent);
    }

    //#if MC >= 1.20.2
    @Override
    //#if MC >= 26.3
    public void extractBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {}
    //#else
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {}
    //#endif
    //#endif

    private void colors() {
        if (JustHud.config().editorLight) {
            pBg = 0xF7F7F8FB; pBorder = 0xFFD9DCE5; pText = 0xFF1B1E26; pDim = 0xFF6B7183; pHover = 0x14000000; pChip = 0xFFE6E8EF; pCard = 0xFFFFFFFF;
        } else {
            pBg = 0xF515171D; pBorder = 0xFF262A35; pText = 0xFFEEF0F6; pDim = 0xFF8B91A3; pHover = 0x22FFFFFF; pChip = 0xFF22252E; pCard = 0xFF1C1F27;
        }
    }

    @Override
    //#if MC >= 26.3
    public void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
    //#else
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
    //#endif
        Gfx g = new Gfx(graphics);
        colors();
        layout();
        Config c = JustHud.config();
        float open = Anim.easeOut(Anim.progress(openedAt, 260));
        if (active != null) active.apply(mouseX);
        scroll = Anim.approach(scroll, scrollTarget, 18f, 1 / 60f);
        g.fill(0, 0, width, height, (Math.round(0x88 * open) << 24));
        rows.clear();
        g.shadow = false;

        // panel
        g.round(px, py, pw, ph, 8, pBg);
        g.roundBorder(px, py, pw, ph, 8, pBorder);
        // nagłówek
        g.round(px + 10, py + 7, 15, 15, 4, c.accent);
        g.gradient(px + 11, py + 12, px + 24, py + 21, 0x00000000, 0x90F0509F);
        g.text("J", px + 15, py + 11, 0xFFFFFFFF);
        g.text("JustHUD", px + 30, py + 8, pText);
        g.small(sel == null ? T.t("Widżety", "Widgets") : T.t("Opcje widżetu", "Widget options"), px + 30, py + 18, pDim);
        // pole wyszukiwania
        boolean grid = sel == null;
        search.visible = grid;
        if (grid) {
            g.round(px + pw - 156, py + 6, 122, 16, 4, pChip);
            search.setX(px + pw - 150);
            search.setY(py + 10);
            search.setTextColor(pText);
        }
        // zamknij
        hot(g, px + pw - 26, py + 6, 18, 16, mouseX, mouseY);
        g.text("✕", px + pw - 21, py + 10, pDim);
        rows.add(new Row(px + pw - 26, py + 6, 18, 16, b -> onClose()));
        g.fill(px + 8, py + headH, px + pw - 8, py + headH + 1, pBorder);

        sidebar(g, c, mouseX, mouseY);

        int cx = px + sideW + 8, cy = py + headH + 6, cw = pw - sideW - 16, ch = ph - headH - 12;
        viewH = ch;
        g.layer();
        g.g.enableScissor(cx, cy, cx + cw, cy + ch);
        if (grid) grid(g, c, cx, cy, cw, ch, mouseX, mouseY);
        else options(g, c, Widgets.byId(sel), cx, cy, cw, ch, mouseX, mouseY);
        g.g.disableScissor();
        // pasek przewijania
        if (contentH > ch) {
            float p = scroll / Math.max(1, contentH - ch);
            int bh = Math.max(16, ch * ch / contentH);
            int by = cy + Math.round((ch - bh) * p);
            g.round(px + pw - 6, by, 2, bh, 1, pDim & 0x80FFFFFF);
        }
        g.shadow = c.shadow;
        Widgets.reset(g);
        g.layer();
        //#if MC >= 26.3
        super.extractRenderState(graphics, mouseX, mouseY, partial);
        //#else
        super.render(graphics, mouseX, mouseY, partial);
        //#endif
    }

    private void hot(Gfx g, int x, int y, int w, int h, int mx, int my) {
        if (mx >= x && mx < x + w && my >= y && my < y + h) g.round(x, y, w, h, 3, pHover);
    }

    // ---------- lewa kolumna ----------
    private void sidebar(Gfx g, Config c, int mx, int my) {
        int x = px + 8, y = py + headH + 8, w = sideW - 8;
        int[] ids = { -1, -2, Widgets.CAT_MUSIC, Widgets.CAT_PVP, Widgets.CAT_INFO, Widgets.CAT_PLAYER };
        for (int id : ids) {
            String name = id == -1 ? T.t("Wszystkie", "All") : id == -2 ? T.t("Włączone", "Enabled") : Widgets.categoryName(id);
            int n = 0;
            for (Widgets.Widget wd : Widgets.ALL) if (id == -1 || (id == -2 ? wd.cfg().on : wd.category() == id)) n++;
            boolean on = cat == id && sel == null;
            if (on) g.round(x, y, w, 15, 4, c.accent);
            else hot(g, x, y, w, 15, mx, my);
            g.text(g.fit(name, w - 22), x + 6, y + 4, on ? 0xFFFFFFFF : pText);
            String ns = String.valueOf(n);
            g.small(ns, x + w - 6 - g.smallWidth(ns), y + 5, on ? 0xDDFFFFFF : pDim);
            final int cid = id;
            rows.add(new Row(x, y, w, 15, b -> { cat = cid; sel = null; scrollTarget = 0; }));
            y += 17;
        }
        // na dole: układ i wygląd
        int by = py + ph - 8 - 15;
        String edit = T.t("✎ Układ HUD", "✎ HUD layout");
        g.round(x, by, w, 15, 4, pChip);
        hot(g, x, by, w, 15, mx, my);
        g.text(g.fit(edit, w - 8), x + 5, by + 4, pText);
        rows.add(new Row(x, by, w, 15, b -> {
            JustHud.save();
            JustHud.setScreen(Minecraft.getInstance(), parent instanceof EditorScreen ? parent : new EditorScreen());
        }));
        by -= 18;
        int onCount = 0;
        for (Widgets.Widget wd : Widgets.ALL) if (wd.cfg().on) onCount++;
        g.small(onCount + "/" + Widgets.ALL.size() + T.t(" włączonych", " enabled"), x + 2, by + 6, pDim);
    }

    // ---------- siatka kart ----------
    private void grid(Gfx g, Config c, int x0, int y0, int w, int h, int mx, int my) {
        List<Widgets.Widget> list = new ArrayList<>();
        String q = query.trim().toLowerCase();
        for (Widgets.Widget wd : Widgets.ALL) {
            if (cat == -2 && !wd.cfg().on) continue;
            if (cat >= 0 && wd.category() != cat) continue;
            if (!q.isEmpty() && !wd.name().toLowerCase().contains(q) && !wd.description().toLowerCase().contains(q) && !wd.id.contains(q)) continue;
            list.add(wd);
        }
        int gap = 6, min = 96;
        int cols = Math.max(1, (w + gap) / (min + gap));
        int cardW = (w - gap * (cols - 1)) / cols, cardH = 92;
        contentH = ((list.size() + cols - 1) / cols) * (cardH + gap) - gap;
        clampScroll();
        int sy = Math.round(scroll);
        if (list.isEmpty()) {
            String s = T.t("Nic nie znaleziono", "Nothing found");
            g.text(s, x0 + (w - g.width(s)) / 2, y0 + 30, pDim);
        }
        for (int i = 0; i < list.size(); i++) {
            Widgets.Widget wd = list.get(i);
            int x = x0 + (i % cols) * (cardW + gap), y = y0 + (i / cols) * (cardH + gap) - sy;
            if (y + cardH < y0 || y > y0 + h) continue;
            card(g, c, wd, x, y, cardW, cardH, mx, my, y0, h);
        }
    }

    private void card(Gfx g, Config c, Widgets.Widget wd, int x, int y, int w, int h, int mx, int my, int vy, int vh) {
        Config.WidgetCfg wc = wd.cfg();
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h && my >= vy && my < vy + vh;
        g.round(x, y, w, h, 5, pCard);
        g.roundBorder(x, y, w, h, 5, hover ? c.accent : pBorder);
        // podgląd
        int pvH = 46;
        g.round(x + 4, y + 4, w - 8, pvH, 3, JustHud.config().editorLight ? 0xFF3A4152 : 0xFF0F1116);
        JustHud.drawWidgetAt(g, wd, x + 8, y + 8, w - 16, pvH - 8);
        Widgets.reset(g);
        g.shadow = false;
        // nazwa i opis
        g.text(g.fit(wd.name(), w - 22), x + 6, y + pvH + 8, pText);
        g.small(g.fit(wd.description(), Math.round((w - 10) / 0.75f)), x + 6, y + pvH + 19, pDim);
        // zębatka
        int gx = x + w - 17, gy = y + pvH + 5;
        boolean gh = mx >= gx && mx < gx + 14 && my >= gy && my < gy + 14;
        if (gh) g.round(gx, gy, 14, 14, 3, pHover);
        g.text("⚙", gx + 3, gy + 3, gh ? c.accent : pDim);
        addRow(gx, gy, 14, 14, vy, vh, b -> { sel = wd.id; scrollTarget = 0; scroll = 0; });
        // WŁĄCZONY / WYŁĄCZONY
        int by = y + h - 16;
        int col = wc.on ? 0xFF22C55E : 0xFFEF4444;
        boolean bh = mx >= x + 4 && mx < x + w - 4 && my >= by && my < by + 12;
        g.round(x + 4, by, w - 8, 12, 3, bh ? Anim.lerpColor(col, 0xFFFFFFFF, 0.15f) : col);
        String t = wc.on ? T.t("WŁĄCZONY", "ENABLED") : T.t("WYŁĄCZONY", "DISABLED");
        g.small(t, x + (w - g.smallWidth(t)) / 2f, by + 3.5f, 0xFFFFFFFF);
        addRow(x + 4, by, w - 8, 12, vy, vh, b -> { wc.on = !wc.on; JustHud.save(); });
        // klik w podgląd = opcje
        addRow(x, y, w, pvH + 4, vy, vh, b -> { sel = wd.id; scrollTarget = 0; scroll = 0; });
    }

    /** Wiersz klikalny tylko w widocznej części przewijanego obszaru. */
    private void addRow(int x, int y, int w, int h, int vy, int vh, Action a) {
        int top = Math.max(y, vy), bot = Math.min(y + h, vy + vh);
        if (bot > top) rows.add(new Row(x, top, w, bot - top, a));
    }

    private void clampScroll() {
        float max = Math.max(0, contentH - viewH);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll = Math.max(0, Math.min(max, scroll));
    }

    // ---------- strona opcji widżetu ----------
    private int oy, ox, ow, vy0, vh0, omx, omy;
    private Gfx og;

    private void options(Gfx g, Config c, Widgets.Widget w, int x0, int y0, int cw, int ch, int mx, int my) {
        if (w == null) { sel = null; return; }
        Config.WidgetCfg wc = w.cfg();
        og = g; omx = mx; omy = my; vy0 = y0; vh0 = ch;
        // lewa część: podgląd (nie przewija się)
        int lw = Math.min(150, cw * 2 / 5);
        int sy = Math.round(scroll);
        g.round(x0, y0, lw, 70, 5, JustHud.config().editorLight ? 0xFF3A4152 : 0xFF0F1116);
        JustHud.drawWidgetAt(g, w, x0 + 6, y0 + 6, lw - 12, 58);
        Widgets.reset(g);
        g.shadow = false;
        g.text(g.fit(w.name(), lw), x0, y0 + 76, pText);
        g.small(g.fit(w.description(), Math.round(lw / 0.75f)), x0, y0 + 87, pDim);
        int bx = x0, by = y0 + 100;
        button(g, bx, by, lw, "‹ " + T.t("Wszystkie widżety", "All widgets"), pText, b -> { sel = null; scrollTarget = 0; scroll = 0; });
        button(g, bx, by + 17, lw, T.t("Wyśrodkuj w poziomie", "Center horizontally"), pText, b -> { wc.anchor = (wc.anchor / 3) * 3 + 1; wc.x = 0; JustHud.save(); });
        button(g, bx, by + 34, lw, T.t("Przywróć domyślne", "Reset to defaults"), 0xFFFF3D5E, b -> {
            Config.WidgetCfg d = Config.defaults().widgets.get(w.id);
            if (d != null) { wc.anchor = d.anchor; wc.x = d.x; wc.y = d.y; }
            wc.scale = 1f; wc.style = 0; wc.theme = ""; wc.textColor = 0; wc.background = -1f; wc.bgColor = 0; wc.border = -1; wc.borderColor = 0;
            wc.radius = -1; wc.shadow = -1; wc.brackets = false; wc.opts.clear();
            JustHud.save();
        });

        // prawa część: przewijane opcje
        ox = x0 + lw + 10;
        ow = cw - lw - 14;
        oy = y0 - sy;
        int start = oy;
        section(T.t("OGÓLNE", "GENERAL"));
        toggle(T.t("Włączony", "Enabled"), wc.on, v -> wc.on = v);
        if (w.styles() > 1) cycler(T.t("Styl", "Style"), w.styleName(wc.style), b -> wc.style = cyc(wc.style, w.styles(), b));
        slider(T.t("Rozmiar", "Size"), Math.round(wc.scale * 100) + "%", wc.scale, 0.5f, 2.5f, 0.05f, v -> wc.scale = v);

        section(T.t("WYGLĄD", "LOOK"));
        String th = wc.theme == null || wc.theme.isEmpty() ? T.t("globalny (", "global (") + Theme.get(c.theme).name() + ")" : Theme.get(wc.theme).name();
        cycler(T.t("Motyw", "Theme"), th, b -> {
            int n = Theme.ALL.size() + 1;
            int cur = wc.theme == null || wc.theme.isEmpty() ? 0 : Theme.index(wc.theme) + 1;
            cur = cyc(cur, n, b);
            wc.theme = cur == 0 ? "" : Theme.ALL.get(cur - 1).id;
        });
        toggle(T.t("Własna przezroczystość tła", "Custom background opacity"), wc.background >= 0, v -> wc.background = v ? c.background : -1f);
        if (wc.background >= 0) slider(T.t("Tło", "Background"), Math.round(wc.background * 100) + "%", wc.background, 0f, 1f, 0.05f, v -> wc.background = v);
        colors(T.t("Kolor tła", "Background color"), Config.COLORS, wc.bgColor, v -> wc.bgColor = v);
        cycler(T.t("Obramowanie", "Border"), wc.border < 0 ? T.t("z motywu", "from theme") : wc.border == 0 ? T.t("brak", "none") : T.t("jest", "shown"), b -> wc.border = cyc(wc.border + 1, 3, b) - 1);
        if (wc.border == 1) colors(T.t("Kolor obramowania", "Border color"), Config.COLORS, wc.borderColor, v -> wc.borderColor = v);
        cycler(T.t("Zaokrąglenie", "Corner radius"), wc.radius < 0 ? T.t("z motywu", "from theme") : wc.radius >= 99 ? T.t("pigułka", "pill") : wc.radius + " px", b -> {
            int[] vals = { -1, 0, 1, 2, 3, 4, 5, 6, 8, 99 };
            int i = 0;
            for (int k = 0; k < vals.length; k++) if (vals[k] == wc.radius) i = k;
            wc.radius = vals[cyc(i, vals.length, b)];
        });
        colors(T.t("Kolor tekstu", "Text color"), Config.COLORS, wc.textColor, v -> wc.textColor = v);
        cycler(T.t("Cień tekstu", "Text shadow"), wc.shadow < 0 ? T.t("globalny", "global") : wc.shadow == 0 ? T.t("nie", "off") : T.t("tak", "on"), b -> wc.shadow = cyc(wc.shadow + 1, 3, b) - 1);
        toggle(T.t("Nawiasy [ ]", "Brackets [ ]"), wc.brackets, v -> wc.brackets = v);

        List<Widgets.Opt> own = w.options();
        if (!own.isEmpty()) {
            section(T.t("OPCJE WIDŻETU", "WIDGET OPTIONS"));
            for (Widgets.Opt o : own) {
                int v = wc.opt(o.key, o.def);
                if (o.isBool()) toggle(o.name(), v != 0, nv -> wc.opts.put(o.key, nv ? 1 : 0));
                else cycler(o.name(), o.value(v), b -> wc.opts.put(o.key, cyc(v, o.count(), b)));
            }
        }
        contentH = oy - start + 4;
        clampScroll();
    }

    private void button(Gfx g, int x, int y, int w, String s, int color, Action a) {
        g.round(x, y, w, 14, 4, pChip);
        hot(g, x, y, w, 14, omx, omy);
        g.text(g.fit(s, w - 10), x + 5, y + 3, color);
        rows.add(new Row(x, y, w, 14, a));
    }

    private void section(String s) {
        if (oy != vy0 - Math.round(scroll)) oy += 4;
        og.small(s, ox, oy + 2, pDim);
        og.fill(ox + og.smallWidth(s) + 4, oy + 5, ox + ow, oy + 6, pBorder);
        oy += 12;
    }

    private interface BoolSet { void set(boolean v); }

    private interface IntSet { void set(int v); }

    private void line(String label, int mx, int my) {
        boolean h = mx >= ox - 3 && mx < ox + ow + 3 && my >= oy - 2 && my < oy + 14 && my >= vy0 && my < vy0 + vh0;
        if (h) og.round(ox - 3, oy - 2, ow + 6, 16, 3, pHover);
        og.text(og.fit(label, ow / 2 + 10), ox, oy + 2, pText);
    }

    private void toggle(String label, boolean value, BoolSet set) {
        line(label, omx, omy);
        int acc = JustHud.config().accent;
        int x = ox + ow - 18;
        og.round(x, oy + 2, 18, 10, 5, value ? acc : pChip);
        og.round(value ? x + 9 : x + 1, oy + 3, 8, 8, 4, 0xFFFFFFFF);
        addRow(ox - 3, oy - 2, ow + 6, 16, vy0, vh0, b -> { set.set(!value); JustHud.save(); });
        oy += 17;
    }

    private void cycler(String label, String value, Action a) {
        line(label, omx, omy);
        int vw = Math.min(og.width(value), ow / 2 - 14);
        String v = og.fit(value, ow / 2 - 14);
        int x = ox + ow - vw - 12;
        og.text("‹", x - 2, oy + 2, pDim);
        og.text(v, x + 5, oy + 2, JustHud.config().accent);
        og.text("›", ox + ow - 4, oy + 2, pDim);
        addRow(ox - 3, oy - 2, ow + 6, 16, vy0, vh0, b -> { a.run(b); JustHud.save(); });
        oy += 17;
    }

    private void slider(String label, String value, float cur, float min, float max, float step, FloatSet set) {
        line(label, omx, omy);
        int sw = Math.max(40, ow / 2 - 30), sx = ox + ow - sw - og.width("250%") - 6;
        int acc = JustHud.config().accent;
        float p = (cur - min) / (max - min);
        og.round(sx, oy + 6, sw, 3, 1, pChip);
        og.round(sx, oy + 6, Math.max(2, Math.round(sw * p)), 3, 1, acc);
        int kx = sx + Math.round(sw * p);
        og.round(kx - 4, oy + 3, 8, 9, 3, 0xFFFFFFFF);
        og.roundBorder(kx - 4, oy + 3, 8, 9, 3, acc);
        og.text(value, ox + ow - og.width(value), oy + 2, pDim);
        final int fsx = sx, fsw = sw;
        addRow(sx - 5, oy - 2, sw + 10, 16, vy0, vh0, b -> {
            active = new Slider(fsx, fsw, min, max, step, v -> { set.set(v); });
            active.apply(clickX);
        });
        oy += 17;
    }

    private void colors(String label, int[] cols, int current, IntSet set) {
        og.text(og.fit(label, ow), ox, oy + 2, pText);
        oy += 12;
        int x = ox, size = 10, step = 13;
        // „z motywu”
        og.panel(x, oy, size, size, pChip);
        og.fill(x + 2, oy + size - 3, x + size - 2, oy + size - 2, 0xFFFF3D5E);
        if (current == 0) og.outline(x - 1, oy - 1, size + 2, size + 2, pText);
        final int fx = x;
        addRow(fx, oy, size, size, vy0, vh0, b -> { set.set(0); JustHud.save(); });
        x += step;
        for (int col : cols) {
            if (x + size > ox + ow) { x = ox; oy += step; }
            final int cc = col, sx = x;
            og.panel(sx, oy, size, size, col);
            if (col == current) og.outline(sx - 1, oy - 1, size + 2, size + 2, pText);
            else if ((col & 0xFFFFFF) == 0xFFFFFF || (col & 0xFFFFFF) == 0x111111) og.outline(sx, oy, size, size, 0x40808080);
            addRow(sx, oy, size, size, vy0, vh0, b -> { set.set(cc); JustHud.save(); });
            x += step;
        }
        oy += size + 6;
    }

    private static int cyc(int v, int n, int button) { return Math.floorMod(v + (button == 1 ? -1 : 1), n); }

    // ---------- wejście ----------
    private double clickX;

    private boolean onClick(double mx, double my, int button) {
        clickX = mx;
        for (Row r : new ArrayList<>(rows)) {
            if (r.hit(mx, my)) {
                if (search != null) search.setFocused(false);
                r.action.run(button);
                return true;
            }
        }
        return false;
    }

    private boolean onRelease() {
        if (active != null) { active = null; JustHud.save(); return true; }
        return false;
    }

    private boolean onDrag(double mx) {
        if (active == null) return false;
        active.apply(mx);
        return true;
    }

    private boolean onScroll(double amount) {
        scrollTarget -= (float) amount * 24f;
        clampScroll();
        return true;
    }

    private boolean onKey(int key) {
        if (key == InputConstants.KEY_ESCAPE) {
            if (search != null && search.isFocused() && !query.isEmpty()) { search.setValue(""); return true; }
            if (sel != null) { sel = null; scrollTarget = 0; scroll = 0; return true; }
            onClose();
            return true;
        }
        return false;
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
        return onDrag(e.x()) || super.mouseDragged(e, dx, dy);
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
        return onDrag(mx) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return onKey(key) || super.keyPressed(key, scan, mods);
    }
    //#endif

    //#if MC >= 1.20.2
    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        return onScroll(v);
    }
    //#else
    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        return onScroll(amount);
    }
    //#endif
}
