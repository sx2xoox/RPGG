# NPC 모듈 (`npc`)

마을과 필드에 서 있는 NPC(스킨 입힌 마네킹, 이름표, 고개 돌리기·몸짓, 플레이어별 퀘스트 표식)와 그들이 여는 갈래 대화.
패키지 `gg.resona.npc`. 공개 서비스는 `NpcService`, `DialogueService`. 콘텐츠 디렉터리는 `content/npcs`, `content/dialogues`.

> **대화창은 자체 화면 프레임워크를 쓴다.** ARCHITECTURE 규칙 9에 따라 플레이어 UI에 Paper Dialog API(`showDialog`)는 쓰지 않는다.
> 대화는 `gg.resona.ui.screen.DialogueScreen`(화자 이름, 역할/장소, 48×48 초상, 자동 페이지 나눔, 응답 최대 4개)으로 그리고,
> "다른 용건"은 `ChoiceScreen`, 스킬 초기화 확인은 `ConfirmScreen`으로 연다. 위조·지연 클릭은 ScreenService 세대 토큰과
> 250ms 쿨다운이 막고, 대화 모듈은 추가로 "지금 화면에 그려진 노드"와 거리·캐릭터를 다시 확인한다.

## 1. 핵심 개념

| 개념 | 설명 |
|---|---|
| NPC | `content/npcs/*.yml` 한 항목. 바닐라 `Mannequin` 엔티티 하나 + 이름표 `TextDisplay`(탑승) + 표식 `TextDisplay`(플레이어별). |
| 대화 | `content/dialogues/*.yml` 한 항목. 노드 그래프: 시작 항목 → 노드(대사, 선택지, 다음, 갈래). |
| 플래그 | 캐릭터별 정수 값(`npc.flags`). 대화 선택·일회성 보상 기록. 0이면 지워진다. |
| 만남 | 캐릭터가 대화를 연 NPC 목록. `not_met: <npc>` 로 첫 대화를 분기한다. |
| 훅 | 다른 모듈이 꽂는 열기 대상(`open: shop`), 조건(`custom`), 퀘스트, 추가 선택지. |

### 캐릭터 데이터 `npc.flags` (`NpcCharacterData`)
`flags: Map<String,Integer>`(0..1,000,000), `met: Set<String>`. `DialogueService.DATA` 로 접근. 조건 평가는 `peek`(더티 표시 안 함),
쓰기(플래그·만남·보상)는 `get`.

### 엔티티
- `Mannequin`: `persistent=false`(월드에 저장 안 함), PDC `Keys.NPC_ID`, `immovable`, `invulnerable`, 무음, 중력 없음, 줍기 없음,
  스킨 부위 전부 표시, 장비·손잡이·크기(`Attribute.SCALE`)·자세(서기/웅크림/눕기, 고정). 이름은 이름표가 맡고 바닐라 이름은 숨긴다.
- 스킨: 팩에 `assets/<ns>/textures/<path>.png`(기본 `resona:entity/npc/<id>`)가 있으면 `ResolvableProfile.skinPatch(body, model)`,
  없으면 바닐라 기본 스킨(`minecraft:entity/player/{wide|slim}/<fallback>`). 서버는 시작할 때 플러그인 jar 안의 팩 zip을 읽어 텍스처 목록을 만든다.
  `/rpgnpc reload-skins` 는 목록을 다시 읽고 살아 있는 NPC의 프로필을 다시 입힌다.
- 이름표: `gg.resona.ui.world` 의 글리프 판(`docs/modules/npc_presentation.md` §4). 거리 단계(A 0–4, B 4–8, C 8–16, D 16–32, `nameplate.bands`)마다
  뒤 판 + 앞 글자 디스플레이 한 쌍이 마네킹에 탑승하고, `PlateBands` 가 10틱마다 플레이어의 단계에 맞는 쌍만 `showEntity` 로 보인다.
  A·B 이름(Galmuri 11) + 아이콘·역할(Galmuri 9, 종류 색), C 아이콘 + 이름, D 이름. 종류(`NpcKind`, 역할 아이콘으로 정함)는 양 끝 보석 색과 역할 글자 색.
  NPC별 덮어쓰기 `nameplate.npc.<id>`: `forward`(카메라 쪽으로 당김), `bands`(보일 단계).
  기본값은 시장 노점 상인 여섯(머리 축 위에 랜턴이 달림)에 `forward: 0.6`, nuri(처마)에 `bands: [A, B, C]`.
  서버의 `modules/npc.yml` 에 `nameplate.npc` 키가 없으면 번들 기본값을 쓴다(`npc: {}` 로 모두 끈다).
