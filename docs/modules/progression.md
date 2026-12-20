# 성장 모듈 (`progression`)

공명 성좌(파라곤 보드), 도감, 업적, 칭호, 세력 평판, 시즌 기록. 패키지 `gg.resona.progression`.
모듈 순서상 pack, hud, item, combat, mob, zone, clazz, economy, npc, quest, profession, social, dungeon 다음에 켜진다.
다른 모듈의 서비스는 `find` 로만 읽으며, 없으면 그 기능만 빠진다(예: 퀘스트 모듈이 꺼지면 퀘스트 평판·칭호 훅이 없다).

## 1. 핵심 개념

| 시스템 | 저장 단위 | 데이터 키 | 진행 방식 |
|---|---|---|---|
| 공명 성좌 | 캐릭터 | `progression.paragon` | 공명 레벨 1 = 점수 1. 시작 별과 이어진 칸에만 점수를 쓴다 |
| 도감 | 계정 | `progression.codex` | 처치·획득·도착·대화 깃발·퀘스트 완료 |
| 업적 | 계정 | `progression.achievements` | `RpgActivityEvent` 카운터 + 상태 지표 |
| 칭호 | 계정(보유) / 캐릭터(장착) | `progression.titles`, `progression.title` | 업적·평판·시즌·퀘스트·도감 |
| 평판 | 캐릭터 | `progression.reputation` | 퀘스트·현상 의뢰 보상(퀘스트 훅), 세력의 적 처치 |
| 시즌 | 캐릭터 | `progression.season` | 주간·시즌 목표 점수 → 50단계 보상 |

모든 진행은 `RpgActivityEvent`(MONITOR)에서 시작한다. 이벤트마다 키에서 파생 속성을 계산해 필터가 컨텍스트와 함께 볼 수 있게 한다:
`mob_category`·`mob_rank`(KILL, WORLD_BOSS), `item_category`·`item_rarity`(COLLECT, ENHANCE, SALVAGE, SHOP_BUY/SELL, MARKET_BUY/SELL), `zone_type`(지역 REACH).

### 1.1 공명 성좌
- 보드 6개: 망치자리(공명 0), 등대자리(50), 갈대피리자리(150), 낙타자리(300), 늑대자리(500), 종탑자리(800). 13×11 격자, 노드 37~43개.
- 공명 레벨 요구량 `500,000 + 1,000·p^1.35`(`Balance.paragonXpToNext`). 100레벨 보통 플레이어(균열 40% 포함, 시간당 ≈ 103만)는
  100 이후 등대자리 ≈ 28 h, 갈대피리자리 ≈ 126 h, **낙타자리 ≈ 418 h, 늑대자리 ≈ 1,149 h, 종탑자리 ≈ 3,126 h**, 5,000 h 에 공명 ≈ 990(점수 1개 ≈ 11 h, 끝없음).
  이전 `2,500,000·1.012^p` 는 300 ≈ 8,000 h, 500 ≈ 90,000 h 로 4–6번 보드에 닿을 수 없었다. 가정과 표는 `docs/BALANCE.md` 성장 속도, 검증은 `PacingTest`.
- 노드 종류: 시작(S, 무료·항상 켜짐), 작은 별(n, 기본 3단계), 밝은 별(m, 2단계), 이름난 별(r, 1단계, 이름·설명·능력치 묶음), 핵심 별(K, 1개, 빌드를 바꾸는 효과).
- 노드는 상하좌우로만 이어진다. 켜진 별(또는 시작 별)과 맞닿은 칸만 고를 수 있고, 되돌리면 다른 켜진 별이 시작 별과 끊어지는 경우는 거부(`WOULD_DISCONNECT`).
- 점수 = 공명 레벨. 배분은 무료, 한 단계 되돌리기는 `refund-base + refund-per-paragon × 공명 레벨` 골드, 보드 초기화는 그 값 × 쓴 점수 × `reset-multiplier`.
- 콘텐츠가 바뀌어 저장된 배분이 맞지 않으면(없는 보드·칸, 끊어진 칸, 단계 초과) 캐릭터 접속과 콘텐츠 리로드 때 그 부분만 정리한다. 쓴 점수가 공명 레벨보다 많으면 모두 무료로 돌려준다.
- 능력치는 `StatProvider` 로 들어간다(노드 능력치 × 단계 + 무게중심의 이동 속도 감소).
- 핵심 별 효과(`Keystone`, 수치는 콘텐츠에서 범위 검증):

| id | 효과 | 매개변수 |
|---|---|---|
| `first_strike` | 생명력 비율이 threshold 이상인 적에게 피해 +bonus, 아니면 -penalty (직접 타격만) | threshold, bonus, penalty |
| `bulwark` | 방어도 armor_per_percent 마다 피해 +1% (최대 cap), 이동 속도 -slow | armor_per_percent, cap, slow |
| `lingering` | 지속 피해 +bonus, 직접 타격 -penalty | bonus, penalty |
| `single_note` | 피해 보너스가 가장 높은 속성 +bonus, 다른 속성 -penalty | bonus, penalty |
| `hunt_flow` | 처치마다 seconds 초간 피해 +per (최대 stacks), 최대 생명력 break_fraction 이상을 한 번에 잃으면 사라짐 | per, stacks, seconds, break_fraction |
| `empty_vessel` | 마나 비율 threshold 이하일 때 스킬 피해 +bonus, 넘으면 -penalty | threshold, bonus, penalty |

  배수는 `RpgDamageEvent`(NORMAL)에서 플레이어 공격자의 피해에 곱한다. TRUE·ENVIRONMENT·THORNS 피해는 건드리지 않는다.

