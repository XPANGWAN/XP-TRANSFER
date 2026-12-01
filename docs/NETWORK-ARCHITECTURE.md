# XP-TRANSFER Network Architecture

## Product-level transfer order

The user sees one action: **Send to PS4**. The app must prefer the GoldHEN BinLoader route using the DirectPackageInstaller (DPI) payload protocol, then fall back to Remote Package Installer (RPI) only if the primary route cannot be initialized.

These are two distinct protocols. Do not send raw PKG bytes to the BinLoader TCP port.

## Primary: GoldHEN BinLoader + DPI payload protocol

Reference implementation: https://github.com/marcussacana/DirectPackageInstaller

GoldHEN exposes its BinLoader server, normally on TCP port 9090. DPI does more than open a TCP connection and write a PKG:

1. The Android app starts a phone-side HTTP service (DPI commonly uses TCP 9898) and exposes the selected PKG through a URL.
2. The phone starts a separate TCP listener on its LAN address and a configurable service port.
3. The phone connects to the PS4 BinLoader socket (normally TCP 9090).
4. The phone sends the DPI installer payload binary to BinLoader. That payload is the PS4-side component that knows how to install a PKG.
5. The payload connects back to the phone-side TCP listener.
6. The phone sends a binary metadata packet: command/type, URL length and URL, friendly-name length and name, Content ID length and ID, package content-type length and value, package size, and optional icon length/data.
7. The payload fetches the PKG from the phone-side HTTP service. The HTTP service must support correct byte-range responses (206, Content-Range, suffix ranges, 416) because package metadata and contents may be requested at arbitrary offsets.
8. The app reports payload handoff and HTTP serving progress separately. A successful payload send is not proof that installation completed.

The payload binary must be the matching DPI installer payload, not an arbitrary GoldHEN payload or a PKG file. The implementation must validate the payload asset, patch its phone IP and listener port at the expected marker, handle partial socket writes, timeouts, reconnects, and cleanup, and must not report success before the PS4 payload connects back and accepts package metadata.

GoldHEN status can be checked with GET http://PS4-IP:9090/status; the expected ready status is documented by DPI's implementation. Port 9020/9021 probing is compatibility behavior in some payload-loader environments, not a guarantee that a DPI-compatible installer payload is running there. Keep the default DPI route on the documented GoldHEN BinLoader port unless the user configures a supported alternative.

## Fallback: Remote Package Installer

RPI is a separate HTTP service on TCP port 12800:

1. Verify the RPI endpoint (the existing app uses POST /api/is_exists).
2. Expose the selected PKG through the phone-side HTTP Range server.
3. Submit POST http://PS4-IP:12800/api/install with the direct package URL and the RPI JSON request: {"type":"direct","packages":["http://PHONE-IP:PORT/...pkg"]}.
4. Track the RPI task ID when the RPI version returns one.

RPI is only the fallback route in XP-TRANSFER. Do not require users to open RPI when BinLoader/DPI is available.

## Discovery and manual IP

Discovery should probe both services independently and retain per-service capability results for each PS4 IP:

- DPI/BinLoader: check the GoldHEN status endpoint on TCP 9090.
- RPI: verify its HTTP API on TCP 12800.

A device is a usable console candidate if either service responds. Manual IP entry must perform the same dual-service checks. The UI should show a simple connection result and hide protocol/port details unless the user opens diagnostics.

## Current implementation status

The repository currently has an RPI-focused transfer client and phone-side Range HTTP server. The DPI/BinLoader route is not yet implemented: it still needs the matching installer payload binary, the phone-side callback listener, binary metadata serialization, connection lifecycle handling, and real PS4 testing. Do not claim BinLoader transfer is available until all of those are integrated and validated.

## Required verification

- Unit tests for metadata packet byte order, UTF-8 lengths, package size, and optional icon.
- Socket tests for fragmented writes, timeout, disconnect, and callback ordering.
- HTTP tests for HEAD, full GET, open-ended ranges, suffix ranges, invalid ranges, and concurrent requests.
- Manual test on a real GoldHEN PS4: BinLoader primary route succeeds with RPI closed.
- Manual fallback test: BinLoader unavailable, RPI open, same Send action uses RPI.
- Negative test: neither service available; app explains how to enable GoldHEN BinLoader or RPI.