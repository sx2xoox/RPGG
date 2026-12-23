# 신규 직업 설계 — 체인리퍼(채찍) · 윈드댄서(부채)

상태: **기본 구현 완료(2026-12).** 직업·기본 스킬 16·무기 4계열·엔진 E1–E12 가 들어갔다(§12). 전직 스킬·특성·궁극기는 class-advanced 단계. 이 문서가 두 직업의 단일 기준이다. 구현 단계는 아래 YAML 을 `content/classes/classes.yml`,
`content/skills/lasher.yml`, `content/skills/dancer.yml`, `content/items/weapons_lasher.yml`·`weapons_dancer.yml` 등으로 옮기고,
§9 의 엔진 기능을 `clazz`·`combat`·`item` 모듈에 추가한다. 형식은 `docs/modules/clazz.md` §4, `docs/modules/item.md` §3 을 따른다.
`[E#]` 표시는 아직 엔진에 없는 키다(§9).

| | 체인리퍼 (Lasher) | 윈드댄서 (Dancer) |
|---|---|---|
| id | `lasher` | `dancer` |
| 한 줄 | 공기를 찢는 소리로 묶고 끌어당기는 중거리 제어 전사 | 바람과 박자로 싸우며 아군을 북돋우는 춤꾼 |
| 역할 | 중거리 근접 · 제어 · 연계 | 근접/중거리 하이브리드 · 아군 강화 · 반격 |
| 무기 계열 | `whip` 채찍 (주, 1.0) / `chain_sickle` 사슬낫 (보조, 0.9) | `war_fan` 철선 (주, 1.0) / `twin_fans` 쌍선 (보조, 0.9) |
| 주 / 보조 능력치 | DEX / STR | SPI / DEX |
| 방어구 | light (경갑) | robe (로브) |
| 난이도 | ★★ | ★★★ |
| 색 (`color`) | `legendary` (호박색) | `mythic` (장밋빛) |
| 핵심 장치 | **사거리 끝 타격(균열음)** + **결박(bind) 유지냐 깨기냐** | **박자(tempo) 쌓기·끊김** + **막기 반격 / 신속·공명력 지원** |
| 전직 (30) | 소울바인더 `binder` / 템페스트 `thunderlash` | 게일댄서 `bladedancer` / 하모니스트 `rhythmist` |

---

## 1. 세계관과 자리

### 1.1 체인리퍼 (破空者)

유리 사구의 대상단은 모래 짐승을 채찍으로 몬다. 침묵의 날 뒤 몇 해 지나, 불협체 떼에 둘러싸인 상단에서 마부 하나가 채찍을 허공에
터뜨렸다. 가장 가까이 있던 불협체들이 움찔하고 걸음을 멈췄다. 그 마부가 상회 장부에 남긴 메모는 한 줄이다. "쩍 소리에 놈들이 선다."

사구 사람들은 시원의 종이 깨질 때 처음 난 소리가 '쩍' 하는 금 가는 소리였다고 믿는다. 불협체는 그 금에서 태어났고, 그래서 그
소리를 아직 무서워한다는 것이다. 학자들은 근거 없는 미신이라 하지만 채찍잡이들은 신경 쓰지 않는다. 통하니까.

- **세력**: 유리 상회(Glass Consortium)의 상단 호위대에서 시작됐다. 지금은 상회 소속이 아닌 떠돌이 체인리퍼도 많다.
- **종과의 관계**: 종지기 기사단은 종을 *다시 울리려* 하고, 체인리퍼는 종이 *깨지던 소리*로 싸운다. 기사단 원로 일부는 이를 불경하게
  여긴다. 침묵교단은 체인리퍼를 "종을 깬 소리를 흉내 내는 자들"이라 부르며 특히 미워한다. 교단 형리들이 소리 없는 채찍을 익힌 것도
  그 때문이다.
- **사슬낫 계보**: 녹슨 숲 벌목꾼은 쇠로 굳은 덩굴을 가까이서 베면 날이 튕겨 나와 다친다. 그래서 사슬 끝에 낫을 달아 멀리서 걸고
  당겨 끊었다. 숲이 위험해지자 그 연장이 그대로 무기가 됐다. 채찍이 "떨어져서 친다"면 사슬낫은 "걸어서 끌어온다".
- **훈련 NPC**
  - 루멘 항구 상단 마구간 — **채찍 조련사 카심**(채찍 계열, 직업 안내). 50대, 유리 사구 출신, 한쪽 귀가 어둡다(30년 채찍 소리).
  - 녹슨 숲 벌목장 — **반장 도르카**(사슬낫 계열 수련 퀘스트). 60대, 경상 방언, 사슬낫으로 잘린 손가락 하나.

### 1.2 윈드댄서 (扇舞師)

들꽃 순례단은 바람에 실린 노래를 따라 걷는다. 순례자들 말로는 종이 깨진 뒤에도 바람이 그날의 마지막 울림을 조금씩 실어 나른다.
흩어지기 전에 그 소리를 부채로 붙잡아 사람 쪽으로 돌려보내는 춤꾼이 윈드댄서다. 종을 다시 울릴 힘은 없다. 남은 소리가 흩어지지
않게 옮길 수는 있다.

- **세력**: 들꽃 순례단(Wildbloom Pilgrims). 마을 축제의 부채춤이 원형이고, 순례길 호위가 실전이다.
- **종과의 관계**: 철선은 종지기 기사단에서 왔다. 타종 의식 때 종 치는 사람 곁을 지키던 의장대 "부채잡이"는 날아드는 화살을 쇠
  부채로 쳐 냈다. 침묵의 날 뒤로 칠 종이 없어졌지만 기사단은 해마다 빈 종대 앞에서 의식을 치르고, 부채잡이 열둘도 그 자리에 선다.
  그 의장대를 나온 사람 몇몇이 순례단에 들어가 쇠부채 막기를 춤에 섞었다. 그래서 철선 쪽 윈드댄서는 기사단과 사이가 좋고, 쌍선
  쪽은 순례단 색이 짙다.
- **박자(장단)**: 윈드댄서는 같은 동작을 두 번 연달아 하지 않는다. 동작이 바뀔 때마다 박자가 쌓이고, 같은 동작을 되풀이하면 박자가
  끊긴다. 박자가 쌓인 바람은 아군의 손발을 가볍게 한다.
- **훈련 NPC**
  - 루멘 항구 등대 아래 광장 — **춤선생 하늬**(쌍선 계열, 직업 안내). 30대, 다정한 해요체지만 박자를 틀리면 바로 손뼉을 친다.
  - 침묵의 설원 종지기 야영지 — **퇴역 부채잡이 노르만 영감**(철선 계열 수련 퀘스트). 70대, 하게체, 의장대 시절 이야기를 길게 한다.

### 1.3 음성 카드 (WRITING.md §4, NPC 콘텐츠에 그대로 옮긴다)

```yaml
kasim:            # 채찍 조련사 카심
  voice:
    age: 50대
    origin: 유리 사구 상단 마부 출신
    register: '퉁명 반말. 친해지면 별명을 붙인다("귀 좋은 놈")'
    tics: ['"뭐라고?" 하고 되묻기(귀가 어두움)', 짧게 끊어 말함, 채찍을 손바닥에 탁탁 침]
    wants: 은퇴 전에 상단 호위 자리 하나 더 따내기
    fears: 소리가 안 나는 채찍(침묵교단 형리)
    avoid: 긴 설명, 칭찬
  sample:
    - "끝으로 쳐. 끝으로. 가운데로 치면 그건 빨랫줄이야."
    - "뭐? …아, 종 얘기. 종이 쩍 하고 깨졌대. 그 소리가 무섭대, 놈들이. 난 몰라. 통하니까 쓰는 거지."
dorka:            # 벌목장 반장 도르카
  voice:
    age: 60대
    origin: 녹슨 숲 벌목장
    register: 경상 방언 반말, 무뚝뚝
    tics: [마, "~카이", 사슬 감는 소리를 흉내 냄]
    wants: 벌목장 다시 열기
    fears: 톱니 거미 둥지
    avoid: 표준어 존댓말
  sample:
    - "가까이 가가 베믄 덩굴이 튕긴다 카이. 손가락 하나 그래 날렸다."
    - "걸고, 당기고, 끊고. 세 박자다. 마, 해 봐라."
haneui:           # 춤선생 하늬
  voice:
    age: 30대
    origin: 들꽃 순례단, 속삭이는 들판 축제 마을
    register: 다정한 해요체. 박자 틀리면 단호해짐
    tics: ['손뼉으로 박자 세기("하나, 둘")', 다시요., 칭찬 대신 다음 동작 알려 주기]
    wants: 올해 들판 축제를 열 수 있을 만큼 길이 안전해지는 것
    fears: 바람이 멎는 날
    avoid: 거창한 말, 운명 이야기
  sample:
    - "같은 동작 두 번이요? 다시요. 바람은 같은 데로 두 번 안 불어요."
    - "어제 들판에서 노래가 한 소절 들렸어요. 진짜예요. 그러니까 연습해요."
norman:           # 퇴역 부채잡이 노르만 영감
  voice:
    age: 70대
    origin: 종지기 기사단 의장대(빈 종대 의식, 마흔 해 복무)
    register: 노인 하게체, 느림
    tics: [자네, 그랬지, 옛 의식 순서를 혼잣말로 읊음]
    wants: 의장대 부채 한 벌을 제대로 물려주기
    fears: 잊히는 것
    avoid: 반말, 서두름
  sample:
    - "부채는 펴는 게 아닐세. 접힌 채로 받아 내고, 받아 낸 다음에 펴는 거지."
    - "그날 타종수 곁에도 열둘이 섰다더군. 종이 먼저 갔고. …나는 빈 종대 앞에 마흔 해를 섰네. 화살 한 대 안 날아오더구먼."
```

---

## 2. 직업 정의 (`content/classes/classes.yml` 추가분)

```yaml
lasher:
  name: 체인리퍼
  epithet: 공기를 찢는 채찍
  description:
    - 채찍과 사슬낫으로 사거리 끝을 노리는 중거리 전사.
    - 적을 휘감아 묶거나 끌어오고, 채찍 터지는 소리로 시전을 끊는다.
  role: 중거리 · 제어 · 연계
  difficulty: 2
  color: legendary
  main_stat: dexterity
  secondary_stat: strength
  growth:
    dexterity: 1.0
    strength: 0.4
    vitality: 0.4
  armor: light
  weapons:
    whip:
      kit_item: whip_fields
      basic: swing                     # [E1]
      summary: 6칸 끝을 맞히면 균열음. 거리를 재며 싸운다.
      swing: {...}                     # §3.1
    chain_sickle:
      kit_item: chain_sickle_fields
      basic: swing                     # [E1]
      summary: 넓게 베고 세 번째마다 걸어 끌어온다. 붙여서 싸운다.
      swing: {...}                     # §3.2
  kit:
    - light_helmet_fields
    - light_chest_fields
    - light_legs_fields
    - light_boots_fields
    - item: health_potion_fields
      amount: 5
    - item: mana_potion_fields
      amount: 3
  skills: [air_crack, binding_lash, snapback, lash_flurry, thunderclap, hook_and_reel, shatter_echo, sonic_cage]
  starting_skills: [air_crack, binding_lash]
  specs:
    binder:
      name: 소울바인더
      role: 결박 · 끌어오기
      icon: spec/binder
      description:
        - 덫을 깔고 기다리지 않는다. 직접 걸어서 끌어오고 한데 모은다.
        - 적의 시전을 끊고 무리를 아군 광역기 앞으로 데려다 놓는다.
    thunderlash:
      name: 템페스트
      role: 벼락 · 치명
      icon: spec/thunderlash
      description:
        - 채찍 끝에 벼락을 실어 한 대상을 쪼갠다.
        - 묶인 적에게 꽂는 균열음이 치명적이다.

dancer:
  name: 윈드댄서
  epithet: 바람을 접는 춤꾼
  description:
    - 철선과 쌍선을 휘둘러 바람 칼날을 날린다.
    - 동작을 바꿀 때마다 박자가 쌓이고, 그 박자로 아군을 북돋운다.
  role: 하이브리드 · 강화 · 반격
  difficulty: 3
  color: mythic
  main_stat: spirit
  secondary_stat: dexterity
  growth:
    spirit: 1.0
    dexterity: 0.5
    vitality: 0.3
  armor: robe
  weapons:
    war_fan:
      kit_item: war_fan_fields
      basic: swing                     # [E1]
      summary: 넓게 쳐 내고 세 번째마다 바람날. 막고 되받는 춤.
      swing: {...}                     # §3.3
    twin_fans:
      kit_item: twin_fans_fields
      basic: bolt
      summary: 던진 부채가 꿰뚫고 돌아온다. 떨어져서 아군을 돕는다.
      bolt: {...}                      # §3.4 (pierce, return 은 [E2])
  kit:
    - robe_helmet_fields
    - robe_chest_fields
    - robe_legs_fields
    - robe_boots_fields
    - item: health_potion_fields
      amount: 4
    - item: mana_potion_fields
      amount: 5
  skills: [wind_blade, fan_step, deflect, whirling_petals, gale_verse, north_wind, rhythm_circle, grand_finale]
  starting_skills: [wind_blade, fan_step]
  specs:
    bladedancer:
      name: 게일댄서
      role: 근접 반격 · 바람 칼날
      icon: spec/bladedancer
      description:
        - 막아 낸 공격을 그대로 되돌려 벤다.
        - 쌓인 박자를 한꺼번에 피해로 바꾼다.
    rhythmist:
      name: 하모니스트
      role: 박자 · 신속 · 공명력
      icon: spec/rhythmist
      description:
        - 자신의 박자를 파티 전체에 나눠 준다.
        - 치유 대신 발걸음과 공명력으로 파티를 받쳐 싸움을 빨리 끝낸다.
```

