# 安裝與首次配對（新擁有人）

## 1. 官方下載、確認環境
- Windows 連接 Agent 的方式以所用產品官方支援為準：ChatGPT Dot [Getting started](https://help.openai.com/en/articles/20001530-getting-started-with-your-dot)，手機 [ChatGPT for Android](https://play.google.com/store/apps/details?id=com.openai.chatgpt)。只在可進入擁有人自己的 Dot 話題且 Agent 可執行該 Windows 命令時使用此流程。
- **Tailscale**：Windows [官方下載](https://tailscale.com/download/windows)，Android [Play Store](https://play.google.com/store/apps/details?id=com.tailscale.ipn)。PC 和手機登入同一個自己的私人 tailnet，手機本人批准 VPN；不要登入其他人帳戶。檢視管理設定，原則只授權自己的手機連 Windows 的 TCP 8768。若防火牆阻擋，先診斷，申請窄範圍、指定 peer/interface 的規則；不能直接關防火牆或開公網端口。
- Google Maps [Play Store](https://play.google.com/store/apps/details?id=com.google.android.apps.maps)。手機 App 允許的其他固定應用請按裝置選用官方版本。
- [Python Windows](https://www.python.org/downloads/windows/)，建議 Python 3.11+；依賴 `pywin32`、`cryptography`。
- [Android Studio](https://developer.android.com/studio)，SDK Manager 裝 platform Android 36、build-tools 36.1.0、[platform-tools / ADB](https://developer.android.com/tools/releases/platform-tools)。參考源碼 minSdk 28 / targetSdk 36，不代表所有 Android 機種都通過測試。SDK 或版本變動先驗證適配。
- 複製 `assets/phone-companion` 到獨立資料夾（例如 Windows 本機應用程式目錄）；不要在共享或同步資料夾運行，因為運行會產生私人 DPAPI 資料。

## 2. 選擇安裝版本

**最快：已附帶獨立簽署的分享版 APK**（`assets/apk/Talk2Pocket-v0.8-preview.apk`），無需自行編譯。檢查 SHA-256 為 `9D4506234AF4D995749F2C7BF6F0A59776006E5A8EA31ECADF762D929C112CE8`，以及 APK 簽署驗證；簽署 v3 已通過。與原版相同行為及 v0.8 source，獨立 package ID 和簽名，沒有配對資訊。分享版尚未裝到實機，必須按驗收清單重新測試。選此方案，複製 APK 到運行資料夾的 dist\PhoneCompanion.apk 並進入步驟 3；PC 仍要複製 Python source 和裝依賴。若希望自己掌控將來升級，請從下面的自編譯版開始。不能以自行簽署 APK 直接升級此分享簽署版，換簽名需要先解除配對和本人同意重新安裝。

**長期自行維護：編譯與自簽**
在剛複製的程式資料夾 PowerShell：
```powershell
python -m pip install pywin32 cryptography
python -m unittest discover -v
powershell -ExecutionPolicy Bypass -File .\build.ps1
```
只為執行已讀過的本機 build script 使用該次 execution-policy 參數，不改機器全域政策。build.ps1 產生 `build\aligned.apk`，不需要來源擁有人的簽署金鑰。

本人選擇自己的簽署密碼，在本機 keytool 提示輸入（不要貼入聊天或記錄）。以下為首建；已有自己版本須保留原 key；絕不覆蓋或分享。
```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$jdk = "$env:JAVA_HOME\bin"
$bt = "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.1.0"
& "$jdk\keytool.exe" -genkeypair -keystore signing.jks -alias phonebridge -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Private Phone Bridge"
New-Item dist -ItemType Directory -Force
& "$bt\apksigner.bat" sign --ks signing.jks --ks-key-alias phonebridge --out dist\PhoneCompanion.apk build\aligned.apk
& "$bt\apksigner.bat" verify --verbose dist\PhoneCompanion.apk
& "$bt\aapt.exe" dump permissions dist\PhoneCompanion.apk
```
若上面的工具路徑不匹配，依實際 SDK / JDK 位置改，切勿停用簽章驗證。保留簽署 key 在私人資料夾；不打包. 不同署名的舊 App不能直接升級。本分享版 package ID 已通用化，與原私人部署不同。

## 3. 手機安裝
本人確認 USB debugging 僅供首次本機安裝；批准該 PC 的 USB RSA 提示。使用 `adb devices` 確認唯一目標（如多機要由本人明確選擇），`adb install -r dist\PhoneCompanion.apk`，確認安裝成功。不要使用 wireless ADB 或繞過授權。本人可在安裝完成後撤掉 USB debugging。
開「Talk2Pocket」。針對 Android 版本，經本人同意開通知以及顯示於其他 App 上層（Android background activity 啟動限制）；長期待命不顯示阻礙畫面的停止浮窗，通知保留停止控制。無 Accessibility、root、電話/短訊、麥克風長駐權限。拒絕授權則保留較安全受限模式。

## 4. 一次私人配對
先確定 Windows 和 Android 都顯示 Tailscale online；程式目前要求恰好一部 online Android peer，若有多部先停止、確認正確目標，不可隨便取第一個。電腦執行 `python paired_bridge.py gui`，本人點「建立／顯示一次配對碼」，在手機「Talk2Pocket」配對欄輸入或貼上 PAIR1 開頭的碼，點「儲存一次配對碼」，勿傳給 Agent 或他人。碼 60 秒後隱藏；Android 和 Windows 各自安全儲存。若 IP 改變、換機或撤銷，須明確重新配對。
初次本人點「長期待命（直到停止）＋開 ChatGPT」，確認；可選普通 Recents 清除後仍待命。有通知即表明服務狀態。完成後拔 USB 測試；指令只經 Tailscale 及私人 TLS，不走 adb reverse。本人可從通知停止。

## 5. Dot 與電源鍵
Android ChatGPT 的原生 Dot shortcut（如版本提供）可以 pin 主畫面；點開正確的 Dot 話題，點通話或輸入文字。通用 ChatGPT 預設數位助手可能不是同一 Dot；不要把長按開機鍵說成能直接開始指定 Dot 通話。保留原本 Gemini/其他助手，除非擁有人明確要求更改；使用手機正常設定恢復。普通 ChatGPT 語音與這條自建橋不是自動接通。


## v0.7 新增功能
- `open parked`：開啟另行安裝的 [Parked](https://f-droid.org/packages/com.bartixxx.parked/)，可由用戶自行設定汽車藍牙斷線後記錄泊車位置；並非 Google Maps 原生自動泊車標記，Talk2Pocket 不讀取泊車位置。
- `settings wifi/bluetooth/sound/display`：打開指定系統設定頁，不代為更改權限。
- `volume 0–100`：調校媒體音量；`media play/pause/next/previous`：向現行媒體工作階段傳送控制指令，未保證播放效果。
- 原版 Samsung 實機已驗證設定頁、Parked 啟動、音量調校及還原；媒體播放及實際落車斷線仍待實測。公開重品牌 APK 已完成編譯、簽章及單元測試，尚未獨立實機驗收。


Optional v0.8 APK offers require the owner to personally enable Android's install-from-this-source permission (REQUEST_INSTALL_PACKAGES). Keep it off if not required. Every install still requires handset confirmation. See operations.md.
