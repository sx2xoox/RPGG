# 직업·스킬 모듈 (`clazz`)

패키지 `gg.resona.clazz`. 캐릭터 선택·생성·삭제, 6직업 정의(체인리퍼·윈드댄서 기본 키트·엔진 확장은 `docs/modules/clazz_new_classes.md`,
두 직업의 전직·궁극기·특성은 `docs/modules/clazz_new_classes_advanced.md`), 데이터 기반 스킬 엔진, 공명 자세(Resonance Stance),
스킬 창, 전직(레벨 30)·전직 스킬·패시브, 특성 트리, 궁극기(레벨 50), 밸런스 시뮬레이터, 관리자 명령을 담당한다.
의존: `combat`, `item`. 콘텐츠 디렉터리: `content/classes`, `content/skills`, `content/talents`.

```java
ClassService classes = plugin.services().require(ClassService.class);
SkillService skills = plugin.services().require(SkillService.class);
TalentService talents = plugin.services().require(TalentService.class);   // gg.resona.clazz.talent
```

## 1. 흐름

1. `AccountReadyEvent(needsCharacter)` → 플레이어는 대기 상태(limbo): 투명, 충돌 없음, `select.limbo-radius` 밖으로 이동 불가,
   상호작용·드롭·줍기·피해 차단, 채팅은 막고 5초에 한 번만 안내.
2. 캐릭터 선택 화면(`clazz.select.CharacterSelectScreen`, 전체 화면 틀): 한 쪽에 캐릭터 카드 4장(나비 배치, 안쪽 끝에 직업 문장·빈 칸은 +·
   잠긴 칸은 자물쇠), 슬롯이 4개보다 많으면 4줄 양 끝에 쪽 넘기기, 5줄 접속 종료 · 게임 시작 · 삭제, 아래 패널에 고른 캐릭터의
   이름·레벨·공명 레벨·플레이 시간·마지막 접속·역할·능력치·방어구 표. 빈 카드 클릭 → 생성.
3. 생성(자체 화면, `clazz.select.ClassListScreen` → `ClassDetailScreen` → `ConfirmScreen`): 직업 목록(한 쪽에 카드 4장, 6직업이라 2쪽,
   아래 패널에 역할·주 능력치·난이도 비교표) → 직업 상세(문장, 별칭, 역할·난이도·주 능력치·방어구·전직 2종, 시작 무기 A/B 선택,
   이전/다음 직업) → 확인 → `ProfileService.createCharacter`.
4. 삭제: 경고 확인(`ConfirmScreen`, 위험 판) → 직업 이름 입력(`TextInputScreen`, 모루 이름 칸) → `deleteCharacter`. 불일치 시 다시 입력 요청.
5. `CharacterLoadEvent` → 대기 해제. 새 캐릭터는 시작 장비(선택 무기는 일반 등급·아이템 레벨 1로 생성해 `stance.anchor-slot` 칸에 쥐어 줌,
   방어구는 바닐라 방어구 칸, 나머지는 인벤토리)와 시작 스킬 2개(순위 1, 무료, 스킬 칸 1·2 장착)를 받는다.
6. "캐릭터 선택으로 돌아가기": `ClassService.returnToCharacterSelect(player)` (전투 중이면 거부).

선택·생성·삭제·전직 비교 화면은 모두 RESONA 화면 프레임워크(`gg.resona.ui.screen`)로 그린다. 바닐라 Dialog 는 쓰지 않는다(ARCHITECTURE 규칙 9).
화면 구성·동작 규칙·Esc 처리·좌표는 `docs/modules/screen.md`, 캐릭터 선택·생성·삭제 화면 배치는 그 문서 §5 "캐릭터 생성 · 삭제 화면 배치"를 본다.
선택 화면에서는 캐릭터를 한 번 누르면 고르고, 고른 캐릭터를 다시 누르거나 아래 "게임 시작"을 누르면 들어간다. Esc 를 누르면 선택 화면이 다시 열린다.

## 2. 공개 API

### `ClassService`
| 메서드 | 설명 |
|---|---|
| `find(id)`, `playable()` | 직업 정의 조회. `playable()` 은 필수 6직업을 생성 화면 순서대로. |
| `mainStat(classId)` | 주 능력치(combat `MainStatResolver` 로 등록됨). |
| `classOf(session)`, `characterData(session)` | 세션의 직업 정의 / 직업 캐릭터 데이터(`clazz.character`). |
| `chosenWeapon(session)`, `family(session, stack)`, `heldFamily(session)` | 무기 계열 판정. |
| `specialization(session)` | 현재 전직 id(없으면 null). |
| `chooseSpecialization(session, specId)` | 플레이어 전직 선택·변경 → `SpecResult OK/UNKNOWN/LEVEL/SAME/IN_COMBAT/NOT_ENOUGH_GOLD/NO_CHARACTER`. 첫 선택 무료, 이후 `specChangeCost` 골드(`WalletService`, 사유 `spec_change`). 전투 중 거부. 이전 전직 스킬 포인트·특성 포인트 전부 환급. |
| `specChangeCost(session)` | 지금 바꿀 때 드는 골드(첫 선택 0). |
| `setSpecialization(session, specId)` | 관리자용: 비용·전투 검사 없이 설정(null = 해제). 스킬·특성 정리, 능력치 갱신. |
| `openSpecSelect(player)` | 첫 전직 비교 화면(레벨 30 이상, 미전직). 이미 전직했다면 직업 교관 안내. |
| `openSpecChange(player)` | **NPC 모듈용**: 전직 변경 모드로 비교 화면(첫 선택도 가능, 변경은 유료). |
| `openTalentMenu(player, back)` | 특성 창. `back` 이 있으면 45번 칸이 뒤로 가기. |
| `talents()` | `TalentService`. |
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

### `TalentService` (`gg.resona.clazz.talent`)
| 메서드 | 설명 |
|---|---|
| `find(id)`, `all()`, `classTree(classId)`, `specTree(classId, spec)`, `synergies(classId)` | 특성 노드 조회(트리는 단·열 순서). |
| `rank`, `earned`, `spent`, `available`, `spentIn(session, spec)` | 순위·포인트. 획득 = `max(0, 레벨 − start-level + 1) × points-per-level` + 보너스. |
| `check(session, node)`, `rankUp(session, node)` | `TalentGraph.Check OK/MAX_RANK/NO_POINTS/TIER/PREREQUISITE/SPEC/LEVEL/SYNERGY/WRONG_CLASS` 반환(`key()` = 실패 안내 lang 키). 성공 시 `TALENT_LEARN` 활동 이벤트. |
| `grantPoints(session, n)` | 보너스 특성 포인트(음수 가능, 보너스 합계는 0 미만이 되지 않음). 초과 순위는 `ensureValid` 로 환급. |
| `resetCost`, `reset(session, charge)` | 초기화 `ResetResult OK/NOTHING_TO_RESET/NOT_ENOUGH_GOLD`(골드 사유 `talent_reset`). 첫 회 무료. |
| `ensureValid(session)` | 다른 전직·없어진 노드의 순위를 지우고 최대 순위를 넘는 값을 깎는다. 그래도 규칙(레벨·포인트·단·선행)을 어기면 전부 환급하고 안내한다. 로드·리로드·전직 변경·레벨 설정 때 자동 호출. |
| `modifiers(session)`, `synergyActive(session, node)` | 컴파일된 수정치(캐시, 버전 기반 무효화). |
| `skillModifiers()` | `SkillEngine` 에 연결되는 `SkillModifiers`(스킬 위력·재사용·비용, 적중 트리거). |
| `contribute(session, acc)` | `StatProvider` — `stat` 특성·전직 패시브 능력치. |
| `marks()` | `MarkTracker`(`marked_by` 조건용 표식, 200틱마다 만료 정리). |

### `SkillBarState`
`stance, canCast, slots[5], cast, gcdRemaining, gcdTotal, feedbackKey, feedbackUntil`.
`Slot(index, skillId, icon, name, rank, cooldownRemaining, cooldownTotal, manaCost, enoughMana, levelLocked, active)`,
`CastBar(skillId, name, progress 0..1, channel)`. 재사용 대기 스윕은 `Cooldowns.sweepStep(fraction)` (1–8, ART `hud.skill.cooldown_<n>`).

### 이벤트
- 소비: `AccountReadyEvent`, `CharacterLoadEvent`, `CharacterUnloadEvent`, `LevelUpEvent`.
- 발생: `RpgActivityEvent(SKILL_CAST, skillId, 1, {class, rank, slot})` — 시전(지불) 시점마다.
- 발생: `RpgActivityEvent(SPEC_CHOOSE, specId, 1, {class, change})` — 전직 선택·변경(`change` = "true"/"false").
- 발생: `RpgActivityEvent(TALENT_LEARN, nodeId, 1, {class, rank, tree})` — 특성 순위 상승(`tree` = `class` 또는 전직 id).

### 데이터 키
| 키 | 범위 | 내용 |
|---|---|---|
| `clazz.skills` | 캐릭터 | 순위, 무료(시작) 스킬, 스킬 칸, 보너스 포인트, 초기화 횟수, 저장된 재사용 대기 |
| `clazz.character` | 캐릭터 | 시작 장비 지급 여부, 선택 무기 계열, 전직, 전직 시각 |
| `clazz.talents` | 캐릭터 | 특성 순위, 보너스 특성 포인트, 초기화 횟수, 전직 변경 횟수 |
| `clazz.settings` | 계정 | 우클릭 즉시 시전, 자세 자동 해제 |

재사용 대기는 접속 종료 시 저장되며 오프라인 시간도 흐른다.

## 3. 조작

전용 클라이언트 모드가 있으면 스킬마다 제 키가 있고(`docs/modules/client.md`) **F는 바닐라 그대로 손 바꾸기**다.
아래의 시전 자세는 모드 없이 접속해 남는 키가 없는 사람에게만 있다(`StanceController.onSwap`).