- 표식: `visibleByDefault=false` `TextDisplay`, 퀘스트 표식 상태 × 거리 단계(A–E)마다 하나씩 필요할 때 만든다. 플레이어에게는 자기 상태와 자기 이름표 단계의 것만
  `showEntity`. 단계마다 배율이 다르고(0.6 … 7.0) 그 단계 판 위에 놓인다. E(32–48)는 판 없이 표식만.
  글리프 `icon.ui.quest_available / quest_turnin / quest_in_progress / quest_repeatable`와 메인 퀘스트용 금 다이아 테두리 변형 `icon.ui.quest_main_*`, 없으면 `npc.marker.*` 글자(메인은 ★를 얹음). 1초마다 위아래로 살짝 흔들림(보간 20틱).
- 고아 정리: 청크 엔티티가 로드될 때(`EntitiesLoadEvent`) 이 모듈 PDC를 단 엔티티 중 지금 관리 중이 아닌 것은 지운다(크래시로 남은 것 포함).

### 자리 잡기
| 종류 | YAML | 규칙 |
|---|---|---|
| 허브 앵커 | `{anchor: bank}` | 앵커 위치·방향 그대로. |
| 마을 앵커 | `{anchor: reedpipe_village.door.store, offset: [4, 2], yaw: -90}` | 대륙 구조물이 내놓는 `<부지>.<앵커>`. 구조물이 지어진 뒤에 자리를 잡는다. 부지 이름은 콘텐츠 검증이, 앵커와 설 자리는 `TownNpcPlacementTest` 가 설계도로 검사한다. |
| 앵커 근처 | `{anchor: plaza, offset: [5, 2]}` | 앵커+오프셋 근처 땅(반경 4칸 나선 탐색) 위. 방향은 앵커 방향(또는 `yaw`). |
| 앵커 정확히 | `{anchor: x, offset: [dx, dy, dz]}` | 앵커+오프셋 정확히. |
| 공명 신전 | `{waystone: id, offset: [dx, dz]}` | 신전 중심 + 오프셋 근처 땅 위, 신전을 바라봄. 신전(7×7) 밖이 되도록 5칸 이상. |
| 명소 | `{poi: id, offset: [dx, dz]}` | 명소 중심 + 오프셋 근처 땅 위, 명소를 바라봄. |
| 좌표 | `{xyz: [x, y, z]}` / `{xz: [x, z]}` | 정확히 / 그 열의 땅 위. `world:` 생략 시 기본 월드. |

땅 찾기는 청크를 절대 로드하지 않는다(대상 3×3 청크가 이미 로드돼 있을 때만). 물·용암·통나무·잎·울타리·담장·선인장·마그마·모닥불은 디딜 곳이 아니고,
머리 위 두 칸이 비어 있어야 한다. 허브 앵커는 허브가 다 지어진 뒤 공개되므로, 그 전에는 "위치 미정"으로 두고 1초마다 다시 시도한다.
청크가 로드되면 다음 틱에 소환하고, 사라진 마네킹·이름표는 `respawn.check-interval-ticks` 마다 복구한다.

### 상호작용
- 오른손 우클릭(`PlayerInteractEntityEvent`, `HAND`만) → `interaction.cooldown-ms` 스로틀 → 캐릭터·생존·거리(`interaction.max-distance`) 확인 →
  대화 시작. NPC가 플레이어 쪽으로 몸을 돌리고 잠깐 웅크려 고개를 숙인다(`gestures.nod`). `RpgActivityEvent(TALK, npcId, 1, {dialogue})` 발행.
- 마네킹·이름표·표식에 대한 피해, 불붙기, 몹 타깃, 끈 묶기, 팔걸이 조작은 모두 취소. 전투 모듈은 `NPC_ID` 엔티티를 무시한다.
- 대화 중 클릭마다: 같은 캐릭터인지, 죽지 않았는지, NPC와 `max-distance` 안인지, 클릭한 노드가 지금 그려진 노드인지 다시 확인한다.
  콘텐츠가 다시 로드돼 노드가 사라졌으면 "대화 내용이 갱신되어 대화 종료".

