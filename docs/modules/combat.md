# 전투 모듈 (`combat`)

패키지 `gg.resona.combat`. 피해 파이프라인, 바닐라 피해 통합, 사망/부활, 상태이상, 전투 태그,
피해 표시, 저체력 연출, 훈련용 허수아비를 담당한다. 다른 모듈은 `CombatService` 만 사용한다.

```java
CombatService combat = plugin.services().require(CombatService.class);
```

## 1. 핵심 개념

| 타입 | 설명 |
|---|---|
| `Combatant` | 전투 참여자 SPI. 레벨, 스탯 시트, 생명력 풀, 등급, 약점 원소, 제어 저항(`controlResistance`). |
| `CombatantResolver` | `LivingEntity → Combatant` 변환기. `priority()` 가 높은 순서로 조회한다. `onDeath(victim, killer, contributions)`, `onRemove(entity)` 콜백을 받는다. |
| `Element` | `PHYSICAL, FIRE, FROST, LIGHTNING, VOID, HOLY`. 물리는 `ARMOR`, 그 외는 원소 저항 스탯으로 경감한다. |
| `DamageType` | `MELEE, PROJECTILE, SKILL`(회피·흡혈 가능), `DOT, ENVIRONMENT, THORNS, TRUE`(불가). `ENVIRONMENT`/`TRUE` 는 스탯 배율을 적용하지 않는다. |
| `DamageRequest` | 불변 요청. `DamageRequest.builder(attacker, target)` → `type`, `element`, `coefficient`, `flat`, `canCrit`, `ignoreArmor`, `noLifeSteal`, `aoe`, `noThorns`, `silent`, `skill`. |
| `DamageResult` | `amount, absorbed, raw, crit, dodged, killed, outcome(APPLIED/DODGED/PVP_BLOCKED/INVALID_TARGET/CANCELLED)`. |

기본 해석기:

- 플레이어 → `PlayerCombatant` (세션 스탯/자원 풀 사용, 등급 normal, 제어 저항 0).
- 훈련용 허수아비(Mannequin, PDC `resona:combat_dummy`) → 우선순위 1000.
- 등록된 해석기가 없는 `Mob` → `VanillaCombatant`. 레벨은 `ZoneLevelHook` (없으면 1), 스탯은
  `CombatStats.mobSheet(level, NORMAL, …)` (BALANCE.md 의 mobHealth/mobDamage/mobArmor). 생명력 비율을 바닐라 체력에 반영한다.
- `ArmorStand` 와 NPC 표식이 있는 엔티티는 전투 대상이 아니다.

몬스터 모듈은 자체 `CombatantResolver` 를 `registerResolver` 로 등록해야 한다(우선순위 0 초과 권장).

## 2. 피해 공식 (BALANCE.md 구현)

`engine/DamageFormula` (순수 함수, 단위 테스트 포함). 난수 순서: 회피 → 무기 굴림 → 치명타 → 변동.

```
base   = flat 이 NaN 이면 무기 피해 굴림(WEAPON_DAMAGE_MIN..MAX), 아니면 flat
base  *= coefficient
무기 굴림일 때만: base *= mainStatMultiplier(주 스탯) × amplifier(원소/스킬/정예 피해 증가, 최소 0.1)
치명타: × CRIT_DAMAGE
경감:  (1 − armorReduction 또는 resistReduction(관통 적용, 공격자 레벨 기준))
레벨 차: × levelDiffDamageFactor
변동:  × 0.95..1.05
배율:  × 공격자 dealt(강화/약화) × 대상 taken(감전, 약점 원소 +25%)
피해 감소(DR) 최대 90%, 단일 피해 상한 1e15, 회피 상한 75%
```

- `TRUE` 는 base 그대로, `ENVIRONMENT` 는 `base × (1 − DR) × taken` 만 적용한다.
- 근접 공격은 바닐라 공격 충전량으로 보정한다: 충전 ≥ 0.95 → 1, 미만 → `max(0.05, c²)`. 활은 `max(0.1, force²)`.
- 같은 대상 근접 타격 최소 간격 4틱, 휩쓸기 0.3 계수(광역 판정), 흡혈은 타격당 최대 생명력 10%·광역 50%.
- 가시(THORNS) 반사는 근접 피해에만 적용되며 연쇄 깊이는 6으로 제한한다.

