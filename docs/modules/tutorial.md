# 튜토리얼 모듈 (`tutorial`)

패키지 `gg.resona.tutorial`. 새 캐릭터의 첫 상륙 안내(GDD §7)와 상황별 도움말을 맡는다. 단계 상태 기계는 캐릭터 데이터
`tutorial.state` 에 저장되어 접속 종료·캐릭터 전환·서버 재시작 뒤에도 그 자리에서 이어지고, 첫 대화창에서 건너뛸 수 있다.
의존(모두 선택): `npc`(미라·대화·선택지 확장), `zone`(앵커·지역·신전), `combat`(허수아비·피해 이벤트), `clazz`(직업·스킬),
`mob`(회피 훈련 몬스터), `item`(반지·보상), `quest`(첫 메인 퀘스트), `hud`(상단 문구·나침반·토스트), `ui`(화면).
빠진 모듈의 목표는 계획에서 빠지고, 목표가 하나도 남지 않은 단계는 건너뛴다.
콘텐츠: `content/tutorial_stops`(항구 둘러보기 장소), `content/tutorial_tips`(상황별 도움말). 설정: `modules/tutorial.yml`.
메시지: `lang/ko_kr/tutorial.yml`.

```java
TutorialService tutorial = plugin.services().require(TutorialService.class);
if (tutorial.isActive(player)) { ... }               // 온보딩 중에는 자기 팝업을 미룬다
tutorial.trigger(player, TipTrigger.ELITE);          // 처음 한 번만 도움말
tutorial.addListener(new TutorialService.Listener() {
    @Override public void finished(Player p, Status s) { ... }
});
```

## 1. 흐름

```
CharacterLoadEvent(firstTime) → eligible 표시, tutorial_start 앵커로 이동 → 40틱 뒤 도착 처리
  → 첫 대화창(갑판장): [항구부터 보고 내릴게] [바로 내릴게] [안내는 필요 없어 → 건너뛰기 확인]
     Esc = 나중에(최대 max-offers 회 자동 제안, 이후 /튜토리얼 로만)
  1 도착     인트로 3장면: 이동·점프 정지(걸음 속도 0 + 점프 수정자), HUD 숨김, 장면마다 제목 + 갑판장 한마디(채팅, `tutorial.voice.intro.<장면>`)
             + 앵커로 카메라 패닝. 웅크리기 = 다음 장면. 컷신이 돌지 않는 채로 인트로 단계에 있으면 웅크리기로 넘어간다
  2 직업     직업 소개 화면(이름·별칭·설명·역할·난이도·주 능력치·무기). 시작 장비·스킬은 clazz 모듈이 이미 지급
  3 항구     tutorial_stops 순서대로: 미라 → 가론 → 오르반 → 광장 신전 → 누리 → 세실. 나침반 표시 + 빛줄기(본인만 보임)
  4 훈련장   허수아비 5회 공격 → 공명 자세(F) → 1·2번 스킬 → 허수아비 파수꾼의 예고 공격 회피 1회
  5 성장     능력치 포인트 배분(자체 화면) → 장신구 착용(반지 지급, 장비 창 버튼)
  6 들판으로 미라에게서 「갈대피리 마을의 편지」 수락 → 필드 지역 진입
  → 완료: 제목·토스트·완료 보상, Activity.TUTORIAL "complete"
```

- 단계가 바뀔 때: 화면 제목(단계 이름 + "안내 n/m"), 종소리 하나, 채팅 요약 한 줄 + 힌트 한 줄 + `[다시 보기]`(→ `/튜토리얼 안내`).
- 진행 중 화면 위 흰 보스 바(팩에서는 투명, 제목만 보임)에 `안내 n/m 단계 · 목표` 한 줄. HUD 보스 바 3개가 다시 그려지면
  (`HudService.onBarsShown`) 그 아래로 다시 붙는다.
- 목표 하나를 끝내면 작은 경험치 구슬 소리만 낸다. 메시지는 단계 단위로만 보낸다(도배 방지).
- 대상 위치(NPC, 신전 코어, 가장 가까운 허수아비, 훈련 몬스터, 퀘스트 의뢰인, 북문)가 있으면 HUD 나침반 표시
  `tutorial:target` 과 `END_ROD` 빛줄기(10틱마다, 12블록, 6블록 이내면 생략)를 띄운다. 훈련장 안에서는 표시를 거둔다.