### 몸짓
- 고개: `look.range` 안 가장 가까운 플레이어를 `look.interval-ticks` 마다 최대 `look.max-step-degrees` 씩 따라 본다(고개 위아래 `look.pitch-limit`).
  아무도 없으면 가끔 옆을 둘러본다(`gestures.glance`). `idle-range` 밖에 플레이어가 없으면 계산하지 않는다.
- 팔 흔들기: `gestures.swing: [min, max]` 틱 간격(대장장이 망치질 등). 생략하면 안 흔든다.

## 2. 공개 API

### `NpcService`
```java
Collection<NpcDef> npcs();  Optional<NpcDef> npc(String id);  List<NpcDef> inZone(String zone);
@Nullable Location location(String id);   // 자리 확정 전 null
@Nullable Entity entity(String id);       // 청크가 언로드돼 있으면 null
@Nullable String npcId(Entity e);  boolean isNpc(Entity e);
void setQuestMarkerProvider(@Nullable QuestMarkerProvider p);   // quest 모듈
void refreshMarkers(Player p);  void refreshMarkers();          // 퀘스트 상태가 바뀌었을 때
boolean talking(Player p);   // 대화 화면 또는 대화에서 연 메뉴(되돌아갈 수 있는 것)가 열려 있을 때
```
`QuestMarkerProvider.marker(PlayerSession, npcId)` → `QuestMarker.NONE / IN_PROGRESS / REPEATABLE / AVAILABLE / TURN_IN`. 1초마다 `markers.range` 안
NPC에 대해 묻고, 바뀐 것만 다시 보낸다. 여러 퀘스트가 걸리면 `QuestMarker.max(a, b)`(우선순위 높은 쪽)를 돌려주면 된다.

### `DialogueService`
```java
void registerAction(String name, ActionHook hook);       // open: <name>
void registerCondition(String type, ConditionProvider p); // custom 조건 <type>: {...}
void setQuestHook(@Nullable QuestActionHook hook);       // quest 조건, quest_accept / quest_turnin
void addExtension(DialogueExtension e);                  // extensions: true 노드에 선택지 추가
boolean open(Player p, String npcId[, String dialogueId, String node]);
void close(Player p);  boolean talking(Player p);  Optional<DialogueDef> dialogue(String id);
int flag(PlayerSession s, String key);  void setFlag(PlayerSession s, String key, int value);  boolean hasMet(PlayerSession s, String npc);
void nod(String npcId);  void revalidate();
static DataKey<NpcCharacterData> DATA;
```

| 훅 | 계약 |
|---|---|
| `ActionHook.open(player, NpcContext, args, back)` | 메뉴를 연다. `back.run()` 은 대화를 그 노드로 되돌린다(대화가 유효할 때만). false = 못 열었음 → 대화 화면 다시 그림. `validate(args)` = 콘텐츠 검증 오류 문구, `unavailable(player, args)` = 잠긴 선택지 툴팁(null 이면 열 수 있음). |
| `ConditionProvider.test(s, args)` / `describe(args)` / `validate(args)` | `custom` 조건 평가, 잠긴 선택지 툴팁 줄, 콘텐츠 검증. |
| `QuestActionHook.state(s, q)` / `accept(s, q, npc)` / `turnIn(s, q, npc)` / `validate(q)` | false 를 돌려주면 대화 진행을 멈추고 노드를 다시 그린다(이유 메시지는 훅이 보낸다). |
| `DialogueExtension.choices(s, NpcContext)` | `extensions: true` 노드에 붙는 선택지(라벨, 툴팁, 아이콘, `onPick`). 빈 칸보다 많으면 "다른 용건 · N개" 하나로 접어 `ChoiceScreen` 으로 연다. 선택하면 대화가 끝나고 `onPick` 이 넘겨받는다. |

이름이 같은 훅을 두 번 등록하면 예외. 내장 조건 키워드(`level`, `flag` …)는 `custom` 형식으로 등록할 수 없다.

### 내장 열기 대상
| 이름 | 인자 | 동작 |
|---|---|---|
| `forge` | `tab: enhance \| gems \| reforge \| salvage` | item 모듈 `ForgeService.open`. 강화는 손에 든 장비를 미리 고름. 뒤로 = 대화. |
| `spec_change` | | class 모듈 전직 비교 화면(변경 모드). 30레벨 미만이면 잠김 사유 표시. |
| `skills` / `talents` | | 스킬 메뉴 / 특성 메뉴. 뒤로 = 대화. |
| `skill_reset` | | `ConfirmScreen`(투자 포인트, 비용, 보유 골드) → `SkillService.reset(s, true)`. |
| `equipment` | | 장비 화면. |

