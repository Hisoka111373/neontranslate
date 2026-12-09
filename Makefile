.PHONY: help test lint build bundle check models secrets version assets

help:
	@echo "test     - tests unitarios"
	@echo "lint     - Android Lint"
	@echo "build    - APK de debug"
	@echo "bundle   - AAB de release (Play Store)"
	@echo "check    - lint + tests + build + AAB"
	@echo "models   - verifica el catálogo contra Hugging Face"
	@echo "secrets  - busca secretos con gitleaks (si está instalado)"
	@echo "version  - sube versionCode/versionName"
	@echo "assets   - genera icono y gráfico para Play Store"

test:
	./gradlew testDebugUnitTest

lint:
	./gradlew lintDebug

build:
	./gradlew assembleDebug

bundle:
	./gradlew bundleRelease

check: lint test build bundle

models:
	python3 scripts/verify-models.py

version:
	@test -n "$(BUMP)" || { echo "Uso: make version BUMP=patch|minor|major"; exit 1; }
	python3 scripts/bump-version.py $(BUMP)

assets:
	python3 scripts/make-store-assets.py

secrets:
	@command -v gitleaks >/dev/null || { echo "Instala gitleaks: https://github.com/gitleaks/gitleaks"; exit 1; }
	gitleaks detect --source . --redact
