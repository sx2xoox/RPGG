# 아이템 모듈 (`item`)

패키지 `gg.resona.item`. 아이템 정의·인스턴스 생성(희귀도·접사·홈), PDC 인스턴스 데이터, 툴팁 렌더링, 장비(바닐라 방어구 +
장신구 4칸), 장비 스탯 기여·세트 효과, 전리품 테이블, 소유권 있는 바닥 드롭, 물약, 복제 탐지, 대장간(강화·보석·재련·분해·잠금,
§10), 관리자 명령어를 담당한다. 다른 모듈은 `ItemService` 와 `ForgeService` 만 사용한다.

```java
ItemService items = plugin.services().get(ItemService.class);
ForgeService forge = plugin.services().get(ForgeService.class);
```

콘텐츠 디렉터리: `content/items`, `content/affixes`, `content/item_sets`, `content/loot_tables`, `content/gems`, `content/salvage`.
번들 콘텐츠는 서버 데이터 폴더에 없을 때만 복사된다(운영자 수정 보존). 번들 변경을 반영하려면 해당 파일을 지우거나 `tools/test-server.sh --fresh`.
설정: `modules/item.yml`. 문자열: `lang/ko_kr/item.yml`.

---

## 1. 핵심 개념

| 개념 | 설명 |
|---|---|
| 정의 `ItemDef` | `content/items/*.yml` 의 한 항목. 카테고리·부위·무기/방어구 종류·아이템 레벨 범위·희귀도(고정 또는 굴림)·재질·모델 등. |
| 장비(gear) | 카테고리 `weapon, armor, accessory, relic`. 인스턴스마다 고유 UID 와 굴림 데이터(`ItemData` JSON)를 가진다. 겹치지 않는다. |
| 일반 아이템 | `material, consumable, quest, gem, scroll, token, ammo`. 정의만으로 결정되며(UID·데이터 없음) 겹친다. |
| 희귀도 `Rarity` | `COMMON, UNCOMMON, RARE, EPIC, LEGENDARY, MYTHIC`. 무작위 접사 수 0/1/2/3/4/4, 신화는 고유 접사 1개 추가. 세트 아이템은 `set` 필드로 표시(이름·테두리 색 `SET`). |
| 접사 `AffixDef` | `prefix`/`suffix`(무작위), `implicit`(정의 고정), `unique`(전설 고유 + 신화 추가 풀). 티어 T1(약)~T5(강). |
| 세트 `ItemSetDef` | 부위 목록 + 장착 개수별 보너스(2/4). 같은 정의는 한 번만 센다. |
| 전리품 테이블 `LootTable` | 풀 → 엔트리(item, gear, currency/gold, table, nothing). 조건(레벨·직업), 중첩 테이블(깊이 8 제한). |

### PDC (아이템 스택)

| 키 | 타입 | 내용 |
|---|---|---|
| `resona:item_id` (`Keys.ITEM_ID`) | STRING | 정의 id — 모든 커스텀 아이템 |
| `resona:item_uid` (`Keys.ITEM_UID`) | STRING | 인스턴스 UUID — 장비만 |
| `resona:item_data` (`Keys.ITEM_DATA`) | STRING | `ItemData` JSON — 장비만 |
| `resona:item_rsig` | INT | 렌더 서명(콘텐츠·언어 epoch + 데이터 + 툴팁 문맥). 같으면 다시 그리지 않는다. |

`ItemData` JSON (스키마 `v: 1`):

```json
{"v":1,"def":"greatsword_tundra","ilvl":47,"rarity":"epic","dmgMin":512.3,"dmgMax":651.7,"armor":0.0,
 "implicits":[{"id":"implicit_greatsword","tier":2,"value":0.059}],
 "affixes":[{"id":"prefix_strength","tier":3,"value":31.0}, ...],
 "uniques":[],"enhance":0,"sockets":1,"gems":[],"bound":null,"quality":-1,"crafter":null,"created":1765958400000,
 "locked":false,"reforgeIndex":-1,"reforges":0}
```

알 수 없는 필드는 무시, 누락 목록은 빈 목록, 홈 수를 넘는 보석은 버린다. 읽을 수 없는 JSON 은 `read()` 가 비어 있음을 돌려준다.
`locked`(플레이어 잠금), `reforgeIndex`(재련 고정 칸, -1 = 없음, 범위 밖이면 -1 로 정규화), `reforges`(재련 횟수, 비용 증가용)는
대장간이 쓴다. 필드가 없는 기존 데이터는 각각 `false / -1 / 0` 으로 읽힌다.

### 렌더링 규칙

- `item_name`(희귀도 색, 고급·희귀는 첫 접사 이름이 앞에 붙음: "강인한 서리강철 대검"), `lore`(툴팁 본문), `item_model`
  (`resona:<model>` — 번들 팩 `pack/resona-pack.zip` 에 그 모델이 있을 때만. 없으면 바닐라 운반체가 보이고, 팩에 모델이 생기면
  렌더 epoch 가 바뀌어 다음 렌더에서 붙는다. 팩이 번들되지 않은 환경에서는 항상 붙인다), `tooltip_style`(`resona:<희귀도>` / `resona:set`), 빈 `attribute_modifiers`, `tooltip_display` 로 바닐라
  줄(속성·인챈트·내구도·염료 등) 숨김. 내구도·도구·음식·사용 잔여물·물약 내용 컴포넌트는 제거한다.
- 방어구는 `equippable`(asset `resona:<equipment_asset>`, 해당 부위, 디스펜서 장착·피격 내구 감소 없음).
- 소모품은 `consumable`(마시기, `use_time`) + `use_cooldown`(그룹 `resona:cooldown/<group>`).
- 툴팁 순서: 헤더(희귀도·종류·아이템 레벨) → 기본 피해/방어(강화 보너스) → 고정 접사 → 고유 접사 → 무작위 접사(티어 표시,
  T5 는 금색, 재련 고정 칸은 보라색 `◈ 재련`) → 홈 → 세트(부위 장착 여부, 보너스 활성/비활성) → 설명·소모 효과 → 요구 사항(레벨·직업, 미충족은 붉게) →
  설명 문구(168px 자동 줄바꿈) → 잠금(`icon.ui.lock` + "잠김") → 품질·제작자·귀속·판매가.
- 툴팁은 보는 사람 기준(레벨·직업·세트 장착 수)으로 다시 그려진다: 인벤토리 클릭/획득/장착 변경/레벨업/콘텐츠 리로드 시
  `TooltipRefresher` 가 틱당 예산 안에서 처리한다.

---

## 2. 공개 API (`ItemService`)

| 메서드 | 설명 |
|---|---|
| `def(id)`, `defs()`, `affix(id)`, `set(id)`, `hasLootTable(id)`, `lootTableIds()`, `bowAmmo()` | 콘텐츠 조회 |
| `create(defId, amount)` | 일반 아이템 스택(장비 정의는 최소 아이템 레벨로 생성) |
| `generate(defId, itemLevel, rarity, rng)` | 장비 인스턴스 생성. `rarity` null = 굴림, 고정 희귀도 정의는 항상 고정값 |
| `generateRandomGear(ilvl, bias, classFilter, rng)` / `(ilvl, Rarity, classFilter, rng)` / `(ilvl, bias, itemFind, minRarity, classFilter, category, slot, rng)` | 무작위 베이스(`random_drop: true`) 장비 |
| `isCustom(stack)`, `defId(stack)`, `uid(stack)`, `read(stack) → Optional<RpgItemView>` | 판별·조회. `RpgItemView` 는 읽기 전용(피해·방어는 강화 반영 값과 기본 값 모두 제공) |
| `edit(stack[, holder], Consumer<MutableRpgItem>)` | 강화·홈·보석·귀속·품질·제작자·접사 재련(`rerollAffix`, `rerollAffixValue`, `addRandomAffix`). 저장 후 다시 렌더 |
| `render(stack[, player])`, `render(stack, TooltipContext, force)`, `context(player)`, `refreshTooltips(player)` | 툴팁 렌더 |
| `bindIfNeeded(stack, account, BindRule, holder)` | 귀속 규칙 적용 |
| `contributeStats(view, acc)`, `contributeSetBonuses(counts, acc)` | 스탯 기여(장비 모듈 내부에서도 사용) |
| `give(player, stacks...)` | 지급. 넘친 아이템은 `ItemOverflowHandler`(우편) → 없으면 발밑에 소유권 600초 드롭 |
| `openEquipment(player)`, `equipped(player)`, `accessory(player, AccessorySlot)`, `setPieces(player, setId)`, `canUse(player, view)` | 장비 |
| `isTradeable(stack)`, `isSellable(stack)`, `sellValue(stack)` | 거래/상점용. 귀속·잠긴 아이템은 거래 불가, 잠긴 아이템·판매가 0 은 판매 불가(상점·거래 모듈은 반드시 이 둘로 확인) |
| `isLocked(stack)`, `setLocked(stack, holder, locked)` | 플레이어 잠금(분해·판매·버리기·거래 차단). 잠긴 장비는 Q·드롭 클릭으로 버릴 수 없다 |
| `inventoryChanged(player)` | 스택을 직접 고친 뒤 호출: 손에 든 무기 재평가(스탯·귀속) + 툴팁 재렌더 대기열 |
| `reforgeCandidate(stack, index, rng)` | 재련 후보 접사(스택은 바꾸지 않음). 대장간 밖의 재련 연출용 |
| `affixLine(roll, reforged)` | 툴팁과 같은 접사 한 줄(메뉴용) |
| `roll(tableId, LootContext)`, `lootContext(player, level)`, `rollAndDrop(tableId, looter, where, level)`, `dropLoot(looter, where, drops)`, `rollOutcomes(...)` | 전리품 |
| `setOverflowHandler(h)`, `setLootOwnershipHook(h)` | 경제(우편)·소셜(파티 공유) 모듈 연동 |

