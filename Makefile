.PHONY: help test lint build check models secrets

help:
	@echo "test     - tests unitarios"
	@echo "lint     - Android Lint"
	@echo "build    - APK de debug"
	@echo "check    - lint + tests + build"
	@echo "models   - verifica el catálogo contra Hugging Face"
	@echo "secrets  - busca secretos con gitleaks (si está instalado)"

test:
	./gradlew testDebugUnitTest

lint:
	./gradlew lintDebug

build:
	./gradlew assembleDebug

check: lint test build

models:
	python3 scripts/verify-models.py

secrets:
	@command -v gitleaks >/dev/null || { echo "Instala gitleaks: https://github.com/gitleaks/gitleaks"; exit 1; }
	gitleaks detect --source . --redact
