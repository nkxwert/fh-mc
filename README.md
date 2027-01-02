# FHBattleRoyale

**v0.9.1** — [맵 설정에서 버섯 아레나 선택, 최후 생존전 자기장 대기 시간 수정](docs/SOUP.md)

**v0.9.0** — [일반과 Soup PvP 설정 분리, 최후 생존전, 흑요석 함정 충돌 판정](docs/SOUP.md)

**v0.8.4** — [흑요석 함정과 수영 중 이동 끊김 수정](docs/SOUP.md)

**v0.8.3** — [검 방어 모션과 제자리 엎드리기 방지](docs/SOUP.md)

**v0.8.2** — [시작 지점 이동, 준비 단계 종료, 관리자 부활 처리 수정](docs/SOUP.md)

**v0.8.1** — [왼손 아이템 꺼내기와 블럭힛 판정 수정](docs/SOUP.md)

**v0.8.0** — [모드별 지급품, 블럭힛, 장비 규칙, 버섯 아레나](docs/SOUP.md)

**v0.7.7** — [Soup PvP 수영과 나무 아래 이동 멈춤 수정](docs/SOUP.md)

**v0.7.4** — [Soup PvP 즉시 리스폰](docs/SOUP.md) · 관전 대기 없이 전투 복귀
**v0.7.3** — [Soup PvP 인벤세이브](docs/SOUP.md) · 사망 시 아이템과 경험치 보존, 부활 시 기본 지급품 중복 방지

**v0.7.2** — [특수 규칙 → Soup PvP](docs/SOUP.md) · 버섯 스튜로 켜고 끄기, 관리자 메뉴 갱신 최적화

**v0.7.1** — [순위·점수판·파밍 상자 최적화 및 테스트 결과](docs/SOUP.md)

**v0.7.0** — [Soup PvP 추가](docs/SOUP.md) · 남은 시간 변경, 조합법 설정, 부활, 파밍 상자, 개인 및 팀 킬 순위

**v0.6.1 멀티플레이 수정** — 맵 준비 중 최소 인원 재확인, 초기 스폰 이탈 경고 수정, 일시정지 중 PvP 차단을 적용했습니다. [Paper 2인 테스트 기록](docs/MULTIPLAYER_QA.md)

**v0.6.0 조합법 통합 검증** — 가방 공간 판정, 취소된 작업대 제작의 한도 차감, 채팅 추천 갱신을 수정했습니다. [수정 내역 및 테스트 범위](docs/CRAFTING.md)

`/조합법`에서 책과 깃펜을 누르면 능력이 있는 아이템만 볼 수 있습니다. [특수 아이템 9종과 설치 안내](docs/CRAFTING.md)

바로 아레나 스타일의 마인크래프트 배틀로얄 PvP 서버 플러그인입니다.
판마다 새 맵을 만들어 랜덤 TP → 광물 시간(PvP 금지) → 킬타임(자기장 축소) → 승리 연출 → 로비 순서로 진행합니다.

- 서버: **Paper 26.3** / **Java 25**
- 단독 플러그인(다른 플러그인 필요 없음), 설정은 YAML, 전적은 SQLite
- 자세한 기획은 [docs/SPEC.md](docs/SPEC.md)

## 설치

1. `./gradlew build` → `build/libs/FHBattleRoyale-<버전>.jar`
2. 서버의 `plugins/` 폴더에 넣고 서버를 켭니다.
3. 로비에서 OP 계정으로 `/br setlobby` 를 입력해 로비 위치를 정합니다.
4. `/br 메뉴`(또는 로비에서 받는 네더의 별 우클릭)로 관리자 GUI를 엽니다.

### 테스트 서버 바로 실행

```bash
./scripts/run-server.sh                  # 빌드 → 최신 Paper 내려받기 → run/ 에서 서버 실행
ONLINE_MODE=false ./scripts/run-server.sh   # 정품 인증 끄기(한 PC에서 여러 계정으로 테스트)
```

환경 변수: `MEMORY`(기본 4G), `ONLINE_MODE`, `SKIP_BUILD=1`, `JAVA_BIN`(Java 25 이상)

## 명령어

| 명령어 | 설명 | 권한 |
|---|---|---|
| `/br` 또는 `/br 메뉴` | 관리자 GUI | 관리자 |
| `/br ?` | 관리 명령어 도움말 | 관리자 |
| `/top` 또는 `/위로` | 동굴에서 바로 위 지상으로 (특수 규칙 → /top 설정) | 생존자 |
| `/br 시작` · `일시정지` · `재개` · `건너뛰기` · `종료` | 게임 제어 | `battleroyale.admin.control` |
| `/br 상태` | 현재 게임 상태 | 관리자 |
| `/br 로비설정` | 지금 위치를 로비로 | `battleroyale.admin.settings` |
| `/br 리로드` | config.yml 다시 읽기(대기 중에만) | `battleroyale.admin.settings` |
| `/br 순위판 <승리\|킬\|KD>` | 지금 위치에 TOP 10 순위판 | `battleroyale.admin.settings` |
| `/br 순위판 삭제 [종류]` | 순위판 없애기(종류 생략 시 전부) | `battleroyale.admin.settings` |
| `/br 프리셋 [목록\|저장\|불러오기\|삭제] <이름>` | 설정 전체 저장·불러오기 | `battleroyale.admin.settings` |
| `/전적 [이름]` (`/stats`) | 전적 GUI(지난 판을 골라 상세 기록 보기) | 누구나 |

