# HUD 모듈 (`hud`)

패키지 `gg.resona.hud`. 리소스팩 글리프로 그리는 RPG HUD 전체를 맡는다: 하단(액션바) 생명력·공명력 막대, 스킬 바,
상태 효과 줄, 그 위에 쌓이는 알림 / 상단(투명 보스바 제목 줄) 나침반·지역 이름판·보스 체력 / 사이드바 퀘스트 추적기 /
바닐라 경험치 바(RPG 레벨).
팩이 없는 클라이언트에는 같은 정보를 텍스트로 보여 준다. 설정: `modules/hud.yml`, 문구: `lang/ko_kr/hud.yml`.

의존(모두 선택): `combat`(상태 효과·보호막·피해 숫자 설정), `clazz`(스킬 바 상태), `zone`(현재 지역·위험도), `mob`(보스 체력 훅),
`item`(획득 알림). HUD 는 모듈 순서상 이들보다 먼저 켜지므로 서버 시작 1틱 뒤 서비스를 찾아 연결한다(`HUD: integrations [...]` 로그).
없는 모듈의 부분만 빠진다.

```java
HudService hud = plugin.services().get(HudService.class);
hud.notify(player, Messages.get("quest.toast.updated", ...), Toast.Priority.NORMAL);
hud.notify(player, Toast.of(Toast.Kind.QUEST, text).withKey("quest:" + id));   // 같은 키 = 갱신
hud.setTrackerLines(player, List.of(title, line1, line2));
hud.setMarker(player, "quest:echo_rats", MarkerKind.QUEST, location);
```

## 1. 화면 구성

| 위치 | 전송 수단 | 내용 |
|---|---|---|
| 하단, 핫바 위 | 액션바 1줄(폭 0 컴포넌트) | 알림(상태 줄 위, 최대 3줄, 최신이 맨 아래) · 상태 효과 줄(버프 → 디버프, 중첩 수) · 스킬 바 5칸(전투 태세에서만) · HP 막대(핫바 왼쪽 끝에 맞춤) · 공명력 막대(오른쪽 끝) |
| 핫바 바로 위 | 바닐라 경험치 바 | RPG 레벨(숫자)과 다음 레벨까지 진행도. 팩이 막대를 재디자인(ART.md §8) |
| 상단 0번 줄 | 보스바 제목(WHITE·PROGRESS = 투명) | 나침반 리본: 15° 눈금, 45° 큰 눈금, N/E/S/W, 표식(퀘스트·위험·지점·동료, 위/아래 화살표, 리본 밖이면 가장자리 화살표), 중앙 바늘, 오른쪽에 낮·밤 |
| 상단 1번 줄 | 보스바 제목 | 지역 이름판(이름 + `Lv.min–max`, 레벨 색 = 위험도) 또는 보스 이름판 + 12px 아래 보스 체력 막대(잔상·보호막·무적·격노·단계 보석·%) |
| 상단 2–5번 줄 | 보스바 제목 | 대체 알림 위치: 팩에 액션바 알림 줄(§11 `@toast<r>`)이 없거나 `toasts.position: top` 일 때만. 보스가 보이면 3번 줄부터 |
| 화면 오른쪽 | 개인 스코어보드 사이드바 | 퀘스트 추적기(제목 글리프 + 최대 5줄) 아래 파티 섹션(빈 줄 + `파티` 제목 + 파티원 줄). 점수 숫자 숨김(`NumberFormat.blank()`), 합쳐서 클라이언트 상한 15줄. 각 줄은 추정 폭 `tracker.max-width`(기본 188px) 안에서 말줄임하고 양쪽에 공백 여백을 둬, 긴 목표 줄이 사이드바를 화면 1/3로 넓히거나 오른쪽 가장자리에 붙어 잘려 보이지 않는다 |

그래픽 HUD 는 투명 보스바를 항상 띄워 둔다: 알림이 액션바에 있으면 3개(나침반, 이름판·보스, 보스 막대가 걸리는 빈 줄) — 바닐라·다른
플러그인의 실제 보스바는 4번째 줄(y 60)부터, 알림이 상단에 있으면 6개 — 7번째 줄(y 117)부터 그려진다.

