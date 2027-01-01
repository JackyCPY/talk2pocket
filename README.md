# Talk2Pocket
> Talk to your assistant. Let your phone respond.

**A consent-first, self-hosted bridge for a personal AI agent on Windows and your own Android phone.**

Speak or type to an agent that already has authorised access to your Windows PC. Talk2Pocket can send a narrowly scoped request over your private Tailscale network to your Android companion, without keeping a USB cable connected or exposing a public control port.

**Status:** v0.7.0-beta public experimental preview, not a production-ready release. The private v0.7 build was tested on a Samsung Fold / Windows 11: calculator, all four settings pages, Parked launch, and media volume change and restoration. Earlier builds passed USB-disconnected and recent-apps clearance tests. The public rebranded APK needs fresh real-device acceptance testing. Media playback and actual parking detection remain unverified. Compatibility with other devices and Android versions is not guaranteed.

[繁體中文介紹](README.zh-HK.md) · [Agent skill](SKILL.md) · [Install & pair (English)](references/setup-en.md) · [安裝及配對（中文）](references/setup.md) · [Security](SECURITY.md)

## What it does

| Request | Phone action |
|---|---|
| “Take me to the museum.” | Opens a Google Maps route preview to the verified destination. |
| “Open the calculator.” | Opens one of the explicitly allowed Android applications. |
| “Open the dialler for this number.” | Opens the dialler; never places a call itself. |
| Open Wi-Fi, Bluetooth, sound or display settings | Opens the fixed page, does not modify permissions. |
| Set media volume to 40% | Sets media volume to closest available device step. |
| Pause, play, next, previous | Sends a media key to the active session; playback outcome is not guaranteed. |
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

## Reproducibility and trust
Source is in `assets/phone-companion/`. Python tests cover authentication, expiry, replay rejection, allowed commands, revocation, private-network selection and short broker lifecycle. Pure Java tests cover trip and standby safety gates. Build and acceptance instructions are in the references. Please report device/OS and reproducible steps without logs containing secrets or personal destinations.

## License
MIT. See [LICENSE](LICENSE). Third-party services and packages remain subject to their respective terms.

## Support this project
The goal is to keep the core free and open source. If this helps you, star the repository, report bugs, improve documentation, or contribute code. Voluntary GitHub sponsorship is planned, pending maintainer enrolment; paid setup assistance is an optional future offering. No subscription is required by the bridge, although third-party services have their own terms and availability. No funds are collected by this preview.

**Before a stable release:** verify fresh installation and pairing, unplugged and cellular operation, lock/unlock gating, explicit stop and revocation, and ordinary recent-app clearance. The MIT-licensed beta is available for community testing; a stable release must satisfy the acceptance checklist.