훅:

```java
items.setOverflowHandler((player, stacks) -> mail.send(player, stacks));      // true = 모두 처리함
items.setLootOwnershipHook((owner, picker) -> party.sameParty(owner, picker)); // 소유 시간 중 타인 줍기 허용 여부
```

몬스터 모듈 사용 예:

```java
items.rollAndDrop("zone_tundra_elite", killer, mob.getLocation(), mobLevel);
```

`LootContext.itemFind` 는 플레이어의 `ITEM_FIND` 스탯에서 온다. 희귀 이상 가중치에 `1 + min(itemFind, 2.5)` 를 곱한다.

### 장비

- **방어구**: 바닐라 방어구 칸(투구/갑옷/각반/장화). 요구 레벨·직업 미충족이거나 타인 귀속이면 우클릭 장착·인벤토리 클릭 장착을
  막고, 그 밖의 경로(디스펜서 등)로 들어가면 다음 틱에 되돌린다. 장착 시 `on_equip` 귀속.
- **무기**: 주 손에 든 무기만 스탯에 기여(요구 사항 충족 시). 직업마다 무기 계열 2종(GDD 0.2) — 주 계열은 기본 피해 100%,
  보조 계열은 피해 배율이 낮은 대신 다른 고정 접사를 가진다.

  | 직업 | 주 계열 (배율 · 고정 접사) | 보조 계열 (배율 · 고정 접사) |
  |---|---|---|
  | 뱅가드 | `greatsword` 대검 (1.0 · 물리 피해%) | `sword_shield` 검과 방패 (0.85 · 피해 감소) |
  | 윈드체이서 | `bow` 활 (1.0 · 치명타 확률) | `daggers` 쌍단검 (0.9 · 공격 속도) |
  | 아르카나 | `staff` 지팡이 (1.0 · 마법 피해%) | `tome` 마도서 (0.9 · 스킬 피해%) |
  | 오라클 | `bellhammer` 종망치 (1.0 · 신성 피해%) | `bellstaff` 성종 지팡이 (0.85 · 치유량) |

  무기 계열별 기본 공격·스킬 동작 차이는 전투/직업 모듈이 `RpgItemView.def().weaponType()` 으로 구분한다.
- **검과 방패의 보조손 방패(표시 전용)**: 주 손 모델은 칼만 그리고(`<id>_blade`), 방패는 `OffhandShieldDisplay`(`item/equip`)가
  보는 사람마다 장비 패킷(`Player#sendEquipmentChange`)으로 왼손에 보여 준다(`weapon/<id>_offhand`, 운반체 종이, PDC
  `offhand_display`). 규칙은 `OffhandShieldRules`: 주 손 모델 `X` 의 `X_offhand` 가 팩에 있고 **실제 보조손이 비었을 때만**,
  들고 있는 본인에게는 서바이벌·모험에서만(크리에이티브는 클라이언트가 보조손 칸을 서버로 되돌려 보내 가짜가 진짜가 될 수 있어 제외).
  서버의 실제 보조손은 언제나 비어 있어 버리기·줍기·복제·저장 대상이 아니다. 갱신 시점: 주 손/보조손 장비 변경(다음 틱), 단축칸 이동,
  다른 플레이어의 추적 시작(`PlayerTrackEntityEvent` 다음 틱), 접속(10틱), 부활·월드 이동(2틱), 게임 모드 변경, 인벤토리
  클릭·닫기(본인 재동기화 덮어쓰기), 2초 점검. 접속 때 표시 표식이 붙은 스택은 인벤토리에서 지우고, 크리에이티브 인벤토리로 들어오면 취소한다.
- **장신구 4칸**: 반지 ×2, 목걸이, 유물. 캐릭터 데이터 `DataKey item.equipment` 에 base64 스택으로 저장. `EquipmentMenu`(6줄
  종이 인형 UI)에서 인벤토리 아이템을 클릭(반지는 빈 칸 우선, 쉬프트/우클릭은 두 번째 반지)해 장착, 장착칸 클릭으로 해제.
  좌/우/쉬프트 클릭만 동작한다(숫자키·F·Q·더블클릭은 무시).
- 스탯 기여는 `StatProvider` 로 등록되며 장비 변경 시 `StatService.markDirty`.
- 캐릭터 전환 시 장신구는 캐릭터 데이터와 함께 바뀐다(세션 attachment 는 전환 시 초기화).

### 바닥 드롭

| 항목 | 값(설정) |
|---|---|
| 소유 시간 | 60초(`drops.owner-seconds`) — 소유자 또는 `LootOwnershipHook` 허용자만 줍기 |
| 소멸 | 300초(`drops.lifetime-seconds`), 비영속 엔티티(재시작 시 남지 않음) |
| 발광 | 고급 이상 장비, 희귀도별 팀 색 |
| 이름표 | 희귀 이상 장비: `TextDisplay` 탑승 엔티티 |
| 빛기둥 + 종소리 | 전설 이상 |
| 화폐 더미 | `currency/<id>_<small|medium|large>` 모델, 줍는 즉시 지갑 입금(`GOLD_BONUS` 적용) |
| 획득 활동 | 전리품 드롭을 주우면 `RpgActivityEvent` `COLLECT`(정의 id, 수량) — 버렸다 줍기 반복으로는 발생하지 않음 |

### 물약

우클릭 사용(마시기 0.8초). 요구 레벨, 그룹별 재사용 대기(클라이언트 쿨다운 표시 포함), 생명력/공명력이 가득 찼으면 사용 거부.
회복량 = `flat + percent × 최대치`.

### 활 탄약

커스텀 활(`minecraft:bow` 운반체)은 화살을 소모하지 않는다. 대신 탄약 아이템(`category: ammo`, 운반체 `minecraft:arrow`,
태그 `bow_ammo` — 번들 `resonant_quiver` "공명 화살통")만 당길 수 있고, 쏠 때 소모되지 않으며 발사된 화살은 주울 수 없다.
커스텀 활을 들거나 당길 때 화살통이 없으면 자동 지급한다(인벤토리가 가득 차면 안내). 바닐라 화살은 커스텀 활에 쓰이지 않고
(물약 화살 효과 차단), 바닐라 활은 화살통을 당기지 못한다. 화살통은 버릴 수 없다. `ItemService.bowAmmo()` 로 정의 조회.

### 복제 탐지

`anti-dupe` 설정에 따라 접속 플레이어의 인벤토리·엔더상자·장신구 칸을 틱당 예산으로 순회해 같은 UID 를 찾는다. 의심 UID 는
관련 플레이어만 다시 확인한 뒤 `[audit]` 로그를 남긴다. `confiscate: true` 면 나중 사본을 회수하고 base64 로 기록한다.

### 바닐라 차단

