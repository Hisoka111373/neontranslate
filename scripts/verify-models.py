#!/usr/bin/env python3
"""Verifica que el catálogo de modelos coincida con Hugging Face.

Lee las URLs, tamaños y SHA-256 declarados en LocalModels.kt y VoiceModels.kt,
consulta la API de Hugging Face en el commit fijado y falla si algo no coincide.

Uso:
    python3 scripts/verify-models.py [--timeout 20]
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CATALOG_FILES = [
    ROOT / "app/src/main/java/com/apkscode/neontranslate/ai/LocalModels.kt",
    ROOT / "app/src/main/java/com/apkscode/neontranslate/voice/VoiceModels.kt",
]

BLOQUE = re.compile(r"(?:LocalModelInfo|VoiceModelInfo)\((.*?)\n\s{4,8}\),?", re.S)
LITERAL = re.compile(r'"([^"]*)"')
TAMANO = re.compile(r"sizeBytes\s*=\s*([0-9_]+)L")
SHA = re.compile(r'sha256\s*=\s*"([0-9a-fA-F]{64})"')
ID = re.compile(r'id\s*=\s*"([^"]+)"')
URL_HF = re.compile(
    r"https://huggingface\.co/([^/]+/[^/]+)/resolve/([0-9a-f]{7,40})/(.+)"
)


def urls_from_block(bloque: str) -> list[str]:
    literales = LITERAL.findall(bloque)
    urls: list[str] = []
    actual = ""
    for literal in literales:
        if actual:
            actual += literal
            if actual.endswith((".litertlm", ".tflite", ".gguf", ".bin")):
                urls.append(actual)
                actual = ""
            continue
        if literal.startswith("https://huggingface.co/"):
            if literal.endswith((".litertlm", ".tflite", ".gguf", ".bin")):
                urls.append(literal)
            else:
                actual = literal
    return urls


def modelos() -> list[dict]:
    encontrados: list[dict] = []
    for archivo in CATALOG_FILES:
        texto = archivo.read_text(encoding="utf-8")
        for bloque in BLOQUE.finditer(texto):
            contenido = bloque.group(1)
            tamano = TAMANO.search(contenido)
            sha = SHA.search(contenido)
            ident = ID.search(contenido)
            if not tamano or not sha or not ident:
                continue
            urls = urls_from_block(contenido)
            if not urls:
                continue
            encontrados.append(
                {
                    "archivo": archivo.name,
                    "id": ident.group(1),
                    "size": int(tamano.group(1).replace("_", "")),
                    "sha256": sha.group(1).lower(),
                    "urls": urls,
                }
            )
    return encontrados


def consultar(url: str, timeout: float) -> tuple[int, str | None, int | None]:
    match = URL_HF.match(url)
    if not match:
        raise ValueError(f"URL no soportada: {url}")
    repo, revision, ruta = match.groups()
    endpoint = f"https://huggingface.co/api/models/{repo}/tree/{revision}?recursive=1"
    peticion = urllib.request.Request(endpoint, headers={"User-Agent": "NeonTranslate-CI"})
    with urllib.request.urlopen(peticion, timeout=timeout) as respuesta:
        datos = json.load(respuesta)
    for entrada in datos:
        if entrada.get("path") != ruta:
            continue
        lfs = entrada.get("lfs") or {}
        return int(entrada.get("size", 0)), lfs.get("oid"), None
    return 0, None, None


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--timeout", type=float, default=20.0)
    args = parser.parse_args()

    catalogo = modelos()
    if not catalogo:
        print("No se encontró ningún modelo en el catálogo.", file=sys.stderr)
        return 1

    fallos = 0
    for modelo in catalogo:
        print(f"\n{modelo['id']} ({modelo['archivo']})")
        for url in modelo["urls"]:
            try:
                tamano, sha, error = consultar(url, args.timeout)
            except (urllib.error.URLError, ValueError, json.JSONDecodeError) as exc:
                print(f"  ✗ {url}\n    {exc}")
                fallos += 1
                continue
            if error or sha is None:
                print(f"  ✗ {url}\n    archivo no encontrado en el commit fijado")
                fallos += 1
                continue
            problemas = []
            if tamano != modelo["size"]:
                problemas.append(f"tamaño {tamano} != {modelo['size']}")
            if sha.lower() != modelo["sha256"]:
                problemas.append(f"sha256 {sha} != {modelo['sha256']}")
            if problemas:
                print(f"  ✗ {url}\n    " + "\n    ".join(problemas))
                fallos += 1
            else:
                print(f"  ✓ {tamano} bytes · sha256 correcto")

    print()
    if fallos:
        print(f"{fallos} problema(s) encontrados.", file=sys.stderr)
        return 1
    print(f"{len(catalogo)} modelos verificados correctamente.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
