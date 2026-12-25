# 균열 모듈 (`dungeon`)

패키지 `gg.resona.dungeon`. 절차 생성 시간제 그룹 던전 "공명 균열". 공허 인스턴스 월드, 방 그래프 생성과 블록 배치,
공세·엘리트·수호자 진행, 주간 변이, 균열 열쇠(키스톤) 단계, 보상, 시즌 순위표, 관문 메뉴를 맡는다.
의존: `mob`(적 생성), `item`(전리품), `combat`(피해·처치·부활), `zone`(관문 앵커·지역), `social`(파티), core(프로필·지갑·레벨·DB).
콘텐츠: `content/rifts`(테마), `content/rift_modifiers`(변이). 설정: `modules/dungeon.yml`. 메시지: `lang/ko_kr/dungeon.yml`.

```java
RiftService rifts = plugin.services().require(RiftService.class);
```

## 1. 흐름 한눈에

```
관문 NPC 자하({open: rift}) · 보라 장막 우클릭 · /균열  →  관문 메뉴(단계·테마 선택)
  → 파티 검사(1–5명, 관문 반경, 다른 균열 미소속, 캐릭터 로드) → 슬롯 확보
  → [비동기] 레이아웃 그래프 + 블록 계획 생성 → [메인] 청크 비동기 로드·티켓 → 틱당 예산으로 배치
  → 카운트다운(관문 곁 대기, 벗어나면 일행 제외 / 연 사람이 벗어나면 취소)
  → 입장: 시작 방 텔레포트, 보스 바 타이머, 귀환 위치(관문) 저장
  → 방 진입 → 문 봉인 → 공세(텔레그래프 1.5초) → 전멸 → 다음 공세 → 방 정리(문 개방)
  → 처치 점수로 공명 게이지 충전 → 100% → 수호자의 문 개방 → 수호자(페이즈 60%/30% 하수인)
  → 정화: 보상·열쇠·기록·순위·DUNGEON_CLEAR 이벤트 → 귀환 카운트다운(45초, 귀환석으로 즉시)
  → 닫힘: 텔레포트 아웃, 적 제거, 블록 배치 역순 제거(틱 예산) → 슬롯 재사용
```

## 2. 공개 API (`RiftService`)

| 메서드 | 설명 |
|---|---|
| `partyHook(RiftPartyHook)` | 파티 조회 교체. 기본: `social` 의 `PartyService`(온라인 파티원, 파티장만 개방) → 없으면 솔로. `null` = 기본 복귀 |
| `run(Player)` | 소속 균열 `RiftRunView`(id, theme, tier, state, elapsedMillis, limitMillis, meter 0..1, members, modifiers) |
| `inRift(Player)` / `runs()` | 소속 여부 / 진행 중 전체 |
| `keystone(PlayerSession)` | 캐릭터가 열 수 있는 최고 단계 |
| `season()` / `weeklyModifiers()` | 현재 시즌(`index`, `startMillis`, `endMillis`) / 이번 주 변이 id |
| `openGate(Player)` | 관문 메뉴 열기 |
| `open(Player, themeId?, tier)` | 메뉴 없이 개방(검사 동일) |
| `themes()` / `modifiers()` | 콘텐츠 id 목록 |

이벤트: 정화 시 보상을 받은 멤버마다 `RpgActivityEvent(Activity.DUNGEON_CLEAR, key = 테마 id, amount = 단계,
context = {time_seconds, party_size, timed, tier, rift})`. 기여 없는(AFK) 멤버에게는 발생하지 않는다.

액션: `ActionRegistry` 에 `rift`(인자 없음) — NPC 대화 `{open: rift}` 가 관문 메뉴를 연다.

## 3. 인스턴스 월드

- 월드 `<world.instance-prefix>_<world.suffix>`(기본 `resona_instance_rift`). 시작 시 폴더 삭제 후 재생성, 자동 저장 끔,
  공허 생성기(`VoidGenerator`, 바이옴 `THE_VOID`), 시야/시뮬레이션 거리 `world.view-distance`.
