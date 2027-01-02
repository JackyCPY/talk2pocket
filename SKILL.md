---
name: android-private-phone-bridge
description: Set up, reproduce, or troubleshoot a consent-based Android phone assistant controlled by a user's own connected Windows agent, using an authenticated Tailscale bridge, Google Maps route previews and a limited app allowlist. Includes the reusable v0.8 source, setup, pairing and validation.
---

# Android 私人手機橋接 Skill

## 目標
讓手機擁有人在自己的 Dot（或有權操作其 Windows 電腦的 Agent）直接以語音或文字下達指定指令。自建 Android 伴侶待命，電腦只在收到明確指令時啟動單次私人橋接；不需要反覆開 App 或 USB。非通用遠控、非任意操作系統。

## 先判斷
- 擁有人親自確認手機、電腦及私人網絡所有權；只在其明確授權下安裝、配對、執行、改設定。不可使用他人配對資料。
- 已有相同裝置的部署時先讀其進度，保留原 APK 簽署身分及配對，勿直接重裝分享版。
- 新部署讀 [安裝與配對](references/setup.md)，以 `assets/phone-companion/` 的 v0.8 可重建原始碼為準。每位使用者自行下載官方 ChatGPT（如用 Dot）、Tailscale、Android SDK；伴侶是自建 APK，不是商店第三方 App。
- 要開啟手機功能讀 [日常使用與驗收](references/operations.md)。要擴充、研究雲端或處理異常讀 [限制及排錯](references/troubleshooting.md)。

## 不可改變的安全條件
- 只接受明確使用者當次指令（導航已核實目的地、固定 allowlist App、開撥號器）；禁止任意 shell/Intent、通話、發訊息、錄音長開、鎖屏繞過、銀行/付款、無障礙自動點擊或隱藏監控。
- 私人 Tailscale 連接；橋接只 bind 已驗證 PC Tailscale IPv4，僅配對 Android peer 可取命令。不能公開端口、Funnel、WAN listener 或轉移帳戶信任。SSL pin、每次 HMAC challenge、短效 session 和單次 30 秒命令不可拿走。
- 新機配對憑證只由該 Windows 使用者 DPAPI 及 Android Keystore 保管；配對碼請本人在本機輸入，不貼入聊天，不記到日誌。自己的新簽署 key；分享只包含原始碼，無任何已有認證。
- Android 長期待命要本人明確選擇，可經通知或 App 停止；鎖屏或熄屏暫停。尊重 Force Stop、系統 Stop、重啟及授權撤銷。不能改成秘密常駐。Recents 普通清除能否保留需實機確認。
- `dispatch_accepted` 只代表 Android 接受發起，不代表畫面/導航已確認。未確定結果勿重送。優先路線預覽，不能聲稱自動開啟 turn-by-turn。
- 這一版為 Windows 主機在線的方案；不是官方 Dot 手機控制接口，不等於任意 GPT 語音助手具備控制能力。不得聲稱關機仍可控制。

## 交付
提供已驗證和未驗證清單、使用者如何開始/停止/撤銷、無 USB 的實測和限時 broker 已關閉的證據。遇到裝置或版本不同需重新驗證，不能宣稱通用即裝即用。

## v0.7 新增功能
- `open parked`：開啟另行安裝的 [Parked](https://f-droid.org/packages/com.bartixxx.parked/)，可由用戶自行設定汽車藍牙斷線後記錄泊車位置；並非 Google Maps 原生自動泊車標記，Talk2Pocket 不讀取泊車位置。
- `settings wifi/bluetooth/sound/display`：打開指定系統設定頁，不代為更改權限。
- `volume 0–100`：調校媒體音量；`media play/pause/next/previous`：向現行媒體工作階段傳送控制指令，未保證播放效果。
- 原版 Samsung 實機已驗證設定頁、Parked 啟動、音量調校及還原；媒體播放及實際落車斷線仍待實測。公開重品牌 APK 已完成編譯、簽章及單元測試，尚未獨立實機驗收。

The Android and Python allowlists accept only the exact commands shown above; no arbitrary settings, raw packages, or screen controls.

## v0.8 APK 安裝請求（Optional beta）
只在本人當次明確要求安裝時查證官方 GitHub 正式 release 與發布者，使用 `prepare_apk_offer.py OWNER/REPO TAG RELEASE-ASSET.apk --send`。100 MiB 內、官方 SHA-256、單一有效簽章；不傳任意 URL、本機檔案或任意 shell。本人必須在手機撳通知下載，首次本人授權來源，Android 每次原生確認。切勿代按 Install／自動賦權、關閉 Play Protect 或繞過鎖屏。`dispatch_accepted` 是通知送達，`install-status` 只在匹配成功 callback 後確認；沒有結果不要重送。私人實機已驗證通知送達及本人確認 Panda 同版本重裝後的 Android 成功回報；公開重牌 APK 尚未獨立實機驗收。