### 바닐라 피해 통합

- `EntityDamageEvent` (HIGH) 를 가로채 바닐라 피해를 0 으로 만들고 파이프라인으로 처리한다.
  처리 결과가 `APPLIED` 가 아니면 이벤트를 취소한다. `KILL`/`SUICIDE` 원인은 그대로 통과한다.
- 몬스터 공격(근접, 투사체, 크리퍼 폭발 ×2.5, 워든 음파 ×2.0, 비플레이어 마법)은 해당 몬스터의 `Combatant` 로 피해를 계산한다.
- 플레이어 투사체는 발사 시점 스냅샷(`ProjectileTracker`)으로 계산한다. 활/석궁/삼지창 외 투사체(눈덩이 등)는 피해 0.
- 환경 피해(`EnvironmentRules`): `바닐라 피해 / 20 × factor` = 최대 생명력 대비 비율. 원인별 모드 `percent | non_lethal | kill | ignore`.
  기본값: 낙하 0.8, 화염 0.6, 용암 0.5, 익사 0.5, 독 비치명 0.6, 공허 즉사, 허기/가시 무시. 등급 계수: 일반 1, 정예 0.5, 챔피언 0.25, 보스 0.
- **무적 시간 복원(`engine/HurtCooldown`)**: 바닐라는 이벤트 후 피해(항상 0)를 `lastHurt` 로 저장하므로, 그대로 두면 무적 시간 중
  용암·불·선인장·마그마·압착이 매 틱 들어가고 슬라임 접촉·다중 발사 석궁이 중복 타격한다. 그래서 환경 피해는 대상별로,
  공격은 (대상, 공격자) 쌍별로 바닐라와 같은 창(최대 무적 틱의 절반 = 10틱, 플레이어 투사체는 5틱) 안의 중복 타격을 막는다.
  환경 피해는 창 안에서 더 강한 타격이면 차이만 적용한다(바닐라 규칙). 플레이어 근접은 기존 충전량·대상별 4틱 간격 규칙을 따른다.
- 방패(막기 아이템)로 정면 공격을 막으면 바닐라 BLOCKING 보정이 감지되어 RPG 피해가 `shield.block-reduction`(기본 50%) 감소한다.
- 크리퍼 폭발은 바닐라 거리·엄폐 감쇠 비율(`바닐라 피해 / (14 × 반경 + 1)`, 0.05~1)을 계수에 곱한다.
- PvP 판정은 길들인 동물에게도 적용된다: 주인이 있는 펫의 공격은 주인의 공격으로 보고 PvP 규칙을 확인하며, 주인이 오프라인이면 막는다.
  플레이어가 던진 해로운 투척/잔류 물약도 PvP 가 허용되지 않은 플레이어에게는 적용되지 않는다. 자기 화살이 자신에게 떨어지는 피해는 무시한다.
- 체력 회복(`EntityRegainHealthEvent`)은 취소된다. 포션 회복/재생은 `potions.*` 계수로 풀 회복으로 변환하고, 포만감 회복은 무시한다(자원 틱이 담당).
- 기절/빙결 상태의 플레이어는 공격, 활 당기기가 취소된다.

## 3. 공개 API (`CombatService`)