- 게임 규칙: 몹 자연 생성·순찰·상인 끔, 인벤토리 유지, 즉시 부활, 자연 회복 끔(전투 모듈이 회복 담당), 무작위 틱 0,
  불 번짐·덩굴 번짐·블록/몹 드롭·낙하 피해·PvP·습격·TNT 끔, 사망 메시지·위치 표시줄 끔.
- `isPersistentWorld` 가 거짓 → 프로필은 인스턴스 위치를 저장하지 않는다. 입장 때 캐릭터 `core.vanilla` 에 관문 위치를
  기록하므로 접속 종료·서버 충돌 후에도 관문에서 다시 시작한다.
- 슬롯: 1024 간격 격자(`per-row` 열), 슬롯 중심에 레이아웃 경계 중심을 맞춤(레이아웃 최대 900 미만 → 이웃과 겹치지 않음).
  상태 FREE → ACTIVE → CLEANING → FREE, 낮은 번호부터 재사용. 동시 최대 `world.max-instances`.
- 블록 쓰기(`BlockWriter`): 계획을 청크·높이 순으로 정렬, 필요한 청크를 `getChunkAtAsync` 로 먼저 로드하고 플러그인 청크 티켓을
  건 뒤 공유 예산(`build-blocks-per-tick`, `clear-blocks-per-tick`)으로 배치/제거. 물리 갱신 없음. 정리 후 티켓 해제.

## 4. 방 생성

### 4.1 그래프 (`LayoutGenerator`, 시드 결정적)
- 주 경로: 시작 → 전투 방 `combat_rooms` 개(사이사이 복도 `corridors` 개) → 수호자 방(막다른 끝).
- 곁가지: 전투 방에 엘리트 방(+ 그 뒤 보물 방), 다른 전투 방에 레버 방. 보물은 엘리트 뒤에만.
- 격자 위 자기 회피 보행(최대 64회 시도, 직진 가중 3 / 회전 2, 복도는 직진만), 실패 시 +x 직선 예비 배치.
- 배치: 열·행 띠 방식 — 같은 열의 가장 큰 방 기준 + `gap` 간격, 통로는 벽 사이 3칸 폭 직선.
- 테스트 보장: 연결(트리), 방·통로 겹침 없음, 통로 길이 ≥ gap, 복도 직선, 문 대칭, 시드 결정성, 경계 < 900.

| 방 | 내부 반폭 x/z | 높이 | 전투 | 내용 |
|---|---|---|---|---|
| 시작 `start` | 7/7 | 6 | ✗ | 방사형 문양 바닥, 뒷벽 단상 귀환석(로드스톤) + 조명 받침 2, 측벽 벤치, 부활 지점 4 |
| 전투 `combat` | 9/9(+1 무작위) | 8 | ✓ | 3×3 체크 바닥·고리 장식·문길, 기둥 4(계단 받침·모서리 반 블록·안쪽 횃대), 고리형 생성 지점 |
| 복도 `corridor` | 4/12 | 6 | ✓ | 러너 바닥·4칸마다 상감, 벽 까치발(거꾸로 계단), 칸마다 모서리 장식 |
| 보물 `treasure` | 6/6 | 6 | ✗ | 5×5 단상 위 상자(문 방향), 러그 고리, 조명 받침 4 |
| 레버 `puzzle` | 7/7 | 7 | ✗ | 타일 격자, 색 받침 4개 + 레버, 뒷벽에 정답 순서 색 띠(왼→오), 해제 시 중앙 상자 |
| 엘리트 `elite` | 9/9 | 9 | ✓ | 동심원 바닥, 2×2 모서리 교각 + 횃불, 문 없는 축에 화로 |
| 수호자 `boss` | 19/19 | 16 | ✓ | 바퀴살·고리 바닥, 반지름 4.5 단상, 반지름 15.5 기둥 8(안쪽 지름 30칸은 비어 있음), 모서리 화로 4, 긴 사슬 샹들리에 4. 폭이 4칸(`RiftRun.GUARDIAN_WIDTH`)을 넘는 보스는 그 폭까지 줄여서 부른다 |