커스텀 아이템은 설치, 조합, 모루, 대장장이 작업대, 숫돌, 마법 부여, 화로/연료, 양조 연료, 차단 대상 컨테이너(화로류·양조대·
신호기·베틀·지도 제작대·석재 절단기·퇴비통·발사기·공급기·제작기) 투입(클릭·드래그·호퍼 이동)이 불가하다. 도끼/삽/괭이 재질(종망치)은 블록 우클릭 효과(껍질 벗기기 등)가 없다.

---

## 3. 콘텐츠 YAML

파일 하나에 여러 항목(`<id>: {...}`). id 는 소문자 snake_case 이며 타입 안에서 전역 유일.

### 3.1 아이템 (`content/items/*.yml`)

```yaml
greatsword_tundra:
  name: 서리강철 대검
  category: weapon            # weapon|armor|accessory|relic|material|consumable|quest|gem|scroll|token|ammo(material 은 반드시 minecraft:arrow)
  weapon_type: greatsword     # greatsword·sword_shield(뱅가드) | bow(material 은 반드시 minecraft:bow)·daggers(윈드체이서)
                              # | staff·tome(아르카나) | bellhammer·bellstaff(오라클)
  # armor_type: heavy         # heavy(뱅가드·오라클) | light(윈드체이서) | robe(아르카나)
  # slot: helmet              # 방어구 helmet|chest|legs|boots, 장신구 ring|amulet (무기 main_hand, 유물 relic 자동)
  # classes: [vanguard]       # 생략 시 무기/방어구 종류의 직업
  item_level: [40, 54]        # 정수 또는 [min, max] 또는 {min, max}. 1..150
  required_level: auto        # auto = clamp(아이템 레벨, 1, 100) | 정수
  rarity: rolled              # rolled | common..mythic (고정)
  # min_rarity: rare          # 굴림 희귀도의 하한
  material: diamond_sword     # 바닐라 아이템(운반체)
  # model: weapon/greatsword_tundra   # 기본값 <category>/<id> → resona:<model>
  sell_value: 12              # 장비: × (1 + 0.06·ilvl) × (1 + 0.5·희귀도 순번)
  implicits: [implicit_greatsword]
  # unique_affixes: [unique_first_toll_1]
  # set: bellwarden_oath
  # bind: on_equip            # none | on_equip | on_pickup (전설 이상은 최소 on_equip)
  random_drop: true           # 무작위 장비 드롭 베이스 여부
  # drop_weight: 10
  # equipment_asset: tundra_heavy     # 방어구 필수 → resona:<asset>
  # max_sockets: 3            # 0..3, 기본 부위별(무기 3, 투구 2, 갑옷 3, 각반 2, 장화 1, 장신구 1, 유물 0)
  # description: [...]        # 회색 설명 줄
  flavor: 휘두를 때마다 소리가 얼어붙는다.
  tags: [weapon, tundra]
  # glint: true
  # stack: 64                 # 일반 아이템만(1..99)
  # consume: {health_flat: 600, health_percent: 0.16, mana_flat: 0, mana_percent: 0, cooldown: 12, group: health_potion, use_time: 0.8}
  # socket_stats: {crit_chance: 0.02}  # 보석만
```

### 3.2 접사 (`content/affixes/*.yml`)

```yaml
prefix_strength:
  kind: prefix                # prefix | suffix | implicit | unique
  stat: strength              # Stat id (퍼센트 스탯은 소수: 0.05 = 5%)
  name: 강인한                 # 무작위/고유 접사의 이름(고급·희귀 아이템 이름 앞에 붙음)
  # group: strength           # 배타 그룹(기본 stat id) — 한 아이템에 같은 그룹 1개
  weights: {greatsword: 30, bellhammer: 12, heavy: 25, ring: 12, amulet: 12, relic: 8}
  tiers:                      # 오름차순. 무작위 접사는 정확히 5개
    - {ilvl: 1,  min: 3,  max: 6}    # T1
    - {ilvl: 12, min: 10, max: 16}   # T2
    - {ilvl: 30, min: 22, max: 34}   # T3
    - {ilvl: 55, min: 40, max: 56}   # T4
    - {ilvl: 80, min: 60, max: 80}   # T5
```

가중치 키 우선순위: 무기 종류 → 방어구 종류 → 부위(`helmet…relic`) → 카테고리(`weapon, armor, accessory, relic`) → `any`.
명시된 0 은 "불가"다. 고유 접사에 `weights` 가 있으면 신화 추가 접사 풀에 들어간다.
고정·고유 접사도 자기 그룹(기본 = 스탯)을 차지하므로, 한 아이템에 같은 스탯 줄이 두 번 나오지 않는다.

### 3.3 세트 (`content/item_sets/*.yml`)

```yaml
bellwarden_oath:
  name: 종지기의 맹세
  flavor: [침묵의 설원에서 끝까지 종을 지킨 기사들의 갑주.]
  pieces: [bellwarden_oath_helmet, bellwarden_oath_chest, bellwarden_oath_legs, bellwarden_oath_boots, bellwarden_oath_weapon]
  bonuses:
    2: {health_percent: 0.10, damage_reduction: 0.05}
    4: {physical_damage_percent: 0.20, skill_damage_percent: 0.10}
```

각 부위 아이템은 `set: <세트 id>` 를 가져야 한다(검증기가 양방향 확인).

### 3.4 전리품 테이블 (`content/loot_tables/*.yml`)

```yaml
zone_tundra_boss:
  pools:
    - entries: [{type: gold, min: 60, max: 120, level_scale: 0.15}]     # 양 = 기본 × (1 + level_scale × 레벨)
    - rolls: [2, 3]
      entries: [{type: gear, rarity_bias: 1.5, min_rarity: rare, level_offset: 2, class_bias: 0.7}]
    - chance: 0.12
      entries: [{type: table, id: set_bellwarden_oath}]
    - chance: 0.04
      min_level: 25                                                     # 풀/엔트리 조건: min_level, max_level, class: [..]
      entries: [{type: table, id: legendary_named}]
```

| 엔트리 | 필드 |
|---|---|
| `item` | `id`, `amount`(범위), `rarity`(장비 정의의 고정 희귀도 요청), `weight` |
| `gear` | `level_offset`, `rarity_bias`(0..5, 등급마다 ×(1+bias)^순번), `min_rarity`, `class_bias`(0..1 — 처치자 직업 베이스 확률), `category`, `slot`, `weight` |
| `gold` / `currency` | `currency`(gold, shard, bounty_token, rift_crystal), `min`, `max`, `level_scale` |
| `table` | `id` (중첩, 최대 깊이 8, 순환은 검증 오류) |
| `nothing` | `weight` |

장비 엔트리의 아이템 레벨 = 컨텍스트 레벨 + `level_offset` (1..150, 정의 범위로 다시 고정).

#### 번들 테이블 id

| id | 용도 |
|---|---|
| `zone_fields_normal / _elite / _boss` | 속삭이는 들판(1–12) |
| `zone_rustwood_*` | 녹슨 숲(12–25) |
| `zone_dunes_*` | 유리 사구(25–40) — 보스: `windrunner` 세트 12% |
| `zone_tundra_*` | 침묵의 설원(40–55) — 보스: `bellwarden_oath` 세트 12% |
| `zone_mire_*` | 잿빛 늪(55–70) — 보스: `ashen_choir` 세트 12% |
| `zone_deep_*` | 공허 심연(70–85) — 보스: `prism_sage` 세트 12% |
| `zone_belfry_*` | 무너진 종탑(85–100) — 보스: 아무 세트 6% |
| `rift_normal`, `rift_elite`, `rift_guardian` | 균열(레벨 101–150 포함), 균열 결정 |
| `world_boss` | 월드 보스 |
| `shared_potions` | 레벨 구간에 맞는 물약 1개 |
| `legendary_named` | 전설 고유 무기(최소 아이템 레벨 조건) |
| `set_<세트id>`, `set_any` | 세트 부위 |

일반: 골드 65%, 장비 8%, 지역 재료 30%(+상위 재료 10%), 물약 5%. 정예: 골드 100%, 장비 40%(+1레벨, bias 0.6), 재료 1–2개 75%,
물약 15%, 공명편 4%. 보스: 장비 2–3개(희귀 이상, +2레벨) + 45% 영웅 이상 1개, 재료 3–5개, 물약 1–2개, 공명편 3–6, 25레벨 이상
지역은 전설 고유 무기 4%.

