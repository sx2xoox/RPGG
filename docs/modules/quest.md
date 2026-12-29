# 퀘스트 모듈 (`quest`)

메인 스토리, 서브 퀘스트, 안내 퀘스트, 일일·주간 의뢰를 맡는다. 퀘스트 일지, 의뢰 게시판, HUD 추적기와 나침반 표시,
NPC 머리 위 퀘스트 표식, 대화창 안의 퀘스트 장면까지 이 모듈이 그린다.

- 패키지: `gg.resona.quest` (모듈 순서: `npc` 다음, `profession` 앞)
- 콘텐츠: `content/quests/*.yml`, `content/bounties/*.yml`
- 신규 NPC: `content/npcs/quest_npcs.yml`, 대화 `content/dialogues/quest_npcs.yml`
- 문자열: `lang/ko_kr/quest.yml` / 설정: `modules/quest.yml`
- 캐릭터 데이터: `quest.progress` (`QuestData`)
- 이후 장 개요: [`quest_chapters.md`](quest_chapters.md)

## 1. 핵심 개념

### 진행은 활동 이벤트로만
목표 진행은 `RpgActivityEvent` 하나로만 들어온다. 퀘스트 모듈은 전투, 아이템, 지역 모듈을 직접 들여다보지 않는다.
새 시스템이 퀘스트에 잡히게 하려면 그 시스템이 활동 이벤트를 쏘면 된다.

| 목표 `type` | 활동 | 키(`id`) | 쏘는 곳 |
|---|---|---|---|
| `kill` | KILL | 몹 id | mob (`KillRewards`, 기여한 플레이어마다) · ctx `rank` `zone` `tag` |
| `collect` | COLLECT | 아이템 id | item·npc·profession · ctx `source` |
| `talk` | TALK | NPC id | npc (`DialogueRunner`) · 퀘스트 장면이 끝날 때 ctx `quest_scene` |
| `reach` | REACH | 지역 id 또는 `poi:<id>` | zone |
| `interact` | INTERACT | `waystone:<id>` | zone (공명 신전) |
| `craft` | CRAFT | 레시피 id | profession |
| `gather` | GATHER | 채집 노드 id / 낚시 테이블 id | profession |
| `dungeon_clear` | DUNGEON_CLEAR | 던전 id · ctx `tier` | 아직 없음 (dungeon 모듈) |
| `level_up` | LEVEL_UP | 없음 · amount = 새 레벨 | clazz |
| `enhance` | ENHANCE | 아이템 id · amount = 강화 단계 · ctx `success` | item |
| `skill_cast` | SKILL_CAST | 스킬 id | clazz |

KILL 이벤트의 ctx `zone`은 스폰 그룹에 적힌 문자열이라 별칭(`fields`)일 수 있다. 엔진이 `ZoneService.canonical`로
정식 id로 바꾼 뒤 비교하므로 콘텐츠에는 정식 id(`whispering_fields`)만 쓴다. 검증기가 별칭을 오류로 잡는다.

### 퀘스트 종류

| `type` | 일지 탭 | 반복 | 비고 |
|---|---|---|---|
| `main` | 메인 | 불가 | `chapter` 필수 |
| `tutorial` | 메인 | 불가 | 기본으로 포기 불가 |
| `side` | 서브 | `repeat` 로 지정 | |
| `daily_bounty` / `weekly_bounty` | 의뢰 | 기간마다 게시판이 새로 냄 | `content/bounties` 에서만 만든다 |

### 상태 (`QuestState`, npc 모듈의 훅 타입)
`LOCKED`(조건 미충족) → `AVAILABLE` → `ACTIVE` → `READY`(목표 완료, 보고 대기) → `COMPLETED`.
진행 중 한도(25개)만 걸린 퀘스트는 `AVAILABLE` 로 보이고, 수락할 때 한도 안내가 나간다.

### 단계와 목표
- 퀘스트는 단계(최대 12) 목록이고, 단계마다 목표(최대 6)가 있다. 단계의 목표를 모두 끝내야 다음 단계로 간다.
- `ordered: true` 단계는 앞 목표가 끝나야 뒤 목표가 진행된다(추적기에 "이전 목표 먼저"로 표시).
- `collect` 기본 모드는 `inventory`: 가방에 든 수를 센다. 주기 스캔(`scan-ticks`)과 줍기 이벤트 때 다시 센다.
  `consume: true` 이면 보고할 때 그만큼 가져간다. `mode: picked` 는 수락 후 주운 수만 센다.
