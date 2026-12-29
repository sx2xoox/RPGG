# 체인리퍼 · 윈드댄서 전직 설계 — 전문화 스킬 · 궁극기 · 특성

상태: **적용됨.** 콘텐츠는 저장소에 들어가 있다(`content/skills/lasher_advanced.yml`·`dancer_advanced.yml`, `content/talents/lasher.yml`·
`dancer.yml`, `content/classes/classes.yml`). 수치와 문구의 기준은 저장소 파일이다. 아래 §2–§7 의 YAML 은 처음 설계한 그대로 두었고,
적용 뒤 검토에서 바꾼 것은 §0 에 모았다. 둘이 다르면 §0 과 저장소 파일이 맞다.
기본 직업·스킬·엔진은 `docs/modules/clazz_new_classes.md`(이하 "신규 문서"), 형식은 `docs/modules/clazz.md` §4.2–4.3,
수치 기준은 `docs/BALANCE.md`, 글은 `docs/WRITING.md` §7 을 따른다.

- 직업마다 전문화 2개 × 스킬 3개(30·45·60레벨) + 직업 궁극기 1개(50레벨, `tags: [ultimate]`, `classes.yml` 의 `ultimate:`).
- 특성: 직업 24개 + 전문화별 6개 + 시너지 3개. 효과는 EffectParser 가 읽는 것만 쓴다.
- 무기 계열이 다르게 움직여야 하는 스킬은 `by_weapon` 으로 덮어쓴다(사슬낫·쌍선).
- 스킬 동작은 지금 있는 액션·전달 방식·선택자만 쓴다. 콘텐츠로 새 상태 하나(받은 박자, §3.1)를 더한다. 엔진에는 연출용 키만
  더했다(§0): 상태이상 `ring`, 입자 모양 `link`, 직선 입자의 `radius`(양옆 두 줄), `show` 의 `side`. 대신 밸런스 시뮬레이터 보정(§9 T1, 제어 점감 포함)이 필요하다. 지금 시뮬레이터는 `when`·`scale_by_stacks`·`guard`·`remove_status` 를 건너뛰고 박자를 세지 않아서, 윈드댄서를
  실제보다 25–40% 약하게 잰다.
- 기본 스킬 조정 3건을 함께 제안한다(§5). 하나는 알려진 문제(바람날 밀어내기)를 고치는 것, 둘은 T1 로 박자를 세기 시작하면
  드러나는 윈드댄서 10레벨 과잉을 맞추는 것이다.

검증 범위: `gg.resona.clazz.*`·`gg.resona.combat.*` 테스트 실패 0(1차 수정 뒤). 26.4 클라이언트(1280×720 GUI 2, 비공개 서버)에서
소울바인더·템페스트·게일댄서(철선·쌍선) 툴팁, 결박 발목 끈, 금 가는 소리(뒤·앞 3인칭, 내려다본 3인칭, 1인칭), 번개 채찍질(채찍·사슬낫),
끝내기, 열두 부채(뒤·앞 3인칭, 1인칭), 바람 가르기 쌍선, 전직 카드, `rpgclass simulate`, 특성 화면을 보았다
(`resourcepack/build/screens/followup/advanced/fix1/`). 실제 몹 상대 전투 체감, 소리, 파티 플레이는 아직 보지 않았다(§12).

---

## 0. 적용 뒤 1차 수정 (2026-12-18)

검토에서 나온 문제와 고친 내용. 수치는 5랭크·저장소 시뮬레이터(`BalanceSimulationTest`, 이제 10·30·45·50·60·100레벨) 기준.

**밸런스**
- 소울바인더: 광역 전문화인데 45–60레벨 5대상 광역이 광역 전문화 중 가장 낮았고, 단일·광역 모두 바에서 조이기가 빠졌다.
  전문화 패시브를 바꿨다: 옭아매기·목줄 걸기·조이기(`[chain]`) 피해 +35%, 묶인 적에게 주는 피해 +10%, 기본 공격 −40%,
  단일 대상 스킬 −20%. 스킬 계수·공명력도 다시 맞췄다(옭아매기 3.1, 목줄 걸기 붙은 적 0.8·맥동 1.3, 조이기 4.1·결박 가산 2.0).
- 템페스트: 패시브의 번개 피해 +6%·치명타 피해 +10% 를 빼고 번개 채찍질·벼락 터뜨리기·끝내기(`[crack]`) 피해 +10% 로 바꿨다.
  기본 공격 위주로 돌던 바에 전문화 스킬이 들어가게 하려는 것이다. 특성 마지막 한마디 랭크당 0.15 → 0.10, 급소 치기 치명타 피해 +25% → +15%.
- 게일댄서: 45·50레벨 단일이 띠를 넘었다(+16.5%, +17.2%). 박자 패시브 +8% → +6%, 바람 가르기 철선 계수 1.8(+0.275/랭크),
  휘모리 한 칼 0.9(쌍선 0.95). 45·50레벨을 테스트 레벨에 넣었다.

| 레벨 | 소울바인더 단일 / 광역 | 템페스트 단일 / 광역 | 게일댄서 단일 / 광역 | 하모니스트 단일 / 광역 | 체인리퍼 · 윈드댄서 (직업 평균 대비) |
|---|---|---|---|---|---|
| 30 | 1691 / 4027 | 2136 / 3646 | 2102 / 6524 | 1633 / 5247 | +8.6% · +6.9% |
| 45 | 6115 / 17802 | 6570 / 12271 | 7075 / 25890 | 6103 / 21819 | +1.3% · +9.1% |
| 50 | 8670 / 26447 | 9607 / 18516 | 10303 / 29839 | 8395 / 30079 | +2.1% · +9.5% |
| 60 | 22783 / 75628 | 23527 / 40047 | 21304 / 67953 | 17056 / 62918 | +9.8% · −0.6% |
| 100 | 172537 / 577777 | 185926 / 313093 | 143654 / 469474 | 99391 / 363395 | +13.8% · −12.1% |

- 소울바인더 광역: 45레벨 아르카나 엘레멘탈리스트(17.4k) 위, 50레벨 엘레멘탈리스트(25.4k) 위, 60레벨은 엘레멘탈리스트(84.7k) 다음. 60레벨 광역의 70%,
  단일의 50% 가 전문화 스킬에서 나온다. 45–50레벨 소울바인더 광역이 게일댄서·하모니스트보다 낮은 것은 윈드댄서 기본 키트(장판·반격)가 광역에 강해서다.
- 남은 것: 60레벨 소울바인더 단일이 템페스트보다 3% 낮을 뿐이다(규칙은 지킨다). 100레벨 체인리퍼 +13.8% 는 띠(±15%) 가까이다.
- 전투 시뮬레이션 명령(`rpgclass simulate`)은 계산을 비동기로 돌린다(서버 틱을 10초 멈추던 것). 동시에 하나만 돈다.

**툴팁**
- 클라이언트가 170 GUI px 을 넘는 설명 줄을 들여쓰기 없이 잘라 "→ 새 값" 이 혼자 떨어지던 것: 서버에서 먼저 줄을 나눈다
  (`core/text/LoreWrap`). "A → B" 는 한 줄에 두고, `└` 줄은 글자 아래로 들여 맞춘다.
- 같은 내용의 지연 타격은 한 묶음으로 보인다("0.2 · 0.4 · 0.6초 뒤 발동" + 내용 한 번). 휘모리가 같은 세 줄을 세 번 쓰던 것.
- 끝 구간 머리말은 원 중심("14칸 앞에서") 대신 거리 띠("10.5~17.5칸 앞에서")로 적는다. 설명의 거리와 맞는다.
- 지속 시간은 소수 둘째 자리까지(결박 1.25초). 머리말의 재사용 대기는 캐릭터의 재사용 대기 감소를 적용한 실제 값이라 9.9초처럼 보일 수 있다.
- 모든 스킬 툴팁은 24줄 안(GUI 4·1080p 높이 270px). `SkillTooltipTextTest` 가 지킨다. 긴 궁극기·60레벨 설명을 줄였고,
  "종이 깨질 때"(종이로 읽힘)를 "종에 금이 가던 소리"로 바꿨다.
- 소울바인더 전직 카드 첫 줄이 "…" 로 잘리던 것을 줄였다.

**연출**
- 결박: 머리 위 `crit` 대신 발목을 두 번 감는 호박색(`legendary.2`) 먼지 끈(`status_effects.yml` 의 새 키 `ring`).
- 번개 채찍질·끝내기·금 가는 소리의 `sonic_boom`(청록 고리)을 번개색(`lightning`) 먼지 타격으로 바꿨다.
  `flash` 는 써 보니 3인칭 화면 전체를 하얗게 덮어서 쓰지 않는다.
- 금 가는 소리의 바닥 금: 가운데 흰 심 + 맞는 폭(3칸) 양 끝에 호박 테 두 줄 + `end_rod` 불티. 정면으로 곧게 뻗는 한 줄은
  3인칭 뒤 카메라에서 시전자 몸에 가려 안 보였다. 그래서 `shape: line` 에 `radius`(양옆 두 줄)를 더했다(clazz.md 파티클 사양).
  되돌아오는 소리의 번개 줄도 같은 두 줄로 그린다.
- 금 가는 소리의 큰 채찍: 3.0–4.5배로 키우던 것을 1.8–2.6배로 줄이고 오른손 쪽 0.9칸에 띄운다(`show` 의 새 키 `side`).
  키우면 앞 3인칭(F5 두 번)에서 화면을 다 덮었고, 가운데 두면 1인칭 시선 한가운데를 기둥처럼 막았다.
- 번개 채찍질(사슬낫): 시전 연출이 없었다. 새 입자 모양 `link`(시전자 오른손 → 대상 한 줄)로 쇳빛 사슬 위를 번개가 타고 가게 했다.
- 바람 가르기(쌍선): 던지는 손의 장미빛 호(120도, 가슴 앞 1.6칸)·바람을 더하고, 부채를 키우고 자국을 장미빛 먼지로 바꿨다.
- 열두 부채(제자리): 부채를 피해 범위 테두리(5칸)에 세우고 크기를 1.2–1.6 → 1.0–1.3 으로 줄였다. 3.5칸(그 뒤 2.4칸)일 때는
  뒤 4칸의 3인칭 카메라와 시전자 사이에 부채가 끼어 화면 아래 절반을 덮었다. 5칸이면 뒤쪽 부채는 카메라 밖으로 지나간다.
- 아이콘: 목줄 걸기·조이기·끝내기·뛰어들기 12×12 모양을 다시 그렸다(`tools/pack/art/skill_icons_c_adv.py`, ART.md 아이콘 표).

## 0.1 2차 수정 (2026-12-19)

실제 클라이언트 2차 검토(낮·밤, 1인칭·3인칭, 가까이·10칸)에서 나온 문제와 고친 내용.

**연출**
- 밤 가독성: 먼지(`dust`)는 주변 빛을 받아 밤에 거의 안 보였다. 묶기·조이기·끝 타격·궁극기에 `trail` 입자(색 있는 정지 빛 점,
  밤에도 밝기 그대로)를 겹쳤다. 목줄은 맥동마다 시전자 → 묶인 적 줄을 다시 긋고, 조이기는 0.15초 간격으로 좁아지는 고리 셋 뒤
  `end_rod` 터짐, 끝내기는 끝 원 위로 내리꽂는 벼락 기둥(`spiral` + `offset`)과 고리, 금 가는 소리는 바닥 금 양쪽 빛줄과 끝 구간 고리.
  맞받기(게일댄서)는 반격 호를 장미빛 빛줄로 그리고, 2초 받는 동안 발밑 고리가 보인다.
