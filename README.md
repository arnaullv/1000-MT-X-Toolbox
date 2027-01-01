# 1000 MT-X Toolbox

A simple, clean Android diagnostic app for the **CFMoto 1000 MT-X (CF900-2H / CF9002)** motorcycle, designed to work over Bluetooth Classic (SPP/RFCOMM) with an **OBDLink LX** (STN chipset, recommended) or compatible **ELM327** adapter.

Protocol definitions, module addresses, DIDs, and security-access constants are based on community research from [arnaullv/Cfmoto-MTX-1000-OBD](https://github.com/arnaullv/Cfmoto-MTX-1000-OBD).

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
- **Languages**
  - English, Spanish, Catalan, French, Italian, German, and Russian (follows your Android device language or Android 13+ per-app language setting).

---

## ❌ What This App Does NOT Do

- **No Quickshifter or Gear Learning execution:** Three documented quickshifter/gear learning procedures are shown for reference only, but remain **disabled** because they are untested and Engine ECU security access (`MSE8.0_ECU.dll`) is not solved.
- **No ABS Security Unlock:** ABS UDS DTC read/clear is supported, but CAN ABS security-access routines are not implemented.
- **No Oil Pressure readout:** The CF9002 Engine ECU data dump does not define an oil-pressure DID (tile shows unset by default).
- **No guaranteed TPMS support on cheap ELM327 clones:** Multi-frame `22 08 02` TPMS replies typically require an STN-based adapter such as **OBDLink LX**.
- **No ECU flashing, tuning, or remapping:** This app does not modify firmware, fuel/ignition maps, immobilizer keys, or odometer values.
- **No Bluetooth Low Energy (BLE) adapters yet:** Only Bluetooth Classic (SPP/RFCOMM) adapters are currently supported.
- **No iOS version:** Android only (Android 7.0 / API 24 and newer).
- **No official CFMoto support:** Do not contact CFMoto dealers or support regarding this app.

---

## How Quickshifter Self-Learning Works (DID `0253` & `0254`)

> **Status:** Documented for reference only and **currently disabled** in the app because Engine ECU security access (`MSE8.0_ECU.dll`) is not solved yet and the procedure is untested on hardware.

During **Quickshifter Self-Learning** (`Engine 7E0/7E8`), **DID `0253` and `0254` are NOT the clutch switch** (the clutch switch is **`0190`** / **`0238`**). They are the **step-by-step feedback DIDs** polled between gear shifts so the diagnostic app knows whether the ECU accepted the current shift and it is time to move to the next gear:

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
   - Between shifts, the app polls **`22 02 53`** / **`22 02 54`** as the ECU handshake:
     - **`01`** = Step accepted / done → advance to the next gear.
     - **`00`** = Still in progress → keep waiting and re-poll (up to 6–20 retries).
     - **`03`** = Aborted → stop the routine and check preconditions or fault codes.
4. **Final verification:**
   - Once back in Neutral, read **`22 02 40`**. A value of **`01`** confirms the full learning procedure completed successfully.

*(Related documented Engine ECU routines, also disabled: **Gear Position Self-Learning** via `31 01 FF 02` verified with `0230`/`0231`, and **Clear Learned Values** via `31 01 FF 05` / `FF 03` verified with `0256`/`0232`.)*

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
