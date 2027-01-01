# 내 차 어디? — 안드로이드 앱

주차한 층과 기둥 번호를 기록하는 앱입니다. 웹 버전(https://marketerya-lang.github.io/parking/)과 같은 화면을 Capacitor로 감싸고, 앱에서만 되는 기능을 더했습니다.

## 앱 버전에서 더해진 기능
- **차 블루투스 자동 감지**: 앱에서 고른 내 차 블루투스 연결이 끊기면 "몇 층인가요?" 알림이 뜨고, 알림의 B1/B2 버튼만 누르면 앱을 열지 않아도 저장돼요.
- **하단 배너**: 사이언스러너 유튜브 채널 홍보 (광고 SDK 없음)
- **첫 실행 설정**: 주차장 이름과 층 고르기 → 내 차 블루투스 → 알림 허용
- **홈 화면 위젯**: 지금 주차 위치 표시, 층 버튼으로 바로 저장 (SpotWidget.java)
- **무료 주차 시간 알림**: 끝나기 10분 전 알림 (TimerReceiver.java, 정확한 알람 권한 없이 동작)
- **가족과 공유**: 초대 코드로 지금 주차 위치를 서버(Supabase horongi 프로젝트의 park_share 표, park_share_get/set 함수)에 맞춤. 알림·위젯 저장도 Family.java가 보냄
- **보내기 / 별점 요청**: 주차 위치를 글로 공유, 5번 쓰고 3일 지나면 별점 요청 카드
- **집을 나설 때 알림**: 집 와이파이 끊김을 앱이 직접 감지 (HomeWifiService.java, 포그라운드 서비스). '주차위치 알림' 아이콘(SpotActivity)은 루틴을 계속 쓰는 사람용으로 남겨 둠.

## 테스트용 APK 받기
이 브랜치(`android-app`)에 커밋이 올라가면 GitHub Actions가 자동으로 빌드합니다.
1. GitHub 저장소 → **Actions** 탭 → 가장 최근 "안드로이드 앱 빌드" 실행을 엽니다.
2. 아래 **Artifacts**에서 `parking-app-debug`를 내려받아 압축을 풉니다.
3. 휴대폰에서 `app-debug.apk`를 열어 설치합니다. "출처를 알 수 없는 앱" 허용이 필요해요.

## 출시 전에 바꿀 것
| 무엇 | 파일 | 지금 값 |
|---|---|---|



| 앱 버전 | `android/app/build.gradle`의 `versionCode` / `versionName` | 1 / 1.0 |

패키지 이름 `com.marketerya.parkingspot`은 Play 스토어에 처음 올린 뒤에는 바꿀 수 없어요.

개인정보처리방침: https://marketerya-lang.github.io/parking/privacy.html

## 폴더 구조
- `www/` — 앱 화면 (웹 버전과 같은 index.html)
- `android/app/src/main/java/.../` — 블루투스 감지(`BtReceiver`), 알림(`Notifier`), 알림 버튼 저장(`FloorReceiver`), 화면 연결(`ParkingNativePlugin`)
- `.github/workflows/android.yml` — 자동 빌드 설정

## 직접 빌드할 때
Node 24, JDK 21, Android SDK가 필요해요.
```
npm ci
npx cap sync android
cd android && ./gradlew assembleDebug
```
