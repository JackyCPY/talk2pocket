# Talk2Pocket
> Talk to your assistant. Let your phone respond.

**A consent-first, self-hosted bridge for a personal AI agent on Windows and your own Android phone.**

Speak or type to an agent that already has authorised access to your Windows PC. Talk2Pocket can send a narrowly scoped request over your private Tailscale network to your Android companion, without keeping a USB cable connected or exposing a public control port.

**Status:** v0.8.0-beta experimental preview. Private Samsung Fold / Android 17 testing confirmed installation of the companion, retained pairing delivery of a verified APK offer and the matching Android installation success callback after the owner confirmed a Panda 1.2.23 reinstall, with USB disconnected. The separately signed public APK real-device acceptance remains pending. See [release notes](RELEASE-NOTES.md).

[繁體中文介紹](README.zh-HK.md) · [Agent skill](SKILL.md) · [Install & pair (English)](references/setup-en.md) · [安裝及配對（中文）](references/setup.md) · [Security](SECURITY.md)

## Who built Talk2Pocket?

Talk2Pocket was conceived through a collaboration between the maintainer and **Dot, an AI assistant by OpenAI**. Dot designed and implemented the bridge and companion software in response to the maintainer's hands-free phone-control requirements; the maintainer directs the project, approves changes and participates in real-device testing. This is an independent, AI-assisted open-source project, **not an official OpenAI product or security certification**.

## Permissions: what you can choose to allow

Install only the official release APK after checking the published SHA-256 and signature. For functionality you choose, the companion legitimately needs:

| Permission | Purpose | Your control |
|---|---|---|
| Internet | Private authenticated Tailscale bridge and verified GitHub APK downloads. | Stop standby or disconnect private networking. |
| Notifications and foreground service | Visible, user-started standby and stop control; visible APK offers. | Disable or stop in Android settings. |
| Display over other apps | A visible indicator and Android background activity-launch compatibility. | Optional to grant when setting up this mode; revoke in Special app access. |
| Modify audio settings | Media volume controls. | Used only for the explicitly requested operation. |
| Install unknown apps (v0.8, optional) | Prepare verified APK offers. | You may allow this specific source if you want this feature; do **not** enable it if you do not. Android still requires your own Install confirmation each time. Revoke under Settings → Apps → Special app access → Install unknown apps → Talk2Pocket. |

No root, Accessibility, background microphone, contacts, screen reading, automated payments, silent installation or blanket permissions. Never grant permission merely because an AI helped make the app. Source code, build instructions, tests and checksums are available for your own review. The beta has not undergone independent professional security auditing.

## What it does