### 1.2 도감 (계정 공용)
- **몬스터**: 처치 수 단계. 등급별 기준(`codex.milestones`, 기본 일반 1/50/500/5000, 정예·용사 1/10/100/1000, 우두머리 1/5/25/100, 월드 보스 1/3/10/30).
  1단계: 이름·레벨·분류, 2단계: 약점·저항, 3단계: 사냥 메모(대화 화면으로 읽음), 4단계: 숙달.
  분류마다 단계 하나에 작은 계정 공용 보너스(`codex.bonuses`, 분류 합계 상한 cap). `StatProvider`.
- **물건**: 처음 손에 넣을 때 기록(COLLECT, SHOP_BUY, MARKET_BUY 와 접속·도감 열 때 소지품 검사). `codex.item-categories` 분류만 센다. 분류별 완성도(%, 내림).
- **장소**: 지역(REACH zone)·명소(REACH `poi:<id>`). 접속 때 zone 모듈이 기억하는 발견 기록도 가져온다. 숨은 명소는 찾기 전까지 목록에 없다.
- **이야기**: `type: lore` 항목. 해금 경로 `unlocks`: `poi`, `zone`, `flag`(대화 깃발 값 ≥ min, `eq` 를 주면 값이 정확히 같을 때만 — 퀘스트 선택값마다 한 편: `codex/lore_choices.yml`), `quest`(완료), `item`(획득), `kill`(처치 ≥ min), `talk`(대화). 명소 콘텐츠의 `codex:` 가 이야기 id 를 가리키면 그 명소 발견으로도 열린다.
  깃발은 대화 중이거나 대화를 끝낸 지 20초 안 된 플레이어만 `flag-check-ticks` 마다 확인한다(그리고 접속 때 한 번).
  긴 글은 화면 프레임워크의 `DialogueScreen` 으로 넘겨 쪽 나누기를 맡긴다(Paper Dialog API 사용 안 함).

### 1.3 업적 (계정 공용)
- 126개, 297단계. 분류: 전투, 탐험, 성장, 생활 기술, 경제, 교류, 균열, 수집, 비밀.
- 단계는 1~3개, 동장/은장/금장. 기본 점수 5/10/20(콘텐츠 `points` 로 바꿈). 금장과 `broadcast: true` 단계는 전체 채팅에 알린다(`achievements.broadcast`).
- 기준(`criterion`):
  - `count`: 맞는 이벤트 수(`sum: true` 면 amount 합. 음수는 0)
  - `max`: 맞는 이벤트의 가장 큰 amount(레벨, 균열 단계, 강화 수치)
  - `distinct`: 서로 다른 키 수
  - `state`: 현재 값(`StateMetric`): level, paragon, constellation_points, keystones, achievement_points, achievements[분류], titles, reputation_rank[세력], reputation_maxed, codex_monsters, codex_monster_tiers[분류], codex_monsters_complete, codex_items[분류], codex_zones, codex_pois, codex_lore, gold, guild, party_size, friends, season_tier
- 상태형은 접속 때, 성장 데이터가 바뀐 틱 끝(한 틱에 한 번으로 묶음), 레벨·재화 이벤트 뒤, 그리고 `state-sweep-seconds` 주기로 다시 읽는다.
- 달성하면 토스트 + 소리 + 채팅, 단계마다 `ACHIEVEMENT` 활동 이벤트(key = 업적 id, amount = 단계, context medal·category)를 다시 쏜다(퀘스트·시즌·메타 업적이 쓸 수 있음, 중첩 4단까지).
- 보상: 점수, 칭호(단계의 `title`), 꾸밈 증표, 캐릭터 슬롯.
- **꾸밈 증표**(계정 공용): 단계마다 메달 기본값(동 0 · 은 1 · 금 3, 콘텐츠 `tokens` 로 바꿈). 번 양은 저장하지 않고 달성 단계에서 계산하며 쓴 양(`tokensSpent`)만 저장한다. 칭호 창에서 `cost` 가 있는 칭호와 바꾼다(`AchievementService.exchangeTitle`, 증표를 먼저 빼고 칭호를 준다). 능력치·재화로는 못 바꾼다. 외형 옷장 모듈이 생기면 같은 `spendTokens` 를 쓴다. 업적 점수가 `slot-thresholds`(기본 300/900/1800)에 닿을 때마다 `Account.unlockedSlots` +1(서버 `characters.max-slots` 까지). 최대라서 못 준 슬롯은 나중에 서버 최대치가 오르면 지급된다.
- 비밀 업적(`secret: true`, 비밀 분류 기본값)은 달성 전까지 "숨은 업적"으로만 보인다.
- 콘텐츠에서 목표가 낮아지면 접속 때 이미 쌓인 카운터로 단계를 맞춘다(`reconcile`).

### 1.4 칭호
- **꾸밈 전용이다. 능력치·드롭·상점 할인 등 어떤 게임 효과도 없다.** 칭호 창과 콘텐츠 파일에도 그렇게 적혀 있다.
- 보유는 계정, 장착은 캐릭터마다 하나. 채팅 이름 앞(`ChatService.setTitleSource`)과 머리 위 이름표 앞(메인 스코어보드 팀 `rprog_t<n>` 접두사, HUD 의 개인 스코어보드가 복사함, `titles.nameplate`)에 붙는다.
  다른 기능이 플레이어를 다른 팀에 넣어 두었으면 이름표는 건드리지 않는다(채팅에는 붙음).
- 출처: 업적 단계, 평판 단계(최고 도달 단계 기준이라 평판이 떨어져도 남음), 시즌(보상 단계·완주), 퀘스트(`QuestService.setTitleHook`), 도감, 특별, 꾸밈 증표 교환(`source: token`, `cost`).
- 균열 순위 칭호는 없다(§13). 대신 균열 업적이 균열 칭호를 준다.

