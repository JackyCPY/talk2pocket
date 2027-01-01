# Security and privacy

Talk2Pocket is a narrow personal-device companion, not an unrestricted remote-access server. Only use it with devices you own or are explicitly authorised to administer.

- Default to private Tailscale transport with exact peer address verification, TLS certificate pinning, challenge/HMAC, short-lived sessions, and a per-command ID and expiry.
- Both endpoints enforce the allowlist. The companion can show a Maps route preview, selected app, or dialler only. It must not trigger calls, arbitrary apps, scripts, screen capture, or payments.
- Android service is visible, opt-in and stoppable. No automatic reboot activation or hidden restart, no lock-screen bypass.
- Do not expose a listener to public networks. No public tunnels, proxy forwards, or shared pairing.
- Never commit signing keys, passwords, PAIR1 codes, DPAPI files, logs, screenshots containing personal data, certificates with private keys or user databases.
- Report suspected vulnerabilities privately using GitHub's private vulnerability reporting if the maintainer enables it; otherwise open a non-sensitive issue asking for a private channel, without exploit details or credentials.
- This preview has not had an independent professional security audit. A visible notification and unit tests do not constitute a security guarantee.

Use the explicit Stop action and revoke both endpoint pairings if you suspect unintended access. If Android or the user stops the companion, do not restore it silently.
