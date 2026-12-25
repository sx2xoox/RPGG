# 몬스터 모듈 (`mob`)

패키지 `gg.resona.mob`. 커스텀 몬스터 정의·생성·이름표, 능력(텔레그래프·쿨타임·조건), 정예 접사, 보스(단계·보스 바·
투기장 이탈 초기화·격노·개인 전리품), 월드 보스(정기 출현·공지·순위·참가자 수 체력 보정), 생성 그룹 기반 자연 생성과
바닐라 생성 차단, 처치 보상(경험치·골드·전리품·활동 이벤트), 관리자 명령어를 담당한다. 다른 모듈은 `MobService` 만 사용한다.

```java
MobService mobs = plugin.services().require(MobService.class);
```

의존: `combat`(`CombatantResolver`, `DamageEngine`, `CombatKillEvent`, 상태이상), `item`(전리품 테이블, 장비 아이템).
콘텐츠 디렉터리: `content/mobs`, `content/mob_affixes`, `content/spawn_groups`.
설정: `modules/mob.yml`. 문자열: `lang/ko_kr/mob.yml`.

---

## 1. 핵심 개념

| 개념 | 설명 |
|---|---|
| 정의 `MobDef` | `content/mobs/*.yml` 의 한 항목. 바닐라 몸체(entity), 등급, 레벨 범위, 스탯 배율, 기본 공격, 장비, 능력, 보스 설정, 전리품. |
| 활성 몬스터 `ActiveMob` | 살아 있는 개체 1마리. `Combatant` 로 전투 모듈에 등록되며 생명력·스탯은 모두 RPG 풀(바닐라 체력은 20 고정)이다. |
| 등급 `MobRank` | `NORMAL, ELITE, CHAMPION, BOSS, WORLD_BOSS`. `Balance.mobHealth`·`mobDamage`·`mobXp` 의 등급 배율을 그대로 쓴다. |
| 접사 `MobAffixDef` | 정예·용사가 굴리는 특수 능력 10종(`content/mob_affixes`). 이름표 위에 접두어로 표시. |
| 생성 그룹 `SpawnGroupDef` | 어느 지역에 어떤 몬스터가 몇 마리, 얼마나 자주 나오는지(`content/spawn_groups`). |
| 두뇌 `MobBrain` | 깨어 있는 몬스터만 5틱마다 판단(어그로·추격·이탈·귀환). 1초마다 플레이어 둘레 64블록의 몬스터를 깨우고 `lastNearTick` 을 새로 적는다. 플레이어 근처가 아니면 아무 비용도 들지 않는다. |
| 움직임 `Locomotion` | 운반체의 바닐라 목표(goal)는 전부 지운다. 걷기·돌진·도약·비행·기본 공격을 `move:` 방식(`Gait`)대로 직접 움직인다(3.1). |

### 엔티티 표식 (PDC)

| 키 | 타입 | 내용 |
|---|---|---|
| `resona:mob_id` (`Keys.MOB_ID`) | STRING | 정의 id |
| `resona:mob_level` (`Keys.MOB_LEVEL`) | INT | 레벨 |
| `resona:mob_rank` | STRING | 생성 시 등급 |
| `resona:transient` (`Keys.TRANSIENT`) | BYTE | 이름표·투사체 등 부속 엔티티 |

모든 몬스터와 부속 엔티티는 `persistent=false` 다. 청크 저장·재시작 시 남지 않으며, 그래도 남은 개체(비정상 종료)는
`EntitiesLoadEvent` 에서 PDC 로 찾아 지운다(고아 정리). 바닐라의 원거리 소멸은 끄고(`removeWhenFarAway=false`)
소멸은 이 모듈의 정리 주기만 담당한다.

---

## 2. 공개 API (`MobService`)

| 메서드 | 설명 |
|---|---|
| `def(id)` / `defs()` | 몬스터 정의 조회 |
| `affix(id)` / `affixes()` | 접사 정의 조회 |
| `group(id)` / `groups()` | 생성 그룹 조회 |
| `spawn(id, location, level, SpawnOptions)` → `Optional<MobView>` | 커스텀 몬스터 생성. id 불명·청크 미로드·취소 시 빈 값 |
| `startWorldBoss(mobId)` | 설정된 월드 보스 출현(공지 포함, 자리를 고르느라 1~2초 뒤). 이미 살아 있으면 false |
| `worldBosses()` | 살아 있거나 자리가 공지된 월드 보스: 이름, 레벨, 위치, 출현·퇴각 시각 |
| `despawn(entity)` | 보상 없이 제거. 커스텀 몬스터가 아니면 false |
| `killAll(center, radius)` | 반경 내 제거(반경 ≤ 0 = 전부), 제거 수 반환 |
| `despawnTagged(tag)` | `SpawnOptions.tag` 가 같은 개체 전부 제거(균열·던전 정리) |
| `isCustom(entity)` / `mob(entity)` → `Optional<MobView>` | 커스텀 몬스터 판별과 스냅샷 |
| `near(location, radius)` → `List<MobView>` | 반경 내 몬스터(청크 색인 사용, 전역 스캔 없음) |
| `taunt(entity, caster)` | 클래스 도발: 커스텀 몬스터는 두뇌 대상을 시전자로 바꿔(`MobBrain.engage`) 다음 판단까지 유지하고, 바닐라 목표로 공격하는 몬스터·일반 몬스터는 바닐라 대상을 시전자로 바꾼다. 이탈 중·죽은 몬스터·유효하지 않은 시전자면 false |
| `aliveCount()` / `aliveByGroup()` | 통계 |
| `zoneAt(location)` | 현재 지역 id(지역 모듈 훅 → 없으면 동심원 배치) |
| `zoneLookup(ZoneLookup)` | 지역 모듈이 실제 지역 경계를 등록 |
| `bossBarHook(BossBarHook)` | HUD 모듈이 보스 체력 표시를 교체(기본: Adventure 보스 바) |
| `rewardPolicy(RewardPolicy)` | 파티 모듈이 보상 분배를 교체(기본: 기여자 각자 전액) |

`MobView(entity, mobId, name, level, rank, affixes, health, maxHealth, group, zone, tag, minion, phase, engaged)` 는 불변 스냅샷이다.

`SpawnOptions.builder()` 필드(모두 선택):

| 필드 | 설명 |
|---|---|
| `rank` | 등급 재지정. 일반 → 정예/용사 승격 시 접사를 굴린다 |
| `affixes` | 고정 접사 id 목록 |
| `hpScale`, `damageScale` | 생명력·피해 배율(균열 단계, 이벤트) |
| `noLoot` / `noRewards` | 전리품·골드 없음 / 경험치까지 없음(활동 이벤트는 발생) |
| `group`, `zone` | 소속 그룹(자리 계산)과 활동 이벤트용 지역 |
| `home`, `leash` | 귀환 기준점과 이탈 거리 재지정 |
| `noLeash` | 귀환 없음(수레 호위처럼 기준점이 이동하는 이벤트 몹; 소유 시스템이 정리) |
| `summoner`, `minion` | 소환자(함께 사라짐), 하수인(경험치 25%, 전리품 없음) |
| `scaleMult` | 추가 크기 배율 |
| `tag` | 소유자 태그(`MobView.tag()`, `despawnTagged`) |

