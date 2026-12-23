# 관리 모듈 (`admin`)

패키지 `gg.resona.admin`. 마지막에 활성화되어 다른 모든 모듈을 본다. 명령 · 시작 점검 · 참조 검사 · 성능 감시 ·
디버그 플래그를 담당한다. 플레이어용 기능은 없다.

## 1. 명령 `/rpgadmin` (`/radmin`, 권한 `resona.admin`)

| 하위 명령 | 동작 |
|---|---|
| (없음) | 도움말 |
| `reload` | `plugin.reloadAll()` (설정 · 언어 · 글리프 · 모든 모듈 `reload` · 콘텐츠). 걸린 시간, 콘텐츠 수/종류, 오류 · 경고 수, `reload`에서 예외를 던진 모듈 보고 |
| `validate [all\|content\|glyphs\|models\|lang] [쪽]` | 요약(콘텐츠 오류 · 경고, 글리프 · 모델 · 언어 키 누락 수) 뒤 항목을 쪽 단위로(기본 10줄) 출력, `[◀ 이전] [다음 ▶]` 클릭으로 이동. 분류는 한국어(`콘텐츠`, `글리프`, `모델`, `언어`, `전체`)도 받는다 |
| `status` | TPS(1·5·15분), 평균 틱 시간, 세션(캐릭터 · 불러오는 중 · 전투 중), 균열 인스턴스와 참가자, 몬스터 수와 상위 스폰 그룹, 월드 · 청크 · 엔티티, DB 종류와 대기 작업 수, 메모리, 측정 작업 상위 5개, 최근 느린 틱 |
| `profile <플레이어>` | 접속 중: 계정(UUID · 생성 · 슬롯), 접속(핑 · 위치 · 접속 시간), 캐릭터(id · 슬롯 · 클래스/전문화 · 레벨 · 공명 · 경험치 · 플레이 시간), 지갑 전체 통화, 능력치 분배, 생명력 · 공명력 · 방어 · 치명타 · 전투 여부, 데이터 섹션 목록. 오프라인: DB에서 이름으로 계정과 캐릭터 목록(비동기) |
| `save-all` | 접속 중인 모든 캐릭터와 계정 문서를 즉시 저장하고 둘 다 완료될 때까지 기다려 ms 를 보고한다 |
| `backup [list]` | 접속 중인 캐릭터를 모두 저장한 뒤 DB 백업을 만든다 / 최근 백업 10개 표시(§9) |
| `debug [플래그]` | 플래그 목록(클릭으로 전환) / 전환. 구독은 보낸 사람별(콘솔 포함), 퇴장 시 해제 |
| `perf [reset]` | `TaskTimings`로 측정된 모든 작업(평균 · 최대 · 예산 · 초과 횟수)과 최근 느린 틱(모듈별 표본) / 기록 초기화 |
| `selfcheck` | 시작 점검을 다시 실행해 채팅으로 출력 |

### 디버그 플래그 (`core.debug.DebugFlags`)

| 플래그 | 출력 |
|---|---|
| `activity` | 모든 `RpgActivityEvent`(플레이어, 활동, 키, 수량, 문맥) — 퀘스트 · 업적 · 도감 · 시즌 훅 확인용 |
| `perf` | 느린 틱마다 틱 번호, 시간, 주 원인 모듈, 모듈별 표본 |

다른 모듈도 `DebugFlags.register(id, 설명)`으로 플래그를 추가하고 `DebugFlags.enabled(id)` / `subscribers(id)`로
출력 대상을 정하면 `/rpgadmin debug`에 자동으로 나타난다.

## 2. 점검 내용 (`validate`)

- **콘텐츠**: 마지막 로드의 `ContentIssues`(파서 + 교차 검증기) 전체.
- **글리프**: 참조 검사에서 찾은 이름 중 `Glyphs.has`가 거짓인 것 + 실행 중 요청되었지만 없던 이름(`Glyphs.missing()`).
- **모델**: 참조 검사에서 찾은 아이템 모델 중 번들 팩(`pack/resona-pack.zip`)에 없는 것 + GUI가 대체 아이템을
  쓴 모델(`PackModels.missing()`).