- 1인칭 카메라: 시전자 발치에서 시작하는 직선·`link` 입자가 1인칭 화면 아래를 큰 네모로 덮었다. 엔진이 시전자 쪽 1.1칸을
  건너뛴다(clazz.md 파티클 사양). 체인리퍼 기본 키트의 `sonic_boom`(벼락 박수·파열음)도 같은 이유로 번개색 호·휩쓸기로 바꿨다.
- 사슬낫 궁극기의 큰 낫(`fx/ult/great_sickle`)이 3인칭 카메라 높이(1.4칸)에서 3–4배로 돌아 화면을 막았다. 발목 높이(0.3칸)로
  내리고, 돌림띠를 옅게 했다. 큰 채찍(`great_whip`)은 밤에 검게만 보여 가죽 색을 한 단계 밝혔다.
- 채찍 쥐는 모양: 줄이 위로 뻗어 지팡이처럼 읽혔다. 손잡이에서 아래로 늘어지는 모양으로 다시 그리고(`band_c.py`·`hero_designs.py`),
  3인칭은 주먹 쥔 손잡이 기준(`edge`), 1인칭은 손잡이가 화면 오른쪽 아래, 줄이 아래로 처지게 돌렸다(`hero_display.py`).

**밸런스 — 실전 생존**
- 30–60레벨 같은 레벨 몹 무리에서 소울바인더·템페스트·게일댄서·하모니스트가 다른 직업보다 먼저 쓰러졌다. 경갑(체인리퍼)은 회피, 법복(윈드댄서)은
  공명력 고유 효과라 중갑 생명력 몫이 없고, 둘 다 근접·중거리에서 맞는다. 전문화 패시브에 생존 몫을 넣었다:
  소울바인더·템페스트 받는 피해 −12%·최대 생명력 +10%, 게일댄서·하모니스트 받는 피해 −15%·최대 생명력 +15%. 피해 계수는 그대로다.
- 플레이어 원소 저항은 0 이라 원소 근접 몹(예: 늪지기 화염 근접)은 방어력을 건너뛴다. 모든 직업에 같은 문제라 여기서 고치지 않았다(§12).

**툴팁**
- 이름 아래 한 줄에 "궁극기" 또는 "전직 · <전문화>", 무기마다 동작이 다르면 같은 줄에 "· 든 무기에 따라 바뀐다"를 붙인다.
- 머리말의 사거리는 시전 줄 끝에 붙인다("즉시 시전 · 사거리 10칸"). 입자·소리만 있는 지연 묶음("0.15초 뒤 발동"만 있는 줄)은 적지 않는다.
- 한계를 22줄로 낮췄다(배운 스킬의 각인 두 줄을 더해 24줄). 24줄+각인은 GUI 4·1080p 에서 화면 아래에 닿았다. 긴 60레벨·궁극기
  설명을 줄였고, 사슬낫 궁극기의 "종에 금이 가던 소리" 줄(사슬낫과 맞지 않았다)과 열두 부채의 유래 줄을 뺐다.

**메뉴 · 아이콘**
- 특성 시너지 쪽: 시너지마다 한 줄에 [스킬 · 시너지 · 스킬]로 놓고 줄을 가운데로 모았다. 맨 윗줄 셋만 있던 쪽이 덜 비어 보인다.
- 특성 노드 아이콘: 한 스킬을 바꾸는 노드는 그 스킬 아이콘을 쓴다(잠기면 회색). 능력치·태그 전체 노드는 분류 아이콘 그대로다.
- 한달음 아이콘이 종처럼 읽혀서 오른쪽 아래로 내리꽂는 빛줄 셋 + 흰 화살촉 + 착지 선으로 다시 그렸다.

**도구**
- `/rpgcombat log <player>`: 그 플레이어가 주는 타격마다 계산 항(계수, 무기 굴림 범위, 주 능력치, 증폭, 치명타, 경감, 레벨 차,
  주는·받는 배수, 최종값)을 서버 로그에 `[dmg]` 한 줄로 쓴다. 분산 조사용, 기본 꺼짐.

---

## 1. 정체성

### 1.1 체인리퍼 — 묶고 나서 친다, 끝으로 친다

기본 키트의 두 축(채찍 끝 4.5칸부터의 균열음, 결박을 유지하느냐 깨느냐)을 전문화가 한쪽씩 깊게 판다.

| | 소울바인더 `binder` (광역) | 템페스트 `thunderlash` (단일) |
|---|---|---|
| 하는 일 | 여럿을 한 번에 묶고, 묶인 무리를 한꺼번에 조인다 | 감전을 쌓고 터뜨리고, 감전된 적을 끝 구간에서 끝낸다 |
| 결박 | 많이 건다(옭아매기 최대 5, 목줄은 끌어 모으기) | 전문화 스킬은 걸지도 깨지도 않는다. "걸어 두느냐 깨느냐"를 감전으로 옮겼다(끝내기가 감전을 끊으며 더 세게 친다). 결박은 기본 스킬과 궁극기에만 있다 |
| 거리 | 7칸 부채꼴, 12칸 지면, 10칸 대상 | 11칸 줄, 4.5–7.5칸 끝(끝내기는 거리 밖이면 빗나간다) |
| 사슬낫 | 끌어온 뒤 묶는다. 묶인 동안 출혈이 멈추고 풀리면 흐른다 | 끝 구간이 없다. 끌어와서 내려친다(거리 조건 대신 계수 낮춤) |

규칙
- 결박은 **재사용 대기가 있는 스킬에서만** 건다(신규 문서 §10). 기본 공격·확률 결박 없음.
- 결박 보너스 판정은 항상 **결박 해제보다 먼저** 둔다(같은 액션 목록 안에서 위에서 아래로 실행된다).
- 결박은 기절·빙결과 점감 창을 나눈다(15초, 걸 때마다 창이 다시 시작, 100→50→25%→면역). 플레이어 최대 1초, 보스는 결박도 끌어오기도 안 된다.
  특성으로 점감을 줄이지 않는다. 그래서 결박 보너스는 "덤"으로만 두고, 단일 전문화(보스 상대)의 핵심 보너스는 결박에 걸지 않는다.

### 1.2 윈드댄서 — 다른 동작을 잇고, 이은 만큼 쏟는다

박자(tempo)는 직전과 다른 스킬을 쓰면 1중첩, 같은 스킬이면 전부 끊긴다(최대 5, 6초). 전문화는 박자를 어디에 쓰느냐로 갈린다.

| | 게일댄서 `bladedancer` (단일) | 하모니스트 `rhythmist` (지원) |
|---|---|---|
| 박자 | 쌓아 두고 칼에 싣는다(바람 가르기는 보기만, 휘모리는 다 쓴다) | 아군에게 넘겨준다(장단 맞추기) |
| 마무리 | 휘모리 ↔ 대무: 박자를 어느 쪽에 쓸지 고른다 | 대무 + 남은 가락: 쏟고 나면 장단 마당 재사용 대기가 줄어든다 |
| 지원 | 없음 | 치유 없음. 받은 박자(`shared_tempo`)·가속·공명력·보호막·견고 |
| 쌍선 | 던지고 되받는다(맞받기 반격 14칸, 반격은 박자를 주지 않는다) | 피해 대신 보호막을 넓히고 적을 아군에게서 밀어낸다 |

규칙
- 박자를 **쓰는** 스킬(휘모리·장단 맞추기)은 대무처럼 시전할 때 박자를 쌓지 않는다. 쌓으면서 쓰는 순서 꼬임을 막는다.
- 박자를 **보는** 스킬(바람 가르기·한달음)은 쌓고, 쓰지 않는다.
- 특성으로 박자를 주지 않는다. 예외 없음(검토 전의 "남은 가락" 박자 2중첩은 대무 마지막 `remove_status` 에 지워져 죽은 효과였다).
- 아군에게 넘기는 박자는 `tempo` 가 아니라 `shared_tempo` 다. 같은 `tempo` 를 주면 받은 윈드댄서가 공짜로 쌓고, 하모니스트 둘이 서로
  장단 맞추기를 주고받아 끝없이 쌓는다(§3.1).

---

## 2. 체인리퍼 스킬 — `content/skills/lasher_advanced.yml` (새 파일)

