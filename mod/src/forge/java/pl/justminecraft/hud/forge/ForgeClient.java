package pl.justminecraft.hud.forge;

import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import pl.justminecraft.hud.JustHud;

final class ForgeClient {
    static void init() {
        JustHud.init();
        MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> JustHud.renderHud(e.getGuiGraphics()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> { if (e.phase == TickEvent.Phase.END) JustHud.tick(); });
        // własny celownik zastępuje zwykły
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre e) -> {
            if (e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && pl.justminecraft.hud.Crosshair.replacesVanilla()) e.setCanceled(true);
        });
        // przycisk JustHUD w menu pauzy
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen p && p.isPauseScreen()) {
                net.minecraft.client.gui.components.Button b = JustHud.pauseButton(p.width, p.height);
                if (b != null) e.addListener(b);
            }
        });
    }

    private ForgeClient() {}
}