- `level_up` 은 수락 시점에 이미 그 레벨이면 바로 완료된다.
- `kill` 의 `chance` 는 처치 하나가 목표에 잡힐 확률이다("도적 몸을 뒤져 장부 찾기" 같은 수색 목표).
- `talk` 에 `scene` 이 있으면, 그 NPC와 대화할 때 퀘스트 장면이 대화 선택지로 붙고 장면을 끝까지 봐야 완료된다.
  `scene` 이 없으면 그 NPC와 평범하게 대화만 해도 완료된다.

### 보고 순서 (`RewardPlan`)
`CONSUME → COMMIT → GOLD → TOKENS → ITEMS → CHOICE → XP → REPUTATION → TITLES → FLAGS → EVENT`

- 가져갈 물품이 모자라면 아무것도 지급하지 않는다(`MISSING_ITEMS`).
- 완료 기록(COMMIT)을 지급보다 먼저 남긴다. 레벨 업 화면이나 자동 수락 퀘스트가 반응할 때 이 퀘스트는 이미 끝난 상태다.
- 화폐와 아이템을 경험치보다 먼저 준다(레벨 업으로 가방·착용 조건이 바뀌기 전에).
- 플래그는 마지막에 세워, 그 플래그를 읽는 대화 조건이 끝난 상태를 본다.
- 끝으로 `QUEST_COMPLETE` 활동(키 = 퀘스트 id, ctx `type` `chapter`)을 쏜다. 업적, 시즌 여정이 이것을 듣는다.
- 한 단계가 예외로 실패해도 나머지 단계는 지급하고 SEVERE 로그를 남긴다.
- 보상 장비는 COMMIT 전에 굴려 둔다. 일지·보상 선택 화면이 보여 준 바로 그 아이템이 나온다. 묶음 크기보다 많은 소모품은 여러 묶음으로 준다.
- 가방이 꽉 차면 남는 아이템은 `ItemService.give` 규칙대로 우편(넘침 처리기가 있을 때) 또는 발밑으로 간다.

### 의뢰
- 게시판 NPC(기본 `nuri`)의 `{open: bounty_board}` 행동으로 연다. 일일 3개, 주간 3개.
- 초기화: Asia/Seoul 06:00, 주간은 월요일 06:00. 기간 id = 초기화가 일어난 날짜의 epoch day라 서버, 재시작과 무관하게 같다.
- 후보는 플레이어 레벨이 `levels` 범위에 드는 항목. 가중치 추첨, 한 번에 같은 `group` 은 하나만(후보가 모자랄 때만 겹침).
  시드 = (캐릭터, 기간, 종류, 다시 뽑은 횟수)라 게시판을 몇 번 열어도 같은 목록이다.
- 다시 뽑기: 일일 게시판만, 하루 1회, 골드 `200 + 20 × 레벨`. 받은 의뢰와 끝낸 의뢰는 남기고 나머지만 바꾼다.
- 기간이 지나면 받지 않은 의뢰는 사라지고, 진행 중 의뢰는 실패 처리(`bounty_expired` 토스트).
- 보상: 골드·경험치·의뢰 증표(`bounty_token`)는 항목에 없으면 설정 기본값을 받을 때 레벨로 계산한다(경험치 기본: 일일 그 레벨 요구량의 3%, 주간 12%, 100레벨은 99레벨 요구량 기준 — `docs/BALANCE.md` 성장 속도). 평판은 지역 세력.

### 파티 공유 (`PartyShare`)
같은 틱에 들어온 처치 기여를 모아, 그 몹에 직접 기여가 없는 근처 파티원(`party-share.radius`, 같은 월드)에게
파티원 중 가장 큰 수를 올려 준다. 몹 모듈이 이미 기여자 모두에게 KILL 을 쏘므로 한 처치가 두 번 세지지 않는다.
목표에 `shared: false` 를 쓰면 공유하지 않는다. 파티 정보는 `PartyHook`(social 모듈) 이 등록될 때만 쓴다.

### 표시
- **HUD 추적기**: 추적 중인 퀘스트(최대 3, 일지에서 지정) 제목과 현재 목표, 보고 대상, 남은 시간. 제목 줄은
  종류마다 기호·라벨·색이 다르다(메인 = 금별 글리프 + 굵은 금색 `[메인]`, 서브 `[서브]`, 의뢰 `[일일]`/`[주간]`)
  — 일지 밖에서도 메인이 메인으로 읽히게 한다. 일지 목록·대화 선택지·토스트의 퀘스트 이름도 같은 라벨을 쓴다.
- **일지 보고**: 보고 NPC가 없는 퀘스트(`turn_in: none`)는 목표를 끝내면 바로 보상을 받는다. 선택 보상이 있거나
  가져갈 물품이 모자라 자동 보고가 안 되면 일지에서 그 퀘스트를 고른 뒤 가운데 아이콘(15번 칸)을 눌러 받는다.