### 2.1 훅

```java
// 지역 모듈: 실제 지역 경계
mobs.zoneLookup(new ZoneLookup() {
    public String zoneAt(Location l) { ... }          // 지역 id 또는 null
    public ZoneArea area(String zoneId) { ... }       // world(), contains(x, z), sample(rng) → {x, z}
});

// HUD 모듈: 글리프 보스 바. update 는 상태가 바뀔 때만 호출된다(서명 비교).
mobs.bossBarHook(new BossBarHook() {
    public void update(BossState s, Collection<Player> viewers) { ... }  // phase, phases, phaseMarks, enraged, invulnerable, shield, enrageAtMillis
    public void remove(UUID boss) { ... }
    public void clear() { ... }
});

// 파티 모듈: 근처 파티원 포함 + 경험치 분배
mobs.rewardPolicy((killer, credited) -> List.of(new RewardPolicy.Share(player, 0.5, true), ...));
```

훅을 교체하면 이전 훅의 보스 바는 즉시 정리되고 새 훅이 다음 갱신부터 그린다.

---

## 3. 콘텐츠 YAML

### 3.1 몬스터 (`content/mobs/*.yml`)

```yaml
bandit_captain:
  name: 도적 두목              # 필수
  entity: vindicator           # 필수. 살아 있는 Mob 타입. ender_dragon·wither 처럼 보스 로직이 박힌 타입은 거부
  rank: elite                  # normal(기본) elite champion boss world_boss
  level: [10, 12]              # 필수. 정수 또는 [min, max]. 그룹이 level 을 주면 그쪽 우선
  hp: 1.2                      # Balance.mobHealth 배율
  damage: 1.1                  # Balance.mobDamage 배율
  defense: 1.0                 # 방어도 배율
  speed: 1.05                  # 바닐라 이동 속도 배율
  scale: 1.1                   # 크기(Attribute SCALE)
  aggro: 14                    # 선공 거리(0 = 비선공). 기본 12, 보스 20
  leash: 32                    # 귀환 거리. 기본 32, 보스 48
  knockback_resist: 0.3        # 기본: 일반 0, 정예 0.3, 용사 0.5, 보스 1.0
  attack: melee                # 또는 {style: melee|ranged|caster, element, range, interval, model}
  resist: {fire: 0.5}          # 원소별 받는 피해 배율(1 = 기본, 0.75 = 25% 덜 받음). 약점과 겹치지 않게
  weakness: frost              # 약점 원소(전투 모듈 규칙)
  equipment:
    main_hand: {material: iron_axe, model: mob/bandit_cleaver}   # 또는 {item: <item id>} / {material, dye: "#rrggbb"}
    chest: {material: leather_chestplate, asset: mob_rusted_logger}  # asset: 장비 에셋 resona:mob_<id> 층(chest·legs·feet·body만)
    head: {material: leather_helmet, model: mob_body/rusted_logger_head}  # 머리 model = 3D 머리(머리 슬롯 아이템 모델)
    body: {material: wolf_armor, asset: mob_cog_hound}   # body 슬롯(늑대 wolf_body 층 등). asset 필수
  body: {...}                  # 원본 몸체(디스플레이 리그). docs/modules/mob_bodies.md §4.1
  abilities: [...]             # 3.2
  affixes: [berserk]           # 정예 이상 고정 접사(없으면 굴림)
  affix_count: -1              # -1 = 등급 기본(정예 1~2, 용사 3), 0~4 고정
  loot: zone_fields_elite      # 문자열(현재 등급) 또는 {normal: ..., elite: ...}
  xp: auto                     # 또는 고정 값
  gold: [20, 40]               # 직접 현상금(선택). 전리품 테이블의 골드와 별개
  codex: humanoid              # 도감 분류(lang mob.codex.*)
  color: warning               # 이름 색(팔레트 이름). 기본은 등급 색
  icon: icon.mob.rank_elite    # 이름표 배지 글리프(기본은 등급 배지)
  lore: ["..."]                # 도감 설명
  mount: song_boar             # 탈것(다른 정의 id)
  passengers: []               # 탑승자(최대 2)
  sounds: {ambient: {key: entity.pillager.ambient, volume: 0.8, pitch: 0.9}, hurt: ..., death: ...}
  spawn_particles: {particle: cloud, count: 12, spread: 0.6}
  aura: {particle: ash, count: 1, spread: 0.5}
  nameplate: true
  baby: false
  size: 0                      # 슬라임·마그마 큐브 크기
  silent: false                # 바닐라 소리 끔(커스텀 sounds 가 있으면 자동)
  clearance: 3                 # 생성 시 필요한 세로 공간(기본 ceil(2×scale))
  tags: [bandit]
  boss: {...}                  # 3.3, rank boss/world_boss 필수
```

**움직임 (`move:`, `Gait` · `Locomotion` · `BodyPose`).** 운반체 엔티티는 충돌 상자와 길찾기만 빌려주고 스스로는 아무것도 하지 않는다.

| `move` | 쓰는 몬스터 | 움직임 |
|---|---|---|
| `stride` (기본) | 사람 | 다가와 타격 사이에 발을 옮긴다 |
| `lumber` | 골렘·거인 | 무거운 걸음, 걸음마다 속도가 오르내린다 |
| `glide` | 다리 없는 거인 | 바닥 위를 떠서 천천히 미끄러진다. 걸음 흔들림이 없고, 멈춰 있어도 천과 사슬이 흔들린다 |
| `scurry` | 쥐·딱정벌레 | 짧게 내달리고 멈추기, 곧장 오지 않는다 |
| `skitter` | 거미·전갈 | 옆으로 돌며 다가온다 |
| `prowl` | 늑대·자칼 | 닿지 않는 거리에서 맴돌다 덮친다 |
| `barge` | 멧돼지·염소 | 천천히 출발해 직선으로 빨라진다 |
| `surge` | 점액·벌레·촉수 | 몸을 접었다 펴며 미끄러진다. 튀지 않는다 |
| `leap` | 두꺼비 | 앉아 있다가 낮고 길게 뛴다 |
| `hover` | 도깨비불·원혼·회오리 | 떠서 상대 둘레를 돈다 |
| `soar` | 새·석상 | 크게 선회하다 예고 동작 뒤 내리꽂고 다시 오른다 |

**기본 공격.** 모두 두뇌가 한다. 짧은 준비 동작(`GaitMath.windup`) 뒤에 맞고, 그 사이 물러나면 빗나간다.
`ranged` 는 화살, `caster` 는 마법 구체(`model` 이 팩에 있으면 ItemDisplay, 없으면 원소색 입자)를 쏘며 적정 거리를 유지한다.
발광(변종·유성우 등)은 운반체가 아니라 몸체 부품에 건다(`MobService.glow(entity, color)`), 그래서 테두리가 모델 모양을 따른다.

### 3.2 능력 (`abilities:` 목록, 보스 단계에도 동일)

공통 키:

