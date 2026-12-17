# 전문 기술 모듈 (`profession`)

패키지 `gg.resona.profession`. 채집 4종(채광·벌목·약초 채집·낚시)과 제작 4종(대장 기술·연금술·요리·보석 세공),
숙련도 1–100, 숙련 특성(25/50/75/100), 채집 노드, 낚시 테이블, 작업대 제작(대기열·품질), 요리·탕약 시간제 버프를 맡는다.
의존: `item`(아이템 생성·지급·전리품), `zone`(지역 판정), `hud`(토스트), `combat`(피해 이벤트 → 채집·제작 취소),
`economy`(특성 교체 골드, 낚시 보물 골드), `npc`(대화 액션·조건, 선택). 콘텐츠 디렉터리: `content/professions`,
`content/gathering_nodes`, `content/recipes`, `content/buffs`. 설정: `modules/profession.yml`. 문구: `lang/ko_kr/profession.yml`.

```java
ProfessionService prof = plugin.services().require(ProfessionService.class);
```

## 1. 핵심 개념

- **숙련도**: 전문 기술마다 1–100. 요구 경험치 `toNext(L) = floor(30·L^1.6 + 60·L)`, 100에서 멈춘다(§8, BALANCE.md).
  숙련도보다 10 넘게 낮은 대상(노드·레시피·낚시 테이블 레벨)은 경험치가 줄어든다(회색 보정, 최저 10%).
- **숙련 특성**: 25/50/75/100마다 두 특성 중 하나를 고른다. 특성 효과는 같은 효과끼리 더해지고(`Mastery`), 효과별 상한이
  있다(채집 속도 60%, 제작 속도 60%, 희귀 확률 배율 +500%). 이미 고른 특성은 단계별 골드(`mastery.reset-gold`)로 바꾼다.
  관리자가 숙련도를 단계 아래로 내리면 그 단계 특성은 꺼진다(기록은 남는다).
- **캐릭터 데이터**: `profession.data` → `professions.<id>.{level, xp, perks{"25": perkId, ...}}`,
  `profession.buffs` → `active.{food|elixir}.{item, remainingMs, totalMs, warned}`. 캐릭터별, DB 저장, 재접속 유지.
- **활동 이벤트** (`RpgActivityEvent`, 퀘스트·업적용):
  | Activity | key | amount | context |
  |---|---|---|---|
  | `GATHER` | 노드 id / 낚시 테이블 id | 1 | `profession`, `zone`, `tier` (낚시: `catch` = fish·junk·treasure) |
  | `CRAFT` | 레시피 id | 1 (한 개 완성마다) | `profession`, `quality` (0–4) |
  | `PROFESSION_LEVEL` | 전문 기술 id | 새 숙련도 | — (오른 단계마다 한 번) |
  | `COLLECT` | 아이템 id | 수량 | 채집·낚시·제작 결과물 획득 시 |

## 2. 채집 노드

- **판정**: 노드 여부는 블록 좌표의 결정적 해시(SplitMix64, 월드 시드 소금)와 `density` 로 정한다. 같은 블록은 모든
  플레이어·재시작 후에도 같은 노드다. 지역(zone)별로 정의하며, 한 지역의 같은 블록 위 밀도 합은 1 이하(검증).
- **두 종류**
  - *표시형(promoted, `display` 있음)*: 진짜 블록(드러난 돌, 풀)을 광맥·약초 모양으로 바꿔 보여 준다. 청크가 로드되면
    메인 스레드가 `ChunkSnapshot` 을 찍고 전용 스레드(`Resona-ProfessionScan`)가 열 꼭대기에서 아래로 `scan.band` 블록을
    검사해 색인한다. 결과는 메인 스레드에서 세대(generation)를 확인한 뒤 반영하고, 그 청크를 보는 플레이어에게
    `sendMultiBlockChange` 로 모양을 보낸다. 색인된 노드만 채집할 수 있다(보이지 않는 노드를 캘 수 없게).
  - *일반형(`display` 없음)*: 원목·꽃처럼 블록 자체가 노드. 클릭 때 바로 판정한다(색인 불필요).
  - 블록 설치·파괴 시 해당 청크를 다시 검사한다. `/rpgprof nodes rescan` 은 로드된 청크 전부.
- **채집**: 노드를 우클릭 → 채집 시간(`gather_time` × 숙련 보정 × 특성) 동안 진행 토스트. 움직이면(`gather.move-tolerance`),
  사거리(`gather.reach`)를 벗어나면, 피해를 받으면, 블록이 사라지면 취소. 완료 시 수확물(티어별 수량, 희귀 원석·호박·네잎
  토끼풀), 숙련 경험치, 캐릭터 경험치(`mobXp(지역 레벨) × gather.character-xp × 레벨 차 보정`).
  필요 숙련도 미달이면 `○○ 10 이상 필요` 토스트.