---

## 4. 굴림 공식 (`ItemBalance`)

| 항목 | 공식 |
|---|---|
| 무기 피해 | `Balance.weaponDamage(ilvl) × 희귀도 배율 × 계열 배율(WeaponType.damageFactor) × 기본 굴림(0.96–1.04)`, 최소/최대 = ±12% (`WEAPON_SPREAD`) |
| 방어 | `Balance.armorValue(ilvl, 부위 계수) × 희귀도 배율 × 기본 굴림` |
| 강화 | `× Balance.enhanceMultiplier(+0..15)` |
| 희귀도 가중치(‰) | 600 / 280 / 90 / 25 / 4.5 / 0.5, `×(1+bias)^순번`, 희귀 이상 `×(1+min(itemFind,2.5))`, 신화는 ilvl 60 이상 |
| 접사 수 | 0/1/2/3/4/4 (+신화 고유 1), 접두·접미 각각 최대 `ceil(n/2)` |
| 티어 선택 | 사용 가능한 최고 티어로부터의 거리별 50/30/15/4/1, 최고 티어 `×(1+0.1·희귀도 순번)` |
| 값 | 티어 범위 균등, 승천(ilvl 101–150) `×(1 + 0.008·(ilvl−100))`, 표시 정밀도로 반올림 |
| 홈 | 희귀도별 확률(고급 10%·희귀 25%·영웅 40%·전설 45%·신화 50%)로 1개씩 추가, 전설 최소 1·신화 최소 2, 정의 `max_sockets` 이하 |
| 판매가 | 장비 `기본 × (1+0.06·ilvl) × (1+0.5·희귀도 순번)`, 일반 아이템은 개당 기본값 |
| 요구 레벨 | `auto` = `clamp(ilvl, 1, 100)` |

---

## 5. 번들 콘텐츠

| 종류 | 수 | 비고 |
|---|---|---|
| 무기 베이스 | 64 | 8계열(직업당 2) × 8구간(1/12/25/40/55/70/85/100), 각 구간 아이템 레벨 범위, 계열별 고정 접사 |
| 탄약 | 1 | 공명 화살통 |
| 전설 고유 무기 | 12 | 직업당 3(최소 ilvl 25/40·55/85), 고유 접사 2개 + 설명 문구 |
| 방어구 베이스 | 96 | 중갑/경갑/로브 × 4부위 × 8구간, 장비 에셋 `<구간>_<종류>` |
| 장신구·유물 | 24 | 반지/목걸이/유물 × 8구간 |
| 세트 | 4 세트 × 5부위 = 20 | 종지기의 맹세(뱅가드), 모래바람(윈드체이서), 천문대 학자(아르카나), 잿빛 오라클(오라클). ilvl 25–150 |
| 지역 재료 | 21 | 7지역 × 3 |
| 물약 | 16 | 생명력/공명력 × 8구간 |
| 접사 | 85 | 접두 20, 접미 20, 고정 14, 고유 31(전설 24 + 신화 풀 7) |
| 전리품 테이블 | 34 | 위 표 + `forge_gems`, `forge_materials` |
| 보석 | 60 | 6계열 × 10등급(§10.3) |
| 보석 계열 | 6 | `content/gems/gems.yml` |
| 대장간 재료 | 6 | 보호 주문서, 축복 주문서, 공명 송곳, 재련석 3종(ilvl 1–50 / 51–100 / 101–150) |
| 분해 규칙 | 6 | 희귀도별(`content/salvage/salvage.yml`) |

신규 직업(설계 확정·구현 전, `docs/modules/clazz_new_classes.md` §6): 무기 계열 +4(`whip`, `chain_sickle`, `war_fan`, `twin_fans`) × 8구간 = 베이스 +32, 전설 +6, 고정 접사 +4, 고유 접사 +12.

---

## 6. 명령어 · 권한

`/rpgitem` (별칭 `/ritem`), 권한 `resona.admin`.

| 명령 | 설명 |
|---|---|
| `give <player> <id> [n] [rarity]` | 일반 아이템 n개 / 장비는 n = 아이템 레벨 |
| `generate <player> <ilvl> [rarity] [class]` | 무작위 베이스 장비 |
| `loot <player> <table> [level]` | 테이블을 굴려 플레이어 소유 드롭 생성 |
| `drop <table> <level>` | 실행 위치(콘솔은 월드 스폰)에 소유자 없는 드롭 생성 |
| `simulate <table> <level> [count]` | 굴림 통계(화폐 평균, 장비 수·희귀도 분포, 아이템별 평균) |
| `verify` | 모든 정의를 생성(장비는 희귀도 × 최소/최대 레벨)·재판독·재렌더해 오류 보고 |
| `inspect` | 손에 든 아이템의 정의·UID·데이터 |
| `locate <uid>` | 접속 플레이어 중 UID 위치 검색 |
| `equipment <player>` | 장비 창 열기(플레이어용 진입점은 UI 모듈이 `openEquipment` 로 제공) |
| `forge open <player> <enhance\|gems\|reforge\|salvage>` | 대장간 작업대 열기(손에 든 장비를 미리 선택) |
| `forge sim <ilvl> <rarity> [from to [protect [bless]]]` | 강화 비용 몬테카를로(20,000회): 평균 시도·골드·공명편·주문서. 기본 +0→+15, 보호 사용 |

플레이어 명령(권한 없음, 캐릭터 필요): `/대장간`(`/forge`) · `/강화`(`/enhance`) · `/보석`(`/gems`) · `/재련`(`/reforge`) ·
`/분해`(`/salvage`) — `forge.player-commands: false` 면 등록하지 않는다(NPC·메뉴 전용 서버). `/잠금`(`/itemlock`) 은 항상 등록:
손에 든 장비 잠금 전환.
`forge.town-only`(기본 true): 분해를 뺀 네 명령과 작업대 탭 전환은 `SAFE_TOWN` 구역 안에서만 된다. NPC 가 여는 것은 막지 않는다.

---

## 7. 설정 (`modules/item.yml`)

```yaml
drops: {owner-seconds: 60, lifetime-seconds: 300, overflow-owner-seconds: 600, max-tracked: 3000,
        glow-min-rarity: uncommon, label-min-rarity: rare, beam-min-rarity: legendary}
anti-dupe: {enabled: true, interval-seconds: 120, players-per-tick: 2, budget-ms: 1.5, confiscate: false}
tooltips: {refresh-players-per-tick: 8}
forge: {...}   # §10.6
```

---

## 8. Art requirements (아트 요구 사항)

명명·크기 규칙은 `docs/ART.md` 를 따른다. 에셋이 없을 때 코드는 대체 표시를 쓰므로(아이콘 → `▪`, 메뉴 배경 → 바닐라 제목)
아래 목록이 채워질수록 화면이 완성된다. 광원 좌상단, 외곽선 `ink.1`, 팔레트 색만.

### 8.1 글리프 (`resona:icons`, 8×8, ascent 7)