### 코어 행동 레지스트리 (`core.action.ActionRegistry`)
`open: <이름>` 에 등록된 훅이 없으면 같은 이름의 `ActionRegistry` 접두어로 실행한다. economy 모듈이 `shop`, `bank`, `mail`, `market` 을
거기에 등록한다. 인자 변환: `{open: shop, id: outfitter}` → `shop:outfitter`, `{open: bank, shared: true}` → `bank:shared`,
`{open: x, arg: y}` → `x:y`, 인자 없음 → `x`. 인자 둘 이상(arg 제외)은 콘텐츠 오류. 검증은 레지스트리의 인자 검증기를 쓰므로
없는 상점 id 는 부팅 때 오류로 잡힌다. 메뉴의 "뒤로" 는 레지스트리 행동에는 없다(메뉴가 열리면 대화가 끝난다).

예약 이름 `shop, bank, market, mail, guild, rift, bounty_board, reputation_shop, profession, codex, wardrobe, tutorial` 은
담당 모듈이 없어도 콘텐츠 오류가 아니고, 선택지는 잠긴 채 "아직 열리지 않은 기능" 으로 보인다. 예약 조건 타입:
`reputation, profession, achievement, title, guild, codex, season, paragon`.

번들 대화가 여는 상점(`content/shops`): 가론·에미 → `outfitter`, 피오·마사 → `apothecary`, 벤 → `forge_supplier`,
누리 → `quartermaster`, 자하 → `rift_trader`. 평판 상점: `{open: reputation_shop, faction: glass_consortium}`(라힘).

### 이벤트
- `RpgActivityEvent(TALK, <npcId>, 1, {dialogue: <id>})` — 대화 시작.
- `RpgActivityEvent(COLLECT, <itemId>, amount, {source: npc})` — `give_item`.

## 3. 콘텐츠 YAML

### 3.1 NPC (`content/npcs/*.yml`)
```yaml
mira:
  name: 미라                    # 화자 판(104px heading 폰트) 안에 들어가야 함
  role: 등대지기                # 이름표 둘째 줄, 대화 화면 오른쪽 위(장소가 없을 때)
  icon: guide                   # icon.ui.npc_guide (짧은 이름) 또는 글리프 전체 이름
  place: 루멘 등대 아래         # 대화 화면 오른쪽 위(120px), 생략 가능
  zone: lumen_harbor            # 목록·검증용
  location: {anchor: guide}     # §1 자리 잡기
  skin: {model: slim, fallback: alex}   # texture 생략 = resona:entity/npc/<id>
  equipment:                    # main_hand, off_hand, head, chest, legs, feet
    main_hand: {material: LANTERN}      # 또는 {item: <아이템 id>} (RESONA 아이템, 모델 포함)
  pose: standing                # standing | sneaking | sleeping
  look_at: true
  gestures: {swing: [40, 90], glance: true, nod: true}
  scale: 1.0                    # 0.5–1.5 (아이는 0.72~0.85)
  left_handed: false
  body: gudrun                  # 생략 가능: 스킨 대신 이 몬스터의 몸을 입는다(결투가). 자리 비우기는 NpcService.away
  portrait: mira                # screen.portrait.<id>, 생략 = npc id
  dialogue: mira
  voice:                        # 대화하는 NPC 필수 (WRITING.md §4). register, wants 필수
    age: 50대
    origin: 루멘 항구 등대지기 집안
    register: 다정한 해요체
    tics: [등대를 올려다봄, "어휴"]
    wants: 등대 불이 자기 대에서 꺼지지 않는 것
    fears: 안개 낀 밤
    avoid: [거창한 말]
```