능력치 근거: 체인리퍼는 윈드체이서와 같은 DEX/경갑이지만 보조가 STR(윈드체이서는 SPI)이고 사거리 6칸 근접이라 장비 선호가 갈린다
(치명·방관 대 치명·공속). 윈드댄서는 오라클과 같은 SPI 주스탯이지만 로브를 입는다. 오라클이 중갑의 STR 접사를 버리듯
윈드댄서는 로브의 INT 접사를 버린다. 대신 로브 정신 접사 가중치를 올린다(§6.3).

---

## 3. 무기 계열과 기본 공격

> 아래 YAML 예시의 `trail`·`hit` 파티클은 설계 당시 값이다. 지금은 모든 무기의 기본 공격과 스킬이 그린 이펙트를 쓴다([clazz.md](clazz.md) §4.1 "그린 이펙트").

기준 수치(BALANCE.md): `wdmg(i) = (8 + 3·i) · 1.022^i`, 등급 배율 일반 1 … 신화 1.6, 계열 배율은 `WeaponType.damageFactor`.

| iLvl | 1 | 12 | 25 | 40 | 55 | 70 | 85 | 100 |
|---|---|---|---|---|---|---|---|---|
| 주 계열 1.0 (채찍·철선) | 11.2 | 57.1 | 143.0 | 305.7 | 572.6 | 1000.0 | 1672.2 | 2714.2 |
| 보조 계열 0.9 (사슬낫·쌍선) | 10.1 | 51.4 | 128.7 | 275.1 | 515.3 | 900.0 | 1505.0 | 2442.8 |

기존 기본 공격과의 위치(계수 × 초당 횟수 = 초당 무기 피해 배수, WD/s, 단일 대상, 공격 속도 0%):

| 계열 | 방식 | 사거리 | 1타 계수 | 간격 | WD/s | 광역 |
|---|---|---|---|---|---|---|
| 대검·검과 방패·쌍단검·종망치 | 바닐라 근접(충전 5틱, 같은 대상 4틱) | 3 | 1.0 | 0.25s | ≈4.0 | 휩쓸기 0.3 |
| 지팡이 / 마도서 / 성종 지팡이 | 마력탄 | 22 / 22 / 20 | 0.7 / 0.55 / 0.6 | 0.8 / 0.6 / 0.8 | 0.88 / 0.92 / 0.75 | 없음 |
| 활 | 바닐라 시위 1초 | 원거리 | 1.0 | ≈1s | ≈1.0 | 없음 |
| **채찍** | 휘두르기(직선) | **6.5** | 몸통 0.7 / **끝 1.0** / 2칸 안 0.42 | 0.6s | 1.17 / **1.67** | 없음(첫 대상) |
| **사슬낫** | 휘두르기(부채꼴 100°) + 3타 끌기 | 4.5 | 0.75, 3타 1.0 | 0.5s | ≈1.67 | 3명(추가 50%) |
| **철선** | 휘두르기(부채꼴 110°) + 3타 바람날 | 3.8 (+바람날 10) | 0.85, 3타 + 0.6 | 0.45s | ≈2.33 | 4명(추가 60%) |
| **쌍선** | 마력탄식 투척, 관통 후 귀환 | 12 | 갈 때 0.4 + 올 때 0.4 | 0.7s | ≈1.14 | 관통 무제한 |

사거리가 길수록 초당 피해가 줄어드는 기존 원칙(근접 4.0 → 원거리 0.9)을 지킨다. 중거리 계열은 그 사이에 놓는다.
처치 타수(BALANCE 검증 목표, 동레벨·희귀·주스탯 집중, 접사 증폭 제외): 채찍 끝 타격 = 근접 1타와 같은 계수라 일반 몬스터 처치
타수가 근접과 같다. 몸통 타격은 근접의 1.43배 타수(지팡이 마력탄과 같음). 접사 증폭을 넣으면 근접과 함께 3–6타 구간에 든다.

### 3.1 채찍 `whip` — 거리를 재는 균열음

```yaml
whip:
  basic: swing                       # [E1]
  swing:
    shape: line
    reach: 6.5
    width: 0.9
    max_targets: 1                   # 첫 몸에 걸리면 멈춘다
    coefficient: 0.7
    cooldown: 0.9                    # ÷ (1 + 공격 속도), 최소 casting.bolt-min-interval (QA 조정 0.6→0.9, §8)
    tip: {from: 4.5, coefficient: 1.0, crit_bonus: 0.10}   # 4.5~6.5칸: 균열음, 치명 확률 +10%p
    close: {within: 2.0, factor: 0.6}                     # 2칸 안: 0.7 × 0.6 = 0.42
    trail: {particle: dust, color: legendary, size: 0.7}  # 시전자 → 끝까지 휘는 선
    hit: {particle: crit, count: 5}
    tip_hit: {particle: sweep_attack, count: 1}
    sounds:
      - {sound: entity.fishing_bobber.throw, volume: 0.6, pitch: 1.7, at: caster}
    tip_sounds:
      - {sound: entity.player.attack.crit, volume: 0.8, pitch: 1.9}
      - {sound: block.note_block.snare, volume: 0.7, pitch: 1.6}
```
- 플레이 방식: 적을 4.5~6.5칸에 두려고 계속 뒤로 걷는다. 붙으면 약해진다. 끝 타격은 시각·청각으로 분명히 구분한다.
- 스킬 변화: 파공은 끝 구간 추가 피해 + 감전, 휘감기는 결박, 되감기는 물러서며 앞으로 후려치기, 난타는 직선 연타,
  낚아채기는 던진 자리로 모으기(시전자 쪽이 아니다. 채찍은 적이 붙으면 약해진다)(§4).

### 3.2 사슬낫 `chain_sickle` — 걸어서 끌어오는 낫

```yaml
chain_sickle:
  basic: swing                       # [E1]
  swing:
    shape: cone
    reach: 4.5
    angle: 100
    max_targets: 3
    secondary_factor: 0.5            # 첫 대상 외 피해 배율
    coefficient: 0.75
    cooldown: 0.8                    # QA 조정 0.5→0.8 (§8)
    combo:                           # 2초 안에 이어 친 3번째 타격
      every: 3
      window: 2.0
      coefficient: 1.0
      actions:
        - {type: pull, toward: caster, strength: 0.45, vertical: 0.1, players: false}   # [E9] 플레이어는 끌지 않는다
    trail: {particle: dust, color: steel, size: 0.8}
    hit: {particle: sweep_attack, count: 1}
    sounds:
      - {sound: block.chain.hit, volume: 0.7, pitch: 1.4, at: caster}
    combo_sounds:
      - {sound: entity.fishing_bobber.retrieve, volume: 0.9, pitch: 0.8}
```
- 플레이 방식: 앞으로 들어가 3타마다 무리를 끌어 모은다. 고정 접사 흡혈로 붙어 싸우는 위험을 메운다.
  기본 공격에는 출혈을 넣지 않는다. 0.5초 간격 3타마다 출혈을 걸면 3명에게 5중첩이 상시 유지되고(출혈 0.3 WD/s/중첩, 끌려오는
  동안 계속 움직이므로 계속 틱) 기본 공격만으로 초당 피해가 두 배가 된다. 출혈은 스킬(파공·휘감기·되감기)에서만 건다.
- 결박과 출혈은 서로 맞지 않는다. 출혈은 움직일 때만 들고 결박은 움직임을 멈춘다. 그래서 사슬낫 휘감기는 묶지 않고 끌어온다.
  채찍 = 묶어 두고 거리 재기, 사슬낫 = 끌어서 움직이게 만들기. 계열 차이가 상태이상 규칙에서 나온다.
- 스킬 변화: 파공은 넓은 낫 휘두르기 + 출혈, 휘감기는 끌어오기, 되감기는 대상에게 날아가는 갈고리 돌진, 난타는 세 번 걸어 당기기,
  낚아채기는 시전자 앞으로 끌어오기.

### 3.3 철선 `war_fan` — 막고 되받는 근접 춤

```yaml
war_fan:
  basic: swing                       # [E1]
  swing:
    shape: cone
    reach: 3.8
    angle: 110
    max_targets: 3                   # QA 조정 4→3
    secondary_factor: 0.6
    coefficient: 0.45                # QA 조정 0.85→0.45
    cooldown: 0.65                   # QA 조정 0.45→0.65 (§8)
    combo:
      every: 3
      window: 2.0
      bolt:                          # 3타째: 부채를 펴며 바람날 한 줄
        coefficient: 0.6
        element: physical
        speed: 2.2
        range: 10
        hit_radius: 0.6
        pierce: 2                    # [E2]
        trail: {particle: small_gust, count: 1}
        hit: {particle: sweep_attack, count: 1}
    trail: {particle: dust, color: mythic, size: 0.7}
    hit: {particle: crit, count: 4}
    sounds:
      - {sound: item.armor.equip_elytra, volume: 0.5, pitch: 1.8, at: caster}
    combo_sounds:
      - {sound: entity.breeze.shoot, volume: 0.6, pitch: 1.5}
```
- 플레이 방식: 근접 3타 리듬 + 가림새(막기 반격)로 받아 내며 싸운다. 대검보다 1타는 약하지만 사거리 3.8칸·4명 휩쓸기.
- 스킬 변화: 바람날은 가까운 넓은 초승달, 가림새는 막기 반격, 삭풍은 앞으로 밀어내는 찬바람.

### 3.4 쌍선 `twin_fans` — 던지고 돌아오는 부채

```yaml
twin_fans:
  basic: bolt
  bolt:
    coefficient: 0.4                 # 갈 때·올 때 각각
    element: physical
    cooldown: 0.7
    speed: 1.8
    range: 12
    hit_radius: 0.6
    pierce: -1                       # [E2]
    return: true                     # [E2] 끝(또는 벽)에서 시전자에게 돌아오며 다시 맞힌다
    display: {model: fx/twin_fan, material: paper, scale: 0.6, spin: 30}   # [E2] 마력탄 디스플레이
    trail: {particle: cherry_leaves, count: 1, spread: 0.1}
    sounds:
      - {sound: entity.wind_charge.throw, volume: 0.5, pitch: 1.6, at: caster}
    hit: {particle: sweep_attack, count: 1}
```
- 플레이 방식: 줄 선 적을 꿰뚫고, 돌아오는 길을 계산해 각도를 잡는다. 돌아오는 부채는 시전자가 움직인 곳으로 온다.
- 스킬 변화: 바람날은 귀환하는 부채 두 장, 가림새는 아군 보호막(바람막이), 삭풍은 천천히 나아가는 회오리.

### 3.5 엔진 기능이 늦어질 때의 대체 (출시 가능 하한)

E1·E2 없이도 직업을 열 수 있도록 현재 문법만 쓴 대체값을 둔다. 대체판은 계열 차이가 줄어들므로 임시로만 쓴다.

| 계열 | 대체 |
|---|---|
| 채찍 | `basic: bolt`, `{coefficient: 0.85, element: physical, cooldown: 0.6, speed: 3.0, range: 6.5, hit_radius: 0.55}` (끝 보너스 없음) |
| 사슬낫 | `basic: melee` |
| 철선 | `basic: melee` |
| 쌍선 | `basic: bolt`, `{coefficient: 0.7, element: physical, cooldown: 0.7, speed: 2.0, range: 12, hit_radius: 0.6}` (관통·귀환 없음) |

---

## 4. 체인리퍼 기본 스킬 (`content/skills/lasher.yml`)

연계 규칙: **휘감기**가 결박을 걸고, **난타**·**파열음**이 결박 대상에게 추가 피해를 준다. **파열음**은 결박을 깨뜨려 추가 피해를
주고 대상을 채찍 끝 거리로 튕겨 낸다. 묶어 둘지(2초 동안 안전하게 거리 재기) 지금 깨서 피해로 바꿀지 고르는 것이 체인리퍼의 핵심 판단이다.
**파공** 끝 타격은 감전 1중첩을 짧게 남긴다. `by_weapon` 이 있는 스킬은 사슬낫을 들면 동작이 바뀐다([E4]).

제어 예산(설계 검토에서 정함): 결박은 제어 효과라 기절·빙결과 점감을 공유한다(15초 창, 100→50→25%→면역). 그래서 파열음에
기절을 넣지 않았다. 결박 직후 기절은 점감 때문에 0.5초로 줄고, PvP 에서 결박 2초 + 기절 + 침묵이 이어지는 잠금 연계가 된다.
체인리퍼가 가진 강제 정지는 결박 하나, 시전 봉인은 벽력 침묵 하나(1.5초, 13초 이상 재사용)다. 나머지 제어는 위치 이동(끌기·밀기)이다.

| # | id | 이름 | 습득 | 공명력 | 재사용 | 형태 | 단일 계수(순위 1) | 상태 |
|---|---|---|---|---|---|---|---|---|
| 1 | `air_crack` | 파공 | 1 | 10→8 | 4→3 | 채찍: 직선 7 + 끝 / 사슬낫: 부채꼴 4.5·110° | 1.7(끝) / 1.2 | 감전 1(2.5초) / 출혈 |
| 2 | `binding_lash` | 휘감기 | 1 | 14→11 | 9→7 | 대상 8칸 | 0.8 | 결박 1.5→2초 / 끌어오기·출혈·냉기 |
| 3 | `snapback` | 되감기 | 3 | 12→10 | 12→9 | 채찍: 뒤로 5칸 후 앞으로 후려치기 / 사슬낫: 대상에게 돌진 | 0.6 + 끝 0.7 / 1.2 | — / 출혈·보호막 |
| 4 | `lash_flurry` | 난타 | 6 | 20→16 | 12→10 | 채찍: 집중 2→2.5초 직선 / 사슬낫: 1.5초 3박 부채꼴 | 0.3 × 8 (결박 +50%) / 0.75 × 3 | — / 끌어당김 |
| 5 | `thunderclap` | 벽력 | 10 | 22→18 | 16→13 | 부채꼴 8·60°, 번개 | 1.4 | 침묵 1.5초, 감전 1, 넉백 |
| 6 | `hook_and_reel` | 낚아채기 | 14 | 24→20 | 18→14 | 지면 11칸, 반경 3.5 | 1.0 | 채찍: 던진 자리로 모음 / 사슬낫: 시전자 쪽으로 끌어옴, 냉기 1 |
| 7 | `shatter_echo` | 파열음 | 18 | 20→16 | 12→10 | 대상 9칸 + 0.8초 뒤 반경 3 | 1.6 + 0.8 (+결박 0.6) | 결박 깨짐 → 넉백 |
| 8 | `sonic_cage` | 가두리 | 24 | 32→27 | 30→26 | 지면 12칸, 반경 5, 6→7초 | 0.45 × 6 | 중심으로 끌림 |

