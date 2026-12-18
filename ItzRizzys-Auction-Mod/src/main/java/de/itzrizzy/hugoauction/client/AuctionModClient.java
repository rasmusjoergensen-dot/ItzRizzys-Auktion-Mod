package de.itzrizzy.hugoauction.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** ItzRizzy's Auction Mod - Client (Keybind "Menü öffnen", Standard: K) */
public class AuctionModClient implements ClientModInitializer {
    public static KeyMapping openMenu, toggleHud;

    @Override
    public void onInitializeClient() {
        Theme.load();
        Settings.load();

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("itzrizzys_auction_mod", "main"));
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.itzrizzys_auction_mod.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, cat));

        toggleHud = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.itzrizzys_auction_mod.toggle_hud", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openMenu.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new MainScreen());
            }
            while (toggleHud.consumeClick()) {
                if (mc.player == null) continue;
                Settings.d.hudMode = (Settings.d.hudMode + 1) % 3;
                Settings.save();
                mc.player.displayClientMessage(Component.literal("HUD: " + AuctionHud.MODES[Settings.d.hudMode]), true);
            }
            AuctionState.tick();
        });

        // Nur Server-Systemnachrichten (Zahlungen), nicht Spieler-Chat -> keine gefälschten Gebote
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AuctionState.onMessage(message.getString());
        });

        HudRenderCallback.EVENT.register((graphics, delta) -> AuctionHud.render(graphics));
    }
}