```yaml
# 체인리퍼 전문화 스킬(30·45·60레벨)과 궁극기(50레벨). 형식: docs/modules/clazz.md §4.2, docs/modules/clazz_new_classes.md §9
# 기본값은 채찍 기준. by_weapon.chain_sickle 은 사슬낫을 들었을 때 덮어쓰는 키.
# 결박(bind)은 기절·빙결과 점감을 나눈다(15초 창, 100→50→25%→면역). 보스는 결박되지 않는다.

# ---------------------------------------------------------------- 소울바인더 (binder)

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
      # 기본 사슬낫은 묶지 않는다(출혈은 움직일 때만 들고 결박은 움직임을 멈춘다). 소울바인더는 끌어온 뒤에 묶는다:
      # 묶여 있는 동안 출혈이 멈추고, 풀리면 다시 흐른다. 묶어 둘지 흘리게 둘지가 사슬낫 소울바인더의 판단이다.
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
    - 적 하나의 목에 채찍을 걸어 둔다. 하나만 유지된다.
    - 5초 동안 그 적 둘레의 적이 매초 피해를 입고 그 적 쪽으로 끌려간다.
    - 묶인 적은 더 큰 피해를 입는다.
  # 장판이 땅이 아니라 적에게 붙어 다닌다(zone at: primary, follow). 가두리(땅에 고정)와 다른 점이다.
  # 매초 끌기는 플레이어를 건드리지 않는다(players: false). 5초 동안 매초 끌리면 PvP 에서 빠져나갈 수 없다.
  # 결박은 1.5초뿐이라(점감이면 더 짧다) 묶인 적 가산은 보통 첫 한두 번에만 들어간다.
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
        - {type: pull, strength: 0.6, vertical: 0.05, players: false}
        - {type: particles, particle: dust, color: legendary, size: 0.9, shape: ring, radius: 4, points: 20, y: 1.0}
        - {type: sound, sound: block.chain.step, volume: 0.8, pitch: 1.3}
  by_weapon:
    chain_sickle:
      description:
        - 적 하나에 사슬낫을 박고 앞으로 끌어온다. 하나만 유지된다.
        - 5초 동안 그 적 둘레의 적이 매초 피해를 입고 그 적 쪽으로 끌려간다.
        - 묶인 적은 더 큰 피해를 입는다. 박힌 적은 출혈한다.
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
            - {type: pull, strength: 0.6, vertical: 0.05, players: false}
            - {type: particles, particle: dust, color: physical, size: 0.9, shape: ring, radius: 4, points: 20, y: 1.0}
            - {type: sound, sound: block.chain.step, volume: 0.8, pitch: 1.3}

cinch:
  class: lasher
  spec: binder
  name: 조이기
  description:
    - 지정한 곳에 채찍 고리를 던져 조인다.
    - 잠시 뒤 고리 안의 적이 피해를 입고 가운데로 당겨진다.
    - 묶인 적은 결박이 끊어지며 더 큰 피해를 입고 약해진다.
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
          coefficient: {base: 2.8, per_rank: 0.2}
          hit: {particle: crit, count: 10}
        - type: damage                               # 결박 연계: 판정이 결박 해제보다 먼저다
          area: {radius: 5}
          when: {status: bind, of: target}
          coefficient: {base: 2.0, per_rank: 0.15}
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
        - 사슬낫을 몸 둘레로 돌려 주변의 적을 끌어당기고 사슬로 조인다.
        - 묶인 적은 결박이 끊어지며 더 큰 피해를 입고 약해진다. 조인 적은 출혈한다.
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
              coefficient: {base: 2.8, per_rank: 0.2}
              hit: {particle: sweep_attack, count: 1}
            - type: damage
              area: {radius: 4.5, at: caster}
              when: {status: bind, of: target}
              coefficient: {base: 2.0, per_rank: 0.15}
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

# ---------------------------------------------------------------- 템페스트 (thunderlash)

lightning_lash:
  class: lasher
  spec: thunderlash
  name: 번개 채찍질
  description:
    - 번개를 실은 채찍을 길게 뻗어 맨 앞의 적 하나를 친다. 맞은 적은 감전된다.
    - 채찍 끝(8~11칸)에 있는 적 하나에게는 벼락이 한 번 더 떨어진다.
  # 끝 벼락은 줄에 맞은 적과 따로 고른다(끝 원 중심에 가장 가까운 적). 앞에 다른 적이 서 있으면 둘이 나눠 맞는다.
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
    - 적 하나에 쌓인 감전을 한꺼번에 터뜨린다. 둘레의 적도 맞는다.
    - 감전이 많이 쌓였을수록 크게 터진다. 터진 감전은 사라진다.
  # 감전 3중첩은 파티 전체가 주는 피해 +24% 다. 터뜨리면 자기 한 방은 커지지만 파티의 몫이 사라진다.
  # 결박 가산은 넣지 않는다. 템페스트는 단일(보스) 전문화인데 보스는 결박되지 않는다. 그 몫은 대상 계수에 넣었다.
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
      coefficient: {base: 0.9, per_rank: 0.045}
      element: lightning
      scale_by_stacks: {status: shock, of: target, per_stack: 0.6, max: 3}
      hit: {particle: electric_spark, count: 14}
    - type: damage                                   # 둘레(대상 포함)
      area: {radius: 3.5, at: primary}
      coefficient: {base: 0.4, per_rank: 0.035}
      element: lightning
      scale_by_stacks: {status: shock, of: target, per_stack: 0.6, max: 3}
      hit: {particle: electric_spark, count: 6}
    - {type: remove_status, target: primary, effect: shock}     # 소모는 마지막
    - {type: particles, particle: electric_spark, shape: sphere, radius: 2.5, points: 40, at: primary, y: 1.0}
    - {type: particles, particle: dust, color: lightning, size: 1.6, shape: ring, radius: 3.2, points: 24, at: primary, y: 0.4}
    - {type: sound, sound: entity.lightning_bolt.thunder, volume: 0.6, pitch: 1.9, at: primary}

finisher:
  class: lasher
  spec: thunderlash
  name: 끝내기
  description:
    - 채찍 끝에만 벼락을 실어 내리친다. 4.5~7.5칸 사이의 적 하나만 맞는다.
    - 더 가깝거나 멀면 빗나간다. 감전된 적은 감전이 끊어지며 더 큰 피해를 입는다.
  # 가산 조건은 결박이 아니라 감전이다(보스는 결박되지 않지만 감전은 된다). 체인리퍼의 "걸어 두느냐 깨느냐"를 감전에 옮겼다:
  # 끝내기와 벼락 터뜨리기가 같은 감전을 두고 다투고, 깨면 파티의 받는 피해 가산(중첩당 +8%)도 사라진다.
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
      coefficient: {base: 3.8, per_rank: 0.1}
      element: lightning
      hit: {particle: sonic_boom, count: 1}
    - type: damage
      area: {shape: circle, radius: 1.6, offset: 6, max: 1}
      when: {status: shock, of: target}
      coefficient: {base: 1.1, per_rank: 0.06}
      element: lightning
      hit: {particle: electric_spark, count: 16}
    - {type: remove_status, area: {shape: circle, radius: 1.6, offset: 6, max: 1}, who: enemies, effect: shock}   # 판정 뒤에 끊는다
    - {type: particles, particle: dust, color: legendary, size: 0.9, shape: line, length: 6, points: 18, y: 1.2}
    - {type: particles, particle: electric_spark, shape: burst, count: 24, spread: 0.6, y: 1.2}
    - {type: sound, sound: entity.player.attack.crit, volume: 1.0, pitch: 1.9}
    - {type: sound, sound: entity.lightning_bolt.impact, volume: 1.0, pitch: 1.2}
  by_weapon:
    chain_sickle:
      # 사슬낫에는 끝 구간이 없다. 끌어온 뒤 내려치므로 거리 조건이 없는 대신 계수를 낮췄다.
      description:
        - 적 하나를 사슬로 끌어당긴 뒤 번개를 실은 낫으로 내려친다.
        - 감전된 적은 감전이 끊어지며 더 큰 피해를 입는다.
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
              coefficient: {base: 3.8, per_rank: 0.16}
              element: lightning
              hit: {particle: sweep_attack, count: 2}
            - type: damage
              target: primary
              when: {status: shock, of: target}
              coefficient: {base: 1.0, per_rank: 0.05}
              element: lightning
              hit: {particle: electric_spark, count: 16}
            - {type: remove_status, target: primary, effect: shock}
            - {type: particles, particle: electric_spark, shape: burst, count: 24, spread: 0.6, at: primary, y: 1.0}
            - {type: sound, sound: entity.lightning_bolt.impact, volume: 1.0, pitch: 1.2, at: primary}

# ---------------------------------------------------------------- 궁극기

first_crack:
  class: lasher
  name: 금 가는 소리
  description:
    - 머리 위에서 커다란 채찍을 터뜨려 앞으로 16칸을 쩍 갈라 놓는다.
    - 줄 위의 적은 번개 피해를 입고 감전되어 묶인다. 끝에 걸린 적은 더 아프다.
    - 잠시 뒤 소리가 되돌아와 묶인 적을 다시 때린다. 종이 깨질 때 난 소리가 이랬다고들 한다.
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
        - 사슬낫을 머리 위로 크게 돌리다 내던져 둘레 9칸의 적을 모두 끌어당긴다.
        - 끌려온 적은 번개를 실은 낫에 두 번 베인다. 깊게 출혈하고 감전된다.
        - 종이 깨질 때 난 소리가 이랬다고들 한다.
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

## 3. 윈드댄서 스킬 — `content/skills/dancer_advanced.yml` (새 파일)

```yaml
# 윈드댄서 전문화 스킬(30·45·60레벨)과 궁극기(50레벨). 형식: docs/modules/clazz.md §4.2, docs/modules/clazz_new_classes.md §9
# 기본값은 철선 기준, by_weapon.twin_fans 는 쌍선을 들었을 때 덮어쓴다.
# 박자(tempo): 직전 스킬과 다른 스킬이면 1중첩, 같은 스킬이면 전부 끊긴다. 박자를 쓰는 스킬(휘모리·장단 맞추기)은
# 대무처럼 시전할 때 박자를 쌓지 않는다. 아군에게는 tempo 가 아니라 받은 박자(shared_tempo, §3.1)를 준다.

# ---------------------------------------------------------------- 게일댄서 (bladedancer)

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
      coefficient: {base: 2.1, per_rank: 0.2}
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
    - 처음 맞은 세 번까지 그때마다 앞을 되받아 벤다.
  # 가림새(1.2초, 80% 감소, 반격 1회 + 기절)와 달리 감소는 작고 창은 길며 반격이 셋이다. 기절은 넣지 않았다(점감 예산).
  # 반격은 박자를 주지 않는다. 주면 몹 무리 속에서 한 번 시전에 박자 4(시전 1 + 반격 3)가 쌓여 "다른 동작을 이어야
  # 쌓인다"는 규칙과 휘모리 계수 근거(다섯 동작을 이어야 5중첩)가 무너진다. 박자는 다른 스킬처럼 시전할 때 하나다.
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
        - {type: particles, particle: dust, color: mythic, size: 1.3, shape: arc, radius: 3.2, angle: 100, points: 18, y: 1.0}
        - {type: sound, sound: entity.breeze.deflect, volume: 1.0, pitch: 1.5}
    - {type: particles, particle: dust, color: mythic, size: 1.0, shape: ring, radius: 1.2, points: 14, y: 1.0}
  by_weapon:
    twin_fans:
      # 떨어져서 싸우는 계열: 감소를 줄이고 반격 거리를 늘린다. 반격은 때린 적에게 부채를 던진다.
      description:
        - 2초 동안 부채 두 장을 몸 앞에 띄워 둔다. 그동안 받는 피해가 조금 줄어든다.
        - 처음 맞은 세 번까지 때린 적에게 부채를 던져 되받는다. 14칸 안이면 닿는다.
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
            - {type: particles, particle: cherry_leaves, shape: burst, count: 8, spread: 0.4, at: primary, y: 1.0}
            - {type: sound, sound: entity.wind_charge.throw, volume: 0.8, pitch: 1.6}
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 1.2, points: 12, y: 1.2}

gale_flurry:
  class: dancer
  spec: bladedancer
  name: 휘모리
  description:
    - 적 하나를 향해 0.7초 동안 철선으로 네 번 몰아친다. 바로 옆의 적 하나도 같이 베인다.
    - 박자가 쌓여 있을수록 한 번 한 번이 깊다. 마지막 칼에 박자를 모두 쓴다.
  # 대무(광역 · 보호막, 박자 +20%/중첩)와 박자를 나눠 쓴다. 둘 중 무엇에 박자를 쓸지가 게일댄서의 판단이다.
  # 베는 범위는 고른 적을 가운데 둔 2칸 원(가까운 순 둘)이다. 부채꼴(시전자 기준 가까운 순)이면 고른 적보다 가까이 선
  # 잡몹 둘이 네 번을 다 받아 보스가 한 번도 맞지 않는다.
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
      area: {radius: 2, at: primary, max: 2}
      coefficient: {base: 0.9, per_rank: 0.1}
      scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
      hit: {particle: sweep_attack, count: 1}
    - {type: sound, sound: entity.player.attack.sweep, volume: 0.8, pitch: 1.5}
    - type: delay
      ticks: 4
      actions:
        - type: damage
          area: {radius: 2, at: primary, max: 2}
          coefficient: {base: 0.9, per_rank: 0.1}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.8, pitch: 1.6}
    - type: delay
      ticks: 8
      actions:
        - type: damage
          area: {radius: 2, at: primary, max: 2}
          coefficient: {base: 0.9, per_rank: 0.1}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.2, max: 5}
          hit: {particle: sweep_attack, count: 1}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.8, pitch: 1.7}
    - type: delay
      ticks: 12
      actions:
        - type: damage
          area: {radius: 2, at: primary, max: 2}
          coefficient: {base: 0.9, per_rank: 0.1}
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

