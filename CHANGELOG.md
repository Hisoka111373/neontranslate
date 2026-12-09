# Changelog

Todas las versiones relevantes de NeonTranslate se documentan aquí. El formato
sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto
usa [Versionado Semántico](https://semver.org/lang/es/).

## [1.8.0] - 2026-12-09

### Seguridad

- Eliminada la keystore y las contraseñas del repositorio y de todo el historial
  de Git. La firma se lee de `keystore.properties` (ignorado) o de variables de
  entorno.
- Desactivado `allowBackup` y el tráfico en claro.
- Añadidos análisis de CodeQL, Dependabot y escaneo de secretos con Gitleaks.
- Eliminado el endpoint no oficial `translate.googleapis.com` (`client=gtx`).

### Añadido

- Descargas de modelos reanudables con comprobación de espacio, tamaño exacto y
  SHA-256, con URLs fijadas a commits de Hugging Face.
- `LibreTranslate` autoalojado como proveedor online preferente.
- Historial persistente (máximo 100 entradas) guardado solo en el dispositivo.
- Reintentos con backoff para las peticiones HTTP.
- Sección de privacidad y versión en los ajustes.
- Tests unitarios de troceado, historial, detección de idioma, MyMemory y
  SHA-256, y CI con lint + tests + build.
- README, LICENSE (MIT), SECURITY, CONTRIBUTING, plantillas de issues/PR,
  Dependabot y Gradle wrapper.
- Liberación automática de traductores ML Kit, LiteRT y caché al cerrar la
  pantalla.

### Cambiado

- Release minificado y con recursos reducidos (`isMinifyEnabled`,
  `isShrinkResources`) y reglas ProGuard para JNI/ML Kit.
- El troceado de texto conserva párrafos, saltos de línea y caracteres
  multibyte en lugar de unir todo con espacios.
- Versión `1.8.0` (`versionCode` 9).

### Corregido

- Fugas de memoria de ML Kit (`closeAll`) y cierre correcto de LiteRT.
- Cancelaciones de corrutinas tratadas como errores en la importación de
  modelos y el OCR.
- Importación de modelos: se valida el tamaño exacto del catálogo.

## [1.7] - 2026-11

- Voz neuronal Kokoro con 54 voces.
- Mejoras de reproducción de voz.

## [1.6] - 2026-10

- Traducción online, modelos locales y OCR.

## [1.0] - 2026

- Primera versión pública.

[1.8.0]: https://github.com/Hisoka111373/neontranslate/releases/tag/v1.8.0
