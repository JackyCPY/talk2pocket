# Talk2Pocket v0.8.0-beta — consent-required APK offers

## Added
- Send a verified official GitHub release APK offer over the existing paired, short-lived Tailscale bridge. A handset notification tap is required before downloading; Android's native installation confirmation is always required. No wireless ADB, root, silent install, background permission grants, or arbitrary URLs.
- Both endpoints enforce a bounded descriptor: exact stable GitHub release asset, SHA-256, size (up to 100 MiB), package/version and single signing certificate. The phone independently downloads from approved GitHub asset hosts and validates the size, hash and APK identity. System and bridge self-update package names are rejected.
- The optional install-source permission is granted or revoked by the owner in Android settings. A single pending offer lasts at most five minutes, is cancelled upon screen off/lock/Stop, and requires an unlocked device. Temporary download is private and removed after staging. An accepted offer is not proof of installation; `install-status` confirms only a matching successful system callback for this process.
- Existing navigation, dialler, app allowlist, media controls, private pairing and explicit Stop remain unchanged.

## Verification and limitations
27 Python tests and 62 pure Java assertions passed for the private and rebranded source. The public preview compiles and is signed with the same public release certificate as v0.7 (not the private device key). On a Samsung Fold / Android 17, the private v0.8 upgrade installed, pairing remained intact and an authenticated APK offer for Panda Android 1.2.23 was accepted over Tailscale. The owner approved the installation on the handset, and the matching Android success callback was confirmed over a separate paired status query with USB disconnected. The independently signed rebranded APK’s physical acceptance test remains pending. Treat this as an experimental preview; do not rely on unattended installation. No Android protection should be disabled to make it work.

## 更新日誌（繁體中文）
- 新增 GitHub 官方正式發布 APK 安裝請求。手機要本人撳通知及 Android「Install」確認；首次需本人授權此來源，唔會自動授權、靜默安裝或繞過安全保護。
- 兩端核對 SHA-256、檔案大小（100 MiB 內）、套件版本及簽章。五分鐘有效，鎖屏、熄屏或 Stop 取消。保留導航、撥號畫面及所有舊有固定功能。
- 27 項 Python 與 62 項 Java 檢查通過；私人實機已驗證 v0.8 安裝、保留配對及經私網送達安裝請求。本人在手機確認 Panda 1.2.23 同版本重裝，USB 已拔除，另一次私網指令已核實 Android 安裝成功回報。公開重品牌版實機驗收仍未確認。測試版，非通用任意 APK 遠端安裝。

## AI-assisted development and permission guidance
Designed and implemented by **Dot, an AI assistant by OpenAI**, working from the maintainer's requirements and real-device testing. Independent MIT-licensed project, not an official OpenAI app or security certification. Optional Android installation-source permission may be allowed only if you choose to use the verified APK offer feature. You can revoke it in Android Special app access at any time; every installation still requires your native confirmation. Inspect the source, release SHA-256 and signature before granting permissions.

**開發及授權說明：** 由 Dot（OpenAI 的 AI 助手）按維護者需求設計及開發，獨立 MIT 開源項目，並非 OpenAI 官方產品或安全認證。需要 APK 安裝功能時，使用者可以親自允許 Talk2Pocket 安裝來源；不需要時毋須批准。每次仍須原生 Install 確認，亦可隨時撤銷。請核對公開原始碼、SHA-256 及 APK 簽署。

## Previous releases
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