### 1.5 평판
- 세력 3개: 종지기 기사단(`bellwardens`), 유리 상회(`glass_consortium`), 들꽃 순례단(`wildbloom`). 1~8단계(임계값 0/300/1200/3000/6000/10000/16000/25000), 그 아래 0단계(음수, 하한 -3000).
- 평판은 하한~마지막 임계값 사이로 묶인다. 최고 단계를 따로 기억해 칭호와 단계 보상은 한 번 얻으면 남는다.
- 출처: 퀘스트·현상 의뢰 보상(`QuestService.setReputationHook`, 음수도 가능), 세력 `kills` 규칙에 맞는 처치(세력마다 맞는 규칙 중 가장 큰 값 하나, 하루 상한 `kill_daily_cap`, 날짜는 시즌 시간대의 초기화 시각 기준).
- 보상: 단계별 칭호, 단계별 일회성 물품(평판 창에서 수령), 상점 단계 제한(`ShopService.setReputationHook`: 현재 단계 ≥ 요구 단계).
- 대화 `open: reputation_shop, faction: <id>` 은 그 세력에 초점을 둔 평판 창을 연다. 세력에 `shop` 이 있으면 아래 줄에 상점 버튼.
- 세력 상점 셋 다 있다: 기사단 `quartermaster`(세라인), 상회 `consortium_exchange`(라힘), 순례단 `pilgrim_stall`(오나). 고유 효과 장신구·세트와 탁본을 판다(`diversity_builds.md` §3.1).

### 1.6 시즌 기록
- 시즌: id, 기간(시작일 초기화 시각 ~ 종료일 초기화 시각, 겹치면 오류), 주간 목표 풀, 시즌 목표, 단계당 점수, 50단계 보상, 완주 칭호.
- 주간 목표: 시즌 id 로 시드를 고정해 풀을 한 번 섞고, 주마다 `weekly_count` 개씩 차례로 꺼낸다(풀을 다 돌기 전에는 반복 없음). 주는 시작 시각부터 7일 단위.
- 진행은 캐릭터마다. 주가 바뀌면 주간 진행이 지워지고, 시즌이 끝나면 결과(점수, 단계, 종료 시각)를 보관함에 남긴 뒤 새 시즌을 시작한다(`archive-keep` 개 유지).
- 보상은 단계에 닿는 즉시 지급: 골드, 현상 증표(지갑), 물품(소지품, 넘치면 ItemService 규칙대로), 칭호. 검증은 보상 종류를 이 넷으로만 허용한다.
  물품 중 장비는 캐릭터 레벨로 생성한다(`RewardItems`). 고유 효과 경로는 탁본(12·22·32단계)과 전설 장신구 1개(45단계)로만 연다.

## 2. 공개 API (모두 메인 스레드)

`plugin.services().get(X.class)`:

| 서비스 | 주요 메서드 |
|---|---|
| `ParagonService` | `boards()`, `board(id)`, `paragon(s)`, `spent(s)`, `points(s)`, `unlocked(s, board)`, `rank(s, board, node)`, `allocation(s, board)`, `keystones(s)`, `totals(s)`, `refundCost(s)`, `resetCost(s, board)`, `allocate/refund/reset(s, …) → Result`, `clearAll(s)`, `sanitize(s)` |
| `CodexService` | `kills(s, mob)`, `tier(s, mobDef)`, `milestones(mobDef)`, `monsters()`, `note(mob)`, `monstersSeen/monstersComplete/monsterTiers(s, …)`, `bonuses(s)`, `items(category)`, `itemsFound(s, cat)`, `itemsTotal(cat)`, `discoverItem/discoverZone/discoverPoi(s, …)`, `loreUnlocked(s, id)`, `unlockLore(s, id, notify)`, `reset(s)` |
| `AchievementService` | `all()`, `def(id)`, `tier(s, def)`, `value(s, def)`, `points(s)`, `unlockedTiers(s, cat)`, `recent(s)`, `tokens(s)`, `tokensEarned(s)`, `spendTokens(s, n, reason)`, `exchangeTitle(s, title) → Exchange`, `requestStates(s)`, `evaluateStates(s, notify)`, `grant(s, def, tiers)`, `reset(s, def)`, `resetAll(s)` |
| `TitleService` | `all()`, `def(id)`, `owns(s, id)`, `equipped(s)`, `display(player)`, `grant(s, id)`, `revoke(s, id)`, `equip(s, id/null)` |
| `ReputationService` | `factions()`, `faction(id)`, `value(s, f)`, `rank(s, f/id)`, `best(s, f)`, `add(s, faction, amount, reason, notify)`, `set(s, f, value)`, `claim(s, f, rank)`, `killRoomToday(s, f)` |
| `SeasonService` | `active()`, `next()`, `week(def)`, `points(s)`, `tier(s)`, `objectives(s)`, `archive(s)`, `sync(s)`, `addPoints(s, def, n)`, `setPoints(s, n)` |

훅 등록(`engine/Hooks`):
- 퀘스트: `ReputationHook`(add, knows), `TitleHook`(grant, knows). 콘텐츠 검사는 방금 읽은 레지스트리를 보므로 퀘스트 검증이 먼저 돌아도 정확하다.
- 상점: `ShopService.ReputationHook`(meets, factionName).
- 채팅: `ChatService.setTitleSource`.
- 대화 조건 `custom: {type: …}`:
  - `reputation {faction, min|rank}`: 현재 단계 ≥ min(기본 1)
  - `achievement {id|value, tier}`: 달성 단계 ≥ tier(기본 1)
  - `title {id|value}`: 칭호 보유
  - `codex {lore|value}` 또는 `{mob, min}`: 이야기 해금 / 몬스터 도감 단계 ≥ min(1~4)
  - `season {id?, tier|value}`: 진행 중인 시즌(같은 id) 단계 ≥ tier
  - `paragon {min|value}`: 공명 레벨 ≥ min
