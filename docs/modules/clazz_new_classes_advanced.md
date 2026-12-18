# 파공자 · 선무사 전직 설계 — 전문화 스킬 · 궁극기 · 특성

상태: **설계안(2026-12-18).** 저장소의 콘텐츠 파일은 아직 바꾸지 않았다. 이 문서의 YAML 을 그대로 옮기면 된다.
기본 직업·스킬·엔진은 `docs/modules/clazz_new_classes.md`(이하 "신규 문서"), 형식은 `docs/modules/clazz.md` §4.2–4.3,
수치 기준은 `docs/BALANCE.md`, 글은 `docs/WRITING.md` §7 을 따른다.

- 직업마다 전문화 2개 × 스킬 3개(30·45·60레벨) + 직업 궁극기 1개(50레벨, `tags: [ultimate]`, `classes.yml` 의 `ultimate:`).
- 특성: 직업 24개 + 전문화별 6개 + 시너지 3개. 효과는 EffectParser 가 읽는 것만 쓴다.
- 무기 계열이 다르게 움직여야 하는 스킬은 `by_weapon` 으로 덮어쓴다(사슬낫·쌍선).
- **엔진 기능 추가는 필요 없다.** 모든 스킬은 지금 있는 액션·전달 방식·선택자만 쓴다. 대신 밸런스 시뮬레이터 보정(§9 T1)이
  필요하다. 지금 시뮬레이터는 `when`·`scale_by_stacks`·`guard`·`remove_status` 를 건너뛰고 박자를 세지 않아서, 선무사를
  실제보다 25–40% 약하게 잰다.
- 기본 스킬 조정 3건을 함께 제안한다(§5). 하나는 알려진 문제(바람날 밀어내기)를 고치는 것, 둘은 T1 로 박자를 세기 시작하면
  드러나는 선무사 10레벨 과잉을 맞추는 것이다.

검증 범위: 스크래치 복사본에서 콘텐츠 검증 테스트(`ClassContentTest`·`NewClassContentTest`·`SkillScalingTest`)와
`BalanceSimulationTest` 를 T1 보정 시뮬레이터로 돌려 모두 통과했다(94개). **실제 클라이언트에서는 하나도 써 보지 않았다.**
판정 범위·연출·소리·체감은 확인하지 않았다(§12).

---

## 1. 정체성

### 1.1 파공자 — 묶고 나서 친다, 끝으로 친다

기본 키트의 두 축(채찍 끝 4.5칸부터의 균열음, 결박을 유지하느냐 깨느냐)을 전문화가 한쪽씩 깊게 판다.

| | 결박자 `binder` (광역) | 벽력수 `thunderlash` (단일) |
|---|---|---|
| 하는 일 | 여럿을 한 번에 묶고, 묶인 무리를 한꺼번에 조인다 | 감전을 쌓고 터뜨리고, 끝 구간에서 끝낸다 |
| 결박 | 많이 건다(옭아매기 최대 5, 목줄은 끌어 모으기) | 적게 걸고 크게 깬다(끝내기·금 가는 소리) |
| 거리 | 7칸 부채꼴, 12칸 지면, 10칸 대상 | 11칸 줄, 4.5–7.5칸 끝(끝내기는 거리 밖이면 빗나간다) |
| 사슬낫 | 끌어온 뒤 묶는다. 묶인 동안 출혈이 멈추고 풀리면 흐른다 | 끝 구간이 없다. 끌어와서 내려친다(거리 조건 대신 계수 낮춤) |

규칙
- 결박은 **재사용 대기가 있는 스킬에서만** 건다(신규 문서 §10). 기본 공격·확률 결박 없음.
- 결박 보너스 판정은 항상 **결박 해제보다 먼저** 둔다(같은 액션 목록 안에서 위에서 아래로 실행된다).
- 결박은 기절·빙결과 점감 창을 나눈다(15초, 100→50→25%→면역). 플레이어 최대 1초, 보스 면역. 특성으로 점감을 줄이지 않는다.

### 1.2 선무사 — 다른 동작을 잇고, 이은 만큼 쏟는다

박자(tempo)는 직전과 다른 스킬을 쓰면 1중첩, 같은 스킬이면 전부 끊긴다(최대 5, 6초). 전문화는 박자를 어디에 쓰느냐로 갈린다.

| | 검무사 `bladedancer` (단일) | 장단사 `rhythmist` (지원) |
|---|---|---|
| 박자 | 쌓아 두고 칼에 싣는다(바람 가르기는 보기만, 휘모리는 다 쓴다) | 아군에게 넘겨준다(장단 맞추기) |
| 마무리 | 휘모리 ↔ 대무: 박자를 어느 쪽에 쓸지 고른다 | 대무 + 남은 가락: 쏟고 나서 2중첩이 남는다 |
| 지원 | 없음 | 치유 없음. 박자 나눔·신속·공명력·보호막·견고 |
| 쌍선 | 던지고 되받는다(맞받기 반격 14칸) | 피해 대신 보호막을 넓히고 적을 아군에게서 밀어낸다 |

규칙
- 박자를 **쓰는** 스킬(휘모리·장단 맞추기)은 대무처럼 시전할 때 박자를 쌓지 않는다. 쌓으면서 쓰는 순서 꼬임을 막는다.
- 박자를 **보는** 스킬(바람 가르기·한달음)은 쌓고, 쓰지 않는다.
- 특성으로 박자를 주지 않는다. 예외는 장단사 "남은 가락" 하나(대무가 박자를 다 쓴 뒤에만 2중첩).

---

## 2. 파공자 스킬 — `content/skills/lasher_advanced.yml` (새 파일)