- **고갈은 플레이어(캐릭터)별** — 캔 사람에게만 `sendBlockChange` 로 빈 모양(표시형은 원래 블록, 원목은 껍질 벗긴 원목,
  약초는 공기)을 보내고 `respawn` 초(× 특성) 뒤 되돌린다. 선택 이유: 여러 명이 한 노드를 두고 다투거나 남의 노드를
  가로채지 않는다, 월드를 바꾸지 않으므로 서버가 꺼져도 복구할 것이 없다, 블록 갱신이 다른 플레이어에게 퍼지지 않는다.
  재접속·캐릭터 전환 후에도 유지되고(메모리, 캐릭터 id 기준), 서버 재시작 시 모두 되살아난다.
- **반짝임**: 표시형 노드 중 내 숙련도로 캘 수 있고 고갈되지 않은 것에 전문 기술 색(`sparkle`)의 먼지 입자를
  나에게만 띄운다(`gather.sparkle.*`: 간격·반경·최대 개수).

## 3. 낚시

- 지역마다 낚시 테이블 하나(`type: fishing`). 찌가 떨어진 위치의 지역으로 정한다(겹친 지역은 우선순위 순).
  테이블이 없는 물에서는 입질이 와도 `이 물에는 낚을 게 없습니다`.
- 대기 시간 `fishing.wait-min-ticks`…`wait-max-ticks` 틱 × (1 − 낚싯대 보너스 `fishing.rods`) × (1 − 입질 특성).
- 굴림 순서: 보물(`treasure_chance` × (1 + 희귀 특성)) → 잡동사니(`junk_chance` × max(0.25, 1 − 0.0075·숙련도)) →
  숙련도 이하 물고기 가중치 추첨. 보물은 아이템이나 전리품 테이블(골드 포함, 골드는 지갑으로).
- 바닐라 낚시 전리품·경험치 구슬은 RPG 월드에서 쓰지 않는다. RPG 월드가 아닌 곳의 낚시는 바닐라 그대로다.

## 4. 제작

- **작업대**: 허브(설정 `craft.zone-types`, 기본 `safe_town`)의 블록을 우클릭하면 그 전문 기술 제작 창이 열린다.
  모루·깨진 모루·부서진 모루·대장장이 작업대 = 대장 기술, 양조대 = 연금술, 모닥불·훈연기 = 요리,
  숫돌·지도 제작대 = 보석 세공. 웅크린 창작 모드 + `resona.zone.bypass` 는 바닐라 동작(건축용).
  NPC 대화 액션 `profession: smithing` 등은 NPC 앞 위치를 작업대로 쓴다. `/전문기술` 의 제작법 보기는 열람 전용.
- **제작 창** (`menu.bg.crafting`, 6줄): 레시피 목록 20칸(분류 → 레벨 → id 순, 쪽 넘김), 만들 수 있는 것만 보기 토글,
  재료 6칸(보유/필요), 품질 확률표, 수량 −/+(쉬프트 ±10, 우클릭 최소/최대), 제작 버튼, 대기열(비면 시계, 진행 중이면
  만드는 물건 아이콘 × 남은 수량). 대기열이 재료를 모두 쓰게 되면 제작 버튼은 "남은 재료는 대기열 작업에 쓰입니다"로 바뀐다.
- **대기열**: 플레이어당 `craft.queue-size` 건, 건당 최대 `craft.max-quantity` 개. 한 개씩 순서대로 만들고, 만들 때마다
  재료를 다시 확인해 그때 꺼낸다(미리 잠그지 않으므로 복제·환불 문제가 없다). 작업대에서 `craft.station-range` 를
  벗어나거나 움직이면(`craft.move-tolerance`), 피해·사망·월드 이동·접속 종료 시 남은 작업이 취소된다. 전투 중에는 시작 불가.
- **재료**는 가방 저장 칸 36칸에서만 센다(장비 칸·커서 제외). 장비는 재료가 될 수 없다(검증).
- **품질** 0–4(조악함·평범함·견고함·정교함·걸작): 여유 `margin = 숙련도 − 레시피 레벨 + 100·품질 보정 특성` 으로 굴린다(§8).
  - 장비: `ItemService.generate` — 아이템 레벨 = 캐릭터 레벨을 구간 안으로 맞춘 값 + 품질 보너스(견고 +1, 정교 +2, 걸작 +3),
    등급 = 조악 일반 / 평범 고급 / 견고·정교 희귀 / 걸작 영웅. 품질·제작자 이름 기록, 걸작은 접사 1개 추가.
  - 묶음(물약·요리·주괴 등): 정교 +50%, 걸작 +100% 수량(소수 부분은 확률), 특성 `bonus_output` 은 1개 추가.
  - `material_save` 특성은 한 개를 만들 때 재료를 절반(올림)만 쓴다.
- **직업 장비 레시피**: `output: {gear: weapon_primary|weapon_secondary|helmet|chest|legs|boots|ring|amulet, band: <구간>}`
  은 만드는 캐릭터의 직업에 맞는 장비 정의(`<무기 계열>_<band>`, `<갑옷 종류>_<부위>_<band>`, `ring_<band>`)를 만든다.
  모든 직업의 정의가 있는지 검증한다.