- (모드 없음) 직업 무기를 든 상태에서 **F** → 자세 진입. 무기는 있던 핫바 칸에 그대로 있다. 다시 F → 해제(해제해도 무기 위치는 변하지 않는다).
- 자세 중 **1–5** → 스킬 칸 1–5 시전. 무기가 몇 번 칸에 있든 같다(무기 1번 칸이면 1번 키로 스킬 1). 정신 집중 스킬은 같은 키를 다시 누르면 멈춘다.
  선택된 칸의 숫자 키는 클라이언트가 서버로 보내지 않으므로(`ensureHasSentCarriedItem`은 선택이 바뀔 때만 패킷을 보낸다), 무기가 1–5번 칸에 있으면 자세 중 **선택 칸만** 빈 6–9번 칸 중 하나로 옮겨 두고(주차) 해제 시 무기 칸으로 되돌린다. 무기는 제자리에 있고, 손에는 장비 패킷으로 무기를 보여 주며, 직업·스탯·방패 표시는 `HeldWeapon`을 통해 무기 칸을 읽는다. 주차 칸에 아이템이 들어오면(줍기·인벤토리) 자세가 해제된다. 본인 화면에서는 원래 무기 칸을 빈 칸으로 그려 무기가 두 개로 보이지 않는다(서버의 아이템은 그대로). 자세 중 자기 인벤토리를 누르면 첫 클릭은 자세만 해제한다.
  예외: 활은 시위를 당기려면 활이 실제로 손에 있어야 해서 주차하지 않고, 6–9번 칸이 전부 차 있어도 주차할 수 없다. 이때만 무기 번호와 겹치는 스킬이 **6번 키**로 옮겨 가고 HUD 스킬 바와 액션 바 대체 표시가 그 칸을 6으로 표시한다. 무기가 6–9번 칸이면 주차 없이 1–5 그대로다.
  마우스 휠은 옆 칸 숫자 키와 구분할 수 없어, 자세 중 휠을 굴리면 닿은 칸의 스킬이 나간다.
- 자세 중 인벤토리로 무기를 제 칸에서 빼거나 선택 칸이 자세 칸(주차 칸 또는 무기 칸)에서 벗어나면 자세가 해제된다. 같은 칸에 다른 직업 무기로 갈아 끼우면 자세는 유지된다. 주차 중 Q는 빈 칸이라 무기가 버려지지 않는다.
- 입력(스킬 키·우클릭 즉시 시전·좌클릭 기본 공격)이 `stance.auto-exit-seconds` 동안 없으면 자동 해제(스킬 창에서 개인별로 끌 수 있음). 전투 중(`combat-tag-seconds`)에는 자동 해제하지 않는다. 사망·캐릭터 전환·무기 해제 시 해제.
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
  name: 뱅가드
  epithet: 먼저 뛰어드는 전사             # 이름 아래 한 줄 (카드 폭 100 px ≈ 한글 9자)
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
  ultimate: titans_fall                # 레벨 50 궁극기(태그 ultimate, 스킬 칸에 장착)
  specs:
    breaker:
      name: 타이탄
      role: 광역 강타
      archetype: area                  # single | area | tank | support (비교 화면·밸런스 테스트 기준)
      description: [..]
      icon: gui/spec/breaker           # 기본값 gui/spec/<id>
      skills: [shatter_strike, quake, cataclysm]   # 정확히 3개, 레벨 30/45/60 스킬(spec: breaker)
      passive:
        name: 부서지는 대지
        description: [평서형 줄]       # 비교 화면 요약. 정확한 수치는 effects 가 자동으로 그린다
        effects: [특성 효과 목록]      # §4.3 효과 형식, 순위 1 로 적용