- 대화 액션 `open:`: `reputation_shop {faction}`, `codex {id: monsters|items|places|lore}`, `constellation {id: <보드>}`, `achievements {id: <분류>}`, `titles`, `reputation {id: <세력>}`, `season`. 메뉴의 뒤로 버튼이 대화로 돌아간다.
- `ActionRegistry` 접두사: `constellation[:<보드>]`, `codex[:<탭>]`, `achievements[:<분류>]`, `titles`, `reputation[:<세력>]`, `season`.

## 3. 콘텐츠 YAML

모든 파일은 알 수 없는 키를 경고하고, id 는 `[a-z0-9_]+(\.[a-z0-9_]+)*`. 텍스트는 MiniMessage 팔레트 태그(`<c:…>`)만 쓴다.

### 3.1 `content/constellations/*.yml`
```yaml
hammer:
  name: 망치자리
  order: 1
  unlock: 0                     # 필요한 공명 레벨
  icon: gui/constellation/board_hammer
  description: [두 줄 이내 설명]
  normal: {a: {stats: {strength: 4}, ranks: 3}}      # ranks 생략 시 3
  magic:  {m1: {stats: {physical_damage_percent: 0.012}}}   # 기본 2단계
  rare:   {r1: {name: 모루 받침, stats: {armor: 150}, description: …}}   # 1단계, 보드에 한 번만
  keystone: {name: 무게중심, effect: bulwark, armor_per_percent: 300, cap: 0.4, slow: 0.1, description: …}
  layout:                       # 공백으로 나눈 칸. . 빈칸, S 시작, n:<틀>, m:<틀>, r:<id>, K
    - ". . K . ."
    - ". n:a n:a . ."
    - ". . S . ."
```
검사: S·K 정확히 1개, 행 너비 동일, 최대 24×24, 모든 노드가 시작 별과 이어짐, 능력치 이름(`Stat`), 비율 능력치 < 1, 핵심 별 매개변수 범위.

### 3.2 `content/codex/*.yml`
```yaml
lore_first_toll:
  type: lore
  title: 첫 통행세
  category: history             # history | places | people | factions | rumors
  source: 늙은 뱃사공 하드리     # 전한 사람(대화 화면 화자)
  portrait: hadri               # 선택, NPC 초상 id
  order: 10
  text: ["문단", "문단"]
  unlocks: [{poi: first_toll}, {flag: zaha_names, min: 1}, {quest: ch1_09_bran}, {kill: herald_of_silence, min: 1}, {talk: seel}, {zone: fallen_belfry}, {item: bell_shard}]
note_echo_rat:
  type: monster
  mob: echo_rat
  author: 사냥꾼 오르세
  text: "사냥 메모 한 단락"
```
검사: 없는 명소·지역·퀘스트·NPC·물품·몬스터 참조는 오류, 몬스터 하나에 메모 둘은 오류, 명소의 `codex:` 가 없는 이야기를 가리키면 오류, 어떤 경로로도 열리지 않는 이야기는 경고.

### 3.3 `content/achievements/*.yml`
```yaml
combat_kill_ledger:
  name: 사냥 장부
  description: 몬스터 <goal>마리 처치    # <goal> = 다음 단계 목표
  category: combat
  order: 20
  icon: gui/achievement/combat
  criterion: {type: count, activity: kill, where: {rank: "!boss"}}
  tiers: [100, 1000, 10000]             # 동/은/금, 2개면 동/은, 1개면 동(또는 medal: 키)
  title: t_ten_thousand                 # 마지막 단계에 주는 칭호
  points: 25                            # 마지막 단계 점수(선택)
  tokens: 5                             # 마지막 단계 꾸밈 증표(선택, 기본 동 0 · 은 1 · 금 3)
  broadcast: true                       # 마지막 단계 전체 알림(금장은 기본 true)
# 단계를 직접 쓸 때: tiers: [{goal: 5, medal: gold, points: 30, title: x, broadcast: true, tokens: 3}]
```
`criterion` 키: `type`(count|max|distinct|state), `activity`, `key`, `where`, `sum`, `metric`, `param`.
값 비교(`key`, `where` 값, 목록은 OR): `x` 같음, `x*` 시작, `*x` 끝, `!x`/`!x*`/`!*x` 아님(부정은 모두 AND), `>=n`, `>n`, `<=n`, `<n`.
검사: 단계 목표 오름차순, 3단계 이하, 증표 0~50, 칭호 존재, 상태 지표 매개변수(분류·세력), 활동별 키 존재(몬스터·퀘스트·NPC·물품·지역·균열 테마·전문 기술).

### 3.4 `content/titles/*.yml`
```yaml
t_ten_thousand:
  name: "<c:gold>만 번째 사냥꾼"   # 팔레트 태그만, 태그 빼고 12자 이내
  description: 업적 「사냥 장부」 금장
  source: achievement            # achievement | reputation | season | quest | rift | codex | special | token
  order: 100
  hidden: false                  # true: 얻기 전에는 목록에 없음
  cost: 0                        # >0: 꾸밈 증표로 교환 가능(token 출처는 필수, hidden 과 함께 못 씀)
```
검사: 아무도 주지 않는 칭호는 경고(quest·special 출처와 교환 칭호는 제외), 교환 칭호 값이 업적이 주는 증표 총량보다 크면 경고.

### 3.5 `content/factions/*.yml`
```yaml
bellwardens:
  name: 종지기 기사단
  order: 1
  icon: gui/reputation/bellwardens
  description: [두 줄]
  floor: -3000
  thresholds: [0, 300, 1200, 3000, 6000, 10000, 16000, 25000]   # 1..8단계, 최대 8
  ranks: [불신, 낯선 이, …]                                       # 0..8단계 이름(임계값 수 + 1)
  kills: [{activity: kill, key: archbishop_serban, where: {mob_category: cultist}, amount: 60}]
  kill_daily_cap: 450                                              # kills 가 있으면 필수
  titles: {5: bw_friend, 8: bw_honorary}
  rewards: {2: [{item: health_potion_rustwood, amount: 5}]}
  shop: quartermaster                                              # 선택
```