# ---------------------------------------------------------------- 하모니스트 (rhythmist)

keep_time:
  class: dancer
  spec: rhythmist
  name: 장단 맞추기
  description:
    - 쌓아 둔 박자를 둘레 10칸의 아군에게 넘겨준다. 넘겨준 박자는 내게서 사라진다.
    - 아군은 6초 동안 받은 박자 수만큼 주는 피해가 늘고 잠깐 빨라진다.
  # 아군이 받는 것은 박자(tempo)가 아니라 따로 둔 상태 "받은 박자"(shared_tempo, §3.1)다. 같은 tempo 를 주면
  # 하모니스트 둘이 서로에게 5중첩을 넘겨 쌓지 않고도 매번 다시 넘겨줄 수 있고(무한 순환), 받은 윈드댄서가 휘모리·대무에
  # 공짜로 쓸 수 있다. 받은 박자는 다시 넘겨줄 수 없고 휘모리·대무 계수에 들어가지 않는다. 피해 증가는 같은 강화(empower)다.
  # 아군 중첩 = 시전자 박자(조건 사다리). 출정가(강화 +15%)와 효과 id 가 달라 함께 받으면 합산된다.
  material: jukebox
  level: 30
  cost: [18, 17, 16, 15, 14]
  cooldown: [14, 13.5, 13, 12.5, 12]
  aim: self
  tags: [rhythm]
  on_cast:
    - {type: sound, sound: block.note_block.basedrum, volume: 1.0, pitch: 1.0, at: caster}
  actions:
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: shared_tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 1}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: shared_tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 2}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: shared_tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 3}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: shared_tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 4}}
    - {type: status, area: {radius: 10, at: caster, include_self: false}, who: allies, effect: shared_tempo, duration: 6, when: {status: tempo, of: caster, min_stacks: 5}}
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
    - 추임새를 넣어 둘레 12칸의 아군을 북돋운다. 아군은 공명력을 조금 되찾는다.
    - 나를 포함해 모두 잠깐 빨라진다. 박자가 셋 이상이면 공명력을 더 많이 되찾는다.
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
    - 지정한 곳으로 한달음에 뛰어든다. 내려선 곳 둘레의 아군은 보호막을 얻고 4초 동안 견고해진다.
    - 내려서며 가까운 적을 베고 느려지게 한다.
    - 박자가 쌓여 있을수록 보호막이 두껍다. 박자는 쓰지 않는다.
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
        - 지정한 곳으로 한달음에 뛰어든다. 내려선 곳 둘레의 아군은 보호막을 얻고 4초 동안 견고해진다.
        - 내려선 곳 가까이의 적은 밀려나고 느려진다.
        - 박자가 쌓여 있을수록 보호막이 두껍다. 박자는 쓰지 않는다.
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
    - 선 자리 둘레에 부채 열두 장을 세워 3초 동안 돌린다. 그 안의 적은 계속 베인다.
    - 끝에 부채가 한꺼번에 펼쳐지며 크게 베고 둘레 아군에게 보호막을 씌운다.
    - 그때 내 박자가 가득 차고 아군은 받은 박자를 둘 얻는다. 기사단 의장대 부채잡이 열둘을 본떴다.
  # 끝에 박자 5 를 채워 대무·휘모리로 곧바로 이어 쓸 수 있게 한다. 박자를 쓰지 않는다.
  # 장판·부채·마무리는 시전한 자리에 고정한다. show 로 띄운 부채는 시전자를 따라오지 않으므로(SkillRuntime.show),
  # 장판만 따라오게(follow) 두면 부채와 피해 범위가 어긋난다.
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
          coefficient: {base: 0.5, per_rank: 0.04}
          hit: {particle: sweep_attack, count: 1}
        - {type: particles, particle: cherry_leaves, shape: ring, radius: 3.5, points: 14, y: 1.2}
        - {type: sound, sound: entity.player.attack.sweep, volume: 0.6, pitch: 1.6}
    - type: delay
      ticks: 60
      actions:
        - type: damage
          area: {radius: 6}
          coefficient: {base: 2.6, per_rank: 0.2}
          scale_by_stacks: {status: tempo, of: caster, per_stack: 0.12, max: 5}
          hit: {particle: sweep_attack, count: 2}
        - type: shield
          area: {radius: 8}
          coefficient: {base: 0.8, per_rank: 0.07}
          percent: {base: 0.04, per_rank: 0.005}
          duration: 6
          hit: {particle: cherry_leaves, count: 4}
        - {type: status, target: self, effect: tempo, stacks: 5}
        - {type: status, area: {radius: 8, include_self: false}, who: allies, effect: shared_tempo, stacks: 2, duration: 6}
        - {type: particles, particle: cherry_leaves, shape: sphere, radius: 5, points: 80, speed: 0.05, y: 1.0}
        - {type: particles, particle: dust, color: mythic, size: 2.0, shape: ring, radius: 6, points: 44, y: 0.2}
        - {type: sound, sound: entity.breeze.wind_burst, volume: 1.2, pitch: 1.2}
        - {type: sound, sound: block.note_block.chime, volume: 1.2, pitch: 1.6}
  by_weapon:
    twin_fans:
      description:
        - 지정한 곳 둘레에 부채 열두 장을 세워 3초 동안 돌린다. 그 안의 적은 계속 베인다.
        - 끝에 부채가 한꺼번에 펼쳐지며 크게 베고 그곳 둘레 아군에게 보호막을 씌운다.
        - 그때 내 박자가 가득 차고 그곳 아군은 받은 박자를 둘 얻는다.
        - 기사단 의장대 부채잡이 열둘을 본떴다.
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
            - {type: status, area: {radius: 8, include_self: false}, who: allies, effect: shared_tempo, stacks: 2, duration: 6}
            - {type: particles, particle: cherry_leaves, shape: sphere, radius: 5, points: 80, speed: 0.05, y: 1.0}
            - {type: sound, sound: entity.breeze.wind_burst, volume: 1.2, pitch: 1.2}
```

### 3.1 새 상태 — 받은 박자 (`shared_tempo`)

장단 맞추기·열두 부채가 아군에게 주는 몫. 박자와 같은 강화(empower)지만 id 가 달라서 다시 넘겨줄 수 없고
(`keep_time` 은 시전자의 `tempo` 만 본다), 휘모리·대무·바람 가르기의 `scale_by_stacks: tempo` 에 들어가지 않으며,
같은 스킬을 되풀이해도 끊기지 않는다. 박자와 받은 박자를 함께 가진 윈드댄서 아군은 둘 다 더해진다(최대 5 + 5).
중첩당 수치는 박자와 같이 간다(B2 를 넣으면 0.02, 아니면 0.03).

```yaml
# content/status_effects/status_effects.yml (추가)
shared_tempo:
  mechanic: empower
  harmful: false
  icon: icon.status.tempo
  max-stacks: 5
  duration: 8
  max-duration: 6
  refresh: refresh
  magnitude: 0.04
  cleansable: false
  tick-interval: 20
```

언어(`lang/ko_kr/combat.yml`, `combat.effect` 아래 `tempo` 다음):

```yaml
    shared_tempo:
      name: 받은 박자
      desc: "<c:muted>주는 피해 <c:success>+<value></c:success> <c:dim>(<stacks>/<max>)</c:dim></c:muted>"
```

아이콘은 박자 아이콘(`icon.status.tempo`)을 같이 쓴다. 따로 그리지 않는다.

---

## 4. `content/classes/classes.yml` 변경

`lasher`·`dancer` 에 `ultimate:` 를 넣고 `specs:` 블록을 아래로 바꾼다. 무기·장비·기본 스킬 키는 그대로 둔다.
소울바인더·템페스트·게일댄서·하모니스트의 전직 패시브 이름은 기존 것을 유지했고, 효과만 새 스킬에 맞춰 고쳤다.

- 소울바인더 "사슬 매듭": 광역 +15%, 묶인 적 +10%, 단일 대상 스킬 −10%. 광역 전문화가 단일 전문화보다 단일 피해가 낮아야 한다는
  밸런스 규칙(clazz.md §5)을 패시브에서 직접 맞춘다.
- 템페스트 "벼락 끝": 번개 +6%, 스킬 치명타 피해 +10%(기존 안 +12%/+15% 에서 낮춤, 100레벨 단일 과잉).
- 게일댄서 "되받는 칼날": 가림새·맞받기 +15%, 가림새 재사용 −10%, 박자가 있을 때 +8%.
- 하모니스트 "이어지는 장단": 순풍가·장단 마당 재사용 −15%, 대무 +10%, 주는 피해 −5%(지원 전문화).

```yaml
# content/classes/classes.yml — lasher·dancer 에 바꿀 부분만. 나머지 키(무기·장비·기본 스킬)는 그대로 둔다.
lasher:
  ultimate: first_crack
  specs:
    binder:
      name: 소울바인더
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
      name: 템페스트
      role: 벼락 · 치명
      archetype: single
      description:
        - 채찍 끝에 벼락을 실어 한 대상을 쪼갠다.
        - 감전을 쌓았다가 터뜨리고, 감전된 적을 채찍 끝으로 끝낸다.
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
      name: 게일댄서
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
      name: 하모니스트
      role: 박자 · 가속 · 공명력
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

지금 시뮬레이터는 박자를 세지 않는다. T1(§9)로 박자와 가림새 반격을 세면 윈드댄서 10레벨 단일이 다른 직업 평균의 +26% 가 된다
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
T1 을 넣지 않는다면 B2·B3 도 넣지 않는다(지금 시뮬레이터에서는 오히려 윈드댄서가 −23% 로 떨어진다, §8.3).

---

## 6. 가장 가까운 기존 스킬과 다른 점

