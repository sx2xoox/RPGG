# 직업·스킬 모듈 (`clazz`)

패키지 `gg.resona.clazz`. 캐릭터 선택·생성·삭제, 4직업 정의, 데이터 기반 스킬 엔진, 공명 자세(Resonance Stance),
스킬 창, 관리자 명령을 담당한다. 의존: `combat`, `item`. 콘텐츠 디렉터리: `content/classes`, `content/skills`.

```java
ClassService classes = plugin.services().require(ClassService.class);
SkillService skills = plugin.services().require(SkillService.class);
```

## 1. 흐름

1. `AccountReadyEvent(needsCharacter)` → 플레이어는 대기 상태(limbo): 투명, 충돌 없음, `select.limbo-radius` 밖으로 이동 불가,
   상호작용·드롭·줍기·피해 차단, 채팅은 막고 5초에 한 번만 안내.
2. 캐릭터 선택 메뉴(`menu.bg.character_select`, ART §14.2): 초상 칸 10–12·14–16(슬롯 순서), 아래 받침 19–25 에 직업 문장,
   45 접속 종료, 49 게임 시작, 53 삭제. 초상 툴팁: 직업·레벨·공명 레벨·플레이 시간·마지막 접속. 빈 슬롯 클릭 → 생성.
3. 생성(Paper Dialog): 직업 목록(2열, 마우스 오버 요약) → 직업 상세(문장, 설명, 역할·난이도·주/보조 능력치·방어구,
   무기 계열별 요약, 전직 2종, 시작 무기 선택, 이전/다음 직업) → 확인 → `ProfileService.createCharacter`.
4. 삭제: 1차 확인(요약·경고) → 2차 확인(직업 이름 정확히 입력) → `deleteCharacter`. 불일치 시 다시 입력 요청.
5. `CharacterLoadEvent` → 대기 해제. 새 캐릭터는 시작 장비(선택 무기는 일반 등급·아이템 레벨 1로 생성해 공명 자세 고정 칸에 쥐어 줌,
   방어구는 바닐라 방어구 칸, 나머지는 인벤토리)와 시작 스킬 2개(순위 1, 무료, 스킬 칸 1·2 장착)를 받는다.
6. "캐릭터 선택으로 돌아가기": `ClassService.returnToCharacterSelect(player)` (전투 중이면 거부).

Dialog 는 Esc 로 닫히지 않고 모든 화면에 명시적인 뒤로 버튼이 있다. 오래된 Dialog 버튼(다른 화면으로 넘어간 뒤 누른 것)은 무시하고 메뉴를 다시 연다.

## 2. 공개 API

### `ClassService`
| 메서드 | 설명 |
|---|---|
| `find(id)`, `playable()` | 직업 정의 조회. `playable()` 은 필수 4직업을 생성 화면 순서대로. |
| `mainStat(classId)` | 주 능력치(combat `MainStatResolver` 로 등록됨). |
| `classOf(session)`, `characterData(session)` | 세션의 직업 정의 / 직업 캐릭터 데이터(`clazz.character`). |
| `chosenWeapon(session)`, `family(session, stack)`, `heldFamily(session)` | 무기 계열 판정. |
| `specialization(session)`, `setSpecialization(session, specId)` | 전직(레벨 30 이상, 데이터만). |
| `setClass(session, classId)` | 관리자용: 스킬 초기화 후 시작 스킬 지급. |
| `inCharacterSelect(player)`, `returnToCharacterSelect(player)` | 대기 상태 확인 / 선택 화면으로 복귀. |