## 2. 배치 규칙 (클라이언트 26.4, ART.md §13.1)

- **좌표계**: 모든 줄은 폭 0 컴포넌트다. 각 조각 앞에 `resona:space` 공백(U+F000+n 오른쪽, U+F800+n 왼쪽)으로 펜을 옮기고
  줄 끝에서 펜을 0 으로 되돌린다. 클라이언트는 폭 0 줄의 시작점을 화면 중앙 `W/2` 에 두므로 펜 좌표 = **화면 중앙 기준 상대 x**
  이고, 어떤 GUI 배율·창 크기에서도 중앙 정렬이 유지된다(핫바도 중앙 기준 ±91).
- **세로**: 액션바 줄 윗변 y = H − 72, 보스바 제목 줄 i 윗변 y = 3 + 19·i. 글리프 윗변 = 줄 윗변 + 7 − ascent. 세로 위치는 팩의
  폰트(ascent)가 정하고 코드는 가로 위치만 계산한다.
- **가로**: 글리프 전진폭 = `glyphs.json` width(= 오른쪽 불투명 열 + 2), 픽셀 폭 = width − 1. 숫자는 글리프마다 −2 간격
  (외곽선 겹침), 문자열 폭 = Σwidth − 2(n−1) − 1. 이름판·알림 문구는 화면 프레임워크의 Galmuri 줄 폰트
  `resona:screen/body_6` 으로 그리고 `screen_fonts.json` 전진폭 표로 정확히 잰다(한글 윗변 = 줄 윗변, 판 안쪽 행 3–10).
- **알림 줄**: 액션바 줄 r 은 상단 알림과 같은 그림을 위로 올린 변형이다. 어떤 글리프든 `@toast<r>` 변형 = 기본 ascent + 21 + 17·r
  (팩 선언 `variants: {toast0: {shift: -21}, toast1: {shift: -38}, toast2: {shift: -55}}`, ascent > height 는 빌드가 투명 행으로 채움).
  줄 0 부터 연속으로 아트·폰트가 다 있는 줄 수만큼 액션바에 쌓고(`/rpghud info`, 시작 로그 `notifications=action-bar x3`),
  하나도 없으면 상단 2–5번 줄에 그린다. 텍스트 HUD(팩 없음)는 상단 정보 보스바에 최신 알림을 보여 준다.
- **채움**: 1·2·4·8·16·32·64(보스·판 128) 런 글리프의 합. 런 n 의 다음 런 x = x + n, 끝 열(`*.edge`)은 마지막 픽셀 위(폭 ≥ 2).
  표시 픽셀은 "살아 있으면 0이 아니고, 가득 차지 않았으면 끝까지 차지 않는다".