- **나침반**: 추적 퀘스트마다 표식(메인 = `MarkerKind.QUEST_MAIN` 금 보석 + 별 새김, 그 외 `MarkerKind.QUEST` 주황 보석). 보고 대기면 보고 NPC, 아니면 현재 목표의 `marker`
  (없으면 talk 목표의 NPC, 단계 `marker`).
- **토스트**: 수락, 목표 진행, 목표 완료, 다음 단계, 보고 가능, 완료, 시간 초과, 의뢰 만료, 남은 시간 경고.
- **NPC 머리 위 표식**: `QuestMarkerProvider` 로 npc 모듈에 제공(받을 수 있음 / 반복 / 진행 중 / 보고 가능).
  메인 퀘스트는 같은 !/?를 금 다이아 테두리 안에 넣은 표식(`icon.ui.quest_main_*`)이라 월드에서도 구분된다.
  우선순위는 상태가 먼저(보고 > 수락 가능 > 반복 > 진행 중), 같은 상태에서는 메인이 서브를 이긴다.
  캐릭터별 결과를 `marker-cache-ms` 동안 재사용한다.

### 대화 연동
- 의뢰인·보고 NPC의 대화 노드 중 `extensions: true` 인 노드에 퀘스트 선택지가 붙는다
  (수락 가능 / 진행 확인 / 보고하고 보상 받기 / talk 목표 장면).
- 장면은 대화 화면(`gg.resona.ui.screen` 의 DialogueScreen)으로 그린다. Paper Dialog API 는 쓰지 않는다(ARCHITECTURE 규칙 9).
- 장면 선택지(`choices`, 최대 4)는 응답 버튼으로 나오고, 고르면 `reply` 를 보여 주고 `flags`, `reputation` 을 적용한다.
  보고 장면(`complete`)의 선택지는 보고가 성공할 때 보상과 함께 적용한다(보상 선택 화면에서 물러나 다시 골라도 두 번 받지 않는다).
- 선택지에 `rewards: {xp, xp_share, gold, gold_per_level, items, titles}` 를 붙이면 그 선택을 고를 때만 준다(고르기 보상 `choice` 는 쓸 수 없음).
- 단계 조건 `stages[].when: {flags: {quest.x: 2}, no_flags: [quest.y]}`: 그 단계에 들어설 때 조건이 맞지 않으면 목표를 채운 채 조용히
  건너뛴다. 조건이 다른 단계 둘을 나란히 두면 갈림길이 된다. 첫 단계에는 쓸 수 없고, 검증기는 어떤 퀘스트도 세우지 않는 값을 경고한다.
  자세한 설계와 번들 분기 목록: `docs/modules/diversity_activities.md` §1, §13.
- 등록하는 대화 조건: `quest_available`, `quest_active`, `quest_complete` (인자 = 퀘스트 id). npc 모듈의 내장
  `quest: {id, state}` 조건도 같은 상태를 읽는다(번들 대화는 내장 조건을 쓴다).
- 등록하는 행동: `bounty_board` (게시판 열기), 코어 `ActionRegistry` 의 `journal` (일지 열기, 메인 메뉴 버튼용).

## 2. 공개 API

### `QuestService` (`plugin.services().get(QuestService.class)`, 메인 스레드)

| 메서드 | 설명 |
|---|---|
| `quest(id)` / `quests()` / `bounties()` | 정의 조회 |
| `state(p, id)` / `isActive(p, id)` / `completions(p, id)` / `active(p)` | 캐릭터 상태 |
| `accept(p, id)` | 일반 규칙으로 수락 → `AcceptResult` |
| `accept(p, id, force)` | `force` = 조건·게시판 무시(한도는 적용). 안내 스크립트, 관리 도구용 |
| `turnIn(p, id)` | NPC 없이 보고. 선택 보상이 있으면 `NEEDS_CHOICE` |
| `abandon(p, id)` | 포기 (포기 불가 퀘스트는 false) |
| `setFlag(p, key, value)` | `quest.*` 플래그 설정 (npc 모듈이 있으면 그 대화 플래그) |
| `openJournal(p[, back])` / `openBoard(p, back)` | 화면 열기 |
| `setPartyHook` / `setReputationHook` / `setTitleHook` | 다른 모듈이 채우는 훅 |
| `declareActivity(type)` / `emits(type)` | 아직 아무도 쏘지 않던 활동을 쏜다고 선언 (검증 경고 해제) |

`AcceptResult`: `OK UNKNOWN NO_CHARACTER ACTIVE DONE COOLDOWN LEVEL MAX_LEVEL CLASS PREREQUISITE FLAG NO_FLAG FULL NOT_OFFERED BOUNTY_DONE`
`TurnInResult`: `OK UNKNOWN NO_CHARACTER NOT_ACTIVE NOT_READY WRONG_NPC NEEDS_CHOICE BAD_CHOICE MISSING_ITEMS`