```yaml
# 파공자 전문화 스킬(30·45·60레벨)과 궁극기(50레벨). 형식: docs/modules/clazz.md §4.2, docs/modules/clazz_new_classes.md §9
# 기본값은 채찍 기준. by_weapon.chain_sickle 은 사슬낫을 들었을 때 덮어쓰는 키.
# 결박(bind)은 기절·빙결과 점감을 나눈다(15초 창, 100→50→25%→면역). 보스는 결박되지 않는다.

# ---------------------------------------------------------------- 결박자 (binder)

lashing_snare:
  class: lasher
  spec: binder
  name: 옭아매기
  description:
    - 채찍을 옆으로 크게 휘둘러 앞쪽의 적 여럿을 한꺼번에 감는다.
    - 감긴 적은 그 자리에 묶인다.
  material: cobweb
  level: 30
  cost: [24, 23, 22, 21, 20]
  cooldown: [10, 10, 9.5, 9.5, 9]
  aim: direction
  tags: [chain]
  on_cast:
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 1.0, pitch: 0.8, at: caster}
  actions:
    - type: damage
      area: {shape: cone, radius: 7, angle: 100, max: 5}
      coefficient: {base: 2.4, per_rank: 0.16}
      hit: {particle: crit, count: 6}
    - type: status
      area: {shape: cone, radius: 7, angle: 100, max: 5}
      effect: bind
      duration: [1.25, 1.25, 1.5, 1.5, 1.5]
    - {type: particles, particle: dust, color: legendary, size: 1.2, shape: arc, radius: 6, angle: 100, points: 28, y: 1.1}
    - {type: particles, particle: crit, shape: arc, radius: 4, angle: 100, points: 10, y: 1.1}
    - {type: sound, sound: block.chain.place, volume: 1.0, pitch: 1.1}
  by_weapon:
    chain_sickle:
      # 기본 사슬낫은 묶지 않는다(출혈은 움직일 때만 들고 결박은 움직임을 멈춘다). 결박자는 끌어온 뒤에 묶는다:
      # 묶여 있는 동안 출혈이 멈추고, 풀리면 다시 흐른다. 묶어 둘지 흘리게 둘지가 사슬낫 결박자의 판단이다.
      description:
        - 사슬을 크게 돌려 던져 앞쪽의 적 여럿을 걸고 앞으로 끌어온다.
        - 끌려온 적은 잠깐 묶이고, 풀리면 출혈한다.
      actions:
        - type: damage
          area: {shape: cone, radius: 6, angle: 110, max: 5}
          coefficient: {base: 2.1, per_rank: 0.14}
          hit: {particle: sweep_attack, count: 1}
        - {type: pull, area: {shape: cone, radius: 6, angle: 110, max: 5}, toward: caster, strength: 1.2, vertical: 0.15}
        - {type: status, area: {shape: cone, radius: 6, angle: 110, max: 5}, effect: bind, duration: 1}
        - {type: status, area: {shape: cone, radius: 6, angle: 110, max: 5}, effect: bleed, duration: 5}
        - {type: particles, particle: dust, color: physical, size: 1.2, shape: arc, radius: 5, angle: 110, points: 26, y: 1.0}
        - {type: sound, sound: entity.fishing_bobber.retrieve, volume: 1.1, pitch: 0.7}

tether:
  class: lasher
  spec: binder
  name: 목줄 걸기
  description:
    - 적 하나의 목에 채찍을 걸어 둔다. 5초 동안 그 적 둘레의 적이 매초 피해를 입고 그 적 쪽으로 끌려간다.
    - 묶인 적은 더 큰 피해를 입는다. 하나만 유지된다.
  # 장판이 땅이 아니라 적에게 붙어 다닌다(zone at: primary, follow). 가두리(땅에 고정)와 다른 점이다.
  material: tripwire_hook
  level: 45
  cost: [28, 27, 26, 25, 24]
  cooldown: [14, 13.5, 13, 12.5, 12]
  aim: enemy
  range: 10
  tags: [chain]
  on_cast:
    - {type: sound, sound: block.chain.place, volume: 1.0, pitch: 1.5, at: caster}
  actions:
    - type: damage
      target: primary
      coefficient: {base: 1.2, per_rank: 0.1}
      hit: {particle: crit, count: 8}
    - type: zone
      at: primary
      follow: true
      radius: 4.5
      duration: 5
      interval: 20
      limit: 1
      ring: {particle: dust, color: legendary, size: 1.1, y: 0.2}
      actions:
        - type: damage
          coefficient: {base: 0.45, per_rank: 0.04}
          hit: {particle: crit, count: 3}
        - type: damage
          when: {status: bind, of: target}
          coefficient: {base: 0.35, per_rank: 0.03}
          hit: {particle: sweep_attack, count: 1}
        - {type: pull, strength: 0.6, vertical: 0.05}
        - {type: particles, particle: dust, color: legendary, size: 0.9, shape: ring, radius: 4, points: 20, y: 1.0}
        - {type: sound, sound: block.chain.step, volume: 0.8, pitch: 1.3}
  by_weapon:
    chain_sickle:
      description:
        - 적 하나에 사슬낫을 박고 앞으로 끌어온다. 5초 동안 그 적 둘레의 적이 매초 피해를 입고 그 적 쪽으로 끌려간다.
        - 묶인 적은 더 큰 피해를 입는다. 하나만 유지된다.
      actions:
        - type: damage
          target: primary
          coefficient: {base: 1.2, per_rank: 0.1}
          hit: {particle: sweep_attack, count: 1}
        - {type: pull, target: primary, toward: caster, strength: 1.3, vertical: 0.2}
        - {type: status, target: primary, effect: bleed, duration: 5}
        - type: zone
          at: primary
          follow: true
          radius: 4.5
          duration: 5
          interval: 20
          limit: 1
          ring: {particle: dust, color: physical, size: 1.1, y: 0.2}
          actions:
            - type: damage
              coefficient: {base: 0.45, per_rank: 0.04}
              hit: {particle: crit, count: 3}
            - type: damage
              when: {status: bind, of: target}
              coefficient: {base: 0.35, per_rank: 0.03}
              hit: {particle: sweep_attack, count: 1}
            - {type: pull, strength: 0.6, vertical: 0.05}
            - {type: particles, particle: dust, color: physical, size: 0.9, shape: ring, radius: 4, points: 20, y: 1.0}
            - {type: sound, sound: block.chain.step, volume: 0.8, pitch: 1.3}

cinch:
  class: lasher
  spec: binder
  name: 조이기
  description:
    - 지정한 곳에 채찍 고리를 던져 조인다. 잠시 뒤 고리 안의 적이 피해를 입고 가운데로 당겨진다.
    - 묶인 적은 결박이 끊어지며 두 배 넘는 피해를 입고 약해진다.
  material: iron_bars
  level: 60
  cost: [34, 33, 32, 31, 30]
  cooldown: [16, 15.5, 15, 14.5, 14]
  aim: ground
  range: 12
  tags: [chain]
  on_cast:
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 1.2, pitch: 0.6, at: caster}
  actions:
    - type: delay
      ticks: 10
      telegraph_radius: 5
      telegraph: {particle: dust, color: legendary, size: 1.4, y: 0.15}
      actions:
        - type: damage
          area: {radius: 5}
          coefficient: {base: 2.4, per_rank: 0.2}
          hit: {particle: crit, count: 10}
        - type: damage                               # 결박 연계: 판정이 결박 해제보다 먼저다
          area: {radius: 5}
          when: {status: bind, of: target}
          coefficient: {base: 2.6, per_rank: 0.2}
          hit: {particle: sweep_attack, count: 2}
        - type: status
          area: {radius: 5}
          when: {status: bind, of: target}
          effect: weaken
          duration: 5
        - {type: remove_status, area: {radius: 5}, who: enemies, effect: bind}
        - {type: pull, area: {radius: 5}, strength: 0.7, vertical: 0.1}
        - {type: particles, particle: dust, color: legendary, size: 1.8, shape: ring, radius: 4.6, points: 36, y: 0.3}
        - {type: particles, particle: dust, color: legendary, size: 1.2, shape: ring, radius: 2.2, points: 18, y: 0.8}
        - {type: sound, sound: block.chain.break, volume: 1.2, pitch: 0.8}
        - {type: sound, sound: block.note_block.snare, volume: 1.2, pitch: 0.6}
  by_weapon:
    chain_sickle:
      description:
        - 사슬낫을 몸 둘레로 돌려 주변의 적을 앞으로 끌어당기고 사슬로 조인다.
        - 묶인 적은 결박이 끊어지며 두 배 넘는 피해를 입고 약해진다.
      aim: self
      on_cast:
        - {type: sound, sound: block.chain.hit, volume: 1.2, pitch: 0.7, at: caster}
      actions:
        - {type: pull, area: {radius: 6, at: caster}, toward: caster, strength: 1.1, vertical: 0.1}
        - type: delay
          ticks: 8
          telegraph_radius: 4.5
          telegraph: {particle: dust, color: physical, size: 1.4, y: 0.15}
          actions:
            - type: damage
              area: {radius: 4.5, at: caster}
              coefficient: {base: 2.4, per_rank: 0.2}
              hit: {particle: sweep_attack, count: 1}
            - type: damage
              area: {radius: 4.5, at: caster}
              when: {status: bind, of: target}
              coefficient: {base: 2.6, per_rank: 0.2}
              hit: {particle: sweep_attack, count: 2}
            - type: status
              area: {radius: 4.5, at: caster}
              when: {status: bind, of: target}
              effect: weaken
              duration: 5
            - {type: remove_status, area: {radius: 4.5, at: caster}, who: enemies, effect: bind}
            - {type: status, area: {radius: 4.5, at: caster}, effect: bleed, duration: 4}
            - {type: particles, particle: dust, color: physical, size: 1.8, shape: ring, radius: 4.2, points: 34, at: caster, y: 0.8}
            - {type: sound, sound: block.chain.break, volume: 1.2, pitch: 0.8}

# ---------------------------------------------------------------- 벽력수 (thunderlash)

lightning_lash:
  class: lasher
  spec: thunderlash
  name: 번개 채찍질
  description:
    - 번개를 실은 채찍을 길게 뻗어 맨 앞의 적 하나를 친다. 맞은 적은 감전된다.
    - 8칸 밖에 있는 적이면 끝에서 벼락이 한 번 더 떨어진다.
  material: blaze_rod
  level: 30
  cost: [20, 19, 18, 17, 16]
  cooldown: [8, 8, 7.5, 7.5, 7]
  aim: direction
  tags: [crack]
  on_cast:
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 0.9, pitch: 1.8, at: caster}
  actions:
    - type: damage
      area: {shape: line, length: 11, width: 1.2, max: 1}
      coefficient: {base: 2.0, per_rank: 0.05}
      element: lightning
      hit: {particle: electric_spark, count: 10}
    - {type: status, area: {shape: line, length: 11, width: 1.2, max: 1}, effect: shock, duration: 5}
    - type: damage                                   # 끝(8~11칸): 벼락
      area: {shape: circle, radius: 1.6, offset: 9.5, max: 1}
      coefficient: {base: 1.2, per_rank: 0.05}
      element: lightning
      hit: {particle: sonic_boom, count: 1}
    - {type: particles, particle: dust, color: lightning, size: 1.0, shape: line, length: 11, points: 30, y: 1.2}
    - {type: particles, particle: electric_spark, shape: line, length: 11, points: 16, y: 1.2}
    - {type: sound, sound: entity.lightning_bolt.impact, volume: 0.8, pitch: 1.6}
  by_weapon:
    chain_sickle:
      description:
        - 번개를 실은 사슬낫을 던져 적 하나에 박고 앞으로 끌어온다.
        - 맞은 적은 감전된다.
      aim: enemy
      range: 9
      actions:
        - type: damage
          target: primary
          coefficient: {base: 2.9, per_rank: 0.18}
          element: lightning
          hit: {particle: electric_spark, count: 10}
        - {type: status, target: primary, effect: shock, duration: 5}
        - {type: pull, target: primary, toward: caster, strength: 1.0, vertical: 0.15}
        - {type: sound, sound: entity.fishing_bobber.retrieve, volume: 1.0, pitch: 1.2, at: primary}
        - {type: sound, sound: entity.lightning_bolt.impact, volume: 0.7, pitch: 1.6, at: primary}

shock_burst:
  class: lasher
  spec: thunderlash
  name: 벼락 터뜨리기
  description:
    - 적 하나에 쌓인 감전을 한꺼번에 터뜨린다. 감전이 많이 쌓였을수록 크게 터지고 둘레의 적도 맞는다.
    - 터진 감전은 사라진다. 묶인 적은 더 큰 피해를 입는다.
  # 감전 3중첩은 파티 전체가 주는 피해 +24% 다. 터뜨리면 자기 한 방은 커지지만 파티의 몫이 사라진다.
  material: glowstone_dust
  level: 45
  cost: [22, 21, 20, 19, 18]
  cooldown: [10, 10, 9.5, 9.5, 9]
  aim: enemy
  range: 9
  tags: [crack]
  on_cast:
    - {type: sound, sound: block.note_block.snare, volume: 1.0, pitch: 1.8, at: caster}
  actions:
    - type: damage
      target: primary
      coefficient: {base: 0.8, per_rank: 0.04}
      element: lightning
      scale_by_stacks: {status: shock, of: target, per_stack: 0.6, max: 3}
      hit: {particle: electric_spark, count: 14}
    - type: damage                                   # 둘레(대상 포함)
      area: {radius: 3.5, at: primary}
      coefficient: {base: 0.4, per_rank: 0.035}
      element: lightning
      scale_by_stacks: {status: shock, of: target, per_stack: 0.6, max: 3}
      hit: {particle: electric_spark, count: 6}
    - type: damage
      target: primary
      when: {status: bind, of: target}
      coefficient: {base: 0.45, per_rank: 0.035}
      element: lightning
      scale_by_stacks: {status: shock, of: target, per_stack: 0.6, max: 3}
      hit: {particle: sweep_attack, count: 1}
    - {type: remove_status, target: primary, effect: shock}     # 소모는 마지막
    - {type: particles, particle: electric_spark, shape: sphere, radius: 2.5, points: 40, at: primary, y: 1.0}
    - {type: particles, particle: dust, color: lightning, size: 1.6, shape: ring, radius: 3.2, points: 24, at: primary, y: 0.4}
    - {type: sound, sound: entity.lightning_bolt.thunder, volume: 0.6, pitch: 1.9, at: primary}

finisher:
  class: lasher
  spec: thunderlash
  name: 끝내기
  description:
    - 채찍 끝에만 벼락을 실어 내리친다. 4.5~7.5칸 사이의 적 하나만 맞는다. 더 가깝거나 멀면 빗나간다.
    - 묶인 적은 결박이 끊어지며 더 큰 피해를 입는다.
  material: trident
  level: 60
  cost: [26, 25, 24, 23, 22]
  cooldown: [12, 12, 11.5, 11.5, 11]
  aim: direction
  tags: [crack]
  on_cast:
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 1.0, pitch: 2.0, at: caster}
  actions:
    - type: damage
      area: {shape: circle, radius: 1.6, offset: 6, max: 1}
      coefficient: {base: 4.0, per_rank: 0.1}
      element: lightning
      hit: {particle: sonic_boom, count: 1}
    - type: damage
      area: {shape: circle, radius: 1.6, offset: 6, max: 1}
      when: {status: bind, of: target}
      coefficient: {base: 1.6, per_rank: 0.09}
      element: lightning
      hit: {particle: electric_spark, count: 16}
    - {type: remove_status, area: {shape: circle, radius: 1.6, offset: 6, max: 1}, who: enemies, effect: bind}
    - {type: particles, particle: dust, color: legendary, size: 0.9, shape: line, length: 6, points: 18, y: 1.2}
    - {type: particles, particle: electric_spark, shape: burst, count: 24, spread: 0.6, y: 1.2}
    - {type: sound, sound: entity.player.attack.crit, volume: 1.0, pitch: 1.9}
    - {type: sound, sound: entity.lightning_bolt.impact, volume: 1.0, pitch: 1.2}
  by_weapon:
    chain_sickle:
      # 사슬낫에는 끝 구간이 없다. 끌어온 뒤 내려치므로 거리 조건이 없는 대신 계수를 낮췄다.
      description:
        - 적 하나를 사슬로 끌어당긴 뒤 번개를 실은 낫으로 내려친다.
        - 묶인 적은 결박이 끊어지며 더 큰 피해를 입는다.
      aim: enemy
      range: 8
      actions:
        - {type: pull, target: primary, toward: caster, strength: 1.2, vertical: 0.1}
        - {type: sound, sound: entity.fishing_bobber.retrieve, volume: 1.0, pitch: 0.8, at: primary}
        - type: delay
          ticks: 6
          actions:
            - type: damage
              target: primary
              coefficient: {base: 4.0, per_rank: 0.16}
              element: lightning
              hit: {particle: sweep_attack, count: 2}
            - type: damage
              target: primary
              when: {status: bind, of: target}
              coefficient: {base: 1.4, per_rank: 0.08}
              element: lightning
              hit: {particle: electric_spark, count: 16}
            - {type: remove_status, target: primary, effect: bind}
            - {type: particles, particle: electric_spark, shape: burst, count: 24, spread: 0.6, at: primary, y: 1.0}
            - {type: sound, sound: entity.lightning_bolt.impact, volume: 1.0, pitch: 1.2, at: primary}

# ---------------------------------------------------------------- 궁극기

first_crack:
  class: lasher
  name: 금 가는 소리
  description:
    - 머리 위에서 커다란 채찍을 터뜨려 앞으로 16칸을 쩍 갈라 놓는다. 종이 깨질 때 처음 난 소리가 이랬다고들 한다.
    - 줄 위의 적은 번개 피해를 입고 감전되어 묶이고, 끝에 걸린 적은 더 큰 피해를 입는다. 잠시 뒤 갈라진 소리가 되돌아와 묶인 적을 다시 때린다.
  material: end_rod
  level: 50
  cost: [50, 48, 47, 45, 44]
  cooldown: [90, 87, 84, 81, 78]
  cast_time: 0.5
  aim: direction
  tags: [ultimate]
  on_cast:
    - {type: sound, sound: entity.warden.sonic_charge, volume: 0.9, pitch: 1.4, at: caster}
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 1.2, pitch: 0.5, at: caster}
  actions:
    - type: show
      at: caster
      display: {model: fx/ult/great_whip, material: lead, scale: 3.0, height: 3.2}
      ticks: 24
      end_scale: 4.5
      spin: 160
    - type: damage
      area: {shape: line, length: 16, width: 3, max: 12}
      coefficient: {base: 3.0, per_rank: 0.25}
      element: lightning
      hit: {particle: electric_spark, count: 12}
    - type: damage                                   # 끝 구간(10.5~17.5칸)
      area: {shape: circle, radius: 3.5, offset: 14, max: 6}
      coefficient: {base: 2.6, per_rank: 0.2}
      element: lightning
      hit: {particle: sonic_boom, count: 1}
    - {type: status, area: {shape: line, length: 16, width: 3, max: 12}, effect: shock, duration: 5, stacks: 2}
    - {type: status, area: {shape: line, length: 16, width: 3, max: 12}, effect: bind, duration: 1.5}
    - {type: particles, particle: dust, color: legendary, size: 1.8, shape: line, length: 16, points: 48, y: 0.2}
    - {type: particles, particle: sonic_boom, shape: line, length: 15, points: 5, y: 1.4}
    - {type: particles, particle: electric_spark, shape: line, length: 16, points: 40, spread: 0.6, y: 1.0}
    - {type: sound, sound: entity.lightning_bolt.thunder, volume: 1.0, pitch: 1.4}
    - {type: sound, sound: block.glass.break, volume: 1.2, pitch: 0.5}
    - type: delay                                    # 되돌아오는 소리
      ticks: 16
      actions:
        - type: damage
          area: {shape: line, length: 16, width: 3, max: 12}
          when: {status: bind, of: target}
          coefficient: {base: 1.8, per_rank: 0.15}
          element: lightning
          hit: {particle: sweep_attack, count: 2}
        - {type: remove_status, area: {shape: line, length: 16, width: 3, max: 12}, who: enemies, effect: bind}
        - {type: particles, particle: dust, color: lightning, size: 1.4, shape: line, length: 16, points: 32, y: 1.2}
        - {type: sound, sound: block.bell.resonate, volume: 0.8, pitch: 1.8}
  by_weapon:
    chain_sickle:
      description:
        - 사슬낫을 머리 위로 크게 돌리다 내던져 둘레 9칸의 적을 모두 끌어당긴다. 종이 깨질 때 처음 난 소리가 이랬다고들 한다.
        - 끌려온 적은 낫에 두 번 베여 큰 피해를 입고 깊게 출혈한다.
      aim: self
      actions:
        - type: show
          at: caster
          display: {model: fx/ult/great_sickle, material: iron_hoe, scale: 3.0, height: 2.5}
          ticks: 30
          end_scale: 4.0
          spin: 720
        - {type: pull, area: {radius: 9, at: caster}, toward: caster, strength: 1.6, vertical: 0.2}
        - {type: particles, particle: dust, color: physical, size: 1.8, shape: ring, radius: 8.5, points: 56, at: caster, y: 0.3}
        - {type: sound, sound: block.chain.hit, volume: 1.4, pitch: 0.5}
        - type: delay
          ticks: 8
          actions:
            - type: damage
              area: {radius: 5, at: caster}
              coefficient: {base: 3.8, per_rank: 0.32}
              element: lightning
              hit: {particle: sweep_attack, count: 2}
            - {type: status, area: {radius: 5, at: caster}, effect: bleed, duration: 6, stacks: 2}
            - {type: status, area: {radius: 5, at: caster}, effect: shock, duration: 5, stacks: 2}
            - {type: particles, particle: dust, color: physical, size: 2.0, shape: ring, radius: 4.6, points: 40, at: caster, y: 1.0}
            - {type: sound, sound: entity.lightning_bolt.thunder, volume: 1.0, pitch: 1.4}
            - {type: sound, sound: block.glass.break, volume: 1.2, pitch: 0.5}
        - type: delay
          ticks: 20
          actions:
            - type: damage
              area: {radius: 5, at: caster}
              coefficient: {base: 1.5, per_rank: 0.12}
              element: lightning
              hit: {particle: sweep_attack, count: 2}
            - {type: particles, particle: sweep_attack, shape: ring, radius: 3.5, points: 10, at: caster, y: 1.0}
            - {type: sound, sound: block.bell.resonate, volume: 0.8, pitch: 1.8}
```

---

## 3. 선무사 스킬 — `content/skills/dancer_advanced.yml` (새 파일)