```
근접 무기 계열은 `swing`(초, 0.25–3)으로 완충 공격 간격을 정한다(종망치 1.0, 검과 방패·쌍단검 0.8).

**그린 연격(`swing.strikes`)** — 대검은 `basic: swing` 이고, `strikes` 목록을 순서대로 휘두른다(맞히지 않아도 다음 단계로,
2.5초 쉬면 처음부터). 검기 그림이 곧 판정이다: 부채꼴 안의 적을 최대 `max_targets` 명 베며, 조준에 가장 가까운 적이 온전한
피해를, 나머지는 `secondary_factor` 만큼 받는다. 단계마다 `factor`(피해 배율), `slash`(그림), `sounds`(헛스윙 포함),
`hit_sounds`(맞았을 때만), `actions`(맞은 적마다)를 둔다. 준비되기 0.3초 전 클릭은 버리지 않고 이어 휘두른다.

**그린 이펙트** — 기본 공격과 스킬의 모습은 모두 그림이다. `tools/pack/art/slash_fx.py` 가 무채색 프레임 그림과 모델(휘어진 칼날,
바닥 원·문양, 기둥, 막, 줄기 등)을 만들고, `Flipbook` 이 그림마다 프레임 수를, `Tone` 이 팔레트 색을 준다. `FxPlayer.play` 가
틱마다 프레임을 갈아 끼운다(표시 엔티티 1개). 그림 목록은 `resourcepack/items/fx_slash.yml`, 그리는 함수는 `slash_fx.py`(몬스터 공격 범위 예고 `omen_*` 는 `omen_fx.py`, docs/modules/mob.md).
- 동작 `type: drawn` = `book`(그림), `color`, `core`(뜨거운 안쪽 색), `scale`, `length`·`tall`(앞·위로만 늘림), `y`, `forward`,
  `pitch`, `roll`, `turn`, `aim`, `hold`(프레임당 틱), `stay`(마지막 앞에서 머묾), `delay`, `follow`, `billboard`, `at`.
  앞으로 뻗는 그림(`streak` 등)은 기준점에서 시작해 `length` 칸 앞에서 끝난다. `turn: 180` 이면 뒤로 뻗는다.
- `type: rubble` = 그 자리 땅의 블록 조각이 솟았다 꺼진다(블록은 바꾸지 않음), `type: rain` = 원 안에 그림이 차례로 떨어진다.
- 타격은 `hit.flash`(그림 이름 + 색). 파티클은 꾸밈으로만 적게 쓴다.
- **보이는 것이 곧 판정**: `drawn` 을 쓰지 않은 광역 동작은 `Sketch` 가 판정 형태(부채꼴·원·직선)를 같은 크기의 그림으로 그린다.
  `drawn` 을 직접 쓸 때는 `scale`(반지름 칸)·`length` 를 그 동작의 `area` 와 맞춘다.
아이템 모듈이 바닐라 공격 속도 속성을 지우므로 `SwingController` 가 무기를 든 동안 임시 기본 수정치를 건다
(공격 속도 능력치·가속은 그 위에 곱해짐, 5틱마다·핫바 변경 시 점검, 값이 바뀔 때만 적용).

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
| `projectile` | `speed`, `gravity`, `pierce`(−1 = 무제한), `hit_radius`, `max_distance`, `count`, `spread`(도), `volleys`, `volley_interval`, `detonate`(벽·소멸 지점에서도 실행), `trail`, `display`, `flight`(날아가는 그림: `page`·`hand`·`chime` 등), `ramp`(뒤 `volley` 일수록 위력 +비율) |
| `channel` | `duration`(Scaled), `interval`(틱), `move_factor` |
| `dash` | `distance`, `ticks`, `backward`, `lift`, `hit_radius`, `path`(지나친 적마다 1회), `trail`, `to_target`·`stop_short`(대상 앞까지. 대상이 발 기준 1.2칸보다 높으면 최대 5칸까지 호를 그리며 기어오르고, 길에 블록이 있으면 거기서 멈춘다. 도착 판정은 그대로: 수평 `stop_short`+2, 높이 차 3칸 이하, 눈에서 대상까지 막힘 없음) |
| `leap` | `ticks`, `trail` (`aim: ground` 필수) |
| `blink` | `distance`, `depart`(떠난 자리), `recall`(초: 그 안에 같은 스킬을 다시 쓰면 공명력·대기 없이 떠난 자리로 복귀) |

동작(`type`):

| 종류 | 키 |
|---|---|
| `damage` | `coefficient`(무기 피해 배율), `element`, `dot`, `can_crit`, `ignore_armor`, `hit` |
| `heal` | `percent`(시전자 최대 생명력) — 치유량 = 시전자 최대 생명력 × 비율 × 위력, 치유량% 적용. 누구에게 닿든 같은 양이다. `coefficient` 는 없다(쓰면 경고) |
| `shield` | `percent`(시전자 최대 생명력), `duration` (combat `shield` 상태이상) |
| `status` | `effect`(combat 상태이상 id), `duration`(0 = 기본), `stacks`, `chance` — 해로운 효과는 적, 이로운 효과는 아군이 기본 |
| `cleanse` | 해로운 효과 해제. `max`: 남은 시간이 긴 것부터 그 수만큼(0 = 전부) |
| `knockback` / `pull` | `strength`, `vertical` (대상 제어 저항 적용) |
| `taunt` | `duration` — 몬스터의 대상을 시전자로 고정. 커스텀 몬스터는 `MobService.taunt` 로 두뇌 대상까지 바꾼다(바닐라 `setTarget` 만 부르면 두뇌가 다음 판단에 되돌린다) |
| `mana` | `flat`, `percent` |
| `zone` | `radius`, `duration`, `interval`, `follow`, `trigger`(pulse/enter), `arm_ticks`, `max_triggers`, `at`, `limit`(스킬별 동시 개수), `actions`, `ring`, `display`, `answer`(시전자가 다른 스킬로 치유할 때 그 치유량의 비율만큼 장판 안 아군도 치유, 0.5초에 한 번) |
| `delay` | `ticks`, `telegraph_radius`, `telegraph`, `actions`, `pass_on`(칸: 주 대상이 죽으면 그 거리 안의 가까운 적에게 옮겨 다시 실행, 최대 3번) |
| `hasten` | `seconds` — 시전자의 다른 스킬 재사용 대기를 줄인다 |
| `rewind` | `ticks`, `share`, `element`, `actions` — 그동안 시전자가 주 대상에게 준 피해를 모아 `share` 만큼 한 번에 준다(치명·방어 무시, 다시 모이지 않음). 이어서 `actions` |
| `chain` | `jumps`(Scaled), `range`, `falloff`, `jump_delay`, `actions`, `link`, `who: allies`(아군에서 아군으로. 옮겨 갈 아군이 없으면 처음 사람에게 한 번 더) |
| `particles` | 파티클 사양(아래) |
| `drawn` | 그린 이펙트. 키는 §4.1 "그린 이펙트" |
| `rubble` | `art`(`rock`\|`ice`), `color`, `radius`, `angle`(360 = 사방), `count`, `lanes`, `size`(바깥 조각 높이), `ticks`, `step`(줄 사이 틱), `delay`, `at` |
| `rain` | `drawn` 의 그림 키 + `radius`, `count`, `over`(몇 틱에 나눠 떨어질지) |
| `sound` | `sound`, `volume`, `pitch`(0.5–2), `at` |
| `show` | `display`(필수), `at`, `ticks`(6–200), `end_scale`, `rise`(블록, 음수 = 내려옴), `spin`(도), `count`, `radius`, `side`(시전자 오른쪽으로 블록, 음수 = 왼쪽) — 비영속 ItemDisplay 를 보간 애니메이션(크기·높이·회전)으로 보여 주고 지운다. 궁극기 연출용. `count` > 1 이면 `radius` 원 위에 배치 |

대상 선택(동작 공통): `target: primary | self | area`(기본: `area` 가 있거나 장판 안이면 area, 아니면 primary), `who: enemies | allies | all`,
`area: {shape: circle | cone | line, radius, angle, length, width, at: origin | caster | primary, max, include_self, los}`.
`target: primary` 도 `include_self: false` 를 받는다: `aim: ally` 가 아군을 못 찾아 대상이 시전자가 됐을 때 그 동작을 건너뛴다(순풍가 공명력·강화).
원뿔·직선은 수평 기준이다(시선의 위아래 각도 무시, 위아래 허용 폭 2.5칸 이상). 직선 파티클(`shape: line`)도 수평으로 그린다.
장판 안의 area 반경 기본값은 장판 반경. 원뿔 기본 기준점은 시전자.

파티클 사양: `particle`(Bukkit 이름, 데이터가 필요한 것은 `dust`·`entity_effect` 류만), `color`(팔레트, dust 류 필수), `size`,
`shape: point | burst | ring | arc | line | spiral | sphere | link | sector | slash | wave | pillar`, `at`, `radius`, `angle`, `length`, `height`, `turns`, `points`, `count`, `spread`, `speed`, `y`.
형태(`shape`)가 있는 파티클 사양은 점을 뿌리지 않고 `Sketch` 가 같은 크기의 그림으로 바꿔 그린다(`ring`·`wave`·`sector`·`slash`·
`arc`·`line`·`pillar`·`link` …). `point`·`burst` 만 실제 입자이며, 한 번에 많아야 수십 개다.
`offset`(−16–48칸): 기준점을 시전자가 보는 수평 방향으로 옮긴다(채찍 끝 구간의 벼락·고리처럼 범위 원 위에 그릴 때).
`particle: trail` 은 `color` 를 받는 정지한 빛 점이다(`speed` = 남는 초, 기본 0.7초). 밤에도 밝기가 그대로라(먼지는 주변 빛을 받아
밤에 거의 안 보인다) 스킬 연출의 밤 가독성을 맡는다.
기본 공격도 같은 규칙이다: 근접은 휘두르는 궤적 그림이 닿은 적이 맞고, 활·마력탄은 날아가는 그림과 맞은 자리의 섬광을 그린다.
1인칭 카메라 보호: `link` 는 시전자 쪽 1.1칸을 건너뛰고, 시전자 발치(1칸 안)에서 시작하는 `line` 은 첫 1.1칸을 그리지 않는다.
그 안의 입자는 1인칭 화면 아래를 큰 네모로 덮는다. 시청자 눈앞 1.2칸 안 입자는 그 시청자에게만 생략한다.
`display: {model, material, scale, height, spin}` — 투사체·장판 ItemDisplay (비영속, 서버 재시작 시 자동 정리).

검증(`ClassContentValidator`): 필수 6직업, `by_weapon` 계열이 그 직업 계열인지, 직업당 기본 스킬 8개(경고), 스킬·직업·전직 상호 참조, 시작 스킬 레벨 1,
시작 무기가 해당 계열 WEAPON 인지, 시작 장비 존재·착용 가능·장비 1개, 상태이상 id, 재질·사운드(서버 레지스트리) 존재.

### 4.3 특성 (`content/talents/*.yml`)
```yaml
van_earth_fury:
  class: vanguard
  spec: breaker            # 생략 = 직업 트리. 있으면 그 전직 트리(전직해야 배움)
  synergy: false           # true = 구매하지 않음. skills 를 모두 배우면 자동 활성(순위 1, 최대 순위 1)
  skills: []               # 시너지 조건 스킬(기본 스킬 또는 궁극기만, 전직 스킬 불가)
  name: 땅 가르는 요령
  flavor: 한 줄 평서형
  category: offense        # offense | defense | utility | mastery | keystone | synergy → 아이콘 gui/talent_<category>
  tier: 2                  # 직업 1–10, 전직 1–3
  column: 1                # 직업·시너지 0–4, 전직 0–1
  max_rank: 3              # 1–5
  requires: {van_steel_muscle: 2}   # 같은 트리의 낮은 단 노드와 최소 순위
  effects: [..]
```
단 해금: 같은 트리에 이미 쓴 포인트 ≥ `class-tier-points[tier-1]`(직업) / `spec-tier-points[tier-1]`(전직).
기본값 직업 `[0,2,5,8,12,16,21,26,32,38]`, 전직 `[0,3,6]`. 레벨 100 획득 포인트 91.
그래프 검증(`TalentGraph.validate`): 단·열 범위, 칸 중복, 선행 노드 존재·같은 트리·더 낮은 단·순위 범위, 순환 없음,
직업·전직·스킬 소속, 시너지 규칙(능력치 효과 금지, 전직 스킬 금지), 상태이상 id. 직업 트리 24개·전직 트리 6개·시너지 2개 이상이 아니면 경고
(전직 스킬·궁극기·특성이 하나도 없는 직업은 아직 작성 전으로 보고 경고하지 않음).

효과(`type`, 값은 모두 순위당 `per_rank`):

| 종류 | 키 | 적용 |
|---|---|---|
| `stat` | `stat`(Stat id) | `StatProvider` 기여 |
| `skill_power` | 필터 | 스킬 위력(피해·치유·보호막) 배율 + |
| `cooldown` | 필터 | 재사용 대기 −(합계 상한 0.5) |
| `cost` | 필터 | 공명력 비용 −(합계 상한 0.6) |
| `damage` | 필터, `when` | `RpgDamageEvent` 에서 주는 피해 +(음수 가능) |
| `crit_damage` | 필터, `when` | 치명타일 때 치명타 배율 + |
| `damage_taken` | `when` | 받는 피해 −(합계 상한 0.5). 근접·투사체·스킬·지속 피해 전부(출처 스킬이 없는 몬스터 폭발·마법 포함), 가시·환경·고정 피해 제외 |
| `trigger` | `event: hit/crit/kill`, 필터, `when`, `chance`, `chance_per_rank`, `cooldown`(초, 내부 대기), `outcome` | 아래 결과 |

YAML 1.1 은 따옴표 없는 `on` 키를 true 로 읽으므로 트리거 키는 `event` 다(`on` 을 쓰면 오류).
결과(`outcome.type`): `mana`(공명력 + per_rank), `heal`(최대 생명력 비율), `refund`(`skills` 재사용 대기 per_rank 초 감소),
`apply`(`effect`, `duration`, `stacks`, `self` — 대상 또는 자신에게 상태이상), `consume`(`effect` — 대상의 상태이상 제거).

필터: `skills`, `tags`(스킬 태그), `kinds`(basic/skill/dot), `elements`, `area`(true/false). 비우면 모든 적중.
조건 `when`: `target_status`, `target_stacks`, `target_missing`, `target_health_below/above`, `target_elite`,
`marked_by`(스킬 id) + `mark_seconds`, `min_distance`, `max_distance`, `self_status`, `self_health_below/above`.

툴팁(`TalentDescriber`)은 효과를 정확한 수치로 그린다(현재 순위 → 다음 순위, 조건·필터·내부 대기 포함).

### 4.4 특성 창 (`menu.bg.talents`, 6줄 상자)
쪽: 기본(직업 1–5단) → 심화(6–10단) → 전직(두 전직 트리를 0·2열과 6·8열에 나란히, 3줄 양 끝 패시브, 4줄 가운데 전직 선택/변경) → 시너지.
노드 칸: 단 = 줄, 열 × 2 = 칸(0,2,4,6,8). 우클릭 = 순위 올리기(성공·실패 소리와 안내), 다른 클릭은 툴팁만.
하단: 45 뒤로, 48·50 쪽 넘기기, 49 포인트 요약(Shift+클릭 = 초기화 확인 화면 `ConfirmScreen`), 53 규칙 안내.
아이콘 상태: 배움(`gui/talent_<category>`, 반짝임 없음), 배울 수 있음(`_available`, 반짝임), 잠김(`_locked`, 회색 염료 대체).
툴팁: 이름·분류·순위, 설명, 현재/다음 순위 수치, 선행 조건·단 해금 점수·레벨, 실패 사유.

### 4.5 전직 흐름
레벨 30 도달 시 안내(`clazz.spec.unlocked`) → `/전직` 또는 특성 창 전직 칸 → 비교 화면(`SpecSelectScreen`, 자체 Screen 프레임):
두 전직의 이름·역할·설명, 4줄에 전직 스킬 3개와 패시브 아이콘(패시브 문장과 정확한 수치는 툴팁 — 패널 본문에 넣으면 4줄 홈에 닿는다),
5줄 = [뒤로 0][A 선택 1–3] 빈칸 [B 선택 5–7][안내 8] → `ConfirmScreen`(변경 시 비용 표시) → `chooseSpecialization`. 현재 전직 판은 `disabled`(툴팁 + 거부음).
이미 전직한 플레이어는 직업 교관 NPC(`openSpecChange`)에서만 바꾼다. 레벨이 30 미만으로 내려가면(관리자) 전직이 해제된다.

### 4.6 기본 공격 성장 (`model/BasicGrowth`, `model/BasicForm`)
전직한 뒤 전직 스킬과 같은 레벨(30/45/60)에 한 단계씩 자란다. 전직 전에는 직업 무기의 원래 모습이다.

| 단계 | 레벨 | 피해 | 크기·사거리 | 대상 | 마무리타 위력 | 모습 |
|---|---|---|---|---|---|---|
| 1 | 30 | +10% | ×1.08 | – | ×1.0 | 전직 색 |
| 2 | 45 | +20% | ×1.16 | +1 | ×1.25 | 뒤따르는 작은 검기(부채꼴 무기) |
| 3 | 60 | +35% | ×1.25 | +2 | ×1.6 | 〃 |

- 그림과 판정(`reach`)은 함께 커진다. 채찍은 한 대상 그대로다. 마력탄은 크기·사거리·관통이 늘고 원소 색은 그대로, 활은 화살 꼬리 색과 크기가 바뀐다.
- **마무리타**: 기본 공격이 네 번 적중할 때마다 맞은 적에게 전직 고유의 한 방이 따라온다(`specs.<id>.basic`: `name`, `description`, `color`,
  `coefficient`, `element`, `radius`(0 = 한 대상), `hit`, `actions`). 한 번의 공격은 몇 명을 맞혀도 한 번으로 센다. 6초 쉬면 처음부터 센다.
  활은 90% 이상 당긴 화살만 센다. `actions` 기준점은 맞은 적의 발밑이고, 피해는 `coefficient` 로만 준다.
- **전직 고유 그림** (`specs.<id>.basic.art`: `sweep` 휘두르기, `whip` 채찍, `flight` 마력탄·화살·던진 부채의 꼬리): 30레벨부터 무기의 그림을
  바꾼다. 모양과 움직임만 다르고 사거리·판정·피해는 같다. 색은 전직 색, 속성을 고르면 속성 색. 이름은 `Flipbook` 이 검사한다.
  그림은 `tools/pack/art/basic_fx.py`: 타이탄 깨지는 바위 날(crag) · 이지스 방패판(aegis) · 데드아이 조준선(scope, needle) · 트랩마스터 가시 덩굴(thorn, barb) ·
  엘레멘탈리스트 세 가닥 결정(prism) · 크로노맨서 시계 고리(dial) · 세라핌 깃털(plume, chime) · 인퀴지터 빛의 검(verdict, lance) ·
  소울바인더 사슬(links, chainlash) · 템페스트 번개(storm, voltlash) · 게일댄서 부챗살 칼날(ribs, razor) · 하모니스트 리본과 꽃잎(petals, sway).
  아이템 아틀라스(8192×8192)가 거의 찼으니 좌우 반대 그림은 모델 UV 로 뒤집고 같은 프레임은 텍스처를 같이 쓴다.
- 피해 보정은 `TalentCombatListener`(기본 공격 판정과 같은 곳), 마무리타는 `SkillEngine.basicLanded`. `DpsSimulator` 도 같은 값을 쓴다.
- 안내: 스킬 창의 스킬 포인트 칸, 전직 비교 화면 툴팁, 단계가 오르는 레벨업 때 대화창 한 줄.

### 공명 속성 (`gg.resona.clazz.build.Attribute`)

30레벨부터 캐릭터가 원소 하나를 고르면 **모든 공격**(스킬·기본 공격·마무리타)이 그 원소가 된다. 고르지 않으면 스킬마다 정해진 원소를 쓴다.
스킬 창 48번 칸 또는 `/속성`(별칭 `/resonance`). 각인을 바꿀 수 있는 곳에서만, 전투 밖에서 바꾼다. 첫 선택 무료, 그다음은 레벨 × `attribute.swap-gold-per-level`.

- **피해 구조**: 무기 피해 % 하나 + 원소 피해 % 다섯. 물리는 원소 피해 옵션이 없고 방어 관통 × 1.5 가 그 자리를 대신한다. 위력(계수)은 속성을 바꿔도 같다.
- **변환**(`Attribute.convert`): 피해 원소, 그림 색, 투사체 모습이 바뀐다. 그 스킬 원소의 상태(화염 스킬의 화상 등)는 고른 원소의 상태로 바뀌고,
  다른 용도로 붙은 상태(기절, 표식의 감전)는 그대로다. 속성 각인·신화 유물이 원소를 정한 스킬은 그쪽이 이긴다.
- **색**(`Paint`): 스킬이 가장 많이 쓰는 색은 속성 색이 되고 둘째 색은 스킬의 것이 남는다. 셋째부터는 속성 색, 한 색뿐인 스킬은 전부 속성 색이다.
  둘째 색이 빨강·주황(`hp`, `warning`, `legendary`)이면 화염이 아닌 속성에서는 금색, 번개·신성에서는 은색으로 그린다. 다른 원소의 색은 남기지 않는다.
  평타와 마무리타는 전부 속성 색이다. 먼지·돌(`dim`, `shade`, `muted`, `common`, `stone`)은 그대로다.
- **특성**: 원소를 조건·대상으로 쓰는 특성은 고른 원소로 바뀐다(`Attribute.adapt`). 원소 상태를 보는 조건은 고른 원소의 상태로도 충족된다.
- **고유 효과**(`Attribute.Effect`, 30레벨부터, 고르지 않으면 맞힌 공격의 원소이고 중첩 보너스는 절반): 재사용 대기마다 상태를 하나 남긴다.

| 원소 | 상태 | 간격 | 효과 |
|---|---|---|---|
| 물리 | 출혈 | 3초 | 움직이는 적에게 지속 피해 |
| 화염 | 화상 | 1.5초 | 지속 피해, 중첩마다 화염 피해 +1% |
| 냉기 | 냉기 → 빙결 | 1.5초 | 중첩마다 +6.5%, 가득 차거나 얼면 +30% 추가 |
| 번개 | 감전 | 3초 | 6칸 안 둘에게 무기 피해 38% 가 튄다. 혼자면 절반을 대상이 받는다 |
| 공허 | 침식(`erosion`) | 1.5초 | 대상의 피해 −4%/중첩, 적용할 때마다 최대 공명력 1.2% 회복 |
| 신성 | 성흔(`brand`) | 1.5초 | 받는 피해 +4%/중첩, 자신에게 최대 생명력 3% 보호막(`ward`) |

- **속성 특성**: 직업마다 가운데 열 6·8·10단. 속성 상태에 걸린 적 피해(직업별 조건), `attribute_power`(고유 효과 강화, 지속 피해에는 절반),
  `attribute_burst`(3중첩·빙결 대상 적중 시 반경 3.5칸 폭발, 4초마다). 특성 YAML 에서 상태 id `attribute` 는 고른 원소의 상태를 뜻한다.
- **균형**: `AttributeBalanceTest` 가 12전직 × 45·100레벨 × 단일·광역에서 원소별 평균이 기준 ±8%, 조합 하나하나는 ±35% 안인지 본다(`build/reports/clazz-attributes.txt`).
- 관리: `/rpgbuild attribute <player> <원소|none>`, `/rpgbuild attributemenu <player>`.

## 5. 번들 콘텐츠

| 직업 | 무기(기본 공격) | 기본 스킬(습득 레벨) |
|---|---|---|
| 뱅가드 | 대검(근접), 검과 방패(근접) | 대지 가르기(1), 돌진 베기(1), 울림 방패(3), 회전 참격(6), 도발의 함성(10), 도약 강타(14), 균열 내리찍기(18), 종지기의 결의(24) |
| 윈드체이서 | 활(바닐라), 쌍단검(근접) | 관통 사격(1), 속사(1), 후퇴 도약(3), 독화살(6), 화살비(10), 덫(14), 약점 표식(18), 화약 화살(24) |
| 아르카나 | 지팡이(화염 마력탄), 마도서(번개 마력탄) | 화염구(1), 서리 창(1), 연쇄 번개(3), 점멸(6), 마력 폭발(10), 시간 왜곡장(14), 운석 낙하(18), 공명 광선(24) |
| 오라클 | 종망치(근접), 성종 지팡이(신성 마력탄) | 신성 강타(1), 치유 찬가(1), 심판의 종(3), 가호(6), 정화(10), 공명 찬가(14), 울림 파동(18), 수호 종탑(24) |
| 체인리퍼 | 채찍(휘두르기 직선, 4.5칸부터 끝 타격), 사슬낫(휘두르기 원뿔, 3타마다 끌기) | 파공(1), 휘감기(1), 되감기(3), 난타(6), 벽력(10), 낚아채기(14), 파열음(18), 가두리(24) |
| 윈드댄서 | 철선(휘두르기 원뿔, 3타마다 바람날), 쌍선(관통·귀환 마력탄) | 바람날(1), 디딤새(1), 가림새(3), 꽃잎 회오리(6), 순풍가(10), 삭풍(14), 장단 마당(18), 대무(24) |

체인리퍼·윈드댄서 기본 키트의 무기 동작·엔진 확장 키(`basic: swing`, `by_weapon`, `return`·`detonate_actions`, `when`, `scale_by_stacks`,
`remove_status`, `guard`, area `offset`, `dash.to_target`, knockback `from`/`players`)는 `docs/modules/clazz_new_classes.md` §3·§9.
박자(`tempo`, 윈드댄서: 직전과 다른 스킬 1중첩·같은 스킬이면 끊김, 최대 5)와 결박(`bind`, 체인리퍼: 기절·빙결과 점감 공유)은 `content/skills/dancer.yml`·`lasher.yml` 머리말과 같은 문서 §5·§4.

전직(레벨 30) — 스킬은 레벨 30/45/60, 순위 상승 간격 8레벨:

| 전직(유형) | 스킬 | 패시브 |
|---|---|---|
| 타이탄(area) | 파쇄 강타, 지진, 땅 뒤집기 | 부서지는 대지: 광역 +20%, 기절 대상 +15%, 단일 스킬 −10%, 기본 공격 적중 시 공명력 +4(0.4초) |
| 이지스(tank) | 방패 후려치기, 방패벽, 응징 | 흔들리지 않는 방벽: 받는 피해 −12%, 방어도 +60, 강인 중 +10%, 기본 공격 적중 시 공명력 +4(0.4초) |
| 데드아이(single) | 저격, 힘줄 끊기, 처형 사격 | 매의 눈: 8블록 이상 스킬 +20%, 스킬 치명타 피해 +10%, 기본 공격 적중 시 공명력 +3(0.4초) |
| 트랩마스터(area) | 마름쇠, 독안개, 폭발 덫 | 사냥터의 주인: 지속 +15%, 광역 +10%, 단일 스킬 −15%, 기본 공격 적중 시 공명력 +3(0.4초) |
| 엘레멘탈리스트(area) | 화염 파도, 얼음 송곳, 폭풍 소환 | 원소 공명: 광역 원소 +15%, 감전 대상 +8%, 단일 스킬 −15% |
| 크로노맨서(single) | 시곗바늘, 가속, 시간 붕괴 | 늘어나는 순간: 재사용 대기 −12%, 지속 +10%, 냉기 대상 +8% |
| 세라핌(support) | 출정가, 성역, 대합창 | 끊이지 않는 찬가: 치유 +15%, 비용 −15%, 공명 찬가·출정가 재사용 대기 −15% |
| 인퀴지터(single) | 판결, 포박 사슬, 최후 선고 | 심판의 무게: 신성 +8%, 기본 공격 +8%, 약화 대상 +8% |
| 소울바인더(area) | 옭아매기, 목줄 걸기, 조이기 | 사슬 매듭: 옭아매기·목줄 걸기·조이기 +35%, 묶인 적 +10%, 기본 공격 −40%, 단일 스킬 −20%, 받는 피해 −12%, 최대 생명력 +10%, 기본 공격 적중 시 공명력 +3(0.4초) |
| 템페스트(single) | 번개 채찍질, 벼락 터뜨리기, 끝내기 | 벼락 끝: 번개 채찍질·벼락 터뜨리기·끝내기 +10%, 받는 피해 −12%, 최대 생명력 +10%, 기본 공격 적중 시 공명력 +3(0.4초) |
| 게일댄서(single) | 바람 가르기, 맞받기, 휘모리 | 되받는 칼날: 가림새·맞받기 +15%, 가림새 재사용 대기 −10%, 박자가 있을 때 주는 피해 +6%, 받는 피해 −15%, 최대 생명력 +15% |
| 하모니스트(support) | 장단 맞추기, 추임새, 한달음 | 이어지는 장단: 순풍가·장단 마당 재사용 대기 −15%, 대무 +10%, 주는 피해 −5%, 받는 피해 −15%, 최대 생명력 +15% |

체인리퍼·윈드댄서 전직 스킬 가운데 옭아매기·목줄 걸기·조이기·번개 채찍질·끝내기·바람 가르기·맞받기·휘모리·한달음과 두 궁극기는
`by_weapon` 으로 보조 무기(사슬낫·쌍선)판을 따로 둔다(사슬낫은 끌어온 뒤 묶거나 내려치고, 쌍선은 던지고 되받는다).
벼락 터뜨리기·장단 맞추기·추임새는 두 계열이 같다. 하모니스트는 치유가 없고, 받은 박자(`shared_tempo`, 받은 쪽이 쌓지 않는 별도 상태)·
가속·공명력·보호막·견고로 파티를 받친다. 스킬별 수치·연출과 적용 뒤 수정 내역은 `docs/modules/clazz_new_classes_advanced.md` §0·§2·§3.

궁극기(레벨 50, 재사용 90→78초 / 100→84초, 공명력 약 50, Display 연출 + 소리): 뱅가드 거인의 대검(도약 내려찍기·기절·넉백),
윈드체이서 장대비(5초 화살 폭풍·감전), 아르카나 특이점(끌어당김 후 2초 뒤 붕괴), 오라클 하늘 종(신성 피해·기절·아군 치유),
체인리퍼 금 가는 소리(앞 16칸을 갈라 감전·결박, 0.8초 뒤 돌아온 소리가 묶인 적을 다시 때림. 사슬낫은 9칸 안의 적을 끌어와 두 번 베고 출혈·감전),
윈드댄서 열두 부채(둘레 5칸 테두리에 부채 열둘이 서서 벤 뒤 아군에게 보호막).

특성: 직업마다 직업 트리 24개(10단) + 전직 트리 6개씩(3단) + 시너지 3개 = 39개, 6직업 234개.
시너지: 뱅가드 돌진과 도약(돌진 베기+도약 강타)·돌고 가르기(회전 참격+대지 가르기)·수호의 결의(울림 방패+종지기의 결의),
윈드체이서 표식과 관통·독 묻은 덫·불타는 화살비, 아르카나 열충격·전도체·느린 과녁, 오라클 종과 망치·찬가와 파동·가호와 종탑,
체인리퍼 묶고 깨기(휘감기+파열음)·그물질(낚아채기+가두리)·번개 뒤 천둥(파공+벽력),
윈드댄서 디디고 베기(디딤새+바람날)·막고 마무리(가림새+대무)·판 깔기(순풍가+장단 마당).
특성으로 박자를 주거나 결박 점감을 줄이지 않는다(`docs/modules/clazz_new_classes_advanced.md` §1).

특성 포인트: 레벨 10부터 레벨당 1점(레벨 100 = 91점). 초기화 = `150 × 레벨 × min(10, 유료 초기화 횟수)` 골드, 첫 회 무료.
전직 변경 = `300 × 레벨 × min(5, 변경 횟수 + 1)` 골드.

밸런스 기준: 단일 대상 주력기 계수 1.5–2.4, 광역 0.8–2.0, 지속 피해 주기당 0.2–0.4, 비용 10–35(레벨 1 최대 공명력 ≈ 100, 재생 2/s),
재사용 대기 3–45초. 순위 1→5 계수 약 +40%, 공명력 비용 약 −18%(`cost` 순위별 목록, 콘텐츠 테스트가 감소를 검증). 순위 비용 1/1/2/2/3 → 기본 스킬 8개 전부 최대 순위 = 70 포인트(레벨 100 획득 99).

### 5.1 밸런스 시뮬레이션 (`clazz.balance`)
`DpsSimulator`(순수, 서버 불필요)는 0.05초 틱으로 180초 전투를 돌린다: 공용 대기 0.4초, 시전 시간, 공명력·재생, 기대값 치명타,
상태이상(화상·출혈 지속 피해, 감전 받는 피해, 냉기→빙결, 강화·가속), 지연·장판·정신 집중·투사체 비행·연쇄, 특성 트리거(내부 대기·결정적 확률),
표식, 시간에 따라 선형으로 줄어드는 대상 생명력, 몬스터 방어도 `Balance.mobArmor(L, 1)`.
장비: 레벨에 맞는 희귀 무기 평균 피해, 주 능력치 접두사 최고 단계 중앙값 × 8부위. 스킬 바: 기대 가치 상위 5개(포인트 한도 내).
`TalentPlanner` 는 포인트마다 45초 시험 전투에서 DPS 가 가장 오르는 노드를 고른다(탐욕).
`BalanceSimulationTest`: 레벨 10/30/45/50/60/100 에서 6직업 각각의 최고 단일 대상 DPS 가 평균의 ±15% 안,
광역 전직은 단일 대상 형제 전직보다 광역은 높고 단일은 낮으며, 탱커·지원 형제보다 광역이 5% 이상 높다. 레벨이 오르면 피해도 오른다.
표는 `plugin/build/reports/clazz-balance.txt`. 게임 안에서는 `/rpgclass simulate <class> <spec|none> <level>`(비동기, 동시에 하나만).
궁극기·특성이 하나도 없는 직업은 표에만 나오고("not tuned") 밴드 검사에서 빠진다. 지금 번들 6직업은 모두 검사 대상이다.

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
| `/특성` (별칭 `/talents`) | — | 특성 창 |
| `/전직` (별칭 `/spec`) | — | 첫 전직 비교 화면(레벨 30, 미전직) |
| `/rpgclass setspec <player> <spec\|none>` | `resona.admin` | 비용 없이 전직 설정/해제(레벨 30 미만 거부) |
| `/rpgclass resettalents <player>` | `resona.admin` | 무료 특성 초기화(초기화 횟수 미증가) |
| `/rpgclass givetalentpoints <player> <-1000..1000>` | `resona.admin` | 보너스 특성 포인트 |
| `/rpgclass simulate <class> <spec\|none> <level>` | `resona.admin` | 계획된 특성·자동 스킬 바로 단일/5마리 DPS 와 상위 피해원 6개 |
| `/rpgclass castskill <player> <skill>` | `resona.admin` | QA: 그 직업 스킬을 1번 칸에 올리고(미습득이면 1순위) 마력·재사용 초기화 후 시전 |

## 7. 설정 (`modules/clazz.yml`)

| 키 | 기본 | 설명 |
|---|---|---|
| `casting.global-cooldown-ms` | 400 | 스킬 간 공용 대기 |
| `casting.cooldown-reduction-cap` | 0.40 | CDR 상한 |
| `casting.bolt-min-interval` | 0.3 | 마력탄 최소 간격(초) |
| `casting.range-tolerance` | 3 | 집중·시전 중 사거리 여유 |
| `casting.feedback-repeat-ticks` | 12 | 같은 실패 알림 반복 간격 |
| `stance.anchor-slot` | 8 | 시작 무기를 쥐어 주는 칸(7 또는 8). 자세는 무기를 옮기지 않는다 |
| `stance.auto-exit-seconds` | 6 | 0 = 끔 |
| `stance.action-bar`, `stance.action-bar-interval` | true, 4 | 액션 바 대체 스킬 바 |
| `skills.rank-costs` | [1,1,2,2,3] | 순위별 포인트 |
| `skills.rank-level-step` | 8 | 순위당 추가 레벨 |
| `skills.reset.gold-per-level`, `skills.reset.max-multiplier` | 200, 10 | 초기화 비용(첫 회 무료) |
| `attribute.unlock-level`, `attribute.swap-gold-per-level` | 30, 40 | 공명 속성이 열리는 레벨, 변경 비용 |
| `select.limbo-radius` | 6 | 대기 위치 이동 반경 |
| `talents.start-level`, `talents.points-per-level` | 10, 1 | 특성 포인트 시작 레벨·레벨당 포인트(0–5) |
| `talents.class-tier-points` | [0,2,5,8,12,16,21,26,32,38] | 직업 트리 단 해금 점수(길이 10, 감소 불가, 어기면 경고 후 기본값) |
| `talents.spec-tier-points` | [0,3,6] | 전직 트리 단 해금 점수(길이 3) |
| `talents.reset.gold-per-level`, `talents.reset.max-multiplier` | 150, 10 | 특성 초기화 비용(첫 회 무료) |
| `spec.change.gold-per-level`, `spec.change.max-multiplier` | 300, 5 | 전직 변경 비용(첫 선택 무료) |

## 8. Art requirements (아트 요구 사항)

명명·크기는 `docs/ART.md`. 아이템 모델이 팩에 없으면 코드는 대체 아이템(스킬의 `material`, 투사체·장판의 `display.material`)을
보여 주므로 깨진 모델 상자가 나오지 않는다. 모델이 추가되면 자동으로 쓰인다(번들 팩의 `assets/resona/items/` 목록 기준).

### 8.1 메뉴 버튼 (`resona:gui/<name>`, 16×16)
| 모델 | 크기 | 설명 |
|---|---|---|
| `gui/character_create` | 16×16 | 빈 캐릭터 슬롯. 금 테두리 빈 초상 액자 안의 `+` (없으면 `gui/feature/character` 사용) |
| `gui/slot_skill` | 16×16 | 스킬 창 하단 빈 스킬 칸. 어두운 홈(well) + 옅은 공명 고리 (없으면 회색 유리판) |

기존 모델 사용: `gui/back`, `gui/confirm`, `gui/cancel`, `gui/info`, `gui/slot_locked`, `gui/class/<id>`, `gui/feature/skills`,
`gui/feature/talents`(스킬 창 50번 칸, 특성 창 49번 요약, 전직 전 전직 칸), `gui/arrow_prev`, `gui/arrow_next`.
메뉴 배경: `menu.bg.character_select`, `menu.bg.skills`, `menu.bg.talents`(ART §14.2 `talents` 배치: 노드 칸 열 0,2,4,6,8 × 줄 0–4), `menu.bg.confirm`.
전직 비교 화면·확인 화면은 `ui.screen` 공용 아트(`Art.well`, `Art.button`, `Art.seat`)만 쓰므로 새 글리프가 없다.

#### 특성 노드 (`resona:gui/talent_<category>[_<state>]`, 16×16, 18개)
분류 6종 × 상태 3종. 바깥 2px 는 둥근 소켓 테두리(특성 창 배경의 원형 홈 18×18 안에 1px 여백으로 들어감), 안쪽 12×12 에 분류 문양.
상태: 접미사 없음 = 배움(테두리 밝은 금 `gold`, 문양 완전 채색, 바깥 1px 은은한 발광),
`_available` = 배울 수 있음(테두리 `accent`, 문양 채색 70%, 반짝임은 코드가 인챈트 광택으로 더함),
`_locked` = 잠김(테두리·문양 모두 `dim` 회색조, 명도 40%, 작은 자물쇠 없이 채도만 뺌).

| 분류 | 문양(12×12) | 주 색 |
|---|---|---|
| `offense` | 위로 교차한 두 칼날 | `hp` 붉은색 |
| `defense` | 정면 방패, 가운데 세로 줄 | `info` 청색 |
| `utility` | 원 안의 공명 파동 세 줄 | `mp` 하늘색 |
| `mastery` | 다이아몬드 안의 별 | `rare` 보라 |
| `keystone` | 큰 팔각 보석(트리 꼭대기용, 테두리 2px 더 두껍게 보이게) | `legendary` 주황 |
| `synergy` | 서로 맞물린 두 고리 | `set` 청록 |

#### 전직 문장 (`resona:gui/spec/<id>`, 16×16, 8개)
특성 창 전직 쪽 3줄 패시브 칸, 전직 후 4줄 가운데 칸에 쓴다. 직업 색 테두리 1px(뱅가드 `hp`, 윈드체이서 `uncommon`, 아르카나 `rare`, 오라클 `set`), 어두운 바탕 위 금속 문장.

| 모델 | 설명 |
|---|---|
| `gui/spec/breaker` | 금이 간 바위를 내려치는 대형 망치, 파편 3개 |
| `gui/spec/guardian` | 정면 큰 탑 방패, 가운데 공명 고리 |
| `gui/spec/sniper` | 조준경 십자선 안의 화살촉 |
| `gui/spec/trapper` | 벌어진 쇠덫과 옆의 초록 독병 |
| `gui/spec/elementalist` | 삼각형으로 놓인 불꽃·얼음 결정·번개 세 점 |
| `gui/spec/chronomancer` | 기운 모래시계, 아래로 흐르는 보라 모래 |
| `gui/spec/hymnist` | 펼친 악보 위의 작은 금 종 |
| `gui/spec/judicator` | 저울 위에 가로놓인 종망치 |

### 8.2 스킬 아이콘 (`resona:skill/<id>`, 16×16, 스킬 창·HUD 공용)
HUD 스킬 바용 글리프 `icon.skill.<id>` (16×16, ascent −1, ART §13) 도 같은 그림으로 필요하다. 직업 색 테두리: 뱅가드 `hp`, 윈드체이서 `uncommon`, 아르카나 `rare`, 오라클 `set`.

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

### 8.3 전직·궁극기 스킬 아이콘 (`resona:skill/<id>`, 16×16, 28개)
8.2 와 같은 규칙(직업 색 테두리, HUD 글리프 `icon.skill.<id>` 16×16 ascent −1 도 같은 그림). 궁극기 4개는 테두리를 금색 `gold` 2px 로 하고 모서리에 작은 별을 넣어 구분한다.
모델이 없으면 스킬의 `material`(괄호)로 대체된다.

| 모델 | 설명 |
|---|---|
| `skill/shatter_strike` | 망치 머리가 바위를 쪼개며 사방으로 튀는 파편 (mace) |
| `skill/quake` | 동심원으로 갈라지는 지면과 솟는 돌기둥 (cracked_deepslate_bricks) |
| `skill/cataclysm` | 거대한 균열에서 치솟는 붉은 용암 기둥 (tnt) |
| `skill/bulwark_bash` | 방패 모서리로 들이받는 충격선 (shield) |
| `skill/aegis_wall` | 반투명 청록 방벽 세 장이 겹친 벽 (netherite_chestplate) |
| `skill/retribution` | 방패 뒤에서 앞으로 터지는 금빛 반격 파동 (netherite_sword) |
| `skill/titans_fall` | 하늘에서 수직으로 내려꽂히는 거대한 대검, 아래 붉은 충격 고리 (netherite_sword) |
| `skill/deadeye_shot` | 눈 모양 조준경 중심을 관통하는 밝은 화살 (spectral_arrow) |
| `skill/crippling_shot` | 다리 힘줄에 꽂힌 화살과 아래로 처지는 사슬 문양 (tipped_arrow) |
| `skill/killshot` | 붉은 해골 과녁 정중앙의 화살 (arrow) |
| `skill/caltrops` | 바닥에 흩어진 네 갈래 쇠가시 다섯 개 (iron_nugget) |
| `skill/poison_cloud` | 부풀어 오른 초록 독구름과 해골 기포 (fermented_spider_eye) |
| `skill/blast_trap` | 화약통이 달린 압력판과 불꽃 심지 (tnt_minecart) |
| `skill/storm_of_arrows` | 하늘의 활 아래로 쏟아지는 화살 다발, 노란 번개 한 줄 (crossbow) |
| `skill/flame_wave` | 앞으로 휘몰아치는 부채꼴 불길 (blaze_powder) |
| `skill/glacial_spike` | 지면에서 비스듬히 솟은 하늘색 빙하 가시 (packed_ice) |
| `skill/storm_call` | 먹구름에서 떨어지는 세 줄기 번개 (lightning_rod) |
| `skill/temporal_lance` | 시계 바늘 모양 보라 창 (amethyst_shard) |
| `skill/accelerate` | 앞으로 기운 시계판과 속도선 세 줄 (clock) |
| `skill/time_collapse` | 안쪽으로 접혀 무너지는 시계판, 보라 균열 (ender_eye) |
| `skill/singularity` | 검은 구체를 감싸는 보라 강착 원반, 빨려 드는 입자 (ender_pearl) |
| `skill/hymn_of_valor` | 음표와 그 뒤의 붉은 검 (goat_horn) |
| `skill/sanctuary` | 바닥의 금빛 원과 위로 오르는 빛기둥 (beacon) |
| `skill/choir_of_light` | 원을 이룬 작은 종 다섯 개와 흰 빛 (glowstone) |
| `skill/verdict` | 내려치는 종망치와 금빛 십자 문양 (golden_axe) |
| `skill/chains_of_judgment` | 금빛 사슬 두 줄이 엇갈려 묶은 원 (iron_chain) |
| `skill/final_sentence` | 갈라진 종과 위에서 떨어지는 금빛 칼날 (bell) |
| `skill/grand_toll` | 하늘의 거대한 종과 아래로 퍼지는 금빛 음파 세 겹 (bell) |

체인리퍼·윈드댄서의 기본 스킬 아이콘 16개는 `docs/modules/clazz_new_classes.md` §11.3, 전직·궁극기 아이콘 14개와 연출 모델
(`fx/ult/*` 큰 채찍·부채 등)은 `docs/modules/clazz_new_classes_advanced.md` §11 과 `docs/ART.md` 아이콘 표가 기준이다(직업 색 테두리: 체인리퍼 `legendary`, 윈드댄서 `mythic`).

### 8.4 스킬 효과 디스플레이 (`resona:fx/<name>`, ItemDisplay)
| 모델 | 크기 | 설명 | 대체 |
|---|---|---|---|
| `fx/fireball` | 16×16 평면(빌보드) | 주황·노랑 불덩이, 밝기 15 고정 | `fire_charge` |
| `fx/frost_lance` | 3D 권장(길이 1블록) | 하늘색 반투명 얼음 창, 회전 | `prismarine_shard` |
| `fx/snare_trap` | 3D 권장(바닥에 눕는 덫) | 열린 쇠덫 | `tripwire_hook` |
| `fx/time_warp` | 16×16 평면, 회전 | 보라 시계 문양 | `clock` |
| `fx/guardian_totem` | 3D 권장(높이 약 1.5블록) | 돌 받침 위의 작은 종탑, 청록 문양 | `bell` |
| `fx/blast_trap` | 3D(16×4×16 픽셀, 바닥에 눕힘, 표시 배율 0.7) | 쇠 압력판 위 붉은 화약통 2개와 심지, 가장자리 경고 줄무늬 | `tnt_minecart` |

#### 궁극기 연출 (`resona:fx/ult/<name>`, ItemDisplay, `show` 동작)
모두 비영속이며 `show` 가 크기·높이·회전을 보간한다(시작 배율 → `end_scale`, `ticks` 동안). 모델은 원점 중심, +Y 위, 블록 1칸 = 16픽셀 기준으로 만들고
아래 "표시 배율"로 커진다. 발광(밝기 15) 고정. 모델이 없으면 괄호 안 바닐라 아이템이 같은 애니메이션으로 나온다.

| 모델 | 형태·크기 | 연출(코드) | 설명 | 대체 |
|---|---|---|---|---|
| `fx/ult/titan_blade` | 3D, 길이 32px(2블록) 칼끝이 −Y | 배율 3.5→5.0, 높이 4에서 3.2 하강, 26틱 | 날 폭 6px 의 거대한 흑철 대검, 날에 붉은 공명 균열 무늬, 손잡이에 금 테 | `netherite_sword` |
| `fx/ult/titan_crater` | 평면 32×32(바닥, 두께 0) | 배율 1→6, 40틱 | 방사형 균열 8갈래와 가장자리 붉은 빛, 가운데 검게 꺼진 땅 | `cracked_deepslate_tiles` |
| `fx/ult/sky_bow` | 3D, 높이 32px, 정면 −Z | 배율 3→4, 높이 7, 180° 회전, 100틱 | 반투명 연두 공명의 활, 시위에 빛 화살 3개 | `bow` |
| `fx/ult/arrow_sigil` | 평면 32×32(바닥) | 배율 1→7, 90° 회전, 100틱 | 원형 과녁 문양, 안쪽에 화살 표식 8개가 방사형, `uncommon` 녹색 | `target` |
| `fx/ult/singularity_core` | 3D 구 16px | 배율 0.6→3.2, 720° 회전, 44틱 | 검은 핵과 보라 강착 원반(기울기 20°), 원반 바깥이 밝음 | `ender_eye` |
| `fx/ult/singularity_ring` | 3D 고리 16px, 두께 2px | 3개를 반경 2.5에 배치, 배율 1→0.4, −540° 회전, 40틱 | 보라·흰 입자 띠가 감긴 얇은 고리(안쪽으로 빨려 드는 느낌) | `end_crystal` |
| `fx/ult/grand_bell` | 3D, 높이 24px | 배율 2.5→4, 높이 6에서 3 하강, 45° 회전, 50틱 | 금색 대종, 표면에 RESONA 공명 고리 각인, 안쪽 추가 보임 | `bell` |
| `fx/ult/toll_wave` | 평면 32×32(바닥) | 배율 1→8, 34틱 | 금빛 동심원 음파 세 겹, 바깥으로 갈수록 투명 | `gold_block` |

## 9. 한계
- 공명 교차(60레벨 다른 직업 스킬 1개, 스킬 창 43번 칸)와 공명 각인(스킬 변형)은 아직 없다. 43번 칸에는 잠긴 자리 아이콘(`gui/slot_locked`)과
  설명 툴팁(`clazz.menu.cross.*`)만 둔다(설명 없는 빈 홈 금지 — ART §17). 스킬 목록에서 아직 안 배운 스킬은 `IconState.dim` 회색 아이콘이다.
- 전직 변경 NPC(직업 교관)는 NPC 모듈이 `ClassService.openSpecChange(player)` 를 호출해야 한다. 그 전까지 이미 전직한 플레이어는 관리자 `setspec` 으로만 바꾼다.
- 독(poison) 상태이상이 전투 모듈에 없어 독화살·독안개는 지속 피해 장판 + 약화로 표현한다.
- 스킬 바 HUD 는 HUD 모듈 몫이다. 그 전까지 액션 바 대체 표시를 쓴다.
- 밸런스는 시뮬레이션 기준이다: 대상은 한 마리 대표 상태(5마리 시나리오도 같은 상태 공유), 이동·회피·사거리 이탈 없음, 근접 거리 3·원거리 12 고정,
  출혈 가동률 0.5, 확률은 결정적으로 분배, 아군 버프·치유·보호막 가치는 DPS 에 넣지 않는다(세라핌·이지스 DPS 가 낮은 이유). 궁극기는 자동 스킬 바에 잘 들지 않아 표 수치에 거의 없다.
- 힘·민첩 직업은 주 능력치가 공명력을 늘리지 않아 중간 레벨에서 공명력이 모자란다. 뱅가드·윈드체이서·체인리퍼 전직 패시브의 "기본 공격 적중 시 공명력" 이 이를 메운다(능력치 체계 자체는 손대지 않음).
- 시뮬레이터는 하모니스트의 받은 박자·가속·공명력·보호막과 체인리퍼의 결박·끌어오기 같은 제어 가치를 DPS 에 넣지 않는다. 하모니스트 DPS 가 낮은 이유다.

## 10. 뱅가드 검과 방패 (`by_weapon.sword_shield`)

뱅가드의 두 무기 계열은 기본 스킬이 같았다. 그래서 검과 방패는 대검보다 무기 피해만 낮고(계열 배율 0.85, 한손 베기 0.8초) 하는 일이 같았다.
검과 방패판 네 개를 `content/skills/vanguard.yml` 의 `by_weapon.sword_shield` 로 덮어써서 방패 쪽에 "막고, 받아치고, 아군 곁에 선다"는
몫을 준다. 이름·아이콘·습득 레벨·재사용 대기 칸은 공유한다. `by_weapon.<계열>.name` 으로 이름도 바꿀 수 있지만 검과 방패는 이름을 그대로 두고 이름에 맞는 동작으로만 바꿨다.
대지 가르기·회전 참격·도발의 함성·종지기의 결의는 두 계열이 같다.

| 스킬 | 대검(기본값) | 검과 방패 |
|---|---|---|
| 돌진 베기(1) | 7칸 돌진, 지나간 적 계수 1.3 + 출혈 4초 | 6칸 돌진, 계수 1.1 + 출혈 3초 + 약화 4초. 시전하면 견고 3초 |
| 울림 방패(3) | 반경 5 아군 보호막 1.0 + 최대 생명력 8%, 자신 견고 4초 | 아군 보호막 0.7 + 5%(견고 없음). 2–2.5초 막기(받는 피해 −50%), 4.5칸 안의 공격자에게 반격 2회: 90° 원뿔 계수 0.9 + 약화 4초, 반격하면 자신 강화 3초 |
| 도약 강타(14) | 반경 4 계수 2.0 + 기절 + 넉백 | 반경 3.5 계수 1.7 + 기절, 넉백 없음. 반경 5 적 도발 2초, 반경 5 아군(자신 포함) 보호막 0.5 + 4%, 5초 |
| 균열 내리찍기(18) | 10칸 줄(폭 2.5) 계수 2.4, 공중으로 띄움 | 7칸 줄(폭 3.5) 계수 2.2 + 약화 5초, 뒤로 밀어냄(세기 0.9) |

규칙
- **자주 쓰는 근접기는 밀지 않는다.** 한손 검은 3칸 안에서 싸운다. 바람날(윈드댄서)처럼 맞은 적을 밀어내면 다음 베기가 닿지 않는다.
  밀어내기는 재사용 대기가 긴 자리 만들기 기술(균열 내리찍기)에만 둔다. 도약 강타 방패판은 넉백을 빼고 도발로 적을 붙잡는다.
- **출혈은 남긴다.** 돌진 베기 방패판도 짧게(3초) 출혈을 건다. 뱅가드 특성 "피의 냄새"(출혈 대상 +4%/순위)와 시너지 "돌진과 도약"
  (출혈 대상에게 도약 강타 +25%)이 검과 방패에서도 죽지 않게 하려는 것이다.
- **막기 자세는 하나다.** `guard` 는 시전자마다 한 칸이라 새 막기가 앞의 막기를 덮어쓴다. 지금 뱅가드에서 막기를 쓰는 스킬은
  울림 방패 방패판 하나라 겹치지 않는다. 막기 스킬을 더 넣을 때는 이 점을 설명에 적는다.
- **가장 가까운 기존 기술과 다르게 둔다.** 가림새(윈드댄서 3)는 1.2초·80%·반격 1회·기절, 맞받기(게일댄서 45)는 2초·55%·반격 3회,
  방패 후려치기(이지스 30)는 대상 하나 기절이다. 울림 방패 방패판은 아군 보호막과 함께 나가는 막기이고, 반격이 약화를 걸고 시전자를 강화한다.
- 이지스 전직 스킬(방패 후려치기·방패벽·응징)은 두 계열이 같다. 대검을 든 이지스도 있을 수 있어서다.

밸런스(`ShieldFamilyBalanceTest`, 시뮬레이터는 보호막·막기·약화·견고에 값을 주지 않는다): 검과 방패 DPS 는 같은 레벨·전직의 대검 대비
단일 0.86–0.99, 광역 5마리 0.77–0.94. 방패판을 넣기 전에도 0.86–1.00 이었다(계열 배율 0.85 를 빠른 한손 베기가 메운다). 10레벨 단일 0.99 는
그 때문이고, 30레벨 이지스 광역 0.77 은 특성 계획기가 출혈 특성 줄기("피의 냄새" → "핏빛 칼날")를 덜 고르는 탓이다. 시험 밴드는 0.75–1.00(이지스 광역만 1.05까지)
(대검을 넘지 않고, 함정이 될 만큼 낮지 않게). 방패 쪽 몫은 숫자 밖에 있다: 무기 고정 접사 받는 피해 −1.7~6%, 막기 −50%, 약화(적 주는 피해 −15%),
아군 보호막.

## 11. 윈드체이서 쌍단검 (`by_weapon.daggers`)

스킬 15개 모두 쌍단검판이 있다. 칸·습득 레벨·순위·재사용 대기를 공유하고, 든 무기에 따라 이름·설명·동작이 자동으로 바뀐다
(`skills.resolved(session, def)`; 스킬 책·특성·각인 창도 든 무기의 이름을 쓴다).

| Lv | 활 | 쌍단검 | 동작 |
|---|---|---|---|
| 1 | 관통 사격 | 꿰뚫기 | 6칸 돌진, 스친 적 모두 찌름(`path`) |
| 1 | 속사 | 난도질 | 앞 3.6칸 네 번 베기, 적 둘까지. 마지막은 교차 베기 |
| 3 | 후퇴 도약 | 그림자 걸음 | 대상 등 뒤로 이동(`flank`), 대상이 없으면 뒤로 도약 |
| 6 | 독화살 | 독니 | 근접 찌르기 + 반경 2.4 독안개 |
| 10 | 화살비 | 칼날비 | 둘레 4칸, 시전자를 따라다님 |
| 14 | 덫 | 발목 덫 | 발밑 설치 + 뒤로 3.5칸(`hop`) |
| 18 | 약점 표식 | 급소 표식 | 근접, 감전 2중첩 |
| 24 | 화약 화살 | 화약 단검 | 꽂고 물러난 뒤 0.75초 후 반경 3.5 폭발 + 화상 |
| 30 | 저격 | 급소 찌르기 | 짧은 시전, 등 뒤에서 추가 피해(`when: {behind: true}`) |
| 30 | 마름쇠 | 마름쇠 | 7칸 달리며 길(8×4)에 뿌림 |
| 45 | 힘줄 끊기 | 힘줄 끊기 | 근접, 둔화·감전 2중첩 |
| 45 | 독안개 | 독안개 | 발밑 반경 4.5, 안에서 가속 |
| 50 | 장대비 | 천 개의 칼날 | 5초 채널, 둘레 9칸 적 사이를 옮겨 다님(`dart`) |
| 60 | 처형 사격 | 처형 | 대상에게 돌진 |
| 60 | 폭발 덫 | 폭발 덫 | 발밑 설치 + 뒤로 5.5칸 |

엔진 키
- `delivery: {type: flank, distance, ticks, lift, trail, retreat: [...]}` (`aim: enemy`): 대상 등 뒤 바닥으로 옮기고 `actions` 를 실행한다. 자리가 없으면 옆으로,
  그것도 없으면 제자리에서 실행한다. 대상이 없으면 `actions` 대신 `retreat` 를 실행하고 뒤로 도약한다.
- `{type: hop, distance, lift}`: 시선은 그대로 두고 뒤로 뛴다.
- `{type: dart, range, reach, actions}`: 가장 오래전에 벤 적 앞으로 옮겨 그 적을 주 대상으로 실행한다. 시선은 돌리지 않는다.
- `when: {behind: true}`: 대상 시선 기준 뒤쪽에 있을 때만.
- 특성·패시브 조건 `blades_within: N`(`min_distance` 와 함께): 쌍단검을 들면 거리 조건 대신 N칸 안을 본다(데드아이 패시브, 먼 과녁, 먼 시야, 촉 특성).

밸런스(`DaggerFamilyBalanceTest`): 단일 대상은 활보다 강하고 범위는 비슷하거나 약하다. 시뮬레이터는 이동 손실을 모르므로 목표 10%보다 위에 띠를 둔다.
**주의:** `by_weapon` 은 적은 키만 덮는다. 활의 `delivery`(발사체 `volleys`)가 남지 않도록 근접판은 `delivery: {type: instant}` 를 꼭 적는다.
그림은 `tools/pack/art/basic_fx.py` 의 `knife`(날아가고 꽂힌 단검)와 `stab`(찌르기)이다.

## 12. 아르카나 마도서 (`by_weapon.tome`)

지팡이는 멀리서 크게 한 방, 마도서는 움직이면서 여러 발·몸 둘레 싸움이다. 스킬 15개 모두 마도서판이 있고 칸·습득 레벨·순위·대기 시간은 같다.

| Lv | 지팡이 | 마도서 | 동작 |
|---|---|---|---|
| 1 | 화염구 | 불씨 낱장 | 불붙은 종이 세 장 부채꼴, 각각 폭발 |
| 1 | 서리 창 | 서리 책갈피 | 꿰뚫고 돌아오며 한 번 더(`return`) |
| 3 | 연쇄 번개 | 번개 필사 | 적 셋에게 글자, 0.7초 뒤 동시에 벼락 |
| 6 | 점멸 | 접힌 쪽 | 3초 안에 다시 누르면 복귀(`recall`) |
| 10 | 마력 폭발 | 휘도는 낱장 | 3초 동안 몸 둘레를 베고 밀어냄 |
| 14 | 시간 왜곡장 | 느린 문단 | 좁고, 따라다님 |
| 18 | 운석 낙하 | 별똥별 구절 | 집중 없이 다섯 개, 마지막만 기절 |
| 24 | 공명 광선 | 낭독 | 걸으며 가까운 적에게 자동 연사 |
| 30 | 화염 파도 | 타는 여백 | 둘레로 불 고리 |
| 30 | 시곗바늘 | 세 바늘 | 뒤로 갈수록 센 세 발(`ramp`) |
| 45 | 얼음 송곳 | 얼음 각주 | 앞으로 줄지어 세 번 |
| 45 | 가속 | 건너뛴 쪽 | 강화는 짧고 다른 대기 시간 감소(`hasten`) |
| 50 | 특이점 | 마지막 장 | 둘레 폭풍 3초 뒤 폭발 |
| 60 | 폭풍 소환 | 뇌우의 장 | 뇌운이 따라다님 |
| 60 | 시간 붕괴 | 되감기 | 2초 동안 준 피해 일부를 한꺼번에(`rewind`) |

## 13. 오라클 성종 지팡이 (`by_weapon.bellstaff`)

종망치는 앞에서 때리고, 성종 지팡이는 뒤에서 원하는 곳에 소리를 보낸다. 아군을 고르는 스킬은 혼자일 때 자신에게 걸린다.

| Lv | 종망치 | 성종 지팡이 | 동작 |
|---|---|---|---|
| 1 | 신성 강타 | 맑은 울림 | 원거리 탄, 맞은 곳 근처 아군 회복 |
| 1 | 치유 찬가 | 번지는 찬가 | 아군에게 한 번 더 옮겨 감 |
| 3 | 심판의 종 | 세 번 치는 종 | 작게 둘, 크게 하나. 마지막만 기절 |
| 6 | 가호 | 먼 가호 | 대상 두껍게, 둘레 얇게 |
| 10 | 정화 | 정화의 물결 | 지정한 곳의 아군에게서 하나씩(`max`) |
| 14 | 공명 찬가 | 맡긴 찬가 | 아군을 따라다님 |
| 18 | 울림 파동 | 되울림 | 나갈 때 밀고 돌아올 때 치유 |
| 24 | 수호 종탑 | 메아리 종탑 | 내 치유에 함께 울림(`answer`) |
| 30 | 출정가 | 돌림노래 | 아군에서 아군으로 번짐 |
| 30 | 판결 | 먼 판결 | 원거리 빛기둥 |
| 45 | 성역 | 먼 성역 | 지정한 곳에 펼침 |
| 45 | 포박 사슬 | 모으는 사슬 | 지정한 곳으로 끌어모아 묶음 |
| 50 | 하늘 종 | 하늘의 종소리 | 6초 동안 울리고 끝에 크게 |
| 60 | 대합창 | 점점 크게 | 걸으며 세 번, 갈수록 넓게 |
| 60 | 최후 선고 | 옮겨 가는 선고 | 대상이 쓰러지면 옮겨 감(`pass_on`) |

밸런스는 `TomeFamilyBalanceTest`·`BellstaffFamilyBalanceTest` 가 같은 직업의 다른 무기와 견준다. 그림은 `tools/pack/art/script_fx.py`.
설명문에서 종류가 같은 연속 `delay` 는 한 묶음으로 합쳐 "합계"로 적는다(`clazz.desc.delay_total`).