### 3.6 `content/seasons/*.yml`
```yaml
s1_first_frost:
  name: 첫서리 시즌
  description: [두 줄]
  start: "2026-11-30"            # season.zone 의 season.reset-hour 시각
  end: "2027-03-01"              # 그 시각 직전까지
  points_per_tier: 1000
  weekly_count: 5
  weekly:   [{id: hunt, text: "몬스터 <goal>마리 처치", activity: kill, where: {…}, goal: 300, points: 600}]
  seasonal: [{id: s_quests, text: "퀘스트 <goal>건 완료", activity: quest_complete, goal: 20, points: 2500, distinct: false, sum: false}]
  rewards:  [{tier: 1, gold: 1000}, {tier: 5, bounty_token: 12}, {tier: 3, item: health_potion_rustwood, amount: 5}, {tier: 30, title: s1_frost_walker}]
  finish_title: s1_finisher
```
검사: 기간 순서와 시즌 겹침, 목표 id 중복, 보상 하나에 종류 하나, 물품·칭호 존재, 보상 없는 단계 경고, 한 시즌 최대 점수로 마지막 단계에 닿을 수 없으면 경고.

시즌 일정(엔딩 뒤 성장, 빈틈 없이 14주씩 이어 붙임. `SeasonScheduleTest` 가 이어짐·1년 이상·시즌별 고유 주간 목록·칭호·꾸밈을 검사):

| id | 이름 | 기간 | 무대 | 45단계 장신구 | 꾸밈(8·18·26·40단계) |
|---|---|---|---|---|---|
| `s1_first_frost` | 첫서리 | 2026-11-30 ~ 2027-03-01 | 설원·항구 | 곪은 가시 반지 | 항구 고양이 |
| `s2_thaw` | 해빙 | 2027-03-01 ~ 2027-06-07 | 잿빛 늪 | 젖은 염주(약화 번짐) | 이끼빛 염료·등불 두꺼비·오디빛 염료·늪 물소 |
| `s3_dry_wind` | 마른 바람 | 2027-06-07 ~ 2027-09-13 | 유리 사구·들판 | 대상 길잡이 반지(먼 치명 파편) | 황토 염료·유리 도마뱀·겨자색 염료·사구 활보새 |
| `s4_windup` | 태엽 | 2027-09-13 ~ 2027-12-20 | 녹슨 숲·톱니골 | 태엽 열쇠 목걸이(맞으면 방울새) | 녹물 염료·태엽 딱정벌레·호두나무 염료·태엽 사슴 |
| `s5_casting` | 주물 | 2027-12-20 ~ 2028-03-27 | 공허 심연·무너진 종탑·설원 | 주물공 반지(보호막 중 반격) | 잿빛 염료·종탑 비둘기·청동 염료·놋쇠 태엽말 |

칭호는 시즌마다 15·30단계와 완주(50단계) 셋(첫서리는 30·완주). 다음 시즌을 붙일 때는 마지막 시즌 `end` 를 새 시즌 `start` 로 쓴다.

## 4. 명령어 · 권한

| 명령 | 별칭 | 권한 | 설명 |
|---|---|---|---|
| `/성좌 [보드]` | `constellation` | 없음 | 공명 성좌 창 |
| `/도감` | `codex` | 없음 | 도감 창 |
| `/업적` | `achievements` | 없음 | 업적 창 |
| `/칭호` | `titles` | 없음 | 칭호 창 |
| `/평판` | `reputation` | 없음 | 평판 창 |
| `/시즌` | `season` | 없음 | 시즌 기록 창 |
| `/rpgprog info <player>` | `rprog` | `resona.admin` | 성장 요약 |
| `/rpgprog open <player> <menu>` | | `resona.admin` | 대상에게 창 열기 |
| `/rpgprog paragon <player> <n>` | | `resona.admin` | 공명 레벨 n 올리기(최고 레벨 필요, LevelService 로 경험치를 줘 실제 레벨업 경로를 탐) |
| `/rpgprog constellation clear <player>` | | `resona.admin` | 모든 성좌 무료 초기화 |
| `/rpgprog codex reset <player>` · `codex lore <player> <id>` | | `resona.admin` | 도감 초기화 · 이야기 해금 |
| `/rpgprog codex kills <player> <mob\|all> <n>` | | `resona.admin` | 도감 처치 수를 바로 정함(검수용: 이야기 해금·알림 없음) |
| `/rpgprog achievement grant <player> <id> [tier]` · `reset <player> <id\|all>` | | `resona.admin` | 업적 지급 · 초기화(칭호·슬롯은 남음) |
| `/rpgprog title grant\|revoke <player> <id>` | | `resona.admin` | 칭호 |
| `/rpgprog reputation add\|set <player> <faction> <n>` · `reset <player>` | | `resona.admin` | 평판 |
| `/rpgprog season points <player> <n>` · `reset <player>` | | `resona.admin` | 시즌 점수(보상 지급) · 이번 시즌 초기화 |
| `/rpgprog states <player>` | | `resona.admin` | 상태형 업적 즉시 확인 |

플레이어 명령은 `commands.player: false` 로 끌 수 있다(NPC·액션으로만 열림).

## 5. 설정 (`modules/progression.yml`)