### 훅 (`gg.resona.quest.api`)
- `PartyHook.members(Player)`: 온라인 파티원. 거리는 퀘스트 모듈이 거른다.
- `ReputationHook.add(session, faction, amount, reason)` / `knows(faction)`: reason 은 `quest:<id>`.
  훅이 없을 때 얻은 평판은 `QuestData.pendingReputation` 에 쌓였다가 훅이 등록되면 지급된다.
- `TitleHook.grant(session, titleId)` / `knows(titleId)`: 같은 방식으로 `pendingTitles` 에 보관.

### 이벤트
- 발행: `RpgActivityEvent` `QUEST_COMPLETE` (보고 직후).
- 구독: `RpgActivityEvent` 전부(목표 진행), 접속·캐릭터 선택(게시판 갱신, 추적기 다시 그리기).

## 3. 데이터 `quest.progress` (`QuestData`, 캐릭터 단위)
`active`(수락 순, 단계·목표별 카운터·수락 시각·마감·의뢰 기간·수락 레벨), `completed`(횟수·마지막 시각·고른 보상),
`tracked`, `daily`/`weekly` 게시판(기간, 제시 목록, 다시 뽑은 횟수, 끝낸 의뢰), `flags`(npc 모듈이 없을 때만),
`pendingReputation`, `pendingTitles`, `failed`. `version` 으로 이후 형식 변경을 받는다.

## 4. 콘텐츠 YAML: 퀘스트 (`content/quests/*.yml`)
최상위 키 하나가 퀘스트 하나다. id 는 `[a-z0-9_]`. 파일 이름 순서는 의미 없다(정렬은 `chapter`, `order`).

```yaml
ch1_06_stones:
  type: main                 # main | side | tutorial
  chapter: 1                 # main 필수
  order: 6                   # 장/지역 안 정렬
  title: 노래하는 선돌        # 대화 응답 폭(검증) 안에 들어가야 함
  summary: 한 줄 요약 (일지 목록)
  description: [일지 본문 문단, ...]
  giver: brita               # 의뢰인 NPC. 비우면 auto_accept 나 명령으로만 시작
  turn_in: ona               # 생략 = giver, none = 목표가 끝나면 일지에서 보상 수령
  level: 7                   # 권장 레벨, 보상 장비 아이템 레벨
  zone: whispering_fields    # 정식 지역 id
  repeat: none               # none | daily | weekly | always (main 은 none 만)
  abandonable: true          # 기본 true (tutorial 은 false)
  time_limit: 0              # 초, 0 = 없음 (최대 604800)
  auto_accept: false         # 조건이 맞으면 바로 수락 (장 넘김, 안내 퀘스트)
  requires:
    level: 7                 # 생략 = 퀘스트 level
    max_level: 0
    quests: [ch1_05_ledger]  # 먼저 보고한 퀘스트
    flags: {quest.ch1.stones: 1}   # 플래그 ≥ 값
    no_flags: [quest.ch1.betrayed]
    classes: [mage]          # 비우면 전 직업
  offer:     {lines: [...], choices: [...]}   # 수락 전 의뢰인 대사. 목록만 써도 됨
  progress:  [...]           # 진행 중 대사
  complete:  {npc: ona, lines: [...], choices: [...]}   # 보고 대사
  stages:
    - id: stones             # 생략 = s1, s2 ...
      journal: 일지와 추적기 첫 줄에 쓰는 단계 설명
      ordered: false
      marker: {poi: singing_stones}         # 단계 기본 나침반 대상
      start_dialogue: {npc: ona, dialogue: ona, node: stones}   # 선택
      end_dialogue: {npc: brita}
      objectives:
        - type: talk
          npc: ona
          text: 오나와 이야기       # 시스템 문체, 18자 이하, 마침표 없음
          scene:
            lines: [...]
            choices:
              - label: 돌을 지킨다     # 응답 버튼 폭 검증
                tooltip: 설명
                reply: [고른 뒤 NPC 대사]
                flags: {quest.ch1.stones: 1}      # quest.* 만
                reputation: {wildbloom: 40}
        - type: kill
          mobs: [reed_wisp]
          count: 5
          ranks: [normal]          # normal elite champion boss world_boss
          zones: [whispering_fields]
          tags: []
          chance: 1.0
          shared: true
          text: 갈대 도깨비불 처치
          marker: {location: [120, -340]}
  # 단계가 하나면 stages 대신 최상위에 objectives: 를 써도 된다.
  rewards:
    xp: 0
    xp_share: 0.6            # 퀘스트 레벨의 다음 레벨 필요 경험치 × 비율 (0~3)
    gold: 30
    gold_per_level: 0
    tokens: 0
    items: [health_potion_fields:3, {item: fields_ring, rarity: rare, item_level: 0}]
    choice: [fields_sword, fields_staff, ...]   # 장비만, 직업에 맞는 것만 보여 줌 (최대 16)
    reputation: {wildbloom: 40, glass_consortium: -20}
    flags: {quest.ch1.done: 1}
    titles: [fields_roadsweeper]
```