## 5. 요리·탕약 버프

- `content/buffs` 의 키가 아이템 id. 그 아이템을 우클릭하면 손에 든 것 1개를 쓰고 효과가 켜진다.
  요리(`food`) 하나 + 탕약(`elixir`) 하나가 동시에 유지된다. 같은 아이템은 시간 갱신, 다른 아이템은 3초 안에 한 번 더
  써야 교체(실수 방지). 남은 시간은 접속해 있는 동안만 줄고(재접속 유지), 끝나기 `buffs.warn-seconds` 전에 알린다.
- 능력치는 `StatProvider` 로 더한다(캐릭터 전환·해제 시 즉시 다시 계산). 버프 아이템은 `category: material`
  (소모품 규격은 생명력·공명력 회복 전용이라서). 설명 둘째 줄에 수치를 적고, 테스트가 버프 정의와 같은지 확인한다.
- 현재 효과: `/전문기술` 창 아래 두 칸(남은 시간 막대), 적용·만료 토스트.

## 6. 공개 API (`ProfessionService`)

| 메서드 | 설명 |
|---|---|
| `profession(p)`, `recipes(p)`, `recipe(id)` | 정의 조회(레시피는 표시 순서). |
| `nodeAt(block)` | 블록의 채집 노드(표시형은 색인된 것만). |
| `level(s, p)`, `xp(s, p)`, `mastery(s, p)` | 숙련도·경험치·특성 합계. |
| `grantXp(s, p, amount, contentLevel)` | 퀘스트 보상 등 외부 경험치(회색 보정·특성 적용, 실제 지급량 반환). |
| `setLevel(s, p, level)` | 숙련도 설정(경험치 0). |
| `activeBuffs(s)` | 켜진 요리·탕약 효과(`ActiveBuff(kind, def, remainingMs, totalMs)`). |
| `busy(player)` | 채집·제작 중인지. |
| `openOverview(p, back)`, `openCrafting(p, prof, station, back)`, `openMastery(p, prof, back)` | 창 열기(`station` null = 열람). |
| `DATA` | 캐릭터 데이터 키 `profession.data`. |

**NPC 훅**: 대화 액션 `profession` (`profession: <id>` 생략 시 전체 창, 제작 기술이면 NPC 앞 제작, 채집 기술이면 특성 창),
대화 조건 `profession` (`{id: mining, min: 25}`). **액션 레지스트리**: `profession`, `profession:<id>`.

## 7. 콘텐츠 YAML

### 7.1 전문 기술 (`content/professions/*.yml`, 키 = 전문 기술 id 8종 모두 필수)
```yaml
smithing:
  name: 대장 기술
  description: ["모루에서 쇠를 녹이고 두드린다."]
  icon: profession/smithing        # 아이템 모델 (기본값)
  fallback: anvil                  # 모델이 팩에 없을 때 아이콘
  sparkle: "#E07A4A"               # 채집 기술: 노드 반짝임 색
  stations: [anvil, chipped_anvil, damaged_anvil, smithing_table]   # 제작 기술 필수, 다른 기술과 겹치면 오류
  perks:                           # 25/50/75/100 각각 정확히 2개, id 전역 유일
    25:
      - {id: smith_rhythm, name: 망치 박자, effect: craft_speed, value: 0.2, description: ["..."]}
```
효과(`effect`): 채집 `gather_speed`·`yield_double`(일반 수확 2배 확률)·`rare_find`(희귀 확률 배율)·`node_respawn`·`bite_speed`(낚시 전용),
공통 `profession_xp`, 제작 `craft_speed`·`masterwork`·`material_save`·`quality_bonus`(0.05 = 여유 +5)·`bonus_output`. 낚시는 `gather_speed`·`node_respawn` 불가.

### 7.2 채집 노드·낚시 (`content/gathering_nodes/*.yml`)
```yaml
mine_copper_ore:
  type: node                 # node | fishing
  zone: whispering_fields    # 지역 id 또는 별칭
  profession: mining         # mining | woodcutting | herbalism
  tier: 1                    # 1..8
  level: 1                   # 필요 숙련도
  blocks: [stone, andesite]  # 노드가 될 수 있는 진짜 블록
  display: copper_ore        # 보여 줄 모양(있으면 표시형)
  depleted: real             # real(표시형 기본) | air(일반형 기본) | stripped(원목) | <블록>
  density: 0.016             # 후보 블록 중 노드 비율 (0, 1]
  exposed: true              # 공기 등 비차폐 블록과 맞닿아야 함 (표시형 기본 true)
  min_y: -64                 # 선택
  max_y: 320
  respawn: 60                # 5..3600 초
  gather_time: 2.5           # 0.5..30 초
  xp: 30
  sparkle: true              # 표시형 기본 true
  yields:                    # 일반(rare: false) 확정 수확(chance 1) 하나 이상 필수
    - {item: copper_ore, min: 1, max: 2}
    - {items: [rough_ruby, rough_topaz], chance: 0.05, rare: true}   # items = 그중 하나
fish_rustwood:
  type: fishing
  zone: rustwood             # 지역당 하나
  tier: 2
  level: 10                  # 경험치 회색 보정 기준
  fish: [{item: catfish, weight: 6, level: 10, xp: 72}]        # level = 필요 숙련도
  junk: [{item: old_boot, weight: 3}]
  treasure: [{table: forge_gems, weight: 6}, {item: amber_chip, weight: 3}]
  junk_chance: 0.12          # 0..0.5
  treasure_chance: 0.024     # 0..0.25
```