| 메서드 | 설명 |
|---|---|
| `deal(DamageRequest)` → `DamageResult` | 피해 처리. PvP 차단, 부활 보호(TRUE 제외), 보호막 흡수, 기여도, 전투 태그, 표시, 흡혈, 가시, 사망 처리까지 포함한다. |
| `heal(source, target, amount, isCrit)` → 실제 회복량 | 회복 배율(`HEALING_PERCENT`) 적용, 표시 포함. |
| `kill(target, killer)` | 즉시 사망 처리(틱 종료 시 실행). |
| `resolve(LivingEntity)` / `player(Player)` / `owner(LivingEntity)` | 전투 참여자/해석기 조회. |
| `registerResolver` / `unregisterResolver` | 해석기 등록. |
| `mainStatResolver(MainStatResolver)` | 직업 모듈: 플레이어 주 스탯 값 제공 (기본 STRENGTH). |
| `zoneLevelHook(ZoneLevelHook)` | 지역 모듈: 위치 → 미관리 몬스터 레벨. |
| `respawnPointProvider(RespawnPointProvider)` | 부활 위치 제공 (기본 `plugin.spawnLocation`). |
| `addPvpRule(PvpRule)` / `removePvpRule` / `isPvpAllowed(a, v)` | 규칙이 하나 이상 있고 모두 허용할 때만 PvP 허용. 기본은 PvP 금지. |
| `harmAllowed(source, target)` | 해로운 행위 허용 여부(PvP 규칙 포함). |
| `isDying(LivingEntity)` | 사망 처리 대기 중 여부. |
| `contributions(victim)` / `resetContributions(victim)` | 플레이어별 누적 피해 기여도(`Contributions.share/eligible/top`). |
| `applyEffect(target, id, source, ticks, stacks, potency, skill)` → `ApplyResult` | 상태이상 부여. `APPLIED, REFRESHED, CONVERTED, IMMUNE, BLOCKED, INVALID_TARGET, UNKNOWN_EFFECT`. |
| `removeEffect` / `hasEffect` / `effectStacks` / `getActive` / `describe(EffectView)` | 상태이상 조회. `getActive` 는 HUD 표시용 `EffectView` 목록. |
| `canAct(e)` / `canCast(e)` | 기절·빙결 / 침묵 여부. 스킬 모듈은 시전 전 `canCast` 를 확인해야 한다. |
| `settings(p)` / `saveSettings(p, s)` | 계정 단위 설정(`damageNumbers`, `lowHealthEffects`). UI 모듈의 설정 메뉴에서 사용. |
| `effects()` | `StatusEffectEngine` 직접 접근(`cleanse`, `removeIf` 등). |

### 이벤트

| 이벤트 | 시점 |
|---|---|
| `RpgDamageEvent` (취소 가능, `amount(double)` 수정 가능) | 공식 계산 후, 보호막·적용 전. |
| `RpgPostDamageEvent` | 적용(또는 회피) 후. `result()` 로 최종 결과 확인. |
| `CombatKillEvent` | 플레이어가 아닌 대상 사망 시. `killer` = 막타 플레이어 또는 최대 기여자(온라인), `contributions`, `location`. |

플레이어 사망 시 `RpgActivityEvent(DEATH)` 를 발생시킨다(context `killer`). 몬스터 처치 활동(KILL)은 몬스터 모듈이 `CombatKillEvent` 를 받아 발생시킨다.

## 4. 사망과 부활

- 0 생명력 판정은 틱 종료(`ServerTickEndEvent`) 에 일괄 처리해 피해 이벤트 내부 재진입 사망을 막는다.
- 플레이어 사망: 인벤토리·레벨 유지, 드롭 없음. 경험치 패널티 `death.xp-penalty`(LevelService.deathPenalty) 적용,
  사망 화면/반경 48블록 메시지(최근 15초 내 가해자가 있으면 가해자명, 없으면 원인별 문구).
- 부활: `RespawnPointProvider` 위치, 생명력/마나 가득, 3초 보호, `disrupted_echo`(공명 교란: 피해 20% 감소 30초, 정화 불가, 접속 종료 후에도 유지).
- 치명타를 받은 직후(사망 처리 전) 캐릭터가 언로드되면 사망 패널티를 즉시 적용한다(전투 중 접속 종료 악용 방지).
- 몬스터 사망: 기여도 스냅샷 → `onDeath` → `CombatKillEvent`. 관리되지 않는 바닐라 몬스터의 바닐라 드롭은 `death.vanilla-mob-drops` 로 제어.

## 5. 상태이상

콘텐츠 경로: `content/status_effects/*.yml`. 이름/설명: `combat.effect.<id>.name / .desc` (`<value>`, `<stacks>`, `<max>`, `<seconds>`).

