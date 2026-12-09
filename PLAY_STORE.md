# Publicar en Google Play

Guía paso a paso para subir NeonTranslate a Google Play. El proyecto ya está
preparado a nivel técnico; lo que falta son datos de la ficha y la cuenta de
desarrollador.

## ¿Está lista?

| Requisito técnico | Estado |
|---|---|
| Formato **AAB** (obligatorio para apps nuevas) | ✅ `make bundle` / workflow de release |
| `targetSdk` reciente (36 = Android 16) | ✅ |
| `minSdk` 28 (Android 8.0) | ✅ |
| Release minificado y con R8 validado en CI | ✅ |
| Firma con upload key (Play App Signing) | ✅ |
| Sin tráfico en claro y `allowBackup=false` | ✅ |
| Tests + lint + build en CI | ✅ |
| Sin anuncios ni analytics | ✅ |

Lo que **todavía** depende de ti:

- Cuenta de desarrollador de Play (25 USD, pago único) y verificación de identidad.
- **Política de privacidad alojada en una URL pública** (no vale un PDF ni un
  archivo del repo).
- Icono 512×512, gráfico destacado 1024×500 y capturas de pantalla.
- Rellenar las declaraciones de Play Console (Data safety, clasificación, etc.).

## 1. Genera el AAB

Con la keystore de subida configurada (`keystore.properties` o variables
`NEON_*`):

```bash
make bundle
# o:
./gradlew bundleRelease
```

Salida: `app/build/outputs/bundle/release/app-release.aab`.

También puedes descargarlo desde GitHub: al empujar un tag `v*`, el workflow
`.github/workflows/release.yml` publica **APK + AAB** firmados en la release.

> Play Store usa el **AAB**, no el APK. El APK del release es solo para instalar
> manualmente.

## 2. Firma y Play App Signing

- La keystore que generamos es tu **upload key**: con ella firmas el AAB que
  subes.
- La primera vez, Play Console te ofrecerá **Play App Signing**. Acepta: Google
  guarda la clave de firma final y tú solo usas la upload key.
- **No pierdas la keystore ni sus contraseñas.** Están fuera del repo en
  `/home/kali/.config/neontranslate/` y en los secretos de GitHub. Si se pierde
  la upload key, se puede pedir un reinicio de la clave desde Play Console.

## 3. Crea la app en Play Console

1. Entra en <https://play.google.com/console> y crea la app:
   - Nombre: `NeonTranslate`
   - Idioma predeterminado: español (o el que prefieras)
   - Tipo: aplicación
   - Gratis
2. Completa **Configuración de la app**:
   - **Privacidad**: URL pública de la política de privacidad.
   - **Acceso a la app**: todas las funciones están disponibles sin iniciar
     sesión → "Todas las funciones están disponibles sin restricciones".
   - **Anuncios**: no contiene anuncios.
   - **Clasificación de contenido**: rellena el cuestionario.
   - **Público objetivo**: elige los grupos de edad; si incluyes menores,
     revisa las políticas de familias.
   - **Seguridad de los datos**: ver sección siguiente.

## 4. Seguridad de los datos (Data safety)

Declara con honestidad:

| Dato | ¿Se recoge? | ¿Se comparte? | Notas |
|---|---|---|---|
| Texto que traduces online | Sí (solo si usas modo online) | Sí, con MyMemory/LibreTranslate | Cifrado en tránsito (HTTPS) |
| Audio del micrófono | Sí (dictado) | Puede procesarlo el servicio de voz del sistema | El usuario lo activa explícitamente |
| Historial de traducciones | Solo en el dispositivo | No | Se puede borrar desde la app |

- No hay analytics, publicidad ni cuentas.
- Datos cifrados en tránsito: **sí**.
- El usuario puede borrar sus datos desde la app (historial) y desinstalando.

Asegúrate de que la política de privacidad mencione a **MyMemory** y a tu
servidor **LibreTranslate** como terceros.

## 5. Ficha de la tienda

Necesitas:

- **Icono**: PNG 512×512, sin transparencia.
  Ya incluido en `store/icon-512.png` (regenéralo con
  `python3 scripts/make-store-assets.py`).
- **Gráfico destacado**: PNG/JPG 1024×500.
  Ya incluido en `store/feature-graphic-1024x500.png`.
- **Capturas de teléfono**: entre 2 y 8, mínimo 320 px de lado, máximo 3840 px.
  Deben ser capturas reales de la app (ver `store/README.md`).
- **Nombre** (máx. 30 caracteres): `NeonTranslate`.
- **Descripción corta** (máx. 80 caracteres).
- **Descripción completa** (máx. 4000 caracteres).
- Categoría sugerida: **Herramientas** o **Productividad**.
- Email de contacto y, opcionalmente, web.

Texto de ejemplo para la descripción corta:

> Traductor offline y online con IA local, voz neuronal y OCR. Privado por diseño.

## 6. Pruebas antes de producción

1. **Prueba interna**: sube el AAB en *Probar y publicar → Prueba interna*,
   añade tu correo y descárgalo desde el enlace.
2. Verifica en un dispositivo real:
   - Instalación y arranque.
   - Descarga de un modelo local y traducción offline.
   - Traducción online (aviso de privacidad).
   - Voz Kokoro y voz del sistema.
   - OCR con una imagen.
   - Historial y borrado.

> **Cuentas personales nuevas** (creadas después de nov. 2023): Google exige una
> **prueba cerrada con al menos 12 testers durante 14 días seguidos** antes de
> poder solicitar acceso a producción. Las cuentas de organización no tienen esta
> restricción. Planifícalo con antelación.

## 7. Producción

1. *Probar y publicar → Producción → Crear versión*.
2. Sube el AAB (`app-release.aab`).
3. Añade notas de la versión (puedes basarte en `CHANGELOG.md`).
4. Revisa advertencias, envía a revisión y activa el despliegue.

La primera revisión suele tardar de unas horas a varios días.

## 8. Actualizaciones

Cada subida necesita un `versionCode` mayor:

```bash
make version BUMP=patch   # 1.8.0 -> 1.8.1 y versionCode +1
git commit -am "chore: versión 1.8.1"
git tag -a v1.8.1 -m "NeonTranslate 1.8.1"
git push origin main v1.8.1
```

El workflow de release generará el AAB firmado y lo adjuntará a la release.

## Errores comunes

| Error | Causa / solución |
|---|---|
| "Version code already used" | Sube `versionCode` con `make version`. |
| "App bundle was not signed" | Configura `keystore.properties` o los secretos `NEON_*`. |
| "Privacy policy URL invalid" | Debe ser una URL pública (GitHub Pages, web propia). |
| "Target SDK too low" | Sube `targetSdk` cuando Google lo exija (aquí ya es 36). |
| "Sensitive permission declaration" | Justifica `RECORD_AUDIO` y añade divulgación en la app. |
| "Data safety incomplete" | Rellena todos los apartados; no dejes datos sin declarar. |

## Política de privacidad

`PRIVACY.md` ya describe qué hace la app. Para Play necesitas publicarlo en una
URL. La forma más rápida es activar **GitHub Pages** en el repo y enlazar:

```
https://hisoka111373.github.io/neontranslate/PRIVACY.html
```

(o convierte el Markdown a HTML en la rama `gh-pages`). Asegúrate de que la URL
carga sin iniciar sesión y sin descargar archivos.
