# ITMegaTool

**ITMegaTool** is an offline-first, light-by-default (with Light / Dark / Auto theme settings) Android multitool built in Kotlin and Jetpack Compose (Material 3) for sysadmins, network engineers, DevOps/SREs, and field technicians.

## Download APK

A prebuilt installable Android APK is included in this repository:
- [`releases/ITMegaTool-v1.3.apk`](releases/ITMegaTool-v1.3.apk)

> **Requirements:** Android 8.0 (API 26) or higher.

---

## Features

### Google Material 3 (GS) Design & Adaptive Layout
- **Google-style Light-First UI**: Clean Google Blue (`#1A73E8`), crisp cards, pill navigation, and Light / Dark / Auto theme switcher in Settings
- **Collapsible Categories**: Every tool category collapses and expands smoothly with an animated triangle (`▸` / `▾`) in both Phone Dashboard and Tablet/Foldable Sidebar
- **1/4 Sections + 3/4 Content Landscape Shell**: Preserves the phone UI on phones and switches to a 4-quarter split workspace across all screens on foldables and tablets in landscape

### Cloud Computing (AWS, Azure, Google Cloud)
- **Live Regional Latency Benchmark**: Concurrent TCP/443 RTT tests against official AWS, Azure, and Google Cloud (GCP) regions
- **Cloud VPC / Subnet Capacity Planner**: Calculates usable IPs accounting for provider-reserved subnet addresses (AWS 5, Azure 5, GCP 4)
- **CLI Command Builder**: Ready-to-copy `aws`, `az`, and `gcloud` commands (Compute, EKS/AKS/GKE, S3/Blob/GCS, SSM/Bastion/IAP, IMDS metadata)

### Local Domains & Active Directory
- **AD SRV Discovery**: Pure-Kotlin UDP/53 `SRV` lookups (`_ldap._tcp.dc._msdcs`, `_kerberos._tcp`, `_gc._tcp`, `_kpasswd._tcp`) and automatic Base DN conversion
- **Domain Controller Health Matrix**: Probes critical AD ports (`53`, `88`, `135`, `389`, `445`, `464`, `636`, `3268`, `3269`, `5985`, `5986`)
- **LDAPS / Enterprise TLS Certificate Inspector**: Live TLS handshake on `636`/`3269`/`5986`/`443` showing subject, issuer, expiry countdown, SANs, and SHA-256 fingerprint

### Remote Access & Host Management (Secure Connections)
- **Host Inventory Manager**: Save, edit, favorite, filter, group, probe online status/banners, and export (`JSON`, keys redacted)
- **Secure Auth & Encryption**: **SSH Private Keys (PEM / OpenSSH)** + passphrase, **Telnet over TLS (992)** with strict CA toggle, **RDP NLA + TLS** enforcement, **WinRM HTTPS (5986)**, **VNC TLS**, **SFTP Key**, and **SHA-256 Host-Key / Certificate Pinning** against MITM
- **Built-in Live SSH & Telnet Consoles**: Real interactive SSH (`JSch`) and Telnet/TLS terminal with quick keys and transcript export

### Network Discovery & Diagnostics
- **Scoped Network Scanner**: Scan auto-detected local subnet, custom **CIDR block**, or **IP range**; discovers live hosts, reverse DNS hostnames, MAC addresses & OUI vendor lookup, latency, open ports/services, and inferred device types
- **One-Tap Export & Chaining**: Export scan results as **CSV**, **JSON**, or **Markdown** files/clipboard, or save any discovered device straight into Remote Host Manager

### Settings & Appearance
- **Theme Switcher**: Choose **Light** (default), **Dark** (OLED), or **Auto (System)**
- **Adaptive Foldable & Tablet Landscape Layout**: Keeps the clean single-column UI on phones, and automatically switches to a **1/4 Sections + 3/4 Content** split workspace across all screens on foldables and tablets in landscape
- **Network Defaults**: Configurable default DNS resolver, scanner probe timeout, and parallel scan threads

### Linux & Sysadmin
- **Linux `chmod` Calculator**
  - Interactive Owner / Group / Other (`r/w/x`) permission matrix
  - Full Special Bits support: **SUID (4)**, **SGID (2)**, and **Sticky Bit (1)** with accurate `s`/`S`/`t`/`T` `ls -l` rendering
  - Bidirectional 3- and 4-digit octal input (`755`, `0644`, `1777`, `4755`)
  - File vs. Directory toggle, equivalent `umask` calculator, one-tap copyable octal/symbolic/`chmod -R` commands
  - Curated sysadmin presets (`755`, `644`, `600`, `400`, `700`, `750`, `664`, `1777`, `2775`, `4755`) and live security advisories
- **Encoders, Hashes & Password Generator**
  - Base64, Hex, and URL encode/decode
  - Live `SHA-256`, `SHA-1`, and `MD5` digest computation
  - Offline `SecureRandom` password generator (12–48 chars)

### Networking & Diagnostics
- **IPv4 Subnet / CIDR Calculator**
  - Network/broadcast addresses, subnet & wildcard masks, usable host range (including RFC 3021 `/31` and `/32`), RFC 1918/CGNAT/Public scope, and binary breakdown
  - One-tap **Tool Chaining** straight into Ping or Port Scanner
- **Ping & Latency Monitor**
  - Continuous ICMP/reachability probe with live Canvas latency sparkline, min/avg/max, jitter, and packet loss
  - Export clean Markdown diagnostic reports for tickets
- **DNS Toolkit**
  - Pure-Kotlin RFC 1035 UDP/53 resolver supporting `A`, `AAAA`, `MX`, `TXT`, `CNAME`, `NS`, and `PTR` (auto-reverses IPv4 to `.in-addr.arpa`)
  - Configurable resolver (`1.1.1.1`, `8.8.8.8`, `9.9.9.9`, or custom LAN/corporate DNS)
  - Chain resolved IPs directly into Ping or Port Scanner
- **TCP Port Scanner**
  - Concurrent coroutine-based TCP scanner with curated IT presets (*Common IT*, *Web & Proxy*, *Databases*, *Remote Admin*), custom port ranges, and service name fingerprints

### Reference & Ergonomics
- **Offline Cheat Sheets**: Searchable well-known ports, HTTP status codes, T568A/T568B Ethernet pinouts, and CIDR table
- **Live Local Interface Banner**: Instant local IPv4/prefix and active DNS readout on the dashboard
- **OLED Dark & Daylight Mode**: Dark-first Material 3 theme with one-tap toggle for bright environments

---

## Build from Source

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

Built with Kotlin, Jetpack Compose (Material 3), Navigation 3, and Android Gradle Plugin 9.