| 그룹 / 폰트 | ascent | 높이 | 가로 위치(중앙 기준) |
|---|---|---|---|
| HP·MP 막대 `resona:hud` | −22 | 13 | HP 틀 x = −91(81px), 채움 x −78 부터 65px. MP 틀 x = +10, 채움은 x +77 에서 왼쪽으로 |
| 막대 숫자 `resona:hud_bar` (`@bar`) | −25 | 7 | HP 중심 −46, MP 중심 +46. `1,250/1,600` → 넓으면 작은 숫자 → `12.3K/20K` |
| 스킬 슬롯 `resona:hud` | 1 | 20 (키 탭 23) | 슬롯 x = −54 + 22·i (20px, 간격 2), 아이콘 x + 2, 키 탭 = 슬롯 x |
| 재사용 대기 초 `resona:hud_skill` (`@skill`) | −5 | 7 | 슬롯 중심 x + 10 |
| 상태 프레임 `resona:hud` | 13 | 10 | x = −54 부터 11px 간격, 버프와 디버프 사이 +3 |
| 상태 아이콘 `resona:icons_hud` (`icon.status.*@hud`) | 12 | 8 | 프레임 x + 1 |
| 중첩 수 `resona:hud_stack` (`@stack`) | 8 | 7 | 오른쪽 끝 = 프레임 x + 10 |
| 나침반 `resona:hud` | 10 | 15 | 틀 x = −80(161px), 표식 영역 −69…+69, 1° = 0.75px, 바늘 중앙 |
| 이름판·알림(상단 줄) `resona:hud` | 10 | 14 / 15 | 판: 끝 13px + 가운데 (문구 + 4·2) + 끝 13px 를 중앙 정렬. 알림: 왼쪽 14px + (아이콘 + 문구 + 3·2) + 오른쪽 6px |
| 액션바 알림 줄 r `resona:hud_toast<r>` (`@toast<r>`) | 31 + 17·r (31 / 48 / 65) | 15 | 띠 윗변 H−96−17·r(줄 0 = H−96…H−82, 상태 줄(H−78) 위 3px 틈). 가로는 상단 알림과 같은 띠 배치. 아이콘 `<icon>@toast<r>` |
| 액션바 알림 문구 `resona:screen/body_<t>` | t = −15 − 17·r (−15 / −32 / −49) | 9 | 한글 윗변 H−93−17·r = 띠 안쪽 행 3 (상단 알림과 같은 위치) |
| 보스 막대 `resona:hud` | −5 | 15 | 틀 x = −95(190px), 채움 x0 = −80 폭 160, 단계 보석 x0 + 160·t − 3 |
| 보스 % `resona:hud_boss` (`@boss`) | −9 | 7 | 채움 중앙 x0 + 80 |
| 문구 `resona:screen/body_6` (Galmuri 9) | — | 9 | 이름판·알림 안쪽 |

## 3. 바닐라 HUD 대체 (팩, ART.md §8)

- 완전 투명: `textures/gui/sprites/hud/heart/*`(탈것 하트 `vehicle_*` 제외), `hud/food_*`, `hud/armor_*`, `hud/air*`.
- 경험치 바 `hud/experience_bar_background`, `experience_bar_progress` 재디자인 — **계속 보인다**. HUD 가
  `setLevel(RPG 레벨)` / `setExp(진행도, 최대 0.999)` 로 채우고 바닐라 경험치 획득(`PlayerExpChangeEvent`)은 0 으로 막는다
  (`xp-bar.drive`). 값이 바뀔 때만 호출(`setExp` 는 매번 패킷을 보내므로).
- 보스바 `boss_bar/white_*` 배경·진행 투명 → HUD 제목 줄 전용. 다른 색은 실제 보스바(텍스트 HUD 의 보스 막대)용.

## 4. 갱신과 성능

- 작업 하나가 `timing.frame-ticks`(2틱)마다 모든 플레이어를 돈다. 줄마다 표시 정밀도(정수 HP, 막대 픽셀, 쿨다운 8단계, 나침반 픽셀,
  알림 버전)로 64비트 해시(`Sig`, FNV-1a)를 만들고, **해시가 바뀐 줄만 다시 만들어 보낸다**. 같은 패킷은 보내지 않는다.
- 예외: 액션바는 클라이언트가 약 3초 뒤 지우므로 마지막 내용을 `keepalive-ms`(1.5초)마다 다시 보낸다.
- 상태는 플레이어별 객체를 재사용(`BottomState`, `CompassFrame`)하고 줄 빌더는 같은 폰트·색 조각을 한 컴포넌트로 합친다.
- `/rpghud stats` 로 프레임 평균·최대 µs, 액션바·제목 줄 전송 수 확인.

## 5. 공개 API (`HudService`)

모든 메서드는 어느 스레드에서 불러도 된다(메인 스레드로 옮김). 표시 중이 아닌 플레이어에게는 아무 일도 하지 않는다.

