# Modelos

NeonTranslate no incluye modelos en el APK: se descargan en el dispositivo bajo
demanda. Este documento resume su procedencia, licencia e integridad.

## Catálogo

| Modelo | Uso | Repositorio | Licencia |
|---|---|---|---|
| Gemma 3 270M IT (LiteRT-LM) | Traducción local ultraligera | `warped-community/gemma-3-270m-it-litert-lm` | [Gemma Terms of Use](https://ai.google.dev/gemma/terms) |
| Qwen3 0.6B (int4, LiteRT-LM) | Traducción local equilibrada | `litert-community/Qwen3-0.6B-int4` | [Apache-2.0](https://huggingface.co/litert-community/Qwen3-0.6B-int4) |
| Gemma 3 1B IT (int4, LiteRT-LM) | Traducción local de calidad | `lotapa/gemma3-1b-it-int4.litertlm` | [Gemma Terms of Use](https://ai.google.dev/gemma/terms) |
| Kokoro 82M (int8/fp16) | Voz neuronal offline | `litert-community/Kokoro-82M` | [Apache-2.0](https://huggingface.co/litert-community/Kokoro-82M) |

Los modelos de ML Kit (traducción, identificación de idioma y OCR) se rigen por
los términos de Google ML Kit.

Las licencias de los modelos son independientes de la licencia MIT del código.

## Integridad

Cada entrada del catálogo declara:

1. URL con el commit fijado (`/resolve/<sha>/...`), nunca `main`.
2. Tamaño exacto en bytes.
3. SHA-256 del archivo LFS.

Antes de usar un archivo, `FileDownloader` comprueba tamaño y SHA-256. Si no
coinciden, lo borra y reintenta una vez. Un archivo inválido nunca llega al motor
de inferencia.

Para verificar el catálogo contra Hugging Face:

```bash
python3 scripts/verify-models.py
```

La CI lo ejecuta cuando cambian los catálogos, semanalmente y de forma manual.

## Añadir o actualizar un modelo

1. Elige un repositorio y un commit concretos.
2. Obtén el tamaño y el SHA-256 del archivo LFS:

   ```bash
   curl -s "https://huggingface.co/api/models/<repo>/tree/<commit>?recursive=1" \
     | python3 -m json.tool
   ```

3. Añade la entrada en `LocalModels.kt` o `VoiceModels.kt`.
4. Ejecuta `python3 scripts/verify-models.py`.
5. Prueba la descarga, la reanudación y el borrado en un dispositivo real.