### 3.2 대화 (`content/dialogues/*.yml`)
```yaml
garon:
  npc: garon                    # 기본 화자
  start:                        # 위에서부터 조건이 맞는 첫 노드. 마지막은 조건 없는 기본값(필수)
    - {if: {not_met: garon}, node: first}
    - greet
  nodes:
    first:
      text: "손님 무기부터 보자. …쯧."   # MiniMessage, <player> <class> <npc> 치환, 줄바꿈 = 문단
      next: greet               # 선택지 없이 "계속" 하나
    greet:
      text: "골라. 만지는 건 공짜다."
      extensions: true          # 다른 모듈 선택지 자리(이때 선택지는 최대 3개)
      choices:                  # 최대 4개
        - text: "무기 좀 보여 줘."          # 응답 막대 137px(본문 폰트)
          tooltip: ["<c:muted>설명</c:muted>"]
          if: {level: 10}       # 조건이 안 맞으면 숨김
          locked: true          # 숨기지 말고 잠긴 채로 보이며 툴팁에 요구 조건
          actions: [{open: shop, id: outfitter}]   # 머무는 행동들, 그다음 떠나는 행동(open/teleport) 최대 1개
        - text: "요즘 쓸 만한 건?"
          goto: advice          # 다음 노드, end 또는 생략 = 대화 종료
    advice:                     # 갈래 노드: 대사 없이 조건 맞는 첫 노드로 넘어감
      branch:
        - {if: {class: vanguard}, node: advice_vanguard}
        - advice_any
    advice_vanguard: {text: "…", next: greet}
    advice_any: {text: "…", next: greet}
```
노드 키: `speaker`(다른 NPC 이름·초상으로 말하기), `text`, `actions`(들어올 때, 머무는 행동만), `choices`, `next`, `extensions`, `branch`.

### 3.3 조건
| 키 | 예 | 뜻 |
|---|---|---|
| `level` | `10`, `[10, 20]`, `{min, max}` | 레벨 범위 |
| `class` / `spec` | `vanguard`, `[seeker, lasher]` / `breaker`, `none` | 직업 / 전직(`none` = 전직 전) |
| `flag` / `not_flag` | `door`, `{key: door, min: 2, max: 5}`, `{key, value}` / `door` | 플래그 값 |
| `met` / `not_met` | `mira` | 이전 대화에서 만난 적 |
| `item` | `wind_feather`, `{id, amount}` | 인벤토리(보조손 포함) RESONA 아이템 개수 |
| `currency` / `gold` `shard` `bounty_token` `rift_crystal` | `{type: gold, amount: 100}` / `100` | 보유 화폐 |
| `discovered` | `rustwood` | 지역 발견 |
| `quest` | `{id: q, state: [available, ready]}` | 퀘스트 훅 상태(locked, available, active, ready, completed). 훅이 없으면 거짓 |
| `all` / `any` / `not` | `{any: [{class: x}, {level: 30}]}` | 조합. 맵의 여러 키 = all |
| 그 밖의 키 | `reputation: {faction: x, min: 2}` | 등록된 `ConditionProvider`, 없으면 거짓 |

### 3.4 행동
| 행동 | 예 | 비고 |
|---|---|---|
| `set_flag` / `add_flag` / `clear_flag` | `{set_flag: k, value: 2}` / `{add_flag: k, by: -1}` | 0..1,000,000 로 자름 |
| `give_item` | `{give_item: health_potion_fields, amount: 3, once: mira_gift}` | `once` 필수(캐릭터당 한 번). 장비는 1개씩 생성. |
| `open` | `{open: forge, tab: salvage}` | 떠나는 행동 |
| `teleport` | `{teleport: {anchor: spawn}}` / `{teleport: {waystone: fields_wayside}}` | 떠나는 행동. 전투 중 불가. 신전은 도착 지점 |
| `quest_accept` / `quest_turnin` | `{quest_accept: q}` | 퀘스트 훅 |
| `command` | `{command: "rpgzone unlock <player> lumen_plaza"}` | 콘솔 실행, `modules/npc.yml commands.whitelist` 단어 접두어만, `<player>` 외 `<` `>` 금지, 실행마다 로그 |
| `sound` | `{sound: minecraft:block.bell.use, pitch: 1.2}` | 0.5–2.0 |

### 3.5 검증 (`NpcValidator`, 부팅·`/rpgadmin reload` 때)
오류: 모르는 대화·NPC·지역·신전·명소·허브 앵커(앵커는 허브 공개 후)·아이템·직업·전직·사운드·열기 대상, 시작 기본값 없음, 끊긴 `next/goto/branch`,
갈래 노드끼리만 도는 순환, 선택지 수 초과, 선택지+next 동시, 노드 진입 시 떠나는 행동, 떠나는 행동+goto, 떠나는 행동 2개, 음성 카드 없음, 화이트리스트 밖 명령, `give_item` 에 `once` 없음.
경고: 도달 불가 노드, 앞선 기본값이 뒤를 가림, 어디서도 쓰지 않는 대화, 대화가 쓰지 않는 플래그를 조건에서 씀(점 들어간 이름은 다른 모듈 소유로 보고 제외),
없는 역할 글리프, 이름 104px·장소 120px·응답 137px 초과, 화면 폰트가 못 그리는 글자(`?` 로 나옴).