| 메서드 | 설명 |
|---|---|
| `notify(Player, Component, Toast.Priority)` | 정보 알림. 스킬 바 위에 쌓임(최신이 아래). 3초, 최대 3개, 넘치면 대기열(최대 12, 8초 지나면 폐기) |
| `notify(Player, Toast)` | 종류·아이콘·키·시간 지정. 같은 `key` 는 보이는 알림을 바꾸고 시간을 다시 잰다 |
| `clearNotifications(Player)` | 알림·대기열 비우기 |
| `setTrackerLines(Player, List<Component>)` | 추적기 줄(최대 5). 빈 목록 = 사이드바 숨김 |
| `setTracker(Player, Component title, List<Component>)` / `clearTracker` | 제목 지정(null = `진행 중인 퀘스트`) |
| `setTrackerOverlay(Player, …)` / `clearTrackerOverlay` | 추적기 자리를 잠시 다른 줄(균열 피해 표시)로 바꾼다. 지우면 퀘스트 줄이 돌아온다 |
| `setPartyLines(Player, List<Component>)` / `clearPartyLines` | 사이드바 파티 섹션 줄(추적기 아래). 빈 목록 = 섹션 숨김. 추적기 숨김 설정과 독립, 15줄 상한에서는 퀘스트 줄이 먼저 줄음 |
| `setMarker(Player, id, MarkerKind, Location)` | 고정 위치 표식(같은 id 는 이동) |
| `trackEntity(Player, id, MarkerKind, Entity)` | 엔티티를 따라가는 표식(같은 월드일 때만) |
| `onBarsShown(Consumer<Player>)` / `removeBarsListener` | HUD 가 자기 보스바 줄을 (다시) 보인 직후 호출(메인 스레드). 자체 보스바를 쓰는 모듈은 여기서 숨겼다가 다시 보여 HUD 줄 아래를 지킨다 |
| `removeMarker` / `removeMarkers(prefix)` / `clearMarkers` / `markers` | 표식 관리. 캐릭터가 바뀌면 표식·추적기·알림이 지워진다 |
| `suppress(Player, reason, hidden)` | 연출·전체 화면 메뉴 동안 HUD 전체 숨김(이유별 독립) |
| `blank(Player, reason, on)` | HUD 대화창용(`hud_dialogue.md` §10): HUD 보스 바 3줄은 두고 제목만 비움, 액션바·추적기 숨김, 알림 시계 멈춤. 실제 보스 바 순서가 바뀌지 않는다 |
| `refresh(Player)` | 모든 줄 다시 보내기 |
| `usesGlyphHud(Player)` | 그래픽 HUD 사용 중인지 |
| `settings` / `saveSettings` | 계정 설정 `hud.settings` |
| `damageNumbers` / `setDamageNumbers` | 피해 숫자(`combat.settings` 의 `damageNumbers` 로 연결) |

`Toast.Kind`: `INFO`(청록 i), `QUEST`(주황 !), `LOOT`(보라 반짝임), `LEVEL`(초록 ^), `WARN`(빨강 ×), `ACHIEVE`(장미 왕관).
`Toast.Priority`: `LOW` < `NORMAL` < `HIGH` < `CRITICAL` — 자리가 없을 때 더 높은 우선순위가 가장 낮은 알림을 밀어낸다.
`MarkerKind`(그리는 순서): `PARTY` → `WAYPOINT` → `DANGER` → `QUEST`. 표시는 중요도 → 거리 순 최대 `compass.max-markers` 개,
리본 밖 표식은 쪽마다 가장 중요한 1개만 가장자리 화살표로.

자동 알림(HUD 가 직접 만든다)

| 출처 | 문구 | 병합 |
|---|---|---|
| 아이템 획득(`EntityPickupItemEvent`, RPG 아이템) | 장비 `+ 희귀 롱소드`(등급어·이름 = 등급 색), 그 외 `+ 메아리 가죽 ×5` | 같은 아이템 4초 안 합산 |
| 재화(`RpgActivityEvent` `CURRENCY_EARN`, reason `loot`) | `+120 골드` + `icon.currency.<id>` | 같은 재화 합산 |
| 스킬 실패(`SkillBarState.feedbackKey`) | `clazz.cast.*` 문구, `WARN`, 높음 | 키 `skill_feedback` |

우선순위: 일반·고급 `LOW`, 희귀 `NORMAL`, 영웅 `HIGH`, 전설·신화 `CRITICAL`.

## 6. 설정 데이터 `hud.settings` (계정)

```json
{"compact": false, "hideTracker": false, "scale": "NORMAL", "textMode": false}
```

