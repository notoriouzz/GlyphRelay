# Signs the release build with the owner's key. Makes the key first if it does not exist yet.
# Run from the project root after .\gradlew.bat :app:assembleRelease. Keytool and apksigner ask for the password.
$ErrorActionPreference = 'Stop'
$keystore = Join-Path $env:USERPROFILE 'appkeys\GlyphRelay\glyphrelay.jks'
$jdk = 'C:\Program Files\Android\Android Studio\jbr\bin'
$tools = Get-ChildItem (Join-Path $env:LOCALAPPDATA 'Android\Sdk\build-tools') | Sort-Object Name | Select-Object -Last 1
$version = (Select-String -Path app\build.gradle -Pattern "versionName '(.*)'").Matches[0].Groups[1].Value
$out = "artifacts\GlyphRelay-$version.apk"

if (-not (Test-Path $keystore)) {
    New-Item -ItemType Directory -Force (Split-Path $keystore) | Out-Null
    Write-Host "New key: $keystore. Choose a strong password and keep it safe. Without key and password no update is possible."
    & "$jdk\keytool.exe" -genkeypair -keystore $keystore -storetype PKCS12 -alias glyphrelay -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=Tartaruzz'
    if ($LASTEXITCODE) { throw 'keytool failed' }
}
New-Item -ItemType Directory -Force artifacts | Out-Null
& "$jdk\java.exe" -jar "$($tools.FullName)\lib\apksigner.jar" sign --ks $keystore --ks-key-alias glyphrelay --out $out app\build\outputs\apk\release\app-release-unsigned.apk
if ($LASTEXITCODE) { throw 'apksigner failed' }
Remove-Item "$out.idsig" -ErrorAction SilentlyContinue
Write-Host "Signed: $out"
