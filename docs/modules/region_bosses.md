# 지역 보스와 결투가

스토리와 상관없이 지역마다 사는 큰 짐승 일곱과, 말을 걸면 1대1로 겨루는 사람 여섯이다. 시안과 요구는
`docs/concepts/REGION_BOSS_BRIEFS.md`, 몸 만들기는 `docs/modules/mob_remake.md` §9–10 의 순서를 그대로 따른다.

## 1. 지역 보스

| 몬스터 | 레벨 | 보금자리(부지) | 규칙 클래스 | 한 줄 |
|---|---|---|---|---|
| 밭갈이 `plowbadger` | 10 | 뒤집힌 밭 `badger_sett` | `BadgerRule` | 지나간 자리에 고랑이 남고 그 고랑으로는 더 빨리 온다 |
| 못등 `nailback` | 22 | 못 없는 대장간 `nailess_smithy` | `NailbackRule` | 등에 멘 고철 네 묶음이 곧 공격 넷. 떨어뜨리면 그 공격이 멈춘다 |
| 빈 그림자 `emptyshadow` | 36 | `glass_den` | `ShadowRule` | 몸이 안 보여도 그림자는 남는다 |
| 소리 줍는 부엉이 `soundowl` | 52 | `bell_burrow` | `OwlRule` | 앞을 못 보고 제일 시끄러운 쪽으로 온다 |
| 식은 숯 `coldember` | 66 | `cinder_den` | `EmberRule` | 젖으면 빠르고 마르면 뜨겁다 |
| 여분의 다리 `spareleg` | 80 | `spare_shelf` | `BridgeRule` | 다리인 척 걸려 있다가 감아 조인다 |
| 밑구름 `undercloud` | 95 | 젖은 처마 밑 `wet_hollow` | `CloudRule` | 바닥 밑으로 헤엄친다. 지나가는 자리가 젖는다 |

- **나고 돌아오기**(`mob/boss/RegionBosses`, 설정 `modules/mob.yml` `region-bosses`): 보금자리에 늘 있고 잡히면 30분 뒤 돌아온다.
  싸우는 사람이 늘면 생명력이 는다. 몬스터 스폰은 없다(`zones/regions.yml` 의 보금자리 구역).
- **전리품**: 그날 처음 잡으면 `region_<id>`(지역 보스 표 + 재료 둘 + 머리 장식 5 %), 다시 잡으면 `region_<id>_again`(재료 하나).
  재료로 장비 일곱을 만든다(`recipes/region_bosses.yml`).
- **머리 장식**: `look_<id>` 토큰을 쓰면 투구 외형으로 익힌다. 태그 `look_helmet` 은 어떤 투구에든 맞는다.
- **보금자리**(`zone/build/lair`): 월드가 만들어진 뒤에 붙는 부지라 스스로 `own()` 을 준다. 서버가 켜질 때 없으면 짓는다.
  시안의 "가장 낮은 하늘섬" 은 너무 좁아서 밑구름은 `bellmetal_reef` 섬 속 빈 굴에 산다.

## 2. 결투

| 결투가 | 직업 | 결투장(부지) | 좌표 | 싸우는 법 |
|---|---|---|---|---|
| 리노 마른 `rinomaren` | 윈드체이서 | 과녁 세 개 `duel_rinomaren` | 333, -36 | 쏜 화살을 주워 쓴다. 밟으면 부러진다 |
| 이졸데 `isolde` | 아르카나 | 칠판 앞 `duel_isolde` | 1351, -1082 | 다음 주문 셋을 적어 놓고 읽는다 |
| 란샤 `ransha` | 윈드댄서 | 등불 무대 `duel_ransha` | 605, -1248 | 마지막 움직임을 한 박자 뒤에 따라 한다 |
| 구드룬 `gudrun` | 뱅가드 | 문짝 없는 문 `duel_gudrun` | -478, -2084 | 줄을 긋고 넘어오면 받아친다 |
| 수사 오트마 `ottma` | 오라클 | 건져 올린 종 `duel_ottma` | -1350, -590 | 세 번 울리면 회복한다. 세게 때리면 끊긴다 |
| 카밀로 `camillo` | 체인리퍼 | 배 없는 선창 `duel_camillo` | -1007, -47 | 사슬 끝이 아프고 가까이는 약하다 |

- **흐름**(`gg.resona.duel`): 대화 선택지 `open: duel, id: <이름>` → 결투장 안으로 옮김 → 밧줄 16칸(반지름 11.2) → 3초 → 시작.
  레벨은 도전자와 같다. 한 결투가는 한 번에 한 사람만 받는다.
- **둘만 싸운다**: 바깥 사람의 공격과 회복은 닿지 않고, 결투가의 공격도 구경꾼에게 닿지 않는다. 물약은 쓸 수 없다.
- **진다**: 생명력이 다하거나, 밧줄 밖에 3초 넘게 있거나, 접속을 끊으면 진다. 죽지 않고 아무것도 잃지 않는다. 끝나면 둘 다 회복한다.
- **이긴다**: 처음 이기면 그 사람의 무기 외형(`look_<이름>`)을 바로 익히고 업적으로 칭호를 얻는다. 이긴 횟수는 대화 깃발 `duel.<이름>`.
- **모닥불**: 여섯을 다 이긴 사람이 `duel_fire`(64, -132) 가까이 오면 여섯이 나타나 한마디씩 하고 마지막 칭호를 준다(`interact: duel_fire`).
- **결투가의 몸**: NPC 에 `body: <몬스터 id>` 를 쓰면 스킨 대신 그 몬스터의 몸을 입는다. 싸우는 동안은 `NpcService.away` 로 자리를 비운다.
- 말: 대화는 `dialogues/duelists.yml`, 싸움 뒤와 모닥불에서 하는 말은 `modules/duel.yml`. 초상은 `tools/pack/art/duelist_portraits.py`.
- 관리 명령: `/rpgduel <이름>`(대화 없이 시작).