```yaml
# 체인리퍼 기본 스킬 8종. 형식: docs/modules/clazz.md §4.2 + docs/modules/clazz_new_classes.md §9
# 기본값은 채찍 기준. by_weapon.chain_sickle 은 사슬낫을 들었을 때 덮어쓰는 키 [E4].

air_crack:
  class: lasher
  name: 파공
  description:
    - 채찍을 앞으로 내뻗어 공기를 찢는다.
    - 끝에 걸린 적은 균열음을 맞아 추가 피해를 입고 감전된다.
  material: lead
  level: 1
  cost: [10, 10, 9, 9, 8]
  cooldown: [4, 4, 3.5, 3.5, 3]
  aim: direction
  on_cast:
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 0.8, pitch: 1.5, at: caster}
  actions:
    - type: damage
      area: {shape: line, length: 7, width: 1.4, max: 3}
      coefficient: {base: 0.9, per_rank: 0.09}
      hit: {particle: crit, count: 6}
    - type: damage                                   # 끝 구간(균열음)
      area: {shape: circle, radius: 1.4, offset: 6, max: 2}      # offset [E8]
      coefficient: {base: 0.8, per_rank: 0.08}
      hit: {particle: sweep_attack, count: 1}
    - type: status                                   # 2.5초 < 재사용 3초: 파공만으로는 1중첩을 넘지 않는다
      area: {shape: circle, radius: 1.4, offset: 6, max: 2}
      effect: shock
      duration: 2.5
    - {type: particles, particle: dust, color: legendary, size: 1.0, shape: line, length: 7, points: 20, y: 1.2}
    - {type: particles, particle: electric_spark, shape: burst, count: 10, spread: 0.4, y: 1.2}
    - {type: sound, sound: block.note_block.snare, volume: 1.0, pitch: 1.4}
  by_weapon:                                         # [E4]
    chain_sickle:
      description:
        - 사슬낫을 크게 돌려 앞쪽 부채꼴을 벤다.
        - 베인 적은 출혈한다.
      actions:
        - type: damage
          area: {shape: cone, radius: 4.5, angle: 110}
          coefficient: {base: 1.2, per_rank: 0.12}
          hit: {particle: sweep_attack, count: 1}
        - type: status
          area: {shape: cone, radius: 4.5, angle: 110}
          effect: bleed
          duration: 4
        - {type: particles, particle: dust, color: steel, size: 1.2, shape: arc, radius: 3.8, angle: 110, points: 20, y: 1.0}
        - {type: sound, sound: block.chain.hit, volume: 1.0, pitch: 0.9}

binding_lash:
  class: lasher
  name: 휘감기
  description:
    - 채찍으로 적 하나를 휘감아 그 자리에 묶는다.
    - 묶인 적은 움직이지 못하지만 공격은 할 수 있다.
  material: string
  level: 1
  cost: [14, 13, 13, 12, 11]
  cooldown: [9, 8.5, 8, 7.5, 7]
  aim: enemy
  range: 8
  actions:
    - type: damage
      target: primary
      coefficient: {base: 0.8, per_rank: 0.08}
      hit: {particle: crit, count: 6}
    - type: status
      target: primary
      effect: bind                                   # [E5]
      duration: [1.5, 1.5, 1.75, 1.75, 2]
    - {type: particles, particle: dust, color: legendary, size: 1.0, shape: spiral, radius: 0.6, height: 1.8, turns: 3, points: 24, at: primary, y: 0}
    - {type: sound, sound: block.chain.place, volume: 0.9, pitch: 1.3, at: primary}
  by_weapon:
    chain_sickle:
      description:
        - 사슬낫을 던져 적 하나를 걸고 앞으로 끌어온다.
        - 끌려온 적은 출혈하고 느려진다.
      range: 9
      actions:
        - type: damage
          target: primary
          coefficient: {base: 0.8, per_rank: 0.08}
          hit: {particle: crit, count: 6}
        - {type: pull, target: primary, toward: caster, strength: 1.4, vertical: 0.2}   # toward [E9]
        - {type: status, target: primary, effect: bleed, duration: 4}
        - {type: status, target: primary, effect: chill, duration: 2}
        - {type: sound, sound: entity.fishing_bobber.retrieve, volume: 1.0, pitch: 0.7, at: primary}

snapback:
  class: lasher
  name: 되감기
  description:
    - 발밑을 채찍으로 내리친 반동으로 뒤로 물러나고, 착지하자마자 앞으로 후려친다.
    - 따라붙던 적은 채찍 끝에 걸려 더 큰 피해를 입는다.
  # 윈드체이서 후퇴 도약(뒤로 7칸 + 출발 자리 광역 + 신속)과 겹치지 않게, 출발 자리 광역·신속을 빼고
  # "물러나서 끝으로 맞힌다"는 채찍 거리 규칙에 묶었다. 붙은 적을 끝 구간(4.5~6.5칸)으로 되돌리는 기술이다.
  material: rabbit_foot
  level: 3
  cost: [12, 11, 11, 10, 10]
  cooldown: [12, 11, 10.5, 10, 9]
  aim: direction
  delivery:
    type: dash
    distance: 5
    ticks: 5
    backward: true
    lift: 0.3
    trail: {particle: dust, color: legendary, size: 0.8, count: 2, spread: 0.1, y: 0.5}
  on_cast:
    - {type: sound, sound: block.note_block.snare, volume: 1.0, pitch: 1.0, at: caster}
  actions:                                           # 도착 지점, 시선 방향(뒤로 물러났으니 적 쪽)
    - type: damage
      area: {shape: line, length: 7, width: 1.4, max: 2}
      coefficient: {base: 0.6, per_rank: 0.06}
      hit: {particle: crit, count: 6}
    - type: damage                                   # 끝 구간
      area: {shape: circle, radius: 1.4, offset: 5.5, max: 2}   # [E8]
      coefficient: {base: 0.7, per_rank: 0.07}
      hit: {particle: sweep_attack, count: 1}
    - {type: particles, particle: dust, color: legendary, size: 1.0, shape: line, length: 7, points: 20, y: 1.2}
    - {type: sound, sound: entity.player.attack.crit, volume: 0.9, pitch: 1.8}
  by_weapon:
    chain_sickle:
      description:
        - 사슬낫을 적에게 박고 사슬을 감아 그 앞까지 날아간다.
        - 도착하면 낫으로 베어 출혈시키고 잠시 보호막을 두른다.
      aim: enemy
      range: 10
      delivery:
        type: dash
        to_target: true                              # [E10]
        stop_short: 1.5
        distance: 10
        ticks: 6
        lift: 0.2
        trail: {particle: dust, color: steel, size: 0.8, count: 2, spread: 0.1, y: 0.8}
      on_cast:
        - {type: sound, sound: block.chain.place, volume: 1.0, pitch: 1.6, at: caster}
      actions:
        - type: damage
          target: primary
          coefficient: {base: 1.2, per_rank: 0.12}
          hit: {particle: sweep_attack, count: 1}
        - {type: status, target: primary, effect: bleed, duration: 4}
        - {type: shield, target: self, percent: {base: 0.06, per_rank: 0.01}, duration: 3}

lash_flurry:
  class: lasher
  name: 난타
  description:
    - 채찍을 쉬지 않고 휘둘러 앞쪽 직선을 연달아 때린다.
    - 묶인 적은 더 큰 피해를 입는다. 다시 누르면 멈춘다.
  material: leather
  level: 6
  cost: [20, 19, 18, 17, 16]
  cooldown: [12, 11.5, 11, 10.5, 10]
  aim: direction
  delivery:
    type: channel
    duration: [2, 2, 2.25, 2.25, 2.5]
    interval: 5
    move_factor: 0.4
  actions:
    - type: damage
      area: {shape: line, length: 6.5, width: 1.8, max: 4}
      coefficient: {base: 0.3, per_rank: 0.03}
      hit: {particle: crit, count: 3}
    - type: damage                                   # 결박 대상 +50%
      area: {shape: line, length: 6.5, width: 1.8, max: 4}
      when: {status: bind, of: target}               # [E6]
      coefficient: {base: 0.15, per_rank: 0.015}
      hit: {particle: sweep_attack, count: 1}
    - {type: particles, particle: dust, color: legendary, size: 0.8, shape: line, length: 6.5, points: 14, spread: 0.3, y: 1.1}
    - {type: sound, sound: entity.player.attack.sweep, volume: 0.5, pitch: 1.9}
  by_weapon:
    chain_sickle:
      # 제자리 회전은 뱅가드 소용돌이(집중 2→2.5초, 반경 회전)와 같은 기술이라 뺐다.
      # 사슬낫은 "걸고, 당기고, 끊고" 세 박자로 앞쪽을 끌어온다(도르카 수련 대사와 같은 리듬).
      description:
        - 사슬낫을 앞으로 세 번 던져 걸고 당긴다.
        - 앞쪽 부채꼴의 적은 맞을 때마다 앞으로 끌려온다. 다시 누르면 멈춘다.
      delivery:
        type: channel
        duration: 1.5
        interval: 10                                 # 0.5초마다 1박, 3박
        move_factor: 0.3
      actions:
        - type: damage
          area: {shape: cone, radius: 4.5, angle: 100, max: 4}
          coefficient: {base: 0.75, per_rank: 0.08}
          hit: {particle: sweep_attack, count: 1}
        - {type: pull, area: {shape: cone, radius: 4.5, angle: 100, max: 4}, toward: caster, strength: 0.35, vertical: 0}
        - {type: particles, particle: dust, color: steel, size: 1.1, shape: arc, radius: 3.8, angle: 100, points: 16, y: 1.1}
        - {type: sound, sound: block.chain.hit, volume: 0.8, pitch: 1.2}

thunderclap:
  class: lasher
  name: 벽력
  description:
    - 머리 위에서 채찍을 터뜨려 앞으로 벼락 같은 소리를 보낸다.
    - 맞은 적은 번개 피해를 입고 밀려나며 잠시 스킬을 쓰지 못한다.
  material: lightning_rod
  level: 10
  cost: [22, 21, 20, 19, 18]
  cooldown: [16, 15, 14.5, 14, 13]
  aim: direction
  actions:
    - type: damage
      area: {shape: cone, radius: 8, angle: 60}
      coefficient: {base: 1.4, per_rank: 0.14}
      element: lightning
      hit: {particle: electric_spark, count: 10}
    - {type: status, area: {shape: cone, radius: 8, angle: 60}, effect: silence, duration: 1.5}   # 침묵은 점감이 없다. 짧게 둔다
    - {type: status, area: {shape: cone, radius: 8, angle: 60}, effect: shock, duration: 4}
    - {type: knockback, area: {shape: cone, radius: 8, angle: 60}, strength: 0.5, vertical: 0.2}
    - {type: particles, particle: sonic_boom, shape: line, length: 7, points: 3, y: 1.4}
    - {type: particles, particle: electric_spark, shape: arc, radius: 6, angle: 60, points: 24, y: 1.2}
    - {type: sound, sound: entity.lightning_bolt.thunder, volume: 0.5, pitch: 1.8}
    - {type: sound, sound: block.note_block.snare, volume: 1.0, pitch: 0.7}

hook_and_reel:
  class: lasher
  name: 낚아채기
  description:
    - 지정한 곳으로 채찍을 던져 그 둘레의 적을 한가운데로 낚아챈다.
    - 한데 몰린 적은 느려진다.
  # 채찍은 적이 2칸 안에 붙으면 약해진다. 그래서 채찍 판은 시전자 쪽이 아니라 던진 자리(기준점 origin, 현재 엔진)로 모은다.
  # 사슬낫 판만 시전자 앞으로 끌어온다([E9]).
  material: fishing_rod
  level: 14
  cost: [24, 23, 22, 21, 20]
  cooldown: [18, 17, 16, 15, 14]
  aim: ground
  range: 11
  on_cast:
    - {type: sound, sound: entity.fishing_bobber.throw, volume: 1.0, pitch: 0.9, at: caster}
  actions:
    - type: delay
      ticks: 6
      telegraph_radius: 3.5
      telegraph: {particle: dust, color: legendary, size: 1.2, y: 0.15}
      actions:
        - type: damage
          area: {radius: 3.5}
          coefficient: {base: 1.0, per_rank: 0.1}
          hit: {particle: crit, count: 8}
        - {type: pull, area: {radius: 3.5}, strength: 0.8, vertical: 0.15}     # 기준점 = 던진 자리
        - {type: status, area: {radius: 3.5}, effect: chill, duration: 3}
        - {type: particles, particle: dust, color: legendary, size: 1.4, shape: ring, radius: 3.2, points: 24, y: 0.3}
        - {type: sound, sound: entity.fishing_bobber.retrieve, volume: 1.2, pitch: 0.6}
  by_weapon:
    chain_sickle:
      description:
        - 지정한 곳으로 사슬낫을 던져 그 둘레의 적을 시전자 앞까지 끌어온다.
        - 끌려온 적은 느려진다.
      actions:
        - type: delay
          ticks: 6
          telegraph_radius: 3.5
          telegraph: {particle: dust, color: steel, size: 1.2, y: 0.15}
          actions:
            - type: damage
              area: {radius: 3.5}
              coefficient: {base: 1.0, per_rank: 0.1}
              hit: {particle: crit, count: 8}
            - {type: pull, area: {radius: 3.5}, toward: caster, strength: 1.6, vertical: 0.25}   # [E9]
            - {type: status, area: {radius: 3.5}, effect: chill, duration: 3}
            - {type: particles, particle: dust, color: steel, size: 1.4, shape: ring, radius: 3.2, points: 24, y: 0.3}
            - {type: sound, sound: entity.fishing_bobber.retrieve, volume: 1.2, pitch: 0.6}

shatter_echo:
  class: lasher
  name: 파열음
  description:
    - 적 하나를 세게 후려치고, 잠시 뒤 그 소리가 되돌아와 주변을 때린다.
    - 묶인 적은 결박이 깨지며 추가 피해를 입고 뒤로 튕겨 나간다.
  material: echo_shard
  level: 18
  cost: [20, 19, 18, 17, 16]
  cooldown: [12, 11.5, 11, 10.5, 10]
  aim: enemy
  range: 9
  actions:
    - type: damage
      target: primary
      coefficient: {base: 1.6, per_rank: 0.16}
      hit: {particle: crit, count: 10}
    - type: damage                                   # 결박 연계
      target: primary
      when: {status: bind, of: target}               # [E6]
      coefficient: {base: 0.6, per_rank: 0.06}
      hit: {particle: sweep_attack, count: 2}
    - type: knockback                                # 기절 대신 밀어내기: 결박과 점감을 나누지 않고, 대상을 채찍 끝 거리로 되돌린다
      target: primary
      when: {status: bind, of: target}
      from: caster                                   # [E9] 대상 지정 스킬은 origin = 대상이라 기준점을 시전자로
      strength: 0.9
      vertical: 0.2
    - {type: remove_status, target: primary, effect: bind}      # [E7] 판정 뒤에 둔다
    - {type: sound, sound: block.note_block.snare, volume: 1.2, pitch: 1.2, at: primary}
    - type: delay
      ticks: 16
      telegraph_radius: 3
      telegraph: {particle: dust, color: legendary, size: 1.0, y: 0.15}
      actions:
        - type: damage
          area: {radius: 3, at: primary}
          coefficient: {base: 0.8, per_rank: 0.08}
          hit: {particle: sonic_boom, count: 1}
        - {type: particles, particle: dust, color: legendary, size: 1.6, shape: ring, radius: 2.8, points: 22, at: primary, y: 1.0}
        - {type: sound, sound: block.bell.resonate, volume: 0.6, pitch: 1.9, at: primary}

sonic_cage:
  class: lasher
  name: 가두리
  description:
    - 지정한 곳 둘레를 채찍 소리로 가둔다. 하나만 유지된다.
    - 안에 든 적은 매초 피해를 입고 가운데로 끌려간다.
  # 감전(매초 2초 부여 → 장판 안 전원 3중첩, 파티 전체 받는 피해 +24% 상시)과 자신 강인(뱅가드의 몫)은 뺐다.
  # 당김 0.5/초는 걸어서 빠져나올 수 있는 세기다. 가두는 것이 아니라 "모여 있게" 하는 장판.
  material: note_block
  level: 24
  cost: [32, 31, 30, 28, 27]
  cooldown: [30, 29, 28, 27, 26]
  aim: ground
  range: 12
  on_cast:
    - {type: sound, sound: entity.warden.sonic_boom, volume: 0.4, pitch: 1.9, at: origin}
  actions:
    - type: zone
      radius: 5
      duration: [6, 6, 6.5, 6.5, 7]
      interval: 20
      limit: 1
      ring: {particle: dust, color: legendary, size: 1.3, y: 0.2}
      actions:
        - type: damage
          coefficient: {base: 0.45, per_rank: 0.05}
          hit: {particle: crit, count: 3}
        - {type: pull, strength: 0.5, vertical: 0}           # 기본 기준점 = 장판 중심(현재 엔진)
        - {type: particles, particle: dust, color: legendary, size: 1.0, shape: ring, radius: 4.6, points: 28, y: 1.6}
        - {type: sound, sound: block.note_block.snare, volume: 0.6, pitch: 1.8}
```

