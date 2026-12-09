#!/usr/bin/env python3
"""Sube la versión de la app en app/build.gradle.kts.

Uso:
    python3 scripts/bump-version.py patch   # 1.8.0 -> 1.8.1
    python3 scripts/bump-version.py minor   # 1.8.0 -> 1.9.0
    python3 scripts/bump-version.py major   # 1.8.0 -> 2.0.0

Siempre incrementa versionCode en 1, que es lo que exige Play Store para
cada subida (aunque el versionName no cambie).
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

BUILD_FILE = Path(__file__).resolve().parent.parent / "app/build.gradle.kts"

VERSION_CODE = re.compile(r"(versionCode\s*=\s*)(\d+)")
VERSION_NAME = re.compile(r'(versionName\s*=\s*")(\d+)\.(\d+)\.(\d+)(")')


def main(argv: list[str]) -> int:
    if len(argv) != 2 or argv[1] not in {"patch", "minor", "major"}:
        print(__doc__, file=sys.stderr)
        return 2

    parte = argv[1]
    texto = BUILD_FILE.read_text(encoding="utf-8")

    code = VERSION_CODE.search(texto)
    name = VERSION_NAME.search(texto)
    if not code or not name:
        print("No se encontró versionCode/versionName en el build file.", file=sys.stderr)
        return 1

    actual_code = int(code.group(2))
    mayor, menor, parche = (int(g) for g in name.group(2, 3, 4))

    if parte == "major":
        mayor, menor, parche = mayor + 1, 0, 0
    elif parte == "minor":
        menor, parche = menor + 1, 0
    else:
        parche += 1

    nuevo_code = actual_code + 1
    nuevo_nombre = f"{mayor}.{menor}.{parche}"

    texto = VERSION_CODE.sub(lambda m: f"{m.group(1)}{nuevo_code}", texto, count=1)
    texto = VERSION_NAME.sub(
        lambda m: f'{m.group(1)}{nuevo_nombre}{m.group(5)}',
        texto,
        count=1,
    )
    BUILD_FILE.write_text(texto, encoding="utf-8")

    print(f"versionCode: {actual_code} -> {nuevo_code}")
    print(f"versionName: {name.group(2)}.{name.group(3)}.{name.group(4)} -> {nuevo_nombre}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