### 7.3 레시피 (`content/recipes/*.yml`)
```yaml
smith_copper_ingot:
  profession: smithing
  category: material         # material weapon armor accessory tool potion elixir food gem forge
  level: 1
  time: 2                    # 개당 초 (0.5..60)
  xp: 18                     # 개당
  ingredients: {copper_ore: 3}            # 1..6종, 개수 1..640, 묶음 아이템만, 중복·자기 결과물 금지
  output: {item: copper_ingot, amount: 1} # 또는 {gear: chest, band: rustwood, item_level: [12, 24]}
```

### 7.4 버프 (`content/buffs/*.yml`, 키 = 아이템 id)
```yaml
grilled_mackerel:
  kind: food                 # food | elixir
  duration: 1800             # 초 (10..86400)
  stats: {damage_percent: 0.01, crit_damage: 0.02}   # 퍼센트 능력치는 소수(0.01 = 1%)
```
아이템은 `category: material` 이어야 한다(장비·소모품이면 오류).

### 7.5 번들 콘텐츠
| 종류 | 수 | 내용 |
|---|---|---|
| 전문 기술 | 8 | 특성 64개 |
| 채집 노드 | 24 | 지역 7곳 × (채광·벌목·약초), 종탑은 7·8티어 둘 |
| 낚시 테이블 | 8 | 루멘 항구 + 사냥터 7곳, 물고기 17종, 잡동사니 3종, 보물(원석 전리품·호박·보호 주문서) |
| 레시피 | 151 | 대장 59(주괴 8, 직업 장비 48, 낚싯대 2, 공명 송곳), 연금 38(물약 16, 탕약 20, 주문서 2), 요리 18, 세공 36(연마 18, 반지 8, 목걸이 8, 재련석 2) |
| 버프 | 38 | 요리 18(공격형·방어형 × 8티어 + 특별 2), 탕약 20(5종 × 4단계) |
| 아이템 | 101 | `items/profession_materials.yml` 61(광석·주괴·원석·원목·송진·호박·약초·물고기·잡동사니), `items/profession_goods.yml` 40(요리·탕약·낚싯대) |

티어 표(채광 / 벌목 / 약초, 지역, 필요 숙련도, 경험치, 재생 시간):

| 티어 | 지역 | 숙련 | XP | 재생 | 채광 | 벌목 | 약초 | 낚시 |
|---|---|---|---|---|---|---|---|---|
| 1 | 속삭이는 들판 (+항구 낚시) | 1 | 30 | 60s | 구리 원석 | 풋나무 원목 | 수레국화 | 붕어·피라미 (항구 고등어·전갱이) |
| 2 | 녹슨 숲 | 10 | 60 | 90s | 철광석 | 녹물 밴 원목 | 갓버섯 | 메기·쏘가리 |
| 3 | 유리 사구 | 22 | 110 | 120s | 금광석 | 바싹 마른 원목 | 선인장꽃 | 모래무지·잉어 |
| 4 | 침묵의 설원 | 35 | 180 | 150s | 은 원석 | 언 원목 | 은방울꽃 | 빙어·열목어 |
| 5 | 잿빛 늪 | 48 | 280 | 180s | 늪 철광석 | 늪나무 원목 | 늪 난초 | 가물치·뱀장어 |
| 6 | 공허 심연 | 60 | 420 | 210s | 흑철광 | 빛 못 본 고목 | 등불버섯 | 눈먼 동굴고기·칠성장어 |
| 7 | 무너진 종탑 | 72 | 600 | 240s | 종동 덩이 | 종탑 단단목 | 바람꽃 | 송어·산천어 |
| 8 | 무너진 종탑 (드묾) | 85 | 850 | 300s | 운철 | 벼락 맞은 고목 | 산삼 | 금빛 잉어 (숙련 85) |

## 8. 공식 (BALANCE.md "전문 기술" 절과 같음)
- 품질 확률(m = max(0, 여유)): 걸작 `clamp(0.01+0.006m, 0, 0.15) + 걸작 특성`, 정교 `clamp(0.06+0.012m, 0, 0.35)`,
  견고 `clamp(0.20+0.012m, 0, 0.40)`, 조악 `clamp(0.18−0.012m, 0, 0.18)`, 평범 = 나머지.