| 키 | 기본 | 설명 |
|---|---|---|
| `id` | `a<n>` | lower_snake_case, 몬스터 안에서 고유 |
| `type` | 필수 | 아래 12종 |
| `cooldown` | 유형별 | 초 |
| `initial_cooldown` | min(3, cooldown/2) | 전투 시작 후 첫 사용까지 |
| `cast` | 유형별 | 시전(텔레그래프) 시간, 초. 범위 회피형(leap_slam, aoe_pulse, beam, ground_zone)은 **최소 1.0초** 강제 |
| `weight`, `priority` | 1, 0 | 같은 우선순위끼리 가중 무작위, 높은 우선순위 먼저 |
| `hp_below`, `hp_above` | 1.0, 0 | 생명력 비율 조건(enrage 기본 0.3, shield_phase 0.5) |
| `range` | 유형별 | `[min, max]` 대상 거리 |
| `chance` | 1 | 조건 충족 시 사용 확률 |
| `min_players` | 0 (aoe_pulse 1) | 반경 내 최소 플레이어 수 |
| `once` | enrage·shield_phase true | 전투당 1회 |
| `coefficient` | 유형별 | 피해 계수(몬스터 무기 피해 × 계수) |
| `element` | physical | 피해 원소 |
| `effect` | 없음 | `{id, seconds, stacks, chance}` 상태이상 부여 |
| `knockback` | 유형별 | 넉백 세기 |

유형별 키와 기본값:

| 유형 | 쿨/시전 | 계수 | 추가 키 | 동작 |
|---|---|---|---|---|
| `charge` | 10 / 0.9 | 1.6 | `length` 14, `width` 1.0, `speed` 1.1 | 바닥 직선 표시 후 돌진, 경로상 플레이어 1회 타격. 벽이나 5블록 넘는 낭떠러지 앞에서 멈추고, 바닥 표시도 거기까지만 그린다 |
| `leap_slam` | 12 / 1.2 | 1.8 | `radius` 3.5, `share` false | 착지 지점 원 표시 → 포물선 도약(정확히 시전 끝에 착지) → 원형 피해(`share` 면 맞은 사람 수로 나눔) |
| `projectile_volley` | 8 / 0.8 | 0.8 | `count` 3, `spread` 20°, `speed` 1.2, `projectile` arrow/snowball/orb, `model` | 부채꼴 일제 사격 |
| `aoe_pulse` | 12 / 1.2 | 1.4 | `radius` 5, `inner` 0, `share` false | 자신 중심 원 표시가 차오른 뒤 폭발. `inner` > 0 이면 고리(안쪽 `inner` 반경은 흰 점선으로 표시되는 안전 지대), `share` 면 맞은 사람 수로 피해를 나눈다(뭉쳐서 받기) |
| `summon` | 20 / 1.5 | — | `summon` id(없으면 축소 복제), `count` 2, `max_summons` count×2, `radius` 3 | 하수인 소환(소환자와 함께 소멸) |
| `heal_allies` | 18 / 1.5 | — | `heal` 0.15, `radius` 10 | 반경 내 아군 최대 생명력 비율 회복 |
| `enrage` | 1 / 1.0 | — | `damage_bonus` 0.5, `speed_bonus` 0.25, `duration` 0 = 영구 | 격노(이름표 표시) |
| `teleport_behind` | 12 / 0.6 | 1.2 | `range` [6, 24] | 연기 후 대상 등 뒤로 순간이동 + 기습 |
| `beam` | 14 / 1.4 | 2.0 | `length` 18, `width` 0.8, `duration`(0 = 단발), `interval` 0.25, `mobile`, `count` 1(최대 12), `sweep` 0 | 조준선 표시 후 광선(지속형은 시전자 고정). `count` > 1 이면 조준 방향부터 같은 간격의 수평 광선 여러 줄(바퀴살), `sweep`(도/초, −180..180, `duration` 필요)이면 지속 시간 동안 돈다. 텔레그래프에 도는 방향 화살표. 한 번의 박동에 한 사람은 한 줄에만 맞는다. 지속형은 처음 닿을 때만 전체 피해, 그대로 서 있으면 박동마다 12%(0.75초 넘게 벗어났다 닿으면 다시 전체) |
| `ground_zone` | 14 / 1.0 | 0.35 | `radius` 3, `duration` 8, `interval` 0.5, `count` 1(최대 12) | 대상 발밑 장판(지속 피해). `count` > 1 이면 사거리 안 플레이어 여럿(주 대상 먼저) 발밑에 하나씩 — 흩어지라는 기믹 |
| `shield_phase` | 60 / 1.5 | — | `count` 3, `summon`, `duration` 25 | 무적 + 수호자 소환, 수호자 전멸 또는 시간 초과 시 해제 |
| `signature` | 12 / 0.4 | 1.2 | `script`(필수), 그 밖의 키는 공격마다 | 그 보스에게만 있는 공격. `mob/rule/<보스>Rule.java` 의 `cast(script, …)` 를 부른다(§3.2.1) |

시전 중에는 이동 속도 −100% 고정(`mob_cast_root` 수정자)이고 기절·침묵 시 시전이 끊긴다. 전역 쿨다운 1.5초.
결박(`root` 상태) 중에는 스스로 움직이는 능력(`charge`·`leap_slam`·`teleport_behind`)을 고르지 않고, 준비·진행 중이던 것도 끊긴다. 공격·다른 능력은 그대로 쓴다.
#### 3.2.1 보스마다 하나뿐인 규칙 (`gg.resona.mob.rule`)

`RuleBook` 이 몬스터 id → `Rule` 을 정한다. 보스가 살아 있는 동안 `Rule` 하나가 전투 상태를 든다: `begin`(첫 교전·재교전), `tick`(싸우는 동안 매 틱),
`phase`, `cast(script)`(돌려준 틱 수만큼 보스가 선다), `end`. 공격은 두 도구로만 만든다.

- `Blows` — 예고와 타격을 시간표로 건다. `disc`(원·고리), `lane`(줄), `later`. 모든 타격은 `warn` 틱 전에 바닥 그림(`Omens`)이 먼저 나온다.
- `Rule.drives()` — 참인 동안 규칙이 보스를 직접 움직인다(추격, 기본 공격, 능력 고르기를 쉰다). 규칙이 데려오는 몬스터는 `RuleBook` 의 `bodies` 에 적고 `tags: [summoned]` 를 단다.
- `struck(사람, 피해)` = 보스 몸을 맞힘, `hurt(몸, …)` = 규칙이 내보낸 몸을 맞힘, `skill(사람)` = 곁에서 기술을 씀, `taken(사람)` = 선 자리에 따라 받는 피해 비율(0 금지), `spared(사람)` = 땅의 공격이 닿지 않는 사람.
- `Props` — 무대에 놓는 물건(궤짝, 거울, 요람 …). 모델은 `tools/pack/art/mob_props.py`, 충돌 없음, 클라이언트가 보간해 움직인다.

단계가 바뀌면 남은 타격이, 전투가 끝나면(사망·귀환·제거) 타격과 물건이 모두 사라진다. 규칙을 풀면 공격이 약해지거나 끊길 뿐, 보스가 무적이 되거나
"무방비 시간"에만 맞는 일은 없다. 새 스크립트는 `RuleBook` 에 이름을 적어야 한다(`MobContentTest.signatureAttacksExist`).