```yaml
# 선무사 전문화 스킬(30·45·60레벨)과 궁극기(50레벨). 형식: docs/modules/clazz.md §4.2, docs/modules/clazz_new_classes.md §9
# 기본값은 철선 기준, by_weapon.twin_fans 는 쌍선을 들었을 때 덮어쓴다.
# 박자(tempo): 직전 스킬과 다른 스킬이면 1중첩, 같은 스킬이면 전부 끊긴다. 박자를 쓰는 스킬(휘모리·장단 맞추기)은
# 대무처럼 시전할 때 박자를 쌓지 않는다.

# ---------------------------------------------------------------- 검무사 (bladedancer)

gust_cut:
  class: dancer
  spec: bladedancer
  name: 바람 가르기
  description:
    - 철선 날을 세워 앞을 길게 벤다. 줄 위의 적 셋까지 맞는다.
    - 박자가 쌓여 있을수록 깊게 벤다. 박자는 쓰지 않는다.
  material: wind_charge
  level: 30
  cost: [18, 17, 16, 16, 15]
  cooldown: [7, 7, 6.5, 6.5, 6]
  aim: direction
  tags: [blade]
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: item.armor.equip_elytra, volume: 0.9, pitch: 1.3, at: caster}
  actions:
    - type: damage
      area: {shape: line, length: 6.5, width: 1.8, max: 3}
      coefficient: {base: 1.9, per_rank: 0.2}
      scale_by_stacks: {status: tempo, of: caster, per_stack: 0.1, max: 5}
      hit: {particle: sweep_attack, count: 1}
    - {type: particles, particle: dust, color: mythic, size: 1.2, shape: line, length: 6.5, points: 22, y: 1.1}
    - {type: particles, particle: small_gust, shape: line, length: 6, points: 4, y: 1.1}
    - {type: sound, sound: entity.player.attack.sweep, volume: 0.9, pitch: 1.4}
  by_weapon:
    twin_fans:
      description:
        - 부채 한 장을 세워 빠르게 던진다. 부채는 적 셋까지 꿰뚫고 끝에서 되돌아오며 다시 벤다.
        - 박자가 쌓여 있을수록 깊게 벤다. 박자는 쓰지 않는다.
      delivery:
        type: projectile
        speed: 2.2
        pierce: 2
        hit_radius: 0.6
        max_distance: 14
        return: true
        trail: {particle: cherry_leaves, count: 1, spread: 0.05}
        display: {model: fx/twin_fan, material: paper, scale: 0.6, spin: true}
      actions:
        - type: damage
          target: primary
          coefficient: {base: 1.15, per_rank: 0.12}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.1, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.6, pitch: 1.7}

counter_dance:
  class: dancer
  spec: bladedancer
  name: 맞받기
  description:
    - 2초 동안 부채를 접었다 폈다 하며 받는다. 그동안 받는 피해가 줄어든다.
    - 처음 맞은 세 번까지 그때마다 되받아 베고 박자를 하나씩 얻는다.
  # 가림새(1.2초, 80% 감소, 반격 1회 + 기절)와 달리 감소는 작고 창은 길며 반격이 셋이다. 기절은 넣지 않았다(점감 예산).
  material: iron_door
  level: 45
  cost: [20, 19, 18, 17, 16]
  cooldown: [14, 13.5, 13, 12.5, 12]
  aim: self
  tags: [blade]
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: item.shield.block, volume: 0.7, pitch: 1.4, at: caster}
  actions:
    - type: guard
      duration: 2
      reduction: 0.55
      counter_range: 5
      max_counters: 3
      counter:
        - type: damage
          area: {shape: cone, radius: 4, angle: 100, max: 3}
          coefficient: {base: 1.6, per_rank: 0.2}
          hit: {particle: sweep_attack, count: 2}
        - {type: status, target: self, effect: tempo}
        - {type: particles, particle: dust, color: mythic, size: 1.3, shape: arc, radius: 3.2, angle: 100, points: 18, y: 1.0}
        - {type: sound, sound: entity.breeze.deflect, volume: 1.0, pitch: 1.5}
    - {type: particles, particle: dust, color: mythic, size: 1.0, shape: ring, radius: 1.2, points: 14, y: 1.0}
  by_weapon:
    twin_fans:
      # 떨어져서 싸우는 계열: 감소를 줄이고 반격 거리를 늘린다. 반격은 때린 적에게 부채를 던진다.
      description:
        - 2초 동안 부채 두 장을 몸 앞에 띄워 둔다. 그동안 받는 피해가 조금 줄어든다.
        - 처음 맞은 세 번까지 때린 적에게 부채를 던져 되받고 박자를 하나씩 얻는다. 12칸 밖에서 때린 적에게도 닿는다.
      actions:
        - type: guard
          duration: 2
          reduction: 0.33
          counter_range: 14
          max_counters: 3
          counter:
            - type: damage
              target: primary
              coefficient: {base: 1.5, per_rank: 0.19}
              hit: {particle: sweep_attack, count: 2}
            - {type: status, target: self, effect: tempo}
            - {type: particles, particle: cherry_leaves, shape: burst, count: 8, spread: 0.4, at: primary, y: 1.0}
            - {type: sound, sound: entity.wind_charge.throw, volume: 0.8, pitch: 1.6}
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 1.2, points: 12, y: 1.2}

gale_flurry:
  class: dancer
  spec: bladedancer
  name: 휘모리
  description:
    - 적 하나를 향해 0.7초 동안 철선으로 네 번 몰아친다.
    - 박자가 쌓여 있을수록 한 번 한 번이 깊다. 마지막 칼에 박자를 모두 쓴다.
  # 대무(광역 · 보호막, 박자 +20%/중첩)와 박자를 나눠 쓴다. 둘 중 무엇에 박자를 쓸지가 검무사의 판단이다.
  material: breeze_rod
  level: 60
  cost: [26, 25, 24, 23, 22]
  cooldown: [14, 13.5, 13, 12.5, 12]
  aim: enemy
  range: 5
  tags: [blade]
  on_cast:
    - {type: sound, sound: entity.breeze.whirl, volume: 1.0, pitch: 1.8, at: caster}
  actions:
    - type: damage
      area: {shape: cone, radius: 4.5, angle: 70, max: 2}
      coefficient: {base: 0.85, per_rank: 0.1}
      scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
      hit: {particle: sweep_attack, count: 1}
    - {type: sound, sound: entity.player.attack.sweep, volume: 0.8, pitch: 1.5}
    - type: delay
      ticks: 4
      actions:
        - type: damage
          area: {shape: cone, radius: 4.5, angle: 70, max: 2}
          coefficient: {base: 0.85, per_rank: 0.1}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.8, pitch: 1.6}
    - type: delay
      ticks: 8
      actions:
        - type: damage
          area: {shape: cone, radius: 4.5, angle: 70, max: 2}
          coefficient: {base: 0.85, per_rank: 0.1}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.8, pitch: 1.7}
    - type: delay
      ticks: 12
      actions:
        - type: damage
          area: {shape: cone, radius: 4.5, angle: 70, max: 2}
          coefficient: {base: 0.85, per_rank: 0.1}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: remove_status, target: self, effect: tempo}
        - {type: particles, particle: dust, color: mythic, size: 1.6, shape: arc, radius: 3.6, angle: 70, points: 20, y: 1.0}
        - {type: sound, sound: entity.player.attack.strong, volume: 1.0, pitch: 1.3}
  by_weapon:
    twin_fans:
      description:
        - 부채 네 장을 적 하나에게 날려 0.7초 동안 둘레를 돌며 베게 한다.
        - 박자가 쌓여 있을수록 한 번 한 번이 깊다. 마지막 장에 박자를 모두 쓴다.
      range: 12
      actions:
        - type: damage
          target: primary
          coefficient: {base: 0.95, per_rank: 0.11}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 1.0, points: 8, at: primary, y: 1.0}
        - type: delay
          ticks: 4
          actions:
            - type: damage
              target: primary
              coefficient: {base: 0.95, per_rank: 0.11}
              scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
              hit: {particle: sweep_attack, count: 1}
        - type: delay
          ticks: 8
          actions:
            - type: damage
              target: primary
              coefficient: {base: 0.95, per_rank: 0.11}
              scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
              hit: {particle: sweep_attack, count: 1}
        - type: delay
          ticks: 12
          actions:
            - type: damage
              target: primary
              coefficient: {base: 0.95, per_rank: 0.11}
              scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
              hit: {particle: sweep_attack, count: 1}
            - {type: remove_status, target: self, effect: tempo}
            - {type: particles, particle: cherry_leaves, shape: sphere, radius: 1.2, points: 20, at: primary, y: 1.0}
            - {type: sound, sound: entity.player.attack.strong, volume: 1.0, pitch: 1.4, at: primary}

# ---------------------------------------------------------------- 장단사 (rhythmist)

keep_time:
  class: dancer
  spec: rhythmist
  name: 장단 맞추기
  description:
    - 쌓아 둔 박자를 주변 아군에게 그대로 넘겨준다. 아군은 6초 동안 넘겨받은 박자만큼 주는 피해가 늘고 잠깐 빨라진다.
    - 넘겨준 박자는 자신에게서 사라진다.
  # 아군 박자 = 시전자 박자(조건 사다리). 출정가(강화 +15%, 8→10초)와 효과 id 가 달라 함께 받으면 합산된다.
  material: jukebox
  level: 30
  cost: [18, 17, 16, 15, 14]
  cooldown: [14, 13.5, 13, 12.5, 12]
  aim: self
  tags: [rhythm]
  on_cast:
    - {type: sound, sound: block.note_block.basedrum, volume: 1.0, pitch: 1.0, at: caster}
  actions:
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 1}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 2}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 3}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 4}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 5}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: haste, duration: 3}
    - {type: remove_status, target: self, effect: tempo}
    - {type: particles, particle: cherry_leaves, shape: ring, radius: 9.5, points: 40, y: 0.4}
    - {type: particles, particle: dust, color: mythic, size: 1.4, shape: ring, radius: 2, points: 16, y: 1.2}
    - {type: sound, sound: block.note_block.chime, volume: 1.0, pitch: 1.2}

rhythm_cheer:
  class: dancer
  spec: rhythmist
  name: 추임새
  description:
    - 장단 사이에 소리를 넣어 주변 아군의 흥을 돋운다. 아군은 공명력을 되찾고 모두 잠깐 빨라진다.
    - 박자가 셋 이상이면 공명력을 더 많이 되찾는다.
  # 순풍가(아군 하나, 공명력 8%)와 달리 주변 아군 전부에게 적게 준다. 시전자 자신은 공명력을 받지 않는다.
  material: music_disc_13
  level: 45
  cost: [16, 15, 15, 14, 13]
  cooldown: [18, 17.5, 17, 16.5, 16]
  aim: self
  tags: [rhythm]
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: block.note_block.cow_bell, volume: 1.0, pitch: 1.4, at: caster}
  actions:
    - {type: mana, area: {radius: 12, at: caster, include_self: false}, percent: {base: 0.04, per_rank: 0.004}}
    - {type: mana, area: {radius: 12, at: caster, include_self: false}, percent: {base: 0.03, per_rank: 0.003}, when: {status: tempo, of: caster, min_stacks: 3}}
    - {type: status, area: {radius: 12, at: caster}, who: allies, effect: haste, duration: 4}
    - {type: particles, particle: cherry_leaves, shape: burst, count: 30, spread: 2.5, y: 1.5}
    - {type: particles, particle: dust, color: mp, size: 1.2, shape: ring, radius: 11.5, points: 44, y: 0.3}
    - {type: sound, sound: block.note_block.basedrum, volume: 1.0, pitch: 1.4}

onrush:
  class: dancer
  spec: rhythmist
  name: 한달음
  description:
    - 지정한 곳으로 한달음에 뛰어든다. 내려선 곳 둘레의 아군에게 보호막을 씌우고 4초 동안 단단하게 한다.
    - 내려서며 가까운 적을 베고 느려지게 한다. 박자가 쌓여 있을수록 보호막이 두껍다. 박자는 쓰지 않는다.
  # 철선은 근접 계열이다. 내려서며 밀어내면 다음 베기가 닿지 않으므로(바람날 문제와 같다) 밀지 않고 벤다.
  material: elytra
  level: 60
  cost: [28, 27, 26, 25, 24]
  cooldown: [20, 19, 18, 17, 16]
  aim: ground
  range: 16
  tags: [rhythm]
  delivery:
    type: leap
    ticks: 14
    trail: {particle: cherry_leaves, count: 2, spread: 0.2, y: 0.5}
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: entity.breeze.slide, volume: 1.0, pitch: 1.0, at: caster}
  actions:
    - type: shield
      area: {radius: 6}
      coefficient: {base: 0.7, per_rank: 0.06}
      percent: {base: 0.045, per_rank: 0.005}
      duration: 5
      scale_by_stacks: {status: tempo, of: caster, per_stack: 0.1, max: 5}
      hit: {particle: cherry_leaves, count: 4}
    - {type: status, area: {radius: 6}, who: allies, effect: fortify, duration: 4}
    - type: damage
      area: {radius: 4}
      coefficient: {base: 1.8, per_rank: 0.15}
      hit: {particle: sweep_attack, count: 1}
    - {type: status, area: {radius: 4}, effect: chill, duration: 2}
    - {type: particles, particle: dust, color: mythic, size: 1.6, shape: ring, radius: 3.6, points: 26, y: 0.6}
    - {type: particles, particle: cherry_leaves, shape: ring, radius: 5.5, points: 30, y: 0.2}
    - {type: sound, sound: entity.player.attack.sweep, volume: 1.0, pitch: 1.1}
    - {type: sound, sound: entity.wind_charge.wind_burst, volume: 0.8, pitch: 1.2}
  by_weapon:
    twin_fans:
      # 떨어져서 돕는 계열: 피해 대신 보호막을 넓히고 적을 아군에게서 밀어낸다.
      description:
        - 지정한 곳으로 한달음에 뛰어든다. 내려선 곳 둘레의 아군에게 보호막을 씌우고 4초 동안 단단하게 한다.
        - 내려선 곳 가까이의 적은 밀려나고 느려진다. 박자가 쌓여 있을수록 보호막이 두껍다. 박자는 쓰지 않는다.
      actions:
        - type: shield
          area: {radius: 7}
          coefficient: {base: 0.8, per_rank: 0.07}
          percent: {base: 0.05, per_rank: 0.005}
          duration: 5
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.1, max: 5}
          hit: {particle: cherry_leaves, count: 4}
        - {type: status, area: {radius: 7}, who: allies, effect: fortify, duration: 4}
        - {type: knockback, area: {radius: 4}, strength: 0.8, vertical: 0.3}
        - {type: status, area: {radius: 4}, effect: chill, duration: 2}
        - {type: particles, particle: gust, shape: ring, radius: 3.5, points: 8, y: 0.6}
        - {type: particles, particle: dust, color: mythic, size: 1.6, shape: ring, radius: 6.5, points: 36, y: 0.2}
        - {type: sound, sound: entity.wind_charge.wind_burst, volume: 1.0, pitch: 1.0}

# ---------------------------------------------------------------- 궁극기

twelve_fans:
  class: dancer
  name: 열두 부채
  description:
    - 타종 의식 때 의장대 부채잡이 열둘이 종을 둘러싸던 것처럼, 부채 열두 장을 몸 둘레에 세워 3초 동안 돌린다. 둘레의 적은 계속 베인다.
    - 마지막에 부채가 한꺼번에 펼쳐지며 크게 베고, 아군에게 보호막을 씌운다. 그때 박자가 가득 차고 주변 아군도 박자를 둘 얻는다.
  # 끝에 박자 5 를 채워 대무·휘모리로 곧바로 이어 쓸 수 있게 한다. 박자를 쓰지 않는다.
  material: firework_rocket
  level: 50
  cost: [50, 48, 47, 45, 44]
  cooldown: [90, 87, 84, 81, 78]
  cast_time: 0.4
  aim: self
  tags: [ultimate]
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: block.note_block.chime, volume: 1.0, pitch: 0.6, at: caster}
    - {type: sound, sound: entity.breeze.wind_burst, volume: 0.8, pitch: 0.8, at: caster}
  actions:
    - type: show
      at: caster
      display: {model: fx/ult/guard_fan, material: paper, scale: 1.2, height: 1.2}
      ticks: 60
      end_scale: 1.6
      spin: 1080
      count: 12
      radius: 3.5
    - type: zone
      at: caster
      follow: true
      radius: 5
      duration: 3
      interval: 10
      limit: 1
      ring: {particle: dust, color: mythic, size: 1.2, y: 0.3}
      actions:
        - type: damage
          coefficient: {base: 0.5, per_rank: 0.04}
          hit: {particle: sweep_attack, count: 1}
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 3.5, points: 14, y: 1.2}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.6, pitch: 1.6}
    - type: delay
      ticks: 60
      actions:
        - type: damage
          area: {radius: 6, at: caster}
          coefficient: {base: 2.6, per_rank: 0.2}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.12, max: 5}
          hit: {particle: sweep_attack, count: 2}
        - type: shield
          area: {radius: 8, at: caster}
          coefficient: {base: 0.8, per_rank: 0.07}
          percent: {base: 0.04, per_rank: 0.005}
          duration: 6
          hit: {particle: cherry_leaves, count: 4}
        - {type: status, target: self, effect: tempo, stacks: 5}
        - {type: status, area: {radius: 8, at: caster, include_self: false}, who: allies, effect: tempo, stacks: 2, duration: 6}
        - {type: particles, particle: cherry_leaves, shape: sphere, radius: 5, points: 80, speed: 0.05, at: caster, y: 1.0}
        - {type: particles, particle: dust, color: mythic, size: 2.0, shape: ring, radius: 6, points: 44, at: caster, y: 0.2}
        - {type: sound, sound: entity.breeze.wind_burst, volume: 1.2, pitch: 1.2}
        - {type: sound, sound: block.note_block.chime, volume: 1.2, pitch: 1.6}
  by_weapon:
    twin_fans:
      description:
        - 타종 의식 때 의장대 부채잡이 열둘이 종을 둘러싸던 것처럼, 지정한 곳 둘레에 부채 열두 장을 세워 3초 동안 돌린다. 그 안의 적은 계속 베인다.
        - 마지막에 부채가 한꺼번에 펼쳐지며 크게 베고, 그곳 둘레의 아군에게 보호막을 씌운다. 그때 박자가 가득 차고 그곳 둘레의 아군도 박자를 둘 얻는다.
      aim: ground
      range: 14
      actions:
        - type: show
          display: {model: fx/ult/guard_fan, material: paper, scale: 1.2, height: 1.2}
          ticks: 60
          end_scale: 1.6
          spin: 1080
          count: 12
          radius: 3.5
        - type: zone
          radius: 5
          duration: 3
          interval: 10
          limit: 1
          ring: {particle: dust, color: mythic, size: 1.2, y: 0.3}
          actions:
            - type: damage
              coefficient: {base: 0.45, per_rank: 0.035}
              hit: {particle: sweep_attack, count: 1}
            - {type: particles, particle: cherry_leaves, shape: ring, radius: 3.5, points: 14, y: 1.2}
        - type: delay
          ticks: 60
          telegraph_radius: 6
          telegraph: {particle: dust, color: mythic, size: 1.4, y: 0.15}
          actions:
            - type: damage
              area: {radius: 6}
              coefficient: {base: 2.4, per_rank: 0.18}
              scale_by_stacks: {status: tempo, of: caster, per_stack: 0.12, max: 5}
              hit: {particle: sweep_attack, count: 2}
            - type: shield
              area: {radius: 8}
              coefficient: {base: 0.8, per_rank: 0.07}
              percent: {base: 0.04, per_rank: 0.005}
              duration: 6
              hit: {particle: cherry_leaves, count: 4}
            - {type: status, target: self, effect: tempo, stacks: 5}
            - {type: status, area: {radius: 8, include_self: false}, who: allies, effect: tempo, stacks: 2, duration: 6}
            - {type: particles, particle: cherry_leaves, shape: sphere, radius: 5, points: 80, speed: 0.05, y: 1.0}
            - {type: sound, sound: entity.breeze.wind_burst, volume: 1.2, pitch: 1.2}
```