### 4.2 공통 외피
벽 하단 띠·4줄 몰딩(높이 8 이상)·코니스, 천장, 모서리 기둥, 벽기둥(±2, 6, 10 …)과 교대 횃대(문 옆은 항상),
벽면 유리 패널(뒤에 조명 블록, 위아래 몰딩) 또는 문틀 장식, 문(문틀 ±2 기둥·상인방·문턱 강조, 열린 칸 3×4),
격자 샹들리에(높이별 사슬 1–3), 들보(벽기둥 선), 반폭 9 이상 방은 격자 천장(coffer), 드문 천장 장식.
통로: 5칸 폭, 4칸마다 갈빗대(기둥 벽·강조 바닥·몰딩 천장)와 교대 횃대.

### 4.3 테마 7종 (지역당 하나, 메뉴에서 선택 또는 무작위)

| id | 이름 | 지역 | 분위기 입자 |
|---|---|---|---|
| `meadow_ruins` | 들녘 폐허 | whispering_fields | firefly |
| `rusted_grove` | 녹슨 제재소 | rustwood | electric_spark |
| `glass_halls` | 유리 회랑 | glass_dunes | end_rod |
| `frozen_crypt` | 얼음 묘실 | hushed_tundra | snowflake |
| `ash_marsh` | 가라앉은 수문 | ashen_mire | ash |
| `void_cathedral` | 공허 성당 | hollow_deep | reverse_portal |
| `belfry` | 종루 지하 | fallen_belfry | white_ash |

## 5. 진행 규칙

- **개방**: 연 사람의 열쇠 이하 단계만(`KeystoneRules.selectable`, 상한 `keystone.cap`). 파티장만. 전원 관문 반경
  `gate.radius` 이내, 캐릭터 로드, 생존, 다른 균열 미소속. 몹 레벨 = 파티 최고 레벨(1–100).
- **스케일**: 적 체력 `1.08^(단계-1) × (1 + health-per-member × (인원-1)) × 변이`, 공격력 `1.08^(단계-1) × 변이`,
  수호자는 체력에 `boss-health-per-member` 몫 추가.
- **공세**(`WavePlanner`): 전투 방 `waves.waves` 회(`extra-wave-tier` 부터 +1), 마지막 공세에 엘리트. 복도 1회 + 엘리트.
  엘리트 방: 우두머리(`champion-tier` 부터 챔피언) + 엘리트 + 일반. 공세마다 일반 2–3종 섞음. 인원당 `per-member` 증가,
  공세당 상한 `max-per-wave`. 모든 전투 방에 엘리트가 나온다.
- **공명 게이지**: 일반 1, 엘리트 5, 챔피언 12 점. 목표 = 계획 점수 × `meter-fraction`(80%). 레버 해제 +`puzzle-bonus`.
  보스 방 외 모든 전투 방을 정리하면 게이지가 모자라도 문이 열린다(분열 분신·리셋 손실 보정).
- **방 리셋**: 진행 중인 방을 `room-reset` 초 비우면 적 퇴장·문 개방, 남은 적은 대기열로 → 다시 들어가면 같은 적.
  점수·전리품 농사 불가.
- **수호자**: 테마 `guardians` 가중 추첨(시드 고정). 테마마다 자기 균열 수호자(`content/mobs/12_rift_guardians.yml`, 가중치 4)가
  앞서고 그 지역 보스 2, 이웃 지역 보스 1, 어느 테마에나 나오는 장막 자락 1(`BundledContentTest.everyThemeHasItsOwnRiftGuardian`). 60%/30% 체력에 하수인 공세(하수인은 잡몹 전리품 없음 — 전멸·리셋으로
  반복 소환해 농사 불가). 처치 없이 사라지면 3초 뒤 재소환.
  보스 바·리시는 몹 모듈 담당.
- **시간**: 제한 = `time-base + time-per-room × 전투 방 수`. 사망 시 +`death-penalty` 초(시작 방 부활).
  초과해도 계속되며 `overtime-cap` 초를 더 넘기면 붕괴(실패, 아직 남아 있는 연 사람 열쇠 -1 — 이미 이탈해 깎인 경우 중복 없음).
  남은 시간 절반·4분의 1·1분, 시간 초과 순간에 HUD 알림(`rift.time` 키)과 초과 시 채팅 안내 — 보스 바가 HUD 줄에 밀려
  보이지 않는 화면에서도 시간을 알 수 있다.