| 새 스킬 | 가장 가까운 기존 스킬 | 다른 점 |
|---|---|---|
| 옭아매기 (소울바인더 30) | 포박 사슬(인퀴지터 45), 휘감기(기본) | 포박 사슬은 대상 하나에 사슬이 옮겨 가는 연쇄, 휘감기는 줄 위 하나. 옭아매기는 7칸 부채꼴로 다섯을 **동시에** 묶는다. 사슬낫판은 끌어온 뒤 묶고 출혈을 건다 |
| 목줄 걸기 (소울바인더 45) | 가두리(기본), 특이점(아르카나 궁극) | 둘 다 땅에 고정된다. 목줄은 장판이 **적 하나에 붙어 다닌다**(`zone at: primary, follow`). 그 적을 움직이게 두면 무리가 따라 끌려 다닌다 |
| 조이기 (소울바인더 60) | 땅 뒤집기(타이탄 60), 가두리 | 지면 지연 광역은 같지만 피해의 4할가량(5랭크 2.6/6.2)이 **묶인 적에게만** 들어가고 결박을 끊으며 약화를 건다. 묶지 않고 쓰면 그만큼 약하다 |
| 번개 채찍질 (템페스트 30) | 저격(데드아이 30), 화염 파도(엘레멘탈리스트 30) | 저격은 거리 무관 한 발, 화염 파도는 줄 광역. 번개 채찍질은 줄 맨 앞 하나만 맞고 **8칸 밖이면 끝에서 한 번 더** 떨어진다. 감전을 건다 |
| 벼락 터뜨리기 (템페스트 45) | 없음(감전을 소모하는 스킬이 아직 없다). 가까운 것은 힘줄 끊기(데드아이 45) | 감전 3중첩은 파티 전체 피해 +24% 다. 터뜨리면 내 한 방이 2.8배가 되지만 파티 몫이 사라진다. 혼자일 때와 파티일 때 쓰는 법이 다르다 |
| 끝내기 (템페스트 60) | 처형 사격(데드아이 60) | 처형 사격은 체력 조건. 끝내기는 **거리 조건**: 4.5–7.5칸 밖이면 빗나간다. 감전된 적이면 감전을 끊으며 더 세다. 결박이 아니라 감전에 걸어 보스에게도 통한다(사슬낫판은 끌어와서 치는 대신 계수가 낮다) |
| 금 가는 소리 (체인리퍼 궁극) | 장대비(윈드체이서 궁극), 거인의 대검(뱅가드 궁극) | 16칸 줄 + 끝 구간 가산 + 0.8초 뒤 묶인 적만 다시 때리는 메아리. 묶고 바로 깨는 체인리퍼 리듬을 궁극기 하나에 담았다. 사슬낫판은 9칸을 끌어모아 두 번 벤다 |
| 바람 가르기 (게일댄서 30) | 화염 파도(엘레멘탈리스트 30) | 줄 광역 모양은 같지만 최대 셋, 박자를 **보기만** 하고(중첩당 +10%) 쓰지 않는다. 쌍선판은 셋을 꿰뚫고 되돌아온다 |
| 맞받기 (게일댄서 45) | 가림새(기본), 응징(이지스 60) | 가림새는 1.2초·80% 감소·반격 1회·기절. 맞받기는 2초·55%·반격 **3회**·기절 없음. 반격은 박자를 주지 않는다(시전 1중첩만). 응징은 받은 피해를 돌려주는 패시브형 반사, 맞받기는 맞을 때마다 앞을 벤다 |
| 휘모리 (게일댄서 60) | 대무(기본) | 대무는 광역 + 보호막, 박자 +20%/중첩. 휘모리는 0.7초 동안 적 하나에 네 번, 박자 +20%/중첩. **같은 박자를 둘 중 하나에만 쓴다** |
| 장단 맞추기 (하모니스트 30) | 출정가(오라클 30) | 출정가는 정해진 강화를 건다. 장단 맞추기는 **내가 쌓은 박자 수만큼** "받은 박자"(`shared_tempo`)로 넘겨주고 나는 0이 된다. 받은 박자는 다시 넘길 수 없고 휘모리·대무에 쓰이지 않는다. 효과 id 가 달라 출정가와 함께 받으면 합산된다 |
| 추임새 (하모니스트 45) | 순풍가(기본) | 순풍가는 아군 하나에게 공명력 8%. 추임새는 둘레 아군 **전부**에게 4–5%(박자 3 이상이면 +3%), 가속. 자신은 공명력을 받지 않는다 |
| 한달음 (하모니스트 60) | 도약 강타(뱅가드 기본), 방패벽(이지스 45) | 도약 강타는 피해·기절, 방패벽은 제자리 방어. 한달음은 16칸 뛰어들어 내려선 곳의 아군에게 보호막·견고, 박자로 보호막이 두꺼워진다 |
| 열두 부채 (윈드댄서 궁극) | 하늘 종(오라클 궁극), 대무 | 3초 동안 시전한 자리(쌍선은 지정한 곳) 둘레를 돌며 베다가 끝에 펼쳐 친다. 장판과 연출은 시전한 곳에 고정된다(`show` 는 시전자를 따라가지 않는다). 끝나면 **박자 5 를 채워** 휘모리·대무로 바로 잇게 한다. 아군에게 받은 박자 2 |

---

## 7. 특성 트리

배치는 기존 네 직업과 같은 칸 규칙을 쓴다(1·3·5·7단 열 0·2·4, 2·4·6·8단 열 1·3, 9단 열 0·4, 10단 열 1·3, 전문화 3단 × 열 0·1).
단 해금 점수는 직업 [0,2,5,8,12,16,21,26,32,38], 전문화 [0,3,6].

### 7.1 체인리퍼 배치

| 단 | 열 0 | 열 1 | 열 2 | 열 3 | 열 4 |
|---|---|---|---|---|---|
| 1 | 손목 힘(5) | | 마부의 몸(3) | | 긴 숨(3) |
| 2 | | 터뜨리는 요령(3) | | 감아 들이기(3) | |
| 3 | 끝으로 쳐(5) | | 단단한 매듭(3) | | 물러설 줄 아는 발(3) |
| 4 | | 감 잡기(3) | | 몰아치기(3) | |
| 5 | 쩍 소리(3) | | 놓아주지 않기(1) | | 헛손질 줄이기(3) |
| 6 | | 무거운 끝(5) | | 겹가죽(3) | |
| 7 | 바짝 붙어서(3) | | 넓게 후리기(3) | | 물 한 모금(2) |
| 8 | | 굳은살(5) | | 더 큰 금(3) | |
| 9 | 틈 보기(3) | | | | 늘 하던 순서(3) |
| 10 | | 거리 재기(1) | | 꼼짝 마(1) | |

소울바인더: 사슬 다루기(3) · 넓은 고리(3) / 줄 손질(3) · 묶인 무리(2) / 바짝 당기기(1) · 한 줄에 엮기(1)
템페스트: 벼락 길들이기(3) · 저린 살(3) / 짧은 틈(3) · 숨통 끊기(2) / 한 번 더(1) · 급소 치기(1)
시너지: 묶고 깨기(휘감기+파열음) · 그물질(낚아채기+가두리) · 번개 뒤 천둥(파공+벽력)

무기 선택을 넓히는 칸: "끝으로 쳐"·"쩍 소리"·"거리 재기"는 채찍 끝(4.5칸 밖), "바짝 붙어서"는 사슬낫 거리(3.5칸 안)를 민다.
같은 단에서 고르게 두어 사슬낫을 든 사람이 버리는 점수가 없게 했다.

### 7.2 윈드댄서 배치

| 단 | 열 0 | 열 1 | 열 2 | 열 3 | 열 4 |
|---|---|---|---|---|---|
| 1 | 손끝(5) | | 버티는 허리(3) | | 들숨 날숨(3) |
| 2 | | 바람 다루기(3) | | 가벼운 디딤(3) | |
| 3 | 흥(5) | | 굳은 발목(3) | | 흘려보내기(3) |
| 4 | | 박자 타기(3) | | 꽃바람(3) | |
| 5 | 빠른 발(3) | | 되돌려 치기(1) | | 아껴 추기(3) |
| 6 | | 부채질(5) | | 겹비단(3) | |
| 7 | 다음 상대(2) | | 크게 돌기(3) | | 땀 닦기(2) |
| 8 | | 몸에 붙은 춤(5) | | 열두 폭(3) | |
| 9 | 빈틈(3) | | | | 끊김 없이(3) |
| 10 | | 마지막 장(1) | | 날랜 몸(1) | |

게일댄서: 칼춤 익히기(3) · 부채 날(3) / 자세 바꾸기(3) · 흔들린 상대(2) / 받고 몰아치기(1) · 칼끝(1)
하모니스트: 감싸기(3) · 제자리 지키기(3) / 이어 부르기(3) · 가벼운 목청(2) / 먼저 가 있기(1) · 남은 가락(1)
시너지: 디디고 베기(디딤새+바람날) · 막고 마무리(가림새+대무) · 판 깔기(순풍가+장단 마당)

### 7.3 `content/talents/lasher.yml` (새 파일)