### `SkillService`
| 메서드 | 설명 |
|---|---|
| `skill(id)`, `all()`, `learnable(session)`, `canLearn` | 스킬 조회. |
| `rank`, `earnedPoints`, `spentPoints`, `availablePoints`, `canRankUp`, `requiredLevel`, `rankUp` | 순위·포인트. 처음 배운 스킬은 빈 칸에 자동 장착. |
| `grantPoints(session, n)` | 보너스 포인트(퀘스트 보상 등, 음수 가능). |
| `loadout`, `equip(session, slot, id)`, `unequip` | 스킬 칸 5개. 중복 장착은 자리 교체로 처리. |
| `resetCost`, `reset(session, charge)` | 초기화(`ResetResult OK/NOTHING_TO_RESET/NOT_ENOUGH_GOLD`). 골드는 `WalletService` 로 차감(사유 `skill_reset`). |
| `cast(session, slot)` | 서버 검증 후 시전(자세 밖에서도 호출 가능 — 다른 입력 방식용). |
| `getSkillBarState(session)` | HUD 용 스냅숏 `SkillBarState`(아래). |
| `isInStance(session)` | 공명 자세 여부. |
| `setHudProvidesSkillBar(true)` | HUD 가 스킬 바·실패 알림을 그리면 액션 바 대체 표시를 끈다. |
| `cooldownMillis(session, def, rank)`, `resetCooldowns(session)` | 재사용 대기. |
| `addCastRule(CastRule)` | 추가 시전 제한(마을 안전 지대 등). `deny(session, skill)` 이 lang 키를 반환하면 차단. |
| `addAllyRule(AllyRule)` | 파티 등 아군 판정(치유 대상, 우군 피해 방지). |
| `describe(session, def, rank, showNext)` | 툴팁 수치 줄(현재 → 다음 순위). |
| `settings(session)`, `saveSettings` | 계정 설정(`clazz.settings`): 우클릭 즉시 시전, 자세 자동 해제. |
| `openSkillMenu(player, back)` | 스킬 창. `back` 이 있으면 45번 칸이 뒤로 가기. |

### `SkillBarState`
`stance, canCast, slots[5], cast, gcdRemaining, gcdTotal, feedbackKey, feedbackUntil`.
`Slot(index, skillId, icon, name, rank, cooldownRemaining, cooldownTotal, manaCost, enoughMana, levelLocked, active)`,
`CastBar(skillId, name, progress 0..1, channel)`. 재사용 대기 스윕은 `Cooldowns.sweepStep(fraction)` (1–8, ART `hud.skill.cooldown_<n>`).

### 이벤트
- 소비: `AccountReadyEvent`, `CharacterLoadEvent`, `CharacterUnloadEvent`, `LevelUpEvent`.
- 발생: `RpgActivityEvent(SKILL_CAST, skillId, 1, {class, rank, slot})` — 시전(지불) 시점마다.

### 데이터 키
| 키 | 범위 | 내용 |
|---|---|---|
| `clazz.skills` | 캐릭터 | 순위, 무료(시작) 스킬, 스킬 칸, 보너스 포인트, 초기화 횟수, 저장된 재사용 대기 |
| `clazz.character` | 캐릭터 | 시작 장비 지급 여부, 선택 무기 계열, 전직 |
| `clazz.settings` | 계정 | 우클릭 즉시 시전, 자세 자동 해제 |

재사용 대기는 접속 종료 시 저장되며 오프라인 시간도 흐른다.

## 3. 조작 (공명 자세)

- 직업 무기를 든 상태에서 **F** → 자세 진입. 무기를 `stance.anchor-slot`(기본 8번 칸)으로 옮겨 쥔다. 다시 F → 해제.
- 자세 중 **1–5** → 스킬 칸 1–5 시전(핫바 선택은 바뀌지 않음). 정신 집중 스킬은 같은 키를 다시 누르면 멈춘다.
- 입력이 `stance.auto-exit-seconds` 동안 없으면 자동 해제(스킬 창에서 개인별로 끌 수 있음). 사망·캐릭터 전환·무기 해제 시 해제.
- 진입/해제/실패 소리, HUD 가 없으면 액션 바에 간이 스킬 바와 실패 사유.
- 우클릭 즉시 시전(설정, 기본 꺼짐): 직업 무기 우클릭 = 스킬 칸 1. 활은 시위를 당겨야 하므로 지원하지 않는다.
  상호작용 블록(문·상자) 위에서는 웅크린 경우에만.
- 기본 공격: 대검·검과 방패·쌍단검·종망치 = 전투 모듈 근접, 활 = 바닐라 시위,
  지팡이·마도서·성종 지팡이 = 좌클릭 마력탄(공명력 없음, 간격 = 무기 `bolt.cooldown` ÷ (1 + 공격 속도), 최소 `casting.bolt-min-interval`).

### 시전 규칙 (서버 검증)
순서: 칸 비어 있음 → 미습득 → 레벨 → 사망 → 침묵/기절(`canCast`) → `CastRule` → 공용 대기(GCD)/다른 시전 중 → 재사용 대기 → 공명력 → 대상/사거리.
시전 시간 중 이동 속도 `cast_slow` 만큼 감소, 기절·침묵 시 중단(공명력·재사용 대기 소모 없음). 시전 완료 시점에 다시 검증한다.
재사용 대기 = `cooldown × (1 − min(COOLDOWN_REDUCTION, casting.cooldown-reduction-cap))`.
적에게 해로운 효과가 들어가면 시전자와 대상 모두 전투 상태가 된다.

