# minecraft-mods
Repository for Minecraft modifications and mods development

## Spotify Bar (NeoForge 1.21.1)

Mod **solo de cliente** que añade una barra para ver, elegir y cambiar la música de Spotify sin salir de Minecraft.

> **Cómo funciona:** el mod *controla* tu Spotify (app de PC, móvil, web...) mediante la Web API oficial. El audio
> lo reproduce Spotify, no Minecraft. Para controlar la reproducción Spotify exige **cuenta Premium**.

### Qué incluye
- **Barra en pantalla (HUD)**: portada, título, artista y progreso. Esquina, tamaño y modo configurables.
- **Pantalla de control** (tecla `K`): anterior / play-pausa / siguiente, aleatorio, repetir, volumen, barra de
  progreso para saltar a cualquier punto, **tus playlists** y **buscador** de canciones y playlists. Clic para reproducir.
- **Tira en el inventario**: al abrir el inventario, un cofre, la mesa de crafteo, etc. aparece una tira ancha
  (encima de la ventana, o debajo si no cabe) con portada, título, progreso, volumen, anterior / play / siguiente,
  aleatorio, repetir y un desplegable **Playlists** para cambiar de música mientras ordenas tus objetos.
  Se puede desactivar con `[inventory] enabled = false`.
- **Atajos**: `\` play/pausa, `]` siguiente, `[` anterior (todas reasignables en Controles → *Spotify Bar*).
- Si no hay dispositivo activo, usa tu PC (o el primer dispositivo disponible) automáticamente.

### Puesta en marcha (una sola vez)
1. Entra en <https://developer.spotify.com/dashboard> y crea una app.
2. En *Redirect URIs* añade exactamente: `http://127.0.0.1:8888/callback`
   (si cambias `redirectPort` en la config, cambia también aquí el puerto).
3. Copia el **Client ID** de la app.
4. En el juego pulsa `K`, pega el Client ID y pulsa **Conectar**. Se abre el navegador para autorizar.

El login usa OAuth con PKCE: **no se necesita ni se guarda ningún client secret**. El token de sesión se guarda en
`~/.spotifybar/tokens.json` (fuera de la carpeta del juego). No lo compartas.

### YouTube Music (alternativa a Spotify)
El mod tambien puede controlar la app de escritorio **YouTube Music** (proyecto th-ch/youtube-music):

1. Abre la app y activa el plugin **API Server** (menu *Plugins*). Escucha en `127.0.0.1:26538` por defecto.
2. En el juego pulsa `K`, abajo cambia la fuente a *YouTube Music* y pulsa **Conectar**.
3. La primera vez la app muestra un dialogo: pulsa **Permitir**. Despues reconecta sola.

Con YouTube Music se controlan reproduccion, siguiente/anterior, barra de progreso, volumen, aleatorio y repeticion,
tanto en el HUD como en la tira del inventario. **La musica se elige en la app** (no hay playlists ni buscador dentro del
juego). La fuente tambien se fija en `config/spotifybar-client.toml` (`[source] type`, `[youtube_music] host/port`).

### Configuración
`config/spotifybar-client.toml`: `[source] type`, `[youtube_music] host`/`port`, `clientId`, `redirectPort`, `pollSeconds`, en `[hud]` `mode`
(`ALWAYS` / `ON_TRACK_CHANGE` / `OFF`), `corner` y `scale`, y en `[inventory]` `enabled`.

### Compilar
Requiere **Java 21** (el que usa Minecraft 1.21.1). La version para Forge 1.20.1 sigue en el historial de git (commit `b787e42`).

```
./gradlew build
```

El `.jar` queda en `build/libs/`. GitHub Actions también lo compila en cada push (artefacto `spotifybar-jar`).

### Estructura
- `spotify/` — login PKCE, cliente de la API y servicio con sondeo. No depende de Minecraft.
- `client/` — HUD, pantalla, teclas y textura de portada (NeoForge/Minecraft).
- `config/` — configuración de cliente.