목표별 키 이름:

| type | 키 | 추가 필드 |
|---|---|---|
| kill | `mob` / `mobs` (비우면 아무 몹) | `rank(s)`, `zone(s)`, `tag(s)`, `chance`, `shared` |
| collect | `item` / `items` | `mode: inventory|picked`, `consume`, `source(s)` (loot npc salvage gem_combine quest craft gather market mail, picked 전용) |
| talk | `npc` (하나) | `scene` |
| reach | `zone` 또는 `poi` | |
| interact | `waystone` | |
| craft | `recipe(s)` | |
| gather | `node(s)` | |
| dungeon_clear | `dungeon(s)` | `level` = 최소 단계 |
| level_up | 없음 | `level` (≥ 2) |
| enhance | `item(s)` (비우면 아무 장비) | `level` = 최소 강화 단계 |
| skill_cast | `skill(s)` (비우면 아무 스킬) | |

공통: `count`(1~10000), `text`(필수), `marker`(`{npc|poi|waystone: id}` 또는 `{location: [x, z]}`), `id`.

## 5. 콘텐츠 YAML: 의뢰 (`content/bounties/*.yml`)

```yaml
fields_d_boar_hunt:
  kind: daily                 # daily | weekly
  zone: whispering_fields
  levels: [3, 12]             # 이 레벨 범위의 플레이어에게 나옴 (지역 범위 밖이면 경고)
  weight: 10                  # 추첨 가중치 (1~1000)
  group: fields_boar          # 한 게시판에 같은 그룹은 하나
  title: 밀밭 멧돼지
  summary: 한 줄 요약
  description: [...]
  time_limit: 0
  objectives:                 # 또는 stages:
    - {type: kill, mobs: [field_boar], count: 12, text: 들판 멧돼지 처치}
  complete: [보고 때 누리의 한마디]
  rewards:                    # 생략한 gold / xp / tokens 는 설정 기본값
    reputation: {wildbloom: 15}
```

수락·보고 NPC 는 항상 `bounty.board-npc`. 요구 레벨 = `levels[0]`.

## 6. 검증 (`QuestValidator`, 부팅 때와 `/rpgquest validate`)
- 모르는 NPC, 대화/노드, 몹, 아이템, 지역(별칭이면 정식 id 안내), POI, 공명 신전, 스킬, 레시피, 직업, 세력, 칭호 → 오류
- 선행 퀘스트가 없음, 자기 자신, 순환 → 오류 / main 반복 → 오류
- 선택 보상이 장비가 아님 → 오류 / 장비 여러 개, 장비가 아닌데 rarity → 경고
- 장면 선택지 라벨이 응답 버튼보다 넓음 → 오류 / 퀘스트 제목이 넓음 → 경고
- 의뢰인·talk NPC 대화에 `extensions: true` 노드가 없음 → 경고
- 아무 모듈도 쏘지 않는 활동 → 경고 (`declareActivity` 로 해제. profession 이 있으면 CRAFT/GATHER 는 쏘는 것으로 봄)
- 조건 없는 kill(아무 몹, 어디서나) → 경고
- 의뢰 레벨이 지역 범위 밖 → 경고

번들 콘텐츠는 오류 0, 경고 0 이다(`BundledQuestContentTest`).

## 7. 명령어 · 권한

| 명령 | 권한 | 설명 |
|---|---|---|
| `/퀘스트` (`/quest`, `/journal`, `/일지`) | 없음 | 퀘스트 일지 |
| `/rpgquest list <player>` | `resona.admin` | 진행 중 퀘스트, 단계, 카운터 |
| `/rpgquest info <quest>` | | 정의 요약 |
| `/rpgquest accept <player> <quest> [force]` | | 수락 (force = 조건 무시) |
| `/rpgquest advance <player> <quest>` | | 현재 단계를 끝냄 |
| `/rpgquest complete <player> <quest>` | | 즉시 보고 (첫 선택 보상) |
| `/rpgquest abandon <player> <quest>` | | 포기 |
| `/rpgquest reset <player> <quest|all>` | | 진행·완료 기록 삭제 |
| `/rpgquest bounty <player> show|reroll|reset` | | 게시판 확인 / 다시 뽑기(일반 규칙: 횟수·골드 차감) / 두 게시판 다시 추첨 |
| `/rpgquest board <player>` / `journal <player>` | | 화면 열어 주기 |
| `/rpgquest validate` | | 콘텐츠 검증 다시 실행, 결과를 콘솔과 보낸 사람에게 |

