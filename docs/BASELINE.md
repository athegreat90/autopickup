# Baseline (before the 4.0 work)

Measured on 2026-12-14 from `main` @ b9a1d6e, Windows 11, JDK 25 toolchain.

| Item | Value |
|---|---|
| `gradlew build` | success, 1m57s (warm daemon, deps cached) |
| Tests | 25 passed, 0 failed, 0 skipped (BlacklistHelper 10, ConfigEvents 4, ModConfig 3, PickupEvents 7, ServerAutoPickupMod 1) |
| Coverage | not measured (no JaCoCo configured) |
| Jar size | `autopickupmod-3.1.0.jar` 24,911 bytes |
| Source size | 218 Kotlin lines in 6 files |
| Runtime dependency | KotlinLangForge 2.14.1 (required, not embedded) |
| Supported range | Minecraft 26.1.2 – 26.3, NeoForge ≥ 26.1.2.109, built against 26.3 / 26.3.0.83 |
| CI (`Build` workflow, latest run) | 2m16s; runs on every `push` and `pull_request` (duplicate runs per PR) |
| Runtime performance | not measured yet; see Phase 10 |

## After the 4.0 work (same machine, 2026-12-14)

| Item | Value |
|---|---|
| `gradlew build` | success, 2m13s |
| Tests | unit tests pass; 13 in-game tests pass (`gradlew runGameTestServer`, about 2-4 min) |
| Coverage (unit tests only) | lines 83%, branches 64%, instructions 73% |
| Jar size | `autopickupmod-4.0.0.jar` 43,328 bytes (was 24,911) |
| Source size | about 700 Kotlin lines main, same tests plus game tests |
| Runtime dependency | unchanged: KotlinLangForge 2.14.1 |
| Runtime performance | **not measured** (no spark/JFR run); only the proximity-query count is lower by construction |
