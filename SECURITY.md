# Política de seguridad

## Versiones soportadas

Solo la última versión publicada recibe correcciones de seguridad.

| Versión | Soportada |
|---|---|
| 1.8.x | ✅ |
| ≤ 1.7 | ❌ |

## Reportar una vulnerabilidad

**No abras un issue público.** Usa
[GitHub Security Advisories](https://github.com/Hisoka111373/neontranslate/security/advisories/new)
o escribe a `Hisoka111373` en GitHub con:

- Versión afectada y dispositivo/Android.
- Pasos para reproducir.
- Impacto esperado.
- Prueba de concepto si la tienes.

Responderemos en un plazo orientativo de 7 días.

## Claves de firma

La keystore de release **no** forma parte del repositorio y está excluida por
`.gitignore`. Cualquier keystore o contraseña que haya estado alguna vez en el
historial de Git debe considerarse comprometida: hay que generar una nueva y
publicar una versión nueva.

> Nota histórica: las versiones ≤ 1.7 se firmaron con una clave que estuvo
> commiteada en el repositorio. Esa clave está comprometida y no se volverá a
> usar. Los usuarios deben desinstalar la versión antigua e instalar la nueva
> (Android no permite actualizar entre claves distintas).

## Modelos descargados

- Las URLs están fijadas a un commit de Hugging Face.
- Se verifica tamaño exacto y SHA-256 antes de usar el archivo.
- Un archivo inválido se descarta y nunca se carga en el motor de inferencia.

## Alcance

Quedan fuera de alcance: fallos en modelos de terceros, ataques que requieran un
dispositivo rooteado, y el contenido enviado a servicios de traducción online
configurados por el usuario.
