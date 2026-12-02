$ErrorActionPreference = "Stop"

# 1. Thiết lập JDK cục bộ cho Gradle
$env:JAVA_HOME = "D:\appproject\jbr"
Write-Host "=== [1/5] Kiểm tra Android ktlintCheck & detekt ===" -ForegroundColor Cyan
.\gradlew.bat ktlintCheck detekt

Write-Host "=== [2/5] Chạy toàn bộ Android Unit Tests ===" -ForegroundColor Cyan
.\gradlew.bat testDebugUnitTest

Write-Host "=== [3/5] Build Android Release APK (R8/ProGuard + Keystore) ===" -ForegroundColor Cyan
if (Test-Path "keystore.properties") {
    .\gradlew.bat assembleRelease
} else {
    Write-Warning "Không tìm thấy keystore.properties ở local. Chạy assembleDebug thay thế để verify compile."
    .\gradlew.bat assembleDebug
}

Write-Host "=== [4/5] Build & Test Firebase Cloud Functions ===" -ForegroundColor Cyan
Push-Location firebase\functions
npm run build
npm test
Pop-Location

Write-Host "=== [5/5] Kiểm tra sạch file nhạy cảm trước khi commit ===" -ForegroundColor Cyan
$trackedSecrets = git ls-files keystore.properties "*.keystore" "*.jks" local.properties
if ($trackedSecrets) {
    Write-Error "LỖI BẢO MẬT: Phát hiện file nhạy cảm đang bị track trong Git: $trackedSecrets"
    exit 1
}

Write-Host ">>> TẤT CẢ CỔNG KIỂM DUYỆT RC1 ĐỀU XANH 100%! SẴN SÀNG FEATURE FREEZE. <<<" -ForegroundColor Green
