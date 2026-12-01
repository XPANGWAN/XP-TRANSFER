# XP-TRANSFER

**XP-TRANSFER** is an Android companion app for sending user-owned PKG packages from an Android phone to a compatible PlayStation 4 on the same local network.

## Transfer priority (product decision)

The user sees one action: **Send to PS4**. The app detects the available installation service and selects the transport automatically:

1. **Primary — GoldHEN BinLoader through the DirectPackageInstaller (DPI) payload protocol.** This is not a raw PKG upload to port 9090. DPI starts a phone-side HTTP service (commonly TCP 9898), connects to the GoldHEN BinLoader (commonly TCP 9090), sends the DPI installer payload, and then exchanges package metadata with the payload over a separate phone-side TCP connection. The payload retrieves PKG bytes from the phone-side HTTP server, which must support byte-range requests.
2. **Fallback — Remote Package Installer (RPI)** using its HTTP API on TCP 12800, only when the DPI/BinLoader route is unavailable or cannot be initialized.

The app must not treat GoldHEN's BinLoader port as an RPI endpoint or send PKG bytes directly to it. The DPI payload protocol and the RPI HTTP API are separate adapters.

## Current implementation status

The current app contains an RPI-oriented implementation. The DPI/BinLoader primary adapter, its matching installer payload asset, bidirectional socket handshake, and end-to-end PS4 validation are **not yet complete**. Do not label BinLoader transfer as implemented until those pieces are integrated and tested on a real console. A successful Android build alone does not prove a PS4 install works.

## Current milestone

- Native Kotlin + Jetpack Compose.
- Titanium Red identity: titanium black, crimson red, metallic silver.
- Home, Transfers, Files, and Settings navigation.
- Android PKG picker, direct URL downloader, local HTTP Range server.
- Initial RPI adapter and LAN discovery.
- GitHub Actions debug APK workflow.

## References

- DirectPackageInstaller: https://github.com/marcussacana/DirectPackageInstaller
- GoldHEN: https://github.com/GoldHEN/GoldHEN

Use only packages you own or are authorized to install, and only on a console and network you are permitted to access.