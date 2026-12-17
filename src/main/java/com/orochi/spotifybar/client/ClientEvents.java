package com.orochi.spotifybar.client;

import com.orochi.spotifybar.SpotifyBarMod;
import com.orochi.spotifybar.config.SpotifyConfig;
import com.orochi.spotifybar.spotify.SpotifyService;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/** Registro de teclas/overlay (bus del mod) y reaccion a teclas y a entrar/salir de un mundo (bus del juego). */
public final class ClientEvents {
    private ClientEvents() {}

    @EventBusSubscriber(modid = SpotifyBarMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        private ModBus() {}

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(Keybinds.OPEN);
            event.register(Keybinds.PLAY_PAUSE);
            event.register(Keybinds.NEXT);
            event.register(Keybinds.PREVIOUS);
        }

        @SubscribeEvent
        public static void registerOverlays(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(SpotifyBarMod.MODID, "spotify_bar"), new SpotifyHud());
        }
    }

    @EventBusSubscriber(modid = SpotifyBarMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBus {
        private GameBus() {}

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                return;
            }
            SpotifyService svc = SpotifyClient.service();

            while (Keybinds.OPEN.consumeClick()) {
                if (mc.screen == null) {
                    mc.setScreen(new SpotifyScreen());
                }
            }
            // Los atajos de reproduccion solo actuan con sesion iniciada y sin ninguna pantalla abierta.
            while (Keybinds.PLAY_PAUSE.consumeClick()) {
                if (svc.isLoggedIn()) {
                    Errors.notifyOnError(svc.togglePlay());
                }
            }
            while (Keybinds.NEXT.consumeClick()) {
                if (svc.isLoggedIn()) {
                    Errors.notifyOnError(svc.next());
                }
            }
            while (Keybinds.PREVIOUS.consumeClick()) {
                if (svc.isLoggedIn()) {
                    Errors.notifyOnError(svc.previous());
                }
            }
        }

        @SubscribeEvent
        public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
            SpotifyClient.service().startPolling(SpotifyConfig.POLL_SECONDS.get());
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            SpotifyClient.service().stopPolling();
        }
    }
}