---

## 4. `content/classes/classes.yml` 변경

`lasher`·`dancer` 에 `ultimate:` 를 넣고 `specs:` 블록을 아래로 바꾼다. 무기·장비·기본 스킬 키는 그대로 둔다.
결박자·벽력수·검무사·장단사의 전직 패시브 이름은 기존 것을 유지했고, 효과만 새 스킬에 맞춰 고쳤다.

- 결박자 "사슬 매듭": 광역 +15%, 묶인 적 +10%, 단일 대상 스킬 −10%. 광역 전문화가 단일 전문화보다 단일 피해가 낮아야 한다는
  밸런스 규칙(clazz.md §5)을 패시브에서 직접 맞춘다.
- 벽력수 "벼락 끝": 번개 +6%, 스킬 치명타 피해 +10%(기존 안 +12%/+15% 에서 낮춤, 100레벨 단일 과잉).
- 검무사 "되받는 칼날": 가림새·맞받기 +15%, 가림새 재사용 −10%, 박자가 있을 때 +8%.
- 장단사 "이어지는 장단": 순풍가·장단 마당 재사용 −15%, 대무 +10%, 주는 피해 −5%(지원 전문화).

```yaml
# content/classes/classes.yml — lasher·dancer 에 바꿀 부분만. 나머지 키(무기·장비·기본 스킬)는 그대로 둔다.
lasher:
  ultimate: first_crack
  specs:
    binder:
      name: 결박자
      role: 결박 · 끌어오기
      archetype: area
      description:
        - 덫을 깔고 기다리지 않는다. 직접 걸어서 끌어오고 한데 모은다.
        - 여럿을 한꺼번에 묶고, 묶인 무리를 한 번에 조인다.
      skills: [lashing_snare, tether, cinch]
      passive:
        name: 사슬 매듭
        description:
          - 광역 피해 +15%, 묶인 적에게 주는 피해 +10%.
          - 단일 대상 스킬 피해 -10%. 기본 공격이 적중하면 공명력 +3(0.4초에 한 번).
        effects:
          - type: trigger
            event: hit
            kinds: [basic]
            cooldown: 0.4
            outcome: {type: mana, per_rank: 3}
          - type: damage
            area: true
            per_rank: 0.15
          - type: damage
            when: {target_status: bind}
            per_rank: 0.10
          - type: damage
            kinds: [skill]
            area: false
            per_rank: -0.10
    thunderlash:
      name: 벽력수
      role: 벼락 · 치명
      archetype: single
      description:
        - 채찍 끝에 벼락을 실어 한 대상을 쪼갠다.
        - 감전을 쌓았다가 터뜨리고, 묶인 적을 끝으로 끝낸다.
      skills: [lightning_lash, shock_burst, finisher]
      passive:
        name: 벼락 끝
        description:
          - 번개 피해 +6%, 스킬 치명타 피해 +10%.
          - 기본 공격이 적중하면 공명력 +3(0.4초에 한 번).
        effects:
          - type: trigger
            event: hit
            kinds: [basic]
            cooldown: 0.4
            outcome: {type: mana, per_rank: 3}
          - type: stat
            stat: lightning_damage_percent
            per_rank: 0.06
          - type: crit_damage
            kinds: [skill]
            per_rank: 0.10

dancer:
  ultimate: twelve_fans
  specs:
    bladedancer:
      name: 검무사
      role: 근접 반격 · 바람 칼날
      archetype: single
      description:
        - 막아 낸 공격을 그대로 되돌려 벤다.
        - 쌓인 박자를 한꺼번에 피해로 바꾼다.
      skills: [gust_cut, counter_dance, gale_flurry]
      passive:
        name: 되받는 칼날
        description:
          - 가림새·맞받기 피해 +15%, 가림새 재사용 대기 -10%.
          - 박자가 있을 때 주는 피해 +8%.
        effects:
          - type: skill_power
            skills: [deflect, counter_dance]
            per_rank: 0.15
          - type: cooldown
            skills: [deflect]
            per_rank: 0.10
          - type: damage
            when: {self_status: tempo}
            per_rank: 0.08
    rhythmist:
      name: 장단사
      role: 박자 · 신속 · 공명력
      archetype: support
      description:
        - 자신의 박자를 파티 전체에 나눠 준다.
        - 치유 대신 발걸음과 공명력, 보호막으로 파티를 받쳐 싸움을 빨리 끝낸다.
      skills: [keep_time, rhythm_cheer, onrush]
      passive:
        name: 이어지는 장단
        description:
          - 순풍가·장단 마당 재사용 대기 -15%, 대무 보호막·피해 +10%.
          - 주는 피해 -5%.
        effects:
          - type: cooldown
            skills: [gale_verse, rhythm_circle]
            per_rank: 0.15
          - type: skill_power
            skills: [grand_finale]
            per_rank: 0.10
          - type: damage
            per_rank: -0.05
```

---

## 5. 기본 스킬 조정

### B1. 바람날(철선) 밀어내기 제거 — 알려진 문제

철선 기본 공격은 3.8칸 부채꼴이고 실제로 붙어 싸우는 거리는 2.6칸 안팎이다. 바람날(4.5칸 부채꼴)이 맞은 적을 0.35 밀어내면
다음 기본 공격과 연타가 닿지 않는다. **전문화 스킬로는 고칠 수 없다**: 바람날은 1레벨 스킬이라 두 전문화 모두, 전직 전에도
쓴다. 그래서 기본 스킬에서 밀어내기를 뺀다. 밀어내기가 빠지면 실제 피해가 오르므로 계수를 1.3 → 1.2 로 조금 낮춘다.
전문화 키트의 철선 근접 스킬에도 밀어내기를 넣지 않았다(한달음 철선판은 밀지 않고 벤다). 쌍선은 떨어져서 싸우므로
한달음 쌍선판만 밀어낸다.

`content/skills/dancer.yml` `wind_blade` 의 철선(기본값) 부분:

```yaml
wind_blade:
  description:
    - 철선을 활짝 펴며 앞쪽을 넓게 쳐 낸다.
  actions:
    - type: damage
      area: {shape: cone, radius: 4.5, angle: 140}
      coefficient: {base: 1.2, per_rank: 0.13}
      hit: {particle: sweep_attack, count: 1}
    - {type: particles, particle: dust, color: mythic, size: 1.2, shape: arc, radius: 3.8, angle: 140, points: 24, y: 1.0}
    - {type: particles, particle: small_gust, shape: arc, radius: 3.0, angle: 140, points: 5, y: 1.0}
```

(삭제: `- {type: knockback, area: {shape: cone, radius: 4.5, angle: 140}, strength: 0.35, vertical: 0.1}` 와 설명 둘째 줄
"맞은 적은 조금 밀려난다.". `name`·`material`·`cost`·`cooldown`·`on_cast`·`by_weapon` 은 그대로.)

### B2·B3. 박자 중첩당 +3% → +2%, 철선 기본 공격 0.45 → 0.37 — T1 과 같이 넣을 때만

지금 시뮬레이터는 박자를 세지 않는다. T1(§9)로 박자와 가림새 반격을 세면 선무사 10레벨 단일이 다른 직업 평균의 +26% 가 된다
(전문화·특성과 무관한 기본 키트 문제). 기본 공격이 10레벨 단일 피해의 56% 라서 두 곳을 같이 낮춘다.

```yaml
# content/status_effects/status_effects.yml
tempo:
  magnitude: 0.02          # 0.03 → 0.02. 5중첩 +10%
```

```yaml
# content/classes/classes.yml  dancer.weapons.war_fan.swing
swing:
  coefficient: 0.37        # 0.45 → 0.37
```

B2 를 넣으면 신규 문서 §5 박자 규칙의 "중첩당 주는 피해 +3%" 도 +2% 로 고친다. 상태 설명 문구(`combat.yml` 의
`tempo.desc`)는 `<value>` 를 쓰므로 고칠 것이 없다.
T1 을 넣지 않는다면 B2·B3 도 넣지 않는다(지금 시뮬레이터에서는 오히려 선무사가 −23% 로 떨어진다, §8.3).

---

## 6. 가장 가까운 기존 스킬과 다른 점

| 새 스킬 | 가장 가까운 기존 스킬 | 다른 점 |
|---|---|---|
| 옭아매기 (결박자 30) | 포박 사슬(심판관 45), 휘감기(기본) | 포박 사슬은 대상 하나에 사슬이 옮겨 가는 연쇄, 휘감기는 줄 위 하나. 옭아매기는 7칸 부채꼴로 다섯을 **동시에** 묶는다. 사슬낫판은 끌어온 뒤 묶고 출혈을 건다 |
| 목줄 걸기 (결박자 45) | 가두리(기본), 특이점(비전술사 궁극) | 둘 다 땅에 고정된다. 목줄은 장판이 **적 하나에 붙어 다닌다**(`zone at: primary, follow`). 그 적을 움직이게 두면 무리가 따라 끌려 다닌다 |
| 조이기 (결박자 60) | 땅 뒤집기(파쇄자 60), 가두리 | 지면 지연 광역은 같지만 피해의 절반 이상이 **묶인 적에게만** 들어가고 결박을 끊으며 약화를 건다. 묶지 않고 쓰면 약하다 |
| 번개 채찍질 (벽력수 30) | 저격(저격수 30), 화염 파도(원소술사 30) | 저격은 거리 무관 한 발, 화염 파도는 줄 광역. 번개 채찍질은 줄 맨 앞 하나만 맞고 **8칸 밖이면 끝에서 한 번 더** 떨어진다. 감전을 건다 |
| 벼락 터뜨리기 (벽력수 45) | 없음(감전을 소모하는 스킬이 아직 없다). 가까운 것은 힘줄 끊기(저격수 45) | 감전 3중첩은 파티 전체 피해 +24% 다. 터뜨리면 내 한 방이 2.8배가 되지만 파티 몫이 사라진다. 혼자일 때와 파티일 때 쓰는 법이 다르다 |
| 끝내기 (벽력수 60) | 처형 사격(저격수 60) | 처형 사격은 체력 조건. 끝내기는 **거리 조건**: 4.5–7.5칸 밖이면 빗나간다. 결박을 깨면 더 세다(사슬낫판은 끌어와서 치는 대신 계수가 낮다) |
| 금 가는 소리 (파공자 궁극) | 장대비(추적자 궁극), 거인의 대검(선봉 궁극) | 16칸 줄 + 끝 구간 가산 + 0.8초 뒤 묶인 적만 다시 때리는 메아리. 묶고 바로 깨는 파공자 리듬을 궁극기 하나에 담았다. 사슬낫판은 9칸을 끌어모아 두 번 벤다 |
| 바람 가르기 (검무사 30) | 화염 파도(원소술사 30) | 줄 광역 모양은 같지만 최대 셋, 박자를 **보기만** 하고(중첩당 +10%) 쓰지 않는다. 쌍선판은 셋을 꿰뚫고 되돌아온다 |
| 맞받기 (검무사 45) | 가림새(기본), 응징(수호자 60) | 가림새는 1.2초·80% 감소·반격 1회·기절. 맞받기는 2초·55%·반격 **3회**·기절 없음·반격마다 박자. 응징은 받은 피해를 돌려주는 패시브형 반사, 맞받기는 맞을 때마다 앞을 벤다 |
| 휘모리 (검무사 60) | 대무(기본) | 대무는 광역 + 보호막, 박자 +20%/중첩. 휘모리는 0.7초 동안 적 하나에 네 번, 박자 +20%/중첩. **같은 박자를 둘 중 하나에만 쓴다** |
| 장단 맞추기 (장단사 30) | 출정가(찬송사 30) | 출정가는 정해진 강화를 건다. 장단 맞추기는 **내가 쌓은 박자 수만큼** 넘겨주고 나는 0이 된다. 효과 id 가 달라 함께 받으면 합산된다 |
| 추임새 (장단사 45) | 순풍가(기본) | 순풍가는 아군 하나에게 공명력 8%. 추임새는 둘레 아군 **전부**에게 4–5%(박자 3 이상이면 +3%), 신속. 자신은 받지 않는다 |
| 한달음 (장단사 60) | 도약 강타(선봉 기본), 방패벽(수호자 45) | 도약 강타는 피해·기절, 방패벽은 제자리 방어. 한달음은 16칸 뛰어들어 내려선 곳의 아군에게 보호막·견고, 박자로 보호막이 두꺼워진다 |
| 열두 부채 (선무사 궁극) | 하늘 종(찬송사 궁극), 대무 | 3초 동안 몸 둘레(쌍선은 지정한 곳)를 돌며 베다가 끝에 펼쳐 친다. 끝나면 **박자 5 를 채워** 휘모리·대무로 바로 잇게 한다. 아군에게 박자 2 |