## 4. 명령어 · 권한
`/rpgnpc` (별칭 `/rnpc`), 권한 `resona.admin`.

| 명령 | 동작 |
|---|---|
| `list` | NPC 전부: 이름, id, 상태(소환됨 / 청크 대기 / 위치 미정), 좌표 |
| `tp <npc>` | NPC 앞 두 칸으로 이동(NPC를 바라봄) |
| `respawn [npc]` | 하나 또는 전부 없애고 자리부터 다시 잡아 소환 |
| `reload-skins` | 팩 텍스처 목록 다시 읽기 + 프로필 다시 입히기 |
| `talk <npc> [player]` | 거리 확인 없이 대화 열기 |
| `flags <player>` | 캐릭터 플래그·만난 NPC |
| `setflag <player> <key> <value>` | 플래그 설정(0 = 지움), 표식 갱신 |

## 5. 설정 (`modules/npc.yml`)
`interaction.cooldown-ms`(600), `interaction.max-distance`(8), `look.range`(7), `look.interval-ticks`(4), `look.max-step-degrees`(28),
`look.pitch-limit`(30), `look.idle-range`(24), `nameplate.height`(0.22), `nameplate.hysteresis`(0.5), `nameplate.bands`(A–E 배율), `nameplate.npc`(덮어쓰기), `markers.range`(48),
`markers.bob`(true), `respawn.check-interval-ticks`(20), `commands.whitelist`(["rpgzone unlock"]). `/rpgadmin reload` 로 다시 읽음.

## 6. 성능
- NPC는 32칸 격자(`NpcGrid`)에 넣어 둔다. 고개·몸짓 계산은 `idle-range` 안에 플레이어가 있는 NPC만, 플레이어 탐색은 `getNearbyPlayers`.
- 표식은 1초 주기, 플레이어마다 `markers.range` 안 NPC만 묻고 바뀐 것만 show/hide. 표식 엔티티는 NPC·종류마다 하나를 모두가 공유.
- 자리 잡기·소환은 로드된 청크에서만. 엔티티는 저장하지 않으므로 월드 파일에 쌓이지 않는다.

## 7. Art requirements (아트 요구 사항)

### 7.1 글리프 (기존, 사용만 함)
| 글리프 | 크기(px) | 용도 |
|---|---|---|
| `icon.ui.npc_merchant` | 10×9 | 무기·방어구·물약·잡화·식료품 상인 이름표 |
| `icon.ui.npc_market` | 10×9 | 거래소 관리인 |
| `icon.ui.npc_banker` | 10×9 | 은행원 |
| `icon.ui.npc_blacksmith` | 10×9 | 대장장이 |
| `icon.ui.npc_guild` | 10×9 | 길드 관리인 |
| `icon.ui.npc_guide` | 9×9 | 등대지기 미라, 의뢰 게시판 관리인 누리 |
| `icon.ui.npc_trainer` | 10×9 | 직업 교관 이반, 직업 안내 카심·하늬·도르카·노르만 |
| `icon.ui.npc_rift` | 9×9 | 균열 관리인 |
| `icon.ui.quest_available` / `quest_repeatable` | 8×9 | 머리 위 표식(× 단계 배율 `nameplate.bands[].marker`) |
| `icon.ui.quest_in_progress` / `quest_turnin` | 9×9 | 머리 위 표식 |
| `icon.ui.quest_main_available` / `quest_main_turnin` / `quest_main_in_progress` | 13×13 | 메인 퀘스트 머리 위 표식(!/? + 금 다이아 테두리) |
| (아이콘 없음) | — | 그 밖의 주민·필드 NPC: 이름표 둘째 줄은 역할 글자만 |
| `screen.portrait.frame` | 57×60 | 대화 화면 초상 틀 |
| `screen.portrait.unknown` | 49×48 | 초상이 없는 NPC 대체 |