| 보스 | 규칙 | 스크립트 |
|---|---|---|
| 브란 | 던진 궤짝이 남아 칼을 막는다. 바퀴는 벽에 맞고 돌아온다. 갈고리에 걸리면 도끼가 온다 | `crate` `knives` `wheel` `hook` `flurry` |
| 클로카라 | 태엽이 풀릴수록 공격 간격이 줄고(24초 주기) 다시 느려진다. 톱니 알은 곁에 서면 밟아 끈다(끄면 태엽이 다시 느려짐) | `stabs` `threads` `eggs` |
| 이세라 | 창 빛이 거울 둘을 거쳐 꺾인다. 2단계부터 마지막 거울에 닿으면 빛을 되돌려 20초간 한 줄로 약해진다 | `lance` `petals` |
| 오르빈 | 소리 대신 땅울림을 느낀다. 돌격은 많이 움직인 사람의 마지막 발소리로, 발굽은 멈춘 사람에게. 얼음 기둥에 박으면 25초간 돌격이 절반 | `charge` `hooves` `oath` `dead` |
| 헤사 | 요람을 곁에서 달래면 잠든다. 놔두면 불씨 아기가 기어가 생명력 3%를 데운다(가는 길에도 달랠 수 있다) | `ladle` `embers` `swaddle` |
| 아무르 | 60%부터 30초씩 네 짐승으로 갈라진다. 아무르는 심장을 문 숨는 턱이 되어 달아나고(계속 때릴 수 있다), 나머지 셋은 잡을 때마다 아무르의 생명력 4%를 깎는다. 남은 짐승 하나마다 합친 뒤 25초간 피해 +8% | `inhale` `rubble` `blackout` `split` |
| 세르반 | 기술을 쓴 자리에 촛불이 켜지고, 가장 오래된 초로 걸어가 덮는다(덮은 땅은 한동안 침묵). 2단계에 여섯 손이 떠나 저마다 소리를 끈다. 끝에는 촛불 빛만 안전하다 | `snuff` `pipes` `hands` `vesper` `dark` |
| 전령 | 접은 돌팔이 앞을 막아 피해를 절반으로 줄이고, 바닥에 놓으면 투기장을 가른다. 소리 없는 종이 기운 쪽 절반에 떨어진다. 탑이 갈라진 뒤에는 도는 돌 안으로 들어가면 종에 닿는다(피해 110%) | `fold` `rampart` `toll` `stones` `scatter` |
| 황소 | 싸우는 내내 압력이 오르고, 끝까지 차면 마당 전체로 터진다. 옆구리를 치면 밸브가 돌아 증기가 빠진다. 2단계부터 그루터기에 박을 때까지 멈추지 못한다 | `run` `sled` `logs` `furnace` |
| 큰등 | 모래 밑을 헤엄치다 뭍에 오른다. 오른 동안 등에 올라타면 땅의 공격이 닿지 않는다 | `dive` `wave` `arcs` |
| 두루미 | 물에 비친 모습이 32틱 먼저 움직인다. 눈을 뜨면 비친 모습이 좌우로 뒤집힌다. 등불이 고른 손님은 동전 위에 서야 삯을 치른다 | `lance` `wing` `fare` |
| 받는 놈 | 짐을 들지 않은 손으로만 친다. 2단계에는 두 손이 따로 다니며 짐을 던지고 받는다. 받을 손을 부수면 짐이 몸에 떨어진다 | `slam` `toss` `apart` |
| 맷돌지기 | 모로 누워 나선으로 굴러 돌고, 지나간 골은 한동안 발을 늦춘다. 짚더미에 부딪쳐 밀어 골에 넣으면 맷돌이 걸린다 | `roll` `burst` |
| 사슬 감개 | 사슬이 늘어졌다가 팽팽해지며 돈다(같이 걷거나 뛰어넘는다). 손잡이가 도는 방향을 알려 주고, 왼쪽을 치면 뒤집힌다 | `chains` `hook` |
| 재단사 | 사람과의 거리를 재고 그 거리만 자른다 | `measure` `pattern` `seam` `mirrors` |
| 묘실 노병 | 번호 붙은 비석이 차례로 터진다. 곁에서 기술을 쓰면 비석이 깨지고 처음부터 다시 센다. 바닥의 관 뚜껑 위는 비석과 냉기가 닿지 않는다. 앞은 뚜껑이 막아 피해가 준다 | `roll` `lids` `dig` |
| 수문지기 | 물이 차오를수록 모든 공격이 커진다. 앞에서 가슴 바퀴를 치면 물이 빠진다 | `roots` `flood` `gate` `drink` |
| 지휘자 | 세 박자 치고 한 박자 쉰다. 두건이 한 마디 먼저 어떤 소리로 칠지 보여 준다. 쉼에 기술을 쓰면 다음 마디가 빠진다 | `bars` |
| 추 없는 종 | 단계마다 한 번 더 뛴다. 덮친 자리에 사람이 있으면 가두고, 안팎에서 세 번 치면 울려 풀어 주며 남은 도약을 잊는다 | `leap` |
| 장막 자락 | 방을 가로지르는 장막은 찢어진 틈으로만 지난다. 옆면은 피해 65%. 60%부터 둘로 찢어지고, 7블록 안에 붙으면 기워지고(초당 0.12%), 13블록 넘게 떨어지면 피해를 10% 더 받는다 | `curtain` `tear` |
| 벨카르 | 1단계: 두 손이 몸을 떠나 하나는 덮치고 하나는 길을 쓴다. 박힌 손을 세 번 치면 26초간 못 쓴다. 2단계: 종 조각 곁에서는 침묵이 풀린다(9초 쓰면 부서짐). 3단계: 들려준 종소리 순서대로 안쪽(낮은 소리)과 바깥쪽(높은 소리)을 친다. 빛나는 종을 울리면 끊긴다 | `hands` `shards` `peal` |

### 공격 범위 예고 (`mob/ability/Omens.java`, 그림 `tools/pack/art/omen_fx.py`)

색은 원소 색(물리 = 핏빛). 규칙은 모든 모양에 같다.
- **가시 테두리 = 실제로 맞는 경계.** 돌진 길은 몸 폭까지, 광선은 판정 폭까지 더해 그린다.
- **차오르는 바닥 = 남은 시간.** 앞선이 테두리에 닿는 순간 맞는다(도약은 착지 순간). 채움은 클라이언트가 스스로 보간해 패킷이 거의 없다.
- **테두리 위 낮은 빛 장막**은 눈높이와 계단 너머에서도 경계를 보여 주고, 맞기 0.3초 전에 솟는다.
- 고리 공격의 **흰 점선 원 = 안전한 곳**, 안쪽을 가리키는 화살표 무리 = 모여서 나눠 맞기(`share`), 굽은 화살표 = 광선이 도는 방향(`sweep`).
- 돌진·광선 길에는 진행 방향 화살표, 보스의 부채꼴 투사체에는 탄마다 가는 길. 지속 장판은 천천히 도는 소용돌이라 예고와 구별된다.
- 표시는 땅 13곳의 높이로 기울기를 맞춘다(최대 약 20도). 동시에 420개를 넘거나 팩에 그림이 없으면 입자(`Telegraphs`)로 대신한다.
- 최종 보스의 이름 부르기, 균열 화염 지대, 냉기 오라도 같은 그림을 쓴다.

