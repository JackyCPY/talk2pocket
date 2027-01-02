# 日常使用與驗收

## 指令
確認擁有人已選擇待命，PC在線，同私人 tailnet；從 Agent 已獲擁有人授權的 Windows 環境進入部署資料夾。只有真正明確指令，例如：
```powershell
python paired_bridge.py send-standby navigate "British Museum, London"
python paired_bridge.py send-standby open calculator
python paired_bridge.py send-standby open maps
python paired_bridge.py send-standby dial 02012345678
```
撥號例子只開撥號畫面，測試應由本人提供合法測試號碼；不要打出去。固定 app: maps, chatgpt, calculator, clock, camera, parked（Samsung/部分通用 Android package）。不開銀行或其他任意 Apps。導航為 Google Maps 路線預覽，目的地先核實。
PC 單次 broker 最長 45 秒，command TTL 30 秒，結果或超時即關閉。不要常駐公開服務、不重送不確定命令。正常結束 `trip-control.dpapi` 不存在。命令若 timeout，先查服務狀態或本人確認；未執行則請本人重新開啟待命。

## 驗收清單
- [ ] Python `python -m unittest discover -v`：27 tests。
- [ ] Java 閘門測試（不接手機）：以 JDK javac 編譯 src 下的 TripGate.java、StandbyGate.java、InstallRequest.java 與 tests/*.java 到臨時 classes；java 執行 com.phonebridge.phonecompanion.TripGateTest、StandbyGateTest、InstallRequestTest；應為 29、22、11 assertions。
- [ ] APK build、zipalign、個人簽署 verify，manifest permission 與非 exported service 檢查。
- [ ] 實機首次配對，未授權或錯配對應拒絕；拔線後按一次本人確認，桌面 Agent 經 tailnet 發導航、計數機。
- [ ] 確認實體畫面（USB仍接時可用 `adb shell dumpsys activity activities` 的 topResumedActivity；拔線後請本人確認）；`dispatch_accepted` 不代表畫面已驗證。
- [ ] 全屏 Dot 語音/文字連續兩個指令；每個 broker 完成後 listener 關閉，無 control file。
- [ ] 本人清除普通 Recents（僅已同意繼續模式）；服務通知仍在，發新命令；不包括 Samsung Device Care 深度清理。
- [ ] 鎖屏／熄屏拒絕，解鎖只允許新命令；按通知 Stop 拒絕下一條；Force Stop/重啟後不可未經同意偷偷恢復。兩端撤銷配對後舊信任不可用。逐項實測。
- [ ] 如需要在戶外經數據使用，保持 PC 在線，手機切 Wi-Fi 至流動數據；停車/安全環境實測，不在駕駛中操作。

## 原 v0.6 既有實測
原版 Samsung Fold / Android 17、Windows 11；v0.2 實際拔線及路線確認，v0.3 一次配對多行程，v0.5 全屏指令及 broker 自動關閉，v0.6 實測普通 Recents 全清後計數機仍能開；v0.6 完整拔線、鎖屏與本人 Stop 最終實測尚未完成。新分享版改了品牌／package ID，須重新裝置驗收，不可把原版實測當作新機已通過。

## 分享版打包驗證（2027-01-01）
獨立乾淨資料夾驗證 24 Python tests、21 TripGate、22 StandbyGate assertions 全通過；Android SDK 36 編譯及 zipalign 成功，新獨立簽名 APK v3 驗證通過。未安裝分享版到任何手機；新擁有人必須重新配對及實機驗收。

## v0.7 新增功能
- `open parked`：開啟另行安裝的 [Parked](https://f-droid.org/packages/com.bartixxx.parked/)，可由用戶自行設定汽車藍牙斷線後記錄泊車位置；並非 Google Maps 原生自動泊車標記，Talk2Pocket 不讀取泊車位置。
- `settings wifi/bluetooth/sound/display`：打開指定系統設定頁，不代為更改權限。
- `volume 0–100`：調校媒體音量；`media play/pause/next/previous`：向現行媒體工作階段傳送控制指令，未保證播放效果。
- 原版 Samsung 實機已驗證設定頁、Parked 啟動、音量調校及還原；媒體播放及實際落車斷線仍待實測。公開重品牌 APK 已完成編譯、簽章及單元測試，尚未獨立實機驗收。

## v0.8 APK 安裝請求
只准於本人當次要求安裝，先核對 GitHub 發布者真係開發者；只接受正式公開 release 的 100 MiB 內單一 APK、官方 SHA-256。`python prepare_apk_offer.py OWNER/REPO TAG RELEASE-ASSET.apk --send`。手機在長期待命、已解鎖時收到五分鐘通知；本人撳開以下載，再由 Android 原生確認安裝。首次本人可選是否授權此來源。不要自動同意或繞過系統警告。可取消、Stop 或撤銷來源權限。PC 回報送達不是安裝成功。只用 `python paired_bridge.py send-standby install-status "<exact verified_descriptor>"` 核對匹配成功回報；未確認不可自行重送。私人新版實機已驗證送達，並由本人確認 Panda 同版本重裝後，以獨立私網指令確認 Android 安裝成功回報。公開獨立 APK 尚未實機測試。