- 오래 진행이 없으면(150초) 채팅으로 한 번 알린다. 이후 120초 간격, 단계마다 최대 3회. 전투 중·화면이 열려 있으면 미룬다.
- 안내 중 마을을 벗어나면(안전 지역·던전 입구 제외, 6단계 전) 한 번만 "아직 남아 있음"을 알린다. 막지는 않는다.
- 미라의 인사 노드(`extensions: true`)에 "다음엔 뭘 하면 돼?"(진행 중, 단계별 미라 대사) 또는 "항구 안내 부탁해."(시작 전)
  선택지가 붙는다.

### 1.1 목표 판정

| 목표 | 판정 |
|---|---|
| 인트로 | 컷신 종료(건너뛰기 포함). 기다리지 않고 "바로 내릴게"를 고르면 본 것으로 친다 |
| 직업 소개 | 화면에서 확인/닫기. 직업이 없으면 바로 완료 |
| 대화 | `RpgActivityEvent(TALK, key = npc id)` |
| 신전 | `RpgActivityEvent(INTERACT, "waystone:<id>")` |
| 허수아비 | `RpgPostDamageEvent` 대상이 `isDummy()` 이고 공격자가 플레이어, 실제로 들어간 피해 |
| 공명 자세 | `SkillService.isInStance` (1초 주기) |
| 스킬 n | `RpgActivityEvent(SKILL_CAST, context slot = n)`. 그 칸이 비어 있으면 완료 처리 |
| 회피 | 본인 전용 훈련 몬스터가 예고 공격을 시작할 때 범위(+1) 안에 있었고, 그 능력에 맞지 않고, 발동 시 범위 밖 |
| 능력치 | 남은 포인트 0 (1초 주기) |
| 장신구 | 장신구 칸 4개 중 하나라도 착용 (1초 주기). 지급한 반지를 잃어도 다른 장신구로 완료 가능 |
| 퀘스트 | `QuestService.state` 가 ACTIVE/READY/COMPLETED. npc 모듈이 없으면 단계 안내 화면의 [퀘스트 받기] |
| 출발 | `depart-types` 지역 진입(`REACH` 활동 또는 현재 지역) |

이미 만족한 조건(전에 자세를 써 봤다, 포인트가 없다, 퀘스트를 받았다)은 단계에 들어가자마자 넘어간다. 숙련자는 막히지 않는다.

### 1.2 회피 훈련 몬스터

`training.dodge.mob`(기본 `scarecrow_sentinel`)을 레벨 1, 생명력 ×6, 피해 ×0.05, 전리품·보상 없음, 훈련장 앵커에 9블록
목줄로 플레이어마다 하나 만든다(태그 `tutorial:<uuid>`). 훈련장 밖으로 나가거나 단계가 바뀌거나 접속을 끊으면 지우고,
(다른 경로로) 죽으면 3초 뒤 다시 만든다. **쓰러지지 않는다**: 진짜 `scarecrow_sentinel` 이라 처치하면 KILL 활동(퀘스트·현상
의뢰·도감·업적)이 나가고 3초마다 다시 나오므로 처치 농장이 된다. 그래서 `RpgDamageEvent`(HIGHEST)에서 최대 생명력 10% 아래로
떨어뜨리는 피해를 그 선에서 멈추고 다음 틱에 생명력을 다 채운다(단계마다 한 번 "쓰러지지 않음" 안내). 서버 전체 최대 `max-active`(6); 넘치면 "훈련장이 붐빔"을 한 번 알리고 자리가 나면 나온다.
예고 공격 판정은 몬스터 모듈이 시전 중인 몬스터에 거는 이동 속성 `resona:mob_cast_root` 를 본다(몬스터 모듈 내부 규칙에 의존).
플레이어가 범위(+2) 안에 30초 머무는 동안 몬스터가 한 번도 공격하지 않으면(AI·지역 규칙 문제) 회피 1회로 쳐서 막히지 않게 한다.

### 1.3 허수아비