- **열쇠**: 제한 시간 내 정화 → 남은 비율 ≥40% +3, ≥20% +2, 그 외 +1, `max(현재, min(상한, 단계+상승))` — 보상 대상 전원.
  시간 초과 정화 → 보상 절반·연 사람만 열쇠 -1(단계 ≥ 자기 열쇠일 때). 진행 중 이탈·포기·복귀 시간 초과 → 연 사람 -1.
  오프라인 캐릭터의 열쇠 변경은 다음 캐릭터 로드 때 적용.
- **레버 방**: 정답 순서대로 당기면 해제. 이미 당긴 레버를 다시 눌러도(길게 누름·두 번 클릭) 틀린 것으로 치지 않는다.
- **외부인**: 균열 소속이 아닌 플레이어가 인스턴스 월드에 들어오면(관리자 `resona.admin` 제외) 다음 틱에 스폰으로 보낸다.
- **접속 종료**: 진행 중이면 `disconnect-grace`(180초) 안에 같은 캐릭터로 돌아오면 시작 방으로 복귀. 다른 캐릭터로 접속,
  캐릭터 전환, 다른 수단으로 인스턴스 월드 이탈 = 포기. 카운트다운 중 종료 = 일행 제외.
- **AFK 규칙**(2인 이상): 파티 피해의 `afk-damage-share`(5%) 미만 + 받은 피해 0 + 기술 사용 `afk-skill-casts` 미만이면 보상 없음.
  잡몹 전리품은 처치 기여자 또는 `activity-window` 초 안에 활동한 40블록 이내 멤버에게만.
- **보상**(멤버별 개인): 균열 결정·공명 파편(지갑), `rift_guardian`(초과 시 `overtime-table`) 개인 추첨 → 인벤토리(넘치면 우편),
  경험치 `mobXp(몹 레벨, BOSS) × (1 + clear-xp-per-tier × (단계-1))`(초과 시 절반), 보물·레버 상자 개인 1회
  (보물 상자는 지키는 엘리트 방을 정리해야 열림, 레버 방은 해제 후), 잡몹 전리품은 소유권 있는 개인 드롭.
  균열 전리품(수호자·상자·잡몹)은 단계마다 아이템 발견 +3%(최대 +75%, `RiftScaling.itemFindBonus`)를 더해 굴려 높은 단계일수록
  희귀 이상 확률이 오른다(GDD §11). 아이템 레벨: 레벨 + min(5, (단계-1)/3) (최대 100),
  레벨 100이 `ascend-threshold` 초과 단계를 깨면 승천 100 + 2×(단계-임계), 최대 `max-item-level`(150).
- **변이**: 매주 `modifiers.count` 개, 시즌 번호·`salt` 로 결정(모든 서버 동일). `force` 로 고정 가능, 상호 배제 존중.

| id | 이름 | 효과 |
|---|---|---|
| `fire_zones` | 화염 지대 | 9초마다 방 안 플레이어 발밑 반경 2.5 불길(1.5초 예고, 6초 지속, 초당 최대 생명력 5% 화염) |
| `splitting` | 분열 | 일반 적 60% 가 `splitting` 접사(분신은 게이지 미충전) |
| `iron_skin` | 강철 피부 | 적이 받는 피해 ×0.8 |
| `haste` | 가속 | 적 이동 속도 +25% |
| `cursed_healing` | 저주받은 회복 | 플레이어 치유량·생명력 재생 ×0.5 |
| `frenzy` | 광란 | 적 공격력 ×1.2, 체력 ×0.9 |
| `bloodthirst` | 피의 갈증 | 일반 적 40% 가 `vampiric` |
| `thorns` | 가시 껍질 | 일반 적 30% 가 `reflect` |

## 6. 콘텐츠 형식