| Request | Phone action |
|---|---|
| “Take me to the museum.” | Opens a Google Maps route preview to the verified destination. |
| “Open the calculator.” | Opens one of the explicitly allowed Android applications. |
| “Open the dialler for this number.” | Opens the dialler; never places a call itself. |
| Open Wi-Fi, Bluetooth, sound or display settings | Opens the fixed page, does not modify permissions. |
| Set media volume to 40% | Sets media volume to closest available device step. |
| Pause, play, next, previous | Sends a media key to the active session; playback outcome is not guaranteed. |
| Prepare an official GitHub APK | Sends a five-minute, user-confirmed offer; Android always requires the owner to confirm installation. |
| Open Parked | Launches the independently installed [Parked](https://f-droid.org/packages/com.bartixxx.parked/) app; no parking data is read by Talk2Pocket. |

Apps: Maps, ChatGPT, calculator, clock, camera or Parked, subject to the phone's available packages. No screen reading, arbitrary taps, arbitrary commands, calls, messages, background microphone, banking, or payment operations.

## How it works

```mermaid
flowchart LR
  U[User voice or text] --> A[Authorised AI agent]
  A --> W[Windows: one-command broker]
  W <-->|TLS + authentication over private Tailscale| P[Android companion]
  P --> M[Allowed Android app / route preview]
  P --> N[Visible notification and Stop]
```

The phone owner explicitly enables standby. Each requested operation opens an authenticated one-command bridge on the PC for up to 45 seconds, with short-lived commands. The Android app pauses while locked or screen-off; stale requests are rejected. The PC must be awake, connected to the internet and accessible to the agent. The phone can stop the connection through its ongoing notification or companion app. Ordinary recent-app clearance can be retained only after explicit opt-in; Android may still stop the service, and force-stop/reboot require explicit reactivation.

## Quick start
1. Install Tailscale on your own Windows PC and Android phone; sign in to your own private tailnet.
2. Download the companion APK from this project's [Releases](../../releases), or build it from source. In this preview the signed APK is under `assets/apk/`. Review and verify its hash and signing certificate.
3. Install Python and dependencies on Windows. Copy the broker source to a private runtime directory. Run `python paired_bridge.py gui` there and pair once, locally on your phone. Never paste pairing secrets into an AI chat.
4. Enable visible standby on the phone. On the authorised Windows PC, run for an explicit user request:
```powershell
python paired_bridge.py send-standby navigate "British Museum, London"
python paired_bridge.py send-standby open calculator
python paired_bridge.py send-standby settings wifi
python paired_bridge.py send-standby volume 40
python paired_bridge.py send-standby media pause
python paired_bridge.py send-standby open parked
```
5. Confirm the requested screen appears. A dispatch acknowledgement is not a visual confirmation. Stop standby using the notification whenever desired.

For an agent, provide the entire `SKILL.md` and reference folder, not your runtime state. A generic ChatGPT voice conversation cannot automatically invoke the bridge; use the specific agent with authorised Windows access. There is no supported automatic hook for a specific Dot voice call. This is an independent project, not affiliated with or endorsed by OpenAI, Google, Samsung, Android, or Tailscale.

## Optional APK installation offers (v0.8 beta)

Only install apps that the device owner explicitly requests, from a verified publisher's public, stable GitHub release with a published asset SHA-256 (single APK, up to 100 MiB). On the Windows host, with Android SDK Build Tools 36.1.0 and Java installed:

```powershell
python prepare_apk_offer.py OWNER/REPO TAG RELEASE-ASSET.apk --send
```

The phone must be explicitly in paired standby, unlocked and online. Tap the install-offer notification within five minutes. Review the source, package and certificate; the companion downloads and verifies the APK locally. The first time, Android requires you to personally allow this source to install apps; return and confirm the native **Install** prompt. You can cancel, stop standby, or revoke that source permission at any time. If Android refuses an APK, do not bypass its protections. The PC listener closes after dispatch. `install-status` accepts the exact verified descriptor and returns an accepted receipt only after a matching successful system callback; a refused receipt means unconfirmed, not proof of failure. The current preview has not completed the independent physical acceptance test. It does not install arbitrary URLs, local files, Play Store apps, system apps or its own upgrades.

## Reproducibility and trust
Source is in `assets/phone-companion/`. Python tests cover authentication, expiry, replay rejection, allowed commands, revocation, private-network selection and short broker lifecycle. Pure Java tests cover trip and standby safety gates. Build and acceptance instructions are in the references. Please report device/OS and reproducible steps without logs containing secrets or personal destinations.

## License
MIT. See [LICENSE](LICENSE). Third-party services and packages remain subject to their respective terms.

## Support this project
The goal is to keep the core free and open source. If this helps you, star the repository, report bugs, improve documentation, or contribute code. Voluntary GitHub sponsorship is planned, pending maintainer enrolment; paid setup assistance is an optional future offering. No subscription is required by the bridge, although third-party services have their own terms and availability. No funds are collected by this preview.

**Before a stable release:** verify fresh installation and pairing, unplugged and cellular operation, lock/unlock gating, explicit stop and revocation, and ordinary recent-app clearance. The MIT-licensed beta is available for community testing; a stable release must satisfy the acceptance checklist.
