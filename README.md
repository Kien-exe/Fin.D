# Fin.D — Mobile Banking App

Android (Kotlin + Jetpack Compose) + Firebase. Video demo: xem [`DEMO_VIDEO.txt`](DEMO_VIDEO.txt).

## Yêu cầu
JDK 17 · Android Studio (Android SDK 34) · Emulator/máy thật · Node 20 + Firebase CLI (chỉ khi dùng Emulator).

## 1. Chạy nhanh ( không cần backend)
```powershell
cd D:\fin.d\Fin.D
.\gradlew.bat installDebug
```
Hoặc mở bằng Android Studio → bấm **Run ▶**.
Đăng nhập: email bất kỳ, mật khẩu ≥ 6 ký tự. Email bắt đầu bằng `officer` → Giao dịch viên, còn lại → Khách hàng.

## 2. Chạy với Firebase Emulator (backend thật, local)
```powershell
# Terminal 1 — cài + chạy emulator (UI: http://localhost:4000)
cd D:\fin.d\Fin.D\firebase
npm install
cd functions; npm install; cd ..
firebase emulators:start --import=./emulator-data --export-on-exit

# Terminal 2 — build app trỏ vào emulator
cd D:\fin.d\Fin.D
.\gradlew.bat installDebug -PuseFirebaseEmulator=true
```
Máy thật qua USB: thêm `-PfirebaseEmulatorHost=127.0.0.1` và `adb reverse tcp:9099 tcp:9099`, `tcp:8180`, `tcp:5001`, `tcp:9199`.
Đăng nhập: `customer@find.vn` / `Customer@123` · `officer@find.vn` / `Officer@123`.

## 3. Firebase Production (tùy chọn)
```powershell
.\gradlew.bat installDebug -PuseFirebaseProd=true
```

## Kiểm tra chất lượng (tùy chọn)
```powershell
.\gradlew.bat ktlintCheck detekt
.\gradlew.bat testDebugUnitTest
```

---
Video demo: [`DEMO_VIDEO.txt`](DEMO_VIDEO.txt) · Tài liệu chi tiết: [`docs/`](docs/)