| 글리프 | 크기 | 설명 |
|---|---|---|
| `icon.stat.strength` | 8×8 | 주먹/근육 — `steel` + `gold` 트림 |
| `icon.stat.dexterity` | 8×8 | 깃 달린 화살촉 — `wood`/`steel` |
| `icon.stat.intelligence` | 8×8 | 펼친 책 위 작은 별 — `cyan` |
| `icon.stat.vitality` | 8×8 | 방패 안의 심장 — `hp` |
| `icon.stat.spirit` | 8×8 | 작은 종 + 울림 호 — `gold` + `cyan` |
| `icon.stat.max_health` | 8×8 | 하트 — `hp` |
| `icon.stat.health_percent` | 8×8 | 하트 + 작은 `+` — `hp` |
| `icon.stat.health_regen` | 8×8 | 하트 + 위쪽 화살표 — `hp` + `xp` |
| `icon.stat.max_mana` | 8×8 | 물방울(공명력) — `mp` |
| `icon.stat.mana_regen` | 8×8 | 물방울 + 위쪽 화살표 — `mp` |
| `icon.stat.weapon_damage` | 8×8 | 교차한 대검 — `steel` (툴팁 무기 피해 줄) |
| `icon.stat.damage_percent` | 8×8 | 갈라진 칼끝 — `steel` + `gold` |
| `icon.stat.physical_damage_percent` | 8×8 | 주먹 충격선 — `physical` |
| `icon.stat.magic_damage_percent` | 8×8 | 마름모 결정 — `cyan` |
| `icon.stat.fire_damage_percent` | 8×8 | 불꽃 — `fire` |
| `icon.stat.frost_damage_percent` | 8×8 | 눈 결정 — `frost` |
| `icon.stat.lightning_damage_percent` | 8×8 | 번개 — `lightning` |
| `icon.stat.void_damage_percent` | 8×8 | 소용돌이 구멍 — `void` |
| `icon.stat.holy_damage_percent` | 8×8 | 빛살 십자 — `holy` |
| `icon.stat.skill_damage_percent` | 8×8 | 동심원 울림 + 별 — `cyan` |
| `icon.stat.elite_damage_percent` | 8×8 | 해골 + 왕관 — `vio` + `gold` |
| `icon.stat.crit_chance` | 8×8 | 과녁 — `fire` 중심 |
| `icon.stat.crit_damage` | 8×8 | 깨진 과녁/폭발 별 — `fire` |
| `icon.stat.attack_speed_percent` | 8×8 | 칼 + 속도선 — `steel` |
| `icon.stat.armor_penetration` | 8×8 | 방패를 뚫는 창끝 — `steel` |
| `icon.stat.life_steal` | 8×8 | 피 한 방울 + 송곳니 — `hp` |
| `icon.stat.armor` | 8×8 | 방패 — `steel` + `gold` 테두리 (툴팁 방어 줄) |
| `icon.stat.fire_resistance` | 8×8 | 방패 + 불꽃 — `fire` |
| `icon.stat.frost_resistance` | 8×8 | 방패 + 눈 결정 — `frost` |
| `icon.stat.lightning_resistance` | 8×8 | 방패 + 번개 — `lightning` |
| `icon.stat.void_resistance` | 8×8 | 방패 + 소용돌이 — `void` |
| `icon.stat.holy_resistance` | 8×8 | 방패 + 빛살 — `holy` |
| `icon.stat.damage_reduction` | 8×8 | 두꺼운 방패 + 아래 화살표 — `steel` |
| `icon.stat.dodge_chance` | 8×8 | 잔상 실루엣 — `cyan.2` |
| `icon.stat.thorns` | 8×8 | 가시 덩굴 — `wood` + `hp` |
| `icon.stat.move_speed_percent` | 8×8 | 날개 달린 장화 — `leather` |
| `icon.stat.cooldown_reduction` | 8×8 | 모래시계 — `gold` + `cyan` 모래 |
| `icon.stat.healing_percent` | 8×8 | 십자 + 잎 — `xp` |
| `icon.stat.xp_bonus` | 8×8 | 위쪽 화살표 별 — `xp` |
| `icon.stat.gold_bonus` | 8×8 | 동전 더미 — `gold` |
| `icon.stat.item_find` | 8×8 | 돋보기 + 보석 — `steel` + `rare` |
| `icon.currency.gold` | 8×8 | 금화(이미 있음) — 판매가 줄 |
| `icon.ui.socket_empty` | 8×8 | 빈 홈: 마름모 홈(`ink.0` 바닥 + `ink.3` 턱) |
| `icon.ui.socket_filled` | 8×8 | 채운 홈: 같은 테두리 + `cyan` 보석 |
| `icon.ui.lock` | 8×8 | 자물쇠 — `steel` 몸통 + `gold` 고리. 툴팁 "잠김" 줄(이미 있음) |
| `icon.ui.tier_dot` / `icon.ui.tier_dot_empty` | 5×5 (ascent 6) | 강화 단계 점: 채운 원(흰색 — 코드가 `primary`/`accent` 로 물들임) / 빈 원 테두리. 강화 미리보기 15칸 줄(이미 있음) |
| `icon.currency.shard` | 8×8 | 공명편(이미 있음) — 대장간 비용·분해 수익 줄 |
| `menu.bg.forge_enhance` · `forge_gems` · `forge_reforge` · `forge_salvage` | 176×222 (6줄), `resona:menu` | 대장간 4작업대 배경(이미 있음, `docs/ART.md §14.2` 슬롯 맵 그대로 사용) |
| `menu.bg.equipment` | 176×222 (6줄), `resona:menu`, ascent 13 | 장비 창 배경: 잉크 패널. 왼쪽 열(칸 1,10,19,28 = 투구·갑옷·각반·장화), 오른쪽 열(칸 7,16,25,34 = 목걸이·반지·반지·유물), 가운데 칸 40 = 무기, 하단 칸 49 = 능력치 요약, 53 = 안내. 가운데(칸 3–5, 12–14, 21–23, 30–32) 영역에 캐릭터 실루엣(종 모티프 프레임) — 칸 자리는 18×18 홈, 나머지 칸은 배경과 같은 색(칸 테두리 없음) |

### 8.2 툴팁 스타일

`resona:common, uncommon, rare, epic, legendary, mythic, set` — `docs/ART.md §7` 에 이미 정의·구현됨.

### 8.3 아이템 모델 (`resona:<경로>`, 16×16, 전설·세트 무기는 32×32 쇼케이스 또는 3D 권장)

