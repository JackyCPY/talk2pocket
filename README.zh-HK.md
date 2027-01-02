# Talk2Pocket｜講一句，手機幫你做

私人 Android 手機與自己已授權的 Windows AI 助手之間的安全橋接。開 Google Maps 路線、計數機等白名單 App、開撥號畫面，毋須每次插 USB。

- 只接收本人明確指令；不支援任意 shell、通話、訊息、銀行、付款或讀屏。
- 私人 Tailscale，TLS pin、HMAC、一次性短效命令。電腦只在指令時啟動橋接，最長 45 秒。
- 待命可經通知停止、鎖屏/熄屏暫停，Android 重啟、Force Stop 或回收後需本人重新開啟。
- Windows 電腦必須開住、在線、已連接 Agent。普通 ChatGPT 語音不等於指定 Dot。
- 這是 MIT 授權 v0.8.0-beta 公開測試版，重命名版本尚未完成實機驗收，不能承諾所有機型可用。

[Agent skill](SKILL.md) · [安裝配對](references/setup.md) · [日常操作與測試](references/operations.md) · [疑難排解](references/troubleshooting.md)

核心計劃免費開源，歡迎 Star、報告問題或日後自願贊助。贊助目前待登記，未收費。

[MIT 授權](LICENSE) · [下載測試版 APK](../../releases)

## 由誰開發？

Talk2Pocket 由項目維護者提出免提手機控制的實際需求，由 **Dot（OpenAI 的 AI 助手）設計及開發** 橋接與 Android App；維護者負責方向、批准改動及參與實機測試。這是獨立的 AI 協作開源項目，**不是 OpenAI 官方產品或安全認證**。

## 可選授權及安全說明

請先核對 GitHub 正式發布的 APK、SHA-256 和簽署。只有使用你所選功能時，才需要相關權限：網絡（私人橋接及核對下載）、通知與前景服務（可見待命及停止控制）、顯示於其他 App 上層（背景開啟指定功能）、媒體音量控制。v0.8 的「安裝未知應用程式」可由你親自允許 Talk2Pocket 這個來源；如果不需要安裝功能，就不必授權。**每次仍由 Android 要求本人確認 Install**，可以在設定 → 應用程式 → 特殊應用程式存取權 → 安裝未知應用程式 → Talk2Pocket 撤銷。

不需要 root、無障礙服務、長駐收音、讀取通訊錄或畫面、付款或靜默安裝。AI 開發並不代表安全保證，請按原始碼、簽章、校驗值及自己需求判斷。測試版未經獨立專業安全審計。

## v0.7 新增功能
- `open parked`：開啟另行安裝的 [Parked](https://f-droid.org/packages/com.bartixxx.parked/)，可由用戶自行設定汽車藍牙斷線後記錄泊車位置；並非 Google Maps 原生自動泊車標記，Talk2Pocket 不讀取泊車位置。
- `settings wifi/bluetooth/sound/display`：打開指定系統設定頁，不代為更改權限。
- `volume 0–100`：調校媒體音量；`media play/pause/next/previous`：向現行媒體工作階段傳送控制指令，未保證播放效果。
- 原版 Samsung 實機已驗證設定頁、Parked 啟動、音量調校及還原；媒體播放及實際落車斷線仍待實測。公開重品牌 APK 已完成編譯、簽章及單元測試，尚未獨立實機驗收。

## v0.8 新增：APK 安裝請求（測試版）
- 支援使用者指定的 GitHub 官方正式發布 APK（100 MiB 內，須有官方 SHA-256、單一有效簽章）；不接受任意網站、檔案或系統 App。
- 電腦核對發布資料及 APK，手機收到通知後本人撳開，再自行核對檔案。首次由本人開啟此來源安裝 App 權限；每次仍須 Android 原生 Install 確認。無 root、wireless ADB、靜默安裝或自動授權。
- 五分鐘有效，鎖屏、熄屏或停止待命即取消。`dispatch_accepted` 只表示請求送達；`install-status` 只在匹配成功回報時接受。27 Python、62 Java 檢查已通過；私人實機已確認通知送達及本人確認後的 Panda 同版本重裝成功回報；公開版尚待獨立實機驗收。
- 使用方法：`python prepare_apk_offer.py OWNER/REPO TAG RELEASE-ASSET.apk --send`。詳見 [安裝請求及驗收](references/operations.md) 與 [更新日誌](RELEASE-NOTES.md)。