---

## 7. 특성 트리

배치는 기존 네 직업과 같은 칸 규칙을 쓴다(1·3·5·7단 열 0·2·4, 2·4·6·8단 열 1·3, 9단 열 0·4, 10단 열 1·3, 전문화 3단 × 열 0·1).
단 해금 점수는 직업 [0,2,5,8,12,16,21,26,32,38], 전문화 [0,3,6].

### 7.1 파공자 배치

| 단 | 열 0 | 열 1 | 열 2 | 열 3 | 열 4 |
|---|---|---|---|---|---|
| 1 | 손목 힘(5) | | 마부의 몸(3) | | 긴 숨(3) |
| 2 | | 터뜨리는 요령(3) | | 빨리 감기(3) | |
| 3 | 끝으로 쳐(5) | | 단단한 매듭(3) | | 물러설 줄 아는 발(3) |
| 4 | | 감 잡기(3) | | 쉬지 않는 손(3) | |
| 5 | 쩍 소리(3) | | 놓아주지 않기(1) | | 헛손질 줄이기(3) |
| 6 | | 무거운 끝(5) | | 겹가죽(3) | |
| 7 | 바짝 붙어서(3) | | 넓게 퍼지는 소리(3) | | 물 한 모금(2) |
| 8 | | 굳은살(5) | | 더 큰 금(3) | |
| 9 | 틈 보기(3) | | | | 손에 익은 순서(3) |
| 10 | | 거리 재기(1) | | 꼼짝 마(1) | |

결박자: 사슬 다루기(3) · 넓은 고리(3) / 매듭 손질(3) · 묶인 무리(2) / 바짝 당기기(1) · 한 줄에 엮기(1)
벽력수: 벼락 길들이기(3) · 저린 살(3) / 짧은 틈(3) · 숨통 끊기(2) / 한 번 더(1) · 묶인 급소(1)
시너지: 묶고 깨기(휘감기+파열음) · 그물질(낚아채기+가두리) · 번개 뒤 천둥(파공+벽력)

무기 선택을 넓히는 칸: "끝으로 쳐"·"쩍 소리"·"거리 재기"는 채찍 끝(4.5칸 밖), "바짝 붙어서"는 사슬낫 거리(3.5칸 안)를 민다.
같은 단에서 고르게 두어 사슬낫을 든 사람이 버리는 점수가 없게 했다.

### 7.2 선무사 배치

| 단 | 열 0 | 열 1 | 열 2 | 열 3 | 열 4 |
|---|---|---|---|---|---|
| 1 | 손끝(5) | | 버티는 허리(3) | | 들숨 날숨(3) |
| 2 | | 바람 다루기(3) | | 가벼운 디딤(3) | |
| 3 | 흥(5) | | 찬 바람결(3) | | 흘려보내기(3) |
| 4 | | 장단 타기(3) | | 꽃바람(3) | |
| 5 | 빠른 발(3) | | 되돌려 치기(1) | | 아껴 추기(3) |
| 6 | | 부채질(5) | | 겹비단(3) | |
| 7 | 다음 상대(2) | | 휘도는 바람(3) | | 땀 닦기(2) |
| 8 | | 몸에 붙은 춤(5) | | 열두 폭(3) | |
| 9 | 빈틈(3) | | | | 쉬지 않는 춤(3) |
| 10 | | 마지막 장(1) | | 날랜 몸(1) | |

검무사: 칼춤 익히기(3) · 부채 날(3) / 자세 바꾸기(3) · 흔들린 상대(2) / 받고 몰아치기(1) · 칼끝(1)
장단사: 감싸기(3) · 제자리 지키기(3) / 장단 잇기(3) · 가벼운 목청(2) / 먼저 가 있기(1) · 남은 가락(1)
시너지: 디디고 베기(디딤새+바람날) · 막고 마무리(가림새+대무) · 마당에 부는 바람(순풍가+장단 마당)

### 7.3 `content/talents/lasher.yml` (새 파일)

```yaml
# 파공자 특성. 형식: docs/modules/clazz.md § 특성
# 직업 트리 24개(10단), 전문화별 6개(3단), 시너지(배운 스킬 조합으로 자동 활성).
# 4.5칸 = 채찍 끝 구간이 시작하는 거리. 거리 조건(min_distance)으로 끝 타격을 표현한다.

lsh_steady_wrist:
  class: lasher
  name: 손목 힘
  flavor: 채찍은 팔이 아니라 손목으로 터뜨린다.
  category: offense
  tier: 1
  column: 0
  max_rank: 5
  effects:
    - type: damage
      per_rank: 0.025

lsh_drover_hide:
  class: lasher
  name: 마부의 몸
  flavor: 모래바람 속에서 짐승을 몰던 몸은 쉽게 지치지 않는다.
  category: defense
  tier: 1
  column: 2
  max_rank: 3
  effects:
    - type: stat
      stat: health_percent
      per_rank: 0.03

lsh_long_breath:
  class: lasher
  name: 긴 숨
  flavor: 휘두르고 거두는 사이에 숨을 고른다.
  category: utility
  tier: 1
  column: 4
  max_rank: 3
  effects:
    - type: stat
      stat: mana_regen
      per_rank: 0.4

lsh_crack_lore:
  class: lasher
  name: 터뜨리는 요령
  flavor: 소리가 클수록 놈들이 더 크게 움찔한다.
  category: offense
  tier: 2
  column: 1
  max_rank: 3
  requires: {lsh_steady_wrist: 2}
  effects:
    - type: skill_power
      skills: [air_crack, shatter_echo]
      per_rank: 0.06

lsh_quick_coil:
  class: lasher
  name: 빨리 감기
  flavor: 던진 채찍을 감아 들이는 손이 빨라진다.
  category: utility
  tier: 2
  column: 3
  max_rank: 3
  effects:
    - type: cooldown
      skills: [binding_lash, snapback]
      per_rank: 0.06

lsh_far_end:
  class: lasher
  name: 끝으로 쳐
  flavor: 가운데로 치면 빨랫줄이다. 끝으로 쳐야 소리가 난다.
  category: offense
  tier: 3
  column: 0
  max_rank: 5
  effects:
    - type: damage
      when: {min_distance: 4.5}
      per_rank: 0.02

lsh_tight_knot:
  class: lasher
  name: 단단한 매듭
  flavor: 묶인 놈은 피할 데가 없다.
  category: mastery
  tier: 3
  column: 2
  max_rank: 3
  requires: {lsh_crack_lore: 1}
  effects:
    - type: damage
      when: {target_status: bind}
      per_rank: 0.04

lsh_wary_step:
  class: lasher
  name: 물러설 줄 아는 발
  flavor: 붙으면 진다는 걸 몸이 먼저 안다.
  category: defense
  tier: 3
  column: 4
  max_rank: 3
  requires: {lsh_drover_hide: 2}
  effects:
    - type: damage_taken
      per_rank: 0.03

lsh_tip_feel:
  class: lasher
  name: 감 잡기
  flavor: 끝이 제대로 걸리는 감이 오면 숨이 돌아온다.
  category: utility
  tier: 4
  column: 1
  max_rank: 3
  effects:
    - type: trigger
      event: crit
      kinds: [basic]
      cooldown: 0.5
      outcome: {type: mana, per_rank: 1.5}

lsh_flurry_lore:
  class: lasher
  name: 쉬지 않는 손
  flavor: 한 번 휘두르기 시작하면 멈출 생각을 안 한다.
  category: offense
  tier: 4
  column: 3
  max_rank: 3
  effects:
    - type: skill_power
      skills: [lash_flurry, thunderclap]
      per_rank: 0.07

lsh_crack_bite:
  class: lasher
  name: 쩍 소리
  flavor: 끝에 걸린 치명타는 소리부터 다르다.
  category: offense
  tier: 5
  column: 0
  max_rank: 3
  requires: {lsh_far_end: 3}
  effects:
    - type: crit_damage
      when: {min_distance: 4.5}
      per_rank: 0.06

lsh_no_letting_go:
  class: lasher
  name: 놓아주지 않기
  flavor: 매듭을 끊자마자 다음 매듭을 짓는다.
  category: keystone
  tier: 5
  column: 2
  max_rank: 1
  requires: {lsh_tight_knot: 2}
  effects:
    - type: trigger
      event: hit
      skills: [shatter_echo]
      when: {target_status: bind}
      cooldown: 1
      outcome: {type: refund, skills: [binding_lash], per_rank: 3}

lsh_thrift:
  class: lasher
  name: 헛손질 줄이기
  flavor: 맞을 것만 친다.
  category: utility
  tier: 5
  column: 4
  max_rank: 3
  effects:
    - type: cost
      per_rank: 0.05

lsh_heavy_lash:
  class: lasher
  name: 무거운 끝
  flavor: 끝에 납추를 달았다. 손목은 더 아프고 놈들은 더 아프다.
  category: offense
  tier: 6
  column: 1
  max_rank: 5
  requires: {lsh_tip_feel: 1}
  effects:
    - type: damage
      kinds: [basic]
      per_rank: 0.05

lsh_hide_patch:
  class: lasher
  name: 겹가죽
  flavor: 상단 호위는 갑옷 대신 짐승 가죽을 겹쳐 입는다.
  category: defense
  tier: 6
  column: 3
  max_rank: 3
  effects:
    - type: stat
      stat: armor
      per_rank: 20

lsh_close_work:
  class: lasher
  name: 바짝 붙어서
  flavor: 멀리서 걸고 가까이서 끊는다. 도르카 반장이 늘 하는 말이다.
  category: mastery
  tier: 7
  column: 0
  max_rank: 3
  effects:
    - type: damage
      when: {max_distance: 3.5}
      per_rank: 0.04

lsh_wide_crack:
  class: lasher
  name: 넓게 퍼지는 소리
  flavor: 소리는 한 놈만 골라 듣지 않는다.
  category: offense
  tier: 7
  column: 2
  max_rank: 3
  effects:
    - type: damage
      area: true
      per_rank: 0.04

lsh_caravan_rest:
  class: lasher
  name: 물 한 모금
  flavor: 한 무리를 쫓아내면 물 한 모금 마실 틈이 생긴다.
  category: defense
  tier: 7
  column: 4
  max_rank: 2
  requires: {lsh_hide_patch: 2}
  effects:
    - type: trigger
      event: kill
      outcome: {type: heal, per_rank: 0.03}

lsh_practiced:
  class: lasher
  name: 굳은살
  flavor: 손바닥 굳은살만큼 기술이 손에 붙는다.
  category: offense
  tier: 8
  column: 1
  max_rank: 5
  effects:
    - type: stat
      stat: skill_damage_percent
      per_rank: 0.03

lsh_great_crack:
  class: lasher
  name: 더 큰 금
  flavor: 금 가는 소리가 더 멀리, 더 자주 난다.
  category: mastery
  tier: 8
  column: 3
  max_rank: 3
  effects:
    - type: skill_power
      skills: [first_crack]
      per_rank: 0.08
    - type: cooldown
      skills: [first_crack]
      per_rank: 0.05

lsh_sharp_eye:
  class: lasher
  name: 틈 보기
  flavor: 기술이 들어갈 틈을 끝까지 본다.
  category: offense
  tier: 9
  column: 0
  max_rank: 3
  requires: {lsh_practiced: 2}
  effects:
    - type: crit_damage
      kinds: [skill]
      per_rank: 0.08

lsh_rhythm:
  class: lasher
  name: 손에 익은 순서
  flavor: 묶고, 치고, 물러서는 순서가 몸에 붙었다.
  category: utility
  tier: 9
  column: 4
  max_rank: 3
  effects:
    - type: cooldown
      per_rank: 0.03

lsh_keep_distance:
  class: lasher
  name: 거리 재기
  flavor: 채찍 길이만큼 떨어져 있으면 맞을 일도 줄어든다.
  category: keystone
  tier: 10
  column: 1
  max_rank: 1
  effects:
    - type: damage_taken
      when: {min_distance: 4.5}
      per_rank: 0.15

lsh_dead_still:
  class: lasher
  name: 꼼짝 마
  flavor: 묶인 놈한테 들어간 기술은 빠짐없이 급소에 꽂힌다.
  category: keystone
  tier: 10
  column: 3
  max_rank: 1
  requires: {lsh_sharp_eye: 1}
  effects:
    - type: damage
      kinds: [skill]
      when: {target_status: bind}
      per_rank: 0.15

# ---------------------------------------------------------------- 결박자

bnd_chain_lore:
  class: lasher
  spec: binder
  name: 사슬 다루기
  flavor: 사슬은 채찍보다 무겁지만 한 번 감기면 풀리지 않는다.
  category: offense
  tier: 1
  column: 0
  max_rank: 3
  effects:
    - type: skill_power
      tags: [chain]
      per_rank: 0.06

bnd_wide_loop:
  class: lasher
  spec: binder
  name: 넓은 고리
  flavor: 고리를 크게 던질수록 많이 걸린다.
  category: offense
  tier: 1
  column: 1
  max_rank: 3
  effects:
    - type: damage
      area: true
      per_rank: 0.04

bnd_knot_care:
  class: lasher
  spec: binder
  name: 매듭 손질
  flavor: 쉴 때마다 끈과 사슬을 다시 감아 둔다.
  category: utility
  tier: 2
  column: 0
  max_rank: 3
  effects:
    - type: cooldown
      skills: [binding_lash, hook_and_reel]
      per_rank: 0.06

bnd_tied_herd:
  class: lasher
  spec: binder
  name: 묶인 무리
  flavor: 한데 묶인 놈들은 한꺼번에 맞는다.
  category: mastery
  tier: 2
  column: 1
  max_rank: 2
  effects:
    - type: damage
      area: true
      when: {target_status: bind}
      per_rank: 0.05

bnd_pull_tight:
  class: lasher
  spec: binder
  name: 바짝 당기기
  flavor: 감자마자 조일 준비가 끝나 있다.
  category: keystone
  tier: 3
  column: 0
  max_rank: 1
  requires: {bnd_knot_care: 2}
  effects:
    - type: trigger
      event: hit
      skills: [lashing_snare]
      cooldown: 1
      outcome: {type: refund, skills: [cinch], per_rank: 3}

bnd_one_rope:
  class: lasher
  spec: binder
  name: 한 줄에 엮기
  flavor: 줄 하나에 몇 놈이 엮였든 한 번에 조인다.
  category: keystone
  tier: 3
  column: 1
  max_rank: 1
  requires: {bnd_tied_herd: 1}
  effects:
    - type: damage
      skills: [cinch]
      when: {target_status: bind}
      per_rank: 0.3

# ---------------------------------------------------------------- 벽력수

thl_thunder_lore:
  class: lasher
  spec: thunderlash
  name: 벼락 길들이기
  flavor: 채찍 끝에 벼락을 붙잡아 두는 요령이 붙는다.
  category: offense
  tier: 1
  column: 0
  max_rank: 3
  effects:
    - type: skill_power
      tags: [crack]
      per_rank: 0.06

thl_buzzing_flesh:
  class: lasher
  spec: thunderlash
  name: 저린 살
  flavor: 두 번 넘게 감전된 놈은 살이 떨려 제대로 막지 못한다.
  category: offense
  tier: 1
  column: 1
  max_rank: 3
  effects:
    - type: damage
      when: {target_status: shock, target_stacks: 2}
      per_rank: 0.03

thl_quick_arc:
  class: lasher
  spec: thunderlash
  name: 짧은 틈
  flavor: 번개를 다시 감는 데 걸리는 시간이 짧아진다.
  category: utility
  tier: 2
  column: 0
  max_rank: 3
  effects:
    - type: cooldown
      skills: [lightning_lash, shock_burst]
      per_rank: 0.06

thl_last_word:
  class: lasher
  spec: thunderlash
  name: 숨통 끊기
  flavor: 다 쓰러져 가는 놈에게 끝내기는 사정을 두지 않는다.
  category: mastery
  tier: 2
  column: 1
  max_rank: 2
  effects:
    - type: damage
      skills: [finisher]
      when: {target_health_below: 0.35}
      per_rank: 0.15

thl_second_strike:
  class: lasher
  spec: thunderlash
  name: 한 번 더
  flavor: 벼락이 떨어지면 손이 먼저 다음 채찍을 든다.
  category: keystone
  tier: 3
  column: 0
  max_rank: 1
  requires: {thl_quick_arc: 2}
  effects:
    - type: trigger
      event: hit
      skills: [lightning_lash]
      chance: 0.3
      cooldown: 1
      outcome: {type: refund, skills: [air_crack], per_rank: 3}

thl_bound_vitals:
  class: lasher
  spec: thunderlash
  name: 묶인 급소
  flavor: 움직이지 못하는 놈의 급소는 훤히 보인다.
  category: keystone
  tier: 3
  column: 1
  max_rank: 1
  requires: {thl_last_word: 1}
  effects:
    - type: crit_damage
      when: {target_status: bind}
      per_rank: 0.3

# ---------------------------------------------------------------- 시너지

syn_lsh_bind_shatter:
  class: lasher
  synergy: true
  name: 묶고 깨기
  flavor: 휘감아 둔 매듭을 파열음으로 끊으면 소리가 두 배로 난다.
  category: synergy
  tier: 1
  column: 0
  skills: [binding_lash, shatter_echo]
  effects:
    - type: damage
      skills: [shatter_echo]
      when: {target_status: bind}
      per_rank: 0.25

syn_lsh_hook_cage:
  class: lasher
  synergy: true
  name: 그물질
  flavor: 낚아채 모은 자리에 가두리를 치면 다음 그물이 빨리 준비된다.
  category: synergy
  tier: 1
  column: 2
  skills: [hook_and_reel, sonic_cage]
  effects:
    - type: cooldown
      skills: [hook_and_reel]
      per_rank: 0.15

syn_lsh_crack_thunder:
  class: lasher
  synergy: true
  name: 번개 뒤 천둥
  flavor: 파공으로 감전시킨 적에게 벽력이 더 크게 울린다.
  category: synergy
  tier: 1
  column: 4
  skills: [air_crack, thunderclap]
  effects:
    - type: damage
      skills: [thunderclap]
      when: {target_status: shock}
      per_rank: 0.2
```