| 경로 | 수 | 설명 |
|---|---|---|
| `weapon/greatsword_<구간>` | 8 | 대검. 구간: `fields`(투박한 철), `rustwood`(녹철·톱니), `dunes`(유리날, 하늘색 반사), `tundra`(서리강철, 흰 서리), `mire`(잿빛 처형검, 그을음), `deep`(공허강철, 보라 균열), `belfry`(금 종 문양), `resonant`(청록 공명 결정) — handheld |
| `weapon/bow_<구간>` | 8 | 활. 같은 구간 테마. 바닐라 `pulling_0..2` 당김 상태 모델 포함(`minecraft:bow` 운반체) |
| `weapon/staff_<구간>` | 8 | 지팡이(handheld_rod). 머리 부분 결정/불꽃이 구간 테마 |
| `weapon/bellhammer_<구간>` | 8 | 종망치(handheld). 머리가 작은 종 형태 |
| `weapon/sword_shield_<구간>` | 8 | 한손검 + 왼쪽에 겹친 원형/카이트 방패를 한 모델에(handheld, 3D 권장). 방패 문양이 구간 테마 |
| `weapon/daggers_<구간>` | 8 | 엇갈린 단검 한 쌍(handheld). 손잡이 감은 천·날 소재가 구간 테마(전갈침, 서리 송곳니, 촉수 등) |
| `weapon/tome_<구간>` | 8 | 펼치지 않은 두꺼운 책 + 걸쇠(handheld). 표지 장식이 구간 테마(프리즘 보석, 서리 악보, 공허 눈) |
| `weapon/bellstaff_<구간>` | 8 | 긴 지팡이 끝에 매단 작은 종(handheld_rod). 종 재질이 구간 테마 |
| `ammo/resonant_quiver` | 1 | 가죽 화살통 + 청록 공명 결정 화살 깃(`leather` + `cyan`). 바닐라 `minecraft:arrow` 운반체 |
| `weapon/<전설 id>` | 12 | `first_toll`(첫 울림: 금 간 종 문양 대검), `frozen_vow`(얼음 결정이 박힌 대검), `bellsplitter`(갈라진 종 조각 칼날), `whisper_of_wind`(깃털 장식 활), `glass_tear`(유리 눈물방울 활), `silent_volley`(보라 침묵교단 장궁), `prism_heart`(프리즘 심장 지팡이), `ashen_hymn`(재불꽃 지팡이), `eye_of_hollow`(공허의 눈 지팡이), `dawn_bell`(새벽빛 작은 종망치), `mire_requiem`(녹슨 장송 종망치), `last_toll`(금 간 대종 망치) |
| `armor/<heavy|light|robe>_<helmet|chest|legs|boots>_<구간>` | 96 | 인벤토리 아이콘 |
| `armor/<세트id>_<helmet|chest|legs|boots>`, `weapon/<세트id>_weapon` | 20 | 세트 부위 아이콘(세트별 공통 문양) |
| `accessory/ring_<구간>`, `accessory/amulet_<구간>`, `relic/relic_<구간>` | 24 | 반지·목걸이·유물 |
| `material/<id>` | 21 | `wind_feather, echo_rat_pelt, song_grass, rust_bark, cog_spider_leg, rusted_gear, glass_sand, scorpion_stinger, prism_shard, frost_fang, frost_wolf_pelt, silent_ice_core, ash_bell_shard, toad_gland, mire_peat, void_tendril, hollow_dust, abyss_pearl, bell_fragment, silent_vow_seal, belfry_oil` |
| `consumable/health_potion_1..8`, `consumable/mana_potion_1..8` | 16 | 물약 병. 구간이 오를수록 병이 크고 장식이 늘어남(1 작은 유리병 → 8 금테 공명 결정 병). 생명력 `hp`, 공명력 `mp` 액체 |
| `currency/gold_small`, `gold_medium`, `gold_large` | 3 | 바닥 금화 더미(동전 1–3 / 작은 더미 / 큰 더미) |
| `currency/shard_small|medium|large`, `currency/bounty_token_*`, `currency/rift_crystal_*` | 9 | 다른 화폐 더미 |
| `gui/slot_helmet`, `gui/slot_chest`, `gui/slot_legs`, `gui/slot_boots`, `gui/slot_main_hand`, `gui/slot_ring`, `gui/slot_amulet`, `gui/slot_relic` | 8 | 장비 창 빈 칸 실루엣(`ui.1` 단색 윤곽, 16×16) |
| `gui/slot_locked` | 1 | 자물쇠(캐릭터 미선택) |
| `gui/equipment_stats` | 1 | 능력치 요약 버튼(두루마리 + 저울) |
| `gui/info` | 1 | 안내 버튼(금 테두리 `?`) |
| `gem/<ruby\|sapphire\|topaz\|emerald\|amethyst\|diamond>_<1..10>` | 60 | 보석. 계열 색: 루비 `fire` 적색, 사파이어 `frost` 청색, 토파즈 `lightning` 황색, 에메랄드 `uncommon` 녹색, 자수정 `void` 보라, 다이아몬드 `holy` 백금. 등급 진행: 1 깨진 조각(무광, 금 간 모서리) → 2 금 간 원석 → 3 흐린 원석 → 4 작은 컷 → 5 표준 컷 → 6 다듬은 다면 컷 → 7 빛나는(하이라이트 2점) → 8 무결점(큰 다면 + 반짝임) → 9 왕실(금 물림 받침) → 10 노래하는(금 받침 + 청록 울림 고리 + 은은한 빛). 운반체: redstone, prismarine_crystals, glowstone_dust, emerald, amethyst_shard, diamond |
| `scroll/protection` | 1 | 보호 주문서: 말린 양피지 + `steel` 방패 밀랍 인장 |
| `scroll/blessing` | 1 | 축복 주문서: 말린 양피지 + `gold` 종 인장 + `holy` 빛 |
| `material/resonant_drill` | 1 | 공명 송곳: 놋쇠 손잡이 송곳, 끝에 `cyan` 공명 결정 |
| `material/reforge_stone_1` · `_2` · `_3` | 3 | 재련석: 숫돌 모양 돌 + 결정 맥. 1 회색 돌·`uncommon` 녹색 맥, 2 청회색·`rare` 청색 맥, 3 흑요석·`epic` 보라 맥 + 빛 |
| `currency/gold_large`, `currency/shard_large` | (위 화폐 더미와 공유) | 대장간 비용 칸 아이콘(없으면 금괴·프리즘 결정 운반체) |
| `gui/socket_empty` (선택) | 1 | 열린 빈 보석 홈 덮개(16×16, 가운데 투명 — 배경의 홈 그림을 살림). 없으면 배경 그림만 보인다(배경 글리프도 없으면 회색 유리판) |

대장간 메뉴가 쓰는 기존 GUI 모델: `gui/back`, `gui/close`, `gui/info`, `gui/confirm`(실행), `gui/cancel`(실행 불가·유지),
`gui/toggle_on` / `gui/toggle_off`(잠금 칸), `gui/slot_locked`(미개방 홈·고정 칸·닫힌 칸), `gui/slot_main_hand`(빈 입력 칸),
`gui/rarity/<희귀도>`(재련 접사 홈, 분해 등급 일괄 선택), `gui/feature/forge_<enhance|gems|reforge|salvage>`(탭, 분해 결과).
모델이 팩에 없으면 바닐라 대체 아이템(모루·자수정·대장장이 작업대·숫돌·색 유리판 등)으로 그린다.

### 8.4 장비(방어구) 에셋 (`resona:<asset>`, 64×32 `humanoid` + `humanoid_leggings`)

| 에셋 | 설명 |
|---|---|
| `<구간>_heavy` (8) | `fields`(사슬), `rustwood`(녹철 판금), `dunes`(유리강 — 하늘색 반사판), `tundra`(서리강철 — 흰 서리 가장자리), `mire`(잿빛 강철 — 그을음), `deep`(공허강철 — 보라 균열), `belfry`(종탑 수호자 — 금 종 문양), `resonant`(관문 수비대 — 청록 결정) |
| `<구간>_light` (8) | 가죽·천 경갑. 같은 구간 테마, 두건 |
| `<구간>_robe` (8) | 로브·고깔. 같은 구간 테마, 천 재질 |
| `set_bellwarden_oath` | 금 간 종 문장 중갑(`steel` + `gold`) |
| `set_windrunner` | 바람 문양 경갑(`leather` + `cyan`) |
| `set_prism_sage` | 프리즘 무늬 로브(`cloth` + 무지갯빛 결정은 `cyan`/`epic` 램프로) |
| `set_ashen_choir` | 잿빛 오라클 중갑(`steel` 어두운 톤 + `holy`) |

**직업 변형과 3D 투구** (`ItemModels` 색인 + `ItemStacks.apply(…, holderClass)`, 디자인은 `docs/ART.md` "방어구 디자인 언어"):

- 팩에 `assets/resona/items/<model>__<직업>.json` 이 있으면 그 직업 소지자의 방어구는 그 모델을, `assets/resona/equipment/<asset>__<직업>.json`
  이 있으면 그 장비 에셋을 쓴다(예: `heavy_chest_tundra__cantor`, `tundra_heavy__cantor` — 오라클의 망토). 없으면 기본값. 고르는 기준은
  `TooltipContext.classId()`(렌더 시점 소지자)이고 렌더 서명에 선택한 모델·에셋이 들어가므로 직업이 바뀌면 다음 갱신에서 다시 그린다.
- 투구의 아이템 정의 최상위 모델이 `minecraft:select` on `minecraft:display_context` 이면 3D 투구로 본다: `equippable` 에 `asset_id` 를
  넣지 않는다 → 클라이언트 `CustomHeadLayer` 가 아이템 모델의 `head` 표시로 머리에 그린다(인벤토리·손·바닥은 같은 정의의 평면 아이콘).
- 팩을 읽을 수 없으면(단위 테스트, 팩 없는 jar) 변형도 3D 투구도 없다 — 기존 동작 그대로. 조회는 로드 때 만든 집합에서만 한다.

---

## 9. 한계

- 고유 접사는 스탯 기반이다(전투 효과를 바꾸는 특수 능력은 전투/스킬 모듈의 훅이 생기면 확장).
- 장신구는 장비 창으로만 장착한다(핫바 우클릭 장착 없음).
- 대장간 작업대는 플레이어 인벤토리(보관 27칸 + 핫바 9칸)의 장비만 다룬다. 착용 중 방어구·장신구 칸은 대상이 아니다(벗은 뒤 작업).
- 강화 대상은 기본 피해 또는 방어가 있는 장비(무기·방어구)뿐이다. 장신구·유물은 강화 대신 보석·재련으로 키운다.
- 분해는 한 번에 9개(3×3 칸)까지. 바닐라 인벤토리 칸을 서버에서 강조 표시할 방법이 없어 선택한 장비는 작업대 격자에 보인다.
- 강화·보석·재련·분해 거래는 서버 로그 `[forge]`(+10 이상·하락, 전설 이상 분해)와 지갑 사유(`forge:*`)로 남는다. 별도 DB 감사 테이블은 없다.

---

## 10. 대장간 (`gg.resona.item.forge`)

강화·보석(홈 개방·장착·회수·합성)·재련·분해·잠금. 네 작업대는 한 프레임(6줄, `menu.bg.forge_*`)을 공유하고 탭 46/47/51/52 로 오간다.

### 10.1 공개 API (`ForgeService`)

