package com.orochi.spotifybar.spotify;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orochi.spotifybar.spotify.SpotifyModels.Device;
import com.orochi.spotifybar.spotify.SpotifyModels.Item;
import com.orochi.spotifybar.spotify.SpotifyModels.Playback;
import com.orochi.spotifybar.spotify.SpotifyModels.Track;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Control remoto de la app de escritorio "YouTube Music" (th-ch / pear-devs) a traves de su plugin
 * "API Server" (por defecto {@code http://127.0.0.1:26538}). El audio suena en esa app, no en Minecraft.
 *
 * <p>Autenticacion: {@code POST /auth/{id}} devuelve un token Bearer. La primera vez, la app muestra un
 * dialogo para permitir el acceso; despues el id queda autorizado y la reconexion es silenciosa.
 */
public final class YtMusicService implements MusicService {
    static final String CLIENT_ID = "spotifybar";
    private static final String API = "/api/v1";

    private record Snapshot(Playback playback, long takenAtMs) {
        static final Snapshot EMPTY = new Snapshot(Playback.NONE, 0L);
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ScheduledExecutorService exec;
    private final Object pollLock = new Object();
    private final Path marker;

    private volatile String baseUrl;
    private volatile String token;
    private volatile boolean connecting;
    private volatile String connectError;
    private volatile Snapshot snapshot = Snapshot.EMPTY;
    private volatile SpotifyException lastPollError;
    private volatile boolean shuffleKnown;
    private volatile int volumePercent = 50;
    private ScheduledFuture<?> pollTask;

    /**
     * @param marker fichero que indica que el usuario ya autorizo este cliente (permite reconectar solo)
     */
    public YtMusicService(String host, int port, Path marker) {
        this.baseUrl = "http://" + host + ":" + port;
        this.marker = marker;
        AtomicInteger n = new AtomicInteger();
        this.exec = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "YtMusicBar-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    /** Cambia la direccion de la app (se aplica a la siguiente conexion). */
    public void setAddress(String host, int port) {
        String url = "http://" + host + ":" + port;
        if (!url.equals(baseUrl)) {
            baseUrl = url;
            token = null;
        }
    }

    // ------------------------------------------------------------------ sesion

    @Override
    public boolean isLoggedIn() {
        return token != null;
    }

    public boolean isConnecting() {
        return connecting;
    }

    public String connectError() {
        return connectError;
    }

    /** Pide el token. Si es la primera vez, el usuario debe pulsar "Permitir" en la app de YouTube Music. */
    public CompletableFuture<Void> connect() {
        if (connecting) {
            return CompletableFuture.completedFuture(null);
        }
        connecting = true;
        connectError = null;
        return CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/auth/" + CLIENT_ID))
                        .timeout(Duration.ofSeconds(120)) // da tiempo a aceptar el dialogo
                        .POST(HttpRequest.BodyPublishers.noBody()).build();
                HttpResponse<String> resp = send(req);
                if (resp.statusCode() == 403) {
                    throw new SpotifyException(SpotifyException.Kind.AUTH_FAILED, 403, "Acceso denegado en la app de YouTube Music");
                }
                if (resp.statusCode() != 200) {
                    throw new SpotifyException(SpotifyException.Kind.OTHER, resp.statusCode(), "HTTP " + resp.statusCode());
                }
                JsonObject o = JsonParser.parseString(resp.body()).getAsJsonObject();
                String t = Json.str(o, "accessToken", null);
                if (t == null) {
                    throw new SpotifyException(SpotifyException.Kind.OTHER, 200, "Respuesta sin token");
                }
                token = t;
                writeMarker(true);
            } catch (SpotifyException e) {
                connectError = e.kind() == SpotifyException.Kind.NETWORK
                        ? "No se encuentra la app. Abre YouTube Music y activa el plugin API Server."
                        : String.valueOf(e.getMessage());
                throw e;
            } catch (RuntimeException e) {
                connectError = String.valueOf(e.getMessage());
                throw e;
            } finally {
                connecting = false;
            }
        }, exec).thenRun(this::refreshSoon);
    }

    @Override
    public void logout() {
        token = null;
        snapshot = Snapshot.EMPTY;
        shuffleKnown = false;
        writeMarker(false);
    }

    private void writeMarker(boolean on) {
        try {
            if (on) {
                Files.createDirectories(marker.getParent());
                Files.writeString(marker, "authorized\n");
            } else {
                Files.deleteIfExists(marker);
            }
        } catch (IOException ignored) {
            // sin marcador solo se pierde la reconexion automatica
        }
    }

    // ------------------------------------------------------------------ HTTP

    private HttpResponse<String> send(HttpRequest req) {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new SpotifyException(SpotifyException.Kind.NETWORK, 0, String.valueOf(e.getMessage()), 0L, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SpotifyException(SpotifyException.Kind.NETWORK, 0, "interrumpido", 0L, e);
        }
    }

    /** Llamada autenticada. 204 y 200 devuelven la respuesta; 401 invalida el token. */
    private HttpResponse<String> call(String method, String path, JsonObject body) {
        String t = token;
        if (t == null) {
            throw new SpotifyException(SpotifyException.Kind.NOT_LOGGED_IN, 0, "No conectado a YouTube Music");
        }
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + API + path))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + t);
        if (body == null) {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            b.header("Content-Type", "application/json");
            b.method(method, HttpRequest.BodyPublishers.ofString(body.toString()));
        }
        HttpResponse<String> resp = send(b.build());
        int code = resp.statusCode();
        if (code == 401) {
            token = null;
            throw new SpotifyException(SpotifyException.Kind.AUTH_FAILED, 401, "Token rechazado");
        }
        if (code >= 400) {
            throw new SpotifyException(SpotifyException.Kind.OTHER, code, "HTTP " + code);
        }
        return resp;
    }

    // ------------------------------------------------------------------ estado

    @Override
    public Playback playback() {
        return snapshot.playback();
    }

    @Override
    public long progressMs() {
        Snapshot s = snapshot;
        long p = s.playback().progressMs();
        if (s.playback().playing()) {
            p += System.currentTimeMillis() - s.takenAtMs();
        }
        if (s.playback().track() != null) {
            p = Math.min(p, s.playback().track().durationMs());
        }
        return Math.max(0L, p);
    }

    @Override
    public SpotifyException lastPollError() {
        return lastPollError;
    }

    private void setPlayback(Playback p) {
        snapshot = new Snapshot(p, System.currentTimeMillis());
    }

    @Override
    public synchronized void startPolling(int intervalSeconds) {
        if (pollTask != null) pollTask.cancel(false);
        pollTask = exec.scheduleWithFixedDelay(this::pollSafe, 0, Math.max(1, intervalSeconds), TimeUnit.SECONDS);
    }

    @Override
    public synchronized void stopPolling() {
        if (pollTask != null) {
            pollTask.cancel(false);
            pollTask = null;
        }
    }

    private void refreshSoon() {
        exec.schedule(this::pollSafe, 400, TimeUnit.MILLISECONDS);
    }

    private void pollSafe() {
        synchronized (pollLock) {
            try {
                if (token == null) {
                    // Reconexion silenciosa solo si el usuario ya autorizo antes (si no, saldria un dialogo solo).
                    if (!connecting && Files.exists(marker)) {
                        try {
                            connect().join();
                        } catch (RuntimeException ignored) {
                            return; // la app no esta abierta todavia: se reintenta en el siguiente sondeo
                        }
                    }
                    if (token == null) return;
                }
                poll();
                lastPollError = null;
            } catch (SpotifyException e) {
                lastPollError = e;
            } catch (RuntimeException e) {
                lastPollError = new SpotifyException(SpotifyException.Kind.OTHER, 0, String.valueOf(e.getMessage()), 0L, e);
            }
        }
    }

    private void poll() {
        HttpResponse<String> songResp = call("GET", "/song", null);
        if (songResp.statusCode() == 204 || songResp.body() == null || songResp.body().isBlank()) {
            setPlayback(Playback.NONE);
            return;
        }
        JsonObject song = JsonParser.parseString(songResp.body()).getAsJsonObject();

        // El resto del estado es opcional: si falla algo, se conserva el ultimo valor conocido.
        Playback prev = snapshot.playback();
        String repeat = prev.repeat();
        try {
            JsonObject vol = JsonParser.parseString(call("GET", "/volume", null).body()).getAsJsonObject();
            volumePercent = (int) Math.max(0, Math.min(100, Json.lng(vol, "state", volumePercent)));
            JsonObject rep = JsonParser.parseString(call("GET", "/repeat-mode", null).body()).getAsJsonObject();
            repeat = switch (Json.str(rep, "mode", "NONE")) {
                case "ALL" -> "context";
                case "ONE" -> "track";
                default -> "off";
            };
        } catch (SpotifyException e) {
            if (e.kind() == SpotifyException.Kind.AUTH_FAILED || e.kind() == SpotifyException.Kind.NOT_LOGGED_IN) {
                throw e;
            }
        } catch (IllegalStateException | com.google.gson.JsonParseException ignored) {
            // respuesta rara: se conserva lo ultimo conocido
        }
        boolean shuffle = prev.shuffle();
        if (!shuffleKnown) {
            try {
                JsonObject sh = JsonParser.parseString(call("GET", "/shuffle", null).body()).getAsJsonObject();
                shuffle = Json.bool(sh, "state", false);
                shuffleKnown = true;
            } catch (SpotifyException | IllegalStateException | com.google.gson.JsonParseException ignored) {
                // se volvera a intentar en el siguiente sondeo
            }
        }

        String videoId = Json.str(song, "videoId", "");
        long durationMs = Json.lng(song, "songDuration", 0L) * 1000L;
        Track track = new Track("ytmusic:" + videoId, Json.str(song, "title", "?"), Json.str(song, "artist", ""),
                Json.str(song, "album", ""), Json.str(song, "imageSrc", null), durationMs);
        boolean paused = Json.bool(song, "isPaused", false);
        long progress = Json.lng(song, "elapsedSeconds", 0L) * 1000L;
        Device device = new Device("ytmusic", "YouTube Music", "Computer", true, volumePercent, true);
        setPlayback(new Playback(track, !paused, progress, shuffle, repeat, device, null));
    }

    // ------------------------------------------------------------------ acciones

    private CompletableFuture<Void> action(Runnable r) {
        return CompletableFuture.runAsync(r, exec).whenComplete((v, e) -> refreshSoon());
    }

    @Override
    public CompletableFuture<Void> togglePlay() {
        return action(() -> {
            Playback p = snapshot.playback();
            setPlayback(p.withPlaying(!p.playing(), progressMs()));
            call("POST", "/toggle-play", null);
        });
    }

    @Override
    public CompletableFuture<Void> next() {
        return action(() -> call("POST", "/next", null));
    }

    @Override
    public CompletableFuture<Void> previous() {
        return action(() -> call("POST", "/previous", null));
    }

    @Override
    public CompletableFuture<Void> seek(long positionMs) {
        return action(() -> {
            setPlayback(snapshot.playback().withProgress(positionMs));
            JsonObject b = new JsonObject();
            b.addProperty("seconds", positionMs / 1000.0D);
            call("POST", "/seek-to", b);
        });
    }

    @Override
    public CompletableFuture<Void> setVolume(int percent) {
        return action(() -> {
            volumePercent = percent;
            setPlayback(snapshot.playback().withVolume(percent));
            JsonObject b = new JsonObject();
            b.addProperty("volume", percent);
            call("POST", "/volume", b);
        });
    }

    @Override
    public CompletableFuture<Void> toggleShuffle() {
        return action(() -> {
            setPlayback(snapshot.playback().withShuffle(!snapshot.playback().shuffle()));
            call("POST", "/shuffle", null);
        });
    }

    /** Un clic en el boton de repetir de la app: off -> todo -> una -> off. */
    @Override
    public CompletableFuture<Void> cycleRepeat() {
        return action(() -> {
            String next = switch (snapshot.playback().repeat()) {
                case "off" -> "context";
                case "context" -> "track";
                default -> "off";
            };
            setPlayback(snapshot.playback().withRepeat(next));
            JsonObject b = new JsonObject();
            b.addProperty("iteration", 1);
            call("POST", "/switch-repeat", b);
        });
    }

    // ------------------------------------------------------------------ explorar (no soportado)

    @Override
    public boolean supportsBrowse() {
        return false;
    }

    private static <T> CompletableFuture<T> unsupported() {
        return CompletableFuture.failedFuture(new SpotifyException(SpotifyException.Kind.OTHER, 0,
                "No disponible con YouTube Music: elige la musica en la app"));
    }

    @Override
    public CompletableFuture<List<Item>> playlists() {
        return CompletableFuture.completedFuture(List.of());
    }

    @Override
    public CompletableFuture<Void> playContext(String contextUri) {
        return unsupported();
    }

    @Override
    public CompletableFuture<Void> playTracks(List<String> uris, int offset) {
        return unsupported();
    }

    @Override
    public CompletableFuture<List<Item>> search(String query) {
        return unsupported();
    }
}