`compact`: 지역 이름판은 진입 후 6초만, 나침반 옆 낮·밤 표시 숨김, 알림 최대 2개. `scale`: `NORMAL`(4×5 숫자) / `COMPACT`(3×5 숫자).
`textMode`: 팩이 있어도 텍스트 HUD. 피해 숫자는 combat 모듈 설정(`combat.settings.damageNumbers`)에 저장한다.

## 7. 명령

| 명령 | 설명 |
|---|---|
| `/화면설정` (`/hud`) | 설정 요약. 줄을 누르면 전환 |
| `/화면설정 간결\|compact`, `추적기\|tracker`, `피해숫자\|damage`, `숫자\|scale`, `텍스트\|text`, `초기화\|reset` | 각 설정 전환 |
| `/rpghud toast <player> <kind> <text>` | 시험 알림(MiniMessage) |
| `/rpghud tracker <player> set <a\|b\|c>` / `clear` | 시험 추적기 |
| `/rpghud marker <player> set <id> <kind>` / `clear` | 내 위치에 표식 |
| `/rpghud demo <player>` | 알림 3개 + 추적기 + 표식 3개(검수용) |
| `/rpghud info <player>` | 팩 상태·모드·설정·개수·연결 모듈 |
| `/rpghud glyphs` | HUD 가 찾았지만 팩에 없는 글리프 |
| `/rpghud stats [reset]` | 프레임 비용·전송 수 |

관리 명령 권한 `resona.admin`.

## 8. 설정 `modules/hud.yml`

| 키 | 기본 | 설명 |
|---|---|---|
| `render.mode` | `auto` | `auto`(팩 상태로 결정) / `glyph` / `text` |
| `render.assume-pack-loaded` | `true` | 팩 응답 전·팩을 보내지 않는 서버에서 그래픽 HUD |
| `render.spaces-in-glyph-fonts` | `false` | 팩의 HUD 폰트에 공백 provider 가 있을 때만 true(조각 수 감소) |
| `timing.frame-ticks` / `keepalive-ms` / `toast-ms` | 2 / 1500 / 3000 | 갱신 주기, 액션바 유지, 알림 시간 |
| `timing.low-pulse-ms`, `ready-flash-ms`, `trail-hold-ms`, `trail-decay-ms`, `compact-plate-ms`, `status-flash-ms`, `skill-poll-ticks` | 500, 500, 350, 550, 6000, 3000, 10 | 연출 시간 |
| `thresholds.low-health` / `low-mana` | 0.25 / 0.15 | 경고 비율 |
| `toasts.position` | `bottom` | `bottom`: 액션바(스킬 바 위, 아트가 있을 때) / `top`: 상단 알림 줄 |
| `toasts.bottom-text-tops` | `[-15, -32, -49]` | 액션바 알림 줄 0–2 의 문구 폰트 top(`resona:screen/body_<top>`) |
| `toasts.*` | 3 / 2 / 12 / 8000 / 220 / 4000 | 최대 표시, 간결 모드 최대, 대기열, 대기 수명, 문구 폭, 병합 시간 + `loot`/`currency`/`skill-feedback` 켜기 |
| `compass.*` | 0.75 / 15 / 11 / 6 / 8 / true | px/도, 눈금 간격, 안쪽 여백, 위·아래 기준 높이, 최대 표식, 낮·밤 |
| `text-font.face` / `top` | `body` / 6 | 판 안 문구 폰트 |
| `tracker.max-lines` / `tracker.max-width` / `team-sync-ticks` | 5 / 188 / 20 | 추적기 줄, 사이드바 줄 최대 추정 폭(px, 넘으면 말줄임 + 양쪽 공백 여백), 팀 동기화 주기 |
| `layout.*` | 아트 키트 치수 | 팩을 다시 그릴 때만 조정 |
| `xp-bar.drive` | `true` | 경험치 바 = RPG 레벨 |

잘못된 값은 경고 후 기본값.

## 9. 텍스트 HUD (팩 없음)

