# Compila RadioDisco senza Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Uso:  powershell -ExecutionPolicy Bypass -File build.ps1
$ErrorActionPreference = 'Stop'
# Versione: aumentala a ogni modifica (versionCode sempre piu' alto).
$versionCode = 173
$versionName = '2.25'
$root = $PSScriptRoot
$sdk  = "$env:LOCALAPPDATA\Android\Sdk"
$bt   = "$sdk\build-tools\35.0.0"
$jar  = "$sdk\platforms\android-34\android.jar"
$env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

function Invoke-Step($name, [scriptblock]$cmd) {
    Write-Host "== $name"
    & $cmd
    if ($LASTEXITCODE -ne 0) { throw "Fallito: $name (exit $LASTEXITCODE)" }
}

$out = "$root\build"
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory -Force "$out\gen", "$out\classes", "$out\dex" | Out-Null

Invoke-Step 'aapt2 compile' { & "$bt\aapt2.exe" compile --dir "$root\res" -o "$out\res.zip" }
Invoke-Step 'aapt2 link' {
    & "$bt\aapt2.exe" link -I $jar --manifest "$root\AndroidManifest.xml" -o "$out\unsigned.apk" `
        --java "$out\gen" --min-sdk-version 24 --target-sdk-version 34 `
        --version-code $versionCode --version-name $versionName "$out\res.zip"
}

$src = @(Get-ChildItem "$root\src", "$out\gen" -Recurse -Filter *.java | ForEach-Object FullName)
Invoke-Step 'javac' { & javac --release 11 -classpath $jar -encoding UTF-8 -Xlint:-options -d "$out\classes" $src }

$cls = @(Get-ChildItem "$out\classes" -Recurse -Filter *.class | ForEach-Object FullName)
Invoke-Step 'd8' { & "$bt\d8.bat" --release --min-api 24 --lib $jar --output "$out\dex" $cls }

Copy-Item "$out\unsigned.apk" "$out\withdex.apk"
Push-Location "$out\dex"
try { Invoke-Step 'aapt add dex' { & "$bt\aapt.exe" add "$out\withdex.apk" classes.dex } } finally { Pop-Location }

Invoke-Step 'zipalign' { & "$bt\zipalign.exe" -p -f 4 "$out\withdex.apk" "$out\aligned.apk" }

# Chiave di firma locale del progetto (serve la stessa chiave per i futuri aggiornamenti).
$ks = "$root\RadioDisco.keystore"
if (-not (Test-Path $ks)) {
    Invoke-Step 'keytool' {
        & keytool -genkeypair -keystore $ks -alias RadioDisco -keyalg RSA -keysize 2048 -validity 10000 `
            -storepass android -keypass android -dname "CN=RadioDisco"
    }
}
Invoke-Step 'apksigner' {
    & "$bt\apksigner.bat" sign --ks $ks --ks-key-alias RadioDisco --ks-pass pass:android --key-pass pass:android `
        --out "$root\RadioDisco.apk" "$out\aligned.apk"
}
# Copia con la versione nel nome, cosi' si vede subito qual e' il pacchetto nuovo.
Copy-Item "$root\RadioDisco.apk" "$root\RadioDisco-$versionName.apk" -Force
Write-Host "OK -> $root\RadioDisco.apk  (+ RadioDisco-$versionName.apk)"