### 3.3 보스

```yaml
boss:
  arena: 36            # 투기장 반경. 모든 참가자가 이 밖이면 reset 초 뒤 초기화
  reset: 10
  enrage: 300          # 전투 시작 후 이 초가 지나면 강제 격노(0 = 없음)
  enrage_damage: 1.5   # 강제 격노 피해 보너스
  loot_share: 0.05     # 개인 전리품을 받는 최소 기여도(5%)
  bar: {color: red, overlay: notched_6}   # white 는 HUD 예약이라 금지
  intro: "첫 교전 대사"
  phases:
    - at: 1.0          # 첫 단계는 1.0 필수, 이후 감소
      abilities: [...]
    - at: 0.6
      say: "단계 전환 대사"
      transition: 1.5  # 전환 무적 시간(초)
      damage_bonus: 0.2
      speed_bonus: 0.1
      abilities: [...]  # 이 단계부터 추가되는 능력
      frames:           # (선택) 몸체 부품 순서대로 이 단계부터 바꿀 프레임. ~ 는 그 부품을 그대로 둔다
        - {model: mob_body/x_p2, walk: [mob_body/x_p2_a, mob_body/x_p2_b], attack: mob_body/x_p2_atk, cast: mob_body/x_cast}
      bob: 0.12         # (선택) 0–1: 이 단계부터 몸이 떠서 위아래로 흔들리는 폭(블록). 뒤 단계가 다시 쓰지 않으면 이어진다
```

`frames` 는 단계마다 누적으로 합쳐진다(뒤 단계의 빈 값은 앞 단계 값을 이어 씀). `cast` 는 능력 시전 예고 동안 보이고,
없으면 공격 프레임을 쓴다. 쓰인 모델은 리소스팩 `resourcepack/items/*.yml` 에 있어야 한다(`BossPhaseFramesTest`).

단계는 누적이다: 단계 n 에서는 1~n 단계의 능력이 모두 활성이고(능력 id 는 단계 전체에서 고유), 이미 쓰던 능력은
단계 전환 때 재사용 대기를 유지하며 새로 추가된 능력만 `initial_cooldown` 뒤에 쓴다.

보스는 투기장(+4)을 5초 이상 벗어나 있거나, 투기장 안에 플레이어가 `reset`초 이상 없거나, 도달 불가 상태가 지속되면 무적 상태로 귀환하며 단계·격노·기여도를 초기화한다. 귀환 중인 보스는 때려서 끌어올 수 없다.
대사는 `docs/WRITING.md` 규칙(사람 말투, 짧게)을 따른다. `*` 로 시작하는 `intro`/`say` 는 화자 없는 묘사로 표시된다
(말을 못 하는 짐승·기계형 보스용, 예: `"*몸통의 톱니가 거꾸로 돌기 시작한다."`).

### 3.4 접사 (`content/mob_affixes/*.yml`)

```yaml
berserk:
  name: 광폭한          # 이름표 접두어
  mechanic: berserk
  color: error          # 팔레트 이름
  weight: 12
  ranks: [elite, champion]   # 기본
  params: {damage: 0.30, speed: 0.20}
  aura: {particle: angry_villager, count: 1, spread: 0.4}
  excludes: [shielding]
```

| mechanic | 번들 이름 | params(기본) | 효과 |
|---|---|---|---|
| `berserk` | 광폭한 | damage 0.30, speed 0.20 | 주는 피해·이동 속도 증가 |
| `vampiric` | 흡혈하는 | leech 0.25 | 준 피해의 일부 회복 |
| `splitting` | 분열하는 | count 2, hp 0.30, scale 0.65 | 사망 시 작은 분열체 생성 |
| `frost_aura` | 냉기 두른 | radius 5, interval 1, coefficient 0.12 | 주기적 냉기 피해 + 냉기 상태이상 |
| `reflect` | 반사하는 | percent 0.20 | 직접 피해 일부 반사(가시 피해, 4틱 제한) |
| `summoner` | 소환사 | cooldown 12, count 2, max 4 | 전투 중 메아리 하수인 소환 |
| `teleporting` | 순간이동하는 | cooldown 7, range 16 | 4블록 밖 대상 옆으로 점멸 |
| `iron_skin` | 강철 피부 | reduction 0.35 | 받는 피해 감소 |
| `fire_trail` | 화염 흔적 | radius 1.3, duration 4, coefficient 0.10 | 지나간 자리에 불 장판 |
| `shielding` | 보호막 | percent 0.25, cooldown 14 | 보호막(최대 생명력 비율) 주기적 생성 |

알 수 없는 params 키, 범위 밖 값은 콘텐츠 오류다.

### 3.5 생성 그룹 (`content/spawn_groups/*.yml`)

```yaml
fields_wilds:
  zone: fields             # zone / region {min: [x, z], max: [x, z]} / anchors 중 하나 이상
  world: world             # 생략 시 메인 월드
  anchors: [[-29.5, 86, -607.5]]  # 고정 지점([x, z] 또는 [x, y, z]), radius 안에서 생성
  radius: 3
  mobs: {echo_rat: 6, field_bandit: 5}   # id: 가중치
  level: [3, 9]            # 생략 시 각 정의의 레벨 범위
  max_alive: 48            # 그룹 전체 상한
  per_player: 6            # 한 플레이어 48블록 안의 그룹 상한
  respawn: 25              # 죽거나 사라진 자리가 다시 열리는 시간(초)
  elite_chance: 0.02       # 일반 몬스터 정예 승격 확률
  champion_chance: 0.003
  time: any                # any / day / night
  biomes: []               # 허용 바이옴(빈 목록 = 전부)
  max_block_light: 7       # 이보다 밝은 곳(블록 광원)에는 생성 안 함, -1 = 무시
  min_y: -64
  max_y: 320
  announce: false          # true: 시야 안 생성 허용 + 출현 연출·공지(보스 투기장)
```

번들 그룹: 지역마다 `<zone>_wilds`(일반), `<zone>_elites`(정예, 상한 3~4, 4분), `<zone>_boss`(고정 투기장, 10분),
들판·사구·설원·종탑은 밤 전용 `<zone>_night` 추가 — 총 25개.

---

## 4. 생성 규칙

1. 1초 주기(`spawner.interval-ticks`)로 그룹을 순환하며 주기당 최대 24마리(`max-spawns-per-cycle`).
2. 그룹 영역 안 플레이어(그룹 활성화 48블록)를 기준으로, **플레이어 뒤쪽** 24~44블록 고리에서 위치를 뽑는다.
   모든 플레이어에 대해 24블록 밖이고, 시야 원뿔(반각 70°) 안이면 36블록 밖이어야 한다(고정 지점·`announce` 그룹 예외).
