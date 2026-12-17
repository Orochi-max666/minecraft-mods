package com.orochi.spotifybar.spotify;

import com.orochi.spotifybar.spotify.SpotifyModels.Item;
import com.orochi.spotifybar.spotify.SpotifyModels.Playback;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lo que necesita la interfaz de cualquier fuente de musica (Spotify, YouTube Music...). */
public interface MusicService {
    /** Hay sesion/conexion valida con la fuente. */
    boolean isLoggedIn();

    void logout();

    Playback playback();

    /** Progreso interpolado entre sondeos. */
    long progressMs();

    /** Ultimo error del sondeo periodico, o null si el ultimo sondeo fue bien. */
    SpotifyException lastPollError();

    void startPolling(int intervalSeconds);

    void stopPolling();

    CompletableFuture<Void> togglePlay();

    CompletableFuture<Void> next();

    CompletableFuture<Void> previous();

    CompletableFuture<Void> seek(long positionMs);

    CompletableFuture<Void> setVolume(int percent);

    CompletableFuture<Void> toggleShuffle();

    CompletableFuture<Void> cycleRepeat();

    /** true si la fuente permite listar playlists, buscar y reproducirlas desde el juego. */
    boolean supportsBrowse();

    CompletableFuture<List<Item>> playlists();

    CompletableFuture<Void> playContext(String contextUri);

    CompletableFuture<Void> playTracks(List<String> uris, int offset);

    CompletableFuture<List<Item>> search(String query);
}
