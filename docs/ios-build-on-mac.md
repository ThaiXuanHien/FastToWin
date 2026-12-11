# Build và nộp bản iOS trên máy Mac (không dùng GitHub Actions)

Tài liệu này dành cho **Claude Code chạy trên máy Mac của chủ dự án**, và cho chính chủ dự án. Nó thay cho workflow
`.github/workflows/ios-testflight.yml` khi GitHub Actions không chạy được. Từ 11/12/2026, Actions bị khóa vì lỗi thanh
toán của tài khoản GitHub. Các lệnh dưới đây làm đúng những bước workflow đó làm: archive → kiểm tra SDK → export và
upload lên App Store Connect. Sau đó dùng các script `scripts/asc/` để gắn build, viết "Có gì mới", ghi chú cho người
duyệt và gửi duyệt.

Việc hiện tại: **iOS 1.0.36, build 37**, nhánh `release/1.0.36`, quảng cáo AdMob **LIVE** như các bản từ 1.0.31.
Server và web tương ứng đã lên prod chiều 11/12/2026 (server `40da1ad0`, Flyway V106), nên nộp store được ngay.
Nội dung bản này và toàn bộ chữ cho store nằm trong `docs/release-notes-1.0.36.md`.

## Quy tắc khi làm (Claude đọc kỹ)

- Trả lời chủ dự án **bằng tiếng Việt**.
- **Không nhập mật khẩu** vào bất cứ đâu (Apple ID, keychain có mật khẩu người dùng, trang web). Bước nào cần đăng nhập
  thì nhờ chủ dự án làm.
- **Không commit bí mật** (file `.p8`, `.p12`, mật khẩu, issuer ID kèm khoá) và không dán nội dung của chúng vào chat.
  Repo này là **public**.
- Không sửa `master`, không merge `release/1.0.36` vào `master` (bump version chỉ nằm ở nhánh release, như mọi bản trước).
- Không deploy server/web. Deploy prod luôn phải hỏi chủ dự án trước.
- Không sửa tài khoản demo cho người duyệt hay thông tin liên hệ trong App Store Connect. Script tự chép từ bản trước.
- Gửi duyệt (bước 7) là việc công khai ra ngoài: chạy khi chủ dự án đã bảo "build và nộp". Câu "Build 1.0.36" của chủ dự
  án ngày 11/12/2026 là yêu cầu đó, nhưng vẫn nên báo trước khi chạy `submit.mjs`.
- Chỉ chạy lệnh dài (archive mất 10–25 phút) ở chế độ nền hoặc đặt timeout đủ dài; không polling CI GitHub.

## 1. Chuẩn bị máy Mac (một lần)

| Cần | Kiểm tra | Ghi chú |
|---|---|---|
| **Xcode 27 trở lên** | `xcodebuild -version` | Bắt buộc: archive phải dùng SDK `iphoneos27` trở lên (bước 4 kiểm tra). Mở Xcode một lần để cài thành phần thêm và đồng ý giấy phép (chủ dự án bấm). |
| Command Line Tools trỏ vào Xcode đó | `xcode-select -p` | Nếu sai: `sudo xcode-select -s /Applications/Xcode.app` (chủ dự án nhập mật khẩu máy). |
| **JDK 17** | `/usr/libexec/java_home -v 17` | Ví dụ `brew install --cask temurin@17`. Gradle build framework Kotlin cho iOS. |
| **Android SDK** | có thư mục SDK | Module `shared` dùng plugin Android nên Gradle cần SDK kể cả khi chỉ build iOS. Cài Android Studio hoặc `brew install --cask android-commandlinetools`, rồi ghi `sdk.dir=/Users/<tên>/Library/Android/sdk` vào `local.properties` ở gốc repo (file này đã bị gitignore). |
| Node 18+ | `node -v` | Cho các script `scripts/asc/`. |
| git, gh (tuỳ chọn) | `gh auth status` | `gh` chỉ để đọc biến repo; không bắt buộc. |

Clone repo nếu Mac chưa có, rồi lấy nhánh:

```bash
git clone https://github.com/ThaiXuanHien/FastToWin.git   # nếu chưa có
cd FastToWin
git fetch origin
git checkout release/1.0.36
git pull
```

## 2. Bí mật chủ dự án phải chép sang Mac

