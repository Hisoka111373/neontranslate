# Changelog

Todas las versiones relevantes de NeonTranslate se documentan aquí. El formato
sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto
usa [Versionado Semántico](https://semver.org/lang/es/).

## [1.9.0] - 2026-12-11

### Añadido

- **Traducir desde cualquier app:** al seleccionar texto aparece «Traducir con
  NeonTranslate», y también se puede compartir texto hacia la app.
- El APK de depuración se publica automáticamente en la carpeta `apk/` (o como
  adjunto de una release si pesa más de 100 MB) tras cada compilación correcta.

### Mejorado

- **Modo AUTO:** sin servidor LibreTranslate propio, traduce primero con ML Kit
  (red neuronal en el dispositivo) y deja MyMemory como respaldo.
- **OCR:** los renglones de un mismo párrafo se unen antes de traducir (y se
  reparan las palabras partidas con guion); antes se traducía renglón por
  renglón y se rompían las frases.
- **Dictado con idioma automático:** el reconocedor recibe los idiomas probables
  (app, destino e inglés) en lugar de suponer el idioma de la app.

## [1.8.1] - 2026-12-11

### Corregido

- **Palabras equivocadas al traducir:** la detección automática de idioma daba
  confianza alta a palabras cortas ambiguas ("de", "no", "a") y nunca consultaba a
  ML Kit. Ahora, con poca evidencia o empate, la confianza baja y se usa el
  identificador de ML Kit. Además las listas de palabras se comparaban sin tildes
  contra texto con tildes ("qué", "não" nunca coincidían).
- Si el servicio en línea devuelve el mismo texto (señal de idioma de origen
  equivocado), se prueba el siguiente idioma candidato en lugar de mostrarlo.
- **Voz que no sonaba:** un audio nuevo podía liberar el reproductor del anterior
  (o avisar "terminó" antes de tiempo); ahora cada reproducción corta la anterior
  limpiamente. Los textos largos se leen por frases (el modelo neuronal y el motor
  del sistema fallaban en silencio con textos largos). Si falta la voz del idioma
  en el dispositivo, se avisa en vez de quedarse mudo, y el motor del sistema se
  reinicia una vez si dejó de responder.
- Una voz neuronal elegida para otro idioma ya no lee el texto con el idioma
  equivocado.

### Añadido

- **Voz kawaii renovada:** usa una voz neuronal joven y brillante por idioma
  (Kokoro) con un toque suave de tono, en lugar de subir el tono a 1.55.
  Se desactiva al elegir otra voz.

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