`PlayerResourcePackStatusEvent` 가 거절·실패면 그 플레이어는 텍스트 HUD 로 바뀐다(성공 시 그래픽). 그래픽 조각 일부가 팩에 없을 때도
그 그룹만 텍스트로 바뀐다(하단 막대가 없으면 하단 전체, 상단 틀·판·알림·보스·Galmuri 폰트 중 하나라도 없으면 상단 전체).

- 하단: `생명력 1,250/1,600 +200 보호막 │ 공명력 300/400 │ [1]화염구 [2]3 … │ 화상×3` (lang `hud.text.*`).
- 상단 1줄(WHITE 보스바): `북동 · 속삭이는 들판 Lv.1–12 · 목표 오른쪽 40m · 낮`, 알림이 있으면 그 알림(막대 = 남은 시간, 색 = 종류).
- 보스가 보이면 2번째 보스바(RED/PURPLE 격노/WHITE 무적, 진행도 = 체력): `메아리 군주 Lv.30 62% 2/3 단계`.
- 추적기 제목은 아이콘 없이.

## 10. 다른 모듈과의 연결

- **clazz**: `SkillService.setHudProvidesSkillBar(true)` → 클래스 모듈의 액션바 스킬 바와 시전 실패 액션바가 꺼지고 HUD 가 그린다.
  전투 태세 중에는 매 프레임 `getSkillBarState`, 밖에서는 `skill-poll-ticks` 마다(실패 안내용). 슬롯 상태: 빈 칸, 준비(쿨다운 끝 0.5초 강조),
  재사용 대기(8단계 + 초, 전역 쿨다운은 초 없이), 공명력 부족, 레벨 부족, 시전 중(시전 진행 8단계), 침묵·기절(전체 어둡게).
- **mob**: `MobService.bossBarHook(HudBossBars)` — 보스 상태가 HUD 1번 줄로 간다. 끄면(`disable`) `null` 로 되돌려 기본 보스바 복원.
- **combat**: `getActive(player)` — 아이콘 있는 효과만, 버프 → 디버프, 3초 이하 남으면 2Hz 점멸. `SHIELD` 효과의 잔량 = HP 막대 보호막.
- **zone**: `currentZone(player)`, `danger(level, zone)` 색. 표식은 HUD 자체 계산(북 = −z, `atan2(dx, −dz)`).
- **item / 재화**: §5 자동 알림.
- **HUD 대화창**(`hud.dialogue`, `hud_dialogue.md`): NPC 대화는 액션바 줄에 그리는 상자다. 대화 중에는 `blank` 로 HUD 를
  비우고 끝나면 되돌린다. 새 `PlayerInteractEvent` 처리기를 만드는 모듈은 `ignoreCancelled` 를 쓰지 않으면 첫 줄에
  `HudDialogues.talking(player)` 이면 반환한다(대화 중 클릭은 대화창이 받는다, `hud_dialogue.md` §7.3). 이동 속도 수정자는
  `ADD_VALUE` 를 쓰지 않는다(대화 이동 잠금이 샌다, §8).
- **스코어보드**: 추적기는 개인 스코어보드다. 메인 스코어보드 팀(드롭 아이템 발광 색 `resona_drop_*` 등)을 `team-sync-ticks` 마다 복사해
  발광 색·이름표 규칙이 유지된다. 메인 보드의 목표(objective)는 복사하지 않는다.

### 연동 후속 작업 (다른 모듈 소유)
- 아직 `sendActionBar` 를 직접 쓰는 곳: `zone`(ZoneTracker 진입 문구, WorldRules 경계·규칙 안내, WaystoneService), `item`(GroundDrops 줍기 거부).
  HUD 는 1.5초 안에 액션바를 덮으므로 이 문구가 짧게만 보인다 → `HudService.notify(player, Toast.of(Toast.Kind.WARN, …))` 로 옮겨야 한다.
- 퀘스트 모듈(미구현): `setTracker` + `setMarker(…, MarkerKind.QUEST, …)` + `QUEST` 알림. 파티 모듈: `trackEntity(…, PARTY, …)`.

## 11. 아트 요구 사항 (참조하는 모든 글리프)

현재 팩에 있음(ART.md §13.2, `tools/pack/gen/hud.py`):