```yaml
# 체인리퍼 특성. 형식: docs/modules/clazz.md § 특성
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
  name: 감아 들이기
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
  name: 몰아치기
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
  flavor: '"멀리서 걸고 가차이서 끊는 기다." 도르카 반장 입버릇이다.'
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
  name: 넓게 후리기
  flavor: 한 놈만 노리지 말고 무리째 후려친다.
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
  flavor: 금 가는 소리가 더 크게, 더 자주 난다.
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
  name: 늘 하던 순서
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

# ---------------------------------------------------------------- 소울바인더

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
  name: 줄 손질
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

# ---------------------------------------------------------------- 템페스트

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
  flavor: 두 번 감전된 놈은 살이 떨려 제대로 막지 못한다.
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

thl_vital_point:
  class: lasher
  spec: thunderlash
  name: 급소 치기
  flavor: 끝내기가 노리는 자리는 늘 같다. 목덜미 아니면 무릎 뒤.
  category: keystone
  tier: 3
  column: 1
  max_rank: 1
  requires: {thl_last_word: 1}
  effects:
    - type: crit_damage
      skills: [finisher]
      per_rank: 0.25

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
# 윈드댄서 특성. 형식: docs/modules/clazz.md § 특성
# 직업 트리 24개(10단), 전문화별 6개(3단), 시너지(배운 스킬 조합으로 자동 활성).
# 박자(tempo)는 상태이상이라 self_status: tempo 로 "박자가 하나라도 있을 때"를 조건으로 쓴다.
# 특성은 박자를 직접 주지 않는다(다른 동작을 이어야 쌓인다는 규칙이 무너진다). 예외 없음.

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
  name: 굳은 발목
  flavor: 발목이 얼어 굳은 적은 부채 끝을 피하지 못한다.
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
  flavor: '"막지 말고 흘려요. 다시요." 하늬 선생이 손뼉을 치며 하는 말이다.'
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
  name: 박자 타기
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
  name: 크게 돌기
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
  flavor: 열두 부채가 더 세게, 더 자주 선다.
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
      per_rank: 0.10

dnc_endless_dance:
  class: dancer
  name: 끊김 없이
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

# ---------------------------------------------------------------- 게일댄서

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

# ---------------------------------------------------------------- 하모니스트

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
  name: 이어 부르기
  flavor: 한 곡이 끝나기 전에 다음 곡을 꺼낸다.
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
  flavor: 대무가 끝나도 마당에 가락이 남아 있다. 다시 깔면 그만이다.
  category: keystone
  tier: 3
  column: 1
  max_rank: 1
  requires: {rhy_light_voice: 1}
  effects:
    # 박자를 직접 주지 않는다. 대무가 맞히면 장단 마당(머무는 동안 매초 박자 +1)이 6초 빨리 돌아온다.
    # (처음 안의 "대무 적중 시 박자 2 부여"는 동작하지 않는다: 특성 발동은 적중 즉시 일어나고, 대무는 그 뒤
    #  마지막 액션에서 박자를 모두 지운다.)
    - type: trigger
      event: hit
      skills: [grand_finale]
      cooldown: 2
      outcome: {type: refund, skills: [rhythm_circle], per_rank: 6}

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
  name: 판 깔기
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
| 30 | 바람 가르기 (≤3) | 0.48, 박자 5 에서 0.73 | 시곗바늘 1.15(4초, 단일), 화염 파도 0.40 |
| 30 | 장단 맞추기 | 피해 없음. 아군에게 받은 박자 n(n×4%) 8초 + 가속 3초 | 출정가: 출정 +16% |
| 45 | 목줄 걸기 | 0.39(붙은 적, 맥동 5회 포함). 둘레 대상마다 +0.25. 묶인 적은 맥동마다 +0.47 이지만 결박 1.5초라 1–2회(+0.04–0.08) | 지진 0.55(광역), 힘줄 끊기 0.74 |
| 45 | 벼락 터뜨리기 | 감전 0: 0.18 / 3: 0.50. 둘레 대상 0.17(감전 3). 결박 가산 없음 | 힘줄 끊기 0.74 |
| 45 | 맞받기 | 반격 1·2·3회: 0.20·0.40·0.60, 2초 55% 감소 | 방패벽(방어), 가림새 |
| 45 | 추임새 | 피해 없음. 둘레 아군 공명력 5.6%(박자≥3 이면 +4.2%), 가속 4초 | 성역(치유) |
| 50 | 금 가는 소리 | 줄 4.0 + 메아리 2.4(묶인 적) = 6.4, 끝 구간 +3.4 → 9.8 (78초) | 장대비 ~8.4, 특이점 8.0, 거인의 대검 7.5, 하늘 종 6.8 |
| 50 | 열두 부채 | 장판 3.96 + 마무리 3.4×(1+0.12×박자) → 박자 3 에서 8.6 (78초) | 같은 칸 |
| 60 | 조이기 | 0.26, 묶이면 0.44 (대상마다) | 땅 뒤집기, 폭풍 소환(광역) |
| 60 | 끝내기 | 0.38, 감전이면 0.50(사슬낫 0.40 / 0.51). 4.5–7.5칸 밖이면 0. 급소 치기(1점) 치명타 피해 +25% | 처형 사격 0.62, 시간 붕괴 0.53, 최후 선고 0.38 |
| 60 | 휘모리 | 박자 0: 0.43 / 3: 0.69 / 5: 0.87 | 처형 사격 0.62, 응징 0.49 |
| 60 | 한달음 | 0.15 + 보호막(둘레 아군) + 견고 4초 | 대합창(치유) |

읽는 법
- 단일 스킬은 조건이 맞을 때 기존 단일 스킬(0.5–0.75)에 닿고, 조건이 없으면 그 아래다. 조건(감전·끝 구간·박자, 소울바인더는 결박)을
  맞추는 게 두 직업의 실력 차이다. 템페스트의 조건은 보스에게도 걸리는 감전이라 보스전에서 빠지지 않는다.
- 휘모리 박자 5(0.87)는 처형 사격보다 높다. 대신 박자를 전부 써서 그 뒤 몇 초 동안 박자 강화(최대 +10%)와 바람 가르기 가산이
  사라지고, 다섯 동작을 끊김 없이 이어야 한다. 시뮬레이터 결과(§8.2)에서 게일댄서는 띠 안에 있다.
- 금 가는 소리 끝 구간 9.8 은 궁극기 중 가장 높지만 끝 구간(10.5–17.5칸)에 걸린 최대 여섯에게만 들어간다. 줄 전체는 6.4.

### 8.2 시뮬레이터 결과 — T1 보정(점감 포함) + B1–B3 적용 (단일 / 광역 DPS)

`BalanceSimulationTest` 통과(레벨 10·30·60·100, 직업 최고 단일이 평균 ±15% 안, 광역 전문화 조건). T1 9번(점감)은 기존
직업도 바꾼다: 기절·빙결·결박을 15초 안에 거듭 거는 바가 짧아져 100레벨 직업 최고 단일이 뱅가드 −2.6%, 아르카나 −1.4%,
오라클 −4.3% 내려간다(60레벨 오라클 −5.6%). 점감은 실제 엔진 동작이므로 이쪽이 맞는 값이다. 네 직업 모두 띠 안에 남는다.

| 레벨 | 뱅가드 | 윈드체이서 | 아르카나 | 오라클 | 소울바인더 | 템페스트 | 게일댄서 | 하모니스트 |
|---|---|---|---|---|---|---|---|---|
| 10 (전직 전) | 97 | 104 | 99 | 111 | 118 / 172 (체인리퍼) | | 123 / 319 (윈드댄서) | |
| 30 | 1849 | 2094 | 1727 | 1888 | 1957 / 4122 | 2115 / 3692 | 2144 / 6509 | 1633 / 5247 |
| 60 | 20419 | 19015 | 23372 | 20925 | 19044 / 45214 | 22017 / 41602 | 21708 / 69155 | 17056 / 62918 |
| 100 | 157236 | 181744 | 168013 | 143478 | 144650 / 367690 | 182688 / 311436 | 141605 / 466364 | 99391 / 363395 |

(기존 네 직업은 직업 최고 단일. 100레벨 여섯 직업 평균 162,461 기준 템페스트 +12.4%, 게일댄서 −12.8%.)

전문화 규칙 확인
- 소울바인더(광역) vs 템페스트(단일): 광역은 소울바인더가 높고(30: 4122 > 3692, 100: 368k > 311k), 단일은 템페스트가 높다(2115 > 1957,
  183k > 145k), 광역/단일 비도 소울바인더가 높다.
- 하모니스트(지원)는 단일이 게일댄서보다 21–30% 낮다. 지원 몫(받은 박자·공명력·보호막)은 시뮬레이터가 세지 않는다.
- 시뮬레이터의 100레벨 체인리퍼 바에는 결박을 거는 스킬이 없다(옭아매기·금 가는 소리가 바에 들지 않는다). 그래서 결박 가산은
  숫자에 0 으로 들어가 있다. 검토 전 템페스트의 결박 가산(벼락 터뜨리기·끝내기)이 시뮬레이터에서 죽어 있던 이유이고, 감전으로
  옮긴 뒤 계수를 다시 맞췄다(§검토 반영).

무기 계열별(같은 조건)

| 레벨 | 소울바인더 채찍 / 사슬낫 | 템페스트 채찍 / 사슬낫 | 게일댄서 철선 / 쌍선 | 하모니스트 철선 / 쌍선 |
|---|---|---|---|---|
| 30 | 1957 / 1677 | 2115 / 1663 | 2144 / 1448 | 1633 / 1257 |
| 60 | 19044 / 17310 | 22017 / 17437 | 21708 / 15037 | 17056 / 10507 |
| 100 | 144650 / 117464 | 182688 / 132994 | 141605 / 84157 | 99391 / 64578 |

광역은 사슬낫이 채찍보다 높다(소울바인더 100: 384k > 368k). 보조 계열 단일 격차는 열린 문제로 남긴다(§12).

### 8.3 지금 시뮬레이터(보정 없음)로 잰 값

같은 콘텐츠(검토 반영 후)를 저장소 시뮬레이터 그대로 돌리면 **윈드댄서 30레벨 단일 1425, 평균의 −23.2% 로 실패한다.** 휘모리·
바람 가르기·열두 부채의 박자 가산(`scale_by_stacks`), 맞받기(`guard`), 박자 강화가 0 으로 잡히기 때문이다. 체인리퍼는 감전·결박
조건부 피해가 빠져도 통과한다(30: 2045 / 2115, 100: 153k / 195k).

| 레벨 | 소울바인더 | 템페스트 | 게일댄서 | 하모니스트 |
|---|---|---|---|---|
| 10 | 117.6 (체인리퍼) | | 108.1 (윈드댄서, B2·B3 적용 상태) | |
| 30 | 2045 / 4138 | 2115 / 3587 | 1425 / 4156 | 1316 / 3920 |
| 60 | 19382 / 43900 | 22368 / 40854 | 13488 / 46173 | 12462 / 42827 |
| 100 | 153374 / 379045 | 194538 / 324100 | 90554 / 306615 | 85168 / 311360 |

결론: **이 콘텐츠는 T1 과 함께 넣어야 한다.** 보정 없는 시뮬레이터에 맞춰 윈드댄서를 올리면 실제 게임에서 박자·반격만큼 더 세진다.

---

## 9. 엔진 · 도구 추가

### 엔진: 없음

모든 스킬이 지금 있는 것만 쓴다: `damage`·`status`·`remove_status`·`pull`·`knockback`·`shield`·`mana`·`guard`·`zone`(`at: primary`,
`follow`)·`delay`·`show`(`count`·`radius`)·`when`(`status`·`of`·`min_stacks`·`previous_skill`)·`scale_by_stacks`, 전달 방식
`projectile`(`return`·`pierce`)·`leap`, 선택자 `circle`(`offset`)·`cone`·`line`·`include_self`. 특성은 `damage`·`skill_power`·
`cooldown`·`cost`·`crit_damage`·`damage_taken`·`stat`·`trigger`(`hit`·`crit`·`kill`, `mana`·`heal`·`refund`·`apply`)과 `when`
(`target_status`·`target_stacks`·`target_health_below`·`min_distance`·`max_distance`·`self_status`)만 쓴다. 스크래치 복사본에서
콘텐츠 검증 테스트가 모두 통과했다.

엔진 코드는 그대로지만 새 상태 하나(`shared_tempo`, §3.1)와 그 언어 키를 콘텐츠에 더한다.

선택(작음, 없어도 된다): `status` 액션에 `stacks_from: {status: tempo, of: caster}` — 시전자의 중첩 수만큼 걸기. 장단 맞추기의
조건 사다리 다섯 줄을 한 줄로 줄인다. 동작은 같아서 콘텐츠에는 필요 없다.

### 도구 T1: 밸런스 시뮬레이터 보정 (`gg.resona.clazz.balance.DpsSimulator`) — 필요

이유: 지금 시뮬레이터는 `When`·`ScaleByStacks`·`Guard`·`RemoveStatus` 를 기본 분기로 흘려 0 으로 세고, 자기 상태는 `empower`
하나만 본다. 박자·결박 연계·감전 소모·반격이 전부 빠져 윈드댄서가 −23–45% 로 잡힌다. 바꾸는 것:

1. 자기 상태를 중첩 맵으로 센다(`addSelf`, 최대 중첩·최대 지속 반영). 강화 계열(`mechanic: empower`) 전부를 합산 → 박자가 들어간다.
2. 이로운 상태가 자신에게 붙는 경우를 선택자로 판정(`self`, `primary`+`include_self`, 아군 포함 `area`+`include_self`).
3. `When`: `status`(자신/대상 중첩), `previous_skill`(직전 시전 기록), `caster_within`(참).
4. `ScaleByStacks`: 위력 × (1 + per_stack × min(중첩, max)).
5. `RemoveStatus`: 자신/대상 상태 제거.
6. `Guard`: 기대 반격 수 = min(max_counters, 지속 × 0.5회/초 × 대상 수), 마지막은 소수 반영, 0.4초 간격.
7. 추정(estimate): `When` × 0.6, `ScaleByStacks` 는 3중첩, `Guard` 는 기대 반격 수.
8. 휘두르기 계열 거리: 끝 구간이 있으면 (끝 시작 + 사거리)/2, 없으면 사거리 × 0.7 (채찍 5.5, 사슬낫 3.15, 철선 2.66). 지금은 근접
   3·그 외 12 로 고정이라 `min_distance`·`max_distance` 특성이 실제와 다르게 켜진다.
9. 제어 점감(검토에서 추가): 기절·빙결·결박(`mechanic().diminished()`)을 대상에 걸 때 엔진 `DiminishingReturns` 와 같이
   15초 창 안에서 100→50→25%→면역, 0.2초(4틱) 미만은 걸리지 않는다. 없으면 결박 가산과 기절·빙결 연계를 15초마다 몇 번이든
   온전히 센다. 등급별 제어 저항(보스 1.0 등)은 넣지 않았다(시뮬레이터 대상은 일반 등급).

1–8 은 다른 네 직업 숫자를 바꾸지 않는다(그 직업들이 쓰지 않는 키만 센다). 9 는 바꾼다(§8.2, 최대 −5.6%). 전체 diff 는 부록 A.

---

## 10. PvP · 점감

- 결박을 거는 새 스킬은 옭아매기(두 계열)와 금 가는 소리(채찍) 둘뿐이다. 둘 다 재사용 대기가 있고, 결박은 기절·빙결과 점감 창을
  나눈다. 플레이어 최대 1초라 옭아매기 1.5초도 PvP 에서는 1초다. 조이기·금 가는 소리 메아리는 결박을 **끊으므로** 연속 제어가
  되지 않는다.
- 점감 창은 걸 때마다 다시 시작한다. 옭아매기 → 휘감기 → 옭아매기를 한 대상에 이으면 1.5 → 0.75 → 0.375초, 그다음은 면역이다.
  15초 안에 제어를 쉬어야 창이 풀린다. 결박 보너스를 노리는 연계는 한 무리에 한두 번이다.
- 끌어오기는 `players` 기본값이 **켜짐**(엔진 `SkillParser`, PvP 에서는 `PVP_DISPLACEMENT_FACTOR` 0.5 배)이다. 검토 전 문서는
  "끌어오기는 플레이어에게 걸리지 않는다"고 적었지만 틀렸다. 정리:
  - 목줄 걸기의 장판 끌어오기(1초마다 5회)는 `players: false` 로 껐다. 켜 두면 0.5 배여도 5초 동안 플레이어를 끌고 다닌다.
  - 조이기 사슬낫판(한 번, 1.1)과 금 가는 소리 사슬낫판(한 번)은 기존 낚아채기와 같이 켜 둔다(0.5 배). 한 번뿐이고 재사용
    대기가 길다.
  - 보스는 제어 저항 1.0 이라 끌리지도 묶이지도 않는다. 챔피언 0.5, 정예 0.25.
- 맞받기는 기절을 넣지 않았다(가림새가 이미 기절 1회). 반격은 박자를 주지 않는다. 반격 3회 × 2초가 PvP 에서 길면
  `max_counters` 를 2로 줄인다.
- 장단 맞추기·열두 부채가 아군에게 주는 것은 받은 박자(`shared_tempo`)다(`who: allies`, 자신 제외). 휘모리·대무 계수와 장단
  맞추기의 조건은 `tempo` 만 보므로, 받은 박자는 넘겨줄 수도 쏟을 수도 없다. 정화되지 않는다.
- 한달음 냉기(쌍선)는 다른 냉기와 겹쳐 빙결로 넘어갈 수 있다. 빙결은 점감 대상이라 연속 제어로 이어지지 않는다.

---

## 11. 아트 · 문구

- 스킬 아이콘 14개(`skill/<id>`): lashing_snare, tether, cinch, lightning_lash, shock_burst, finisher, first_crack, gust_cut,
  counter_dance, gale_flurry, keep_time, rhythm_cheer, onrush, twelve_fans. 아이콘이 없으면 `material` 아이템으로 보인다. 대체 아이템
  넷은 다른 직업 스킬과 같다(목줄 걸기 = 덫 `tripwire_hook`, 금 가는 소리 = 공명 광선 `end_rod`, 장단 맞추기 = 공명 찬가 `jukebox`,
  열두 부채 = 화약 화살 `firework_rocket`). 한 사람의 스킬 칸에 함께 뜨지 않으므로 그대로 둔다.
- 연출 모델 3개: `fx/ult/great_whip`(lead 대체), `fx/ult/great_sickle`(iron_hoe 대체), `fx/ult/guard_fan`(paper 대체). 모델이 없을
  때 대체 아이템으로 보이는 것은 기존 궁극기와 같다. 쌍선 투사체는 기존 `fx/twin_fan` 을 쓴다.
- 언어 키 추가 하나: `combat.effect.shared_tempo.name`(받은 박자)·`.desc`(§3.1). 상태 아이콘은 박자 아이콘을 같이 쓴다. 스킬·특성·
  전문화 이름과 설명은 YAML 안에 있다. 박자 설명은 `<value>` 를 쓰므로 B2 에도 그대로다.
- 이름은 WRITING.md §7 을 따랐다: 뜻이 바로 읽히는 우리말(옭아매기·목줄 걸기·조이기·끝내기·맞받기·추임새·한달음), 국악
  장단 말(휘모리·장단)은 윈드댄서 세계관(순례단 춤)에 맞춰 썼다. "장단"은 스킬 둘(장단 맞추기·장단 마당)과 전문화 이름에만 남기고
  특성 이름에서는 뺐다(한 화면에 세 번 넘게 겹쳤다). 궁극기 둘은 세계관 이야기에 기댄다(금 가는 소리 = 시원의 종이 깨질 때 난
  소리라는 사구 사람들의 믿음, 열두 부채 = 기사단 의장대 부채잡이 열둘). 특성 문구 둘은 수련 NPC 의 말로 썼다: 도르카 반장(사투리)
  과 하늬 선생. 둘 다 신규 문서의 말투 카드에 맞췄다.
- 스킬 설명 줄은 기존 스킬 설명 길이(한 줄 최대 55자, 줄바꿈 없음)에 맞춰 나눴다.

---

## 12. 열린 문제 · 확인하지 않은 것

1. **실제 클라이언트에서 확인하지 않았다.** 판정 범위(끝내기 4.5–7.5칸 원, 번개 채찍질 끝 원), 목줄 장판이 적을 따라다니는 모양,
   열두 부채 `show count: 12` 배치(시전한 곳에 고정), 소리 겹침, 설명 줄 길이, 받은 박자 아이콘 표시, 체감 속도 모두 미확인.
   들어간 뒤 클라이언트로 보는 단계가 따로 필요하다.
2. **보조 무기 계열 단일 격차.** 100레벨 단일에서 사슬낫이 채찍보다 19–27%, 쌍선이 철선보다 35–41% 낮다(기존 직업: 검방패
   −12%, 종지팡이 −16%). 10레벨부터 사슬낫 −14%, 쌍선 −13% 라 대부분 기본 키트에서 온다. 쌍선·사슬낫은 광역·지원 쪽이 강하므로
   (소울바인더 사슬낫 광역이 채찍보다 높다) 의도한 몫도 있지만, 쌍선 게일댄서는 따로 손볼 필요가 있다.
3. 시뮬레이터는 결박·감전을 실제 상태로 본다(`When`). 100레벨 체인리퍼 바에는 결박을 거는 스킬이 없어 결박 가산이 0 이다. 소울바인더
   실전 수치는 옭아매기를 바에 넣는 만큼 조금 높다. 채찍 끝 거리는 고정 5.5칸이라 끝 구간 특성은 늘 켜진다. 실제로는 끝을
   놓치는 만큼 템페스트가 낮다.
4. 보스는 결박·끌어오기가 안 된다. 소울바인더 직업 핵심 특성(묶인 적 대상)은 뱅가드 "독 안에 든 쥐"(`van_doom_blade`)처럼 일반·정예 몹 상대 몫으로 남겼다.
   보스전에서 소울바인더는 조이기·목줄의 기본 피해만 쓴다.
5. 지원 몫(하모니스트의 받은 박자·공명력·보호막, 벼락 터뜨리기가 지우는 파티 감전 몫)은 숫자로 재지 않았다.
6. 금 가는 소리 끝 구간 9.8 은 궁극기 가운데 가장 높다. 클라이언트에서 끝 구간을 맞히기 쉬우면 끝 가산 2.6 → 2.0 으로 내린다.
7. B2(박자 +2%) 는 신규 문서 §5 의 박자 수치도 함께 바꿔야 한다. 받은 박자는 중첩마다 4%(8초)다: 하모니스트의 몫은 넘겨주는 피해다.
8. 100레벨 템페스트 +12.4%, 게일댄서 −12.8% 로 둘 다 띠(±15%) 안이지만 끝에 가깝다. 클라이언트 확인 뒤 끝내기 기본 계수(3.8)와
   휘모리 계수(0.9)를 먼저 만진다.
9. (구현 검토) 엔진은 액션마다 대상을 다시 고른다. 끝내기 채찍판처럼 `max: 1` 범위로 친 뒤 같은 범위로 가산 피해·감전 해제를
   다시 고르면, 첫 타에 대상이 죽었을 때 끝 원(반지름 1.6칸) 안의 다른 감전된 적이 가산 피해를 받고 감전을 잃는다. 옆에 붙은
   적에게만 생기고 피해가 작아 그대로 두었다. 옭아매기(최대 5)·금 가는 소리의 결박·감전 줄도 같은 이유로 죽은 대상 대신 다음 적에게 간다.
10. (2차 검토) 플레이어의 원소 저항은 장비·특성 어디에서도 오르지 않아 0 이다. 원소로 치는 근접 몹(늪지기 `ash_bogkeeper` 화염
   근접, 60레벨 한 대 약 1.2천)은 방어력을 통째로 건너뛰어 경갑·법복 직업이 가장 크게 맞는다. 모든 직업 공통이라 전문화 패시브로
   덮지 않고 남겼다. 장비 접사나 방어 유형 고유 효과에 원소 저항을 넣는 것은 BALANCE.md 쪽 결정이다.

---

## 13. 검토 반영

엔진 파서(`SkillParser`·`ActionExecutor`·`EffectParser`·`TalentParser`·`StatusEffectEngine`·`DiminishingReturns`)를 직접 읽고 YAML 을
대조한 뒤 고친 것. 고친 YAML 은 스크래치 복사본에 다시 옮겨 콘텐츠·밸런스 테스트를 실패 0 으로 통과했다(§8.2). 클라이언트 확인은
여전히 하지 않았다.

**고장·무한 순환**
1. 장단 맞추기·열두 부채가 아군에게 `tempo` 를 주던 것을 새 상태 `shared_tempo`(받은 박자, §3.1)로 바꿨다. 이유: 하모니스트 둘이
   서로 박자를 넘겨 쌓지 않고도 매번 5중첩을 다시 넘기는 순환이 생기고, 받은 윈드댄서가 휘모리·대무에 공짜 박자를 썼다. 받은 박자는
   피해 증가(강화 2%/중첩)만 하고 넘기거나 쏟을 수 없다. 상태 정의·언어 키를 §3.1 에 더했다.
2. 맞받기 반격마다 박자 1 을 주던 것을 뺐다. 몹 무리 속에서 시전 한 번에 박자 4(시전 1 + 반격 3)가 쌓여 "다른 동작을 이어야
   쌓인다"는 규칙이 무너졌다.
3. 하모니스트 핵심 특성 "남은 가락"(대무 적중 시 박자 2)은 동작하지 않았다. 특성 발동은 적중 즉시이고 대무가 마지막 액션에서 박자를
   전부 지운다. 대무 적중 시 장단 마당 재사용 대기 6초 환급으로 바꿨다(발동 대기 2초). "특성은 박자를 주지 않는다"의 예외도 없앴다.
4. 열두 부채의 `show`·장판이 시전자를 따라간다고 적었지만 `show` 는 생성 위치에 고정된다. 장판·연출·마무리를 모두 시전한 곳에
   고정하고(`at: caster`·`follow: true` 제거) 설명도 그렇게 고쳤다.

**결박 · 보스 · 점감**
5. 템페스트 전문화의 결박 가산(벼락 터뜨리기 결박 가산 줄, 끝내기 "결박을 깨면 더 세다")을 감전으로 옮겼다. 보스는 결박되지 않고
   (제어 저항 1.0), 템페스트 바에는 결박을 거는 스킬이 없어 가산이 죽어 있었다. 끝내기는 감전된 적에게 가산 {1.1, 0.06}(사슬낫
   {1.0, 0.05})을 주고 감전을 끊는다. 기본 계수 4.0 → 3.8. 벼락 터뜨리기는 결박 줄을 빼고 주 대상 계수 {0.8, 0.04} → {0.9, 0.045}.
6. 템페스트 핵심 특성 "묶인 급소"(결박 대상 조건)를 "급소 치기"(끝내기 치명타 피해 +25%)로 바꿨다. 같은 이유(보스 면역·바에 결박
   없음). 처음엔 번개 채찍질까지 넣었더니 100레벨 템페스트가 띠 끝을 넘었다.
7. 조이기: 결박 가산이 피해의 절반을 넘던 것을 줄였다. 기본 {2.4, 0.2} → {2.8, 0.2}, 결박 가산 {2.6, 0.2} → {2.0, 0.15}. 점감
   때문에(15초 창, 걸 때마다 다시 시작) 한 무리에 결박을 두세 번 넘게 걸 수 없어서, 가산을 크게 두면 두 번째 조이기부터 반토막이
   난다. 설명 "두 배 넘는" → "더 큰".
8. 목줄 걸기: 결박 가산은 결박이 1.5초라 맥동 1–2회에만 붙는다. 계수는 그대로 두고 §8.1 값을 실제대로 고쳤다.
9. 시뮬레이터에 제어 점감을 넣었다(T1 9번, 부록 A). 없으면 결박·기절·빙결 연계를 15초마다 몇 번이든 온전히 센다. 기존 직업이
   최대 −5.6% 내려간다(§8.2).

**PvP**
10. 문서는 "끌어오기는 플레이어에게 걸리지 않는다"고 했지만 `pull`·`knockback` 의 `players` 기본값은 켜짐이다(0.5 배). 목줄 걸기
    장판의 맥동 끌어오기(5초 동안 5회)를 `players: false` 로 껐다. 한 번뿐인 끌어오기는 낚아채기와 같이 둔다(§10).

**계수 · 숫자**
11. 바람 가르기 기본 1.9 → 2.1, 휘모리 네 타 0.85 → 0.9. 게일댄서 100레벨 단일이 점감 반영 뒤 띠 하한(−15%)에 붙어 있었다(지금
    −12.8%). 휘모리는 고른 적을 가운데 둔 2칸 원에서 둘(`max: 2`)을 베므로 설명에 "바로 옆의 적 하나도 같이 베인다"를 넣었다
    (구현 검토에서 부채꼴 → 대상 둘레 원: 부채꼴은 시전자에게 가까운 순이라 앞에 선 잡몹 둘이 네 번을 다 받았다).
12. 윈드댄서 "빈틈" 치명타 피해 0.12 → 0.10. 같은 칸(9단 열 0)이 뱅가드·아르카나·오라클은 0.10, 체인리퍼 0.08 이다(윈드체이서는 피해 0.05). 0.12 는 가장 높았다.
13. §8.1·§8.2·§8.3 표를 검토 후 콘텐츠로 다시 잰 값으로 바꿨다. §8.3 은 저장소 시뮬레이터 그대로 돌린 값이다(여전히 윈드댄서
    30레벨 −23.2% 로 실패).

**설명 · 이름(WRITING.md §7)**
14. 맞받기 쌍선 설명 "12칸"을 실제 `counter_range` 14 에 맞췄다. 번개 채찍질 설명에 끝 타격 거리(8–11칸)를 적었다. 끝 타격은 줄
    대상과 따로 고른다는 주석을 달았다.
15. 한 줄이 기존 설명 최대 길이(55자)를 넘던 설명(목줄 걸기, 금 가는 소리, 추임새, 한달음, 열두 부채 등)을 나눴다. 줄바꿈이
    자동으로 되지 않는다.
16. 하모니스트 직업 소개 `role` 의 "신속" → "가속". 게임 안 상태 이름이 가속이다. §6·§8.1·§1.2 도 같이 고쳤다.
17. 템페스트 전문화 설명 둘째 줄을 감전 중심으로 고쳤다(§4).
18. 특성 이름 11개를 바꿨다. "장단"이 한 화면에 셋 넘게 겹치거나, 뜻이 흐리거나, 효과와 맞지 않았다:
    빨리 감기 → 감아 들이기, 쉬지 않는 손 → 몰아치기, 넓게 퍼지는 소리 → 넓게 후리기, 손에 익은 순서 → 늘 하던 순서,
    매듭 손질 → 줄 손질, 찬 바람결 → 굳은 발목, 장단 타기 → 박자 타기, 휘도는 바람 → 크게 돌기, 쉬지 않는 춤 → 끊김 없이,
    장단 잇기 → 이어 부르기, 마당에 부는 바람 → 판 깔기. 묶인 급소 → 급소 치기(6번).
19. 특성 문구: 노르만 영감의 말은 신규 문서 말투 카드와 맞지 않아 하늬 선생의 말로 바꿨다. 도르카 반장의 말은 사투리로 고치고
    작은따옴표로 감쌌다(큰따옴표로 시작하는 값은 YAML 이 깨진다). 효과와 어긋나던 문구(더 멀리 → 더 크게, 더 넓게 → 더 세게,
    두 번 넘게 → 두 번)를 고쳤다.
20. 열두 부채 설명에 짧은 내력 "기사단 의장대 부채잡이 열둘을 본떴다."를 넣었다.

**그대로 둔 것**
- 소울바인더 직업 핵심 특성(묶인 적 대상)은 보스에게 듣지 않지만 뱅가드 "독 안에 든 쥐"(`van_doom_blade`)와 같은 선례로 남겼다(§12-4).
- 스킬 아이콘 대체 아이템 넷이 다른 직업과 같다. 한 사람 스킬 칸에 함께 뜨지 않아 그대로 둔다(§11).
- 한달음 쌍선판 냉기는 다른 냉기와 겹쳐 빙결이 될 수 있다. 빙결은 점감 대상이라 연속 제어가 되지 않는다(§10).

---

## 부록 A. T1 시뮬레이터 보정 diff

`plugin/src/main/java/gg/resona/clazz/balance/DpsSimulator.java` 기준(2026-12-18 저장소 상태). §9 T1 1–9 전부(9 = 제어 점감). 저장소 루트에서 `patch -p1`.

```diff
--- a/plugin/src/main/java/gg/resona/clazz/balance/DpsSimulator.java
+++ b/plugin/src/main/java/gg/resona/clazz/balance/DpsSimulator.java
@@ -58,6 +58,15 @@
     public static final double BOW_DRAW = 1.0;
     /** Bleed only ticks while the target moves. */
     public static final double BLEED_UPTIME = 0.5;