- **언어**: 실행 중 요청되었지만 없는 lang 키(`Messages.missing()`).

### 참조 검사 (`ReferenceScanner`)

시작 시 비동기로 플러그인 jar를 읽는다.
- `gg/resona/**/*.class`의 상수 풀 UTF-8 문자열 중 `menu.bg.*`/`icon.*` 형태(글리프)와 `gui/…`/`screen/…` 형태(모델).
- `lang/ko_kr/*.yml`의 `<glyph:이름>` 태그.
- `content/**/*.yml`의 `model:`/`icon:` 값 중 `/`가 들어간 모델 경로.
코드에서 문자열을 이어 붙여 만드는 이름(`"icon.class." + id`)은 잡히지 않는다 — 실행 중 조회 누락 목록이 보완한다.

## 3. 시작 점검 (`StartupSelfCheck`)

첫 틱(모든 모듈 활성화와 콘텐츠 로드 뒤)에 콘솔에 `[self-check]` 줄을 INFO로 남긴다:

```
[self-check] modules: 17/17 enabled
[self-check] content: 1933 entries in 38 types, 0 error(s), 0 warning(s)
[self-check] lang: 4127 keys, 0 missing requested
[self-check] glyphs: 1215 loaded, 0 missing requested
[self-check] pack models: 887 indexed
[self-check] database: SQLITE, queue 0
[self-check] references: 55 glyph and 252 model names in 2235 classes / 152 files (1050 ms); missing: 9 glyph(s), 19 model(s)
[self-check] result: OK
```

참조 검사가 첫 틱 뒤에 끝나면 `references:` 줄만 따로 남긴다. 문제 목록은 `/rpgadmin validate`로 본다.

## 4. 성능 감시 (`PerfWatchdog`)

- `ServerTickStartEvent`/`ServerTickEndEvent`로 틱 경계를 잡는다.
- 데몬 스레드가 `sample-interval-ms`마다 확인해, 진행 중인 틱이 `sample-after-ms`를 넘겼을 때만 메인 스레드 스택을
  표본으로 뜬다(평상시 비용 없음). 표본은 스택에서 가장 안쪽의 모듈 프레임(`gg.resona.<모듈>`)으로 귀속된다 —
  모듈이 부른 코어 도우미(글자 처리, 능력치 재계산 등)는 부른 모듈의 몫이다. 코어 코드(`core`, `profile`, `stat`,
  `data`, `balance`, `ui.menu`, `ResonaPlugin`)만 있으면 `core`, 플러그인 코드가 없으면 `server`. 틱 경계를 넘긴 표본은 버린다.
- `tick-budget-ms`보다 긴 틱은 느린 틱으로 기록(최근 `history`개 보관)하고 `perf` 구독자에게 즉시 알린다.
- `log-interval-seconds`마다 한 번 요약 로그: 느린 틱 수 · 최악 시간 · 모듈별 표본, `TaskTimings` 예산을 넘긴 작업.
  표본의 절반 이상이 플러그인 코드면 WARNING, 서버 쪽(월드 생성, 청크 I/O, 다른 플러그인)이면 INFO.
- 서버 시작 후 `startup-grace-seconds` 동안은 기록하지 않는다(월드 로딩).

### 작업 시간 측정 (`core.perf.TaskTimings`)

```java
Bukkit.getScheduler().runTaskTimer(plugin, TaskTimings.wrap("mob", "spawner", 3_000, this::tick), 1, 1);
```

모듈/이름별 타이머가 실행 횟수 · 합계 · 최대 · 예산 초과를 센다. 현재 코어 `ResourceTicker`(예산 5ms)와 ui 탭 목록
(2ms)이 사용한다. 다른 모듈은 반복 작업을 이렇게 감싸기만 하면 `status`/`perf`/감시 로그에 나타난다.

## 5. 설정 `modules/admin.yml`