별칭 `/rquest`.

## 8. 설정 (`modules/quest.yml`)
`max-active`(25), `max-tracked`(3), `reset.zone/time/weekly-day`, `bounty.daily-count/weekly-count/rerolls-per-day/
reroll-gold/reroll-gold-per-level/board-npc`, `bounty.daily|weekly.gold/gold-per-level/xp-share/tokens`, `factions`,
`party-share.enabled/radius`, `scan-ticks`, `marker-cache-ms`, `dialogue-distance`, `upcoming-levels`,
`timer-warn-seconds`. 각 항목 설명은 파일 주석에 있다. 모듈 다시 읽기(`ResonaPlugin.reloadAll`) 때 다시 읽는다.

## 9. 성능
- 활동 이벤트 하나는 그 캐릭터의 진행 중 퀘스트(최대 25) × 현재 단계 목표(최대 6)만 본다.
- 가방 수집 목표 재계산은 `scan-ticks` 주기, 그 목표가 있는 플레이어만.
- 추적기와 나침반은 바뀐 경우에만 다시 보낸다. NPC 표식 계산은 캐시.
- 의뢰 추첨은 결정적이라 게시판을 열 때 저장된 목록을 그대로 쓴다(기간이 바뀔 때만 다시 뽑음).

## 10. Art requirements (아트 요구 사항)

### 10.1 기존 글리프 (사용만 함)

| id | 크기 | 쓰는 곳 |
|---|---|---|
| `menu.bg.journal` | 메뉴 배경 (176×222, 6줄 상자) | 일지 제목 배경. 없으면 기본 상자 |
| `icon.ui.check` | 8×8 | 완료한 목표 줄 앞 체크 |
| `icon.currency.<id>` | 8×8 | 보상 줄의 골드 / 의뢰 증표 |
| `hud.compass.quest` / `quest_main` | 나침반 표식 (hud 모듈 규격) | 추적 퀘스트 나침반 표식(메인은 금 보석 + 별) |
| screen `Art.navbar`, `Art.seat`, `Art.option` | screen 모듈 규격 | 게시판, 퀘스트 상세 화면 틀 |