`training_dummy_*` 허브 앵커마다 combat 모듈 훈련용 허수아비(`TrainingDummies.spawn`)가 있는지 30초마다 확인하고 없으면
세운다(불러온 청크만, 앵커 4개 × 작은 범위 조회). combat 은 `TrainingDummies` 를 서비스로 내지 않아서, 같은 틱에 만들고 지우는
표식 마네킹을 `CombatService.owner` 에 물어 얻는다.

## 2. 공개 API (`TutorialService`)

| 메서드 | 설명 |
|---|---|
| `DATA`, `SETTINGS` | 캐릭터 키 `tutorial.state`(`TutorialData`), 계정 키 `tutorial.settings`(`TutorialSettings`) |
| `status(p)` / `step(p)` / `isActive(p)` / `isFinished(p)` | NONE·ACTIVE·COMPLETED·SKIPPED / 현재 단계 |
| `inCinematic(p)` | 인트로 재생 중(이동 정지, HUD 숨김) |
| `offer(p)` / `start(p, watchIntro)` / `skip(p)` | 첫 대화창 / 대화창 없이 시작 / 건너뛰기(건너뛰기 보상 지급) |
| `openMenu(p)` | `/튜토리얼` 메뉴 |
| `showTip(p, id)` / `trigger(p, TipTrigger)` | 도움말 강제 표시 / 처음 한 번만 표시(설정·단계 억제 반영) |
| `plannedSteps()` | 현재 계획의 단계 |
| `addListener` / `removeListener` | `started`, `stepEntered`, `stepCompleted`, `finished(Status)` |

활동 이벤트: 단계 완료마다 `RpgActivityEvent(Activity.TUTORIAL, key = 단계 id, context status = active)`,
끝날 때 key `complete`(status `completed`) 또는 `skip`(status `skipped`). 업적·퀘스트는 이 활동을 조건으로 쓸 수 있다.

## 3. 콘텐츠 형식

### 3.1 `content/tutorial_stops/*.yml`
```yaml
orban:
  order: 3                   # 낮은 순서부터 안내(같으면 id 순)
  type: talk                 # talk(npc) | waystone(waystone)
  npc: orban
  name: 대장장이 오르반         # 단계 안내 창 제목
  objective: 대장간의 오르반과 대화   # HUD 상단·목록 문구
  description: [강화, 재련, 보석 세공, 분해를 맡는다.]  # 단계 안내 창에서 현재 장소 설명
  icon: gui/feature/forge_enhance   # 선택(검사만 함)
```
검사: 없는 NPC·신전은 오류, 같은 NPC·신전을 두 번 쓰면 오류, 팩에 없는 아이콘 모델은 경고.

### 3.2 `content/tutorial_tips/*.yml`
```yaml
loot:
  trigger: loot              # inventory, loot, level_up, death, elite, rare_item, waystone
  order: 2                   # 목록 순서
  title: 전리품
  toast: 쓰러뜨린 몬스터의 전리품은 잠시 내 몫으로 남는다   # HUD 토스트·채팅 한 줄
  lines: [...]               # 도움말 창 본문
  suppress_during: [guide]   # 선택: 이 단계 동안은 띄우지 않는다(같은 내용을 가르치는 중)
  icon: gui/quest/rewards    # 선택
```
트리거: 인벤토리를 처음 만지고 닫을 때, 아이템 첫 줍기, 첫 레벨 업, 첫 부활 3초 뒤, 정예 이상 몬스터와 첫 교전,
희귀 이상 장비 첫 줍기, 신전 첫 사용. 트리거 하나에 도움말이 여럿이면 아직 안 본 것 중 `order` 가 가장 낮은 것 하나가 뜬다.
캐릭터마다 한 번(`TutorialData.tips`), 계정 설정 "상황별 도움말" 끄기, 인트로 중에는 뜨지 않는다.
표시: HUD 토스트(`tutorial:tip`, 6초) + 채팅 한 줄 `[자세히]`(→ `/튜토리얼 도움말 <id>`) + 작은 종소리.
트리거가 빠진 도움말은 경고.

## 4. 설정 `modules/tutorial.yml`