+    /** Attacks per second of one normal monster against the character (guard counters). */
+    public static final double MOB_ATTACKS_PER_SECOND = 0.5;
+    /** Bar-choice estimate: share of casts whose conditional part applies, typical stacks for scaled parts. */
+    static final double ESTIMATE_WHEN = 0.6;
+    static final int ESTIMATE_STACKS = 3;
+    /** Control diminishing returns (combat.yml control-dr-window-seconds, StatusEffectEngine): 100% → 50% → 25% → immune. */
+    static final double DR_WINDOW_SECONDS = 15;
+    private static final double[] DR_FACTORS = {1.0, 0.5, 0.25, 0.0};
+    private static final double MIN_CONTROL_SECONDS = 0.2;
 
     /** Fight setup. */
     public record Scenario(String id, int targets, double seconds) {
@@ -252,6 +261,11 @@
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
@@ -322,6 +336,11 @@
         final Map<String, Double> value = new HashMap<>();
         final Map<String, Effect> target = new HashMap<>();
         final Map<String, Double> self = new HashMap<>();
+        final Map<String, Integer> selfCount = new HashMap<>();
+        int drLevel;
+        double drResetAt;
+        String prevSkill;
+        String castPrev;
         final Map<String, Double> marks = new HashMap<>();
         final Map<String, Double> icd = new HashMap<>();
         final Map<String, Double> dither = new HashMap<>();
@@ -336,7 +355,13 @@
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
@@ -397,6 +422,8 @@
                     * (1 - Math.clamp(sheet.get(Stat.COOLDOWN_REDUCTION), 0, CDR_CAP));
             ready.put(d.id(), fireAt + cd);
             casts.merge(d.id(), 1, Integer::sum);
+            castPrev = prevSkill;
+            prevSkill = d.id();
             double power = mods.power(d.id(), d.tags());
             if (castTime > 0) at(fireAt, () -> deliver(d, r, power));
             else deliver(d, r, power);
@@ -458,8 +485,8 @@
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
@@ -473,6 +500,29 @@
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
@@ -549,7 +599,7 @@
                 double bonus = mods.critBonus(hit, this);
                 critMult = 1 + cc * (cd + bonus - 1);
             }