### 10.2 신규 아이템 모델: `assets/resona/items/gui/...`, 텍스처 16×16
없으면 괄호 안의 바닐라 아이템으로 대신 보인다. 모두 어두운 메뉴 바탕(#1E1A24 계열) 위에서 읽히도록 1px 어두운 외곽선,
위쪽 왼편 광원, 팔레트 색만 쓴다.

| 모델 | 대체 | 그림 |
|---|---|---|
| `gui/quest/main` | written_book | 금박 모서리의 붉은 가죽 책, 표지에 작은 종 문양 |
| `gui/quest/side` | book | 끈으로 묶은 갈색 두루마리 |
| `gui/quest/tutorial` | book | 하늘색 리본이 달린 작은 수첩 |
| `gui/quest/daily` | paper | 압정 하나로 꽂은 쪽지, 초록 테두리 |
| `gui/quest/weekly` | map | 압정 둘로 꽂은 큰 쪽지, 보라 테두리와 밀랍 인장 |
| `gui/quest/ready` | (퀘스트 아이콘) | 위 아이콘 위에 얹는 금색 물음표 배지 (오른쪽 위 7×7 안) |
| `gui/quest/completed` | knowledge_book | 닫힌 책 위의 초록 체크 도장 |
| `gui/quest/available` | (퀘스트 아이콘) | 금색 느낌표 배지 (오른쪽 위 7×7 안) |
| `gui/quest/turnin` | (보고 버튼) | 손바닥 위의 작은 주머니, 금색 반짝임 2px |
| `gui/quest/progress` | clock | 모래가 반쯤 내려간 모래시계 |
| `gui/quest/reroll` | (다시 뽑기 버튼) | 둥글게 도는 두 화살표, 가운데 금화 |
| `gui/quest/rewards` | chest | 뚜껑이 살짝 열린 작은 보물상자, 금빛 새어 나옴 |
| `gui/journal/tab_main` | written_book | 탭용 작은 붉은 책 (가운데 12×12 안) |
| `gui/journal/tab_side` | book | 탭용 두루마리 |
| `gui/journal/tab_bounty` | paper | 탭용 압정 쪽지 |
| `gui/journal/tab_completed` | knowledge_book | 탭용 체크 도장 |
| `gui/journal/tab_available` | (탭) | 탭용 느낌표 깃발 |
| `gui/slot_locked` | (기존) | 잠긴 슬롯. 이미 팩에 있음 |

### 10.3 신규 NPC 초상: `screen.portrait.<id>`, 48×48 (npc.md §7.2 규격)
- `brita`: 50대 여성 촌장. 밀가루 묻은 앞치마, 땋아 올린 회갈색 머리, 굵은 손에 매듭 끈. 햇볕에 그을린 볼, 느긋하게 반쯤 감긴 눈.
- `selma`: 40대 여성 상인. 모래색 두건과 금실 테두리 조끼, 귀에 작은 유리 귀걸이, 손가락 사이 금 조각. 계산하는 듯 가늘게 뜬 눈.

### 10.4 신규 NPC 스킨: `assets/resona/textures/entity/npc/<id>.png`, 64×64 (두 번째 레이어 포함)

| id | 이름 | 역할 | 자리 | 모델 / 대체 |
|---|---|---|---|---|
| `brita` | 브리타 | 갈대피리 마을 촌장 | `fields_wayside` 신전 [-8, -6] | slim / makena |
| `selma` | 셀마 | 유리 상회 지부장 | `dunes_oasis` 신전 [8, -6] | slim / noor |

- brita: 흰 두건, 연한 밀색 블라우스와 갈색 치마, 앞치마 두 번째 레이어(밀가루 얼룩), 허리에 매듭 끈 묶음.
- selma: 모래색 두건(두 번째 레이어), 짙은 청록 조끼에 금실, 헐렁한 바지, 허리 장부 주머니.

## 11. 번들 콘텐츠

| 범위 | 파일 | 수 |
|---|---|---|
| 안내 (루멘 항구) | `00_lumen.yml` | 안내 1 (`tut_first_day`), 서브 1 |
| 1장 속삭이는 들판 | `01_fields_main.yml` | 메인 9 (`ch1_01_letter` → `ch1_09_bran`) |
| 들판 서브 | `01_fields_side.yml` | 7 |
| 2장 녹슨 숲 | `02_rustwood_main.yml` | 메인 8 (`ch2_01_dust_buyer` → `ch2_08_clocara`) |
| 녹슨 숲 서브 | `02_rustwood_side.yml` | 6 |
| 3장 유리 사구 | `03_dunes_main.yml` | 메인 6 (`ch3_01_stamp` → `ch3_06_isera`) |
| 사구 서브 | `03_dunes_side.yml` | 7 |
| 4장 침묵의 설원 | `04_tundra_main.yml` | 메인 10 (`ch4_01_snow_in_glass` → `ch4_07_name_on_ice`) |
| 5장 잿빛 늪 | `05_mire_main.yml` | 메인 12 (`ch5_01_ember_ferry` → `ch5_07_thirty_eighth`) |
| 6장 공허 심연 | `06_deep_main.yml` | 메인 14 (`ch6_01_last_page` → `ch6_07_amur`) |
| 7장 무너진 종탑 | `07_belfry_main.yml` | 메인 16 (`ch7_01_chain` → `ch7_08_velkar`, 끝나면 엔딩 `content/endings/velkar.yml`) |
| 설원 / 늪 / 심연 / 종탑 서브 | `04`~`07_*_side.yml` | 7 / 7 / 7 / 7 |
| 의뢰 | `content/bounties/01`~`07` | 지역마다 일일 6 + 주간 5 = 77 |
| 신규 NPC | `quest_npcs.yml`, `quest_npcs_ch4_5.yml`, `quest_npcs_ch6_7.yml` | `brita`, `selma`, `elsa_supply`(4장), `tun_herbs`(5장), `magda`·`niko`(6장), `hagen`·`kaya`(7장) |

장 넘김: `ch1_01_letter` 는 선행 퀘스트 없이 미라가 준다(튜토리얼 QUEST 단계가 이 수락을 안내한다). 안내 퀘스트 `tut_first_day` 는 튜토리얼 GUIDE·TRAINING 단계와 겹치는 병행 퀘스트로, 메인 퀘스트의 선행 조건이 아니다. 각 장 마지막 퀘스트가 `quest.ch<N>.done` 플래그와 칭호를 주고 성장 업적 `prog_chapter_<N>` 을 연다. 첫 장 연결은 `FirstMainQuestFlowTest`, 장마다 같은 규칙(마지막 퀘스트의 칭호·업적·플래그, 첫 퀘스트의 도착 목표와 보고 NPC 자리)은 `ChapterConsistencyTest` 가 고정한다.
스토리 선택지 플래그: `quest.ch1.stones`, `quest.ch2.crew_told`, `quest.ch3.selma`, `quest.ch3.tali_alone|tali_paid|tali_promise`,
`quest.ch4.choir`, `quest.ch4.orvin_named`, `quest.ch5.salve`, `quest.ch5.ledger`, `quest.ch6.lamps`, `quest.ch6.names`,
`quest.ch7.metal`, `quest.ch7.serban`, `quest.ch7.toll`, `quest.ch7.barge` (값과 뜻: [`quest_chapters.md`](quest_chapters.md)).

## 12. 테스트 (`src/test/java/gg/resona/quest`)
- `ObjectiveMatcherTest`: 종류별 목표 매칭(키, 등급·지역 필터, 장면, 강화·레벨 기준값, 줍기 출처).
- `ProgressionTest`: 카운터 상한, 순서 단계, 단계 넘김과 초기화, 가방 수 증감, 진행률.
- `QuestRulesTest`: 선행 퀘스트, 레벨·직업·플래그, 한도, 반복 대기(06:00, 월요일), 곧 받을 수 있음.
- `ResetScheduleTest`: Asia/Seoul 06:00 경계, 주간 월요일, 연말, 사용자 설정.
- `RewardPlanTest`: 지급 순서, 빈 보상, 레벨 보정.
- `PartyShareTest`, `BountyRollerTest`(결정성, 그룹 분산, 다시 뽑기 유지·제외, 가중치).
- `BundledQuestContentTest`: 번들 콘텐츠 오류·경고 0, 장별 수, 장 연결, 지역별 서브·의뢰 수, 1~100 모든 레벨의 게시판, 금지 표현, 목표 문체.
- `ChapterConsistencyTest`: 모든 메인 장이 1~3장과 같은 모양인지(마지막 퀘스트의 `quest.ch<N>.done`·칭호·칭호 이름·`prog_chapter_<N>` 업적, 첫 퀘스트의 지역 도착 목표와 그 신전 옆 보고 NPC, 도감 순서 겹침 없음).
- `QuestLangTest`: 코드가 쓰는 `quest.*` 키(enum 으로 만드는 키 포함)와 세력·칭호 이름이 모두 있음, 팔레트 색만, UI 문체.

## 13. 한계
- `dungeon_clear` 를 쏘는 모듈이 아직 없다. 번들 콘텐츠는 쓰지 않는다(dungeon 모듈이 `declareActivity` 로 선언하면 된다).
- 평판·칭호는 progression 모듈이 훅을 등록하기 전까지 캐릭터에 보관만 된다. 세력 이름은 `quest.faction.*` 를 쓴다.
- 파티 공유는 social 모듈이 `PartyHook` 을 등록해야 동작한다.
- 신규 아이콘·초상·스킨이 없으면 바닐라 아이템, 기본 초상, 기본 스킨으로 보인다(§10).
- 수색형 처치 목표(`chance`)는 운에 따라 처치 수가 달라진다. 최소 보장은 없다.
- craft/gather 목표는 전문 기술 레벨이 필요해서 메인 퀘스트에서는 갈림길 한쪽에만 쓴다(`ch5_03_ear_salve`: 직접 채집·연금 ↔ 사냥).
  검증기의 레시피 조회는 content 레지스트리를 직접 본다(검증이 profession 모듈이 레시피 표를 만들기 전에 돌기 때문).
- 처치 목표는 스폰 그룹이 지역 단위라 특정 장소에서만 잡히지 않는다. 일지 문구는 장소를 단정하지 않는다.

## 선택지와 기술 레벨

대화 선택지가 채집·제작 단계로 이어지면(`when.flags` 가 그 선택지의 값과 같은 단계) 필요한 기술 레벨을 채집물·제작법에서 직접 읽는다(`Branches.needs`). 콘텐츠에 레벨을 따로 적지 않는다.

- 선택지 설명에 `약초 채집 12/48` 이 붙는다. 모자란 채로 고르면 경고를 먼저 보여 주고 다시 고를 수 있게 한다.
- 갈림길 단계가 진행 중이면 처음 물어본 NPC에게서 "방법 바꾸기"를 고를 수 있다(`QuestEngine.changeChoice`). 그 갈림길의 첫 단계부터 다시 시작한다. 기술이 필요한 선택지가 있는 장면만 해당하고, 이야기 결정(장부, 이름 등)은 바꿀 수 없다.
- 선택을 바꾸거나 퀘스트를 포기했다가 다시 골라도 평판과 선택 보상은 한 번만 준다. 다른 쪽을 고르면 앞서 받은 평판은 되돌린다.
- 기술이 필요한 선택지 옆에는 기술 없이 할 수 있는 선택지가 반드시 있어야 한다(`BranchesTest`).
