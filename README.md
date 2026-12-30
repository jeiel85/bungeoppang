<img src="docs/icon.webp" width="112" align="right" alt="붕어빵 아이콘">

# 붕어빵 — 노점 타이밍 게임

겨울 골목의 붕어빵 노점. 여섯 틀을 손가락으로 쓸어 붓고, 뒤집고, 꺼내 저녁마다 커지는 목표를 채우는 게임입니다.

**[소개 페이지](https://jeiel85.github.io/bungeoppang/)** · [Play 비공개 테스트 참여](https://play.google.com/apps/testing/com.jeiel85.bungeoppang)([테스터 그룹](https://groups.google.com/g/sitdory-tester) 가입 후) · [개인정보처리방침](https://jeiel85.github.io/bungeoppang/privacy.html)

| 영어 이름 | 장르 | 기기 | 기술 | 상태 |
|---|---|---|---|---|
| Bungeoppang | 노점 타이밍 게임 | Android 8.0 이상 | Kotlin · libGDX | Google Play 비공개 테스트 |

- 패키지: `com.jeiel85.bungeoppang` (디버그는 `.debug`). Google Play 비공개 테스트에 올립니다([docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)). GitHub에는 소스만 있고 APK는 내지 않습니다.
- 0.2.1까지는 틀을 하나씩 눌러 굽는 방치형 노점이었습니다. 0.3.0에서 규칙·그림·소리·엔진을 모두 새로 만들었습니다([docs/DECISIONS.md](docs/DECISIONS.md)).

![화면](docs/screens.jpg)

## 놀이

- **굽기**: 빈 틀을 쓸면 고른 속으로 반죽을 붓고, 노릇해졌을 때 다시 쓸면 뒤집고, 또 노릇해졌을 때 쓸면 꺼냅니다. 한 번에 여러 틀을 쓸 수 있고 손가락 여럿도 됩니다.
- **노릇한 때**: 틀 아래 막대가 금빛일 때입니다. 이르면 덜 익고, 늦으면 타고, 더 늦으면 숯이 되어 긁어내야 합니다.
- **손님**: 원하는 맛이 식힘망에 있으면 가장 급한 손님이 저절로 가져갑니다. 빨리 줄수록 덤을 더 받습니다. 여덟 손님이 저마다 다르고, 길고양이는 눌러서 쫓습니다.
- **연속**: 노릇한 면이 이어질수록 값이 오릅니다(40번까지). 한 번 놓치면 처음부터입니다.
- **저녁**: 45초 안에 목표를 채우면 열두 가지 기술 가운데 하나를 배우고 다음 저녁으로 갑니다. 속은 넷까지, 틀은 네 줄까지 늘어납니다.
- **별난 저녁**: 하굣길, 한파, 함박눈, 겨울 장터, 고양이 모임, 신들린 손, 정전, 연말 대목이 섞여 옵니다.
- 지면 광고를 보고(광고를 없앤 사람은 바로) 한 번 20초를 더 장사할 수 있습니다.
- **가게**에서 동전으로 도구 5종을 올리고 수레 6종을 삽니다.
- **과제** 30개가 셋씩 걸립니다. 놀던 중에 끝내면 바로 보상을 받고, 새 과제는 그 판이 끝난 뒤에 옵니다.

## 구조

규칙과 화면을 나눈 두 층입니다. 화면은 규칙(`Run`)이 내놓는 사건(`Event`)만 듣고 그림·소리·진동으로 바꿉니다. 규칙은 화면 없이 시험하고, 봇이 화면 없이 수백 판을 할 수 있습니다. 안드로이드에 관한 것은 `Host`·`Trade` 인터페이스 너머에 있어, 같은 게임이 PC 창에서도 그대로 돌고 그 창에서 화면을 찍습니다.

| 모듈 / 꾸러미 | 책임 |
| --- | --- |
| `game` `core/Rules.kt` | 균형을 정하는 숫자, 속·손님·저녁·기술의 목록 |
| `game` `core/Run.kt` | 한 판: 틀, 식힘망, 손님, 연속, 저녁과 배우기 |
| `game` `core/Save.kt`, `Breaks.kt` | 판 뒤에 남는 것(기록·동전·도구·수레·만난 손님) / 전면 광고 간격 |
| `game` `core/Goals.kt` | 과제 목록과 세는 법, 놀이를 지켜보며 세기(`Watch`) |
| `game` `core/Bots.kt` | 솜씨가 다른 손 셋으로 균형 재기 |
| `game` `view/Game.kt` | 어느 화면이 떠 있는지와 그 단추들, 배우기, 저장 |
| `game` `view/Stall.kt`, `Bits.kt` | 노점의 모습과 손맛(쓸기, 뒤집히는 붕어빵, 손님의 얼굴), 김과 동전과 글자 |
| `game` `view/Tasks.kt` | 과제 줄과, 끝냈을 때 내려오는 알림 |
| `game` `view/Ui.kt`, `Kit.kt`, `Ears.kt`, `Words.kt` | 단추와 판 / 그림·글자·도형 / 소리와 음악 / 이름과 설명 |
| `app` | 안드로이드 껍데기, 광고(`shop/Ads.kt`)와 결제(`shop/Shop.kt`) |
| `desktop` | PC 창, 스스로 굽는 모습과 모든 화면을 찍는 도구 |

저장(`griddle` SharedPreferences)은 `save`(`2;최고 점수;가장 멀리 간 저녁;한 횟수;동전;도구…;수레…;쓰는 수레;손님마다 판 횟수…`), `run`(하던 판), `goals`(`1;끝냈는지…;걸린 셋;얼마나 했는지`), `sound`, `music`, `feel`입니다. 광고를 없앴는지는 전부터 쓰던 `play`의 `noads`에 있습니다.

## 만들고 확인하기

```powershell
.\gradlew.bat :game:test                       # 규칙과 저장, 솜씨 순서(아무 데나 < 엇비슷하게 < 맞춰서)
.\gradlew.bat :desktop:play                    # PC 창에서 해 보기
.\gradlew.bat :app:assembleDebug
```

- `tools/film.sh <seed> <부터> <까지> <간격> [몇째 저녁]`, `tools/film.sh pages`: 창 없이 찍어 `build/film/sheet.jpg`로 모읍니다. 먼저 `:desktop:path`를 빌드합니다.
- `.\gradlew.bat :desktop:play --args="monkey <seed> <분>"`: 창 없이 아무 단추나 누르고 아무 데나 끌며 그만큼 논 뒤, 멈추거나 없는 소리를 찾거나 누를 것이 없어지면 마지막에 한 일과 함께 오류로 끝납니다.
- `tools/play.py`: 에뮬레이터에서 처음부터 끝까지 눌러 봅니다. GitHub Actions `check`가 디버그판과 배포판을 나눠 돌립니다.
- 그림: `art/STYLE.md`가 기준이고 `art/new/`가 원본입니다(이미지 생성 도구로 그림). `tools/art.py`가 오려 `assets/gfx`에 넣습니다. 단추와 제목은 `tools/chalk.py`가 그립니다(종이의 결과 크레용 획을 셈으로 만듭니다).
- 소리: `tools/sound.py`가 전부 합성합니다(지글거리는 반죽, 쇠꼬챙이, 고양이, 아코디언과 콘트라베이스. 녹음이나 외부 음원 없음).
- 글꼴: Black Han Sans, Pretendard의 일부(SIL OFL 1.1, `assets/fonts/OFL-*.txt`).

광고는 Google의 시험용 ID라 수익이 없고, `remove_ads` 상품은 아직 등록하지 않았습니다. 진짜로 켜기 전에 할 일은 [BACKLOG.md](BACKLOG.md)에 있습니다.
