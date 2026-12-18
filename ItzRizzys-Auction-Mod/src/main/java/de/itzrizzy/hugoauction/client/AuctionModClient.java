package de.itzrizzy.hugoauction.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/** ItzRizzy's Auction Mod - Client (Keybind "Menü öffnen", Standard: K) */
public class AuctionModClient implements ClientModInitializer {
    public static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        Theme.load();
        Settings.load();

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("itzrizzys_auction_mod", "main"));
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.itzrizzys_auction_mod.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openMenu.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new MainScreen());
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