| 키 | 기본 | 설명 |
|---|---|---|
| `paragon.refund-base` / `refund-per-paragon` | 200 / 20 | 되돌리기 비용 |
| `paragon.reset-multiplier` | 0.5 | 초기화 비용 배수 |
| `codex.milestones.<rank>` | 위 §1.2 | 1부터 오름차순 |
| `codex.bonuses.<분류>` | stat, per-tier, cap | 몬스터 분류 보너스 |
| `codex.item-categories` | weapon … material | 물건 도감 분류와 순서 |
| `codex.flag-check-ticks` | 40 | 깃발 이야기 확인 주기 |
| `achievements.slot-thresholds` | [300, 900, 1800] | 슬롯 보상 점수 |
| `achievements.state-sweep-seconds` | 60 | 상태형 재확인 주기 |
| `achievements.recent` | 12 | 최근 달성 보관 수 |
| `achievements.broadcast` | true | 전체 알림 |
| `titles.nameplate` | true | 이름표 접두사 |
| `season.zone` / `reset-hour` | Asia/Seoul / 6 | 시즌 날짜, 주 교체, 처치 평판 하루 기준 |
| `season.archive-keep` | 12 | 지난 시즌 보관 수 |
| `commands.player` | true | 플레이어 명령 |

## 6. 악용·성능·저장 메모
- 되돌리기·초기화는 골드 출금이 성공해야만 바뀐다. 시작 별 할당·끊어지는 되돌리기는 서버에서 거부한다(클릭 위조 무의미).
- 평판 처치 보상은 세력마다 하루 상한. 퀘스트 평판은 퀘스트 모듈이 한 번만 준다.
- 시즌 `currency_earn` 목표는 `!*:refund`, `!mail` 로 환불·우편 이동을 뺀다. 같은 계정 캐릭터끼리 골드를 우편으로 돌려 목표를 채울 수 없다.
- 시즌 보상은 `rewarded` 단계까지만 지급 기록. 관리자 `season reset` 만 다시 받을 수 있게 한다.
- 단계 보상은 지급 *전에* `rewarded` 를 올리고, 지급 중인 캐릭터는 다시 들어오지 못하게 막는다(골드 입금이 `CURRENCY_EARN` 활동을 다시 발생시켜 `sync` 로 되돌아오기 때문). 시즌이 준 화폐(`reason` 이 `progression:season_tier_` 로 시작)는 시즌 목표에 세지 않는다.
- 계정 데이터(도감, 업적, 칭호)는 쓸 때만 dirty 표시. 읽기는 `peek`/`data().get`.
- 이벤트 하나는 해당 활동을 듣는 업적만 본다(활동별 색인). 메뉴 새로 고침과 상태형 확인은 한 틱에 한 번으로 묶는다.
- 장착 칭호 팀은 모듈 시작 때 이전 실행이 남긴 `rprog_t*` 팀을 지우고, 종료 때 모두 지운다.

## 7. Art requirements (아트 요구 사항)

모델이 팩에 없으면 괄호 속 바닐라 아이템으로 대신하며, 팩에 들어오면 자동으로 쓰인다(`Ui.hasModel`, 팩 zip 의 `assets/resona/items/` 목록).

### 7.1 기존 글리프·모델 (사용만 함)
`menu.bg.constellation`, `menu.bg.codex`, `menu.bg.achievements`(업적·칭호 창), `menu.bg.reputation`, `menu.bg.season`, 대체용 `menu.bg.generic_6`.
`gui/back`, `gui/close`, `gui/cancel`, `gui/info`, `gui/sort`, `gui/slot_locked`, `gui/arrow_prev|next|up|down`, `gui/feature/{codex,achievements,character,market,season}`,
`gui/season_progress`, `gui/season_progress_empty`, `gui/quest/{completed,weekly,main}`, `gui/journal/tab_completed`, `gui/zone/<지역 id>`.

### 7.2 메뉴 배경 레이아웃 (177×221, 6줄)
메뉴 칸 배치는 `tools/pack/gen/menus.py` 가 그린 기존 배경에 맞춘다.

| 글리프 | 내용 |
|---|---|
| `menu.bg.constellation` | 0~4줄 밤하늘을 9×5 칸 뷰포트로 쓴다. 5줄: 45 뒤로, 46·52 보드 넘김, 47·48·50·51 방향, 49 보드 정보, 53 초기화. 배경에는 소켓·연결선이 없다(성운 띠와 별만). 보드는 데이터로 정하고 화면을 움직이므로 노드와 연결선은 §7.3 아이콘이 직접 그린다 |
| `menu.bg.codex` (카탈로그) | 0열 0·9·18·27 탭, 36 분류 필터(물건·이야기 탭에서만). 1번 칸은 그려진 메달 자리라 비워 둔다. 2~8열 × 0~4줄 = 35칸 목록. 45 뒤로, 48·50 쪽 넘김, 49 쪽 번호, 53 요약 |
| `menu.bg.achievements` (카탈로그) | 0열 분류 탭 5칸(분류 9개를 5개씩 두 묶음으로 나눔. 46 은 다음 묶음). 35칸 목록. 45 뒤로, 47 칭호 창, 48·50 쪽, 49 쪽 번호, 51 보기 필터, 53 요약 |
| (칭호 창, 같은 배경) | 0열 탭: 전체/업적/평판/시즌/그 밖(교환 칭호 포함). 35칸 목록(교환 칭호는 클릭 → 확인 화면). 47 칭호 해제, 49 쪽 번호, 53 현재 칭호·보유 증표·꾸밈 전용 안내 |
| `menu.bg.reputation` | 깃발 세 개(1·4·7열). 0줄은 세력 문장. 그 열의 1~4줄은 1~4단계, 오른쪽 열의 1~4줄은 5~8단계. 46·49·52 는 각 세력 상점(있을 때). 47·51 은 세력이 셋보다 많을 때 쪽 넘김, 53 도움말 |
| `menu.bg.season` | 4 시즌 문장. 1줄 주간 목표. 2줄 단계 레일(한 쪽에 9단계). 3줄은 바로 위 단계의 보상. 4줄(37~43)은 시즌 목표. 48·50 레일 넘김, 49 레일 범위, 53 지난 시즌 |

