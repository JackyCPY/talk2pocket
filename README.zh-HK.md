# Talk2Pocket｜講一句，手機幫你做

私人 Android 手機與自己已授權的 Windows AI 助手之間的安全橋接。開 Google Maps 路線、計數機等白名單 App、開撥號畫面，毋須每次插 USB。

- 只接收本人明確指令；不支援任意 shell、通話、訊息、銀行、付款或讀屏。
- 私人 Tailscale，TLS pin、HMAC、一次性短效命令。電腦只在指令時啟動橋接，最長 45 秒。
- 待命可經通知停止、鎖屏/熄屏暫停，Android 重啟、Force Stop 或回收後需本人重新開啟。
- Windows 電腦必須開住、在線、已連接 Agent。普通 ChatGPT 語音不等於指定 Dot。
- 這是 MIT 授權 v0.7.0-beta 公開測試版，重命名版本尚未完成實機驗收，不能承諾所有機型可用。

[Agent skill](SKILL.md) · [安裝配對](references/setup.md) · [日常操作與測試](references/operations.md) · [疑難排解](references/troubleshooting.md)

核心計劃免費開源，歡迎 Star、報告問題或日後自願贊助。贊助目前待登記，未收費。

[MIT 授權](LICENSE) · [下載測試版 APK](../../releases)

## v0.7 新增功能
- `open parked`：開啟另行安裝的 [Parked](https://f-droid.org/packages/com.bartixxx.parked/)，可由用戶自行設定汽車藍牙斷線後記錄泊車位置；並非 Google Maps 原生自動泊車標記，Talk2Pocket 不讀取泊車位置。
- `settings wifi/bluetooth/sound/display`：打開指定系統設定頁，不代為更改權限。
- `volume 0–100`：調校媒體音量；`media play/pause/next/previous`：向現行媒體工作階段傳送控制指令，未保證播放效果。
- 原版 Samsung 實機已驗證設定頁、Parked 啟動、音量調校及還原；媒體播放及實際落車斷線仍待實測。公開重品牌 APK 已完成編譯、簽章及單元測試，尚未獨立實機驗收。