하위 명령어는 영어로도 됩니다: `menu start pause resume skip stop status setlobby reload leaderboard preset`

### 권한

| 권한 | 내용 | 기본 |
|---|---|---|
| `battleroyale.admin` | 아래 둘 모두 | OP |
| `battleroyale.admin.control` | 시작·일시정지·건너뛰기·강제 종료, 실시간 개입 | OP |
| `battleroyale.admin.settings` | 설정 변경, 로비 위치, 순위판, 프리셋 | OP |

## 관리자 GUI

| 번호 | 메뉴 | 내용 |
|---|---|---|
| 1 | 게임 제어 | 시작, 일시정지, 건너뛰기, 강제 종료 |
| 2 | 진행 설정 | 광물 시간, 킬타임, 이탈 복귀, 자기장 시작 크기와 단계별 축소, 자기장 고급 설정(거리 비례·기본 피해, 피해 없는 거리, 경고 거리·시간, 자기장 밖 알림) |
| 3 | 맵 설정 | 시드, 크기, 광물 배율, 시간대, 날씨, 난이도 |
| 4 | 팀 설정 | 개인전/팀전, 팀 수·인원, 자동/수동 배정, 팀 색, 팀 채팅, 아군 공격 |
| 5 | 지급품 편집 | 상자에 넣은 아이템 그대로 저장, 레벨, 포션 효과 |
| 6 | 특수 규칙 | Soup PvP, 기능 설정, 자동 제련, 광물 2배, 자연 회복 없음, 골든 헤드, 낙하 데미지 없음, 신속, 랜덤 이벤트, 공격 속도, 화로 속도 |
| 7 | 실시간 개입 | 자기장 강제 축소, 보급 상자 투하·내용 편집, 부활, 텔레포트, 탈락 처리, 공지 |
| 8 | 프리셋 | 설정 전체를 이름 붙여 저장·불러오기 |

숫자 버튼: 좌클릭 +, 우클릭 −, Shift로 크게, Q로 채팅 입력. 게임 중 바꾼 설정은 다음 판부터 적용됩니다.

## 탈락 규칙
- 맵 설정의 "지옥 허용"을 켜면 판마다 전용 지옥이 만들어지고 포탈로 오갈 수 있습니다. 지옥 자기장은 지상의 1/8 크기로 함께 줄어들고, 지옥에서 죽어도 탈락입니다.
- 게임 중인 생존자는 어디서 죽든 탈락합니다. 자기장 피해, 게임 월드 밖(로비 등)에서의 사망도 포함됩니다.
- 생존자가 관리자 `/tp` 같은 이유로 게임 월드 밖에 있으면, 설정한 시간(기본 3초) 뒤 마지막 위치로 되돌아갑니다. 진행 설정의 "이탈 복귀"를 0으로 하면 끕니다.
- 로비 보호(무적, 허기 없음)는 대기 중인 사람과 관전자에게만 적용됩니다.

## 게임 중 채팅

- 팀전(팀 채팅 켜짐): 평소 채팅은 팀원에게만, 맨 앞에 `!`를 붙이면 전체 채팅
- 탈락자·관전자 채팅은 관전자끼리만 보입니다(생존자에게 정보가 새지 않도록).

## 파일

`plugins/FHBattleRoyale/` 아래:

| 파일 | 내용 |
|---|---|
| `config.yml` | 모든 설정(항목마다 한국어 설명). GUI에서 바꾸면 즉시 저장 |
| `kit.yml` | 배틀로얄 지급품 |
| `kit-soup.yml` | Soup PvP 지급품 |
| `supply.yml` | 보급 상자 후보 아이템(GUI로 편집) |
| `presets/<이름>.yml` | 프리셋. 파일째 다른 서버로 복사해도 됩니다. 서버 로케일이 한글 파일 이름을 못 쓰면 `preset_16진수.yml`로 저장되고, 이름은 파일 안 `name:`으로 구분합니다 |
| `stats.db` | 전적(SQLite) |

처음 실행하면 기본 프리셋 **표준 / 빠른 판 / UHC** 가 만들어집니다(지급품·보급 상자는 담지 않아 불러와도 그대로 유지).
프리셋에는 로비 위치, 순위판 위치, 전적 설정이 들어가지 않습니다.

## 개발

```bash
./gradlew build    # 컴파일 + 단위 테스트
./gradlew test     # 단위 테스트만
```

- **플러그인 이름 바꾸기:** `gradle.properties`의 `pluginName` 한 곳만 바꾸면 plugin.yml과 jar 이름에 반영됩니다.
  (데이터 폴더 이름도 바뀌므로 기존 서버라면 `plugins/<예전 이름>/` 폴더를 새 이름으로 옮기세요.)
- **릴리스:** `gradle.properties`의 `pluginVersion`을 올려 `Core`(또는 기본 브랜치)에 푸시하면 GitHub Actions가 빌드·테스트 후
  Release `v<버전>`을 만들고 `<pluginName>-<버전>.jar`를 올립니다. 같은 버전의 릴리스가 이미 있으면 빌드만 합니다(`.github/workflows/release.yml`).
- Paper 버전 올리기: `gradle.properties`의 `paperApiVersion`, `paperServerVersion`
- 패키지 구조: `game`(상태 머신·참가자·팀) · `border` · `world` · `config` · `gui` · `modifier`(특수 규칙, 새 규칙은 `ModifierManager`에 한 줄 등록) · `live`(보급 상자) · `stats` · `preset` · `display` · `listener` · `command`
