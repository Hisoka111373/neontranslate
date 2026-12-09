# Contribuir a NeonTranslate

¡Gracias por querer mejorar el proyecto! Estas reglas mantienen el código
seguro, probado y fácil de revisar.

## Antes de empezar

- Busca un issue existente o abre uno para comentar el cambio.
- Para vulnerabilidades usa [SECURITY.md](SECURITY.md), **no** un issue público.
- No subas keystores, contraseñas, APKs, modelos `.litertlm` ni `local.properties`.

## Entorno

- JDK 21 y Android SDK 36.
- `./gradlew testDebugUnitTest lintDebug assembleDebug` debe pasar antes de abrir
  el PR.
- Usa el Gradle wrapper; no hace falta instalar Gradle.

## Estilo

- Kotlin idiomático, sin dependencias nuevas si se puede evitar.
- Textos visibles en `res/values/strings.xml` y `res/values-en/strings.xml`
  (el idioma por defecto es español).
- Mantén las funciones pequeñas y con nombres claros.
- Respeta `.editorconfig` (UTF-8, LF, 4 espacios en Kotlin).

## Commits y PR

- Mensajes en imperativo y en español o inglés, p. ej.
  `Corrige la reanudación de descargas`.
- Un PR = un cambio lógico. Incluye tests cuando toques lógica pura.
- Describe el qué y el porqué, y enlaza el issue.
- La CI debe estar en verde.

## Licencia

Al contribuir aceptas que tu aporte se publique bajo la licencia MIT del
proyecto.