3. 청크 로드, 청크당 8마리, 전역 1500마리, 그룹 `max_alive`·`per_player`·재생성 대기 자리 수를 모두 통과해야 한다.
4. 바닥: 고체 블록 위, 정의의 `clearance` 만큼 통과 가능한 공간, 액체·가루눈·거미줄 제외, 블록 광원·바이옴·Y 범위·시간대.
4a. **레벨 기울기.** `level` 을 주지 않은 지역 전체 그룹(`zone`, 고정 지점 없음)은 생성 자리의 지역 권장 레벨 L(`ZoneLookup.levelAt`
   = 지역 모듈 `ZoneDef.levelAt`, 링은 안쪽 → 바깥쪽 보간)을 따른다: 최소 레벨이 L+1 이하이고 최대 레벨이 L−4 이상인 몬스터만 가중치대로
   뽑고, 레벨은 L−1…L+1 을 그 몬스터 범위로 자른 값이다(`logic/SpawnLevels`). 맞는 몬스터가 없으면 그 자리에는 생성하지 않는다(정예 그룹이
   입구 쪽에 안 나오는 것). 들판 낙하 지점 (0, 125) 은 L = 3 이라 들쥐·도적 Lv.2–4 와 석궁수 Lv.4 만 나온다(매는 최소 Lv.5 라 L = 4 부터).
   예전에는 들판 어디서나 Lv.3–12 가
   섞여, 허브 바로 앞에서 갓 나온 Lv.5 가 Lv.9–12 도적 무리에 죽었다. 지역 모듈이 없으면(L = 0) 예전처럼 정의 범위에서 굴린다.
5. 플레이어 64블록 밖에서 60초(보스 300초) 지나면 소멸(전투 중·관리자 생성·태그 지정·월드 보스 제외), 자리는
   `respawn` 뒤 다시 열린다. 시간이 지났어도 64블록 안에 사람이 있거나, 화면에 불러온 채 그쪽을 보는 사람이 있으면 지우지 않는다
   (`SpawnRules.seesRemoval`). 2026-12-24 이전에는 깨우기 검사가 정수 넘침으로 한 번도 돌지 않아 사람이 옆에 있어도 생성 60초 뒤 사라졌다.
6. RPG 월드에서는 26.4 GameRules(`spawn_monsters`, `spawn_patrols`, `spawn_phantoms`, `spawn_wardens`,
   `spawn_wandering_traders`, `spawner_blocks_work`, 설정 시 `spawn_mobs`)를 끄고, 그래도 생긴 바닐라 적대 몹
   (자연·구조물·습격 등)은 `CreatureSpawnEvent` 에서 취소한다. 명령어·스폰 알 생성은 허용.

### 4.1 동심원 지역 배치 (지역 모듈 전까지의 대체 배치)

지역 모듈이 `ZoneLookup` 을 등록하기 전에는 `modules/mob.yml` 의 `zones` 가 지역을 정한다. 중심 (0, 0) 기준 수평 거리:

| 지역 id | 이름 | 레벨 | 반경(블록) | 보스 투기장 |
|---|---|---|---|---|
| `fields` | 속삭이는 들판 | 1–12 | 80–400 | 브란의 채석장 (−29.5, 86, −607.5) 도적왕 브란 |
| `rustwood` | 녹슨 숲 | 12–25 | 400–800 | 톱니 여왕의 둥지 (−763.5, 91, −1439.5) 톱니 여왕 클로카라 |
| `dunes` | 유리 사구 | 25–40 | 800–1200 | 깨진 거울의 궁 (1320.5, 73, −1370.5) 거울 여왕 이세라 |
| `tundra` | 침묵의 설원 | 40–55 | 1200–1600 | 오르빈의 빙관 (120.5, 177, −2209.5) 무음 기사왕 오르빈 |
| `mire` | 잿빛 늪 | 55–70 | 1600–2000 | 헤사의 둥지 (−1299.5, 63, 60.5) 늪지기 대모 헤사 |
| `deep` | 공허 심연 | 70–85 | 2000–2400 | 종추 (130.84, −38, −1167.57) 구덩이 주인 아무르 |
| `belfry` | 무너진 종탑 | 85–100 | 2400–2800 | 세르반 대성당 (1491.5, 234, −1959.5) 대주교 세르반 |

보스 앵커는 동심원 대체 배치와 무관하게 layout 투기장 플래너의 `boss` 앵커([x, y, z])다 — 사슬·아치·신랑이 머리 위에 있는 투기장에서 표면 찾기가 보스를 그 위에 올리지 않도록 높이를 고정한다(`MobContentTest.bossAnchorsMatchTheLayoutArenas`).

반경 0–80 은 허브(루멘 항구) 자리라 생성하지 않는다. 월드 보스 `herald_of_silence`(적막의 전령, Lv.60)는 설원 무작위 지점.
엔딩 뒤 월드 보스 넷(Lv.100)은 각자 지역 무작위 지점: `sawmill_ox` 녹슨 숲(월·목), `dune_whale` 유리 사구(화·금),
`ferry_crane` 잿빛 늪(수·토), `pit_catcher` 공허 심연(일, 16:00 한 번 더). 모두 21:30, 요일은 `days`.

---

## 5. 전투 · 보상

- **스탯.** `CombatStats.mobSheet(level, rank, hp×hpScale, damage×damageScale, defense)` → 정의의 원소 저항 배율 적용.
- **어그로.** `aggro` 거리 안, 시야가 통하는 플레이어(서바이벌/모험, 캐릭터 선택 상태)를 노린다. 같은 그룹·같은 종은
  `ai.group-aggro-radius`(6) 안에서 함께 덤빈다. 맞으면 거리와 무관하게 반격.
- **이탈·귀환** (`logic/LeashRules`). 피해를 주고받는 중(10초 이내)에는 `leash`를 넘어도 귀환하지 않는다.
  하드 리시(`leash`+48)를 2초 이상 벗어난 채 끌려간 경우, 피해 교환 없이 10초 이상 추격하며 `leash` 밖에 있는 경우,
  대상 상실 후 5초 유예(그동안 피격 가능·재어그로, 맞으면 유예 재시작)가 끝난 경우에만 귀환한다. 도달 불가 리셋(근접)은
  15초간 피해 없음 + 8초간 경로 실패 지속 + 대상이 제자리 + 거리도 안 좁혀짐이 모두 겹칠 때만이다(기둥 치즈 방지).
  귀환 중인 일반 몹은 무적이 아니며, 때리거나 도발하면 그 자리(기준점 재설정)에서 다시 싸운다. 보스 귀환만 무적이다.
  귀환 후 완전 회복·기여도 초기화, 5초 안에 못 돌아가면 순간이동. `noLeash` 몹(수레 매복 등)은 귀환 자체가 없다.
- **경험치.** `Balance.mobXp(level, rank) × levelDiffXpFactor(플레이어 − 몬스터)`, 하수인 ×0.25. 정의 `xp` 고정값 가능.
- **수혜자.** 막타 + 피해 기여 10% 이상(`rewards.credit-share`) 플레이어 각자 전액. 보스는 `min(credit-share, loot_share)`
  (기본 5%) 이상이면 수혜자다. `RewardPolicy` 로 교체 가능.
