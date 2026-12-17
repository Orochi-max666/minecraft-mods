package com.orochi.spotifybar.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Configuracion de cliente ({@code config/spotifybar-client.toml}). */
public final class SpotifyConfig {
    public enum Source { SPOTIFY, YOUTUBE_MUSIC }

    public enum HudMode { ALWAYS, ON_TRACK_CHANGE, OFF }

    public enum HudCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<Source> SOURCE;
    public static final ModConfigSpec.ConfigValue<String> YT_HOST;
    public static final ModConfigSpec.IntValue YT_PORT;
    public static final ModConfigSpec.ConfigValue<String> CLIENT_ID;
    public static final ModConfigSpec.IntValue REDIRECT_PORT;
    public static final ModConfigSpec.IntValue POLL_SECONDS;
    public static final ModConfigSpec.EnumValue<HudMode> HUD_MODE;
    public static final ModConfigSpec.EnumValue<HudCorner> HUD_CORNER;
    public static final ModConfigSpec.DoubleValue HUD_SCALE;
    public static final ModConfigSpec.BooleanValue INVENTORY_BAR;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("source");
        SOURCE = b.comment("Fuente de musica: SPOTIFY o YOUTUBE_MUSIC (tambien se cambia desde la pantalla de la tecla K).")
                .defineEnum("type", Source.SPOTIFY);
        b.pop();

        b.push("youtube_music");
        YT_HOST = b.comment("Direccion de la app de escritorio YouTube Music con el plugin API Server activado.")
                .define("host", "127.0.0.1");
        YT_PORT = b.comment("Puerto del plugin API Server de YouTube Music (por defecto 26538).")
                .defineInRange("port", 26538, 1, 65535);
        b.pop();

        b.push("spotify");
        CLIENT_ID = b.comment("Client ID de tu app en https://developer.spotify.com/dashboard (se puede pegar desde el juego).")
                .define("clientId", "");
        REDIRECT_PORT = b.comment("Puerto del servidor local temporal del login. La Redirect URI de tu app debe ser",
                        "http://127.0.0.1:<puerto>/callback")
                .defineInRange("redirectPort", 8888, 1024, 65535);
        POLL_SECONDS = b.comment("Cada cuantos segundos se consulta a Spotify que se esta reproduciendo.")
                .defineInRange("pollSeconds", 3, 1, 30);
        b.pop();

        b.push("hud");
        HUD_MODE = b.comment("ALWAYS: siempre visible | ON_TRACK_CHANGE: solo unos segundos al cambiar de cancion | OFF: oculto")
                .defineEnum("mode", HudMode.ALWAYS);
        HUD_CORNER = b.comment("Esquina de la pantalla donde se dibuja la barra.")
                .defineEnum("corner", HudCorner.TOP_RIGHT);
        HUD_SCALE = b.comment("Tamano de la barra.")
                .defineInRange("scale", 1.0D, 0.5D, 2.0D);
        b.pop();

        b.push("inventory");
        INVENTORY_BAR = b.comment("Muestra la tira de Spotify al abrir el inventario, cofres, mesas de crafteo, etc.")
                .define("enabled", true);
        b.pop();

        SPEC = b.build();
    }

    private SpotifyConfig() {}
}
