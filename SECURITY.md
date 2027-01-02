# Security and privacy

Talk2Pocket is a narrow personal-device companion, not an unrestricted remote-access server. Only use it with devices you own or are explicitly authorised to administer.

- Default to private Tailscale transport with exact peer address verification, TLS certificate pinning, challenge/HMAC, short-lived sessions, and a per-command ID and expiry.
- Both endpoints enforce the allowlist. The companion supports Maps route previews, selected apps, fixed settings/media actions and optional consent-required APK offers. It must not trigger calls, arbitrary apps, scripts, screen capture, or payments.
- Android service is visible, opt-in and stoppable. No automatic reboot activation or hidden restart, no lock-screen bypass.
- Do not expose a listener to public networks. No public tunnels, proxy forwards, or shared pairing.
- Never commit signing keys, passwords, PAIR1 codes, DPAPI files, logs, screenshots containing personal data, certificates with private keys or user databases.
- Report suspected vulnerabilities privately using GitHub's private vulnerability reporting if the maintainer enables it; otherwise open a non-sensitive issue asking for a private channel, without exploit details or credentials.
- This preview has not had an independent professional security audit. A visible notification and unit tests do not constitute a security guarantee.

Use the explicit Stop action and revoke both endpoint pairings if you suspect unintended access. If Android or the user stops the companion, do not restore it silently.

## Optional APK offers (v0.8)
The feature must remain explicitly opt-in per installation. An authenticated command can only create a short-lived notification with bounded metadata from an official GitHub stable release. It cannot download until a human taps the handset notification, and cannot install until Android receives native user approval. Both endpoints validate metadata; the phone independently checks size, SHA-256, package/version and the single expected signer. Only HTTPS GitHub release asset hosts are accepted. No public listener, arbitrary URL, arbitrary shell, device owner, silent install, Accessibility approvals, system app updates or permission grants to the installed app. Disable install-from-this-source permission when not needed. Stop, screen off, lock and timeout cancel pending offers; a successful system callback is distinct from dispatch and is held in process memory, not a device inventory. No independent professional security audit or complete rebranded device acceptance exists.