검산(순위 1 → 5, 기존 기준 +40% · 비용 −18% 안팎): 파공 끝 1.7 → 2.38, 휘감기 0.8 → 1.12, 파열음 2.4(연계 3.0) → 3.36(4.2),
되감기(채찍) 끝 1.3 → 1.82, 난타(사슬낫) 2.25 → 3.21, 가두리 2.7 → 3.85(7초). 비용 감소율 파공 −20%, 휘감기 −21%, 가두리 −16%.
모든 재사용 대기 3–30초, 비용 10–32.
파열음 연계 3.0 은 단일 주력기 상한 2.4 를 넘지만, 휘감기(9초)를 먼저 맞혀야 하는 2스킬 연계이므로 두 스킬 합(3.8/21초)으로 본다.
또 결박을 깨면 난타의 결박 추가 피해(+1.2)를 잃는다. 휘감기 → 난타 → 파열음 순서는 결박이 1.5초라 난타 도중 풀려 연계가 안 된다.
결박 하나로 둘 중 하나만 키울 수 있다.

감전 예산: 파공 끝 1중첩 2.5초(재사용보다 짧아 혼자서는 쌓이지 않음) + 벽력 1중첩 4초. 평소 0–2중첩(받는 피해 +0–16%).
윈드체이서 사냥꾼의 표식(2중첩, 8초마다 5초)과 비슷한 파티 기여에 맞췄다. 감전 3중첩 상시는 파티 전원의 피해를 24% 올리므로 금지.

---

## 5. 윈드댄서 기본 스킬 (`content/skills/dancer.yml`)

박자 규칙: **직전에 쓴 스킬과 다른 스킬**을 쓰면 박자(`tempo`) 1중첩(최대 5, 6초, 중첩당 주는 피해 +2%. 전직 설계에서 +3% → +2%, `clazz_new_classes_advanced.md` §5 B2). **직전과 같은 스킬을
다시 쓰면 박자가 모두 끊긴다.** 대무가 박자를 모두 소모해 피해·보호막을 키운다. 장단 마당 안에 서 있으면 매초 박자가 1 쌓인다.
기본 공격은 박자를 주지도 끊지도 않는다.

끊김 규칙을 넣은 이유: "다른 스킬이면 +1"만 있으면 재사용 대기 때문에 같은 스킬을 연달아 쓸 일이 거의 없어(바람날 3초뿐) 박자가
저절로 5에 머문다. 판단이 없는 상시 +15% 는 장치가 아니다. 끊김이 있으면 짧은 재사용인 바람날을 연타하고 싶은 순간과 박자를
지키는 선택이 부딪친다. 지속 8초 → 6초도 같은 이유다.

공통 `on_cast` 첫 두 줄(대무 제외):
```yaml
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}   # [E6][E7] 같은 동작 = 끊김
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}     # [E6]
```

윈드댄서의 아군 지원은 오라클과 축이 다르다. 오라클 = 치유·정화·강화(`empower`). 윈드댄서 = 신속·공명력·보호막·박자.
윈드댄서 기본 스킬에는 치유가 없고, `empower` 는 순풍가에서 박자 3 이상일 때만 건다(오라클 공명 찬가와 같은 상시 강화 장판 금지).

| # | id | 이름 | 습득 | 공명력 | 재사용 | 형태 | 단일 계수(순위 1) | 상태 |
|---|---|---|---|---|---|---|---|---|
| 1 | `wind_blade` | 바람날 | 1 | 10→8 | 4→3 | 철선: 부채꼴 4.5·140° / 쌍선: 귀환 부채 2장 12칸 | 1.3 / 최대 1.6 | 넉백 / — |
| 2 | `fan_step` | 디딤새 | 1 | 12→10 | 8→6 | 돌진 6칸, 지나간 적 | 0.9 | 냉기 1, 자신 신속 |
| 3 | `deflect` | 가림새 | 3 | 12→10 | 10→8 / 14→12 | 철선: 막기 1.2→1.4초 + 반격 / 쌍선: 아군 보호막 반경 6 | 1.7(반격) / — | 약화·기절 0.5 / 넉백 |
| 4 | `whirling_petals` | 꽃잎 회오리 | 6 | 18→15 | 12→10 | 자신을 따라다니는 장판 4초, 반경 3.5 | 0.25 × 8 | 주변 아군 신속 |
| 5 | `gale_verse` | 순풍가 | 10 | 20→16 | 20→16 | 아군 20칸 + 자신 | — | 신속 5→7초, 아군 공명력 8%, 박자 3↑ 강화 |
| 6 | `north_wind` | 삭풍 | 14 | 22→18 | 14→12 | 철선: 부채꼴 8·70° / 쌍선: 회오리 투사체 14칸 | 1.3 / 0.9 + 0.5 | 냉기 2, 넉백 / 냉기 |
| 7 | `rhythm_circle` | 장단 마당 | 18 | 28→24 | 28→24 | 지면 12칸, 반경 6, 8→10초 | 0.25 × 8 | 아군 신속, 적 약화, 시전자 박자 매초 +1 |
| 8 | `grand_finale` | 대무 | 24 | 26→22 | 24→20 | 반경 5 피해 + 반경 8 아군 | 1.4 × (1 + 0.2·박자) | 박자 소모, 아군 보호막 |