### 7.3 공명 성좌 노드 (`resona:gui/constellation/<kind>_<state>`, 16×16)
state: `lit` 켜짐, `open` 고를 수 있음, `dim` 아직 못 감. 모두 투명 배경, 밤하늘 위에 놓여도 읽히도록 바깥 1px 어두운 테두리.
`open` 은 청록 윤곽(열린 연결선과 같은 색) + 밤하늘색 속(희귀는 금 윤곽, 핵심은 주황 고리)이라 채워진 `lit` 과 GUI 2 에서도 갈린다.

**연결선**: 노드 아이템은 별 + 방향마다 팔 하나를 겹친 합성 모델이다(`minecraft:composite`, 팩 항목 `cmd_overlays`).
`ConstellationMenu` 가 `custom_model_data.strings` 1~4 = 북·동·남·서에 `lit`(양 끝이 켜짐, 금 `gold.4`) / `open`(한쪽만
켜졌고 다른 쪽에 지금 점수를 쓸 수 있음, 청록 `cyan.3`) / `dim`(그 밖, `ink.6` 점선) / 빈 문자열(그 방향 이웃 없음)을 적는다.
0번은 다른 아이콘의 `dim` UI 상태 자리라 비워 둔다. 팔은 별 가운데(열 7·줄 7)에서 칸 밖 1px 까지(모델 −1..17) 가므로 두
노드의 반쪽 팔이 칸 사이 2px 틈 가운데서 만난다. 팔은 별 뒤(z 7..7.25)에 있어 별 몸통이 가리고, 그래서 `open`·고리 아이콘은
속을 밤하늘색으로 채운다. 9×5 화면 밖 이웃으로 가는 팔도 그려 길이 화면 너머로 이어짐을 보인다. 노드 아이템 정의에는
`oversized_in_gui: true` 가 있다(없으면 칸 밖 1px 이 잘린다). 팔 모델: `resourcepack/models/progression/constellation_link_<n|e|s|w>.json`,
아이템 `gui/constellation/link_<방향>_<상태>`, 텍스처 `gui/constellation/link_<상태>`(모두 `tools/pack/art/progression_icons.py` 가 쓴다).

공명 점수가 늘면(관리자 `/rpgprog paragon` 포함) 열려 있는 성좌 창을 바로 다시 그린다(`ProgressionListener.onLevel`).
| 모델 | 설명 (대체) |
|---|---|
| `start_lit` | 시작 별. 은은한 청록 고리 안의 작은 종 모양 별 (신호기) |
| `normal_lit` / `normal_open` / `normal_dim` | 작은 4각 별. 켜짐: 따뜻한 흰빛 / 고를 수 있음: 가는 흰 윤곽만 / 꺼짐: 회색 점 (발광석 가루 / 설탕 / 회색 염료) |
| `magic_lit` / `magic_open` / `magic_dim` | 6각 별, 하늘색. 켜짐: 채움 + 작은 광채 / 윤곽 / 회색 (프리즈머린 수정 / 프리즈머린 조각 / 회색 염료) |
| `rare_lit` / `rare_open` / `rare_dim` | 8각 별, 금빛, 가운데 작은 보석. 켜짐: 채움 / 윤곽 / 회색 (금괴 / 금 원석 / 회색 염료) |
| `keystone_lit` / `keystone_open` / `keystone_dim` | 큰 별 + 바깥 고리(전설 주황). 켜짐: 빛남 / 고리만 / 금 간 회색 (네더의 별 / 자수정 조각 / 메아리 조각) |
| `board_hammer` | 망치자리 문장: 별 다섯으로 그린 망치 (자석석) |
| `board_lighthouse` | 등대자리: 빛줄기 하나를 쏘는 등대 별자리 |
| `board_reed` | 갈대피리자리: 구멍 난 갈대 피리 |
| `board_camel` | 낙타자리: 혹 둘 달린 낙타 옆모습 |
| `board_wolf` | 늑대자리: 고개 든 늑대 머리 |
| `board_belltower` | 종탑자리: 종이 걸린 탑 |

### 7.4 도감 (`resona:gui/codex/…`, 16×16)
| 모델 | 설명 (대체) |
|---|---|
| `tab_monsters` / `tab_monsters_on` | 발톱 자국이 난 장부 (좀비 머리). `_on` 은 같은 그림에 밝은 테두리 |
| `tab_items` / `tab_items_on` | 열린 보물 상자 (상자) |
| `tab_places` / `tab_places_on` | 접힌 지도와 핀 (채워진 지도) |
| `tab_lore` / `tab_lore_on` | 끈으로 묶은 낡은 책 (기록된 책) |
| `unknown` | 물음표가 찍힌 빈 쪽지 (회색 염료) |
| `lore_history` / `lore_places` / `lore_people` / `lore_factions` / `lore_rumors` | 이야기 분류 표지: 금 간 종 / 이정표 / 얼굴 실루엣 / 깃발 / 귀 옆 말풍선 (책, 새 글은 책과 깃펜) |
| `mob/<mob id>` (도감 몬스터 99종 전부 있음) | 몬스터 초상: 공용 틀 안의 흉상 16×16. 틀 테 금속 = 등급(일반 강철, 정예 금, 챔피언 보라, 보스 금 + 붉은 모서리 보석, 월드 보스 금 + 청록 보석), 안쪽 바탕 = 지역 색(들판 이끼, 녹슨 숲 녹, 사구 청록, 설원 남색, 늪 짙은 청록, 심연 보라, 종탑 노을 호박). `tools/pack/art/codex_portraits.py` (docs/ART.md "누락 아트·바닐라 문구 채우기"). 없으면 분류별 바닐라(야수 가죽, 인간형 철 검, 정령 팬텀 막, 구조물 철 블록, 언데드 뼈, 이형 엔더의 눈, 원소 블레이즈 가루, 교단 종) |

