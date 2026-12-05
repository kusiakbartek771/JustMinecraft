package pl.justminecraft.hud;

import net.minecraft.client.Minecraft;

/**
 * Gdzie jest gracz (menu, świat jednoosobowy, serwer) – launcher pokazuje to w statusie Discorda.
 * Liczone raz na sekundę w wątku gry, wysyłane razem z odpytywaniem mostu launchera (Music).
 */
final class Presence {
    private static volatile String json = "";
    private static long at;

    static String json() { return json; }

    static void tick(Minecraft mc) {
        long now = Anim.now();
        if (now - at < 1000) return;
        at = now;
        try {
            json = compute(mc);
        } catch (Throwable e) {
            json = "";
        }
    }

    private static String compute(Minecraft mc) {
        StringBuilder b = new StringBuilder("{");
        if (mc.level == null || mc.player == null) {
            b.append("\"w\":\"menu\"");
        } else {
            net.minecraft.client.server.IntegratedServer sp = mc.getSingleplayerServer();
            if (sp != null) {
                b.append("\"w\":\"").append(sp.isPublished() ? "lan" : "sp").append('"');
                try { field(b, "n", sp.getWorldData().getLevelName()); } catch (Throwable ignored) {}
            } else {
                b.append("\"w\":\"mp\"");
                net.minecraft.client.multiplayer.ServerData d = mc.getCurrentServer();
                if (d != null) {
                    field(b, "s", d.ip);
                    field(b, "sn", d.name);
                }
            }
            try {
                // „ResourceKey[minecraft:dimension / minecraft:the_nether]” – działa we wszystkich wersjach
                String k = String.valueOf(mc.level.dimension());
                int i = k.lastIndexOf(" / ");
                field(b, "d", i >= 0 ? k.substring(i + 3).replace("]", "") : k);
            } catch (Throwable ignored) {}
            try { if (mc.getConnection() != null) b.append(",\"pl\":").append(mc.getConnection().getOnlinePlayers().size()); } catch (Throwable ignored) {}
        }
        return b.append('}').toString();
    }

    private static void field(StringBuilder b, String k, String v) {
        if (v == null || v.isEmpty()) return;
        b.append(",\"").append(k).append("\":\"");
        for (char ch : v.toCharArray()) {
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch < 0x20) b.append(' ');
            else b.append(ch);
        }
        b.append('"');
    }

    private Presence() {}
}