| 키 | 기본 | 범위 |
|---|---|---|
| `validate.page-size` | 10 | 3~30 |
| `startup.self-check` | true | |
| `startup.reference-scan` | true | |
| `watchdog.enabled` | true | |
| `watchdog.tick-budget-ms` | 50 | 10~1000 |
| `watchdog.sample-after-ms` | 25 | 5~1000 |
| `watchdog.sample-interval-ms` | 5 | 1~100 |
| `watchdog.log-interval-seconds` | 30 | 5~3600 |
| `watchdog.startup-grace-seconds` | 60 | 0~3600 |
| `watchdog.history` | 20 | 1~200 |

## 6. 이 모듈이 추가한 코어 API (하위 호환)

`core.perf.TaskTimings`, `core.debug.DebugFlags`, `core.text.PackModels`(번들 팩 모델 색인),
`Database.pendingTasks()`, `DataContainer.sectionIds()`, `ProfileService.saveAccountNow(s)`,
`ResonaPlugin.moduleIds()`, `Messages.size()`, `MenuService.clickVolume(...)`/`uiVolume(p)`(ui 모듈과 공유).

## 7. 아트 요구 사항 (Art requirements)

없음. 관리 출력은 채팅 텍스트(팔레트 색)만 쓴다.

## 8. 한계

- 표본 기반 귀속은 근사치다: 짧은 스파이크(표본 간격보다 짧은 작업)는 잡히지 않을 수 있다.
- 오프라인 `profile`은 마지막으로 알려진 이름으로만 찾는다.

## 9. 테스트 (`src/test/java/gg/resona/admin`)

`ChatPagerTest`(쪽 나누기 · 경계), `ReferenceScannerTest`(상수 풀 파서, 이름 분류, lang/콘텐츠 패턴),
`PerfWatchdogTest`(클래스 → 모듈, 스택 귀속, 상태 색), `AdminLangKeysTest`(사용 키 존재, 팔레트 색).

## 10. DB 백업 (`data.DatabaseBackup`, `data.BackupService`)

SQLite DB(`plugins/Resona/resona.db`)를 `plugins/Resona/backups/` 에 `resona-<날짜>-<시각>-<종류>.db` 로 남긴다.
별도 연결의 `VACUUM INTO` 로 커밋된 내용만 뜨고, `PRAGMA quick_check` 를 통과한 파일만 최종 이름을 받는다.
오래된 백업은 새 백업이 성공한 뒤에만 지운다. 빈 공간이 DB 크기의 2배보다 적으면 만들지 않고 콘솔에 오류를 남긴다.

| 종류 | 만드는 때 | 보관 |
|---|---|---|
| `auto` | 서버를 켤 때(10분 안에 만든 백업이 있으면 생략), `backup.interval-minutes` 마다 | 최근 `keep-recent` 개 + 하루 1개씩 `keep-days` 일 |
| `update` | 플러그인 jar 가 바뀌고 처음 켤 때, DB 를 열기 전 | 최근 `keep-updates` 개 |
| `manual` | `/rpgadmin backup` | 지우지 않음 |

접속 중인 캐릭터는 `characters.autosave-minutes`(기본 5분)마다 DB 에 저장되므로 자동 백업은 최대 그만큼 이전 상태일 수 있다.
수동 백업은 먼저 모두 저장한다. MySQL 은 대상이 아니다(DB 서버에서 `mysqldump`). 월드 파일도 대상이 아니다.

### 복구 방법

1. 서버를 `stop` 으로 끈다. 켜진 채로 파일을 바꾸면 DB 가 깨진다.
2. `plugins/Resona` 에서 `resona.db`, `resona.db-wal`, `resona.db-shm` 을 다른 폴더로 옮긴다(뒤의 둘은 없을 수 있다).
   **`-wal`, `-shm` 을 남겨 두면 안 된다.** 옛 내용이 복구한 DB 에 섞인다.
3. `backups` 에서 원하는 파일을 `plugins/Resona` 로 **복사**하고 이름을 `resona.db` 로 바꾼다.
4. 서버를 켠다. 백업 시각 이후의 진행은 사라진다.

백업은 같은 디스크에 있다. 디스크 고장에 대비하려면 `backups` 폴더를 다른 곳에도 주기적으로 복사한다.