- **골드.** 정의 `gold` 범위 × (1 + `GOLD_BONUS`), `WalletService` 입금. `RewardPolicy.Share.loot()` 가 false 인 몫(파티 경험치만 받는 곁의 파티원)은 받지 않는다. (일반 골드는 전리품 테이블의 골드 더미)
- **전리품.** 수혜자마다 개인 굴림(`ItemService` 전리품 테이블, 소유권 있는 바닥 드롭). 보스는 기여 `loot_share`(5%) 이상만.
- **활동 이벤트.** `RpgActivityEvent(KILL, mobId, 1, {rank, zone, tag})`, 월드 보스는 추가로 `WORLD_BOSS`(amount = 순위).
- **월드 보스.** `world-boss.bosses[].times`(Asia/Seoul) 또는 `interval-minutes` 마다 출현(`days: [MONDAY, ...]` 를 주면 그 요일의 `times` 만, 비우면 매일), 5분·1분 전 전체 공지, 출현 공지,
  자리는 첫 공지 20초 전에 정한다: 지역 안 무작위 96곳 중 마을·투기장·균열 입구에서 48블록 넘게 떨어지고 반경 24블록에 물이 없는 곳을
  평평한 순으로 추려(가장 평평한 1/4은 섞는다) 앞의 12곳을 블록 단위로 확인한다(안전한 자연 바닥, 머리 위 공간). 공지마다 가까운 신전에서 본
  방향·거리와 좌표가 붙고, 첫 공지부터 처치·퇴각까지 모든 플레이어의 나침반과 세계 지도에 `WORLD_BOSS` 표식이 선다
  (지도 설명: 이름, 레벨, 출현·퇴각까지 남은 시간). `MobService.worldBosses()` 가 같은 정보를 준다. 서버가 늦게 켜져 공지 시점을 지났으면 한 번만 알린다.
  참가자(64블록) 1명 추가마다 체력 +25%(최대 8배, 증가만), 30분 내 미처치 시 퇴각, 처치 시 상위 10명 피해 순위 공지.
  다음 출현 시각은 메모리에만 있어 재시작 시 다시 계산된다(놓친 회차를 소급 소환하지 않음).

---

## 6. 명령어 · 권한

`/rpgmob` (별칭 `/rmob`), 권한 `resona.admin`.

| 명령어 | 설명 |
|---|---|
| `/rpgmob spawn <id> [level] [rank]` | 바라보는 지점(또는 발밑)에 생성. 관리자 생성은 자동 소멸 대상이 아니다 |
| `/rpgmob killall [radius]` | 반경(생략 = 전부) 내 커스텀 몬스터 제거(보상 없음) |
| `/rpgmob info` | 바라보는 몬스터(32블록) 상태: 생명력, 그룹·지역·상태, 접사, 보스 단계, 능력 쿨타임 |
| `/rpgmob boss start <id>` | 월드 보스는 일정대로 출현 처리(공지 포함), 일반 보스는 그 자리에 생성 |
| `/rpgmob stats` | 활성·깨어남·전투 중·보스·투사체·장판 수, 그룹별 활성/상한, 월드 보스 다음 출현 시각 |

---

## 7. 설정 (`modules/mob.yml`)

| 키 | 기본 | 설명 |
|---|---|---|
| `worlds` | `[]` (메인 월드) | RPG 월드 목록 |
| `natural-spawning.manage-gamerules` | true | 바닐라 생성 규칙 관리 |
| `natural-spawning.allow-passive-animals` | true | 수동 동물 자연 생성 |
| `spawner.*` | 위 4장 | 주기, 주기당 수, 활성화 거리, 최소 거리, 시야 거리·반각, 시도 수, 전역·청크 상한 |
| `despawn.range` / `after-seconds` / `boss-after-seconds` | 64 / 60 / 300 | 소멸 조건 |
| `nameplate.view-distance` / `height` | 24 / 0.3 | 이름표 보이는 거리(블록)·높이 |
| `rewards.credit-share` / `minion-xp` | 0.10 / 0.25 | 보상 기여도 하한, 하수인 경험치 배율 |
| `ai.group-aggro-radius` | 6 | 무리 어그로 반경 |
| `zones.center` / `zones.rings` | 4.1 | 대체 지역 배치 |
| `world-boss.*` | 5장 | 시간대, 체력 보정, 공지 시점, 순위 수, 제한 시간, 참가 반경, 일정(`bosses[]`: `mob`, `times`, `days`, `interval-minutes`, `zone`/`world`+`location`, `level`) |

`/rpgadmin reload` 시 설정을 다시 읽고 게임 규칙을 다시 적용한다. 살아 있는 몬스터는 유지된다.

---

## 8. 성능

- 서버 틱마다 하는 일은 깨어 있는 몬스터의 시전 진행, 투사체(최대 256)·장판(최대 160) 갱신뿐이다.
- 두뇌는 5틱, 보스 4틱, 생성 1초, 정리 5초, 월드 보스 1초 주기. 깨우기는 1초마다 **플레이어 기준** 청크 색인 조회라
  몬스터 수에 비례한 전역 스캔이 없다.
- 이름표는 생명력·상태이상·격노가 바뀔 때만 다시 그리고(서명 비교), 24블록 밖에서는 클라이언트가 그리지 않는다
  (`TextDisplay.viewRange`).
- 이름표는 텍스트 디스플레이 두 장이다: 뒷장(접사·이름·체력 틀·상태이상)과 0.015블록 앞의 채움 장(생명력·보호막·
  잔상 런). 한 디스플레이 안에서 겹친 글리프는 같은 평면이라 깊이 싸움으로 틀이 채움을 가리므로, 채움 줄은 열마다
  최대 한 글리프만 칠한다(`BarLayout`). 막대 글리프가 없으면 채움 장 없이 텍스트 막대로 대체한다.
- 하위 시스템마다 예외를 격리해 한 번만 기록하므로 한 몬스터의 오류가 틱 전체를 멈추지 않는다.

---

## 9. Art requirements (아트 요구 사항)

모든 에셋은 이름으로만 참조하며 없으면 대체 표시로 동작한다. 규격·팔레트는 `docs/ART.md`.

### 9.1 글리프

| 글리프 | 크기 | 상태 / 설명 |
|---|---|---|
| `hud.mob.frame` / `frame_elite` / `frame_rare` | 46×8 (ascent 7) | **완료.** 이름표 체력 틀. 내부 x 3–42 (40px). 정예·용사 = `frame_elite`, 보스·월드 보스 = `frame_rare` |
| `hud.mob.hostile_<n>` / `trail_<n>` / `shield_<n>` | n×8, n = 1,2,4,8,16,32 | **완료.** 체력 채움, 피해 잔상, 보호막·무적 |
| `icon.status.<id>` | 8~9×8 | **완료(전투 모듈).** 이름표 아래 상태이상 줄(최대 6개) |
| `icon.mob.rank_elite` | 8×8 (ascent 7) | **필요.** 정예 배지 — 금색 작은 방패 + 주황 보석 1개 (`gold` + `legendary`) |
| `icon.mob.rank_champion` | 8×8 | **필요.** 용사 배지 — 금 방패 + 교차한 두 칼끝, 보석 2개 |
| `icon.mob.rank_boss` | 9×8 | **필요.** 보스 배지 — 보라 트림 왕관(3 꼭지) + 보라 보석 (`vio` + `gold`) |
| `icon.mob.rank_world_boss` | 9×8 | **필요.** 월드 보스 배지 — 금 간 종(무너진 종탑 모티프) + 붉은 테두리 (`gold` + `hp`) |
| `icon.mob.enraged` | 8×8 | **필요.** 격노 표식 — 붉은 해골/뿔 실루엣, 밝은 주황 눈. 정의 `icon` 으로 사용 가능 |