### 7.2 초상 (신규 필요) — `screen.portrait.<npc id>`, 48×48
대화 화면 왼쪽 틀 안(`Art.PORTRAIT_INNER_X`). 어깨 위 상반신, 정면 3/4, 배경은 틀과 어울리는 어두운 단색. 없으면 `screen.portrait.unknown`.
필요한 id 34개: `garon emi pio ben rahim masa cecil orban felix nuri ivan zaha mira bao esa lu tobi kasim haneui popo gord ona dorka pippin ibra tali norman isu mor bori gren edel seel lupo`.

### 7.3 스킨 (신규 필요) — `assets/resona/textures/entity/npc/<npc id>.png`, 64×64 플레이어 스킨(두 번째 레이어 포함)
`skin.model`(wide = 4px 팔, slim = 3px 팔)에 맞춰 그린다. 없으면 표의 바닐라 기본 스킨.

| id | 이름 | 역할 | 자리 | 모델 / 대체 |
|---|---|---|---|---|
| `garon` | 가론 | 무기상 | anchor `vendor_weapons` | wide / kai |
| `emi` | 에미 | 방어구상 | anchor `vendor_armor` | slim / alex |
| `pio` | 피오 | 물약상 | anchor `vendor_potions` | wide / efe |
| `ben` | 벤 | 잡화상 | anchor `vendor_general` | wide / steve |
| `rahim` | 라힘 | 거래소 관리인 | anchor `vendor_market` | wide / noor |
| `masa` | 마사 | 식료품상 | anchor `vendor_provisions` | slim / makena |
| `cecil` | 세실 | 은행원 | anchor `bank` | slim / zuri |
| `orban` | 오르반 | 대장장이 | anchor `blacksmith` | wide / steve |
| `felix` | 펠릭스 | 길드 관리인 | anchor `guild_hall` | wide / sunny |
| `nuri` | 누리 | 의뢰 게시판 관리인 | anchor `quest_board` | slim / ari |
| `ivan` | 이반 | 직업 교관 | anchor `trainer` | wide / kai |
| `zaha` | 자하 | 균열 관리인 | anchor `rift_gate` | slim / zuri |
| `mira` | 미라 | 등대지기(튜토리얼 안내) | anchor `guide` | slim / alex |
| `bao` | 바오 | 늙은 선원 | anchor `harbor` [9, 0] | wide / steve |
| `esa` | 에사 | 낚시꾼 | anchor `fishing` | slim / sunny |
| `lu` | 루 | 항구 꼬마(크기 0.72) | anchor `plaza` [5, 2] | slim / ari |
| `tobi` | 토비 | 짐마차꾼 | anchor `gate_north` [4, 3] | wide / makena |
| `kasim` | 카심 | 채찍 조련사 | anchor `gate_west` [5, 4] | wide / noor |
| `haneui` | 하늬 | 춤선생 | anchor `lighthouse` [-4, 2] | slim / makena |
| `popo` | 포포 | 목동 아이(0.75) | waystone `fields_wayside` [8, 3] | slim / sunny |
| `gord` | 고드 | 방앗간 주인 | waystone `fields_old_mill` [-9, 3] | wide / steve |
| `ona` | 오나 | 들꽃 순례자 | poi `singing_stones` [7, 6] | slim / makena |
| `dorka` | 도르카 | 벌목장 반장(손가락 하나 없음) | waystone `rustwood_gate` [-8, 4] | slim / zuri |
| `pippin` | 피핀 | 태엽공 | waystone `rustwood_cog_hollow` [8, -3] | wide / efe |
| `ibra` | 이브라 | 상회 측량사 | waystone `dunes_oasis` [-8, 5] | slim / noor |
| `tali` | 탈리 | 사막 길잡이(0.85) | waystone `dunes_mirror_flats` [8, 2] | wide / kai |
| `norman` | 노르만 | 퇴역 부채잡이 | waystone `tundra_bellward_camp` [6, 8] | wide / steve |
| `isu` | 이수 | 기사단 척후병 | waystone `tundra_frozen_choir` [-8, -4] | slim / alex |
| `mor` | 모르 | 늪 뱃사공 | waystone `mire_ember_ferry` [8, 3] | wide / makena |
| `bori` | 보리 | 약초꾼 | waystone `mire_sunken_belltower` [-8, 5] | slim / ari |
| `gren` | 그렌 | 늙은 광부 | waystone `deep_rim` [8, -4] | wide / steve |
| `edel` | 에델 | 교단 이탈자 | waystone `deep_descent` [-8, 3] | slim / zuri |
| `seel` | 세엘 | 종지기 기사 | waystone `belfry_last_landing` [5, 2] | slim / alex |
| `lupo` | 루포 | 파편 밀수꾼 | waystone `belfry_broken_choir` [-5, 4] | wide / noor |

