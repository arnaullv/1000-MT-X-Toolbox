# 1000 MT-X Toolbox

A simple, clean Android diagnostic app for the **CFMoto 1000 MT-X (CF900-2H / CF9002)** motorcycle, designed to work over Bluetooth Classic (SPP/RFCOMM) with an **OBDLink LX** (STN chipset, recommended) or compatible **ELM327** adapter.

Protocol definitions, module addresses, DIDs, and security-access constants are based on community research from [arnaullv/Test-Cfmoto-MTX-1000-OBD](https://github.com/arnaullv/Test-Cfmoto-MTX-1000-OBD).

---

## Screenshots

<table>
  <tr>
    <td align="center"><b>Live Telemetry</b><br/><img src="public/assets/aistudio/Screenshot_20270101_145107_1000_MT-X_Toolbox_b3f0bd92.jpg" width="200" alt="Live telemetry screen showing RPM, speed, gear, battery, and throttle" /></td>
    <td align="center"><b>Switches &amp; Sensors</b><br/><img src="public/assets/aistudio/Screenshot_20270101_145115_1000_MT-X_Toolbox_55e244ea.jpg" width="200" alt="Live screen showing clutch lever, sidestand, coolant, intake air, and O2 sensors" /></td>
    <td align="center"><b>Service Reset</b><br/><img src="public/assets/aistudio/Screenshot_20270101_145202_1000_MT-X_Toolbox_bacc3135.jpg" width="200" alt="Service reset screen reading F205 and F206 from the dashboard" /></td>
    <td align="center"><b>TPMS &amp; Tools</b><br/><img src="public/assets/aistudio/Screenshot_20270101_145153_1000_MT-X_Toolbox_c08d80ce.jpg" width="200" alt="TPMS sensor ID reading and learn tools screen" /></td>
  </tr>
</table>

---

## ⚠️ Important Disclaimer — Use at Your Own Risk

**Read carefully before connecting this app to any motorcycle:**

- **Provided "AS IS" without warranty of any kind.** Use this software entirely at your own risk and responsibility.
- **Potential risks:** Sending OBD-II / UDS diagnostic commands—especially write operations such as clearing trouble codes, resetting service intervals, or running TPMS sensor learning routines—can alter vehicle configuration, trigger warning lights, cause unexpected ECU behavior, or potentially require dealer intervention to recover.
- **Untested procedures:** Certain functions (including TPMS sensor learning) are **untested on production hardware** and are explicitly flagged in the app.
- **Safety first:** **Never operate this app or look at your phone while riding.** Only run diagnostics, fault clears, service resets, or learning routines with the motorcycle stationary, on a level stand, **ignition ON**, and **engine OFF** (unless a specific procedure states otherwise).
- **Warranty & compliance:** Modifying ECU settings or resetting service counters yourself may affect your manufacturer warranty or local inspection requirements. You are solely responsible for checking and complying with applicable laws and warranty terms.
- **No liability:** The authors and contributors accept **no responsibility or liability** for any damage to your motorcycle, ECU, battery, adapter, or mobile device, or for any personal injury, loss, or costs resulting from the use or misuse of this app.
- **Independent project:** This is an unofficial community project. It is **not affiliated with, endorsed by, or sponsored by** CFMoto, OBDLink / ScanTool, ELM Electronics, or Actia. All trademarks belong to their respective owners.

---

## ✅ What This App Does

- **Bluetooth Adapter Connection**
  - Connects to paired **OBDLink LX** (STN chipset with full CF9002 ISO-TP flow-control init) or compatible **ELM327** Bluetooth Classic adapters.
  - Uses multi-strategy RFCOMM fallback for reliable connection on modern Android versions.
  - Automatically reconnects to your last saved adapter if the live stream stops/drops or when switching to the **Faults**, **Service**, or **Tools** tabs (skipped after a manual **Disconnect**).
- **Live Telemetry**
  - Automatically reads the motorcycle VIN after connecting (`09 02` → Engine `22 F1 90` → Dashboard `22 F1 90`) and displays it in the main screen header (`VIN: -` while disconnected).
  - Streams standard OBD-II Mode `01` data: RPM, speed, coolant/intake/ambient temperatures, throttle position, engine load, MAP, timing advance, and O2 sensor voltages.
  - Reads CF9002-specific Engine ECU (`7E0`/`7E8`) DIDs: engaged gear (`0132`), shifter voltage (`0321`), battery voltage (`010A`), RPM fallback (`0104`), clutch switch (`0190`), and sidestand switch (`0237`).
- **Trouble Codes (DTCs)**
  - Physically addressed **Engine ECU** (`7E0`/`7E8`) Mode `03`/`07` read and Mode `04` clear (avoids phantom codes caused by broadcast collisions).
  - **Dashboard** (`714`/`794`) and **ABS** (`7E1`/`7E9`) UDS `19 02 09` read (filtered for active/confirmed codes) and `14 FF FF FF` clear.
- **Service Reset (Dashboard `714`/`794`)**
  - Reads service counter (`F205`) and remaining distance (`F206`).
  - Writes a custom next-service interval (`F206`) with automatic Dash SID `27` Level-1 security unlock and read-back verification.
  - Runs the factory default **5,000 km reset** (`2E F2 00 01`) with automatic unlock and read-back verification.
- **TPMS Tools (Dashboard `714`/`794`)**
  - Reads front and rear TPMS sensor IDs (`22 08 02`) and status (`22 06 00`).
  - Includes **untested** front (`5390`) and rear (`5391`) sensor learn routines with confirmation warnings and status polling (`31 03`).
- **Module Bus Scan**
  - Read-only `22 CF 00` presence sweep across all 6 CF900-2H modules: Dash (`714`/`794`), ABS (`7E1`/`7E9`), BCM (`715`/`795`), Engine (`7E0`/`7E8`), T-Box (`717`/`797`), and IMU (`7D4`/`7DC`).
- **Diagnostics & Privacy-First Logging**
  - Optional **Collect App Logs** checkbox on the **About** screen (records startup, navigation, Bluetooth frames, live summaries, faults, service resets, TPMS, and module scans into a local rolling 512 KB file).
  - **Send Log** shares the log as a `.txt` attachment via the standard Android share sheet; **Clear Saved Logs** deletes it anytime.
  - 100% local: no cloud backend, no user accounts, no ads, no analytics, and no automatic data uploads.
- **Engine ECU Shifter Readings & Quickshifter Tools (`7E0`/`7E8`)**
  - Read-only **Test Unlock** check (`10 03` → `27 01`/`27 02` with confirmed constant `D3 52 23 31`).
  - Reads shifter voltage (`0321`), gear (`0132`), clutch (`0190`/`0238`), sidestand (`0237`), battery (`010A`), RPM (`0104`), step/result flags (`0253`, `0254`, `0240`, `0256`, `0230`, `0232`), and gear deviation angle (`0231`).
  - Unlocked controls (with confirmation warnings, **untested on hardware**) for Quickshifter Self-Learning (`FF 04` + guided `N→1→2→3→4→5→6→5→4→3→2→1→N` step polling), Gear Position Self-Learning (`FF 02`), and Clear Learned Values (`FF 05` / `FF 03`).
- **Languages**
  - English, Spanish, Catalan, French, Italian, German, and Russian (follows your Android device language or Android 13+ per-app language setting).

---

## ❌ What This App Does NOT Do

- **No ABS Security Unlock:** ABS UDS DTC read/clear is supported, but CAN ABS security-access routines are not implemented.
- **No Oil Pressure readout:** The CF9002 Engine ECU data dump does not define an oil-pressure DID (tile shows unset by default).
- **No guaranteed TPMS support on cheap ELM327 clones:** Multi-frame `22 08 02` TPMS replies typically require an STN-based adapter such as **OBDLink LX**.
- **No ECU flashing, tuning, or remapping:** This app does not modify firmware, fuel/ignition maps, immobilizer keys, or odometer values.
- **No Bluetooth Low Energy (BLE) adapters yet:** Only Bluetooth Classic (SPP/RFCOMM) adapters are currently supported.
- **No iOS version:** Android only (Android 7.0 / API 24 and newer).
- **No official CFMoto support:** Do not contact CFMoto dealers or support regarding this app.

---

## Known Protocol Reference (CF900-2H / CF9002)

### CAN Module Addresses (HS-CAN, 500 kbit/s, 11-bit)

| Module | Request (TX) | Response (RX) | Notes |
| --- | :---: | :---: | --- |
| Engine ECU | `7E0` | `7E8` | OBD-II Mode `01`/`03`/`04`/`07`/`09`, CF9002 DIDs, Level-1 security solved (`D3 52 23 31`) |
| Dashboard | `714` | `794` | Service counters, TPMS, UDS DTCs, Level-1 security solved (`DASH.dll`) |
| ABS | `7E1` | `7E9` | UDS DTCs supported; CAN security access not implemented |
| BCM | `715` | `795` | Presence check via `22 CF 00` |
| T-Box | `717` | `797` | Presence check via `22 CF 00`; Level-1 constant known |
| IMU | `7D4` | `7DC` | Presence check via `22 CF 00` |

### Discovered DIDs

| Module | DID | Description | Scaling / Format |
| --- | :---: | --- | --- |
| All 6 | `CF00` | Module presence / voltage check | Read-only |
| Engine / Dash | `F190` | Vehicle Identification Number (VIN) | ASCII (fallback to Mode `09 02`) |
| Engine | `0104` | Engine RPM | 2 bytes, factor `0.5 rpm` |
| Engine | `010A` | Battery voltage | Unsigned, factor `0.1 V` |
| Engine | `0132` | Engaged gear | 1 byte (`0` = Neutral, `1–6` = gear) |
| Engine | `0190` | Clutch switch (primary) | 1 byte (`1` = pulled / active, `0` = released) |
| Engine | `0238` | Clutch switch (alternate, gear-learn precondition) | 1 byte (`1` = active) |
| Engine | `0237` | Sidestand switch | 1 byte (`0` / `1` = up / down) |
| Engine | `0321` | Shifter sensor voltage | 2 bytes, factor `0.004883 V` |
| Engine | `0253` / `0254` | Quickshifter learning step feedback | 1 byte (`00` = retry, `01` = done, `03` = aborted) |
| Engine | `0240` | Quickshifter learning result | 1 byte (`01` = success) |
| Engine | `0256` | Quickshifter clear confirmation | 1 byte (`01` = cleared) |
| Engine | `0230` | Gear learning result | 1 byte (`01` = success) |
| Engine | `0231` | Gear deviation angle | factor `0.05°` |
| Engine | `0232` | Gear clear confirmation | 1 byte (`01` = cleared) |
| Dash | `F205` | Service reset count (*Maintenance times*) | Read-only, 1 byte (increments after `F200`) |
| Dash | `F206` | Distance to next service | Read/write, 2 bytes big-endian (`km`) |
| Dash | `F200` | Default service reset (5,000 km) | Write-only (`2E F2 00 01`) |
| Dash | `0802` | TPMS sensor IDs (front + rear) | 8 bytes (4B front + 4B rear, multi-frame) |
| Dash | `0600` | TPMS status | 1 byte |

### TPMS Routines & Security Access (`SID 27` Level 1)

- **TPMS Learn Routines (Dashboard `714`/`794`, untested):** Front `31 01 53 90 00`, Rear `31 01 53 91 00`. Poll status with `31 03 53 90` / `31 03 53 91` (`00` = in progress, `01` = failed, `02` = done).
- **Known `GenerateKeyEx` Level-1 constants:** `DASH = 34662E8D`, `TPMS = 593E8824`, `MCU = 5A1C3368`, `TBOX = 2E4863B9`, `ENGINE = D3522331` (confirmed on real hardware: seed `2B7CA842` → key `708ECB8B` → `67 02`).
- **Unsolved:** ABS CAN security access (`ABS.dll` in the source dump is for K-line only).

---

## Quickshifter Self-Learning Sequence

> **Status:** Engine ECU security access (`D3 52 23 31`) is **confirmed on real hardware**. The calibration routines themselves are unlocked in the **Tools** tab with confirmation dialogs, and remain **untested on a real bike** — proceed carefully.

During **Quickshifter Self-Learning** on Engine ECU (`7E0`/`7E8`), **`0253`** and **`0254`** serve as step-by-step ECU feedback DIDs polled between gear shifts to confirm each shift was accepted before moving to the next gear:

1. **Preconditions checked via `22 <DID>`:**
   - Battery voltage > 12.0 V (`010A`, factor `0.1`)
   - Gear = Neutral (`0132 = 00`)
   - Clutch lever pulled in (`0190`)
   - Sidestand up (`0237`)
   - Engine idling at 1,200 – 1,800 rpm (`0104`, factor `0.5`)
   - Motorcycle stable on a rear-wheel paddock stand
2. **Start session & routine:**
   - Enter Extended Session (`10 03`) and unlock Engine ECU security (`27 01` / `27 02`, blocked on `MSE8.0_ECU.dll`).
   - Send `31 01 FF 04` to start quickshifter self-learning.
3. **Shift sequence & `0253` / `0254` feedback loop:**
   - Shift cleanly in exact order, pausing ~2 seconds in each gear:
     `N → 1 → 2 → 3 → 4 → 5 → 6 → 5 → 4 → 3 → 2 → 1 → N`
   - Between shifts, the diagnostic tool polls **`22 02 53`** / **`22 02 54`** as the ECU handshake:
     - **`01`** = Step accepted / done → advance to the next gear.
     - **`00`** = Still in progress → keep waiting and re-poll (up to 6–20 retries).
     - **`03`** = Aborted → stop the routine and check preconditions or fault codes.
4. **Final verification:**
   - Once back in Neutral, read **`22 02 40`**. A value of **`01`** confirms the full learning procedure completed successfully.

Related Engine ECU routines (also disabled):
- **Gear Position Self-Learning:** `31 01 FF 02` (clutch precondition `0238`), verify completion with `22 02 30` (`01` = success) and read learned deviation angle via `22 02 31` (factor `0.05°`).
- **Clear Learned Values:** Quickshifter `31 01 FF 05` (verify `22 02 56` = `01`); Gear `31 01 FF 03` (verify `22 02 32` = `01`).

---

## Getting the APK / Building from Source

- **Pre-built APK:** Check the repository's **Releases** tab (`latest` pre-release tag) or the **Actions** tab artifact (`1000MTX-Toolbox-v0.2`), built automatically by `.github/workflows/build-apk.yml`.
- **Automatic GitHub URL:** APKs built via GitHub Actions automatically embed the exact repository URL on the **About** screen.
- **Build locally:**
  ```bash
  ./gradlew :app:assembleDebug
  ```
  The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## License

This project is released under the **PolyForm Noncommercial License 1.0.0** (`SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0`).

- **Allowed:** Anyone may view, download, build, modify, share, and use this app for **non-commercial** purposes (personal use, hobbyists, education, community research, and non-profit sharing).
- **Not allowed:** You may **not** use, resell, bundle, or redistribute this software or derivative works for **commercial purposes** (including paid apps, commercial diagnostic tools, paid services, or monetization).

> **Note on terminology:** Strict OSI-approved "open source" licenses legally cannot prohibit commercial use. **PolyForm Noncommercial 1.0.0** is a widely adopted *source-available* license created specifically for software (unlike Creative Commons NC licenses, which are intended for documentation and media rather than code).

See the [LICENSE](LICENSE) file and the official text at [https://polyformproject.org/licenses/noncommercial/1.0.0/](https://polyformproject.org/licenses/noncommercial/1.0.0/).