### `content/rifts/*.yml`
```yaml
meadow_ruins:
  name: "들녘 폐허"          # MiniMessage
  zone: whispering_fields     # 지역 id (아이콘 대체·검증)
  color: success              # 팔레트 이름
  weight: 10                  # 무작위 선택 가중치
  ambient: firefly            # 데이터 없는 입자, 생략 가능
  description: ["<c:muted>…</c:muted>"]
  mobs:
    normal: [id, …]           # 3개 이상, 일반 등급
    elite: [id, …]            # 1개 이상
    guardians: {boss_id: 3}   # 또는 목록(가중치 1). 보스 등급 권장
  style:
    beam_axis: true           # 들보에 axis 상태
    floor: ["stone_bricks:6", "mossy_stone_bricks:3"]   # "블록[상태]:가중치"
    …
```
역할(필수): `floor floor_alt floor_accent floor_inlay wall wall_base wall_trim pillar pillar_base pillar_cap stairs slab ceiling
beam light_hanging light_chain light_wall light_block brazier seal boss_seal door_frame`.
선택: `wall_panel panel_light deco_corner deco_floor deco_ceiling rug puzzle(정확히 4색) exit chest`.
방향 역할(`stairs slab light_wall seal boss_seal chest`)은 상태 없이 적는다(코드가 facing/half/type 부여).
`seal`/`boss_seal` 이 `_bars`·`_pane` 이면 벽 방향 연결 상태를 붙인다.
수호자 방은 보이지 않는 `light` 블록(높이 3, 2칸 간격, 반지름 17)으로 싸우는 바닥을 고르게 밝힌다(`RiftBuilderTest.guardianArenaIsLit`: 단상 11, 둘레 10 이상).

### `content/rift_modifiers/*.yml`
```yaml
fire_zones:
  name: "화염 지대"
  color: fire
  icon: gui/rift/modifier/fire_zones   # 생략 시 이 값
  fallback: blaze_powder                # 모델 없을 때 아이템
  weight: 10                            # 0 = force 로만
  excludes: [other_id]
  description: ["…"]
  effects:
    - {type: fire_zones, interval: 9, telegraph: 1.5, duration: 6, radius: 2.5, damage: 0.05}
```
효과: `mob_health|mob_damage|mob_damage_taken {multiplier (0,10]}`, `mob_speed {bonus (0,2]}`,
`mob_affix {affix, chance (0,1]}`, `player_healing {multiplier [0.1,2]}`, `fire_zones {…}`.

### 교차 검증 (`RiftValidator`, 콘텐츠 로드마다)
몹 id 존재·순간이동/벽 통과형(엔더맨·팬텀·벡스·셜커·가스트 등) 금지·수호자 보스 등급(경고), 지역 id, 입자,
몹 접사 id, 설정의 전리품 테이블 6개, `force` 변이 id, 그리고 테마마다 시드 1·2 를 실제로 지어 모든 블록 문자열을
`Bukkit.createBlockData` 로 검사(런타임 배치용 레버·상자·봉인 상태 포함).

## 7. 설정 `modules/dungeon.yml`
`world`(suffix, spacing, per-row, base-y, max-instances, build/clear-blocks-per-tick, view-distance),
`gate`(radius, countdown, veil-radius, command-radius), `run`(time-base, time-per-room, overtime-cap, exit-countdown,
death-penalty, disconnect-grace, room-reset, meter-fraction, puzzle-bonus, layout{…}), `scaling`, `waves`,
`keystone`(cap, ascend-threshold, max-item-level), `rewards`(결정·파편·경험치, 테이블, afk, activity-window),
`modifiers`(count, salt, force), `season`(zone, day, time — 기본 Asia/Seoul 월요일 06:00), `leaderboard`(size, broadcast-top, cache-seconds).
`/rpg reload` 로 다시 읽는다(인스턴스 수 변경은 진행 중 균열이 모두 닫힌 뒤 반영).

## 8. 저장

- 캐릭터 데이터 `dungeon.progress`(`RiftProgress`): keystone, clears, timedClears, bestTier/bestTimeMillis,
  season/seasonBestTier/seasonBestTimeMillis, lastTheme.
