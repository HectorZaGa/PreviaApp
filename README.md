# PreviaApp

Aplicación Android de juegos de fiesta y salas multiplayer (Wi-Fi + QR, Online 4G/5G sobre Cloudflare Workers, Google Nearby y Bluetooth clásico), construida con Jetpack Compose, Material 3 y renderizado 3D OpenGL ES para dados.

## Stack y requisitos de compilación
- **JDK:** 21 (Temurin / JBR 21)
- **Gradle Wrapper:** Gradle 8.10.2 · Android Gradle Plugin (AGP) 8.7.2 · Kotlin 2.0.21
- **Android SDK:** `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- **Cloudflare Worker Relay (`worker/`):** Node.js + Wrangler. Ejecutar `npm run deploy` dentro de `worker/` despliega el Durable Object `RoomHub`, verifica `/health` y actualiza `worker/worker-url.json`, que `app/build.gradle.kts` inyecta automáticamente en `BuildConfig.RELAY_WS_URL`.

```powershell
# Compilar APK Debug
.\gradlew.bat :app:assembleDebug

# Compilar APKs Release (Universal + splits ABI)
.\gradlew.bat :app:assembleRelease
```

## Versionado y Releases (GitHub Actions)
Este repositorio está **excluido del hook global `E:/Github/git-hooks`** mediante un hook local no-op (`.githooks/post-commit` con `git config --local core.hooksPath .githooks`).

- **Trabajo diario:** siempre en la rama `develop` con commits atómicos siguiendo Conventional Commits (`feat:`, `fix:`, `ui:`, `perf:`, `refactor:`).
- **Publicación de Releases:** al hacer merge de `develop` → `main` (o manualmente desde *Actions → Auto Release Android APK*), `.github/workflows/release.yml` invoca `Frankie-Development/workflows` (pipeline de 4 etapas con respaldo local) y:
  1. Calcula la nueva versión SemVer y `VERSION_CODE` en `version.properties`.
  2. Compila los APKs Release con splits ABI y genera `SHA256SUMS.txt` **antes** de crear el tag (evitando tags huérfanos si falla el build).
  3. Crea el commit `chore(release): vX.Y.Z [skip ci]`, publica el tag `vX.Y.Z`, sincroniza `version.properties` de vuelta en `develop` y publica el GitHub Release con notas limpias.

### Configuración requerida en GitHub
1. **Permisos del workflow:** *Settings → Actions → General → Workflow permissions → Read and write permissions*.
2. **Firma fija Release (Secrets):** configurar `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD` en *Settings → Secrets and variables → Actions* (para builds locales también se soporta `keystore.properties`).

## Actualizaciones automáticas (OTA)
`AppUpdateManager.kt` consulta los releases públicos de GitHub usando el ID numérico inmutable del repositorio (`GITHUB_REPO_ID = 1517277276L`), selecciona automáticamente el APK compatible con `Build.SUPPORTED_ABIS`, descarga con progreso y lanza el instalador vía `FileProvider`.
