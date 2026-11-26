package pl.justminecraft.hud.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import pl.justminecraft.hud.JustHud;

@Mod(value = "justhud", dist = Dist.CLIENT)
public class JustHudNeoForge {
    public JustHudNeoForge(IEventBus modBus) {
        JustHud.init();
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> JustHud.renderHud(e.getGuiGraphics()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> JustHud.tick());
        // własny celownik zastępuje zwykły
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (VanillaGuiLayers.CROSSHAIR.equals(e.getName()) && pl.justminecraft.hud.Crosshair.replacesVanilla()) e.setCanceled(true);
        });
        // przycisk JustHUD w menu pauzy
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof net.minecraft.client.gui.screens.PauseScreen p && p.isPauseScreen()) {
                net.minecraft.client.gui.components.Button b = JustHud.pauseButton(p.width, p.height);
                if (b != null) e.addListener(b);
            }
        });
    }
}