배지 글리프가 없으면 이름표는 배지 없이 등급 색 이름만 쓴다. 체력 틀이 없으면 `[||||||    ] 63%` 텍스트 막대.

### 9.2 아이템 모델 (`resona:mob/*`)

장비는 바닐라 재질을 운반체로 쓰고 `item_model` 만 교체한다. 팩에 모델이 없으면 운반체 바닐라 아이템이 그대로 보이고
(구체 모델은 원소색 입자 구체로 대체) 기능은 같다. 손 모델은 16×16 텍스처, handheld 변환.

| 모델 | 운반체 | 사용 몬스터 | 설명 |
|---|---|---|---|
| `mob/bandit_dagger` | iron_sword | field_bandit | 16×16. 짧고 휜 단검, 천을 감은 손잡이, 녹 얼룩 |
| `mob/bandit_cleaver` | iron_axe | bandit_captain | 16×16. 넓적한 고기칼형 도끼, 이 빠진 날 |
| `mob/bran_cleaver` | iron_axe | bandit_king_bran | 16×16(또는 32×32 HD). 거대한 두 손 식칼, 붉은 천 장식, 금 리벳 |
| `mob/thrown_knife` | snowball(투사체) | bandit_king_bran | 16×16. 투척용 소형 나이프, 회전해도 읽히는 단순 실루엣 |
| `mob/rust_greataxe` | iron_axe | logger_foreman | 16×16. 녹슨 벌목 대도끼, 톱니형 날, 주황 녹 |
| `mob/glass_bow` | bow | dune_sniper | 16×16 + 당김 3단계. 유리 결정 활대, 하늘색 반사 |
| `mob/hushed_blade` | iron_sword | hushed_knight | 16×16. 서리 낀 장검, 흰 서리 가장자리 |
| `mob/hushed_greatsword` | diamond_sword | hushed_captain | 16×16. 서리강철 대검, 종 문양 가드 |
| `mob/orvin_blade` | netherite_sword | silent_king_orvin | 16×16(또는 32×32 HD). 얼음 결정이 박힌 왕의 검, 보라 손잡이 |
| `mob/bell_clapper` | iron_shovel | ash_bellringer | 16×16. 종 추를 박은 곤봉, 그을음 |
| `mob/ash_harpoon` | iron_sword | mire_hunter | 16×16. 갈고리 달린 잿빛 작살 |
| `mob/hush_axe` | iron_axe | hush_zealot | 16×16. 침묵교단 전투 도끼, 금 종 문양 |
| `mob/executioner_axe` | golden_axe | hush_executioner | 16×16(또는 32×32 HD). 반달형 처형 도끼, 검은 천 |
| `mob/hush_halberd` | netherite_axe | hush_vanguard | 16×16. 교단 미늘창, 금 종 장식 |
| `mob/orb_lightning` | snowball(ItemDisplay) | reed_wisp, sand_breeze | 16×16. 노란 번개 구체, 바깥 1px 밝은 테두리, 가운데 흰 심 |
| `mob/orb_prism` | snowball | mirror_queen_isera, prism_matriarch | 16×16. 프리즘 결정 구체, 하늘색·보라 굴절 |
| `mob/orb_frost` | snowball | frozen_chorister | 16×16. 서리 결정 구체, 흰 심 + 하늘색 |
| `mob/orb_fire` | snowball | bell_ember, bog_matron_hessa | 16×16. 불덩이, 주황→노랑 심 |
| `mob/orb_void` | snowball | abyss_priest, abyss_hierarch, mire_witch, hush_cantor, grand_cantor, archbishop_serban, devourer_amur | 16×16. 보라 공허 구체, 검은 심 + 균열 |

구체 모델은 ItemDisplay(0.6 배율, 빌보드)로 날아가므로 정면 실루엣만 중요하다.

---

## 10. 번들 콘텐츠

| 지역 | 일반 7 | 정예 2 | 보스(단계) |
|---|---|---|---|
| 들판 | echo_rat, field_bandit, field_bandit_archer, breeze_hawk, song_boar, reed_wisp, scarecrow_sentinel | bandit_captain, old_ram | bandit_king_bran (3) |
| 녹슨 숲 | rust_golem, cog_spider, rust_ooze, rusted_logger, clockwork_beetle, cog_hound, rust_sentry | scrap_colossus, logger_foreman | cog_queen_clocara (3) |
| 유리 사구 | prism_scorpion, glass_wraith, dune_ghoul, sand_breeze, glass_jackal, dune_sniper, sand_burrower | prism_matriarch, wraith_lord | mirror_queen_isera (3) |
| 침묵의 설원 | frost_wolf, hushed_knight, snow_stalker, frozen_chorister, frosthorn_goat, rime_wing, frostbitten_pilgrim | hushed_captain, pack_alpha | silent_king_orvin (3) |
| 잿빛 늪 | ash_bogkeeper, plague_toad, ember_ooze, mire_witch, ash_bellringer, ash_crow, bog_leech | toad_mother, mire_hunter | bog_matron_hessa (3) |
| 공허 심연 | hollow_tendril, abyss_priest, hollow_crawler, null_ooze, entranced_miner, hollow_boar, abyss_archer | abyss_hierarch, tendril_mass | devourer_amur (3) |
| 무너진 종탑 | hush_zealot, hush_cantor, bell_ember, hush_executioner, belfry_gargoyle, hush_crossbowman, hush_echo | hush_vanguard, grand_cantor | archbishop_serban (3) |
| 월드 보스 | — | — | herald_of_silence (3), sawmill_ox (3), dune_whale (3), ferry_crane (3), pit_catcher (3) |
| 균열 수호자 | tailor_reflection(소환 전용) | — | rift_millstone, rift_winch, rift_mirror_tailor, rift_crypt_warden, rift_sluice_root, rift_choir_conductor, rift_tongueless_bell, rift_veil_fold (각 3) |

지역 몬스터 71종(일반 49, 정예 14, 보스 7, 월드 보스 1)에 엔딩 뒤 월드 보스 4, 균열 수호자 8(`tags: [rift_guardian]`, 생성 그룹 없이 균열 마지막 방에서만), 소환 전용 1(`tags: [summoned]`)이 더 있다. 접사 10, 생성 그룹 25.
균열 수호자는 테마마다 자기 수호자(가중치 4)가 앞서고 그 지역 보스(2), 이웃 지역 보스(1), 아무 테마에나 나오는 `rift_veil_fold`(1) 순으로 뽑힌다(`content/rifts/themes.yml`).

---

## 11. 한계

- 지역 경계는 지역 모듈이 `ZoneLookup` 을 등록하기 전까지 동심원 대체 배치다. 종탑(하늘섬) 같은 지형 특성은 반영되지 않는다.
- 월드 보스 다음 출현 시각은 저장하지 않는다(재시작 시 일정에서 다시 계산).
- 아이템 모델·배지 글리프는 아직 팩에 없을 수 있다(9장). 없는 동안 바닐라 아이템·입자 구체·텍스트로 대체된다.
- 몬스터 사운드는 바닐라 사운드 이벤트를 음높이 조정으로 재사용한다.