Chép **qua USB/AirDrop**, không qua git, email hay chat. Trên máy Windows chúng nằm ở `D:\HienTX\Keys\FastToWin\`:

| File | Dùng làm gì |
|---|---|
| `AuthKey_98N3P96K8C.p8` | Khoá App Store Connect API: ký tự động (cloud signing), upload build, chạy script `scripts/asc/`. |
| `ci-dev-cert/ci-dev.p12` và `ci-dev-cert/p12-password.txt` | Chứng chỉ **Apple Development cố định** (ID 67U6C6G8M2, hết hạn 23/11/2027). Dùng lại nó để Xcode không tạo chứng chỉ mới; tài khoản Apple chỉ cho vài chứng chỉ Development. |

Trên Mac, để vào một thư mục ngoài repo, ví dụ `~/FastToWinKeys/`, và khoá quyền:

```bash
mkdir -p ~/FastToWinKeys && chmod 700 ~/FastToWinKeys
# chủ dự án chép file vào đó, rồi:
chmod 600 ~/FastToWinKeys/*
```

Nhập chứng chỉ Development vào keychain đăng nhập (mật khẩu p12 đọc từ file, không in ra màn hình):

```bash
security import ~/FastToWinKeys/ci-dev.p12 -k ~/Library/Keychains/login.keychain-db \
  -P "$(cat ~/FastToWinKeys/p12-password.txt)" -T /usr/bin/codesign -T /usr/bin/security
security find-identity -v -p codesigning | grep -i "Apple Development"
```

Nếu macOS hỏi mật khẩu keychain hoặc hỏi "cho phép codesign truy cập khoá", **chủ dự án** nhập/bấm "Always Allow".

Biến môi trường cho mọi bước sau (key ID và issuer ID là biến repo công khai trên GitHub, không phải bí mật, nhưng
đừng commit chúng cạnh đường dẫn khoá):

```bash
export ASC_KEY_PATH=~/FastToWinKeys/AuthKey_98N3P96K8C.p8
export ASC_KEY_ID=$(gh variable get APP_STORE_CONNECT_KEY_ID)        # = 98N3P96K8C
export ASC_ISSUER_ID=$(gh variable get APP_STORE_CONNECT_ISSUER_ID)
export ADMOB_IOS_APP_ID=$(gh variable get ADMOB_IOS_APP_ID)
export ADMOB_IOS_AD_UNIT_ID=$(gh variable get ADMOB_IOS_AD_UNIT_ID)
export TEAM_ID=Y4S52B8V9C
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

Không có `gh` thì chủ dự án mở GitHub → repo → Settings → Secrets and variables → Actions → tab **Variables** và đọc 4
giá trị đó. Hai ID AdMob là ID công khai (nằm trong app), dạng `ca-app-pub-1914037185148012~…` và `…/…`.

Kiểm tra khoá chạy được (chỉ đọc):

```bash
node scripts/asc/status.mjs
```

Phải thấy build mới nhất là `1.0.35 (36) VALID` và version `1.0.35 READY_FOR_SALE`. **Số build mới phải lớn hơn số lớn
nhất đang có**; với 1.0.36 dùng **37** (cùng số với Android 1.0.36 (37)).

## 3. Archive bản Release

Lần đầu sẽ lâu: Xcode tải Swift packages (Firebase, Google Mobile Ads, UMP) và Gradle build framework Kotlin
(`:shared:embedAndSignAppleFrameworkForXcode`, script trong build phase).

```bash
export MARKETING_VERSION=1.0.36 BUILD_NUMBER=37
OUT=~/FastToWinBuilds/$MARKETING_VERSION-$BUILD_NUMBER && mkdir -p "$OUT"
chmod +x gradlew

xcodebuild -resolvePackageDependencies -project iosApp/iosApp.xcodeproj -scheme iosApp

xcodebuild archive \
  -project iosApp/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Release \
  -destination 'generic/platform=iOS' \
  -archivePath "$OUT/FastToWin.xcarchive" \
  -allowProvisioningUpdates \
  -authenticationKeyPath "$ASC_KEY_PATH" \
  -authenticationKeyID "$ASC_KEY_ID" \
  -authenticationKeyIssuerID "$ASC_ISSUER_ID" \
  DEVELOPMENT_TEAM="$TEAM_ID" \
  CODE_SIGN_STYLE=Automatic \
  MARKETING_VERSION="$MARKETING_VERSION" \
  CURRENT_PROJECT_VERSION="$BUILD_NUMBER" \
  FASTTOWIN_ADMOB_MODE=LIVE \
  FASTTOWIN_ADMOB_APP_ID="$ADMOB_IOS_APP_ID" \
  FASTTOWIN_ADMOB_IOS_AD_UNIT_ID="$ADMOB_IOS_AD_UNIT_ID" \
  2>&1 | tee "$OUT/archive.log" | grep -E "error:|warning: .*sign|ARCHIVE (SUCCEEDED|FAILED)"
```

Phải kết thúc bằng `** ARCHIVE SUCCEEDED **`. Không thêm `FASTTOWIN_ADMOB_TEST_DEVICE_IDS` hay
`FASTTOWIN_ADMOB_DEBUG_GEOGRAPHY` cho bản LIVE.

## 4. Kiểm tra archive

```bash
A="$OUT/FastToWin.xcarchive"
APP=$(/usr/libexec/PlistBuddy -c 'Print :ApplicationProperties:ApplicationPath' "$A/Info.plist")
/usr/libexec/PlistBuddy -c 'Print :DTSDKName' "$A/Products/$APP/Info.plist"                 # iphoneos27.x trở lên
/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' "$A/Products/$APP/Info.plist" # 1.0.36
/usr/libexec/PlistBuddy -c 'Print :CFBundleVersion' "$A/Products/$APP/Info.plist"            # 37
/usr/libexec/PlistBuddy -c 'Print :GADApplicationIdentifier' "$A/Products/$APP/Info.plist"   # đúng ADMOB_IOS_APP_ID, không phải ID mẫu 3940256099942544
/usr/libexec/PlistBuddy -c 'Print :FASTTOWIN_ADMOB_MODE' "$A/Products/$APP/Info.plist"       # LIVE
/usr/libexec/PlistBuddy -c 'Print :FASTTOWIN_ADMOB_IOS_AD_UNIT_ID' "$A/Products/$APP/Info.plist" # đúng ADMOB_IOS_AD_UNIT_ID
```

SDK thấp hơn 27 thì dừng: Apple sẽ từ chối upload. Sai version, build hay ID AdMob thì archive lại.

## 5. Export và upload lên App Store Connect

```bash
cat > "$OUT/ExportOptions.plist" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>method</key><string>app-store-connect</string>
  <key>destination</key><string>upload</string>
  <key>teamID</key><string>${TEAM_ID}</string>
  <key>signingStyle</key><string>automatic</string>
  <key>uploadSymbols</key><true/>
  <key>manageAppVersionAndBuildNumber</key><false/>
</dict>
</plist>
EOF

xcodebuild -exportArchive \
  -archivePath "$OUT/FastToWin.xcarchive" \
  -exportOptionsPlist "$OUT/ExportOptions.plist" \
  -exportPath "$OUT/export" \
  -allowProvisioningUpdates \
  -authenticationKeyPath "$ASC_KEY_PATH" \
  -authenticationKeyID "$ASC_KEY_ID" \
  -authenticationKeyIssuerID "$ASC_ISSUER_ID" \
  2>&1 | tee "$OUT/export.log" | tail -5
```

Phải thấy `** EXPORT SUCCEEDED **` (với `destination=upload`, export đồng thời upload). Rồi chờ Apple xử lý build,
thường 5–20 phút:

```bash
node scripts/asc/wait-build.mjs 1.0.36      # thoát 0 khi build 37 VALID
```

Build lên TestFlight luôn. Nếu chủ dự án muốn thử trên iPhone trước khi nộp thì dừng ở đây và chờ họ báo.

## 6. Tạo version 1.0.36, gắn build, viết chữ cho store

Chạy thử trước (không đổi gì, in ra "Có gì mới" và ghi chú người duyệt, che dòng mật khẩu):

```bash
node scripts/asc/prepare-version.mjs 1.0.36 1.0.35 --dry
```

Kiểm tra: `NOTES_LEN` ≤ 4000; ghi chú bắt đầu bằng `Changes in this version (1.0.36)`; không còn câu "extra ranked plays"
hay "Guest play was removed". Rồi chạy thật:

```bash
node scripts/asc/prepare-version.mjs 1.0.36 1.0.35
```

Script tạo version 1.0.36 với **phát hành tự động sau khi duyệt** (`AFTER_APPROVAL`, như mọi bản gần đây), gắn build
mới nhất, đặt "Có gì mới" (vi; locale en nếu có thì dùng bản en), chép thông tin liên hệ và tài khoản demo từ 1.0.35, và
viết lại ghi chú người duyệt. Ảnh store giữ nguyên như 1.0.35. Dòng cuối in `VERSION <id> 1.0.36 PREPARE_FOR_SUBMISSION
AFTER_APPROVAL build 37`. Ghi lại `<id>`.

## 7. Gửi duyệt

Báo chủ dự án một câu trước, rồi:

```bash
node scripts/asc/submit.mjs <id-ở-bước-6>
```

Kết quả mong đợi: `SUBMITTED <submissionId> WAITING_FOR_REVIEW` và `VERSION_STATE WAITING_FOR_REVIEW AFTER_APPROVAL`.
Nếu in `NOT_READY` (ảnh chưa xử lý xong) thì chờ 1–2 phút rồi chạy lại. `node scripts/asc/status.mjs` xem lại trạng thái
bất cứ lúc nào.

## 8. Báo lại cho chủ dự án

Gửi ngắn gọn: version, build, id version, id submission, trạng thái, thời điểm. Bên Windows, Claude sẽ ghi vào bộ nhớ
dự án (`release-status`). Xoá thư mục `~/FastToWinBuilds/…` khi Apple đã duyệt nếu muốn đỡ tốn chỗ; **giữ**
`~/FastToWinKeys/` an toàn hoặc xoá nếu không dùng Mac để build nữa.

Android không nằm trong tài liệu này: AAB 1.0.36 (37) đã build trên Windows
(`.artifacts/release-1.0.36/FastToWin-1.0.36-37.aab`) và chủ dự án tải lên Play Alpha riêng.

## Gỡ lỗi thường gặp

| Triệu chứng | Cách xử lý |
|---|---|
| Gradle: `SDK location not found` | Thiếu `sdk.dir` trong `local.properties` (mục 1). |
| Gradle: lỗi phiên bản Java | `export JAVA_HOME=$(/usr/libexec/java_home -v 17)` trong cùng shell chạy `xcodebuild`. |
| `No signing certificate "iOS Development" found` | Chưa nhập `ci-dev.p12` (mục 2). Đừng để Xcode tự tạo chứng chỉ mới; nếu lỡ tạo, báo chủ dự án để thu hồi bớt trên developer.apple.com (giới hạn số chứng chỉ). |
| Lỗi Swift package khi archive | Chạy lại `xcodebuild -resolvePackageDependencies …`; nếu vẫn lỗi, xoá `~/Library/Developer/Xcode/DerivedData/iosApp-*` rồi archive lại. |
| Build phase Crashlytics lỗi đường dẫn `firebase-ios-sdk/Crashlytics/run` | Package chưa tải xong; resolve lại như dòng trên. |
| Upload: `The bundle version must be higher…` | Số build đã dùng; tăng `BUILD_NUMBER` (38…) và archive lại. Version vẫn 1.0.36. |
| Upload: lỗi SDK/ITMS-90725 | Cần Xcode 27+ (mục 1). |
| `prepare-version.mjs`: `replacement text not found` | Ghi chú của bản trước đã khác; đọc ghi chú bằng `--dry`, sửa khối "Thay thế thêm" trong `docs/release-notes-1.0.36.md` rồi chạy lại. Không sửa tay trên web trừ khi chủ dự án đồng ý. |
| API trả 401 | Sai `ASC_KEY_ID`/`ASC_ISSUER_ID` hoặc đường dẫn `.p8`; kiểm tra lại mục 2. |

## Cho các bản sau

Đổi `1.0.36`/`37`/`1.0.35` cho đúng bản mới, viết `docs/release-notes-<version>.md` theo cùng định dạng (các khối
"## App Store — …" mà `prepare-version.mjs` đọc), và nhánh `release/<version>` = master + bump Android trong
`app/build.gradle.kts`. Khi GitHub Actions chạy lại được, có thể quay về workflow `ios-testflight.yml` (chọn
`admob_mode=LIVE`); lưu ý workflow dùng `github.run_number` làm số build.