- DB(`migrate("dungeon")`):
  - `resona_rift_best`(PK season, class_id, character_id): 직업 순위 — 캐릭터별 시즌 최고(높은 단계 → 빠른 시간).
  - `resona_rift_runs`: 시간 내 정화 기록 전부(인원별 순위, 멤버·직업·변이·테마).
  - `resona_rift_seasons`: 시즌 번호·기간·변이 보관. 시즌은 번호로 분리되어 지난 시즌 순위를 메뉴에서 열람.
- 진행 중 균열 자체는 저장하지 않는다(서버 종료 시 전원 관문으로, 열쇠 변화 없음).

## 9. 명령

| 명령 | 설명 |
|---|---|
| `/균열` (`/rift`) | 관문 근처(`command-radius`)면 관문 메뉴, 균열 안이면 현황 |
| `/균열 포기` | 귀환 확인 화면(진행 중이면 포기) |
| `/균열 순위` | 시즌 순위표 |
| `/균열 정보` | 열쇠·시즌·이번 주 변이 |
| `/피해기록` (`/damage`) | 마지막 균열·보스의 피해 기록 화면 |
| `/rpgrift list` (`/rrift`) | 인스턴스 목록·슬롯 상태 |
| `/rpgrift end <id>` | 보상 없이 종료 |
| `/rpgrift start <theme\|random> <tier>` | 관문·열쇠·카운트다운 없이 내 파티로 개방 |
| `/rpgrift keystone <player> <tier>` | 열쇠 설정 |
| `/rpgrift test [seed]` | 모든 테마 생성·블록 검증·크기 보고 |
| `/rpgrift room [index]` | 내 균열의 방 목록 / 문 없는 벽 쪽 시점으로 이동(점검·스크린샷) |
| `/rpgrift season` / `modifiers` | 시즌·초기화 / 주간 변이와 전체 풀 |
| `/rpgrift damage` | 가짜 5인 기록으로 실시간 표시와 결과 화면 보기(점검·스크린샷) |

### 피해 기록 (`FightRecords`, `DamageLog`)

- 균열 진행 중: 사이드바 추적기 자리에 파티원별 초당 피해와 비율. 방과 수호자는 따로 집계하고, 수호자가 나오면 수호자 구간으로 바뀐다.
- 클리어 뒤 결과 화면이 자동으로 열린다(전체·방·수호자 탭, 막대에 커서를 올리면 최대 한 방·적중·받은 피해). 채팅의 `피해 기록 [열기]` 로도 열린다.
- 균열 밖 보스는 처치 뒤 채팅 줄만 나온다. 기록은 플레이어마다 마지막 하나, 저장하지 않는다.

## 10. 메뉴

### 관문 메뉴 (`menu.bg.rift`, 6줄)
```
행0  2 변이 · 4 시즌 · 6 변이 (3개 이상이면 2·3·5·6)
행1  10 −5 · 11 −1 · 13 단계 · 15 +1 · 16 +5
행2  18 무작위 · 19–26 테마 (8종 초과 시 26 = 다음 쪽)
행3  29–33 파티원
행4  38 나의 기록 · 42 순위표
행5  45 닫기 · 49 균열 열기 · 53 안내
```
### 순위표 (`menu.bg.rift_leaderboard`, 6줄)
```
행0      직업 탭 1·2·3·5·6·7 / 인원 탭 2–6
행1–4    순위 28칸 (10–16, 19–25, 28–34, 37–43)
행5      45 뒤로 · 46 직업별 · 47 인원별 · 48 이전 시즌 · 49 나의 기록 · 50 다음 시즌 · 53 안내
```
배경 글리프가 없으면 `menu.bg.generic_6` 으로 대체. 귀환 확인은 `ConfirmScreen`(INVENTORY 프레임).

## 11. Art requirements (아트 요구 사항)