| 메서드 | 설명 |
|---|---|
| `open(player, ForgeTab, back)` / `open(player, tab, back, Selection)` | 작업대 열기. `back` = 45번 칸 동작(null 이면 닫기). `Selection` 으로 장비 미리 선택(분해 탭은 무시). 캐릭터 없으면 안내 |
| `heldSelection(player)` | 손에 든 장비의 `Selection`(장비가 아니면 null) — NPC 대장장이가 `open(p, ENHANCE, back, heldSelection(p))` 로 사용 |
| `toggleHeldLock(player)` | `/잠금` 과 같음 |
| `config()`, `catalog()` | 현재 설정(`ForgeConfig`), 역할·보석·분해 색인(`ForgeCatalog`: 보호·축복 주문서, 송곳, 재련석, 보석 계열) |
| `gemFamilies()`, `gemFamily(gemId)`, `gemRank(gemId)` | 보석 계열 조회(등급 1–10, 없으면 0) |
| `actions()` | `ForgeActions` — UI 없이 쓰는 계획/확정 API: `planEnhance/commitEnhance`, `planSocket/commitSocket`, `planInsert/commitInsert`, `planRemove/commitRemove`, `planCombine/commitCombine`, `planReforge/commitReforgeRoll/commitReforgeAccept`, `planSalvage/commitSalvage`, `salvageRefusal`, `toggleLock`. `plan*` 은 아무것도 바꾸지 않고 비용·보유량·막는 이유(`blockers`, 번역된 문구)를 돌려준다 |
| `busy(player)`, `gate(player)` | 강화 연출 중 여부 / 작업 1회 허용(연출 중·`action-cooldown-ms` 이내면 거부음과 함께 false) |

활동 이벤트(`RpgActivityEvent`): `ENHANCE`(key = 장비 정의 id, amount = 결과 단계, context `success`, `result`
= success/fail_keep/fail_protected/fail_drop, `from`), `GEM_COMBINE`(key = 결과 보석 id, amount = 결과 등급, context `count`),
`SALVAGE`(장비마다, context `rarity`, `item_level`), `COLLECT`(합성으로 얻은 보석·분해 추가 재료, context `source`; 돌려받은 보석은 제외).
지갑 사유: `forge:enhance`, `forge:socket`, `forge:unsocket`, `forge:gem_combine`, `forge:reforge`, `forge:salvage`(+ `:refund`).

### 10.2 안전 설계

- **장비는 인벤토리에 그대로 둔다.** 작업대는 `Selection`(칸 번호 + UID + `ItemData` JSON 스냅숏)만 기억하고, 모든 확정
  단계에서 같은 칸에 같은 UID·같은 데이터의 1개 스택이 있는지 다시 확인한다. 다르면 아무것도 바꾸지 않고 "장비가 옮겨지거나
  바뀜"으로 거부한다. 작업대가 아이템을 맡아 두지 않으므로 창 닫기·접속 종료·캐릭터 전환·서버 중단 어느 시점에도 분실·복제가
  없다. 작업대가 열려 있는 동안 플레이어 인벤토리의 모든 클릭은 메뉴 서비스가 취소한다(숫자키·Q·더블클릭·드래그 포함).
- 미리보기와 확정 사이에 장비가 바뀌면(다른 작업대의 결과 등) 화면은 UID 로 장비를 다시 찾아 새 상태로 다시 그린다. 확정은
  항상 플레이어가 마지막으로 본 스냅숏 기준이다.
- **지불은 전부 또는 전무.** 골드·공명편을 모두 확인한 뒤 차감하고, 두 번째 차감이 실패하면 첫 번째를 돌려준다. 재료(주문서·
  송곳·재련석·보석)는 보유량을 확인한 뒤 뒤쪽 칸부터 정확한 수만큼 뺀다(장비 스택은 세지 않음).
- **강화**: 확률 굴림과 지불은 연출(기본 32틱, 망치질 4번)이 끝나는 순간에만 일어난다. 연출 중 창을 닫거나 나가거나 캐릭터를
  바꾸면 비용 없이 취소된다. 연출 중에는 다른 대장간 작업·탭 이동이 막힌다.
- **클릭 연타**: 메뉴 120ms 스로틀 + 플레이어별 `action-cooldown-ms`(기본 300ms). 같은 확정이 두 번 실행돼도 두 번째는 바뀐
  스냅숏 때문에 거부된다. 실행·잠금·재련 유지 버튼은 마우스 클릭(좌·우·쉬프트)만 받는다(숫자키·Q·F·더블클릭·휠 클릭 무시).
- **확정 순서**: 결과를 장비 사본에 먼저 적용해 보고(실패하면 아무것도 지불하지 않음), 재료 → 화폐 순으로 차감한 뒤 사본을
  같은 칸에 써 넣는다. 화폐 차감이 실패하면 뺀 재료를 돌려준다. 재련 적용은 그 칸의 접사가 굴릴 때의 접사와 같을 때만 된다.
- **인벤토리 가득**: 보석 회수·합성은 빈 칸이 없으면 시작하지 않는다. 분해 결과·연속 합성 결과는 `give`(넘치면 우편 → 소유권
  있는 바닥 드롭).
- **잠금**: 잠긴 장비는 분해 목록에 들어가지 않고(`salvageRefusal`), `isTradeable`/`isSellable` 이 false, Q·드롭 클릭으로 버릴
  수 없다. 손에 든 장비·다른 계정 귀속 장비도 분해할 수 없다. 착용 중 방어구 칸(36–39)은 작업대가 받지 않는다.
- 로그: `[forge]` — +10 이상 결과·단계 하락, 전설 이상 분해(플레이어·정의·UID).

### 10.3 콘텐츠

**보석 계열** (`content/gems/*.yml`):

```yaml
ruby:
  name: 루비
  color: fire               # 팔레트 태그(메뉴 이름 색)
  ranks: [gem_ruby_1, gem_ruby_2, ..., gem_ruby_10]   # 2–10개, 1등급부터. 각 항목은 category: gem + socket_stats 인 아이템
```

| 계열 | 주 스탯(1→10등급) | 보조 스탯(1→10등급) | 운반체 |
|---|---|---|---|
| 루비 | 힘 4 → 56 | 화염 피해 1% → 8% | redstone |
| 사파이어 | 지능 4 → 56 | 냉기 피해 1% → 8% | prismarine_crystals |
| 토파즈 | 민첩 4 → 56 | 번개 피해 1% → 8% | glowstone_dust |
| 에메랄드 | 활력 4 → 56 | 최대 생명력 25 → 480 | emerald |
| 자수정 | 정신 4 → 56 | 공허 저항 20 → 560 | amethyst_shard |
| 다이아몬드 | 화염·냉기·번개·공허·신성 저항 각 12 → 285 | 신성 피해 1% → 8% | diamond |

주 스탯 등급별: 4, 7, 11, 15, 20, 26, 32, 39, 47, 56. 희귀도: 일반 ×2, 고급 ×2, 희귀 ×2, 영웅 ×2, 전설, 신화. 판매가 `5 × 3^(등급−1)`.
드롭은 1–7등급(레벨 구간별, `forge_gems` 테이블), 8–10등급은 합성으로만.

**대장간 역할 아이템** — 태그로 지정(`content/items/forge.yml`):

| 태그 | 요구 | 번들 |
|---|---|---|
| `forge_protection` | `category: scroll` | `scroll_protection` 보호 주문서(희귀) |
| `forge_blessing` | `category: scroll` | `scroll_blessing` 축복 주문서(영웅) |
| `forge_drill` | 일반 아이템 | `resonant_drill` 공명 송곳(희귀) |
| `forge_reforge` | 일반 아이템, `item_level` 구간이 1–150 을 겹침·빈틈 없이 덮음 | `reforge_stone_1` [1,50] · `_2` [51,100] · `_3` [101,150] |

같은 태그가 여럿이면 id 순 첫 번째를 쓴다. 역할이 비면 해당 기능은 "이 서버에서 사용할 수 없는 기능"으로 막힌다(검증 경고).

**분해 규칙** (`content/salvage/*.yml`, 희귀도마다 정확히 하나):