주요 키: `auto-offer`, `max-offers`, `guide-npc`, `start-anchor`, `start-delay-ticks`, `intro.scenes[{id, look, look-height, pan-from, ticks}]`,
`intro.min-ticks-before-skip`, `guide.trail.*`, `training.{zone, anchor, dummy-hits, dummies.*, stance, skills, dodge.*}`,
`growth.{attributes, equip}`, `quest.{main, depart-types, depart-anchor}`, `rewards.*`, `reminders.*`, `tips.*`.
값 0·빈 값은 해당 목표를 계획에서 뺀다. 검사기는 `guide-npc`, `quest.main`, `training.dodge.mob/ability`, 보상 아이템,
인트로 장면 제목 문구를 확인한다(모듈이 없으면 건너뜀). `/rpgadmin reload` 로 설정과 계획을 다시 만든다.

### 4.1 보상

| 보상 | 시점 | 내용(기본) | 건너뛰기 |
|---|---|---|---|
| `starter` | 2단계 도달 | 40 골드 | 지급 |
| `training` | 5단계 도달 | 레벨 2까지 경험치(이미 넘었으면 없음, `Source.EVENT`) | 지급 |
| `equip` | 5단계 도달 | `ring_fields` 고급, 아이템 레벨 1, 계정 귀속 | 지급 |
| `complete` | 완료 | 120 골드 + 들판 회복 물약 5 | 없음 |

**계정 상한** `rewards.account-characters`(기본 8, 0 = 없음): 골드·물품 보상(시작, 반지, 완료)은 계정마다 이 수의 캐릭터까지만
준다(계정 `tutorial.settings.paidCharacters`). 캐릭터를 만들고 건너뛰고 지우기를 되풀이해 시작 골드를 계정 금고로 모으는 길을
막는다. 상한을 넘은 캐릭터는 경험치 보상만 받고 한 번 안내를 본다(보상은 받은 것으로 기록).
보상은 캐릭터 데이터의 장부(`rewards`)에 먼저 기록한 뒤 지급한다. 지급이 실패하면(모듈 없음, 예외) 기록을 되돌려 다음
접속 때 다시 시도한다. 완료 보상은 아이템 정의를 모두 확인한 뒤에 골드와 아이템을 함께 준다. 장부는 관리자 초기화로도
지워지지 않아 건너뛰기·초기화·재시작을 몇 번 반복해도 두 번 받지 않는다. 지급한 반지는 uid 를 `equipUid` 에 남긴다.

## 5. 저장

캐릭터 `tutorial.state`(Gson):
`version, eligible, status, step, progress{목표: 횟수}, done[목표], rewards[보상], tips[도움말], equipUid, offers, startedAt, finishedAt, stepStartedAt`.
- 목표 id: `intro`, `class_welcome`, `stop.<장소 id>`, `dummy_hits`, `stance`, `skill_<n>`, `dodge`, `attributes`, `equip`, `quest_accept`, `depart`.
- 접속 시 `resume`: 계획에 없는 단계는 다음 계획 단계로, 목표가 모두 끝난 단계는 넘기고, 끝까지 아무것도 없으면 완료.
  현재 단계에 없는 목표의 진행 수는 지운다. 알 수 없는 enum 값은 null 로 읽혀 첫 단계부터 다시 시작한다.
- 인트로 단계에서 접속을 끊으면 다음 접속 때 인트로를 다시 튼다.
- 이동 정지는 HUD 대화와 같은 `MovementLock`(docs/modules/hud_dialogue.md §8)을 쓴다: 지금 걸음 속도와 `MOVEMENT_SPEED`
  기본값을 PDC `resona:dialogue_walk_speed`·`resona:dialogue_move_base` 에 먼저 적고 `setWalkSpeed(0)`, 점프는 일시 수정자.
  컷신이 끝나거나 건너뛰면 백업으로 되돌린다. 서버가 멈추거나 접속이 끊겨 못 되돌린 경우는 코어의 접속 정리
  (`MovementLock.joinCleanup`)가 다음 접속 때 되돌린다. 예전 방식(`MOVEMENT_SPEED` 속성 수정자 −100%)은 기본 FOV 효과가 켜진
  클라이언트에서 화면을 크게 확대했다. 정지를 풀 때 예전 수정자(`resona:tutorial_freeze_speed`·`_jump`)가 남아 있으면 함께 지운다.
- 이 모듈이 켜진 뒤 처음 만든 캐릭터만(`eligible`) 자동 제안한다. 기존 캐릭터는 `/튜토리얼` 로 시작할 수 있다.