```yaml
# 윈드댄서 기본 스킬 8종. 기본값은 철선 기준, by_weapon.twin_fans 는 쌍선을 들었을 때 덮어쓴다 [E4].
# 박자(tempo): 직전 스킬과 다른 스킬을 쓰면 1중첩, 같은 스킬이면 전부 끊김 [E6 previous_skill, E7 remove_status].

wind_blade:
  class: dancer
  name: 바람날
  description:
    - 철선을 활짝 펴며 앞쪽을 넓게 쳐 낸다.
  material: feather
  level: 1
  cost: [10, 10, 9, 9, 8]
  cooldown: [4, 4, 3.5, 3.5, 3]
  aim: direction
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: item.armor.equip_elytra, volume: 0.8, pitch: 1.6, at: caster}
  actions:
    - type: damage
      area: {shape: cone, radius: 4.5, angle: 140}
      coefficient: {base: 1.2, per_rank: 0.13}                 # 밀어내기를 빼고 1.3 → 1.2 (전직 설계 §5 B1)
      hit: {particle: sweep_attack, count: 1}
    - {type: particles, particle: dust, color: mythic, size: 1.2, shape: arc, radius: 3.8, angle: 140, points: 24, y: 1.0}
    - {type: particles, particle: small_gust, shape: arc, radius: 3.0, angle: 140, points: 5, y: 1.0}
  by_weapon:
    twin_fans:
      description:
        - 부채 두 장을 던진다. 부채는 적을 꿰뚫고 끝에서 되돌아온다.
        - 돌아오는 길에도 적을 벤다.
      delivery:
        type: projectile
        speed: 1.6
        pierce: -1
        hit_radius: 0.7
        max_distance: 12
        count: 2
        spread: 14
        return: true                                 # [E3]
        trail: {particle: cherry_leaves, count: 1, spread: 0.1}
        display: {model: fx/twin_fan, material: paper, scale: 0.6, spin: 30}
      actions:                                       # 두 장 × 왕복 = 한 대상 최대 4타. 0.6 이면 2.4/3초로 다른 직업 주력기의 두 배
        - type: damage
          target: primary
          coefficient: {base: 0.4, per_rank: 0.04}
          hit: {particle: sweep_attack, count: 1}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.5, pitch: 1.8}

fan_step:
  class: dancer
  name: 디딤새
  description:
    - 부채를 접고 앞으로 미끄러지듯 나아간다.
    - 지나친 적은 피해를 입고 느려진다. 도착하면 잠시 빨라진다.
  material: phantom_membrane
  level: 1
  cost: [12, 11, 11, 10, 10]
  cooldown: [8, 7.5, 7, 6.5, 6]
  aim: direction
  delivery:
    type: dash
    distance: 6
    ticks: 5
    lift: 0.05
    hit_radius: 1.4
    trail: {particle: cherry_leaves, count: 2, spread: 0.2, y: 0.6}
    path:
      - type: damage
        target: primary
        coefficient: {base: 0.9, per_rank: 0.09}
        hit: {particle: sweep_attack, count: 1}
      - {type: status, target: primary, effect: chill, duration: 2}
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: entity.breeze.slide, volume: 0.9, pitch: 1.4, at: caster}
  actions:
    - {type: status, target: self, effect: haste, duration: 2.5}
    - {type: particles, particle: small_gust, shape: burst, count: 6, spread: 0.6, y: 0.5}

deflect:
  class: dancer
  name: 가림새
  description:
    - 철선을 접어 앞을 가린다. 잠시 받는 피해가 크게 줄어든다.
    - 그동안 처음 맞은 공격은 되받아 친다. 반격한 적은 약해지고 잠깐 기절한다.
  material: iron_trapdoor
  level: 3
  cost: [12, 12, 11, 11, 10]
  cooldown: [10, 9.5, 9, 8.5, 8]
  aim: self
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: item.shield.block, volume: 0.6, pitch: 1.8, at: caster}
  actions:
    - type: guard                                    # [E11]
      duration: [1.2, 1.2, 1.3, 1.3, 1.4]
      reduction: 0.8
      counter_range: 6
      max_counters: 1
      counter:                                       # origin = 시전자, direction = 가해자 쪽
        - type: damage
          area: {shape: cone, radius: 4, angle: 120}
          coefficient: {base: 1.7, per_rank: 0.17}
          hit: {particle: sweep_attack, count: 2}
        - {type: status, area: {shape: cone, radius: 4, angle: 120}, effect: weaken, duration: 3}
        - {type: status, area: {shape: cone, radius: 4, angle: 120}, effect: stun, duration: 0.5}
        - {type: status, target: self, effect: tempo}                     # 반격 성공 = 박자 +1
        - {type: particles, particle: dust, color: mythic, size: 1.4, shape: arc, radius: 3.4, angle: 120, points: 22, y: 1.0}
        - {type: sound, sound: entity.breeze.deflect, volume: 1.0, pitch: 1.2}
    - {type: particles, particle: dust, color: steel, size: 1.0, shape: arc, radius: 1.0, angle: 140, points: 12, y: 1.2}
  by_weapon:
    twin_fans:
      description:
        - 부채 두 장으로 바람을 일으켜 주변 아군에게 보호막을 씌운다.
        - 가까운 적은 바람에 밀려난다.
      # 10초마다 0.8 + 5% 면 오라클 가호(18초→14초)보다 초당 보호막이 많다. 재사용을 늘리고 양을 줄였다.
      cooldown: [14, 13.5, 13, 12.5, 12]
      actions:
        - type: shield
          area: {radius: 6}
          coefficient: {base: 0.6, per_rank: 0.06}
          percent: {base: 0.04, per_rank: 0.005}
          duration: 4
          hit: {particle: small_gust, count: 2}
        - {type: knockback, area: {radius: 3, at: caster}, strength: 0.7, vertical: 0.2}
        - {type: particles, particle: gust, shape: ring, radius: 2.5, points: 6, y: 0.8}
        - {type: sound, sound: entity.wind_charge.wind_burst, volume: 0.7, pitch: 1.3}

whirling_petals:
  class: dancer
  name: 꽃잎 회오리
  description:
    - 부채를 한 번 크게 돌려 꽃잎 섞인 바람을 몸에 두른다.
    - 바람은 4초 동안 따라다니며 주변의 적을 베고, 곁의 아군을 빠르게 한다.
  # 집중형 제자리 회전은 뱅가드 소용돌이와 같은 기술이다. 윈드댄서는 회오리를 두른 채 다른 동작을 이어 가야
  # 박자가 쌓이므로, 시전자를 묶지 않는 따라다니는 장판으로 바꿨다.
  material: pink_petals
  level: 6
  cost: [18, 17, 16, 15, 15]
  cooldown: [12, 11.5, 11, 10.5, 10]
  aim: self
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
  actions:
    - type: zone
      radius: 3.5
      duration: 4
      interval: 10
      follow: true
      limit: 1
      ring: {particle: cherry_leaves, size: 1.0, y: 0.6}
      actions:
        - type: damage
          coefficient: {base: 0.25, per_rank: 0.03}
          hit: {particle: sweep_attack, count: 1}
        - {type: status, who: allies, effect: haste, duration: 1}
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 2.8, points: 10, y: 1.0}
        - {type: sound, sound: entity.breeze.whirl, volume: 0.4, pitch: 1.6}

gale_verse:
  class: dancer
  name: 순풍가
  description:
    - 짧은 노래와 함께 부채질해 아군 하나와 자신에게 순풍을 보낸다.
    - 둘 다 빨라지고, 아군은 공명력을 조금 되찾는다. 박자가 셋 이상이면 아군이 주는 피해도 늘어난다.
  material: sugar
  level: 10
  cost: [20, 19, 18, 17, 16]
  cooldown: [20, 19, 18, 17, 16]
  aim: ally
  range: 20
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
  actions:
    - {type: status, target: primary, effect: haste, duration: [5, 5, 6, 6, 7]}
    - {type: status, target: self, effect: haste, duration: [5, 5, 6, 6, 7]}
    - {type: mana, target: primary, percent: {base: 0.08, per_rank: 0.005}}       # 기존 직업에 없는 지원 축
    - {type: status, target: primary, effect: empower, duration: [5, 5, 6, 6, 7], when: {status: tempo, of: caster, min_stacks: 3}}
    # 치유(재생)는 뺐다: 오라클의 몫. 자신 강화도 뺐다: 박자(+15%)와 겹쳐 윈드댄서 혼자 +30% 가 상시가 된다.
    - {type: particles, particle: cherry_leaves, shape: spiral, radius: 0.8, height: 2.2, turns: 2, points: 24, at: primary, y: 0}
    - {type: sound, sound: block.note_block.flute, volume: 1.0, pitch: 1.4, at: primary}

north_wind:
  class: dancer
  name: 삭풍
  description:
    - 철선을 크게 휘둘러 앞으로 찬바람을 몰아친다.
    - 맞은 적은 냉기 피해를 입고 얼어붙기 시작하며 조금 뒤로 밀려난다.
  material: blue_ice
  level: 14
  cost: [22, 21, 20, 19, 18]
  cooldown: [14, 13.5, 13, 12.5, 12]
  aim: direction
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
  actions:
    - type: damage
      area: {shape: cone, radius: 8, angle: 70}
      coefficient: {base: 1.3, per_rank: 0.13}
      element: frost
      hit: {particle: snowflake, count: 8}
    - {type: status, area: {shape: cone, radius: 8, angle: 70}, effect: chill, duration: 4, stacks: 2}
    - {type: knockback, area: {shape: cone, radius: 8, angle: 70}, strength: 0.5, vertical: 0.2}   # 철선은 근접 계열: 멀리 밀면 반격·바람날이 닿지 않는다
    - {type: particles, particle: snowflake, shape: arc, radius: 6, angle: 70, points: 30, speed: 0.1, y: 1.0}
    - {type: sound, sound: entity.breeze.wind_burst, volume: 0.9, pitch: 0.8}
  by_weapon:
    twin_fans:
      description:
        - 부채 두 장을 맞부딪쳐 천천히 나아가는 찬 회오리를 보낸다.
        - 회오리에 닿은 적은 냉기 피해를 입고, 끝에서 회오리가 흩어지며 주변을 얼린다.
      delivery:
        type: projectile
        speed: 0.7
        pierce: -1
        hit_radius: 1.6
        max_distance: 14
        detonate: true
        trail: {particle: snowflake, count: 4, spread: 0.6}
        display: {model: fx/tornado, material: white_wool, scale: 1.2, spin: 40}
      actions:
        - type: damage
          target: primary
          coefficient: {base: 0.9, per_rank: 0.09}
          element: frost
          hit: {particle: snowflake, count: 6}
        - {type: status, target: primary, effect: chill, duration: 3}
      # detonate 지점(끝·벽) 전용 추가 동작 — [E3] detonate_actions
      detonate_actions:
        - type: damage
          area: {radius: 3}
          coefficient: {base: 0.5, per_rank: 0.05}
          element: frost
          hit: {particle: snowflake, count: 4}
        - {type: status, area: {radius: 3}, effect: chill, duration: 3}
        - {type: particles, particle: gust, shape: burst, count: 3, spread: 1.0, y: 0.8}

rhythm_circle:
  class: dancer
  name: 장단 마당
  description:
    - 지정한 곳에 장단을 깐다. 하나만 유지된다.
    - 안의 아군은 발걸음이 빨라지고, 적은 매초 피해를 입고 약해진다.
    - 시전자가 마당 안에 있으면 매초 박자가 쌓인다.
  material: note_block
  level: 18
  cost: [28, 27, 26, 25, 24]
  cooldown: [28, 27, 26, 25, 24]
  aim: ground
  range: 12
  on_cast:
    - {type: remove_status, target: self, effect: tempo, when: {previous_skill: same}}
    - {type: status, target: self, effect: tempo, when: {previous_skill: different}}
    - {type: sound, sound: block.note_block.bell, volume: 0.9, pitch: 1.2, at: origin}
  actions:
    - type: zone
      radius: 6
      duration: [8, 8, 9, 9, 10]
      interval: 20
      limit: 1
      ring: {particle: dust, color: mythic, size: 1.2, y: 0.15}
      actions:
        # 치유 + 강화 장판은 오라클 공명 찬가(반경 6, 8→10초, 치유 + 강화 2초)와 같은 스킬이라 뺐다.
        - {type: status, who: allies, effect: haste, duration: 2}
        - {type: damage, coefficient: {base: 0.25, per_rank: 0.03}, hit: {particle: sweep_attack, count: 1}}
        - {type: status, effect: weaken, duration: 2}
        - {type: status, target: self, effect: tempo, when: {caster_within: 6}}     # [E6]
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 5, points: 16, y: 0.4}
        - {type: sound, sound: block.note_block.hat, volume: 0.5, pitch: 1.4}

grand_finale:
  class: dancer
  name: 대무
  description:
    - 쌓인 박자를 모두 풀어 크게 한 번 춤춘다.
    - 주변의 적에게 큰 피해를 주고, 아군에게 보호막을 씌운다. 박자가 많을수록 강하다.
  material: firework_star
  level: 24
  cost: [26, 25, 24, 23, 22]
  cooldown: [24, 23, 22, 21, 20]
  aim: self
  on_cast:
    - {type: sound, sound: block.note_block.chime, volume: 1.0, pitch: 0.8, at: caster}
  actions:
    - type: damage
      area: {radius: 5, at: caster}
      coefficient: {base: 1.4, per_rank: 0.14}
      scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}    # [E7]
      hit: {particle: sweep_attack, count: 2}
    - type: shield
      area: {radius: 8}
      coefficient: {base: 0.6, per_rank: 0.06}
      percent: 0.04
      duration: 6
      scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
      hit: {particle: cherry_leaves, count: 4}
    - {type: remove_status, target: self, effect: tempo}                     # [E7] 마지막에 소모
    - {type: particles, particle: cherry_leaves, shape: sphere, radius: 4, points: 60, speed: 0.05, y: 1.0}
    - {type: particles, particle: dust, color: mythic, size: 1.8, shape: ring, radius: 5, points: 30, y: 0.2}
    - {type: sound, sound: entity.breeze.wind_burst, volume: 1.0, pitch: 1.2}
```

검산: 바람날 철선 1.3 → 1.82, 쌍선 0.4/타(최대 4타 1.6, 보통 2–3타) → 0.56(2.24), 가림새 반격 1.7 → 2.38, 꽃잎 회오리 2.0 → 2.96,
대무 박자 0/5 = 1.4 / 2.8 (순위 5: 1.96 / 3.92). 대무 5박자는 단일 상한 2.4 를 넘지만, 같은 스킬을 섞지 않고 서로 다른 스킬 5번
(약 8–10초)을 먼저 써야 하고, 그 사이 같은 스킬을 한 번이라도 되풀이하면 0 부터 다시 쌓는다. 장단 마당 안에서는 5초면 찬다.
비용 감소율: 바람날 −20%, 가림새 −17%, 장단 마당 −14%, 대무 −15%.

강화(`empower`) 예산: 윈드댄서 자신은 박자(최대 +15%)만. 아군은 순풍가(박자 3 이상, 20→16초마다 5→7초, 한 명)만. 이전 설계는
순풍가·장단 마당·대무 세 곳에서 강화를 걸어 파티 강화 가동률이 70% 를 넘었고, 박자와 합쳐 윈드댄서 혼자 +30% 였다.
강화 mechanic 은 효과 id 가 달라도 더해진다(`StatusEffectEngine.dealtMultiplier`).

---

## 6. 아이템

### 6.1 무기 계열 (`WeaponType`, 고정 접사)

| 계열 | 직업 | 배율 | 고정 접사 | 티어(ilvl 1 / 25 / 50 / 75 / 100) | 운반체 |
|---|---|---|---|---|---|
| `whip` 채찍 | 체인리퍼 | 1.0 | `implicit_whip` 방어 관통 | .026–.03 / .034–.04 / .043–.05 / .051–.06 / .068–.08 | `leather` |
| `chain_sickle` 사슬낫 | 체인리퍼 | 0.9 | `implicit_chain_sickle` 흡혈 | .009–.01 / .013–.015 / .017–.02 / .021–.025 / .025–.03 | `stone_hoe` → `iron_hoe` → `diamond_hoe` → `netherite_hoe` |
| `war_fan` 철선 | 윈드댄서 | 1.0 | `implicit_war_fan` 물리 피해 % (`physical_damage_percent`, 대검보다 한 단계 낮음) | .026–.03 / .043–.05 / .051–.06 / .068–.08 / .085–.10 | `feather` |
| `twin_fans` 쌍선 | 윈드댄서 | 0.9 | `implicit_twin_fans` 재사용 대기 감소 | .017–.02 / .026–.03 / .034–.04 / .043–.05 / .051–.06 | `paper` |

운반체는 모델이 없을 때만 보인다. 우클릭 동작이 없거나(가죽·깃털·종이) 커스텀 아이템에서 막혀 있는(괭이) 재질만 골랐다.
`lead`·`fishing_rod`·`string` 은 몹 묶기·찌 던지기·설치 동작이 있어 운반체로 쓰지 않는다(스킬 아이콘 대체 재질로만 쓴다).

### 6.2 구간별 베이스 (8구간 × 4계열 = 32, `random_drop: true`, `sell_value: 12`)

아이템 레벨 범위는 기존과 같다: fields 1–11, rustwood 12–24, dunes 25–39, tundra 40–54, mire 55–69, deep 70–84, belfry 85–99, resonant 100–150.
id = `<계열>_<구간>`, 모델 `weapon/<id>`, 태그 `[weapon, <구간>]`.

| 구간 | 채찍 `whip_*` | 사슬낫 `chain_sickle_*` | 철선 `war_fan_*` | 쌍선 `twin_fans_*` |
|---|---|---|---|---|
| fields | 소몰이 채찍 | 꼴베기 사슬낫 | 수련생의 철선 | 들꽃 쌍선 |
| rustwood | 녹철사 채찍 | 벌목꾼의 사슬낫 | 녹철살 철선 | 톱니살 쌍선 |
| dunes | 상단 호위 채찍 | 전갈꼬리 사슬낫 | 사구 놋쇠 철선 | 모래비단 쌍선 |
| tundra | 늑대가죽 채찍 | 얼음낚시 사슬낫 | 서리깃 철선 | 눈꽃 쌍선 |
| mire | 두꺼비몰이 채찍 | 갈대베기 사슬낫 | 재쫓이 철선 | 불씨 비단 쌍선 |
| deep | 잘린 촉수 채찍 | 물귀신 사슬낫 | 공허강철 철선 | 눈먼 고기 비늘 쌍선 |
| belfry | 교단 형리의 채찍 | 이름 지운 사슬낫 | 종지기 의장 철선 | 축일 무희의 쌍선 |
| resonant | 호위대장 채찍 | 도르래 사슬낫 | 파편살 철선 | 짝부름 쌍선 |

