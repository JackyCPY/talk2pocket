$ErrorActionPreference='Stop'
$r=$PSScriptRoot;$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{"$env:LOCALAPPDATA\Android\Sdk"};$bt="$sdk\build-tools\36.1.0";$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr";$env:PATH="$env:JAVA_HOME\bin;$env:PATH";$jar="$sdk\platforms\android-36\android.jar";$b="$r\build";New-Item -Path "$b\classes","$b\dex","$r\dist" -ItemType Directory -Force|Out-Null
function Check($n){if($LASTEXITCODE -ne 0){throw "$n failed: $LASTEXITCODE"}}
& "$bt\aapt2.exe" compile --dir "$r\res" -o "$b\resources.zip";Check resources
& "$bt\aapt2.exe" link -I "$jar" --manifest "$r\AndroidManifest.xml" --min-sdk-version 28 --target-sdk-version 36 -o "$b\unsigned-no-dex.apk" "$b\resources.zip";Check link
& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -classpath "$jar" -d "$b\classes" @(Get-ChildItem -LiteralPath "$r\src\com\phonebridge\phonecompanion" -Filter "*.java" -File|ForEach-Object FullName);Check javac
& "$env:JAVA_HOME\bin\jar.exe" cf "$b\classes.jar" -C "$b\classes" .;Check jar
& "$bt\d8.bat" --min-api 28 --lib "$jar" --output "$b\dex" "$b\classes.jar";Check d8
Copy-Item -LiteralPath "$b\unsigned-no-dex.apk" -Destination "$b\unsigned.apk" -Force
& "$env:JAVA_HOME\bin\jar.exe" uf "$b\unsigned.apk" -C "$b\dex" classes.dex;Check embed
& "$bt\zipalign.exe" -f 4 "$b\unsigned.apk" "$b\aligned.apk";Check align

Write-Output "Compiled and aligned unsigned APK; sign with your own local key as documented in setup.md."