계정 `tutorial.settings`: `tips`(상황별 도움말), `guidance`(상단 문구·나침반·빛줄기·알림), `veteran`(안내를 한 번 끝낸 계정:
첫 대화창 문구가 짧아짐), `paidCharacters`(골드·물품 보상을 받은 캐릭터 id, 계정 상한).

## 6. 명령

| 명령 | 설명 |
|---|---|
| `/튜토리얼` (`/tutorial`) | 메뉴: 지금 단계, 단계 목록, 도움말, 도움말·길 안내 켜기/끄기, 능력치 배분, 건너뛰기 |
| `/튜토리얼 안내` | 지금 단계 안내 창(할 일 목록, 현재 장소 설명, 바로 가기) |
| `/튜토리얼 단계` | 단계 목록 |
| `/튜토리얼 시작` | 첫 대화창(시작 전) |
| `/튜토리얼 건너뛰기` | 건너뛰기 확인 |
| `/튜토리얼 능력치` | 능력치 배분 화면 |
| `/튜토리얼 장비` | 장비 창(성장 단계의 장신구 목표가 남았을 때만) |
| `/튜토리얼 도움말 [id]` | 도움말 목록 / 본 도움말 다시 보기 |
| `/rpgtutorial` (`/rtut`, `resona.admin`) | `status <p>`, `start <p>`, `offer <p>`, `step <p> <단계>`, `complete <p>`, `skip <p>`, `reset <p>`, `tip <p> <id>`, `validate` |

행동 접두어 `tutorial`(NPC 대화 행동 `{open: tutorial}`): 메뉴 열기.

## 7. 화면 (ui 프레임워크, 인벤토리 프레임)

| 화면 | 종류 |
|---|---|
| 첫 대화창 | `DialogueScreen` 갑판장(초상 `deckhand`), 응답 3개 |
| 건너뛰기 확인 | `ConfirmScreen` 위험 스타일, Esc = 돌아가기 |
| 직업 소개 | `ConfirmScreen` 직업 문장 메달(`Art.crest`, 없으면 `gui/class/<id>`) |
| 단계 안내 / 단계 설명 / 도움말 | `DialogueScreen` |
| 메뉴 / 단계 목록 / 도움말 목록 / 능력치 | `ChoiceScreen` (5개씩 쪽 나눔) |

## 8. Art requirements (아트 요구 사항)

모두 없어도 동작한다(아래 "없을 때" 대체). 아이템 모델은 16×16 평면(ART.md §14.4 GUI 버튼 규격), `resona:` 네임스페이스.

### 8.1 아이템 모델 (신규)
| 모델 | 설명 | 없을 때 |
|---|---|---|
| `gui/tutorial/start` | 펼친 항해 일지 위 작은 닻 | `gui/quest/available` |
| `gui/tutorial/intro` | 등대 실루엣과 불빛 한 줄기 | `gui/quest/progress` |
| `gui/tutorial/class` | 무기 둘을 엇갈린 방패꼴 문장 | `gui/quest/progress` |
| `gui/tutorial/guide` | 나침반 바늘이 등대를 가리킴 | `gui/quest/progress` / 대화 선택지 `gui/quest/tutorial` |
| `gui/tutorial/training` | 허수아비 머리(볏짚, 꿰맨 자국) | `gui/quest/progress` |
| `gui/tutorial/growth` | 위로 향한 화살표 위 반지 | `gui/quest/progress` |
| `gui/tutorial/quest` | 봉랍 찍힌 편지와 갈대 | `gui/quest/progress` |
| `gui/tutorial/done` | 닫힌 항해 일지에 체크 | `gui/quest/completed` |
| `gui/tutorial/steps` | 점선 길과 깃발 셋 | `gui/quest/tutorial` |
| `gui/tutorial/tip` | 물음표 쪽지 | `gui/info` |
| `gui/tutorial/tip_locked` | 접힌 쪽지에 자물쇠 | `gui/slot_locked` |
| `gui/tutorial/attributes` | 다섯 칸 별 모양 능력치 도표 | `gui/feature/character` |
| `gui/tutorial/skip` | 오른쪽으로 꺾인 두 겹 화살표 | `gui/cancel` |
| `gui/stat/strength` | 주먹(붉은 갈색) | `gui/feature/character` |
| `gui/stat/dexterity` | 깃털 달린 화살촉(초록) | `gui/feature/character` |
| `gui/stat/intelligence` | 펼친 책 위 작은 수정(파랑) | `gui/feature/character` |
| `gui/stat/vitality` | 심장 모양 방패(분홍 빨강) | `gui/feature/character` |
| `gui/stat/spirit` | 작은 종에서 퍼지는 울림 호(청록) | `gui/feature/character` |