## 4. 콘텐츠 YAML

### 4.1 직업 (`content/classes/*.yml`)
```yaml
vanguard:
  name: 선봉
  epithet: 무너지지 않는 최전선        # 이름 아래 한 줄
  description: [줄, 줄]
  role: 근접 · 광역 · 방어
  difficulty: 1                        # 1..3 (★)
  color: hp                            # 팔레트 이름
  main_stat: strength                  # PRIMARY 스탯
  secondary_stat: vitality
  growth: {strength: 1.0, vitality: 0.6}   # 레벨당 자동 상승(레벨 × 값, StatProvider)
  armor: heavy                         # heavy | light | robe (직업이 착용 가능해야 함)
  weapons:                             # 첫 항목 = 기본 무기
    greatsword:
      kit_item: greatsword_fields      # 해당 무기 계열의 WEAPON 아이템
      basic: melee                     # melee | bow | bolt
      quick_cast: true                 # 기본 true, bow 는 불가
      summary: 한 줄 요약
      bolt:                            # basic: bolt 일 때 필수
        coefficient: 0.7               # (0, 5]
        element: fire
        cooldown: 0.8                  # 초, 공격 속도로 단축
        speed: 1.8                     # 칸/틱
        range: 22
        hit_radius: 0.45
        trail: {particle: flame, count: 2}
        sounds: [{sound: entity.blaze.shoot, volume: 0.5, pitch: 1.6, at: caster}]
        hit: {particle: flame, count: 10}
  kit: [heavy_helmet_fields, {item: health_potion_fields, amount: 5}]
  skills: [기본 스킬 8개, 해금 순서]
  starting_skills: [레벨 1 스킬, 최대 5개]
  specs:
    breaker: {name: 파쇄자, role: 광역 강타, description: [..], icon: spec/breaker, skills: [], passives: []}
```

### 4.2 스킬 (`content/skills/*.yml`)
값 표기 `Scaled`: 숫자(`12`), 순위별 목록(`[5, 5, 4.5, 4.5, 4]`, 짧으면 마지막 값 반복), 선형(`{base: 1.6, per_rank: 0.15}`).

| 키 | 설명 |
|---|---|
| `class`, `spec` | 소속 직업, 전직 스킬이면 전직 id |
| `name`, `description` | 이름, 설명 줄(평서형) |
| `icon`, `material` | 아이템 모델(기본 `skill/<id>`), 모델이 없을 때 대체 아이템 |
| `level`, `rank_step` | 습득 레벨, 순위당 추가 레벨(0 = 설정값) |
| `cost`, `cooldown`, `cast_time` | 공명력, 초, 초 (순위가 오르면서 증가하면 경고) |
| `cast_slow` | 시전 시간 중 이동 감속(기본 0.5) |
| `aim`, `range` | `direction`(시선) / `enemy`(시선 위 적, 조준 보정) / `ally`(시선 위 아군, 없으면 자신) / `ground`(지면 지점) / `self` |
| `delivery` | 아래 표. 기본 `instant` |
| `on_cast` | 시전 순간 시전자 위치에서 실행 |
| `actions` | 전달 지점(명중·착지·도착·매 집중 주기)에서 실행 |
| `tags` | 자유 태그 |

전달(`delivery.type`):

| 종류 | 키 |
|---|---|
| `instant` | — |
| `projectile` | `speed`, `gravity`, `pierce`(−1 = 무제한), `hit_radius`, `max_distance`, `count`, `spread`(도), `volleys`, `volley_interval`, `detonate`(벽·소멸 지점에서도 실행), `trail`, `display` |
| `channel` | `duration`(Scaled), `interval`(틱), `move_factor` |
| `dash` | `distance`, `ticks`, `backward`, `lift`, `hit_radius`, `path`(지나친 적마다 1회), `trail` |
| `leap` | `ticks`, `trail` (`aim: ground` 필수) |
| `blink` | `distance`, `depart`(떠난 자리) |

동작(`type`):