### 11.1 글리프 (신규)
| 글리프 | 크기(px) | 설명 |
|---|---|---|
| `menu.bg.rift` | 177×221 (6줄 컨테이너, `menu.bg.generic_6` 과 같은 규격·정렬) | 관문 메뉴 배경. 어두운 자수정빛 석판 위 균열 틈. 행0: 2·6 칸 둥근 변이 메달 소켓, 4 칸 모래시계 소켓. 행1: 13 칸 큰 다이아몬드 단계 소켓(금 테), 10·11 / 15·16 칸 좌우 화살 눈금 홈. 행2: 18–26 칸 아홉 개 아치형 테마 창(18 은 보라 소용돌이 테두리). 행3: 29–33 칸 받침대 다섯 개. 행4: 38·42 칸 명판. 행5: 49 칸 빛나는 균열 문 단추 테두리, 45·53 칸 작은 원형 단추. 슬롯 밖 여백에 미세한 보라 결정 장식. 제목은 왼쪽 위 8px 들여 흰 글씨 위에 겹치므로 상단 띠(13px)는 어둡게 |
| `menu.bg.rift_leaderboard` | 177×221 | 순위표 배경. 행0 탭 띠(1–7 칸 홈), 행1–4 의 7×4 명판 격자(10·11·12 칸은 금·은·동 테두리로 강조), 좌우 여백에 월계수 기둥, 행5 내비 띠(46·47 탭 홈, 48·50 화살 홈, 49 명판) |

기존 사용: `icon.currency.rift_crystal`(9×8, 보상 줄), `menu.bg.generic_6`(대체).

### 11.2 아이템 모델 (신규, 16×16, `resona:` 네임스페이스)
| 모델 | 설명 | 없을 때 |
|---|---|---|
| `gui/rift/modifier/fire_zones` | 갈라진 바닥 타일 위로 솟는 주황 불꽃 | `BLAZE_POWDER` |
| `gui/rift/modifier/splitting` | 둘로 갈라지는 초록 점액 덩어리 | `SLIME_BALL` |
| `gui/rift/modifier/iron_skin` | 리벳 박힌 강철 판 방패 조각 | 콘텐츠 `fallback` |
| `gui/rift/modifier/haste` | 속도선이 뒤로 끌리는 날개 장화 | 콘텐츠 `fallback` |
| `gui/rift/modifier/cursed_healing` | 보라 가시가 감긴 금 간 하트 | 콘텐츠 `fallback` |
| `gui/rift/modifier/frenzy` | 붉은 할퀸 자국 세 줄 | 콘텐츠 `fallback` |
| `gui/rift/modifier/bloodthirst` | 송곳니에서 떨어지는 핏방울 | 콘텐츠 `fallback` |
| `gui/rift/modifier/thorns` | 가시 돋친 나무껍질 조각 | 콘텐츠 `fallback` |
| `gui/rift/theme/meadow_ruins` | 이끼 낀 아치와 반딧불 | `gui/zone/whispering_fields` → 테마 대표 블록 |
| `gui/rift/theme/rusted_grove` | 녹슨 톱니와 불꽃 | `gui/zone/rustwood` → 〃 |
| `gui/rift/theme/glass_halls` | 빛이 비치는 유리 회랑 아치 | `gui/zone/glass_dunes` → 〃 |
| `gui/rift/theme/frozen_crypt` | 얼음 덮인 석관 | `gui/zone/hushed_tundra` → 〃 |
| `gui/rift/theme/ash_marsh` | 재 덮인 수문 바퀴 | `gui/zone/ashen_mire` → 〃 |
| `gui/rift/theme/void_cathedral` | 보랏빛 장미창 | `gui/zone/hollow_deep` → 〃 |
| `gui/rift/theme/belfry` | 금 간 청동 종 | `gui/zone/fallen_belfry` → 〃 |
| `gui/rift/theme/random` | 물음표 모양으로 소용돌이치는 보라 균열 | `ENDER_EYE` |
| `gui/rift/keystone` | 보라 결정이 박힌 열쇠돌(단계 수가 개수로 겹쳐 보임) | `ECHO_SHARD` |
| `gui/rift/season` | 균열 결정이 든 모래시계 | `gui/feature/season` → `CLOCK` |
| `gui/rift/leaderboard` | 월계수 두른 3단 시상대 | `gui/feature/season` → `GOLDEN_HELMET` |
| `gui/rift/record` | 결정 걸쇠가 달린 기록 책 | `gui/feature/journal` → `WRITABLE_BOOK` |
| `gui/rift/start` | 열리는 균열 문(세로 틈 + 빛) | `gui/confirm` → `END_CRYSTAL` |
| `gui/rift/rank_1` / `rank_2` / `rank_3` | 금·은·동 월계 메달(숫자 1·2·3) | `GOLD_BLOCK` / `IRON_BLOCK` / `COPPER_BLOCK` |
| `gui/rift/rank` | 무늬 없는 돌 명판 | `PAPER` |
| `gui/rift/party_1` … `party_5` | 사람 실루엣 1–5개 | `gui/feature/party` → 염료 |
| `gui/arrow_up_disabled` / `gui/arrow_down_disabled` | 회색 위/아래 화살(비활성) | `GRAY_DYE` |

