$ErrorActionPreference = "Stop"

Write-Host "=== VECTORFALL Android Build & Test Script (Windows) ===" -ForegroundColor Cyan

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Error "JDK 17+ no encontrado en PATH. Instala JDK 17 (o usa el JBR de Android Studio)."
    exit 1
}

if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT) {
    $defaultSdk = "$env:LOCALAPPDATA\Android\Sdk"
    if (Test-Path $defaultSdk) {
        $env:ANDROID_HOME = $defaultSdk
        Write-Host "ANDROID_HOME detectado automáticamente: $defaultSdk" -ForegroundColor Yellow
    } else {
        Write-Error "Define ANDROID_HOME apuntando a tu Android SDK (API 35)."
        exit 1
    }
}

$gradleCmd = $null
if (Test-Path ".\gradlew.bat") {
    $gradleCmd = ".\gradlew.bat"
} elseif (Get-Command gradle -ErrorAction SilentlyContinue) {
    Write-Host "Generando Gradle Wrapper 8.7..." -ForegroundColor Yellow
    gradle wrapper --gradle-version 8.7
    $gradleCmd = ".\gradlew.bat"
} else {
    Write-Error "No se encontró gradlew.bat ni 'gradle' en PATH. Abre esta carpeta en Android Studio o instala Gradle 8.7+."
    exit 1
}

Write-Host "[1/2] Ejecutando tests unitarios..." -ForegroundColor Green
& $gradleCmd :app:testDebugUnitTest

Write-Host "[2/2] Compilando APK Debug firmado..." -ForegroundColor Green
& $gradleCmd :app:assembleDebug

$apkPath = "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apkPath) {
    $size = (Get-Item $apkPath).Length
    Write-Host "=== COMPILACIÓN EXITOSA ===" -ForegroundColor Cyan
    Write-Host "APK listo: $apkPath ($size bytes)"
    Write-Host "Instalar en Samsung Galaxy S25 vía ADB:"
    Write-Host "  adb install -r $apkPath"
} else {
    Write-Error "No se generó el APK esperado en $apkPath"
    exit 1
}