- 채집 시간 = `gather_time × max(0.2, (1 − min(gather.max-level-speed, gather.level-speed × (숙련 − 노드 레벨))) × (1 − gather_speed))`.
- 제작 시간 = `time × (1 − craft_speed)` (최소 5틱).

## 9. 명령어 · 권한
| 명령 | 권한 | 설명 |
|---|---|---|
| `/전문기술` (`/professions`) | 플레이어 | 전문 기술 창(설정 `commands.player`) |
| `/rpgprof setlevel <player> <profession> <level>` (`/rprof`) | `resona.admin` | 숙련도 설정 |
| `/rpgprof addxp <player> <profession> <amount>` | 〃 | 경험치 추가(보정 없음) |
| `/rpgprof info <player>` | 〃 | 숙련도·특성·버프 |
| `/rpgprof perk reset <player> <profession>` | 〃 | 특성 초기화(무료) |
| `/rpgprof buff clear <player>` | 〃 | 요리·탕약 효과 제거 |
| `/rpgprof open <player> <profession>` | 〃 | 제작 창(대상의 위치를 작업대로) 또는 특성 창 열기 |
| `/rpgprof nodes rescan` | 〃 | 로드된 청크 다시 검사 |
| `/rpgprof nodes info` | 〃 | 정의·색인·대기·고갈 수 |
| `/rpgprof nodes near` | 〃 (플레이어) | 반경 6블록 노드 좌표와 바라보는 블록 |

## 10. 설정 (`modules/profession.yml`)
`gather`(move-tolerance, reach, click-cooldown-ms, character-xp, level-speed, max-level-speed, sparkle.interval/radius/max),
`scan`(band, snapshots-per-tick), `fishing`(rods, wait-min-ticks, wait-max-ticks, character-xp),
`craft`(zone-types, station-range, move-tolerance, queue-size, max-quantity, character-xp), `mastery.reset-gold`(25/50/75/100),
`buffs.warn-seconds`, `commands.player`. 범위를 벗어난 값은 경고 후 보정한다.

## 11. Art requirements (아트 요구 사항)

### 11.1 메뉴 배경 글리프 (`resona:menu`, 폭 176, 높이 = 18·rows + 113, ascent 13 — ART.md §9 규약)
없으면 `menu.bg.generic_6` 으로 대신한다(동작은 같다).

| 글리프 | 크기 | 슬롯 배치 |
|---|---|---|
| `menu.bg.professions` | 176×221 (6줄) | 채집 문장 홈 10·12·14·16, 제작 문장 홈 28·30·32·34(각 18×18 홈, 위에 작은 제목판 "채집"/"제작" 새김), 특성 표시 받침 19·21·23·25·37·39·41·43(작은 원형 받침 4점 무늬), 요리·탕약 버프 우물 47·51(둥근 홈 + 아래 가는 시간 막대 홈), NAV6(45 뒤로, 49 요약, 53 도움말). 따뜻한 나무 작업대 + 가죽 바탕, 채집 줄은 녹색 기운, 제작 줄은 주황 기운. |
| `menu.bg.profession_mastery` | 176×221 (6줄) | 4줄(r = 0…3) 사다리: 단계 표식 받침 r·9+1(25/50/75/100 숫자 새김), 두 선택지 홈 r·9+3·r·9+5 사이에 "또는" 갈림 화살표, 줄 사이 세로 연결선. NAV6(45·49·53). |
| `menu.bg.crafting` (기존) | 176×221 | 기존 배치에 **24번 대기열 홈**(모래시계 새김)과 **49번 필터 토글 받침**이 필요. 33번 결과 칸은 품질 별 장식. |

### 11.2 전문 기술 문장 아이템 모델 (`resona:profession/<id>`, 16×16, 메뉴 아이콘)
없으면 `fallback` 바닐라 아이템(곡괭이·도끼·고사리·낚싯대·모루·양조대·모닥불·에메랄드)으로 보인다.

| 모델 | 내용 |
|---|---|
| `profession/mining` | 곡괭이와 금빛 광맥 조각, 테두리 둥근 방패꼴 |
| `profession/woodcutting` | 도끼와 통나무 단면(나이테) |
| `profession/herbalism` | 약초 다발과 작은 낫 |
| `profession/fishing` | 낚싯대와 휜 물고기 |
| `profession/smithing` | 망치와 모루, 불꽃 두 점 |
| `profession/alchemy` | 둥근 플라스크와 김 |
| `profession/cooking` | 국자와 냄비, 김 |
| `profession/jewelcrafting` | 깎은 보석과 확대경 |

### 11.3 아이템 모델 (`resona:material/<id>`, 16×16, 101개)
모델 경로는 아이템 정의 기본값(`category/id` = `material/<id>`). 없으면 괄호 안 바닐라 재질(`items/profession_*.yml` 의
`material`)로 보인다. 물고기는 오른쪽을 보는 옆모습, 요리는 그릇·접시 위 45° 위에서 본 모습, 탕약은 약병 실루엣을 공유하고
색으로 종류를, 병 모양으로 단계를 구분한다(1 작은 병 → 4 질그릇 병).