기존 사용: `gui/arrow_up`, `gui/arrow_down`, `gui/arrow_next`, `gui/arrow_prev`, `gui/back`, `gui/close`, `gui/info`,
`gui/confirm`, `gui/class/<id>`, `gui/feature/party`, `gui/feature/character`, `gui/feature/season`, `gui/feature/journal`,
`gui/zone/<zone>`. 모델 존재 여부는 시작 시 팩 zip 에서 읽는다(`RiftIcons`) — 추가되면 코드 변경 없이 반영.

### 11.3 3D 월드
던전 방은 전부 바닐라 블록으로 절차 생성(테마 팔레트) — 리소스 팩 모델·텍스처 불필요. 사운드·입자도 바닐라.

## 12. 테스트 (`src/test/java/gg/resona/dungeon/`)
- `LayoutGeneratorTest`: 5개 사양 × 300 시드 — 방 수·종류, 연결(트리)·문 대칭·통로 1:1, 방/통로 겹침 없음, 통로 길이,
  복도 직선, 문 폭, 시드 결정성·다양성, 슬롯 크기, 예비 배치 빈도.
- `RiftBuilderTest`: 7 테마 × 6 시드 — 문 개구부 3×4 공기, 생성 지점 내부·빈 칸·머리 공간, 귀환석·상자·레버 배치,
  레버 순서 순열, 블록 범위, 결정성, 좌표 패킹.
- `LogicTest`: 단계 스케일, 보상 아이템 레벨(승천 포함), 결정·시간, 열쇠 선택·상승·하락, 슬롯 할당·재사용·오류,
  슬롯 원점, 주간 시즌 경계, 변이 추첨(결정성·배제·가중치 0·force), 공세 계획.
- `BundledContentTest`: 번들 콘텐츠 0 이슈, 필수 변이 5종, 지역당 테마 1, 몹 풀(존재·지상형·등급), 접사·입자, 팔레트 블록.
- `LangKeysTest`: 코드의 모든 `dungeon.*` 키 존재, 팔레트 색만, 어투.

## 13. 한계
- 치유 이벤트가 없어 AFK 규칙의 "치유" 는 기술 사용 횟수로 근사한다.
- 저주받은 회복은 `HEALING_PERCENT`·`HEALTH_REGEN` 스탯으로 적용 — 전투 모듈의 고정 기본 재생(최대 생명력 1%)은 줄지 않는다.
- 진행 중인 균열은 서버 재시작을 넘어 보존되지 않는다(전원 관문 복귀, 보상·열쇠 변화 없음).
- 오프라인 캐릭터의 열쇠 하락 대기열은 메모리에만 있다(재시작 전 로그인 시 적용).
- 메뉴 배경·아이콘 아트는 11장 목록대로 미제작 — 바닐라 대체 아이콘으로 동작한다.
- 시간 보스 바는 HUD 투명 보스바 줄 다음에 그려진다(HUD 가 다시 보일 때 `onBarsShown` 으로 아래로 재배치). 알림이 상단에 있는
  그래픽 HUD(투명 줄 6개)에서는 클라이언트가 화면 높이 1/3 아래 보스바를 그리지 않아 1280×720 GUI 2 등에서 시간 바가 보이지 않는다
  (실기 확인). 시간 경고 알림·`/균열` 현황으로 보완하며, 근본 해결은 HUD 모듈의 목표/타이머 줄 API 가 필요하다.
