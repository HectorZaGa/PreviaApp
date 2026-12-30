<div align="center">

<br/>

<img src="assets/logo.svg" alt="PreviaApp app icon" width="168" />

# PreviaApp

### Juegos de Fiesta y Salas Multiplayer 3D para Android

<br/>

[![Release](https://img.shields.io/github/v/release/HectorZaGa/PreviaApp?style=for-the-badge&label=Versi%C3%B3n&color=D946EF&labelColor=0d1117)](https://github.com/HectorZaGa/PreviaApp/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/HectorZaGa/PreviaApp/release.yml?branch=main&style=for-the-badge&label=Release%20APK&labelColor=0d1117)](https://github.com/HectorZaGa/PreviaApp/actions/workflows/release.yml)
[![Descargas](https://img.shields.io/github/downloads/HectorZaGa/PreviaApp/total?style=for-the-badge&label=Descargas&color=6D28D9&labelColor=0d1117)](https://github.com/HectorZaGa/PreviaApp/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117)](https://github.com/HectorZaGa/PreviaApp/releases/latest)

<br/>

[**Descarga**](#descarga) · [**Características**](#caracteristicas) · [**Compilación**](#compilacion) · [**Releases**](#releases)

<br/>

</div>

> [!NOTE]
> PreviaApp funciona **sin registro ni cuentas**: juega en un solo teléfono o conecta a todo el grupo por **Wi-Fi + QR**, **Online 4G/5G**, **Google Nearby** o **Bluetooth clásico**.

---

<div align="center">

<h1><a id="caracteristicas"></a>Características</h1>

<table>
  <tr>
    <td width="50%" valign="top">

#### 6 Juegos de Fiesta Integrados
- **Dados de Tragos (`d4` a `d100`):** Lanza 1 o 2 dados poliédricos 3D con castigos dinámicos y reglas totalmente editables por resultado.
- **Adivina Quién (En la Frente):** Asigna personajes secretos, colócalo en la frente y juega sincronizado en vivo en modo multiplayer.
- **Yo Nunca Nunca:** Confesiones grupales clásicas e incómodas con categorías listas para la previa.
- **Verdad, Reto o Shot:** Elige responder con sinceridad, cumplir el desafío o tomar un shot.
- **La Botella Giratoria & Copa de Reyes:** Giro al azar con el teléfono en el centro y baraja inglesa completa con reglas especiales por carta.

#### Motor 3D OpenGL ES y Personalización
- **Dados poliédricos 3D reales:** Renderizado OpenGL ES (`d4`, `d6`, `d8`, `d10`, `d12`, `d20`, `d100`) con física visual, efectos de sonido y **Modo Contraste 3D**.
- **Apariencia a medida:** Personaliza colores, degradados con contraste automático, tipografía Extra Bold/Black, escala de números y gestor de reglas propias.

    </td>
    <td width="50%" valign="top">

#### Salas Multiplayer Universales
- **4 modos de conexión:** Elige entre **Wi-Fi local**, **Online 4G/5G** sobre Cloudflare Workers (`RoomHub`), **Google Nearby Connections** o **Bluetooth clásico**.
- **Unión instantánea por QR universal:** Escanea el código desde el lobby para entrar directo a la sala sin configurar IPs manualmente.
- **Múltiples jugadores por celular:** Varias personas pueden compartir un mismo dispositivo dentro de una sala sincronizada.
- **Servicio Keep-Alive y retorno fluido:** Mantiene la sala activa en segundo plano y sincroniza cambios de juego y lanzamientos en vivo para todos los participantes.

#### Experiencia y Actualizaciones OTA
- **Multi-idioma y diseño Material 3:** Interfaz construida en **Kotlin + Jetpack Compose** con tarjetas estilo *glass*, selector de color personalizado y cambio de idioma integrado.
- **Actualizaciones OTA vía GitHub Releases:** `AppUpdateManager` consulta el ID numérico inmutable (`1517277276`), elige el APK exacto según `Build.SUPPORTED_ABIS` e instala vía `FileProvider`.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="descarga"></a>Descarga</h1>

<a href="https://github.com/HectorZaGa/PreviaApp/releases/latest" target="_blank" rel="noopener noreferrer"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/github_vector.svg" alt="Disponible en GitHub" height="56" /></a>

<br/>

Descarga el último APK firmado (`arm64-v8a`, `armeabi-v7a`, `x86_64` o universal) desde la página de [Releases](https://github.com/HectorZaGa/PreviaApp/releases).

Para la instalación manual (*sideload*) o actualizaciones OTA, habilita **"Instalar aplicaciones desconocidas"** en Android cuando el sistema lo solicite.

</div>

---

<div align="center">

<h1><a id="compilacion"></a>Compilación</h1>

</div>

### Requisitos

- **JDK 21** (Gradle 8.10.2 · AGP 8.7.2 · Kotlin 2.0.21 · Jetpack Compose)
- **Android SDK** (`compileSdk 35`, `minSdk 26`, `targetSdk 35`)
- **Node.js + Wrangler** *(solo para desplegar el relay Online en `worker/`)*

### Comandos

```powershell
# Compilar APK Debug
.\gradlew.bat :app:assembleDebug

# Compilar APKs Release (Universal + splits ABI)
.\gradlew.bat :app:assembleRelease
```

### Cloudflare Worker Relay (`worker/`)

```powershell
cd worker
npm install
npm run deploy
```

> `npm run deploy` despliega el Durable Object `RoomHub`, verifica `/health` y actualiza `worker/worker-url.json`, que `app/build.gradle.kts` inyecta en `BuildConfig.RELAY_WS_URL`.

---

<div align="center">

<h1><a id="releases"></a>Releases y Firma</h1>

</div>

- Este repositorio está excluido del hook global (`core.hooksPath = .githooks`).
- El versionado SemVer (`version.properties`), los tags `vX.Y.Z`, las notas limpias de actualización, los APKs con `SHA256SUMS.txt` y la publicación de GitHub Releases se gestionan automáticamente en [`.github/workflows/release.yml`](.github/workflows/release.yml) mediante `Frankie-Development/workflows` (pipeline de 4 etapas con respaldo local) al hacer merge en `main`.
- La firma fija de Release usa `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD` en GitHub Secrets (o `keystore.properties` en local).