설명 문구(`flavor`):

| id | flavor |
|---|---|
| whip_fields | 들판 목동이 쓰던 것. 손잡이에 소 이름이 세 개나 새겨져 있다. |
| whip_rustwood | 녹슨 숲 울타리 철사를 꼬아 만들었다. 휘두르면 비 맞은 쇠 냄새가 난다. |
| whip_dunes | 유리 상회 호위대 지급품. 끝의 유리 구슬이 터질 때마다 모래 짐승이 먼저 놀란다. |
| whip_tundra | 서리 늑대 가죽은 얼어도 갈라지지 않는다. 소리는 두 배로 멀리 간다. |
| whip_mire | 늪지기들이 두꺼비를 몰던 가시 채찍. 가시 사이에 낀 재는 씻어도 안 빠진다. |
| whip_deep | 잘라 낸 촉수가 아직도 손목을 감으려 든다. 장갑을 끼고 쥘 것. |
| whip_belfry | 교단 형리는 채찍을 소리 없이 휘두르는 법을 익혔다. 이건 반대로 쓰려고 빼앗아 온 것이다. |
| whip_resonant | 유리 상회 호위대장이 은퇴하면서 내놓은 채찍. 끝에 매단 공명편이 공기를 찢을 때마다 짧게 따라 운다. |
| chain_sickle_fields | 원래는 도랑 건너 풀을 베던 연장이다. 들쥐가 풀보다 많아진 뒤로 쓰임이 바뀌었다. |
| chain_sickle_rustwood | 쇠로 굳은 덩굴은 가까이서 베면 튕겨 나온다. 그래서 벌목꾼은 사슬부터 던진다. |
| chain_sickle_dunes | 프리즘 전갈 꼬리 마디를 사슬로 이었다. 독은 다 뺐다고 상인이 맹세했다. 두 번. |
| chain_sickle_tundra | 얼음 구멍에 던져 넣고 큰 고기를 끌어올리던 갈고리에 낫날을 달았다. 사슬에 성에가 앉으면 감는 소리가 달라진다. |
| chain_sickle_mire | 늪 사람들은 이걸로 갈대를 벤다고 했다. 갈대에 왜 피가 묻었는지는 말하지 않았다. |
| chain_sickle_deep | 갈고리가 걸린 것을 놓지 않는다. 가끔은 쥔 사람도. |
| chain_sickle_belfry | 교단 처형인의 사슬낫. 사슬 마디마다 지워진 이름이 하나씩 있다. |
| chain_sickle_resonant | 사슬을 감을 때 들리는 소리가 종을 감아올리던 도르래 소리와 같다. |
| war_fan_fields | 부채살 다섯 개 중 두 개는 나무다. 돈이 모자랐던 모양이다. |
| war_fan_rustwood | 녹슨 톱니바퀴 살을 펴서 만들었다. 접을 때마다 끼익 소리가 난다. |
| war_fan_dunes | 사구 상인들이 햇볕 가리개로 팔던 놋쇠 부채. 칼을 막는 데 더 많이 쓰였다. |
| war_fan_tundra | 살 끝에 서리 깃을 달았다. 부치면 입김이 하얗게 보인다. |
| war_fan_mire | 늪 장례 행렬 맨 앞에서 재를 쫓던 부채. 아직도 그을음 냄새가 난다. |
| war_fan_deep | 펴면 안쪽 면이 아무것도 비추지 않는다. 그래서 막아 낸 칼날도 보이지 않는다. |
| war_fan_belfry | 기사단 의장대 부채잡이의 것. 살마다 타종 순서가 새겨져 있다. |
| war_fan_resonant | 접힌 채로 받아 내고, 받아 낸 다음에 편다. 살 사이에 박힌 공명편이 그때마다 한 음씩 낸다. 음은 매번 다르다. |
| twin_fans_fields | 들판 축제 때 아이들이 들고 돌던 부채. 한 장은 언니 것이었다. |
| twin_fans_rustwood | 부채살 대신 얇은 톱니를 끼웠다. 던지면 돌면서 운다. |
| twin_fans_dunes | 모래비단은 유리 가루를 섞어 짠다. 해가 들면 부채가 먼저 반짝인다. |
| twin_fans_tundra | 눈꽃 무늬를 오려 냈다. 그 구멍으로 바람이 휘파람을 분다. |
| twin_fans_mire | 늪 사람들은 장례 때 불씨를 비단에 싸서 옮긴다. 그 비단으로 만든 부채라 던지면 재가 꼬리처럼 날린다. |
| twin_fans_deep | 심연 바닥에 사는 눈먼 물고기 비늘을 이어 붙였다. 돌아올 때 미끄러운 소리가 난다. |
| twin_fans_belfry | 종탑 축일 무희들이 쓰던 쌍선. 교단이 축일을 없앤 뒤 몇 벌만 남았다. |
| twin_fans_resonant | 두 장이 서로를 부르며 돌아온다. 한 장만 던지면 다른 한 장이 손에서 떤다. |

### 6.3 무작위 접사 가중치 (각 접사 `weights` 에 키 추가)

무기 종류 키가 없으면 그 계열은 무작위 접사를 못 굴린다(WeaponFamilyTest: 접두 ≥ 8, 접미 ≥ 4). 기존 계열을 기준으로 복사한다.

| 새 키 | 기준 행 | 차이 |
|---|---|---|
| `whip` | `bow` | `strength` 10 추가, `armor_penetration` 키는 둬도 고정 접사 그룹이 막는다 |
| `chain_sickle` | `daggers` | `strength` 12 추가, `crit_chance` 10, `thorns` 4 |
| `war_fan` | `bellhammer` | `holy_damage_percent` 14 → 4, `physical_damage_percent` 14, `frost_damage_percent` 8, `dexterity` 12, `healing_percent` 8 |
| `twin_fans` | `bellstaff` | `holy_damage_percent` 14 → 4, `physical_damage_percent` 10, `frost_damage_percent` 8, `dexterity` 10, `mana_regen` 10 |

방어구: `prefix_spirit` 의 `robe` 가중치 6 → 18(중갑과 같게). 아르카나의 보조 능력치도 정신이라 아르카나에게도 맞는 조정이다.

### 6.4 전설 고유 무기 (직업당 3, 최소 iLvl 25 / 55 / 85 — 기존 규칙)

기존 12종은 주 계열에만 있다. 신규 직업은 다양성 원칙(§0.2)에 따라 3자루 중 하나를 보조 계열에 둔다. 고유 접사 2개는 기존 티어
모양을 그대로 따른다(주능력치 71–84 / 87–102 / 102–120 등). 고정 접사와 같은 스탯은 고르지 않았다(그룹 충돌).

| id | 이름 | 계열 | iLvl | 운반체 | 고유 접사 1 | 고유 접사 2 |
|---|---|---|---|---|---|---|
| `dune_thunder` | 사구의 천둥 | 채찍 | 25–150 | leather | `dexterity` 71–84 / 87–102 / 102–120 | `crit_damage` .268–.315 / .325–.383 / .383–.45 |
| `mire_reaper` | 늦은 추수 | 사슬낫 | 55–150 | diamond_hoe | `physical_damage_percent` .208–.245 / .253–.297 / .297–.35 | `attack_speed_percent` .131–.154 / .145–.17 / .17–.2 |
| `breaking_note` | 깨지는 음 | 채찍 | 85–150 | leather | `crit_damage` .361–.425 / .425–.5 (85/100) | `elite_damage_percent` .253–.297 / .297–.35 |
| `pilgrims_breeze` | 첫 춤 | 철선 | 25–150 | feather | `spirit` 71–84 / 87–102 / 102–120 | `dodge_chance` .048–.056 / .058–.068 / .068–.08 |
| `snowfall_duet` | 자매 부채 | 쌍선 | 55–150 | paper | `frost_damage_percent` .208–.245 / .253–.297 / .297–.35 | `move_speed_percent` .066–.078 / .072–.085 / .085–.1 |
| `last_dance` | 마지막 춤 | 철선 | 85–150 | feather | `skill_damage_percent` .181–.212 / .212–.25 | `healing_percent` .181–.212 / .212–.25 |

| id | flavor | 고유 효과(전설 능력 시스템이 생기면 — 현재 엔진 없음) |
|---|---|---|
| dune_thunder | 유리 상회 첫 대상단주의 채찍. 이 소리가 나면 도적들이 짐을 버리고 달아났다고 한다. 달아난 쪽이 상회였다는 말도 있다. | 파공·기본 공격 끝 타격이 번개 피해, 감전 2중첩 |
| mire_reaper | 늪 마을은 추수가 늦다. 다른 데가 다 거둔 초겨울에야 이 낫을 들고 나간다. 무엇을 거두는지는 아무도 묻지 않는다. | 사슬낫 3타 끌기가 출혈 중인 적을 처치하면 최대 생명력 3% 회복 |
| breaking_note | 침묵의 날 종이 갈라질 때 난 소리를 엮었다는 채찍. 쳐 보면 안다. 귀보다 이가 먼저 아프다. | 파열음이 결박된 적에게 반드시 치명타 |
| pilgrims_breeze | 순례단 첫 춤꾼이 들판 끝에서 주웠다는 부채. 펼 때마다 어디선가 풀 냄새가 난다. | 가림새 반격 성공 시 반경 8 아군에게도 박자 효과(강화 3%) 5초 |
| snowfall_duet | 설원 마을 두 자매가 한 장씩 나눠 들던 쌍선. 한 장은 돌아오지 않았다가, 봄에 돌아왔다. | 돌아오는 부채가 냉기 1중첩 |
| last_dance | 종탑 축일의 마지막 무희가 교단 앞에서 끝까지 접지 않았다는 철선. | 대무가 박자를 절반(내림)만 소모 |

### 6.5 세트

신규 직업 전용 세트는 이번 범위가 아니다(§11). 기존 4세트는 직업 무관 방어구 부위라 장착은 되지만 세트 무기 부위는 기존 계열뿐이다.

---

## 7. 공명 자세 · 시작 장비

- 자세: 기존과 같다(F 진입, 무기는 `stance.anchor-slot`, 1–5 시전). 휘두르기 계열과 쌍선 모두 `quick_cast: true`(우클릭 = 1번 칸).
- 시작 스킬: 체인리퍼 `air_crack`(1번) · `binding_lash`(2번), 윈드댄서 `wind_blade`(1번) · `fan_step`(2번). 순위 1, 무료.
- 시작 장비: 선택 계열의 `<계열>_fields`(일반, iLvl 1, 자세 고정 칸) + 해당 방어구 fields 4부위 + 물약(체인리퍼 생명력 5·공명력 3,
  윈드댄서 생명력 4·공명력 5).

24레벨 권장 배치(5칸, 스킬 창 기본 추천):

| 직업 · 계열 | 1 | 2 | 3 | 4 | 5 | 운용 |
|---|---|---|---|---|---|---|
| 체인리퍼 · 채찍 | 파공 | 휘감기 | 파열음 | 되감기 | 벽력 / 가두리 | 휘감기 → 파열음(결박을 깨 끝 거리로 튕김), 붙으면 되감기로 물러나며 끝 타격 |
| 체인리퍼 · 사슬낫 | 파공 | 휘감기 | 난타 | 되감기 | 낚아채기 / 가두리 | 되감기로 들어가 낚아채기로 모으고 난타 |
| 윈드댄서 · 철선 | 바람날 | 가림새 | 디딤새 | 꽃잎 회오리 | 대무 | 막기 반격 사이사이 다른 동작으로 박자 5 → 대무 |
| 윈드댄서 · 쌍선 | 바람날 | 순풍가 | 가림새(바람막이) | 장단 마당 | 대무 / 삭풍 | 뒤에서 마당을 깔고 박자 유지, 대무로 파티 보호막 |

---

## 8. 밸런스 비교 (순위 1, 공격 속도·재사용 대기 감소 0%, 공명력 무시)

지속 = 단일 대상 피해 스킬 5개의 `계수 / 재사용 대기` 합(지속 피해 포함, 버프 제외). 순간 = 처음 6초에 넣을 수 있는 단일 계수 합.
생존·유틸은 5점 척도(방어구, 회피·보호막·이동기, 제어·아군 지원).

| 직업 · 계열 | 지속(계수/초) | 순간(6초) | 기본 공격 WD/s · 사거리 | 생존 | 제어 | 아군 지원 | 특징 |
|---|---|---|---|---|---|---|---|
| 뱅가드 · 대검 | 1.21 | 10.9 | 1.0 · 3 | 5 | 3 | 2 | 광역 근접, 도발 |
| 윈드체이서 · 활 | 1.23 | 12.6(지속 포함) | 1.0 · 원거리 | 2 | 3 | 1 | 거리 유지, 지속 피해 |
| 아르카나 · 지팡이 | 1.51 | 13.8 | 0.88 · 22 | 1 | 2 | 0 | 최고 광역·지속, 가장 약한 몸 |
| 오라클 · 종망치 | 0.80 | ≈6 | 1.0 · 3 | 4 | 2 | 5 | 치유·보호막 |
| **체인리퍼 · 채찍** | **1.17** (+감전 ≈5%) | **10.9**(결박 연계) | 1.11 · 6.5(끝) | 3 | **4** | 1 | 단일 연계 폭딜, 시전 끊기, 중거리 |
| **체인리퍼 · 사슬낫** | 0.88 (+출혈, 움직일 때만) | 9.0 | 0.94 · 4.5(3명) | 3.5(흡혈) | 4 | 1 | 끌어 모으기, 출혈, 광역 기본 공격 |
| **윈드댄서 · 철선** | 0.99(박자 평균 +12%) | 9.0 | 1.00 · 3.8(3명) | 3(막기) | 2 | 2 | 막기 반격, 근접 하이브리드 |
| **윈드댄서 · 쌍선** | 0.90(박자 평균 +12%) | 7.5 | 1.03 · 12(관통) | 2 | 2 | **4** | 중거리, 신속·공명력·보호막 |

