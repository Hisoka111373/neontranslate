# NeonTranslate

Traductor **offline y online** para Android con una interfaz neón, pensado para
funcionar sin conexión con modelos de IA locales y para usar servicios de
traducción remotos solo cuando tú lo decidas.

<p align="left">
  <a href="https://github.com/Hisoka111373/neontranslate/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/Hisoka111373/neontranslate/actions/workflows/ci.yml/badge.svg"></a>
  <a href="https://github.com/Hisoka111373/neontranslate/releases/latest"><img alt="Última versión" src="https://img.shields.io/github/v/release/Hisoka111373/neontranslate?color=cyan"></a>
  <img alt="Android" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Licencia MIT" src="https://img.shields.io/badge/licencia-MIT-cyan">
</p>

> **Descarga:** [APK firmado de la última versión](https://github.com/Hisoka111373/neontranslate/releases/latest)

## Características

- **Traducción en el dispositivo** con LiteRT-LM (Gemma 3 270M / 1B y Qwen3
  0.6B), ML Kit y un diccionario básico de emergencia.
- **Traducción online opcional** mediante LibreTranslate autoalojado
  (recomendado) o MyMemory. No se usa ningún endpoint no oficial de Google.
- **Voz neuronal offline** con Kokoro 82M (54 voces) y voces del sistema.
- **Reconocimiento de texto en imágenes** con ML Kit (latín, chino, japonés,
  coreano y devanagari).
- **Entrada por voz**, pegado desde el portapapeles, historial local persistente.
- **Modelos verificados**: cada descarga comprueba tamaño y SHA-256 antes de
  usarse, y las URLs están fijadas a un commit concreto de Hugging Face.
- **Privacidad primero**: sin anuncios, sin analytics, sin cuentas. El historial
  se guarda solo en el dispositivo.

## Requisitos

| Herramienta | Versión |
|---|---|
| JDK | 21 |
| Gradle | 9.6.0 (wrapper incluido) |
| AGP | 9.4.1 |
| Android SDK | API 36 (compileSdk/targetSdk) |
| Android mínimo | 8.0 (API 28) |
| Arquitectura | `arm64-v8a` |

## Compilar

```bash
git clone https://github.com/Hisoka111373/neontranslate.git
cd neontranslate
./gradlew assembleDebug
```

El APK de debug queda en `app/build/outputs/apk/debug/`.

### Firma de release

Las contraseñas y la keystore **nunca** se guardan en el repositorio. Crea una
keystore fuera del proyecto y un `keystore.properties` (ignorado por Git), o
define las variables de entorno equivalentes:

```properties
storeFile=/ruta/a/neontranslate-release.jks
storePassword=...
keyAlias=neontranslate
keyPassword=...
```

| Variable de entorno | Propiedad |
|---|---|
| `NEON_KEYSTORE_FILE` | `storeFile` |
| `NEON_STORE_PASSWORD` | `storePassword` |
| `NEON_KEY_ALIAS` | `keyAlias` |
| `NEON_KEY_PASSWORD` | `keyPassword` |

```bash
keytool -genkeypair -v -keystore neontranslate-release.jks \
  -alias neontranslate -keyalg RSA -keysize 4096 -validity 10000
./gradlew assembleRelease
```

### Servicio de traducción online

Para usar tu propio [LibreTranslate](https://libretranslate.com/) sin enviar el
texto a un tercero:

```bash
./gradlew assembleRelease \
  -PneonLibreTranslateUrl=https://translate.midominio.com \
  -PneonLibreTranslateApiKey=mi-clave
```

Si no se configura, la app usa MyMemory (con cuota y aviso de privacidad en el
propio resultado). La app **no** incluye claves de API.

### Publicar una release

El workflow `.github/workflows/release.yml` se dispara al empujar un tag `v*`:

```bash
git tag -a v1.8.0 -m "NeonTranslate 1.8.0"
git push origin v1.8.0
```

Configura estos secretos en **Settings → Secrets and variables → Actions**:

| Secreto | Contenido |
|---|---|
| `NEON_KEYSTORE_BASE64` | `base64 -w0 neontranslate-release.jks` |
| `NEON_STORE_PASSWORD` | contraseña de la keystore |
| `NEON_KEY_ALIAS` | alias (por defecto `neontranslate`) |
| `NEON_KEY_PASSWORD` | contraseña de la clave |

El workflow firma el APK y crea la release con notas generadas. Nunca subas la
keystore al repositorio.

Para publicar en Google Play (AAB, ficha, Data safety y pruebas) consulta
[PLAY_STORE.md](PLAY_STORE.md).

## Modelos y verificación

Los modelos se descargan desde Hugging Face en el primer uso. El catálogo vive
en `app/src/main/java/com/apkscode/neontranslate/ai/LocalModels.kt` y
`.../voice/VoiceModels.kt`, con:

- URL fijada a un commit (`/resolve/<sha>/...`), no a `main`.
- Tamaño exacto en bytes.
- SHA-256 del archivo LFS.

`FileDownloader` reanuda descargas, comprueba el espacio libre, valida el tamaño
y verifica el SHA-256 antes de renombrar el archivo definitivo. Si un archivo no
coincide se borra y se reintenta una vez.

Consulta [MODELS.md](MODELS.md) para ver licencias, procedencia y cómo actualizar
el catálogo.

## Tests

```bash
./gradlew testDebugUnitTest
```

Los tests cubren el troceado de texto, el historial, el detector de idiomas, el
parseo de MyMemory y el cálculo SHA-256.

## Estructura

```
app/src/main/java/com/apkscode/neontranslate/
├── ai/         LiteRT-LM, catálogo y descarga de modelos
├── data/       motores de traducción, idiomas, historial, HTTP, descargas
├── offline/    diccionario básico
├── ocr/        ML Kit Text Recognition
├── ui/         Compose, ViewModel y temas
└── voice/      TTS del sistema y Kokoro
```

## Privacidad y seguridad

- `allowBackup=false`: los datos no salen del dispositivo mediante backups.
- Sin tráfico en claro (`usesCleartextTraffic=false`).
- Las traducciones online envían el texto al proveedor configurado; el resultado
  lo indica explícitamente.
- Consulta [SECURITY.md](SECURITY.md) para reportar vulnerabilidades.

## Contribuir

Lee [CONTRIBUTING.md](CONTRIBUTING.md). Los cambios pasan por CI (lint, tests y
build) y por revisión de código.

## Licencia

[MIT](LICENSE) © 2026 Hisoka111373
