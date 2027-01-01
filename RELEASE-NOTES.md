# Talk2Pocket v0.7.0-beta

## New in this beta
- Fixed Wi-Fi, Bluetooth, sound and display setting pages; no permission changes.
- Media volume (0–100%) and media play/pause/next/previous commands.
- Launch optional independently installed [Parked](https://f-droid.org/packages/com.bartixxx.parked/); no location access by Talk2Pocket.

## Verification
24 Python tests and 51 pure Java assertions passed, APK compiled and v3 signature verified. The separately signed private v0.7 build on Samsung Fold successfully launched calculator, all four settings pages, and Parked; media volume was changed and restored. Real car disconnect, media playback outcome, and independent physical testing of the rebranded APK remain pending. This remains an experimental beta.

Existing lock-screen, consent, expiry, pairing and Stop protections remain. No raw shell, accessibility, arbitrary application control, personal data access or payments.

## Previous release
# Talk2Pocket v0.6.0-beta

Public experimental preview of a consent-first Windows-to-Android personal assistant bridge. The companion opens a Maps route preview, a limited selection of apps, or the dialler on an explicitly paired and opted-in device.

## Included
- Android companion APK, independently signed; source and build instructions in the repository
- Windows Python bridge, pair-once GUI, short single-command sessions
- English and Traditional Chinese setup, Agent skill, and security guide
- SHA-256 checksum for the APK

## Verification
24 Python tests and 43 pure Java assertions passed; Android build, alignment and APK v3 signature were verified. Earlier versions were tested on Samsung Fold with Windows 11, including unplugged operation and retention after clearing recent apps. This rebranded APK has not yet been fully tested on a physical device. Please follow the acceptance checklist, especially lock/unlock refusal, explicit Stop, pairing revocation, and operation over mobile data, before relying on it.

**Requirements:** own Windows PC online and reachable by the authorised agent, own Android phone, private Tailscale network, user-controlled notification and Stop. No public listener, arbitrary commands, automatic calling, messaging, payments, Accessibility, or lock-screen bypass.

This is an MIT-licensed beta, independent and not endorsed by OpenAI, Google, Samsung or Tailscale. No sponsorship is required. Do not share credentials or pairing data.
