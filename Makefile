SHELL := /usr/bin/env bash
.SHELLFLAGS := -euo pipefail -c
.DEFAULT_GOAL := help

GRADLE := ./gradlew
ANDROID_SDK ?= $(or $(ANDROID_HOME),$(ANDROID_SDK_ROOT),$(HOME)/Library/Android/sdk)
ADB ?= $(if $(shell command -v adb 2>/dev/null),adb,$(ANDROID_SDK)/platform-tools/adb)
EMULATOR ?= $(if $(shell command -v emulator 2>/dev/null),emulator,$(ANDROID_SDK)/emulator/emulator)
AVD ?=
SAMPLE_APP_ID := com.appsflyer.segment.app

.PHONY: help build test lint emulator sample sample-install sample-run check publish-local clean

help: ## Show this help menu
	@grep -E '^[a-zA-Z0-9_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "\033[36m%-16s\033[0m %s\n", $$1, $$2}'

build: ## Build the :lib release AAR library
	$(GRADLE) :lib:assembleRelease

test: ## Run unit tests across all modules (matches CI)
	$(GRADLE) test

lint: ## Run Android Lint checks
	$(GRADLE) lint

emulator: ## Boot an Android emulator if no device is connected (override AVD to pick one)
	@if "$(ADB)" devices | awk 'NR>1 && $$2=="device" {found=1} END {exit !found}'; then \
		exit 0; \
	fi; \
	if ! "$(ADB)" devices | awk 'NR>1 && $$2=="offline" {found=1} END {exit !found}'; then \
		AVD_NAME="$(AVD)"; \
		if [ -z "$$AVD_NAME" ]; then \
			AVD_NAME="$$("$(EMULATOR)" -list-avds | sed -n '1p')"; \
		fi; \
		if [ -z "$$AVD_NAME" ]; then \
			echo "No Android AVD found. Create one in Android Studio Device Manager." >&2; \
			exit 1; \
		fi; \
		echo "Starting emulator '$$AVD_NAME'..."; \
		nohup "$(EMULATOR)" -avd "$$AVD_NAME" </dev/null >/dev/null 2>&1 & \
	fi; \
	"$(ADB)" wait-for-device; \
	for _ in $$(seq 1 60); do \
		if [ "$$("$(ADB)" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" = "1" ]; then \
			exit 0; \
		fi; \
		sleep 2; \
	done; \
	echo "Timed out waiting for Android device to finish booting." >&2; \
	exit 1

sample: ## Build the :example debug APK
	$(GRADLE) :example:assembleDebug

sample-install: emulator ## Boot emulator if needed and install :example debug APK
	$(GRADLE) :example:installDebug

sample-run: sample-install ## Install and launch :example on a connected device or emulator
	"$(ADB)" shell am start -n $(SAMPLE_APP_ID)/.MainActivity

check: test lint build sample ## Run tests, lint, library build, and sample build

publish-local: ## Publish the :lib release AAR to local Maven (~/.m2)
	$(GRADLE) :lib:publishToMavenLocal

clean: ## Clean Gradle build artifacts
	$(GRADLE) clean