- 막대: `hud.hp.frame`, `hud.hp.frame_low`, `hud.mp.frame`, `hud.mp.frame_low`, `hud.hp.fill_<1..64>`, `hud.hp.low_<1..64>`,
  `hud.hp.shield_<1..64>`, `hud.mp.fill_<1..64>`, `hud.bar.trail_<1..64>`, `hud.hp.edge`, `hud.hp.shield_edge`, `hud.mp.edge`
- 스킬: `hud.skill.slot`, `slot_active`, `slot_ready`, `slot_empty`, `glow_ready`, `no_mana`, `silenced`, `cooldown_1..8`, `key_1..6`
- 상태: `hud.status.frame_buff`, `frame_buff_flash`, `frame_debuff`, `frame_debuff_flash`, `icon.status.<id>@hud`(14종 전부 있음)
- 나침반: `hud.compass.frame`, `n`, `e`, `s`, `w`, `tick`, `tick_major`, `needle`, `above`, `below`, `edge_left`, `edge_right`,
  `quest`, `danger`, `waypoint`, `party`
- 판·알림: `hud.plate.left/right/mid_<1..128>`, `hud.plate_hostile.left/right/mid_<1..128>`,
  `hud.toast.left_<info|quest|loot|level|warn|achieve>`, `hud.toast.right`, `hud.toast.mid_<1..128>`
  + 액션바 알림 줄 변형 `@toast0/@toast1/@toast2`(ascent 31/48/65, `gen/hud.py` `TOAST_VARIANTS`),
  문구 폰트 `resona:screen/body_-15/-32/-49`, 재화 아이콘 변형 `icon.currency.<id>@toast0..2`
- 보스 전용 체력바: `hud.bossbar.<몹 id>.{f<0..39>l,f<0..39>r,frame_l,frame_r}`, 공용 `hud.bossbar.{empty_,shield_,veil<0..13>_}<1..128>`, `end_<1..3>`, `edge<0..2>_<0..9>`, `rim<0..2>_<0..9>`, `spray_<0..6>`, `tick`, `tick_spent`, `rage_l/r` (x −100 폭 200, 줄 위 +16..+22, 0.1초마다 한 장씩 흐른다; ART.md §13.2)
- 보스 공용(전용 틀이 없을 때): `hud.boss.frame`, `frame_enrage`, `fill_<1..128>`, `enrage_<1..128>`, `trail_<1..128>`, `shield_<1..128>`, `edge`, `enrage_edge`, `pip`, `pip_spent`
- 숫자: `hud.font.<c>` / `hud.small.<c>` + 변형 `@bar @skill @stack @boss` (c = `0-9 comma slash k m b dot percent plus minus colon x`, `hud.font.s`)
- 기타: `icon.ui.quest_in_progress`(추적기 제목), `icon.currency.<id>`(재화 알림)

**팩에 없음 — 아이콘 담당 작업 필요**

| 글리프 | 규격 | 없을 때 |
|---|---|---|
| `icon.skill.<skill id>` (스킬 76종 중 60종 — 체인리퍼·윈드댄서 16종만 있음, 시작 로그·`/rpghud glyphs` 에 개수) | 16×16, 폰트 `resona:hud` 계열, ascent −1(슬롯 x + 2 에 그림), 바닐라 아이템 `skill/<id>` 아이콘과 같은 그림 | 슬롯 틀·키·쿨다운만 보이고 아이콘 칸이 빈다(텍스트 HUD 는 이름 표시) |
| `hud.time.dawn`, `day`, `dusk`, `night` | 나침반 그룹(ascent 10, 높이 15), 폭 13 안팎, 나침반 틀 오른쪽 +2px | Galmuri 글자 `새벽/낮/황혼/밤` |
| (선택) HUD 폰트 안 공백 provider | `resona:hud*` 폰트에 U+F000/U+F800 공백 추가 | `resona:space` 폰트 사용(조각 수만 조금 많음) |

`/rpghud glyphs` 가 실제 누락 목록을 보여 준다.

## 12. 한계