단계 아이콘은 `gui/tutorial/<단계 id>` 이름 규칙으로 찾는다(intro, class, guide, training, growth, quest).

### 8.2 글리프 (신규)
| 글리프 | 크기(px) | 설명 | 없을 때 |
|---|---|---|---|
| `screen.portrait.deckhand` | 49×48 (다른 `screen.portrait.*` 와 같은 규격, ascent −10) | 연락선 갑판장. 40대, 햇볕에 그을린 얼굴, 짧은 수염, 소금기 밴 남색 털모자, 목에 감은 밧줄. 무뚝뚝한 반쯤 감은 눈 | 실루엣 |

기존 사용: `screen.portrait.mira`(안내 대사), 직업 문장 `Art.crest(<class>, MEDAL)`, `gui/toggle_on`·`gui/toggle_off`,
`gui/feature/{market,forge_enhance,waystones,bank,equipment,character}`, `gui/quest/{daily,main,rewards,tutorial,available,progress,completed}`,
`gui/rarity/rare`, `gui/waystone`, `gui/info`, `gui/cancel`, `gui/slot_locked`.

## 9. 테스트 (`src/test/java/gg/resona/tutorial/`)

- `TutorialMachineTest`: 시작, 단계 전이, 진행 수 누적·상한, 다른 단계 목표 무시, 전체 완주, 건너뛰기 1회, 강제 완료, 점프(뒤 단계 재개방), 초기화(보상·도움말 유지), 빈 계획.
- `ResumeTest`: 단계 중간 재접속, Gson 왕복, 모르는 enum·null 복구, 빠진 단계 → 다음 단계, 끝 너머 → 완료, 다 끝난 단계 넘김, 진행 수 정리.
- `RewardScheduleTest`: 단계별 보상 시점, 건너뛰기 보상 1회, 부분 진행 후 건너뛰기, 초기화·재시작 반복에도 중복 없음, 실패 시 되돌리기,
  계정 상한(만들기·건너뛰기·지우기 반복).
- `PlanTest`: 계획 구성·모듈 누락 필터·스킬 칸 검사·목표 소속 검사, 알림 정책.
- `BundledContentTest`: 장소·도움말 파싱, 참조(NPC·신전·퀘스트·몬스터 능력·아이템·지역 종류), 설정 기본값.
- `LangKeysTest`: 쓰인 모든 키 존재(계산 키 포함), 팔레트 색만, UI 말투(NPC 대사 `tutorial.voice.*` 제외), 금지어.

## 10. 한계

- 회피 판정은 몬스터 모듈의 시전 고정 속성 키(`resona:mob_cast_root`)에 기대고, 허수아비는 combat 의 `TrainingDummies` 를
  표식 마네킹으로 찾는다. 두 모듈이 이 규칙을 바꾸면 이 모듈도 고쳐야 한다.
- 장비 창은 아직 ui 모듈에 플레이어 진입점이 없어 성장 단계에서만 `/튜토리얼 장비`·채팅 버튼으로 연다.
- 완료 업적은 progression 콘텐츠 몫이다. 이 모듈은 `Activity.TUTORIAL`(key `complete`/`skip`)만 쏜다. 아직 이 활동을 쓰는 업적은
  없다(예: `criterion: {type: count, activity: tutorial, key: complete}`).
- GDD §7 의 "들판에서 첫 정예 처치"는 안내 단계에 넣지 않았다. 첫 정예와 싸우면 정예 도움말이 뜬다.
- 인트로 카메라는 플레이어 시선을 돌리는 방식이다(관전자 모드·카메라 엔티티 없음). 클라이언트 지연이 크면 패닝이 끊겨 보일 수 있다.
