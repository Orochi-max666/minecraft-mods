package com.orochi.spotifybar.client;

import com.orochi.spotifybar.config.SpotifyConfig;
import com.orochi.spotifybar.config.SpotifyConfig.Source;
import com.orochi.spotifybar.spotify.MusicService;
import com.orochi.spotifybar.spotify.SpotifyService;
import com.orochi.spotifybar.spotify.YtMusicService;

import java.nio.file.Path;

/** Punto de acceso unico a la fuente de musica activa (Spotify o YouTube Music). */
public final class SpotifyClient {
    private static SpotifyService spotify;
    private static YtMusicService youtube;

    private SpotifyClient() {}

    /** Carpeta fuera de la del juego para que no acabe por error dentro de un modpack exportado. */
    private static Path dataDir() {
        return Path.of(System.getProperty("user.home"), ".spotifybar");
    }

    public static synchronized SpotifyService spotify() {
        if (spotify == null) {
            spotify = new SpotifyService(dataDir().resolve("tokens.json"));
        }
        return spotify;
    }

    public static synchronized YtMusicService youtube() {
        if (youtube == null) {
            youtube = new YtMusicService(SpotifyConfig.YT_HOST.get(), SpotifyConfig.YT_PORT.get(), dataDir().resolve("ytmusic.authorized"));
        }
        youtube.setAddress(SpotifyConfig.YT_HOST.get(), SpotifyConfig.YT_PORT.get());
        return youtube;
    }

    /** La fuente elegida en la configuracion. */
    public static MusicService service() {
        return SpotifyConfig.SOURCE.get() == Source.YOUTUBE_MUSIC ? youtube() : spotify();
    }

    /** Empieza a sondear solo la fuente activa. */
    public static void startPolling() {
        MusicService active = service();
        MusicService other = active == spotify() ? youtube() : spotify();
        other.stopPolling();
        active.startPolling(SpotifyConfig.POLL_SECONDS.get());
    }

    public static void stopPolling() {
        spotify().stopPolling();
        youtube().stopPolling();
    }

    /** Cambia de fuente (y lo guarda en la config). Devuelve el servicio nuevo, ya sondeando. */
    public static MusicService switchSource(Source source) {
        SpotifyConfig.SOURCE.set(source);
        SpotifyConfig.SOURCE.save();
        startPolling();
        return service();
    }
}
