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

The current branch includes initial implementations of LAN discovery, manual RPI probing, Android PKG selection, direct HTTP(S) PKG download, a phone-hosted HTTP Range server, RPI direct-install requests, and task-progress polling. These integrations compile, but their behavior has not yet been validated against a real PS4/RPI installation.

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


## Android source architecture

The Android source is split by responsibility so future work does not accumulate in `MainActivity.kt`. Network and file-transfer implementations are present but remain under integration testing:

```
app/src/main/java/com/xp/transfer/
├── MainActivity.kt                 # Android entry point only
├── XPTransferApp.kt                # App state, navigation, dialogs and app shell
├── ui/
│   ├── theme/
│   │   └── XPTransferTheme.kt      # Titanium Red palette and Material theme
│   ├── screens/
│   │   └── AppScreens.kt           # Home, Transfers, Files and Settings screens
│   └── components/
│       ├── CommonComponents.kt    # Shared headers, labels, empty states and settings
│       ├── HomeComponents.kt      # Home cards and transfer overview components
│       └── Dialogs.kt             # Reusable input and information dialogs
├── data/                           # Planned: repositories and data sources
├── domain/                         # Planned: models and transfer use cases
└── network/                        # Planned: discovery and PS4 service adapters
```

New functionality should be added in its matching layer: UI in `ui/`, state orchestration in the app layer, transfer rules in `domain/`, storage/network access in `data/` and `network/`. Keep `MainActivity.kt` limited to Android lifecycle setup and launching the app.