### 7.4 `content/talents/dancer.yml` (새 파일)

```yaml
# 선무사 특성. 형식: docs/modules/clazz.md § 특성
# 직업 트리 24개(10단), 전문화별 6개(3단), 시너지(배운 스킬 조합으로 자동 활성).
# 박자(tempo)는 상태이상이라 self_status: tempo 로 "박자가 하나라도 있을 때"를 조건으로 쓴다.
# 직업 트리 특성은 박자를 직접 주지 않는다(다른 동작을 이어야 쌓인다는 규칙이 무너진다).
# 예외는 장단사 "남은 가락" 하나: 대무가 박자를 다 쓴 뒤에만 2중첩을 남긴다.

dnc_fingertips:
  class: dancer
  name: 손끝
  flavor: 부채 끝까지 힘이 닿아야 바람이 선다.
  category: offense
  tier: 1
  column: 0
  max_rank: 5
  effects:
    - type: damage
      per_rank: 0.02

dnc_steady_waist:
  class: dancer
  name: 버티는 허리
  flavor: 허리가 서야 몇 바퀴를 돌아도 쓰러지지 않는다.
  category: defense
  tier: 1
  column: 2
  max_rank: 3
  effects:
    - type: stat
      stat: health_percent
      per_rank: 0.03

dnc_deep_breath:
  class: dancer
  name: 들숨 날숨
  flavor: 동작 하나에 숨 하나. 숨이 고르면 손도 고르다.
  category: utility
  tier: 1
  column: 4
  max_rank: 3
  effects:
    - type: stat
      stat: mana_regen
      per_rank: 0.5

dnc_wind_lore:
  class: dancer
  name: 바람 다루기
  flavor: 부채를 펴는 각도만 바꿔도 바람 결이 달라진다.
  category: offense
  tier: 2
  column: 1
  max_rank: 3
  requires: {dnc_fingertips: 2}
  effects:
    - type: skill_power
      skills: [wind_blade, north_wind]
      per_rank: 0.06

dnc_light_step:
  class: dancer
  name: 가벼운 디딤
  flavor: 발을 떼는 순간이 짧아진다.
  category: utility
  tier: 2
  column: 3
  max_rank: 3
  effects:
    - type: cooldown
      skills: [fan_step]
      per_rank: 0.1

dnc_in_the_groove:
  class: dancer
  name: 흥
  flavor: 박자를 타기 시작하면 손이 저절로 빨라진다.
  category: offense
  tier: 3
  column: 0
  max_rank: 5
  effects:
    - type: damage
      when: {self_status: tempo}
      per_rank: 0.02

dnc_cold_draft:
  class: dancer
  name: 찬 바람결
  flavor: 얼어붙기 시작한 적은 부채 끝을 피하지 못한다.
  category: mastery
  tier: 3
  column: 2
  max_rank: 3
  requires: {dnc_wind_lore: 1}
  effects:
    - type: damage
      when: {target_status: chill}
      per_rank: 0.05

dnc_let_it_pass:
  class: dancer
  name: 흘려보내기
  flavor: 받아 내지 말고 흘려보내라. 노르만 영감이 늘 하던 말이다.
  category: defense
  tier: 3
  column: 4
  max_rank: 3
  requires: {dnc_steady_waist: 2}
  effects:
    - type: damage_taken
      per_rank: 0.03

dnc_riding_beat:
  class: dancer
  name: 장단 타기
  flavor: 박자를 타고 부채질하면 공명력이 조금씩 돌아온다.
  category: utility
  tier: 4
  column: 1
  max_rank: 3
  effects:
    - type: trigger
      event: hit
      kinds: [basic]
      when: {self_status: tempo}
      cooldown: 0.6
      outcome: {type: mana, per_rank: 1.5}

dnc_petal_lore:
  class: dancer
  name: 꽃바람
  flavor: 꽃잎이 많이 날릴수록 바람이 무거워진다.
  category: offense
  tier: 4
  column: 3
  max_rank: 3
  effects:
    - type: skill_power
      skills: [whirling_petals, rhythm_circle]
      per_rank: 0.07

dnc_quick_feet:
  class: dancer
  name: 빠른 발
  flavor: 발이 빠를 때 부채도 빠르다.
  category: offense
  tier: 5
  column: 0
  max_rank: 3
  requires: {dnc_in_the_groove: 3}
  effects:
    - type: damage
      when: {self_status: haste}
      per_rank: 0.04

dnc_turn_back:
  class: dancer
  name: 되돌려 치기
  flavor: 막아 낸 손이 그대로 바람날로 이어진다.
  category: keystone
  tier: 5
  column: 2
  max_rank: 1
  requires: {dnc_cold_draft: 2}
  effects:
    - type: trigger
      event: hit
      skills: [deflect]
      cooldown: 1
      outcome: {type: refund, skills: [wind_blade], per_rank: 3}

dnc_spare_breath:
  class: dancer
  name: 아껴 추기
  flavor: 큰 동작은 꼭 필요할 때만.
  category: utility
  tier: 5
  column: 4
  max_rank: 3
  effects:
    - type: cost
      per_rank: 0.05

dnc_fan_wrist:
  class: dancer
  name: 부채질
  flavor: 쉬는 박에도 부채는 쉬지 않는다.
  category: offense
  tier: 6
  column: 1
  max_rank: 5
  requires: {dnc_riding_beat: 1}
  effects:
    - type: damage
      kinds: [basic]
      per_rank: 0.05

dnc_layered_silk:
  class: dancer
  name: 겹비단
  flavor: 순례단 옷은 얇은 비단을 여러 겹 겹쳐 짓는다.
  category: defense
  tier: 6
  column: 3
  max_rank: 3
  effects:
    - type: stat
      stat: armor
      per_rank: 20

dnc_next_partner:
  class: dancer
  name: 다음 상대
  flavor: 하나가 쓰러지면 발은 벌써 다음 상대 앞에 있다.
  category: mastery
  tier: 7
  column: 0
  max_rank: 2
  effects:
    - type: trigger
      event: kill
      outcome: {type: refund, skills: [fan_step], per_rank: 2}

dnc_whirl:
  class: dancer
  name: 휘도는 바람
  flavor: 크게 돌수록 많이 벤다.
  category: offense
  tier: 7
  column: 2
  max_rank: 3
  effects:
    - type: damage
      area: true
      per_rank: 0.06

dnc_wipe_sweat:
  class: dancer
  name: 땀 닦기
  flavor: 한 판이 끝나면 숨을 돌리고 다시 선다.
  category: defense
  tier: 7
  column: 4
  max_rank: 2
  requires: {dnc_layered_silk: 2}
  effects:
    - type: trigger
      event: kill
      outcome: {type: heal, per_rank: 0.03}

dnc_practiced_dance:
  class: dancer
  name: 몸에 붙은 춤
  flavor: 순서를 생각하지 않아도 몸이 먼저 간다.
  category: offense
  tier: 8
  column: 1
  max_rank: 5
  effects:
    - type: stat
      stat: skill_damage_percent
      per_rank: 0.04

dnc_twelve_folds:
  class: dancer
  name: 열두 폭
  flavor: 열두 부채가 더 넓게 펼쳐지고 더 자주 선다.
  category: mastery
  tier: 8
  column: 3
  max_rank: 3
  effects:
    - type: skill_power
      skills: [twelve_fans]
      per_rank: 0.08
    - type: cooldown
      skills: [twelve_fans]
      per_rank: 0.05

dnc_open_gap:
  class: dancer
  name: 빈틈
  flavor: 상대가 박자를 놓치는 순간 부채 끝이 들어간다.
  category: offense
  tier: 9
  column: 0
  max_rank: 3
  requires: {dnc_practiced_dance: 2}
  effects:
    - type: crit_damage
      kinds: [skill]
      per_rank: 0.12

dnc_endless_dance:
  class: dancer
  name: 쉬지 않는 춤
  flavor: 한 동작이 끝나기 전에 다음 동작이 시작된다.
  category: utility
  tier: 9
  column: 4
  max_rank: 3
  effects:
    - type: cooldown
      per_rank: 0.03

dnc_last_movement:
  class: dancer
  name: 마지막 장
  flavor: 쌓아 온 장단은 대무 한 번에 다 쏟는다.
  category: keystone
  tier: 10
  column: 1
  max_rank: 1
  requires: {dnc_open_gap: 1}
  effects:
    - type: damage
      skills: [grand_finale]
      per_rank: 0.2

dnc_nimble:
  class: dancer
  name: 날랜 몸
  flavor: 빨라진 발은 맞을 자리에 머물지 않는다.
  category: keystone
  tier: 10
  column: 3
  max_rank: 1
  effects:
    - type: damage_taken
      when: {self_status: haste}
      per_rank: 0.15

# ---------------------------------------------------------------- 검무사

bld_blade_lore:
  class: dancer
  spec: bladedancer
  name: 칼춤 익히기
  flavor: 부채 날을 칼처럼 세우는 법을 몸에 익힌다.
  category: offense
  tier: 1
  column: 0
  max_rank: 3
  effects:
    - type: skill_power
      tags: [blade]
      per_rank: 0.06

bld_edge:
  class: dancer
  spec: bladedancer
  name: 부채 날
  flavor: 쇠부채 테두리를 숫돌에 간다.
  category: offense
  tier: 1
  column: 1
  max_rank: 3
  effects:
    - type: damage
      kinds: [basic]
      per_rank: 0.03

bld_shift_stance:
  class: dancer
  spec: bladedancer
  name: 자세 바꾸기
  flavor: 막는 자세에서 받는 자세로 넘어가는 틈이 줄어든다.
  category: utility
  tier: 2
  column: 0
  max_rank: 3
  effects:
    - type: cooldown
      skills: [deflect, counter_dance]
      per_rank: 0.06

bld_shaken:
  class: dancer
  spec: bladedancer
  name: 흔들린 상대
  flavor: 한 번 되받힌 상대는 다음 칼을 못 본다.
  category: mastery
  tier: 2
  column: 1
  max_rank: 2
  effects:
    - type: damage
      when: {target_status: weaken}
      per_rank: 0.05

bld_answer_back:
  class: dancer
  spec: bladedancer
  name: 받고 몰아치기
  flavor: 되받을 때마다 휘모리가 앞당겨진다.
  category: keystone
  tier: 3
  column: 0
  max_rank: 1
  requires: {bld_shift_stance: 2}
  effects:
    - type: trigger
      event: hit
      skills: [counter_dance]
      cooldown: 0.5
      outcome: {type: refund, skills: [gale_flurry], per_rank: 1.5}

bld_point:
  class: dancer
  spec: bladedancer
  name: 칼끝
  flavor: 박자를 실은 칼끝은 급소를 비켜 가지 않는다.
  category: keystone
  tier: 3
  column: 1
  max_rank: 1
  requires: {bld_shaken: 1}
  effects:
    - type: crit_damage
      skills: [gust_cut, gale_flurry]
      per_rank: 0.25

# ---------------------------------------------------------------- 장단사

rhy_embrace:
  class: dancer
  spec: rhythmist
  name: 감싸기
  flavor: 뛰어든 자리의 아군을 더 두껍게 감싼다.
  category: defense
  tier: 1
  column: 0
  max_rank: 3
  effects:
    - type: skill_power
      skills: [onrush, grand_finale]
      per_rank: 0.06

rhy_sure_feet:
  class: dancer
  spec: rhythmist
  name: 제자리 지키기
  flavor: 판 한가운데 서 있어도 흔들리지 않는다.
  category: defense
  tier: 1
  column: 1
  max_rank: 3
  effects:
    - type: damage_taken
      per_rank: 0.03

rhy_keep_going:
  class: dancer
  spec: rhythmist
  name: 장단 잇기
  flavor: 한 장단이 끝나기 전에 다음 장단을 꺼낸다.
  category: utility
  tier: 2
  column: 0
  max_rank: 3
  effects:
    - type: cooldown
      skills: [keep_time, rhythm_cheer]
      per_rank: 0.06

rhy_light_voice:
  class: dancer
  spec: rhythmist
  name: 가벼운 목청
  flavor: 소리는 멀리, 목은 편하게.
  category: utility
  tier: 2
  column: 1
  max_rank: 2
  effects:
    - type: cost
      per_rank: 0.05

rhy_first_in:
  class: dancer
  spec: rhythmist
  name: 먼저 가 있기
  flavor: 아군이 쓰러지기 전에 이미 그 옆에 서 있다.
  category: keystone
  tier: 3
  column: 0
  max_rank: 1
  requires: {rhy_keep_going: 2}
  effects:
    - type: cooldown
      skills: [onrush]
      per_rank: 0.25

rhy_lingering:
  class: dancer
  spec: rhythmist
  name: 남은 가락
  flavor: 대무가 끝나도 발밑에는 가락이 조금 남는다.
  category: keystone
  tier: 3
  column: 1
  max_rank: 1
  requires: {rhy_light_voice: 1}
  effects:
    - type: trigger
      event: hit
      skills: [grand_finale]
      cooldown: 2
      outcome: {type: apply, effect: tempo, duration: 6, stacks: 2, self: true}

# ---------------------------------------------------------------- 시너지

syn_dnc_step_blade:
  class: dancer
  synergy: true
  name: 디디고 베기
  flavor: 디딤새로 빨라진 발에서 나온 바람날은 더 깊다.
  category: synergy
  tier: 1
  column: 0
  skills: [fan_step, wind_blade]
  effects:
    - type: damage
      skills: [wind_blade]
      when: {self_status: haste}
      per_rank: 0.2

syn_dnc_guard_finale:
  class: dancer
  synergy: true
  name: 막고 마무리
  flavor: 가림새로 흔들어 놓은 상대에게 대무가 더 크게 들어간다.
  category: synergy
  tier: 1
  column: 2
  skills: [deflect, grand_finale]
  effects:
    - type: damage
      skills: [grand_finale]
      when: {target_status: weaken}
      per_rank: 0.2

syn_dnc_wind_circle:
  class: dancer
  synergy: true
  name: 마당에 부는 바람
  flavor: 마당을 깔아 둔 동안 순풍가가 빨리 돌아온다.
  category: synergy
  tier: 1
  column: 4
  skills: [gale_verse, rhythm_circle]
  effects:
    - type: cooldown
      skills: [gale_verse]
      per_rank: 0.15
```

