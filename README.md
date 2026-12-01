# XP-TRANSFER

**XP-TRANSFER** is an Android companion app concept for sending user-owned PKG packages from an Android phone to a compatible PlayStation 4 installation service on the same local network.

## Current milestone

The current branch, `feature/modern-titanium-red-ui`, establishes the first native Android UI shell:

- Kotlin + Jetpack Compose
- Titanium Red visual identity (titanium black, crimson red, metallic silver)
- Home, Transfers, Files, and Settings navigation
- PS4 discovery and manual-IP entry screens
- Phone document picker entry point and direct URL entry dialog
- GitHub Actions debug APK build

The connection and transfer controls are UI scaffolding only at this stage. They do not yet discover consoles, contact a PS4, download remote files, or install packages.

## Planned engineering phases

1. **UI foundation** — finish the responsive screens and verify the first APK.
2. **Connection layer** — local-network discovery plus manual IP, with explicit detection of supported services.
3. **Local package source** — safely read user-selected files through Android's Storage Access Framework.
4. **Remote URL source** — download direct package URLs with size, type, and integrity checks.
5. **Transfer adapters** — implement the documented Remote Package Installer protocol separately from GoldHEN payload-loading services.
6. **Queue and observability** — progress, speed, errors, retry policy, and transfer history.
7. **Device testing** — verify against a real compatible PS4 and a package the tester is authorized to install.

## Important protocol boundary

Remote Package Installer on port **12800** is a package-installation service. GoldHEN payload-loading ports such as **9090 / 9020 / 9021** are not interchangeable PKG upload endpoints. XP-TRANSFER must identify the active service and use the correct protocol adapter; it must never send a PKG file as if it were an ELF payload.

## Build

GitHub Actions builds a debug APK on pushes to `main` and `feature/**`, and on pull requests targeting `main`.

Artifact name: `xp-transfer-debug-apk`

## Safety and scope

Use the app only with packages you own or are authorized to install, and only on a console and network you are permitted to access. A successful APK build is not proof that a PS4 transfer or installation works; real-device protocol testing is required.