| 모델 | 이름 | 그림 |
|---|---|---|
| `material/copper_ore` | 구리 원석 | 주황 구리 알갱이가 박힌 회색 돌덩이, 군데군데 청록 녹 |
| `material/copper_ingot` | 구리 주괴 | 붉은 주황 사다리꼴 주괴, 윗면 밝은 하이라이트 |
| `material/iron_ore` | 철광석 | 붉은 줄무늬가 있는 갈회색 돌 |
| `material/wrought_iron_ingot` | 연철 주괴 | 두드린 자국이 있는 탁한 회색 주괴 |
| `material/gold_ore` | 금광석 | 금빛 알갱이가 박힌 모래색 돌 |
| `material/gilt_bronze_ingot` | 금동 주괴 | 청동 몸체에 금박이 벗겨진 주괴 |
| `material/silver_ore` | 은 원석 | 흰 결정 결이 드러난 푸른 회색 돌 |
| `material/silver_ingot` | 은 주괴 | 차가운 흰빛 주괴, 강한 반사 |
| `material/bog_iron_ore` | 늪 철광석 | 검붉은 녹이 굳은 울퉁불퉁한 덩어리 |
| `material/steel_ingot` | 강철 주괴 | 푸른빛 도는 짙은 회색 주괴, 날카로운 모서리 |
| `material/black_iron_ore` | 흑철광 | 빛을 먹는 검은 돌, 희미한 회색 반점 |
| `material/black_iron_ingot` | 흑철 주괴 | 거의 검은 주괴, 가장자리만 흐린 은빛 |
| `material/bell_metal_lump` | 종동 덩이 | 녹청이 앉은 구리빛 쇳덩이, 종 곡면 조각 흔적 |
| `material/bell_metal_ingot` | 종동 주괴 | 따뜻한 황동빛 주괴, 종 문양 각인 |
| `material/meteoric_iron` | 운철 | 표면에 녹은 자국(레그마글립트)이 있는 검갈색 운석 덩이 |
| `material/meteoric_iron_ingot` | 운철 주괴 | 물결 무늬(비드만슈테텐)가 보이는 은회색 주괴 |
| `material/rough_ruby` | 루비 원석 | 흙 묻은 붉은 원석, 한쪽만 깨져 속이 비침 |
| `material/rough_sapphire` | 사파이어 원석 | 흙 묻은 푸른 원석 |
| `material/rough_topaz` | 토파즈 원석 | 흙 묻은 노란 원석 |
| `material/rough_emerald` | 에메랄드 원석 | 흙 묻은 초록 원석 |
| `material/rough_amethyst` | 자수정 원석 | 흙 묻은 보라 원석 결정 다발 |
| `material/rough_diamond` | 다이아몬드 원석 | 흐린 흰 원석, 모서리만 반짝 |
| `material/young_log` | 풋나무 원목 | 밝은 껍질의 가는 통나무, 옅은 나이테 |
| `material/rust_stained_log` | 녹물 밴 원목 | 붉은 녹물 줄이 선 짙은 통나무 |
| `material/dry_log` | 바싹 마른 원목 | 갈라진 회갈색 마른 통나무 |
| `material/frozen_log` | 언 원목 | 서리 낀 가문비 통나무, 단면에 얼음 |
| `material/bog_log` | 늪나무 원목 | 물기 머금은 검녹색 통나무, 이끼 |
| `material/dark_log` | 빛 못 본 고목 | 창백한 껍질, 단면 나이테 매우 촘촘 |
| `material/hard_log` | 종탑 단단목 | 붉은 갈색 단단목, 쇠못 박힌 자국 |
| `material/lightning_log` | 벼락 맞은 고목 | 검게 탄 번개 자국이 갈라진 고목 토막 |
| `material/pine_resin` | 송진 | 호박색 송진 방울 덩어리 |
| `material/amber_chip` | 호박 조각 | 투명한 주황 호박 조각, 안에 작은 벌레 |
| `material/cornflower_herb` | 수레국화 | 파란 수레국화 한 송이와 잎 |
| `material/parasol_mushroom` | 갓버섯 | 갓이 넓게 펴진 연갈색 버섯 |
| `material/cactus_bloom` | 선인장꽃 | 분홍 선인장꽃, 꽃잎에 물방울 |
| `material/lily_of_valley` | 은방울꽃 | 흰 종 모양 꽃이 줄지어 달린 줄기 |
| `material/marsh_orchid` | 늪 난초 | 푸른 난초 꽃과 진흙 묻은 뿌리 |
| `material/lantern_mushroom` | 등불버섯 | 청록으로 희미하게 빛나는 버섯 (발광 픽셀 2–3개) |
| `material/windflower` | 바람꽃 | 흰 바람꽃, 꽃잎이 한쪽으로 휘날림 |
| `material/wild_ginseng` | 산삼 | 잔뿌리가 많은 사람 모양 뿌리와 붉은 열매 |
| `material/four_leaf_clover` | 네잎 토끼풀 | 네 잎 토끼풀 한 줄기 |
| `material/mackerel` | 고등어 | 푸른 등 줄무늬 고등어 |
| `material/horse_mackerel` | 전갱이 | 꼬리 쪽 가시 비늘이 있는 은빛 전갱이 |
| `material/crucian_carp` | 붕어 | 둥글고 납작한 황갈색 붕어 |
| `material/pale_chub` | 피라미 | 배에 붉은 띠가 있는 가는 피라미 |
| `material/catfish` | 메기 | 긴 수염의 짙은 메기 |
| `material/mandarin_fish` | 쏘가리 | 표범 무늬 쏘가리 |
| `material/sand_gudgeon` | 모래무지 | 모래색 점박이 모래무지 |
| `material/carp` | 잉어 | 큰 비늘 황금 갈색 잉어 |
| `material/smelt` | 빙어 | 몸이 반투명한 작은 빙어 |
| `material/lenok` | 열목어 | 붉은 눈가의 열목어 |
| `material/snakehead` | 가물치 | 뱀 같은 무늬의 검은 가물치 |
| `material/eel` | 뱀장어 | 길게 휜 미끄러운 뱀장어 |
| `material/blind_cavefish` | 눈먼 동굴고기 | 눈 없는 분홍빛 흰 물고기 |
| `material/lamprey` | 칠성장어 | 옆구리 구멍 일곱 개, 둥근 입의 칠성장어 |
| `material/trout` | 송어 | 붉은 점의 송어 |
| `material/masu_salmon` | 산천어 | 둥근 무늬(파마크)가 있는 산천어 |
| `material/golden_carp` | 금빛 잉어 | 반짝이는 금빛 잉어 (글린트 없이 밝은 하이라이트) |
| `material/old_boot` | 낡은 장화 | 밑창 구멍 난 젖은 가죽 장화 |
| `material/tangled_line` | 엉킨 낚싯줄 | 엉켜 뭉친 낚싯줄 타래 |
| `material/soggy_branch` | 물먹은 나뭇가지 | 물에 불어 검게 변한 나뭇가지 |
| `material/grilled_mackerel` | 고등어 구이 | 접시 위 노릇한 고등어 구이와 노래풀 잎 |
| `material/steamed_crucian` | 붕어찜 | 김이 나는 붕어찜 접시 |
| `material/catfish_stew` | 메기 매운탕 | 빨간 국물의 매운탕 뚝배기 |
| `material/mandarin_fish_steam` | 쏘가리 버섯찜 | 버섯을 두른 쏘가리찜 |
| `material/carp_skewer` | 잉어 꼬치구이 | 꼬치에 꿴 잉어 토막, 분홍 소스 |
| `material/fried_gudgeon` | 모래무지 튀김 | 바삭한 튀김 한 무더기 |
| `material/fried_smelt` | 빙어 튀김 | 작은 빙어 튀김 다발 |
| `material/lenok_soup` | 열목어 맑은탕 | 맑은 국물에 생선 토막 |
| `material/glazed_eel` | 장어 양념구이 | 윤기 나는 양념 장어 구이 |
| `material/snakehead_broth` | 가물치 곰탕 | 뽀얀 곰탕 뚝배기 |
| `material/smoked_cavefish` | 동굴고기 훈제 | 연기 자국이 밴 훈제 생선 |
| `material/lamprey_hotpot` | 칠성장어 버섯전골 | 청록 버섯이 뜬 전골 냄비 |
| `material/grilled_trout` | 송어 구이 | 통째로 구운 송어 |
| `material/braised_masu` | 산천어 조림 | 짙은 간장빛 조림 |
| `material/golden_carp_sashimi` | 금빛 잉어 회 | 금빛 껍질을 곁들인 회 접시 |
| `material/ginseng_carp_steam` | 산삼 잉어찜 | 산삼이 올라간 잉어찜 |
| `material/harbor_grill_platter` | 항구 모둠 구이 | 생선 세 종이 담긴 나무 쟁반 |
| `material/mushroom_hotpot` | 갓버섯 전골 | 버섯이 넘치는 전골 |
| `material/ox_tonic_1` | 묽은 황소 탕약 | 짙은 갈색 탕약, 작은 약병, 물약 반쯤 |
| `material/ox_tonic_2` | 황소 탕약 | 짙은 갈색 탕약, 약병 가득 |
| `material/ox_tonic_3` | 진한 황소 탕약 | 짙은 갈색 탕약, 진한 색, 코르크 밀랍 봉인 |
| `material/ox_tonic_4` | 오래 달인 황소 탕약 | 짙은 갈색 탕약, 오래된 질그릇 병, 끈으로 묶은 마개 |
| `material/swallow_tonic_1` | 묽은 제비 탕약 | 청록 탕약, 작은 약병, 물약 반쯤 |
| `material/swallow_tonic_2` | 제비 탕약 | 청록 탕약, 약병 가득 |
| `material/swallow_tonic_3` | 진한 제비 탕약 | 청록 탕약, 진한 색, 코르크 밀랍 봉인 |
| `material/swallow_tonic_4` | 오래 달인 제비 탕약 | 청록 탕약, 오래된 질그릇 병, 끈으로 묶은 마개 |
| `material/owl_tonic_1` | 묽은 올빼미 탕약 | 보라 탕약, 작은 약병, 물약 반쯤 |
| `material/owl_tonic_2` | 올빼미 탕약 | 보라 탕약, 약병 가득 |
| `material/owl_tonic_3` | 진한 올빼미 탕약 | 보라 탕약, 진한 색, 코르크 밀랍 봉인 |
| `material/owl_tonic_4` | 오래 달인 올빼미 탕약 | 보라 탕약, 오래된 질그릇 병, 끈으로 묶은 마개 |
| `material/crane_tonic_1` | 묽은 학 탕약 | 흰 은빛 탕약, 작은 약병, 물약 반쯤 |
| `material/crane_tonic_2` | 학 탕약 | 흰 은빛 탕약, 약병 가득 |
| `material/crane_tonic_3` | 진한 학 탕약 | 흰 은빛 탕약, 진한 색, 코르크 밀랍 봉인 |
| `material/crane_tonic_4` | 오래 달인 학 탕약 | 흰 은빛 탕약, 오래된 질그릇 병, 끈으로 묶은 마개 |
| `material/bear_tonic_1` | 묽은 곰 탕약 | 적갈색 탕약, 작은 약병, 물약 반쯤 |
| `material/bear_tonic_2` | 곰 탕약 | 적갈색 탕약, 약병 가득 |
| `material/bear_tonic_3` | 진한 곰 탕약 | 적갈색 탕약, 진한 색, 코르크 밀랍 봉인 |
| `material/bear_tonic_4` | 오래 달인 곰 탕약 | 적갈색 탕약, 오래된 질그릇 병, 끈으로 묶은 마개 |
| `material/oak_fishing_rod` | 나무 낚싯대 | 나무 낚싯대, 손잡이에 줄 감김 |
| `material/steel_fishing_rod` | 강철 낚싯대 | 강철 테 낚싯대, 작은 릴 |