```yaml
salvage_rare:
  rarity: rare
  shards: 4                 # 장비 1개당 floor(shards × (1 + ilvl_scale × 아이템 레벨)) + 강화 환급
  ilvl_scale: 0.02
  extras:                   # 장비마다 독립 굴림. item_level 구간 밖이면 굴리지 않음
  - {item: reforge_stone_1, chance: 0.12, item_level: [1, 50]}
  - {item: resonant_drill, chance: 0.02, amount: 1}          # amount: 정수 또는 [min, max] (1..64)
```

번들 공명편: 일반 1 · 고급 2 · 희귀 4 · 영웅 8 · 전설 16 · 신화 24 (ilvl 50 에서 ×2, 100 에서 ×3). 강화 환급 = 그 단계까지
명목 공명편의 30%. 박힌 보석은 모두 돌려준다.

**검증**(`ForgeContentValidator`): 계열의 등급 아이템 존재·`category: gem`·`socket_stats`·한 계열에만 소속, 계열 등급 수 ≤
`combine-gold` 길이 + 1, 계열 없는 보석 경고, 분해 희귀도 중복·누락, 추가 재료 존재·장비 아님·스택 한도, 역할 태그 카테고리,
재련석 구간 연속성.

### 10.4 규칙과 비용 (기본 설정)

**강화** (+0 → +15, 확률 `Balance.enhanceSuccess`): +1~+6 100%, +7 90%, +8 80%, +9 70%, +10 60%, +11 50%, +12 40%,
+13 30%, +14 20%, +15 10%. 실패: 목표 +7~+9 는 유지, +10 이상은 한 단계 하락(보호 주문서 사용 시 유지). 축복 주문서 +10%p
(실패할 수 있는 시도에서만 소모), 보호 주문서는 하락할 수 있는 시도에서만 소모. 대상: 기본 피해 또는 방어가 있는 장비.

| 목표 | 일반 ilvl 10 (골드 / 공명편) | 희귀 ilvl 50 | 전설 ilvl 100 |
|---|---|---|---|
| +1 | 50 / 0 | 195 / 0 | 440 / 0 |
| +4 | 98 / 2 | 381 / 3 | 859 / 4 |
| +7 | 191 / 8 | 744 / 16 | 1,678 / 25 |
| +10 | 373 / 17 | 1,453 / 32 | 3,278 / 51 |
| +13 | 728 / 26 | 2,838 / 50 | 6,403 / 80 |
| +15 | 1,137 / 33 | 4,434 / 64 | 10,004 / 102 |

시뮬레이션(`/rpgitem forge sim`): 전설 ilvl 100 +0→+15 보호 사용 시 평균 시도 34회·골드 약 20만·공명편 약 2,300·보호 주문서 24.5장.

**보석**: 홈 최대치 = min(정의 `max_sockets`, 3, 희귀도 상한 1/1/2/2/3/3). 개방 = 공명 송곳 1 + 골드 300/1,200/4,000 +
공명편 6/15/40(n번째 홈), 각각 × (1 + 0.02·ilvl). 장착은 무료(보석 1개 소모). 회수 = 골드 25 × 2^(등급−1), 보석은 돌려받는다.
합성 = 같은 보석 3개 + 골드(60, 150, 360, 850, 2,000, 4,500, 10,000, 22,000, 48,000 — 1→2 … 9→10). 1–7등급 100%, 8→9·9→10 70%,
실패 시 재료 1개만 사라지고 2개는 남는다. 쉬프트 클릭 = 재료·골드가 허락하는 만큼 최대 64회 연속.

**재련**: 무작위 접사(접두·접미) 하나를 고르면 같은 종류·같은 아이템 레벨 풀에서 새 접사를 굴린다. 현재 접사의 그룹과 장비의
다른 모든 접사(고정·고유 포함) 그룹은 제외 → 배타 규칙 유지. 첫 재련한 칸이 고정 칸(`reforgeIndex`)이 되고 이후 그 칸만 재련
가능. 비용은 굴릴 때 지불(재련석 1 + 골드 80 × (1+0.12·ilvl) × (1+0.25·희귀도 순번) × min(3, 1+0.1·재련 횟수)), 결과를 보고
"새 접사 적용" 또는 "기존 접사 유지"(창을 닫아도 유지). 후보는 서버에만 있고 적용 시 콘텐츠로 다시 검증(`replaceAffix`: 종류·가중치·
티어·값 범위·그룹).

**분해**: 9개 묶음. 영웅 이상(`confirm-min-rarity`)·귀속·+7 이상·보석 장착 장비가 섞이면 실행 버튼이 경고를 보이고 5초 안에
두 번 눌러야 확정된다(묶음이 바뀌면 다시 처음부터).

### 10.5 작업대 화면 (`docs/ART.md §14.2` 슬롯 맵)

공통: 19 입력(선택 장비, 클릭 = 해제), 25 결과 미리보기, 38·42 비용(통화 아이콘·보유량, 부족하면 붉게), 40 실행(가능 =
`gui/confirm`, 불가 = `gui/cancel` + 막는 이유 목록, 클릭하면 첫 이유를 채팅으로), 45 뒤로/닫기, 탭 46 강화 · 47 보석 · 51 재련 ·
52 분해(현재 탭 반짝임), 49 잠금 토글(`gui/toggle_on/off`), 53 안내. 인벤토리에서 쉬프트+우클릭 = 그 장비 잠금 전환(모든 탭).

| 탭 | 칸 |
|---|---|
| 강화 | 13 보호 주문서 사용 토글(보유 수·이번 시도에 쓰이는지), 22 축복 주문서 토글, 25 = +1 단계 적용 결과(실제 툴팁) + 단계 점 15개·피해/방어 변화·성공 확률·실패 결과, 연출 중 진행 막대 |
| 보석 | 21–23 홈(보석 클릭 = 회수 선택, 미개방·불가 칸 표시), 31 공명 송곳(홈 개방 선택), 13 장착 대기 보석(인벤토리 보석 클릭), 25 작업 후 결과. 장비 없이 보석 클릭 = 합성 모드(19 재료, 21–23 재료 3개, 25 다음 등급·확률, 42 재료 수) |
| 재련 | 4·13·22·31 접사 홈(`gui/rarity/<희귀도>`, 고정 칸 외에는 잠김), 25 대상/새 접사 적용 결과, 결과 대기 중 40 = 새 접사 적용, 49 = 기존 유지(대기 중엔 탭 이동·다른 장비 선택 불가) |
| 분해 | 12–14·21–23·30–32 분해 목록(클릭 = 제외), 10·19·28 = 일반·고급·희귀 일괄 추가(우클릭 일괄 제외), 25 결과(확정 공명편·반환 보석·확률 재료), 38 공명편, 42 추가 획득, 49 목록 비우기 |

### 10.6 설정 (`modules/item.yml` → `forge`)

```yaml
forge:
  player-commands: true        # /대장간 /강화 /보석 /재련 /분해 등록(재시작 시 적용). /잠금 은 항상
  town-only: true             # 강화·보석·재련은 마을 안에서만(분해는 어디서나)
  action-cooldown-ms: 300
  enhance: {gold-base: 25, gold-per-ilvl: 0.10, gold-growth: 1.25, rarity-step: 0.15, shard-start: 4,
            shard-per-ilvl: 0.03, shard-exponent: 1.3, blessing-bonus: 0.10, drop-from: 10, animation-ticks: 32}
  gems: {rarity-socket-cap: {common: 1, uncommon: 1, rare: 2, epic: 2, legendary: 3, mythic: 3},
         combine-gold: [60, 150, 360, 850, 2000, 4500, 10000, 22000, 48000],
         combine-chance: [1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.7, 0.7], combine-fail-lose: 1,
         remove-gold: [25, 50, 100, 200, 400, 800, 1600, 3200, 6400, 12800],
         socket-gold: [300, 1200, 4000], socket-shards: [6, 15, 40], socket-ilvl-scale: 0.02}
  reforge: {gold-base: 80, gold-per-ilvl: 0.12, rarity-step: 0.25, escalation: 0.10, escalation-cap: 3, stones: 1}
  salvage: {max-batch: 9, enhance-refund: 0.3, confirm-min-rarity: epic, confirm-window-ms: 5000}
```

범위를 벗어난 값·길이가 다른 목록은 경고와 함께 기본값을 쓴다. 플러그인 전체 리로드(`ResonaPlugin.reloadAll` → 모듈 `reload`) 때 다시 읽고 열린 작업대를 갱신한다(`player-commands` 제외).
