package com.orochi.spotifybar;

import com.orochi.spotifybar.config.SpotifyConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** Mod solo de cliente. Todo el comportamiento vive en el paquete {@code client}. */
@Mod(value = SpotifyBarMod.MODID, dist = Dist.CLIENT)
public final class SpotifyBarMod {
    public static final String MODID = "spotifybar";

    public SpotifyBarMod(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SpotifyConfig.SPEC);
    }
}