| 종류 | 키 |
|---|---|
| `damage` | `coefficient`(무기 피해 배율), `element`, `dot`, `can_crit`, `ignore_armor`, `hit` |
| `heal` | `coefficient`, `percent`(대상 최대 생명력) — 치유량 = 평균 무기 피해 × 계수 × 주능력치 배율 + 최대 생명력 × 비율, 치유량% 적용 |
| `shield` | `coefficient`, `percent`, `duration` (combat `shield` 상태이상) |
| `status` | `effect`(combat 상태이상 id), `duration`(0 = 기본), `stacks`, `chance` — 해로운 효과는 적, 이로운 효과는 아군이 기본 |
| `cleanse` | 해로운 효과 해제 |
| `knockback` / `pull` | `strength`, `vertical` (대상 제어 저항 적용) |
| `taunt` | `duration` — 몬스터의 대상을 시전자로 고정 |
| `mana` | `flat`, `percent` |
| `zone` | `radius`, `duration`, `interval`, `follow`, `trigger`(pulse/enter), `arm_ticks`, `max_triggers`, `at`, `limit`(스킬별 동시 개수), `actions`, `ring`, `display` |
| `delay` | `ticks`, `telegraph_radius`, `telegraph`, `actions` |
| `chain` | `jumps`(Scaled), `range`, `falloff`, `jump_delay`, `actions`, `link` |
| `particles` | 파티클 사양(아래) |
| `sound` | `sound`, `volume`, `pitch`(0.5–2), `at` |

대상 선택(동작 공통): `target: primary | self | area`(기본: `area` 가 있거나 장판 안이면 area, 아니면 primary), `who: enemies | allies | all`,
`area: {shape: circle | cone | line, radius, angle, length, width, at: origin | caster | primary, max, include_self, los}`.
원뿔·직선은 수평 기준이다(시선의 위아래 각도 무시, 위아래 허용 폭 2.5칸 이상). 직선 파티클(`shape: line`)도 수평으로 그린다.
장판 안의 area 반경 기본값은 장판 반경. 원뿔 기본 기준점은 시전자.

파티클 사양: `particle`(Bukkit 이름, 데이터가 필요한 것은 `dust`·`entity_effect` 류만), `color`(팔레트, dust 류 필수), `size`,
`shape: point | burst | ring | arc | line | spiral | sphere`, `at`, `radius`, `angle`, `length`, `height`, `turns`, `points`, `count`, `spread`, `speed`, `y`.
`display: {model, material, scale, height, spin}` — 투사체·장판 ItemDisplay (비영속, 서버 재시작 시 자동 정리).

검증(`ClassContentValidator`): 필수 4직업, 직업당 기본 스킬 8개(경고), 스킬·직업·전직 상호 참조, 시작 스킬 레벨 1,
시작 무기가 해당 계열 WEAPON 인지, 시작 장비 존재·착용 가능·장비 1개, 상태이상 id, 재질·사운드(서버 레지스트리) 존재.

## 5. 번들 콘텐츠

| 직업 | 무기(기본 공격) | 기본 스킬(습득 레벨) |
|---|---|---|
| 선봉 | 대검(근접), 검과 방패(근접) | 대지 가르기(1), 돌진 베기(1), 울림 방패(3), 회전 참격(6), 도발의 함성(10), 도약 강타(14), 균열 내리찍기(18), 종지기의 결의(24) |
| 추적자 | 활(바닐라), 쌍단검(근접) | 관통 사격(1), 연속 사격(1), 그림자 도약(3), 독화살(6), 화살비(10), 덫(14), 약점 표식(18), 폭렬 화살(24) |
| 비전학자 | 지팡이(화염 마력탄), 마도서(번개 마력탄) | 화염구(1), 서리 창(1), 연쇄 번개(3), 점멸(6), 마력 폭발(10), 시간 왜곡장(14), 운석 낙하(18), 공명 광선(24) |
| 울림사제 | 종망치(근접), 성종 지팡이(신성 마력탄) | 신성 강타(1), 성가 치유(1), 심판의 종(3), 보호의 울림(6), 정화(10), 공명 찬가(14), 울림 파동(18), 수호 종탑(24) |

전직(레벨 30, 데이터만): 선봉 파쇄자/수호자, 추적자 저격수/덫사냥꾼, 비전학자 원소술사/시간술사, 울림사제 찬가자/심판관.

밸런스 기준: 단일 대상 주력기 계수 1.5–2.4, 광역 0.8–2.0, 지속 피해 주기당 0.2–0.4, 비용 10–35(레벨 1 최대 공명력 ≈ 100, 재생 2/s),
재사용 대기 3–45초. 순위 1→5 계수 약 +40%, 공명력 비용 약 −18%(`cost` 순위별 목록, 콘텐츠 테스트가 감소를 검증). 순위 비용 1/1/2/2/3 → 기본 스킬 8개 전부 최대 순위 = 70 포인트(레벨 100 획득 99).