기본 공격 열(WD/s)은 계열 피해 배율(`WeaponType.damageFactor`)을 곱한 값이다. 처음 표는 근접 기본 공격을 초당 4회로 잘못 잡아
뱅가드·오라클을 4.0 으로 적었고, 그 기준에 맞춘 채찍 1.67·사슬낫 1.5·철선 2.33 이 실제로는 기존 계열(0.64–1.12)의 1.5–2.3배였다.
저레벨 피해의 75–85% 가 기본 공격이라 `DpsSimulator` 레벨 10 단일 대상에서 채찍 +45%, 철선 +97% 로 나왔다(특성 없이 비교).
최종 QA 에서 채찍 재사용 0.6→0.9초, 사슬낫 0.5→0.8초, 철선 계수 0.85→0.45·재사용 0.45→0.65초·대상 4→3 으로 낮춰
레벨 5–30 단일 대상이 기존 4직업 평균의 −17~+17% 안에 든다(기존 계열 범위 −24~+16%).

해석:
- 체인리퍼는 지속 피해가 뱅가드·윈드체이서와 비슷하고, 결박 연계를 맞히면 순간 피해가 뱅가드와 같다. 대신 제어가 가장 넓다
  (결박·침묵·끌어오기·모으기). 강제 정지는 결박 하나뿐이고 기절이 없다. 경갑이라 몸은 윈드체이서와 같고 뱅가드보다 약하다
  (채찍은 거리, 사슬낫은 흡혈·보호막으로 버틴다).
- 윈드댄서는 피해는 중간, 아군 지원이 오라클 다음이다. 오라클이 **치유·강화**로 버티게 한다면 윈드댄서는 **신속·공명력·보호막**으로
  빨리 끝내게 한다. 로브지만 가림새(80% 감소)와 디딤새·신속으로 아르카나보다 버틴다.
- 수치 근거(순위 1): 채찍 지속 = 파공 .425 + 난타(결박) .30 + 파열음 .25 + 되감기 .108 + 휘감기 .089. 사슬낫 = 파공 .30 + 파열음 .20 +
  난타 .19 + 되감기 .10 + 휘감기 .089. 철선 = 바람날 .325 + 가림새 .17 + 꽃잎 .167 + 대무(5박) .117 + 디딤새 .11, 박자 평균 +12%.
  쌍선 = 바람날(3타) .30 + 꽃잎 .167 + 대무 .117 + 디딤새 .11 + 삭풍 .10, 박자 평균 +12%.
- 같은 직업 안에서 계열 차이: 채찍은 단일·거리·치명, 사슬낫은 광역·끌기·흡혈. 철선은 근접 막기·피해, 쌍선은 중거리·지원.
- 순위 5에서 모든 수치는 약 +40% 로 같이 오르므로 비율은 유지된다. 전직·특성·각인이 들어오면 다시 맞춘다(clazz.md §9).

---

## 9. 필요한 엔진 기능 (없음 → 추가)

| # | 기능 | 위치 | 내용 |
|---|---|---|---|
| E1 | `basic: swing` 휘두르기 기본 공격 | `clazz.model.WeaponFamily`(`BasicAttack.SWING`, `Swing` 레코드), `ClassParser`, `StanceController`, `SkillEngine` | 좌클릭(공중·블록)과 `PrePlayerAttackEntityEvent`(취소 후 대체)에서 발동. 키: `shape`(line/cone), `reach`, `width`/`angle`, `max_targets`, `secondary_factor`, `coefficient`, `cooldown`(÷(1+공격 속도), 최소 `casting.bolt-min-interval`), `tip{from, coefficient, crit_bonus}`, `close{within, factor}`, `combo{every, window, coefficient?, actions?, bolt?}`, `trail`, `hit`, `tip_hit`, `sounds`, `tip_sounds`, `combo_sounds`. 피해 `DamageType.MELEE`(흡혈·가시 대상), 원소 물리, 시선 차단 검사. 콤보 카운터는 `CasterState`(창 지나면 0). 마력탄과 같은 행동 제약(사망·기절·시전 중·이동 연출 중 불가). |
| E2 | 마력탄 확장 | `WeaponFamily.Bolt`, `SkillEngine.boltDef` | `pierce`(−1 무제한), `return`(E3 와 같은 귀환), `display`(투사체 ItemDisplay). 귀환 시 같은 대상은 왕복 한 번씩만. |
| E3 | 투사체 `return: true`, `detonate_actions` | `Delivery.Projectile`, `SkillParser`, `SkillRuntime` | 최대 거리·벽에서 방향을 바꿔 **시전자의 현재 위치**로 같은 속도로 돌아온다. 관통 횟수는 돌아올 때 다시 채운다. 대상별 왕복 각 1회 명중. 시전자 1칸 안에 오면 사라진다. `detonate_actions` 는 끝·벽 지점에서만 실행(기존 `detonate` 는 `actions` 를 그 지점에서도 실행). |
| E4 | 무기 계열별 덮어쓰기 `by_weapon` | `SkillDef`(계열 → 변형 맵), `SkillParser`, `SkillEngine.cast`, `SkillDescriber`, `ClassContentValidator` | 키: `description, aim, range, cost, cooldown, cast_time, delivery, on_cast, actions`. 시전 시점 `ClassService.heldFamily(session)`(없으면 `chosenWeapon`)으로 고른다. 재사용 대기는 스킬 단위로 공유. 툴팁·스킬 창은 현재 계열 변형을 보여 주고 "계열에 따라 달라짐" 표시. 검증: 계열이 스킬 직업의 계열인지, 변형도 동작이 있는지. |
| E5 | 상태 mechanic `root` + 정의 `bind` | `combat.status`(`StatusMechanic.ROOT`), `status_effects.yml` | 이동 속도 −100%, 점프 0, 공격·시전 가능. 몬스터는 경로 탐색만 멈춤(사거리 안 공격 가능). `StatusMechanic.control()` 에 넣어 기절·빙결과 같은 점감 창을 공유한다(15초, 100→50→25%→면역 — 결박 → 기절 연계를 일부러 막는다), 등급별 제어 저항, 보스 면역. 플레이어 대상 결박은 최대 1초. 정의: `bind: {mechanic: root, duration: 1.5, max-duration: 3, refresh: keep, tick-interval: 5, particle: crit}`. 언어 키 `combat.effect.bind.name: 결박`, `.desc: 이동할 수 없다.` |
| E6 | 동작 조건 `when` | `SkillAction`(공통 필드), `ActionExecutor` | `{status, of: target|caster, min_stacks}` — area 동작은 대상마다 판정. 키 이름을 `on` 으로 두지 않는다: Bukkit YAML(YAML 1.1)은 `on:` 키를 불리언 `true` 로 읽는다(실측: `{status: bind, on: target}` → 키 `[status, true]`). `{previous_skill: different | same}` — 직전에 **시전 완료한** 스킬 id 와 다를 때 / 같을 때(on_cast 판정, 기본 공격은 기록하지 않음, 시전 실패·취소도 기록하지 않음, `CasterState.lastSkill`). 첫 시전(기록 없음)은 different. `{caster_within: r}` — 장판 동작에서 시전자가 장판 중심 r 칸 안일 때. |
| E7 | `remove_status` 동작, `scale_by_stacks` | `SkillAction.RemoveStatus`, `Damage/Heal/Shield` 필드 | `remove_status: {effect, stacks: 0(=전부), target/area}`. `scale_by_stacks: {status, of: caster|target, per_stack, max}` → 계수 × (1 + per_stack × min(중첩, max)). 같은 동작 목록 안에서 앞쪽 동작이 먼저 판정하므로 소모는 마지막에 둔다. |
| E8 | 범위 `offset` | `Selector`(필드), `SkillParser`, `TargetFinder` | circle 기준점을 수평 시선 방향으로 N칸 앞으로 옮긴다(채찍 끝). 파티클 `at` 에도 같은 키(선택). |
| E9 | 끌기·밀기 기준점, PvP 보정 | `SkillAction.Knockback` | pull `toward: origin(기본) | caster`, knockback `from: origin(기본) | caster`. 현재 엔진은 origin 고정(대상 지정 스킬에서 origin = 대상 → 움직이지 않음). `players: false` — 플레이어 대상 제외(사슬낫 기본 공격 3타 끌기). 플레이어 대상 끌기·밀기 세기 ×0.5(모든 직업 공통, combat 설정 `pvp-displacement-factor`). 기본 공격 끌기가 PvP 에 들어가면 1.5초마다 상대를 끌어 붙여 도주·거리 유지가 불가능해진다. |
| E10 | 대상 돌진 `dash.to_target` | `Delivery.Dash`, `SkillRuntime` | `aim: enemy` 와 함께. 거리 = min(`distance`, 대상까지 − `stop_short`). 도착 시 `actions` 의 primary = 그 대상. 대상이 없으면 시전 실패(기존 "대상 없음" 피드백). |
| E11 | 막기 반격 `guard` 동작 | `SkillAction.Guard`, `clazz` 의 `RpgDamageEvent` 리스너(전투 공개 이벤트만 사용) | 지속 동안 받는 피해 × (1 − reduction)(DOT·ENVIRONMENT·TRUE 제외). 가해자가 `counter_range` 안이면 첫 `max_counters` 번 `counter` 동작을 다음 틱에 실행(origin = 시전자, direction = 가해자 쪽 수평). 자기 피해 표시에 "막기" 문구, 소리. `CasterState.guardUntil`. 기절·침묵 시 해제하지 않는다(이미 발동한 자세). |
| E12 | 직업·계열 등록 | `WeaponType`(+4: `WHIP("lasher",1.0)`, `CHAIN_SICKLE("lasher",0.9)`, `WAR_FAN("dancer",1.0)`, `TWIN_FANS("dancer",0.9)`), `ArmorType`(LIGHT += lasher, ROBE += dancer), `ClassContentValidator.REQUIRED_CLASSES`(+lasher, dancer — 생성 화면 순서), 테스트 `WeaponFamilyTest`·`ClassContentTest` 의 직업 목록, `ClassListScreen`(4개/쪽 → 2쪽, 또는 6칸 배치) | |

콘텐츠만으로 되는 것: `tempo` 상태(기존 `empower` mechanic, 중첩 합산은 `StatusEffectEngine.dealtMultiplier` 가 mechanic 별로 더한다).
```yaml
tempo:
  mechanic: empower
  harmful: false
  icon: icon.status.tempo
  max-stacks: 5
  duration: 6
  max-duration: 6
  refresh: refresh
  magnitude: 0.03
  cleansable: false
  tick-interval: 20
```
언어 키 `combat.effect.tempo.name: 박자`, `.desc: 주는 피해 +<value> (<stacks>/<max>)`.

E1·E2 없이 출시해야 하면 §3.5 대체값을 쓴다. E4 가 없으면 `by_weapon` 을 무시하고 기본(채찍·철선) 동작만 쓴다 — 사슬낫·쌍선의
스킬 차이가 사라지므로 E4 는 E1 다음 우선순위다. 권장 순서: E12 → E5 → E9 → E4 → E1 → E6·E7 → E8 → E3·E2 → E10 → E11.

---

## 10. 전직 방향 (30레벨, 수치는 class-advanced 단계에서)

| 전직 | 정체성 | 전직 스킬 3 (방향) | 패시브 6 (방향) | 선호 계열 |
|---|---|---|---|---|
| 소울바인더 `binder` | 여럿을 묶고 모으는 제어 | 부채꼴 다중 결박, 결박된 적끼리 사슬로 이어 함께 끌기, 결박 대상 주변 침묵 장판 | 결박 시간 +, 끌어오기 거리 +, 끌려온 적 약화, 결박 대상이 받는 피해 +, 사슬낫 3타 끌기 대상 +1, 낚아채기 재사용 감소 | 사슬낫 |
| 템페스트 `thunderlash` | 끝 타격·번개·처형 | 번개 균열음(긴 직선 단일), 감전 중첩 폭발, 체력 낮은 적 처형 일격 | 끝 구간 확대, 끝 타격 치명 피해 +, 감전 지속 +, 결박 대상 치명 확률 +, 파공 재사용 초기화 확률, 번개 피해 % | 채찍 |
| 게일댄서 `bladedancer` | 막고 되받는 근접 | 연속 반격 자세(막기 3회), 박자 소모 질풍 연참, 바람날 회오리 돌진 | 반격 피해 +, 가림새 창 +, 박자당 치명 확률, 반격 성공 시 재사용 감소, 철선 3타 바람날 관통 +, 박자 지속 +2초 | 철선 |
| 하모니스트 `rhythmist` | 박자를 파티에 나눠 줌 | 파티 박자 공유 노래, 아군 순간이동 춤(교대), 넓은 보호 장단 | 아군에게 박자 효과 일부 공유, 장단 마당 반경 +, 순풍가 대상 +1, 보호막량 +, 신속 효과 +, 대무 뒤 박자 일부 유지 | 쌍선 |

전직 설계 제약(설계 검토에서 추가, class-advanced 단계가 지킨다):
- 점감을 줄이거나 무시하는 패시브 금지. 점감은 무한 제어를 막는 유일한 장치다.
- 상태이상 최대 중첩(`max-stacks`)은 상태 정의 하나에 묶여 전 직업 공용이다. "최대 중첩 +" 류는 엔진이 표현하지 못한다.
  지속·부여 중첩·별도 상태 id 로 설계한다.
- 기본 공격(특히 사슬낫 3타)에 결박·기절 확률을 넣지 않는다. 0.5초 간격 광역 기본 공격에 제어 확률이 붙으면 점감 창이 늘 차 있어
  다른 아군의 기절까지 무효가 된다. 소울바인더의 결박은 전직 스킬(재사용 있는 것)에서만 건다.
- 하모니스트는 치유를 받지 않는다. 지원 축은 박자 공유·신속·공명력·보호막.

---