```yaml
burn:
  mechanic: burn          # 필수
  element: fire           # 기본 physical (DoT 원소)
  harmful: true           # 기본: mechanic 별 기본값
  icon: icon.status.burn  # 기본 icon.status.<id>
  max-stacks: 3           # 1..100
  duration: 4             # 초, 0..3600
  max-duration: 8         # 초, ≥ duration (기본 duration × 3)
  tick-interval: 10       # 틱, 1..200
  refresh: refresh        # refresh | extend | keep
  magnitude: 0.20         # 0..100, mechanic 별 의미 (아래)
  particle: flame         # 추가 데이터가 없는 파티클만
  ring: "#ff9a2e"         # 선택. 펄스마다 발목을 두 번 감는 먼지 끈(색). 결박처럼 몸에 걸린 묶임을 보일 때
  cleansable: true
  persist: false          # 캐릭터 저장 시 유지
  convert: { at: 3, into: freeze, duration: 1.5 }   # 선택
```

| mechanic | magnitude 의미 (스택당) |
|---|---|
| `burn` | 초당 무기 피해 계수 (DoT) |
| `bleed` | 초당 무기 피해 계수, 이동 중에만 |
| `chill` | 이동 속도 감소 |
| `freeze`, `stun` | 사용 안 함. 이동·점프·공격 불가, 몬스터 AI 정지. 제어 효과 |
| `shock` | 받는 피해 증가 |
| `weaken` / `empower` | 주는 피해 감소 / 증가 |
| `haste` | 이동·공격 속도 증가 |
| `fortify` | 방어도·저항 증가 |
| `regen` | 초당 최대 생명력 회복 비율 (potency 미지정 시) |
| `shield` | 흡수량 = 최대 생명력 × magnitude (potency 미지정 시) |
| `silence` | 사용 안 함. `canCast` false |

규칙:

- 스택은 `max-stacks` 로 제한. `refresh`: 남은 시간을 새 지속시간으로(길어질 때만), `extend`: 더해서 `max-duration` 까지, `keep`: 유지.
- 더 강한 potency 가 유지되고, 같거나 강한 재부여의 시전자가 피해 귀속을 가져간다.
- 제어 효과(stun/freeze)는 15초 창 내 점감(1 → 0.5 → 0.25 → 면역), 등급별 제어 저항(일반 0, 정예 0.25, 챔피언 0.5, 보스 1). 4틱 미만이면 `IMMUNE`.
- DoT 는 부여 시점 시전자 스냅샷으로 계산하므로 시전자가 사라져도 유지된다.
- 속성 수정은 transient modifier(`resona:combat_status_*`) 로만 적용되어 저장 파일에 남지 않는다. 몬스터 AI 정지는 PDC 표식으로 크래시/언로드 후에도 복구된다.

기본 정의 14종: `burn, chill(3중첩 → freeze 1.5초), freeze, shock, bleed, stun, weaken, silence, haste, shield, regen, empower, fortify, disrupted_echo`.

## 6. 표시

- 피해 숫자: 비영속 `TextDisplay`, 공격자와 피해자(플레이어)에게만 보이며 48블록 이내. 1틱 팝 → 4틱 상승 → 페이드, 수명 16틱.
  피해자 자신이 받는 숫자는 1인칭 카메라 안에 묻히지 않도록 시야 2.2블록 앞, 조준점 왼쪽 아래(손에 든 아이템 반대편)에 75% 크기로 따로 띄운다.
- 상태이상 파티클은 해당 플레이어 본인에게는 보내지 않는다(1인칭 시야 가림 방지). 본인은 HUD 아이콘으로 확인한다.
  시청자당 24개, 대상당 6개(치명타 예외), DoT 는 10틱 간격으로 제한. 회피 "회피", 흡수 "흡수", 회복 "+N".
  숫자 글꼴 우선순위: `font.damage.*` → `font.digits.*` (−1px 자간) → 굵은 텍스트.
- 저체력 연출: 생명력 25% 이하에서 플레이어 전용 가상 월드보더로 화면 가장자리 붉은 틴트(0.35 → 0.8), 심장 박동음(10% 이하에서 빨라짐).
- 둘 다 계정 설정으로 끌 수 있다.

## 7. 명령어

권한 `resona.admin`. 별칭 `/rcombat`.

