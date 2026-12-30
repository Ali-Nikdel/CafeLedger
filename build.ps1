$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$s="$env:LOCALAPPDATA\Android\Sdk"
if($env:ANDROID_HOME){$s=$env:ANDROID_HOME}
$b="$s\build-tools\36.0.0"
$a="$s\platforms\android-36\android.jar"
if(!(Test-Path env:JAVA_HOME)){$env:JAVA_HOME=(Get-ChildItem build/jdk* -Directory | Select-Object -First 1).FullName}
$env:Path="$env:JAVA_HOME\bin;$env:Path"
function RunTool($file){ & $file @args; if($LASTEXITCODE){throw "$file failed"} }
New-Item -ItemType Directory -Force build/classes,signing | Out-Null
if(!(Test-Path signing/key.p12)){
  [guid]::NewGuid().ToString('N') | Set-Content signing/password
  RunTool keytool -genkeypair -alias cafe -keyalg RSA -keysize 3072 -validity 12000 -keystore signing/key.p12 '-storepass:file' signing/password -dname CN=CafeLedger
}
RunTool "$b\aapt2.exe" compile --dir res -o build/res.zip
RunTool "$b\aapt2.exe" link -I $a --manifest AndroidManifest.xml -A assets -o build/main.apk build/res.zip
RunTool javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$a;$b\core-lambda-stubs.jar" -d build/classes src/Main.java src/AppLock.java src/Daily.java
RunTool jar cf build/classes.jar -C build/classes .
RunTool "$b\d8.bat" --min-api 26 --lib $a --output build build/classes.jar
Push-Location build
try { RunTool jar uf main.apk classes.dex } finally { Pop-Location }
RunTool "$b\zipalign.exe" '-f' 4 build/main.apk build/aligned.apk
RunTool "$b\apksigner.bat" sign --min-sdk-version 23 --v1-signing-enabled true --v4-signing-enabled false --ks signing/key.p12 --ks-pass file:signing/password --out CafeLedger-2.0.0.apk build/aligned.apk
RunTool "$b\apksigner.bat" verify --verbose CafeLedger-2.0.0.apk