## 6. 명령어 · 권한

| 명령 | 권한 | 설명 |
|---|---|---|
| `/스킬` (별칭 `/skills`) | — | 스킬 창 |
| `/rpgclass setclass <player> <class>` (별칭 `/rclass`) | `resona.admin` | 직업 변경(스킬 초기화, 시작 스킬 지급) |
| `/rpgclass setlevel <player> <1..100>` | `resona.admin` | 레벨 설정 |
| `/rpgclass resetskills <player>` | `resona.admin` | 무료 스킬 초기화(초기화 횟수 미증가) |
| `/rpgclass givepoints <player> <-1000..1000>` | `resona.admin` | 보너스 스킬 포인트 |
| `/rpgclass cooldowns <player>` | `resona.admin` | 재사용 대기 초기화 |
| `/rpgclass info <player>` | `resona.admin` | 직업·무기·전직·스킬 순위·장착 칸 |

## 7. 설정 (`modules/clazz.yml`)

| 키 | 기본 | 설명 |
|---|---|---|
| `casting.global-cooldown-ms` | 400 | 스킬 간 공용 대기 |
| `casting.cooldown-reduction-cap` | 0.40 | CDR 상한 |
| `casting.bolt-min-interval` | 0.3 | 마력탄 최소 간격(초) |
| `casting.range-tolerance` | 3 | 집중·시전 중 사거리 여유 |
| `casting.feedback-repeat-ticks` | 12 | 같은 실패 알림 반복 간격 |
| `stance.anchor-slot` | 8 | 자세 무기 칸(7 또는 8. 6·9 는 휠 한 칸이 스킬 칸에 닿아 오발) |
| `stance.auto-exit-seconds` | 6 | 0 = 끔 |
| `stance.action-bar`, `stance.action-bar-interval` | true, 4 | 액션 바 대체 스킬 바 |
| `skills.rank-costs` | [1,1,2,2,3] | 순위별 포인트 |
| `skills.rank-level-step` | 8 | 순위당 추가 레벨 |
| `skills.reset.gold-per-level`, `skills.reset.max-multiplier` | 200, 10 | 초기화 비용(첫 회 무료) |
| `select.limbo-radius` | 6 | 대기 위치 이동 반경 |

## 8. Art requirements (아트 요구 사항)

명명·크기는 `docs/ART.md`. 아이템 모델이 팩에 없으면 코드는 대체 아이템(스킬의 `material`, 투사체·장판의 `display.material`)을
보여 주므로 깨진 모델 상자가 나오지 않는다. 모델이 추가되면 자동으로 쓰인다(번들 팩의 `assets/resona/items/` 목록 기준).

### 8.1 메뉴 버튼 (`resona:gui/<name>`, 16×16)
| 모델 | 크기 | 설명 |
|---|---|---|
| `gui/character_create` | 16×16 | 빈 캐릭터 슬롯. 금 테두리 빈 초상 액자 안의 `+` (없으면 `gui/feature/character` 사용) |
| `gui/slot_skill` | 16×16 | 스킬 창 하단 빈 스킬 칸. 어두운 홈(well) + 옅은 공명 고리 (없으면 회색 유리판) |

기존 모델 사용: `gui/back`, `gui/confirm`, `gui/cancel`, `gui/info`, `gui/slot_locked`, `gui/class/<id>`, `gui/feature/skills`.
메뉴 배경: `menu.bg.character_select`, `menu.bg.skills`, `menu.bg.confirm` (ART §14.2 배치 그대로 사용).

### 8.2 스킬 아이콘 (`resona:skill/<id>`, 16×16, 스킬 창·HUD 공용)
HUD 스킬 바용 글리프 `icon.skill.<id>` (16×16, ascent −1, ART §13) 도 같은 그림으로 필요하다. 직업 색 테두리: 선봉 `hp`, 추적자 `uncommon`, 비전학자 `rare`, 울림사제 `set`.