| 명령 | 설명 |
|---|---|
| `/rpgcombat dummy spawn [level]` | 발밑에 훈련용 허수아비 생성 (레벨 1..200). 실시간 DPS 표시, 3초 공백 후 채팅 요약. |
| `/rpgcombat dummy remove` | 5블록 내 가장 가까운 허수아비 제거. |
| `/rpgcombat effect apply <player> <effect> <seconds> [stacks]` | 상태이상 부여 (시전자 없음). |
| `/rpgcombat effect clear <player>` | 모든 상태이상 제거. |
| `/rpgcombat heal <player>` | 생명력/마나 가득. |

## 8. 설정 (`modules/combat.yml`)

`combat-tag-seconds`, `contribution-idle-seconds`, `melee.*`, `mob.*`, `weakness-bonus`, `life-steal.*`, `potions.*`,
`death.*`, `status.control-dr-window-seconds`, `indicators.*`, `low-health.*`, `dummy.*`, `environment.*`, `shield.block-reduction`.
각 키 설명은 파일 주석 참고. `/resona reload` 시 다시 읽는다.

## 9. 저장 데이터

| 키 | 범위 | 내용 |
|---|---|---|
| `combat.settings` | 계정 | 피해 숫자/저체력 연출 on/off |
| `combat.effects` | 캐릭터 | `persist: true` 상태이상(남은 틱, 스택). 로드 1틱 후 복원 |
| `combat.state` | 세션 첨부 (비저장) | 전투 태그, 최근 가해자, 근접 충전량, 부활 보호, 대기 중 사망 |
| PDC `resona:combat_dummy`, `resona:combat_indicator`, `resona:combat_stun_unaware` | 엔티티 | 허수아비 레벨, 표시 엔티티 정리, AI 정지 복구 |

## 10. 다른 모듈 연동 메모

- **mob**: `CombatantResolver` 등록(등급, 약점, 레벨), `onDeath` 에서 드롭/경험치, `CombatKillEvent` → KILL 활동. AI 를 직접 끄는 경우 기절 해제가 `setAware(true)` 를 호출하므로 PDC 표식을 확인할 것.
- **zone**: `zoneLevelHook`, `addPvpRule`, `respawnPointProvider`.
- **class/skill**: `mainStatResolver`, 스킬 피해는 `DamageType.SKILL` + `skill(id)`, 시전 전 `canCast`.
- **hud**: `getActive(player)` 의 `EffectView` (아이콘, 스택, 남은 시간) 와 `describe`.
- **ui**: `settings`/`saveSettings`.

## 11. Art requirements

아래 글리프는 이름으로만 참조하며, 없으면 대체 표시로 동작한다. 등록 위치는 `glyphs.json`.

| 글리프 | 규격 | 용도 / 대체 |
|---|---|---|
| `font.damage.0` … `font.damage.9`, `comma`, `dot`, `k`, `m`, `b`, `plus`, `minus` | **완료.** 5×7 굵은 본체 + `ink.1` 외곽선 = 7×9(쉼표 7×10), 밝은 2톤 채움(틴트), 렌더러 −1px 자간. 소스 `resourcepack/sprites/font/damage/*.yml`, 선언 `resourcepack/glyphs/damage.yml` | 월드 피해 숫자. 없으면 `font.digits.*` 사용 |
| `font.digits.b` | 기존 `font.digits.*` 와 동일 규격 | 10억 단위 축약. 없으면 해당 숫자만 텍스트 대체 |
| `icon.ui.crit` | 약 9×9, 방사형 별/파열, 밝은 금색 | 치명타 숫자 앞 표식. 없으면 생략 |
| `icon.element.fire`, `frost`, `lightning`, `void`, `holy`, `physical` | 8~9px, 원소 팔레트 색 | 마법 원소 피해 숫자 앞 표식. 없으면 생략 |
| `icon.status.<id>` (14종: burn, chill, freeze, shock, bleed, stun, weaken, silence, haste, shield, regen, empower, fortify, disrupted_echo) | 9×9, 해로운 효과는 붉은/보라 테두리, 이로운 효과는 청록/금색 테두리 | HUD 상태이상 아이콘(HUD 모듈이 표시). 정의의 `icon` 으로 재지정 가능 |

모델: 훈련용 허수아비는 바닐라 Mannequin 을 사용하므로 추가 모델이 필요 없다. 전용 스킨/모델이 생기면
`TrainingDummies` 의 생성부에서 장비/프로필만 교체하면 된다.