-            double dealt = selfStacks("empower") > 0 ? 1 + statusMagnitude("empower") : 1;
+            double dealt = 1 + selfEmpower();
             double taken = 1 + statusMagnitude("shock") * stacks("shock");
             double amount = weapon * coef * main * ampMult * critMult * (1 - mitigation) * dealt * taken * talent;
             double sum = amount * n;
@@ -579,7 +629,7 @@
                         StatusEffectDef def = statuses.get(ap.effect());
                         if (def == null) break;
                         double dur = ap.seconds() > 0 ? ap.seconds() : def.durationTicks() / 20.0;
-                        if (ap.self()) self.merge(def.id(), t + dur, Math::max);
+                        if (ap.self()) addSelf(def, dur, ap.stacks());
                         else applyTarget(def, dur, ap.stacks(), 1, hit.skill());
                     }
                     case TalentEffect.Consume c -> target.remove(c.effect());
@@ -592,6 +642,14 @@
         void applyTarget(StatusEffectDef def, double dur, int stacks, int n, String skill) {
             Effect e = target.get(def.id());
             double cap = def.maxDurationTicks() > 0 ? def.maxDurationTicks() / 20.0 : Double.MAX_VALUE;
+            if (def.mechanic().diminished()) {
+                // the target shares one window for stun, freeze and bind, like the live engine
+                if (t >= drResetAt) drLevel = 0;
+                dur = Math.floor(Math.min(cap, dur) * 20 * DR_FACTORS[Math.min(drLevel, DR_FACTORS.length - 1)]) / 20.0;
+                if (dur < MIN_CONTROL_SECONDS) return;
+                drLevel++;
+                drResetAt = t + DR_WINDOW_SECONDS;
+            }
             if (e == null || e.until <= t) {
                 e = new Effect(def, Math.min(def.maxStacks(), Math.max(1, stacks)), t + Math.min(cap, dur), t + def.tickInterval() / 20.0,
                         n, skill);
@@ -664,8 +722,48 @@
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
