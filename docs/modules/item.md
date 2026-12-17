# 아이템 모듈 (`item`)

패키지 `gg.resona.item`. 아이템 정의·인스턴스 생성(희귀도·접사·홈), PDC 인스턴스 데이터, 툴팁 렌더링, 장비(바닐라 방어구 +
장신구 4칸), 장비 스탯 기여·세트 효과, 전리품 테이블, 소유권 있는 바닥 드롭, 물약, 복제 탐지, 관리자 명령어를 담당한다.
다른 모듈은 `ItemService` 만 사용한다.

```java
ItemService items = plugin.services().require(ItemService.class);
```

콘텐츠 디렉터리: `content/items`, `content/affixes`, `content/item_sets`, `content/loot_tables`.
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
 "uniques":[],"enhance":0,"sockets":1,"gems":[],"bound":null,"quality":-1,"crafter":null,"created":1765958400000}
```

알 수 없는 필드는 무시, 누락 목록은 빈 목록, 홈 수를 넘는 보석은 버린다. 읽을 수 없는 JSON 은 `read()` 가 비어 있음을 돌려준다.

### 렌더링 규칙

- `item_name`(희귀도 색, 고급·희귀는 첫 접사 이름이 앞에 붙음: "강인한 서리강철 대검"), `lore`(툴팁 본문), `item_model`
  (`resona:<model>`), `tooltip_style`(`resona:<희귀도>` / `resona:set`), 빈 `attribute_modifiers`, `tooltip_display` 로 바닐라
  줄(속성·인챈트·내구도·염료 등) 숨김. 내구도·도구·음식·사용 잔여물·물약 내용 컴포넌트는 제거한다.
- 방어구는 `equippable`(asset `resona:<equipment_asset>`, 해당 부위, 디스펜서 장착·피격 내구 감소 없음).
- 소모품은 `consumable`(마시기, `use_time`) + `use_cooldown`(그룹 `resona:cooldown/<group>`).
- 툴팁 순서: 헤더(희귀도·종류·아이템 레벨) → 기본 피해/방어(강화 보너스) → 고정 접사 → 고유 접사 → 무작위 접사(티어 표시,
  T5 는 금색) → 홈 → 세트(부위 장착 여부, 보너스 활성/비활성) → 설명·소모 효과 → 요구 사항(레벨·직업, 미충족은 붉게) →
  설명 문구(168px 자동 줄바꿈) → 품질·제작자·귀속·판매가.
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
| `isTradeable(stack)`, `sellValue(stack)` | 거래/상점용(귀속 아이템은 거래 불가) |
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
  | 선봉 | `greatsword` 대검 (1.0 · 물리 피해%) | `sword_shield` 검과 방패 (0.85 · 피해 감소) |
  | 추적자 | `bow` 활 (1.0 · 치명타 확률) | `daggers` 쌍단검 (0.9 · 공격 속도) |
  | 비전학자 | `staff` 지팡이 (1.0 · 마법 피해%) | `tome` 마도서 (0.9 · 스킬 피해%) |
  | 울림사제 | `bellhammer` 종망치 (1.0 · 신성 피해%) | `bellstaff` 성종 지팡이 (0.85 · 치유량) |

  무기 계열별 기본 공격·스킬 동작 차이는 전투/직업 모듈이 `RpgItemView.def().weaponType()` 으로 구분한다.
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
  weapon_type: greatsword     # greatsword·sword_shield(선봉) | bow(material 은 반드시 minecraft:bow)·daggers(추적자)
                              # | staff·tome(비전학자) | bellhammer·bellstaff(울림사제)
  # armor_type: heavy         # heavy(선봉·울림사제) | light(추적자) | robe(비전학자)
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
| 세트 | 4 세트 × 5부위 = 20 | 종지기의 맹세(선봉), 바람달리기(추적자), 프리즘 현자(비전학자), 잿빛 성가대(울림사제). ilvl 25–150 |
| 지역 재료 | 21 | 7지역 × 3 |
| 물약 | 16 | 생명력/공명력 × 8구간 |
| 접사 | 85 | 접두 20, 접미 20, 고정 14, 고유 31(전설 24 + 신화 풀 7) |
| 전리품 테이블 | 32 | 위 표 |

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

---

## 7. 설정 (`modules/item.yml`)

```yaml
drops: {owner-seconds: 60, lifetime-seconds: 300, overflow-owner-seconds: 600, max-tracked: 3000,
        glow-min-rarity: uncommon, label-min-rarity: rare, beam-min-rarity: legendary}
anti-dupe: {enabled: true, interval-seconds: 120, players-per-tick: 2, budget-ms: 1.5, confiscate: false}
tooltips: {refresh-players-per-tick: 8}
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

### 8.4 장비(방어구) 에셋 (`resona:<asset>`, 64×32 `humanoid` + `humanoid_leggings`)

| 에셋 | 설명 |
|---|---|
| `<구간>_heavy` (8) | `fields`(사슬), `rustwood`(녹철 판금), `dunes`(유리강 — 하늘색 반사판), `tundra`(서리강철 — 흰 서리 가장자리), `mire`(잿빛 강철 — 그을음), `deep`(공허강철 — 보라 균열), `belfry`(종탑 수호자 — 금 종 문양), `resonant`(공명강철 — 청록 결정) |
| `<구간>_light` (8) | 가죽·천 경갑. 같은 구간 테마, 두건 |
| `<구간>_robe` (8) | 로브·고깔. 같은 구간 테마, 천 재질 |
| `set_bellwarden_oath` | 금 간 종 문장 중갑(`steel` + `gold`) |
| `set_windrunner` | 바람 문양 경갑(`leather` + `cyan`) |
| `set_prism_sage` | 프리즘 무늬 로브(`cloth` + 무지갯빛 결정은 `cyan`/`epic` 램프로) |
| `set_ashen_choir` | 잿빛 성가대 중갑(`steel` 어두운 톤 + `holy`) |

---

## 9. 한계

- 고유 접사는 스탯 기반이다(전투 효과를 바꾸는 특수 능력은 전투/스킬 모듈의 훅이 생기면 확장).
- 보석 정의(`category: gem`)와 홈 장착 UI 는 제작 모듈 몫이다(데이터·툴팁·스탯 기여는 구현됨).
- 장신구는 장비 창으로만 장착한다(핫바 우클릭 장착 없음).