| 모델 | 설명 |
|---|---|
| `skill/earth_cleave` | 대검이 지면을 가로로 가르는 붉은 호 |
| `skill/charge_slash` | 앞으로 기운 검과 뒤로 끌리는 먼지 줄 |
| `skill/resonant_guard` | 공명 고리를 두른 방패 |
| `skill/whirlwind` | 원을 그리는 두 칼날 잔상 |
| `skill/taunting_roar` | 벌린 투구 입과 붉은 음파 |
| `skill/leap_slam` | 위에서 내리꽂히는 대검과 갈라진 땅 |
| `skill/fissure` | 앞으로 뻗는 균열선과 튀는 돌 |
| `skill/wardens_resolve` | 금빛 종과 위로 오르는 빛줄기 |
| `skill/piercing_shot` | 세 개의 표적을 꿰뚫는 빛나는 화살 |
| `skill/rapid_volley` | 나란히 날아가는 화살 세 개 |
| `skill/shadow_leap` | 뒤로 물러나는 실루엣과 연기 |
| `skill/venom_arrow` | 초록 독방울이 맺힌 화살촉 |
| `skill/arrow_rain` | 위에서 비스듬히 쏟아지는 화살 무리 |
| `skill/snare_trap` | 벌어진 쇠덫 |
| `skill/hunters_mark` | 노란 과녁 문양이 새겨진 눈 |
| `skill/explosive_arrow` | 화약통을 매단 화살과 불꽃 |
| `skill/fireball` | 꼬리가 달린 불덩이 |
| `skill/frost_lance` | 하늘색 얼음 창 |
| `skill/chain_lightning` | 세 점을 잇는 지그재그 번개 |
| `skill/blink` | 보라 잔상 두 개 사이의 화살표 |
| `skill/arcane_burst` | 중심에서 퍼지는 보라 충격파 |
| `skill/time_warp` | 비틀린 시계판 |
| `skill/meteor` | 불꼬리를 단 바위가 비스듬히 낙하 |
| `skill/resonance_beam` | 수정 끝에서 뻗는 흰·파랑 광선 |
| `skill/holy_smite` | 빛을 두른 종망치 |
| `skill/healing_chant` | 음표와 초록 십자 |
| `skill/bell_of_judgment` | 하늘에 뜬 금 종과 아래로 떨어지는 빛 |
| `skill/warding_toll` | 종을 감싼 청록 보호막 고리 |
| `skill/purify` | 물방울과 흩어지는 검은 얼룩 |
| `skill/resonance_hymn` | 원을 그리는 음표 고리 |
| `skill/echo_wave` | 종에서 앞으로 퍼지는 세 겹 호 |
| `skill/guardian_totem` | 작은 종탑 실루엣 |

### 8.3 전직 아이콘 (`resona:spec/<id>`, 16×16)
`spec/breaker`(갈라진 망치), `spec/guardian`(큰 방패), `spec/sniper`(조준경 과녁), `spec/trapper`(덫과 독병),
`spec/elementalist`(불·얼음·번개 세 점), `spec/chronomancer`(모래시계), `spec/hymnist`(악보와 종), `spec/judicator`(저울과 종망치).
현재 코드는 전직 아이콘을 그리지 않는다(전직 UI 는 후속 과제). 콘텐츠에 경로만 정해 둔다.

### 8.4 스킬 효과 디스플레이 (`resona:fx/<name>`, ItemDisplay)
| 모델 | 크기 | 설명 | 대체 |
|---|---|---|---|
| `fx/fireball` | 16×16 평면(빌보드) | 주황·노랑 불덩이, 밝기 15 고정 | `fire_charge` |
| `fx/frost_lance` | 3D 권장(길이 1블록) | 하늘색 반투명 얼음 창, 회전 | `prismarine_shard` |
| `fx/snare_trap` | 3D 권장(바닥에 눕는 덫) | 열린 쇠덫 | `tripwire_hook` |
| `fx/time_warp` | 16×16 평면, 회전 | 보라 시계 문양 | `clock` |
| `fx/guardian_totem` | 3D 권장(높이 약 1.5블록) | 돌 받침 위의 작은 종탑, 청록 문양 | `bell` |

## 9. 한계
- 공명 교차(60레벨 다른 직업 스킬 1개, 스킬 창 43번 칸)와 공명 각인(스킬 변형)은 아직 없다. 43번 칸은 비워 둔다.
- 전직은 데이터와 `setSpecialization` 까지만 있고 전직 전용 스킬·패시브·전직 NPC 흐름은 없다.
- 독(poison) 상태이상이 전투 모듈에 없어 독화살은 지속 피해 장판 + 약화로 표현한다.
- 스킬 바 HUD 는 HUD 모듈 몫이다. 그 전까지 액션 바 대체 표시를 쓴다.
- `growth` 는 직업 정체성용 소량 자동 상승이며 분배 포인트와 합산된다. 밸런스 시뮬레이션은 전직·패시브가 들어온 뒤 다시 맞춘다.