---

## 8. 밸런스

### 8.1 계수 / 초 (5랭크, 대상 하나 기준)

`계수 합 ÷ 재사용 대기`. 결박·박자·감전 조건부 값은 따로 적었다. 비교 대상은 같은 레벨 칸의 기존 전문화 스킬과 궁극기.

| 레벨 | 새 스킬 | 계수/초 | 비교(기존) |
|---|---|---|---|
| 30 | 옭아매기 (광역 ≤5, 결박 1.5초) | 0.34 × 대상 수 | 화염 파도 0.40(광역), 파쇄 강타 0.43 |
| 30 | 번개 채찍질 | 0.31, 끝 구간 0.51 | 저격 0.69, 판결 0.44 |
| 30 | 바람 가르기 (≤3) | 0.45, 박자 5 에서 0.68 | 시곗바늘 1.15(4초, 단일), 화염 파도 0.40 |
| 30 | 장단 맞추기 | 피해 없음. 아군에게 박자 n(n×2%) 6초 + 신속 3초 | 출정가: 강화 +15% |
| 45 | 목줄 걸기 | 0.39, 묶이면 0.58. 둘레 대상마다 +0.25(+0.20) | 지진 0.55(광역), 힘줄 끊기 0.74 |
| 45 | 벼락 터뜨리기 | 감전 0: 0.17 / 3: 0.47 / 3+묶임: 0.65. 둘레 대상 0.17(감전 3) | 힘줄 끊기 0.74 |
| 45 | 맞받기 | 반격 1·2·3회: 0.20·0.40·0.60, 2초 55% 감소 | 방패벽(방어), 가림새 |
| 45 | 추임새 | 피해 없음. 둘레 아군 공명력 5.6%(박자≥3 이면 +4.2%), 신속 4초 | 성역(치유) |
| 50 | 금 가는 소리 | 줄 4.0 + 메아리 2.4(묶인 적) = 6.4, 끝 구간 +3.4 → 9.8 (78초) | 장대비 ~8.4, 특이점 8.0, 거인의 대검 7.5, 하늘 종 6.8 |
| 50 | 열두 부채 | 장판 3.96 + 마무리 3.4×(1+0.12×박자) → 박자 3 에서 8.6 (78초) | 같은 칸 |
| 60 | 조이기 | 0.23, 묶이면 0.47 (대상마다) | 땅 뒤집기, 폭풍 소환(광역) |
| 60 | 끝내기 | 0.40, 묶이면 0.58. 4.5–7.5칸 밖이면 0 | 처형 사격 0.62, 시간 붕괴 0.53, 최후 선고 0.38 |
| 60 | 휘모리 | 박자 0: 0.42 / 3: 0.67 / 5: 0.83 | 처형 사격 0.62, 응징 0.49 |
| 60 | 한달음 | 0.15 + 보호막(둘레 아군) + 견고 4초 | 대합창(치유) |

읽는 법
- 단일 스킬은 조건이 맞을 때 기존 단일 스킬(0.5–0.75)에 닿고, 조건이 없으면 그 아래다. 조건(결박·끝 구간·박자)을 맞추는 게
  두 직업의 실력 차이다.
- 휘모리 박자 5(0.83)는 처형 사격보다 높다. 대신 박자를 전부 써서 그 뒤 몇 초 동안 박자 강화(최대 +10%)와 바람 가르기 가산이
  사라지고, 다섯 동작을 끊김 없이 이어야 한다. 시뮬레이터 결과(§8.2)에서 검무사는 띠 안에 있다.
- 금 가는 소리 끝 구간 9.8 은 궁극기 중 가장 높지만 끝 구간(10.5–17.5칸)에 걸린 최대 여섯에게만 들어간다. 줄 전체는 6.4.

### 8.2 시뮬레이터 결과 — T1 보정 + B1–B3 적용 (단일 / 광역 DPS)

`BalanceSimulationTest` 통과(레벨 10·30·60·100, 직업 최고 단일이 평균 ±15% 안, 광역 전문화 조건). 다른 네 직업은 보정 전과
숫자가 같다(T1 은 그 직업들이 쓰지 않는 키만 센다).

| 레벨 | 선봉 | 추적자 | 비전술사 | 찬송사 | 결박자 | 벽력수 | 검무사 | 장단사 |
|---|---|---|---|---|---|---|---|---|
| 10 (전직 전) | 97 | 104 | 99 | 111 | 118 / 172 (파공자) | | 123 / 319 (선무사) | |
| 30 | 1852 | 2094 | 1729 | 1923 | 2050 / 4126 | 2115 / 3692 | 2138 / 6663 | 1633 / 5247 |
| 60 | 20448 | 19015 | 23544 | 22175 | 19599 / 43978 | 21433 / 40770 | 21180 / 67836 | 17107 / 63139 |
| 100 | 161413 | 181744 | 170418 | 149926 | 143184 / 360437 | 184297 / 318291 | 141873 / 492441 | 99729 / 364854 |

(기존 네 직업은 직업 최고 단일. 100레벨 여섯 직업 평균 164,945 기준 벽력수 +11.7%, 검무사 −14.0% — 검무사는 띠 하한에 가깝다.)

전문화 규칙 확인
- 결박자(광역) vs 벽력수(단일): 광역은 결박자가 높고(30: 4126 > 3692, 100: 360k > 318k), 단일은 벽력수가 높다(2115 > 2050,
  184k > 143k), 광역/단일 비도 결박자가 높다.
- 장단사(지원)는 단일이 검무사보다 20–30% 낮다. 지원 몫(박자 나눔·공명력·보호막)은 시뮬레이터가 세지 않는다.

무기 계열별(같은 조건)

| 레벨 | 결박자 채찍 / 사슬낫 | 벽력수 채찍 / 사슬낫 | 검무사 철선 / 쌍선 | 장단사 철선 / 쌍선 |
|---|---|---|---|---|
| 30 | 2050 / 1679 | 2115 / 1663 | 2138 / 1448 | 1633 / 1257 |
| 60 | 19599 / 17608 | 21433 / 16228 | 21180 / 15077 | 17107 / 10532 |
| 100 | 143184 / 116300 | 184297 / 129932 | 141873 / 87066 | 99729 / 64752 |

광역은 사슬낫이 채찍보다 높다(결박자 100: 378k > 360k). 보조 계열 단일 격차는 열린 문제로 남긴다(§12).

### 8.3 지금 시뮬레이터(보정 없음)로 잰 값

같은 콘텐츠를 저장소 시뮬레이터 그대로 돌리면 **선무사 30레벨 단일 1425, 평균의 −23% 로 실패한다.** 휘모리·바람 가르기·열두
부채의 박자 가산(`scale_by_stacks`), 맞받기(`guard`), 박자 강화가 0 으로 잡히기 때문이다. 파공자는 결박·감전 조건부 피해가 빠져도
통과한다(30: 2045 / 2115, 100: 153k / 191k).

| 레벨 | 결박자 | 벽력수 | 검무사 | 장단사 |
|---|---|---|---|---|
| 10 | 117.6 (파공자) | | 108.1 (선무사, B2·B3 적용 상태) | |
| 30 | 2045 / 4138 | 2115 / 3587 | 1425 / 4156 | 1316 / 3920 |
| 60 | 19382 / 43900 | 22634 / 39949 | 13527 / 45727 | 12498 / 42977 |
| 100 | 153374 / 379045 | 190855 / 327552 | 90851 / 307829 | 85458 / 312609 |

결론: **이 콘텐츠는 T1 과 함께 넣어야 한다.** 보정 없는 시뮬레이터에 맞춰 선무사를 올리면 실제 게임에서 박자·반격만큼 더 세진다.

---

## 9. 엔진 · 도구 추가

### 엔진: 없음

모든 스킬이 지금 있는 것만 쓴다: `damage`·`status`·`remove_status`·`pull`·`knockback`·`shield`·`mana`·`guard`·`zone`(`at: primary`,
`follow`)·`delay`·`show`(`count`·`radius`)·`when`(`status`·`of`·`min_stacks`·`previous_skill`)·`scale_by_stacks`, 전달 방식
`projectile`(`return`·`pierce`)·`leap`, 선택자 `circle`(`offset`)·`cone`·`line`·`include_self`. 특성은 `damage`·`skill_power`·
`cooldown`·`cost`·`crit_damage`·`damage_taken`·`stat`·`trigger`(`hit`·`crit`·`kill`, `mana`·`heal`·`refund`·`apply`)과 `when`
(`target_status`·`target_stacks`·`target_health_below`·`min_distance`·`max_distance`·`self_status`)만 쓴다. 스크래치 복사본에서
콘텐츠 검증 테스트가 모두 통과했다.

선택(작음, 없어도 된다): `status` 액션에 `stacks_from: {status: tempo, of: caster}` — 시전자의 중첩 수만큼 걸기. 장단 맞추기의
조건 사다리 다섯 줄을 한 줄로 줄인다. 동작은 같아서 콘텐츠에는 필요 없다.

### 도구 T1: 밸런스 시뮬레이터 보정 (`gg.resona.clazz.balance.DpsSimulator`) — 필요

이유: 지금 시뮬레이터는 `When`·`ScaleByStacks`·`Guard`·`RemoveStatus` 를 기본 분기로 흘려 0 으로 세고, 자기 상태는 `empower`
하나만 본다. 박자·결박 연계·감전 소모·반격이 전부 빠져 선무사가 −23–45% 로 잡힌다. 바꾸는 것:

1. 자기 상태를 중첩 맵으로 센다(`addSelf`, 최대 중첩·최대 지속 반영). 강화 계열(`mechanic: empower`) 전부를 합산 → 박자가 들어간다.
2. 이로운 상태가 자신에게 붙는 경우를 선택자로 판정(`self`, `primary`+`include_self`, 아군 포함 `area`+`include_self`).
3. `When`: `status`(자신/대상 중첩), `previous_skill`(직전 시전 기록), `caster_within`(참).
4. `ScaleByStacks`: 위력 × (1 + per_stack × min(중첩, max)).
5. `RemoveStatus`: 자신/대상 상태 제거.
6. `Guard`: 기대 반격 수 = min(max_counters, 지속 × 0.5회/초 × 대상 수), 마지막은 소수 반영, 0.4초 간격.
7. 추정(estimate): `When` × 0.6, `ScaleByStacks` 는 3중첩, `Guard` 는 기대 반격 수.
8. 휘두르기 계열 거리: 끝 구간이 있으면 (끝 시작 + 사거리)/2, 없으면 사거리 × 0.7 (채찍 5.5, 사슬낫 3.15, 철선 2.66). 지금은 근접
   3·그 외 12 로 고정이라 `min_distance`·`max_distance` 특성이 실제와 다르게 켜진다.

