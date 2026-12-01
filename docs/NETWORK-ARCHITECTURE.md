# XP-TRANSFER Network Architecture

## PS4 package installation

XP-TRANSFER uses the Remote Package Installer (RPI) HTTP API on the PS4 at TCP port 12800.

1. The Android app discovers hosts on the current IPv4 LAN by probing port 12800 and verifying the RPI `POST /api/is_exists` endpoint.
2. Manual IPv4 entry is also supported.
3. The phone starts a temporary HTTP file server on TCP port 8787.
4. The server exposes only the selected package through a random per-session path.
5. The server supports HTTP `Range` requests (206 Partial Content). RPI reads package metadata from arbitrary offsets, so a basic sequential-only file server is not sufficient.
6. The app submits `POST /api/install` with the legacy RPI JSON body:
   `{"type":"direct","packages":["http://PHONE-IP:8787/...pkg"]}`.

Keep XP-TRANSFER open and on the same local network while the PS4 is fetching the package. The PS4's Remote Package Installer homebrew must be open in the foreground when it receives the command. The app does not claim that the PS4 has completed installation merely because the HTTP request was accepted.

## GoldHEN payload ports are a separate protocol

GoldHEN BinLoader on port 9090 and compatible raw payload loaders on ports such as 9020/9021 accept executable payload bytes (for example, compatible .bin/.elf payloads). They are **not** the Remote Package Installer API and cannot be substituted as a PKG installation endpoint. XP-TRANSFER keeps PKG installation on RPI port 12800; payload injection, if added, must be a separate feature with explicit payload-file validation and firmware compatibility warnings.

## Current limitations

- Discovery scans the active IPv4 subnet; guest Wi-Fi isolation, VPNs, multiple LANs, or firewall rules can prevent discovery.
- Manual IP entry is available when subnet scanning cannot find the console.
- The local HTTP server currently serves one selected package at a time.
- A direct URL is downloaded to the phone first; then the selected local file can be sent to the PS4.
- No successful end-to-end PS4 installation has been verified yet. This requires a real PS4 with compatible RPI homebrew and an actual PKG transfer test.