### 7.5 업적 (`resona:gui/achievement/…`, 16×16)
| 모델 | 설명 (대체) |
|---|---|
| `category_combat` … `category_secret` (9) | 분류 탭: 교차한 칼 / 나침반 / 오르는 화살표 / 곡괭이 / 금화 더미 / 맞잡은 손 / 균열 문 / 상자 / 닫힌 눈 (철 검, 나침반, 경험치 병, 철 곡괭이, 금괴, 케이크, 엔드 차원문 틀, 상자, 엔더의 눈) |
| `bronze` / `silver` / `gold` | 메달. 리본 달린 둥근 메달, 동·은·금색 (구리 주괴 / 철 주괴 / 금 주괴) |
| `locked` | 빈 메달 자리, 점선 원 (종이) |
| `secret` | 자물쇠 걸린 메달 (회색 염료) |
| 콘텐츠 `icon:` 39종 | `rift, exploration, secret, combat, items, boss, quest, codex, level, smithing, party, gold, bounty, waystone, talk, shop, paragon, legendary, herbalism, forge, fishing, constellation, world_boss, woodcutting, title, skill, shard, season, points, mining, market, lore, jewelcrafting, guild, gem, friends, death, cooking, alchemy`. 각 주제를 나타내는 단일 사물(예: `fishing` 낚싯바늘, `death` 금 간 해골, `world_boss` 왕관 쓴 해골). 없으면 메달 모델/바닐라 |

### 7.6 칭호·평판 (16×16)
| 모델 | 설명 (대체) |
|---|---|
| `gui/title/worn` | 리본 달린 이름표, 금빛 테두리 (금 투구) |
| `gui/title/owned` | 이름표 (이름표) |
| `gui/title/locked` | 빈 이름표 윤곽 (회색 염료) |
| `gui/title/exchange` | 이름표에 작은 금빛 증표 동전이 매달린 그림 — 꾸밈 증표로 바꿀 수 있는 칭호 (증표가 넉넉하면 금 조각, 모자라면 회색 염료) |
| `gui/title/tab_all` / `tab_achievement` / `tab_reputation` / `tab_season` / `tab_other` | 칭호 창 탭: 이름표 묶음 / 메달 / 깃발 / 모래시계 / 책 (이름표, 금 투구, 흰 깃발, 시계, 책) |
| `gui/season/reward_gold` / `reward_bounty_token` / `reward_item` / `reward_title` | 시즌 보상 칸: 금화 더미 / 현상 증표 / 리본 묶은 꾸러미 / 이름표 (금 조각, 에메랄드, 그 아이템의 재질, 이름표) |
| `gui/reputation/bellwardens` | 종지기 기사단 문장: 금 간 종 위 교차한 종망치 (흰 깃발) |
| `gui/reputation/glass_consortium` | 유리 상회 문장: 저울 접시가 유리 렌즈 |
| `gui/reputation/wildbloom` | 들꽃 순례단 문장: 지팡이에 묶인 들꽃 다발 |
| `gui/reputation/rank_current` / `rank_reached` / `rank_locked` | 단계 사다리 칸: 밝은 초록 별 / 채운 초록 칸 / 회색 칸 (라임·초록·회색 색유리판, 받을 보상이 있으면 상자 수레) |

## 8. 번들 콘텐츠
- 성좌 6개(노드 합계 238), 핵심 별 6종 각 1회.
- 도감 97항목: 이야기 26(명소 11 + 대화 깃발·퀘스트·대화·처치), 사냥 메모 71(모든 몬스터).
- 업적 126개 / 297단계(전투 / 탐험 / 성장 / 생활 기술 / 경제 / 교류 / 균열 / 수집 / 비밀).
- 칭호 67개(업적·평판·시즌·퀘스트·균열·도감 56 + 꾸밈 증표 교환 11, 증표 값 합계 270 / 업적이 주는 증표 342).
- 세력 3개, 각 8단계 + 0단계, 칭호 2·보상 5.
- 시즌 2개: `s1_first_frost`(2026-11-30 ~ 2027-03-01), `s2_thaw`(2027-03-01 ~ 2027-06-07). 주간 풀 16, 주당 5, 시즌 목표 6, 50단계.

## 9. 테스트 (`src/test/java/gg/resona/progression`)
| 테스트 | 내용 |
|---|---|
| `BoardGraphTest` | 인접 연결, 할당·되돌리기 규칙, 끊김 판정, 정리(sanitize), 도달 불가 칸 |
| `KeystoneMathTest` | 핵심 별 배수 경계값 |
| `CodexMathTest` | 단계 계산, 다음 목표, 진행률, 보너스 상한, 완성도 % |
| `AchievementLogicTest` | count/sum/max/distinct/state 카운터, 단계 해금 순서, reconcile, 점수·슬롯, 꾸밈 증표(메달 기본값·덮어쓰기·초과 사용 거부·음수 방지), 값 비교 문법 |
| `RankTableTest` | 임계값·0단계·하한·상한·진행률 |
| `SeasonClockTest` | 주 번호, 주간 교체(반복 없음, 결정적), 단계 계산, 날짜 경계 |

## 10. 한계
- 성좌 소켓 노드(보석 끼우기)는 없다.
- 균열 순위표 칭호는 없다. `RiftService` 에 공개 순위 API 가 없어 균열 단계 업적 칭호로 대신한다.
- 꾸밈 증표는 지금 교환 칭호에만 쓴다. 외형 옷장 모듈이 없어서 옷·염료 교환은 없다(`AchievementService.spendTokens` 가 그 연결점).
- `MARKET_SELL` 활동은 선언만 되어 있고 아무 모듈도 쏘지 않아, 그 활동을 쓰는 목표는 넣지 않았다.
- 사냥 흐름(`hunt_flow`) 중첩 수는 HUD 에 표시하지 않는다.
- 위 §7 의 신규 모델은 아직 팩에 없어 바닐라 대체 아이콘으로 보인다.
- 세력은 최대 8단계다(평판 창이 깃발마다 4칸 × 2열을 쓴다).