외형 지시는 각 NPC의 `voice`(나이·출신)를 따른다. 예: 오르반 = 그을린 가죽 앞치마와 굵은 팔뚝, 카심 = 사막 상단 두건과 한쪽 귀를 덮은 천,
노르만 = 빛바랜 의장대 망토, 에델 = 교단 회색 옷에서 문장을 뜯어낸 자국.

### 7.4 장비 모델 (기존 사용)
손에 드는 RESONA 아이템(`item:`)은 아이템 모듈의 모델을 그대로 쓴다: `greatsword_fields`, `bellhammer_fields`, `sword_shield_fields`,
`whip_fields`, `twin_fans_fields`, `chain_sickle_rustwood`, `war_fan_tundra`, `bow_tundra`, `sword_shield_belfry`. 나머지는 바닐라 재료(등불, 낚싯대, 망원경, 시계 등).
새 3D 모델은 필요 없다.

## 8. 번들 콘텐츠
- `npcs/lumen_harbor.yml` 19명(허브 기능 NPC 12 + 미라 + 부두·광장·관문 사람들 + 직업 안내 카심·하늬), `npcs/field_zones.yml` 15명(필드 7개 지역 × 2~3명).
- `npcs/town_services.yml` 24명(지역 마을의 상인·대장장이·창고지기·교관, 지역마다 3~5명) + `dialogues/town_services.yml`. 여는 상점은
  `shops/town_shops.yml`. 약재상 툰은 `ember_remedies`, 노르만과 카야는 전직·스킬·특성 창구를 겸한다.
- `dialogues/lumen_market.yml`, `lumen_services.yml`, `lumen_people.yml`, `field_zones.yml` — NPC마다 대화 하나, 노드 약 250개.
- 처음 만남(`not_met`), 직업별 조언(갈래 노드), 레벨별 소문(누리), 플래그 반응(라힘 친분, 포포), 일회성 선물(미라·마사 회복약), 초보 마차(토비, 레벨 1–12).
- 전승: 세력(종지기 기사단, 유리 상회, 들꽃 순례단, 침묵교단), 시원의 종·침묵의 날, 벨카르, 지역 보스·명소 소문을 각자 아는 만큼만, 틀린 말과 섞어서.

## 9. 테스트 (`src/test/java/gg/resona/npc`)
- `content/DialogueGraphTest` — 끊긴 링크, 도달 불가, 기본값, 선택지 한도, 확장 줄, 떠나는 행동, 갈래 노드, 갈래끼리의 순환.
- `content/ParserTest` — 조건·행동·선택지·자리·NPC 기본값과 오류.
- `ConditionsTest`, `FlagsTest` — 조건 평가(범위, 전직 none, 퀘스트·custom 훅 없음), 잠긴 사유, 플래그 자르기·일회성.
- `LogicTest` — 명령 화이트리스트, 시선 계산, 격자, 땅 찾기.
- `BundledNpcContentTest` — 번들 NPC·대화가 실제 지역·아이템·직업·글리프·화면 폰트로 검증해 **오류 0, 경고 0**. 허브 기능 앵커마다 NPC, 지역마다 2~4명.
- `NpcLangTest` — 코드가 쓰는 `npc.*` 키 존재, 팔레트 색만, UI 말투.

## 10. 한계
- 팩에 NPC 스킨·초상이 아직 없어 바닐라 기본 스킨과 `screen.portrait.unknown` 으로 보인다(§7 목록).
- 필드 NPC는 실제 지형 위 땅을 찾는다. 오프셋 반경 4칸 안에 디딜 땅이 없으면 "no ground to stand on" 경고를 한 번 남기고 서지 않는다.
- `guild, rift, bounty_board, reputation_shop` 선택지는 담당 모듈이 훅을 등록하기 전까지 잠겨 보인다.
- 상점 창 제목은 상점 콘텐츠 이름(예: "항구 시장 무구점")이라 말을 건 NPC 이름(가론)과 다르다. 상점 이름을 NPC에 맞추는 것은 economy 콘텐츠 쪽 일.
- 퀘스트 표식·퀘스트 선택지는 quest 모듈이 `setQuestMarkerProvider` / `setQuestHook` / `addExtension` 을 등록해야 나타난다.