다른 네 직업 숫자는 보정 전후 같다. 전체 diff 는 부록 A.

---

## 10. PvP · 점감

- 결박을 거는 새 스킬은 옭아매기(두 계열)와 금 가는 소리(채찍) 둘뿐이다. 둘 다 재사용 대기가 있고, 결박은 기절·빙결과 점감 창을 나눈다.
  플레이어 최대 1초라 옭아매기 1.5초도 PvP 에서는 1초다. 조이기·끝내기·금 가는 소리 메아리는 결박을 **끊으므로** 연속 제어가
  되지 않는다.
- 끌어오기(목줄·조이기 사슬낫판·금 가는 소리 사슬낫판)는 `players` 를 켜지 않았다(기존 끌어오기와 같은 기본값). PvP 에서
  끌어오기를 켤지는 기존 낚아채기와 함께 정한다.
- 맞받기는 기절을 넣지 않았다(가림새가 이미 기절 1회). 반격 3회 × 2초가 PvP 에서 길면 `max_counters` 를 2로 줄인다.
- 장단 맞추기는 박자를 아군에게만 준다(`who: allies`, 자신 제외). 박자는 정화되지 않는다.

---

## 11. 아트 · 문구

- 스킬 아이콘 14개(`skill/<id>`): lashing_snare, tether, cinch, lightning_lash, shock_burst, finisher, first_crack, gust_cut,
  counter_dance, gale_flurry, keep_time, rhythm_cheer, onrush, twelve_fans. 아이콘이 없으면 `material` 아이템으로 보인다.
- 연출 모델 3개: `fx/ult/great_whip`(lead 대체), `fx/ult/great_sickle`(iron_hoe 대체), `fx/ult/guard_fan`(paper 대체). 모델이 없을
  때 대체 아이템으로 보이는 것은 기존 궁극기와 같다. 쌍선 투사체는 기존 `fx/twin_fan` 을 쓴다.
- 언어 키 추가 없음: 스킬·특성·전문화 이름과 설명은 YAML 안에 있다. 박자 설명은 `<value>` 를 쓰므로 B2 에도 그대로다.
- 이름은 WRITING.md §7 을 따랐다: 뜻이 바로 읽히는 우리말(옭아매기·목줄 걸기·조이기·끝내기·맞받기·추임새·한달음), 국악
  장단 말(휘모리·장단)은 선무사 세계관(순례단 춤)에 맞춰 썼다. 궁극기 둘은 세계관 이야기에 기댄다(금 가는 소리 = 시원의 종이
  깨질 때 난 소리라는 사구 사람들의 믿음, 열두 부채 = 기사단 의장대 부채잡이). 특성 문구 둘은 수련 NPC(노르만 영감,
  도르카 반장)의 말로 썼다.

---

## 12. 열린 문제 · 확인하지 않은 것

1. **실제 클라이언트에서 확인하지 않았다.** 판정 범위(끝내기 4.5–7.5칸 원, 번개 채찍질 끝 원), 목줄 장판이 적을 따라다니는 모양,
   열두 부채 `show count: 12` 배치, 소리 겹침, 체감 속도 모두 미확인. 들어간 뒤 클라이언트로 보는 단계가 따로 필요하다.
2. **보조 무기 계열 단일 격차.** 100레벨 단일에서 사슬낫이 채찍보다 19–30%, 쌍선이 철선보다 35–39% 낮다(기존 직업: 검방패
   −12%, 종지팡이 −16%). 10레벨부터 사슬낫 −14%, 쌍선 −13% 라 대부분 기본 키트에서 온다. 전문화 키트의 쌍선·사슬낫판 계수를
   조금 올렸지만 메우지 못했다. 쌍선·사슬낫은 광역·지원 쪽이 강하므로(결박자 사슬낫 광역이 채찍보다 높다) 의도한 몫도
   있지만, 쌍선 검무사는 따로 손볼 필요가 있다.
3. 시뮬레이터는 결박이 늘 걸려 있다고 보지 않는다(`When` 은 실제 상태를 본다). 대신 채찍 끝 거리를 고정 5.5칸으로 두므로
   끝 구간 특성은 늘 켜진다. 실제로는 끝을 놓치는 만큼 벽력수가 낮다.
4. 지원 몫(장단사의 박자 나눔·공명력·보호막, 벼락 터뜨리기가 지우는 파티 감전 몫)은 숫자로 재지 않았다.
5. 금 가는 소리 끝 구간 9.8 은 궁극기 가운데 가장 높다. 클라이언트에서 끝 구간을 맞히기 쉬우면 끝 가산 2.6 → 2.0 으로 내린다.
6. B2(박자 +2%) 는 신규 문서 §5 의 박자 수치도 함께 바꿔야 한다.

---

## 부록 A. T1 시뮬레이터 보정 diff

`plugin/src/main/java/gg/resona/clazz/balance/DpsSimulator.java` 기준(2026-12-18 저장소 상태).

```diff
--- a/plugin/src/main/java/gg/resona/clazz/balance/DpsSimulator.java
+++ b/plugin/src/main/java/gg/resona/clazz/balance/DpsSimulator.java
@@ -58,6 +58,11 @@
     public static final double BOW_DRAW = 1.0;
     /** Bleed only ticks while the target moves. */
     public static final double BLEED_UPTIME = 0.5;
+    /** Attacks per second of one normal monster against the character (guard counters). */
+    public static final double MOB_ATTACKS_PER_SECOND = 0.5;
+    /** Bar-choice estimate: share of casts whose conditional part applies, typical stacks for scaled parts. */
+    static final double ESTIMATE_WHEN = 0.6;
+    static final int ESTIMATE_STACKS = 3;
 
     /** Fight setup. */
     public record Scenario(String id, int targets, double seconds) {
@@ -252,6 +257,11 @@
                     sum += pulses * estimate(z.actions(), d, rank, sc, primaryHits, del);
                 }
                 case SkillAction.Delay dl -> sum += estimate(dl.actions(), d, rank, sc, primaryHits, del);
+                case SkillAction.When w -> sum += ESTIMATE_WHEN * estimate(List.of(w.action()), d, rank, sc, primaryHits, del);
+                case SkillAction.ScaleByStacks sb -> sum += (1 + sb.perStack() * Math.min(sb.max(), ESTIMATE_STACKS))
+                        * estimate(List.of(sb.action()), d, rank, sc, primaryHits, del);
+                case SkillAction.Guard g -> sum += Math.min(g.maxCounters(), g.duration().at(rank) * MOB_ATTACKS_PER_SECOND * sc.targets())
+                        * estimate(g.counter(), d, rank, sc, 1, del);
                 case SkillAction.Chain ch -> {
                     int hops = sc.targets() <= 1 ? 1 : Math.min(sc.targets(), (int) Math.round(ch.jumps().at(rank)));
                     double f = 0;
@@ -322,6 +332,9 @@
         final Map<String, Double> value = new HashMap<>();
         final Map<String, Effect> target = new HashMap<>();
         final Map<String, Double> self = new HashMap<>();
+        final Map<String, Integer> selfCount = new HashMap<>();
+        String prevSkill;
+        String castPrev;
         final Map<String, Double> marks = new HashMap<>();
         final Map<String, Double> icd = new HashMap<>();
         final Map<String, Double> dither = new HashMap<>();
@@ -336,7 +349,13 @@
             this.sheet = sheet(b, mods);
             this.armor = Balance.mobArmor(b.level(), 1);
             this.resist = armor * 0.5;
-            this.distance = b.weapon().basic() == WeaponFamily.BasicAttack.MELEE ? 3 : 12;
+            this.distance = switch (b.weapon().basic()) {
+                case MELEE -> 3;
+                case SWING -> b.weapon().swingAttack().tip() != null
+                        ? (b.weapon().swingAttack().tip().from() + b.weapon().swingAttack().reach()) / 2
+                        : b.weapon().swingAttack().reach() * 0.7;
+                default -> 12;
+            };
             this.mana = sheet.get(Stat.MAX_MANA);
             for (Map.Entry<String, Integer> e : bar.entrySet()) {
                 SkillDef d = skills.get(e.getKey());
@@ -397,6 +416,8 @@
                     * (1 - Math.clamp(sheet.get(Stat.COOLDOWN_REDUCTION), 0, CDR_CAP));
             ready.put(d.id(), fireAt + cd);
             casts.merge(d.id(), 1, Integer::sum);
+            castPrev = prevSkill;
+            prevSkill = d.id();
             double power = mods.power(d.id(), d.tags());
             if (castTime > 0) at(fireAt, () -> deliver(d, r, power));
             else deliver(d, r, power);
@@ -458,8 +479,8 @@
                             if (n <= 0) continue;
                             applyTarget(def, dur, st.stacks(), n, d.id());
                             mark(d.id());
-                        } else {
-                            self.merge(def.id(), t + dur, Math::max);
+                        } else if (selfReceives(st.selector())) {
+                            addSelf(def, dur, st.stacks());
                         }
                     }
                     case SkillAction.RestoreMana m -> mana = Math.min(sheet.get(Stat.MAX_MANA),
@@ -473,6 +494,29 @@
                         }
                     }
                     case SkillAction.Delay dl -> at(t + dl.ticks() / 20.0, () -> run(dl.actions(), d, r, power, primaryHits));
+                    case SkillAction.When w -> {
+                        if (holds(w.condition(), d)) run(List.of(w.action()), d, r, power, primaryHits);
+                    }
+                    case SkillAction.ScaleByStacks sb -> {
+                        int st = sb.ofCaster() ? selfStacks(sb.effect()) : stacks(sb.effect());
+                        run(List.of(sb.action()), d, r, power * (1 + sb.perStack() * Math.clamp(st, 0, Math.max(0, sb.max()))), primaryHits);
+                    }
+                    case SkillAction.RemoveStatus rs -> {
+                        if (rs.selector().target() == Selector.Target.SELF) {
+                            if (rs.stacks() <= 0 || selfStacks(rs.effect()) <= rs.stacks()) { self.remove(rs.effect()); selfCount.remove(rs.effect()); }
+                            else selfCount.merge(rs.effect(), -rs.stacks(), Integer::sum);
+                        } else {
+                            Effect e = target.get(rs.effect());
+                            if (e != null) { if (rs.stacks() <= 0 || e.stacks <= rs.stacks()) target.remove(rs.effect()); else e.stacks -= rs.stacks(); }
+                        }
+                    }
+                    case SkillAction.Guard g -> {
+                        double n = guardCounters(g, r);
+                        for (int k = 0; k < Math.ceil(n - 1e-9); k++) {
+                            double share = Math.min(1, n - k);
+                            at(t + 0.4 * (k + 1), () -> run(g.counter(), d, r, power * share, 1));
+                        }
+                    }
                     case SkillAction.Chain ch -> {
                         int hops = sc.targets() <= 1 ? 1 : Math.min(sc.targets(), (int) Math.round(ch.jumps().at(r)));
                         for (int k = 0; k < hops; k++) {
@@ -549,7 +593,7 @@
                 double bonus = mods.critBonus(hit, this);
                 critMult = 1 + cc * (cd + bonus - 1);
             }
-            double dealt = selfStacks("empower") > 0 ? 1 + statusMagnitude("empower") : 1;
+            double dealt = 1 + selfEmpower();
             double taken = 1 + statusMagnitude("shock") * stacks("shock");
             double amount = weapon * coef * main * ampMult * critMult * (1 - mitigation) * dealt * taken * talent;
             double sum = amount * n;
@@ -579,7 +623,7 @@
                         StatusEffectDef def = statuses.get(ap.effect());
                         if (def == null) break;
                         double dur = ap.seconds() > 0 ? ap.seconds() : def.durationTicks() / 20.0;
-                        if (ap.self()) self.merge(def.id(), t + dur, Math::max);
+                        if (ap.self()) addSelf(def, dur, ap.stacks());
                         else applyTarget(def, dur, ap.stacks(), 1, hit.skill());
                     }
                     case TalentEffect.Consume c -> target.remove(c.effect());
@@ -664,8 +708,48 @@
             return e == null || e.until <= t ? 0 : e.stacks;
         }
 
+        boolean selfReceives(Selector s) {
+            return switch (s.target()) {
+                case SELF -> true;
+                case PRIMARY -> s.includeSelf();
+                case AREA -> s.includeSelf() && s.who() != Selector.Who.ENEMIES;
+            };
+        }
+
+        void addSelf(StatusEffectDef def, double dur, int stacks) {
+            boolean active = self.getOrDefault(def.id(), 0.0) > t;
+            int now = active ? selfCount.getOrDefault(def.id(), 1) : 0;
+            selfCount.put(def.id(), Math.min(Math.max(1, def.maxStacks()), now + Math.max(1, stacks)));
+            double cap = def.maxDurationTicks() > 0 ? def.maxDurationTicks() / 20.0 : Double.MAX_VALUE;
+            self.merge(def.id(), t + Math.min(cap, dur), Math::max);
+        }
+
+        double selfEmpower() {
+            double sum = 0;
+            for (Map.Entry<String, Double> e : self.entrySet()) {
+                if (e.getValue() <= t) continue;
+                StatusEffectDef d = statuses.get(e.getKey());
+                if (d != null && d.mechanic() == StatusMechanic.EMPOWER) sum += d.magnitude() * selfStacks(e.getKey());
+            }
+            return sum;
+        }
+
+        boolean holds(SkillAction.Condition c, SkillDef d) {
+            return switch (c) {
+                case SkillAction.Condition.HasStatus hs -> (hs.ofCaster() ? selfStacks(hs.effect()) : stacks(hs.effect())) >= hs.minStacks();
+                case SkillAction.Condition.PreviousSkill ps -> ((castPrev != null && castPrev.equals(d.id())) == ps.same());
+                case SkillAction.Condition.CasterWithin cw -> true;
+            };
+        }
+
+        /** Expected counters of a guard: monster hits during the stance, capped (fraction = partial chance). */
+        double guardCounters(SkillAction.Guard g, int r) {
+            return Math.min(g.maxCounters(), g.duration().at(r) * MOB_ATTACKS_PER_SECOND * sc.targets());
+        }
+
         int selfStacks(String status) {
             Double until = self.get(status);
+            if (until != null && until > t) return selfCount.getOrDefault(status, 1);
             return until != null && until > t ? 1 : 0;
         }
 
```