## 11. 아트 목록 (`docs/ART.md` 규약: 팔레트 색만, 외곽선 `ink.1`, 광원 좌상단)

### 11.1 무기 모델 (`resona:weapon/<id>`, 16×16, 32종)

| 계열 | 쥐는 자세 | 실루엣 뼈대 |
|---|---|---|
| 채찍 | `handheld` | 손잡이 왼쪽 아래(1,13)~(4,10), 가죽 끈이 오른쪽 위로 크게 한 번 휘고 끝에서 작은 고리. 끝 장식(구슬·가시·촉수)이 구간 테마 |
| 사슬낫 | `handheld` | 오른쪽 위 짧은 자루 + 안쪽으로 굽은 낫날, 자루 끝에서 왼쪽 아래로 늘어진 사슬 고리 3–4개 + 추 |
| 철선 | `handheld` | 반쯤(약 90°) 편 쇠부채, 사북(축)이 손 쪽(왼쪽 아래). 살 5–7개, 끝 테두리 금속 |
| 쌍선 | `handheld` | 활짝 편 부채 두 장(앞 장 + 좌우 반전한 뒤 장, 쌍단검과 같은 겹침). 비단 면 무늬가 구간 테마 |

| 구간 | 재료 언어(무기 배치 A·B 와 공유) | 채찍 | 사슬낫 | 철선 | 쌍선 |
|---|---|---|---|---|---|
| fields | 물푸레·노끈·황갈 가죽 | 가죽 끈 + 노끈 감은 나무 손잡이 | 녹 안 슨 낫 + 밧줄(사슬 대신) | 나무 살 둘 섞인 철 부채 | 들꽃 무늬 무명 |
| rustwood | 부식 철·톱니 | 꼰 녹 철사 + 톱니 끝 | 톱니 낫날 + 녹 사슬 | 톱니바퀴 살 | 톱니 테두리 |
| dunes | 놋쇠·모래천·유리 | 모래색 가죽 + 끝 유리 구슬 | 호박빛 전갈 꼬리 마디 | 놋쇠 면 + 햇살 무늬 | 모래비단 + 프리즘 반짝임 |
| tundra | 서리 강철·얼음 | 흰 늑대 가죽 + 얼음 끝 | 서리 발톱 날 + 흰 서리 사슬 | 서리 깃 달린 강철 살 | 눈꽃 오림 무늬 |
| mire | 그을음·불씨 | 그을린 가시 채찍 | 그을음 낫 + 불씨 금 | 재 묻은 장례 부채 + 불씨 테 | 불씨 비단 + 탄 모서리 |
| deep | 공허 강철·보라 균열·촉수 | 빨판 달린 촉수 | 보라 갈고리 + 공허빛 사슬 | 검은 면(반사 없음) + 보라 균열 | 보라 비늘 |
| belfry | 검은 철·금·루비(교단) | 금 고리 마디 + 소리 없는 검은 끝 | 금 새김 처형 낫 | 금 테 의장 부채 + 종 문장 | 금 테 + 루비 술 |
| resonant | 금·청록 결정 | 청록 결정 마디 끝 | 결정 낫날 + 금 사슬 | 결정 살 + 금 사북 | 청록 결정 비단 + 금 테 |

### 11.2 전설 무기 (3D + 16×16 아이콘, 6종)

| id | 3D 모델 | 아이콘 |
|---|---|---|
| dune_thunder | 놋쇠 손잡이 + 모래 가죽, 끝마다 번갯빛 유리 구슬 셋(발광 12), 끈에 금 고리 | 휘는 끈 + 노란 번개 구슬 |
| mire_reaper | 그을음 강철 큰 낫 + 녹 사슬, 사슬 끝 작은 종추 | 낫 + 늘어진 녹 사슬 |
| breaking_note | 흰 금 손잡이, 끈 마디마다 청록 균열(발광 15), 끝이 갈라진 종 입술 모양 | 끈 끝 금 간 종 조각 |
| pilgrims_breeze | 물푸레 살 + 들꽃 비단을 덧댄 철선, 사북에 초록 리본 | 반쯤 편 부채 + 초록 리본 |
| snowfall_duet | 눈꽃 오림 비단 쌍선, 한 장은 흰색 한 장은 옅은 하늘색 | 엇갈린 흰·하늘 부채 |
| last_dance | 검은 옻칠 살 + 금 의장 테, 펼친 면에 종탑 실루엣 | 금 테 검은 부채 + 종탑 |

### 11.3 스킬 아이콘 (`resona:skill/<id>` 16×16 + 글리프 `icon.skill.<id>`, 16종)

테두리 색: 체인리퍼 `legendary`, 윈드댄서 `mythic`.

| 모델 | 설명 | 모델 | 설명 |
|---|---|---|---|
| `skill/air_crack` | 직선 끝에서 터지는 흰 균열 별 | `skill/wind_blade` | 초승달 모양 바람 칼날 |
| `skill/binding_lash` | 사람 실루엣을 감은 호박색 끈 | `skill/fan_step` | 접힌 부채와 뒤로 끌리는 꽃잎 줄 |
| `skill/snapback` | 뒤로 휘는 끈 + 튕기는 발 | `skill/deflect` | 접힌 철선에 부딪혀 꺾이는 화살 |
| `skill/lash_flurry` | 겹친 채찍 호 셋 | `skill/whirling_petals` | 원을 그리는 분홍 꽃잎 |
| `skill/thunderclap` | 머리 위 채찍과 노란 음파 | `skill/gale_verse` | 음표와 초록 바람 줄기 |
| `skill/hook_and_reel` | 갈고리에 걸려 끌려오는 세 점 | `skill/north_wind` | 하늘색 찬바람 부채꼴 + 눈송이 |
| `skill/shatter_echo` | 금 간 원과 되돌아오는 호 | `skill/rhythm_circle` | 바닥 원 안의 북과 음표 |
| `skill/sonic_cage` | 원형 음파 벽 안의 점 | `skill/grand_finale` | 활짝 편 부채 뒤 다섯 점 후광 |

### 11.4 문장·전직·상태·효과

| 에셋 | 크기 | 설명 |
|---|---|---|
| `gui/class/lasher`, `icon.class.lasher.emblem` | 16×16 | 금 간 종 테두리를 가로지르는 호박색 채찍 곡선(끝에 흰 균열 별) |
| `icon.class.lasher` | 9×9 | 같은 모티프 축약: 휘는 끈 + 끝 별 |
| `gui/class/dancer`, `icon.class.dancer.emblem` | 16×16 | 반쯤 편 장밋빛 부채 + 위로 오르는 바람 호 두 줄 |
| `icon.class.dancer` | 9×9 | 부채 + 바람 호 한 줄 |
| `spec/binder` · `spec/thunderlash` · `spec/bladedancer` · `spec/rhythmist` | 16×16 | 사슬로 묶인 두 점 / 번개 감은 채찍 끝 / 엇갈린 철선과 칼날 / 북채와 음표 고리 |
| `icon.status.bind` (+`@hud`) | 8×8 | 발목을 감은 호박색 끈 |
| `icon.status.tempo` (+`@hud`) | 8×8 | 장밋빛 음표 + 작은 박 점 |
| `fx/twin_fan` | 16×16 평면, 회전 | 편 부채 한 장(쌍선 투척·기본 공격) — 대체 `paper` |
| `fx/tornado` | 3D 권장(높이 1.5) 또는 16×16 빌보드 | 흰·하늘 회오리 — 대체 `white_wool` |
| `fx/wind_crescent`(선택) | 16×16 평면 | 철선 3타 바람날 디스플레이 |

캐릭터 생성 화면 배너·카드 색: 체인리퍼 = `legendary` 램프(호박) 강조 + `leather` 바탕 무늬, 윈드댄서 = `mythic` 램프(장미) 강조 +
`cloth` 바탕 무늬. 둘 다 금 테(`gold`)는 기존 카드와 같다. 보라(`vio`)는 쓰지 않는다(적 색).

---

## 12. 구현 체크리스트 (다음 단계)

- [x] E12: 열거형·검증기·테스트의 직업 목록. 생성 화면은 기존 쪽 넘김(4개/쪽 → 2쪽)을 그대로 쓴다.
- [x] 콘텐츠: `classes.yml` 2직업, `skills/lasher.yml`·`skills/dancer.yml`, `items/weapons_lasher.yml`·`weapons_dancer.yml`(32),
      `legendary_weapons.yml`(+6), `affixes/implicits.yml`(+4), `affixes/uniques.yml`(+12), 접두·접미 가중치(§6.3), `status_effects.yml`(+bind, tempo).
- [x] 언어: `item.weapon_type.*`, `combat.effect.{bind,tempo}.*`, 스킬 설명 키(`clazz.desc.{returns,detonate,dash_target,remove_status,scale_by_stacks,guard,guard_counter,when.*}`).
- [x] 엔진 E1–E11. 테스트 `NewClassEngineTest`·`NewClassContentTest`. 구현 메모: 휘두르기는 `clazz.engine.SwingAttack`(마력탄과
      `boltReadyAt` 공유, 시선 레이 첫 벽에서 사거리 자름), 막기는 `GuardListener`(RpgDamageEvent HIGH), 결박은 `StatusMechanic.ROOT`
      (`control()` 밖, `diminished()` 로 기절·빙결과 점감 창 공유), 치명 보너스는 `DamageRequest.critBonus`. PvP 끌기·밀기 ×0.5 는
      아직 상수(`ActionExecutor.PVP_DISPLACEMENT_FACTOR`), combat 설정 키는 없다.
- [x] QA 명령 `/rpgclass castskill <p> <skill>`(배워 두고 1번 칸에 올려 마력·재사용 초기화 후 시전).
- [x] 서버 부팅: 직업 6·스킬 76·상태 16, 경고 0. `rpgclass simulate` 30레벨(대상 1/5): 소울바인더 1509/1996, 템페스트 1520/2046,
      게일댄서 1751/3684, 하모니스트 1727/3595 (참고: 데드아이 1792/4319). 체인리퍼 단일 대상이 약 15% 낮고 기본 공격 비중 78%.
- [ ] 아트 §11: 직업 문장(`screen.crest.lasher|dancer`)만 있음. 직업 아이콘 `icon.class.*`, 상태 아이콘 `icon.status.{bind,tempo}`,
      `fx/twin_fan`·`fx/tornado`, 스킬 아이콘은 없다(대체 재질로 보인다).
- [ ] NPC 4명(§1.3) 콘텐츠와 계열 수련 퀘스트(퀘스트 모듈).
- [x] 검토 수정(2026-12-17): 스킬 창 툴팁이 든 계열의 `by_weapon` 변형(설명·수치)을 보여 준다(전에는 사슬낫·쌍선도 채찍·철선 기준).
      순풍가가 아군 없이 자신에게 걸리면 공명력 회복·강화를 받지 않는다(`include_self: false`, 자기 회복으로 비용보다 많이 돌려받던 문제).
      채찍 끝 치명 +10%p 가 치명 상한 75% 를 넘지 않는다(`Balance.critChanceWithBonus`). 결박된 몬스터는 돌진·도약·뒤로 순간이동을
      쓰지 못하고 진행 중이던 것도 끊긴다. 대상 돌진(사슬낫 되감기)은 도착 시 대상이 `stop_short + 2`칸·높이 3칸 안, 시선이 트여 있을 때만
      도착 동작의 대상이 된다(벽·턱에 막혀 멀리서 치던 문제).

## 13. 한계 · 열린 문제

- 기존 근접 계열은 무기 속성 수정치를 지우므로 모두 바닐라 공격 속도 4.0(0.25초)으로 친다. 대검이 "느리지만 묵직하다"는 설명과
  다르고, 휘두르기 계열과의 초당 피해 비교(§3)도 이 값을 기준으로 했다. 근접 계열별 휘두르기 간격은 별도 과제.
- 기존 전설 무기는 주 계열에만 있다. 신규 직업만 보조 계열 전설을 갖는 비대칭이 생긴다(검과 방패·쌍단검·마도서·성종 지팡이용
  전설 추가를 권장).
- 전설 고유 효과(§6.4 오른쪽 열)는 전설 능력 시스템이 없어 지금은 스탯 고유 접사만 들어간다.
- 신규 직업 전용 세트(4부위 + 무기) 없음.
- `bind` 가 몬스터 AI 와 맞는지(경로 탐색만 멈추고 근접 공격은 하는지)는 mob 모듈 두뇌와 함께 확인해야 한다(도발 문제와 같은 축).
- 공명 교차(60)로 다른 직업이 `by_weapon` 스킬을 장착하면 어느 변형을 쓸지: 기본(첫 계열) 변형으로 고정 권장.
- 공명 교차로 박자 스킬을 가져간 다른 직업은 박자를 쌓을 수는 있지만 대무가 없다. 박자 +15% 를 공짜로 얻는 셈이므로
  교차 슬롯에서는 `previous_skill` 조건을 "윈드댄서 스킬끼리"로 보거나 박자 부여를 끄는 것을 권장(class-advanced 에서 결정).
- 파열음 메아리(`delay` 후 `at: primary`)는 대상의 **현재 위치**에서 터진다(확인됨, 검산 3.0 의 가정과 같음).
- 되감기(채찍)는 뒤로 물러난 뒤 **도착 시점 시선** 방향으로 후려친다(엔진: 뒤로 돌진한 도착 동작은 눈 방향을 쓴다).
- 채찍 끝 거리를 지키는 근접 몬스터 상대 연(kite) 플레이: 결박 2초 + 되감기 + 사거리 6.5 로 근접 일반 몬스터는 거의 닿지 못한다.
  대신 채찍은 피해가 근접의 40% 수준이고, 끝(4.5칸 밖)을 놓치면 70%·42% 로 떨어진다. 허수아비 측정 후 끝 계수 1.0 이 높으면
  0.9 로 내린다. 원거리·돌진형 몬스터(유리 사구 이후)는 이 연 플레이를 자연히 깨므로 지역 설계와 함께 본다.