- 액션바 알림(`@toast<r>` 변형 + 음수 top 줄 폰트, 팩에 포함)이 기본이다. 상단에는 나침반·이름판/보스·빈 줄 3줄만 남아
  바닐라·다른 플러그인 보스바는 4번째 줄부터 보인다. `toasts.position: top` 이거나 팩 변형이 빠지면 알림이 상단 2–5번 줄로
  돌아가 그 보스바가 7번째 줄까지 밀리고, 높이가 작은 창·큰 GUI 배율에서는 클라이언트가 화면 높이 1/3 아래 보스바를
  그리지 않아 아래쪽 알림 줄이 잘릴 수 있다(720p·배율 3: 0–3번 줄만 보임 → 알림 2개).
- 액션바 알림은 화면 왼쪽 아래 최근 채팅(최대 10줄, H−40 위)과 좁은 화면에서 일부 겹칠 수 있다.
- 사이드바 줄 폭은 서버 추정(한글 9px, 굵은 글자 +1 등)이라 실제 클라이언트 폭과 몇 px 다를 수 있다. 상한 188px는
  GUI 배율 4(스케일 폭 480)에서도 화면 40% 안쪽, 배율 2에서는 가장자리 여백이 남는 값이다.
- 추적기 개인 스코어보드는 메인 보드의 팀만 복사한다(목표·점수는 복사하지 않음).
- 표식·추적기·알림은 캐릭터 단위다(캐릭터 전환 시 지워지며 소유 모듈이 다시 설정).

## 13. 테스트 (`src/test/java/gg/resona/hud`)

실제 `glyphs.json`·`screen_fonts.json` 치수로 줄을 만들고 클라이언트처럼 펜을 다시 따라가 위치를 검사한다(`PackGlyphs`).

- `BottomLayoutTest`: 폭 0, HP/MP 틀이 핫바 양끝(±91)에 대칭, 채움 시작·방향, 숫자 중심 ±46, 큰 값 축약, 스킬 슬롯 x = −54 + 22·i,
  쿨다운 단계·초 위치, 공명력 부족·준비 강조, 상태 줄 간격·디버프 간격·중첩 수 위치, 저체력 점멸, 보호막 위치(가득 찬 막대에서는
  HP 끝을 덮어 보이게), 누락 아트 감지.
- `TopLayoutTest`: 나침반 틀 −80…80, 북쪽 정렬, 4° 회전 = 3px, 리본 안쪽 클리핑, 표식·위 화살표·가장자리 화살표, 시간 글자 대체,
  이름판 중앙 정렬·가운데 런 합 = 안쪽 폭·말줄임, 보스 틀·채움·단계 보석·%, 격노·무적, 알림 판·아이콘·중앙 정렬, 모든 알림 종류.
- `LayoutMathTest`: 줄 빌더(폭 0·재사용·조각 병합·바닥 나눗셈 정렬), 숫자 글리프 이름·폭·그린 폭, 숫자 형식·풀 표시 규칙,
  쿨다운 8단계·라벨, 방위·각도·리본 감싸기·맞춤, 눈금 종류, 낮·밤 구간, 채움 분해·그리기.
- `BottomToastTest`: 출하 팩의 `@toast<r>` 변형·줄 폰트로 액션바 알림 3줄이 열리는지와 합성 변형으로 배치 검사 — 줄 수(아트 + 폰트, 줄 0 부터 연속),
  `position: top`, 줄마다 중앙 정렬·가운데 런 합·최신이 줄 0, 줄 폰트 사용, 상단 알림과 같은 가로 배치, 아이콘 변형 없으면 생략, 해시 변화.
- `ChangeDetectionTest`: 같은 상태 = 같은 해시, 1픽셀 미만 변화 무시, 보이는 변화 감지, 태세 밖 슬롯 무시, 나침반 픽셀 단위·텍스트 모드 8방위,
  알림 스택(한도·대기열·우선순위 교체·키 병합·대기 폐기·한도 축소), 잔상, 설정 JSON 왕복.
- `HudLangKeysTest`: 코드가 쓰는 모든 `hud.*` 문구가 있고 색은 팔레트 태그만, 존댓말 어미 없음.
