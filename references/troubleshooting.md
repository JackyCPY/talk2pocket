# 限制、失敗教訓與排錯

- **手機長期待命突然停止**：先查看 ongoing notification 或 App。普通 Recents 清除對 v0.5 會停止；v0.6 `stopWithTask=false` + `onTaskRemoved` 只有本人同意繼續才保留。深度清理、系統回收、Force Stop、重啟、權限撤銷須本人重啟，無 boot receiver、START_NOT_STICKY，不能保證 24/7。屏幕旋轉並非已確認故障原因。
- **誤按停止**：早期浮窗容易誤按，v0.5/6 用通知/應用內停止；免提服務不得隱藏。鎖屏熄屏暫停輪詢、清 session，解鎖後拒絕舊命令。 
- **耗電**：實際百分比未量度。待命不長開咪、無 wakelock、熄屏不網絡輪詢；解鎖待命退避（最多約 8 秒）。用手機 Battery 設定對照使用量，不承諾零耗電。
- **配對失敗**：檢查相同私人 tailnet，唯一 online Android，PC/self IP 是否配對一致；IP 變動要本人重新配對。絕不關 SSL pin 或放寬成任意 IP。停止舊 session 後，在 GUI 解除配對及手機 App 本人確認解除。 
- **指令不送達**：手機是否鎖屏、service/通知是否仍在，PC 是否休眠、Tailscale connected、8768 是否被占用。檢查 listener 必須只為已知 PC Tailscale IP；超時不盲重試，絕不公開端口。Windows Agent 如果不在線，先恢復正式支援的連接。
- **側鍵及通用 ChatGPT**：Samsung 長按 Digital Assistant provider 只是通用助手；沒有驗證特定 Dot 語音捷徑。GitHub 類似「talk to dot」方案需要無障礙、亦未能自動開始語音，不作本方案依賴。官方 Dot 捷徑開話題仍須本人點通話。保留 Gemini 原長按時，直接開 Dot 捷徑才發橋接指令。
- **屋企 PC 熄機**：橋本身唔運作。雲端 agent 只 outbound 或短命 VM 不能用作保證常開接入。未部署的可能方案是有正式受認證的獨立 pull queue，手機/私人節點主動取短效白名單命令；需另行確認功能、授權、費用、密鑰隔離、撤銷和安全驗收。本包不含雲端部署、不建立帳號、VM 或公開 endpoint；不宣稱免費永久服務。
- **更新**：保留本人原簽名 key，升高 versionCode 後同 package 更新，勿直接卸載清配對；新分享版 package ID 特意獨立，不能用來直接更新原版私人安裝。未測版本先離線測試、再由本人批准實機。
- **電腦遙控**：Agent 透過產品已授權的 Windows 連接操作電腦，不經手機伴侶反向執行任意指令。電腦開機、上網、Agent 連接正常才可以。

官方技術參考：
- https://developer.android.com/guide/topics/manifest/service-element
- https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping
- https://developer.android.com/guide/components/activities/secure-bal
- https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- https://tailscale.com/kb/