### 11.4 블록 모양
노드 모양은 바닐라 블록(구리·철·금·다이아몬드·심층 철·심층 석탄·심층 구리 광석, 고대 잔해, 수레국화, 갈색 버섯,
선인장꽃, 은방울꽃, 파란 난초, 뒤틀린 균, 옥스아이 데이지, 덤불)을 쓴다. 블록 텍스처를 바꾸면 바닐라 블록 전체가 바뀌므로
별도 블록 아트는 요구하지 않는다.

## 12. 한계
- **빠른 시전 충돌**: 직업 무기를 들고 빠른 시전을 켠 상태로 상호작용 불가 블록(돌·원목·풀)을 우클릭하면 `clazz` 의
  `StanceController` 가 같은 클릭에 스킬도 쓴다(LOW, 취소 여부 무시). 무기를 내려놓거나 빈 손으로 채집해야 한다.
  수정은 `clazz` 쪽에서 `ProfessionService.nodeAt(block)` 이 노드면 빠른 시전을 건너뛰게 하는 것.
- **고갈 기록은 메모리**: 재시작하면 모든 노드가 되살아난다(의도). 다른 서버로 옮기면 유지되지 않는다.
- **표시형 노드는 지표 근처만**: 열 꼭대기에서 `scan.band`(48) 블록 아래까지만 색인한다. 깊은 동굴 벽은 비어 있다.
- **벌목은 지역의 모든 원목 종류**: 지금 월드가 바닐라 지형이라 생물군계와 지역이 맞지 않아, 지역별로 모든 원목을
  그 지역 원목으로 친다. 지형을 지역별로 꾸미면 `blocks` 를 좁힐 것.
- **버프 아이템 툴팁 분류가 "재료"**: 아이템 모듈의 소모품 규격이 회복 전용이라 `category: material` 을 쓴다.
- **HUD 상태 줄 미사용**: HUD 상태 줄은 전투 효과 전용이라 버프는 토스트와 `/전문기술` 창으로만 보인다.
- **재료는 가방 36칸만**: 보관함·우편의 재료는 세지 않는다.
- **전용 메뉴 배경 없음**: `menu.bg.professions`·`menu.bg.profession_mastery` 가 팩에 들어올 때까지 `generic_6` 를 쓴다.
- **평지 테스트 월드**: 돌·원목·풀이 없는 평지라 노드가 거의 없다(지형 작업 이후 자연히 생긴다). 검증은 명령으로 만든 장면에서 했다.
