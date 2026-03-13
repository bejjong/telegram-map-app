# 📍 텔레그램 위치 지도 앱

텔레그램 채널에 오는 메시지에서 한국 주소를 자동 추출해 네이버 지도에 누적 히트맵으로 표시하는 Android 앱입니다.

---

## 🗂 프로젝트 구조

```
app/src/main/java/com/telegrammap/app/
├── api/
│   ├── TelegramClient.java     ← TDLib User API 래퍼
│   ├── KakaoGeoApi.java        ← 카카오 주소→좌표 변환 API
│   └── ApiClient.java          ← Retrofit 싱글턴
├── db/
│   ├── AppDatabase.java        ← Room DB
│   └── LocationPinDao.java     ← 핀 CRUD
├── model/
│   └── LocationPin.java        ← DB 엔티티
├── service/
│   ├── TelegramPollingService  ← 5분 간격 백그라운드 폴링
│   └── BootReceiver.java       ← 부팅 시 자동 시작
├── ui/
│   ├── SplashActivity.java     ← 로그인 여부 분기
│   ├── LoginActivity.java      ← API 키 설정 + 텔레그램 인증
│   └── MainActivity.java       ← 네이버 지도 + 히트맵
└── util/
    ├── AddressExtractor.java   ← 메시지 텍스트에서 주소 파싱
    └── Prefs.java              ← SharedPreferences 헬퍼
```

---

## 🔑 필요한 API 키 (3가지)

### 1. Telegram API ID / Hash
1. https://my.telegram.org 접속 (내 계정으로 로그인)
2. **API development tools** 클릭
3. 앱 이름/플랫폼 입력 후 생성
4. `api_id`, `api_hash` 복사

### 2. 카카오 REST API 키 (주소 → 좌표 변환)
1. https://developers.kakao.com 가입
2. **내 애플리케이션** → **애플리케이션 추가하기**
3. 앱 이름 입력 후 생성
4. **앱 키** → **REST API 키** 복사

### 3. 네이버 지도 Client ID
1. https://console.ncloud.com 가입
2. **AI·NAVER API** → **Application 등록**
3. **Mobile Dynamic Map** 선택
4. **인증 정보** → **Client ID** 복사

---

## 🚀 GitHub에 업로드 후 APK 빌드하기

### 1. 저장소 생성 및 업로드
```bash
cd TelegramMapApp
git init
git add .
git commit -m "Initial commit"
git remote add origin https://github.com/YOUR_ID/telegram-map-app.git
git branch -M main
git push -u origin main
```

### 2. GitHub Secret 설정 (네이버 Client ID)
1. GitHub 저장소 → **Settings** → **Secrets and variables** → **Actions**
2. **New repository secret** 클릭
3. Name: `NAVER_MAP_CLIENT_ID`, Value: 발급받은 Client ID

### 3. APK 다운로드
1. 저장소 → **Actions** 탭
2. **Build APK** 워크플로우 클릭
3. 최신 실행 → **Artifacts** 섹션 → **app-debug** 다운로드

---

## 📱 앱 사용 방법

### 최초 설정
1. 앱 실행 → API 키 4개 입력 (Telegram API ID, Hash / 카카오 키 / 네이버 Client ID)
2. 전화번호 입력 (+821012345678 형식)
3. 텔레그램으로 받은 인증 코드 입력
4. (2단계 인증 설정 시) 비밀번호 입력
5. 지도 화면에서 **채널 설정** → 채널 username 또는 ID 입력

### 채널 ID 확인 방법
- 공개 채널: `@채널이름` 형식으로 입력 가능
- 비공개 채널: 텔레그램에서 `@userinfobot`에게 채널 메시지를 전달하면 ID 확인 가능

### 지도 화면
- **파란 원**: 해당 위치 등장 횟수 적음
- **노란 원**: 중간
- **빨간 원**: 많음
- **원 클릭**: 주소, 수신 시각, 누적 횟수 표시
- 우상단 **전체 보기**: 모든 핀의 중심으로 카메라 이동
- 메뉴 → **채널 설정**: 모니터링 채널 변경
- 메뉴 → **전체 삭제**: 누적 데이터 초기화

---

## ⚙️ 동작 원리

```
텔레그램 채널 메시지 (5분 폴링)
        ↓
AddressExtractor: 정규식으로 한국 주소 텍스트 추출
        ↓
카카오 Geocoding API: 주소 → 위도/경도 변환
        ↓
Room DB: 위치 핀 저장 (누적)
        ↓
네이버 지도 CircleOverlay: 히트맵 색상으로 표시
```

---

## ⚠️ 주의사항

- TDLib은 개인 계정 API입니다. Telegram 이용약관 내에서 개인 용도로만 사용하세요.
- 카카오 Geocoding API 무료 한도: 1일 300,000건 (충분)
- 백그라운드 서비스가 지속 실행되므로 배터리 최적화에서 앱 예외 설정을 권장합니다:
  **설정 → 배터리 → 배터리 사용량 최적화 → 앱 선택 → 최적화 안 함**
