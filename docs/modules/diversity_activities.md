# 선택과 전투 밖의 놀이 (`activity` 모듈 + 퀘스트 분기) — 설계

GDD §0.5(선택이 남는 퀘스트), §0.9(놀이 방식의 자유), §0.3(어떤 경로로도 만렙)을 맡는다.
패키지 `gg.resona.activity`, 모듈 id `activity`. 설정 `modules/activity.yml`, 문자열 `lang/ko_kr/activity.yml`.
활성화 순서: `progression`, `adventure`, `cosmetic` 다음(서비스로만 부른다). 퀘스트 분기는 quest 모듈 엔진 확장이다.

```java
ActivityService act = plugin.services().require(ActivityService.class);
```

## 0. 목표

1. **고른 것이 남는다.** 선택은 평판 한 줄로 끝나지 않는다. 받는 보상이 달라지고, 다음 퀘스트의 단계가 갈리고, 두 명 이상의
   NPC가 그 일을 기억해 다른 말을 하고, 도감에 그 선택에서만 읽을 수 있는 기록이 남는다.
2. **칼을 안 들어도 된다.** 낚시 대회, 제작·요리 의뢰판, 탐험 도감 보상, 선택형 투기장, 경주가 각자 목표·기록·보상을 가진다.
3. **어느 길로든 100레벨(§0.3).** 모든 활동이 캐릭터 경험치를 준다. 수치는 `Balance.mobXp`(같은 레벨 일반 몹 1마리) 배수로만 쓴다.
   경로별 만렙 시간은 `PathPacingTest` 가 계산해 검증한다(§7).
4. **5,000시간 게임.** 반복 보상은 하루·주 단위 상한이 있고, 기록(물고기 크기, 경주 시간, 투기장 점수)은 끝이 없다. 능력치는 팔지
   않는다 — 칭호·트로피·꾸밈·재화·경험치. 유일한 계정 보너스는 탐험 도감의 경험치 보너스(최대 +8%)다.

## 1. 퀘스트 분기 (quest·progression 모듈 확장)

| 기능 | 형식 | 동작 |
|---|---|---|
| 선택 보상 | `choices[].rewards: {xp, xp_share, gold, gold_per_level, items, titles}` | 그 선택을 고를 때만 지급. 대화 선택(TALK 장면)은 목표 완료와 함께 1회, 완료 장면 선택은 보고가 성공할 때 1회 |
| 단계 조건 | `stages[].when: {flags: {quest.x: 2}, no_flags: [quest.y]}` | 그 단계에 들어갈 때 조건이 안 맞으면 목표를 채운 채 건너뛴다(알림·아이템 소모 없음). 같은 자리에 조건이 다른 단계 둘을 두면 갈림길이 된다. 첫 단계에는 쓸 수 없다 |
| 도감 기록 | `unlocks: [{flag: quest.ch1.stones, eq: 2}]` | `eq` 가 있으면 값이 정확히 같을 때만 해금. 선택마다 다른 기록 |
| NPC 반응 | 대화 `{if: {flag: {key: quest.ch1.bran, value: 3}}, node: ...}` | 기존 조건. 인사·뒷이야기 노드가 선택에 따라 갈린다 |

검증기: `when` 의 플래그는 `quest.` 접두사, 다른 퀘스트가 실제로 세우는 값이어야 한다(오타 경고). 선택 보상의 `choice`(고르기 보상)는 오류.

### 1.1 분기 콘텐츠 (최소 기준과 실제 범위)

| 퀘스트 | 선택 | 갈리는 것 |
|---|---|---|
| 1장 `ch1_06_stones` → `ch1_07` | 선돌을 지킨다 / 가루 값을 묻는다 | 평판, ch1_07 단계(북풍 매듭 vs 가루 매입 장부), 오나·고드 대사, 도감 2편 |
| 1장 `ch1_09_bran` | 졸개를 마을 일꾼으로 / 기사단에 넘긴다 / 상회 몸값 | 평판 3갈래, 보상 아이템, 브리타·고드·포포 대사, 도감 3편 |
| 2장 `ch2_04_rusted_crew` → `ch2_06` | 이름을 알린다 / 숨긴다 | ch2_06 단계, 도르카·피핀 대사, 보상, 도감 2편 |
| 2장 `ch2_08_clocara` | 심장 태엽을 피핀에게 / 벌목장 유족에게 / 깨뜨린다 | 평판, 보상, 도르카·피핀 대사, 도감 3편 |
| 3장 `ch3_05_wraith_ledger` → `ch3_06` | 장부를 상회에 / 기사단에 | ch3_06 단계, 셀마·탈리·이브라 대사, 보상, 도감 2편 |
| 사이드 `fields_lost_sheep`, `fields_old_ram`, `rust_colossus_core`, `dune_guide_token`, `mire_witch_recipe`, `deep_three_names` | 퀘스트마다 2–3갈래 | 보상, 평판, 의뢰인과 다른 NPC 1명 대사, 도감 기록 |

## 2. 낚시 기록과 낚시 대회

- **크기**: 물고기를 낚을 때마다 활동 모듈이 길이(cm)를 굴린다. 종마다 `content/fish_records/*.yml` 에 `length: [min, max]`.
  `size = min + (max − min) · u^1.6`(작은 쪽이 흔함), 숙련 `RARE_FIND` 와 상관없음(실력·시간만). 길이 등급: 보통 / 큰 놈(상위 20%) /
  대물(상위 5%) / 기록급(상위 1%). 대물 이상은 트로피 아이콘이 기록장에 남는다.
- 기록: 계정 데이터 `activity.account.fish` 에 종별 최대 길이, 잡은 수. 서버 기록은 순위 테이블 `fish:<종>`. 서버 기록을 깨면 전체 알림.
- **대회**(`content/tournaments`): 정해진 시각(서버 시간대)에 지역 하나에서 열린다. 예고 3분 → 본 경기 12분. 참가 신청 없음 —
  대회 지역에서 물고기를 낚으면 자동 참가(자유).
  - 점수 = 낚은 물고기 중 **상위 3마리**의 점수 합. 물고기 점수 = `100 × 길이/종 최대 길이 × 희귀 배율`(테이블 가중치가 낮을수록 높음,
    1.0–1.8). 많이 낚을수록 좋은 물고기를 만날 확률이 오를 뿐, 시간만 채운다고 점수가 쌓이지 않는다.
  - 순위판: 보스 바 + 대회 지역 플레이어에게 30초마다 상위 3명. `/활동` 낚시 탭에서 실시간 순위. 상단 HUD가 보스 바 자리를 다 쓰는 동안(하단 알림 그림이 팩에 없을 때)은 이 보스 바가 흔한 GUI 배율에서 잘리므로, 낚을 때마다 뜨는 알림에 합계와 현재 순위를 함께 넣는다.
  - 보상: 참가(3마리 이상) `xp 10` 마리분, 3위 `+15`, 2위 `+25`, 1위 `+40`, 장인 인장, 골드, 1위 첫 우승 시 **축제 낚싯대**(입질 대기 −25%) +
    칭호 「대회 우승 낚시꾼」, 통산 10회 우승 「물가의 전설」 대신 「항구 대회 단골」 같은 사람 말 칭호.
  - 악용: 물고기는 profession 모듈이 이미 AFK 검사(움직임·클릭 간격)를 통과한 것만 들어온다. 대회는 추가로 6초에 1마리까지만 센다.
  - 재시작: 대회 상태는 메모리. 정지 시 진행률 50% 이상이면 현재 순위로 정산, 아니면 무효(로그). 일정은 시각 기준이라 재시작 후 다음 회차가 열린다.
  - 끝날 때 낚시한 캐릭터로 접속해 있지 않은 참가자(접속 끊김, 다른 캐릭터, 정지 정산)의 결과는 테이블 `activity_pending` 에 남고,
    그 캐릭터가 다음에 접속하면 지급한다(읽는 트랜잭션에서 지우므로 한 번만).

## 3. 제작·요리 의뢰판

- `content/commissions/*.yml`: 종류 `craft`(레시피 또는 전문기술+품질), `gather`(노드 또는 전문기술), `fish`(종·최소 길이), `cook`(요리 레시피).
  필요 숙련 구간, 수량, 최소 품질(`min_quality: 2` = 견고함 이상), 세력, 주기(`daily` | `weekly`), 가중치, 보상(`xp` 마리분, 골드, 장인 인장, 평판).
- 캐릭터마다 하루 3개, 주 1개. 날짜·캐릭터 id 로 시드를 고정해 굴린다(재접속해도 같음). 하루 1번 무료로 하나를 바꿀 수 있다.
  자기 숙련에 맞는 의뢰만 나온다. 전문기술이 하나도 없으면 1단계 의뢰가 나온다(누구나 시작할 수 있게).
- 진행: 수락 후의 `CRAFT`/`GATHER` 활동만 센다(이미 만든 물건 제출 없음 → 시장에서 사 와 넘기는 악용 없음). 걸작(품질 4)이 하나라도 섞이면 보상 +50%.
- 의뢰판: 루멘 항구 의뢰판(3D 표시 모델 + 상호작용, 위치는 설정 — 기본값은 퀘스트 게시판 동쪽 북쪽 길가, 길을 향함), `/활동` 의뢰 탭, NPC 대화 행동 `commission_board`.
- 재화 **장인 인장**(`Currency.ARTISAN_SEAL`): 의뢰·대회·경주 메달로만 얻는다. 장인 상점(`content/shops/artisan_seals.yml`, 탭 3개 한도)에서
  낚싯대(연장), 보호·축복 주문서, 원석과 귀한 재료(네잎클로버·호박·송진)로 바꾼다. 주간 한도가 있다. 축제 낚싯대는 대회 첫 우승으로만 얻는다.

## 4. 탐험 도감 보상

- `content/explore_milestones/*.yml`: 지역별 `pois`(명소 발견 수, 숨은 명소 포함), 전역 `zones`(지역 발견 수), `lore`(전승 수).
  보상: 경험치(지역 최소 레벨 기준 마리분), 골드, 장인 인장, 칭호, 계정 경험치 보너스(지역 완주마다 +1%, 최대 +8%).
- 조건을 채우면 자동 지급(토스트). 도감 메뉴 대신 `/활동` 탐험 탭에서 지역별 진행 막대와 다음 보상을 보여 준다.
  캐릭터마다 경험치·골드를 받고(새 캐릭터도 탐험 보상을 받는다), 칭호·보너스는 계정 기준.

## 5. 선택형 투기장

- 완전 선택: 큐에 들어간 사람끼리만 싸운다. 들판·마을 PvP 없음(지역 규칙 그대로).
- 큐: 1:1, 2:2(파티 둘이 함께 신청 가능). 방식은 설정 `arena.mode`:
  - `normalized`(기본, 정규전): 장비·레벨 무관. 플레이어 사이 피해 = `원래 피해 ÷ 공격자 공격력 × 0.07 × 대상 최대 생명력`
    (공격 계수 100% 한 방 = 대상 체력 7%). 스킬 계수·치명·제어·연계가 실력을 가른다.
  - `bracketed`(동급전): 레벨 구간 1–29 / 30–59 / 60–89 / 90–100 끼리만 매칭, 피해 × 0.4.
- 경기장: 버려도 되는 빈 월드 `resona_instance_arena`(인스턴스 접두사라 영속 월드가 아님, 부팅마다 새로 생성, 저장 안 함)에 코드로 짓는 경기장 4면. 지역 `arena`(종류 pvp)가 그 월드 전체.
- 흐름: 매칭 → 경기장 이동(돌아올 자리 저장) → 10초 준비(가운데 장벽) → 180초 경기 → 결과 5초 → 원래 자리.
  치명타를 맞으면 죽지 않고 **쓰러짐**(관전 모드, 사망 패널티·장비 손실 없음). 한쪽이 모두 쓰러지면 끝. 시간이 다 되면 남은 체력 비율 합.
  나가기 `/활동 투기장 포기` = 패배. 접속 끊김 = 패배, 다시 들어오면 저장된 자리로.
- 점수: Elo(K 32, 시작 1200), 시즌 = 달. **반복 상대 감쇠**: 같은 조합 24시간 안 n번째 경기는 점수 변화와 보상 × 1/(1+n), 6번째부터 0.
  가한 피해가 상대 전체 체력의 5% 미만이면 보상 없음(져 주기·AFK).
- 보상: 경험치 승 `30` / 패 `12` 마리분(자기 레벨, 하루 20판까지 전액, 그 뒤 25%), 시즌 점수 1400/1600/1800 도달 시 칭호
  「투기장 동패/은패/금패」와 계급 휘장. 순위 테이블 `arena:<시즌>:<1v1|2v2>`.

## 6. 경주

- `content/races/*.yml`: 지역, 방식(`foot` 맨발 | `mount` 탈것 | `any`), 출발점, 체크포인트(`{at: [x, z]}` 또는 `{poi: id, offset: [dx, dz]}`,
  높이는 땅에 붙임), 바퀴 수, 메달 시간(금·은·동), 레벨.
- 출발 아치(3D 모델)를 오른쪽 클릭 → 3초 카운트다운 → 시작. 링(3D 모델)은 그 주자에게만 다음 것과 그다음 것이 보인다. 기록과 관문 수는 HUD 알림 한 줄에 뜨고 같은 키로 0.5초마다 바뀐다. 상단 HUD가 보스 바 자리를 다 써서 보스 바를 하나 더 띄우면 흔한 GUI 배율에서 잘린다.
- 출발 자리가 벽 속이거나 공중이면(허브가 다시 지어져 자리가 바뀐 경우) 4칸 안의 가장 가까운 설 자리로 옮긴다.
- 판정: 링 반경 안을 순서대로 지나야 한다. 매 초 수평 속도 상한(맨발 9.5칸/초, 탈것 18칸/초), 텔레포트·비행·겉날개 = 실격.
  스킬을 쓴 주행은 **자유 기록**으로 따로 센다(정석 기록 순위와 분리) — 막지 않고 나눈다.
- 보상: 완주 경험치 `xp` 마리분(코스 레벨). 코스마다 하루 첫 완주 100%, 그 뒤 20%, 하루 10회까지. 메달 첫 달성 시 장인 인장, 모든 코스 금메달 칭호.
- 기록: 캐릭터 최고 기록(정석·자유), 순위 테이블 `race:<id>`·`race:<id>:open`.

## 7. 성장 속도 (§0.3)

`gg.resona.activity.logic.PathPacing` — 레벨 1→100 필요 경험치(`Balance.xpToNext`)를 경로별 분당 경험치로 나눈다.
가정: 사냥 분당 일반 몹 7.5마리, 퀘스트·의뢰 없음(기준 ≈ 111시간 — 2026-12-20 요구량 곡선 `50·L^2.3 + 225·L`, 이전 곡선은 ≈ 36시간). 낚시 분당 2.6마리 × 1.6, 채집 분당 4노드 × 1.0, 제작 분당 4개 × 0.5 + 채집,
투기장 4분 1판 승률 50%, 의뢰·대회·경주·탐험은 하루 상한까지 더한다.
목표: **모든 경로가 사냥의 0.8–2.0배 시간 안에 만렙**, 어떤 경로도 사냥보다 빠르지 않다. 테스트가 이를 검사한다.
이를 위해 profession 모듈 캐릭터 경험치 비율을 채집 0.35→1.0, 낚시 0.35→1.6, 제작 0.2→0.5 로 올렸다(`modules/profession.yml`, BALANCE.md).
모든 보상이 몹 환산이라 곡선을 바꿔도 경로 사이 비율은 그대로다. 현재 값: 사냥 182 h, 낚시 308 h, 투기장 317 h(나머지는 테스트 출력).
보통 플레이어(이야기를 따라가며 퀘스트 + 분당 4.5마리분 + 의뢰)는 1→100 ≈ 57.5 h(지역마다 앞 지역보다 길게, 종탑 ≈ 15 h), 1→10 ≈ 3 h 다. 퀘스트가 레벨 제한 거의 앞까지 데려다주고(제한당 짧은 사냥 구간만 남는다) 이야기를 따라가는 길이 가장 빠르고, 사냥만 하는 길(≈ 111 h)은 퀘스트를 건너뛴 값이다. 지역별 표와 공명 레벨 시간표는 `docs/BALANCE.md` 성장 속도(`PacingTest`).

## 8. 밸런스 한도·악용 방지

| 항목 | 한도 |
|---|---|
| 대회 | 6초에 1마리, 상위 3마리만 점수, 자동 참가는 대회 지역 안에서 낚은 것만 |
| 의뢰 | 수락 뒤 행동만, 일 3·주 1, 교체 하루 1, 시드 고정 |
| 경주 | 속도·텔레포트·비행 검사, 링 순서, 구간 최소 시간, 하루 10회 보상 |
| 투기장 | 반복 상대 감쇠, 5% 피해 기준, 사망·장비 손실 없음, 경기장 밖 PvP 없음, 하루 20판 전액 |
| 탐험 | 지급 1회(캐릭터·계정 기록) |

## 9. 성능

- 1초 틱: 진행 중인 경주 주자(O(주자)), 경기(O(경기 인원)), 대회(O(1)). 엔티티 스캔 없음 — 모든 표시 엔티티는 UUID로 들고 있다.
- 링·아치는 비영속 + 태그 `resona:act_entity`, 시작·청크 로드 때 정리. 링은 주자별(`setVisibleByDefault(false)`), 주자당 최대 2개.
- DB 쓰기는 기록 갱신 때만(비동기). 순위판은 60초 캐시.

## 10. 영속성

- 캐릭터 `activity.progress`: 의뢰(날짜·주 키, 굴린 id, 진행, 지급, 교체), 경주 최고 기록·메달·오늘 보상 횟수, 투기장 오늘 판수·반복 상대 기록·
  돌아올 자리, 대회 통산(참가·입상·우승), 탐험 지급 기록.
- 계정 `activity.account`: 물고기 기록, 탐험 칭호·보너스 단계.
- 서버: 테이블 `activity_leaderboard(board, holder, name, score, at)`, 미지급 대회 결과 `activity_pending(holder, character_id, tournament, place, score, catches, at)`. 투기장 평점·전적은 캐릭터 `activity.progress` 에 시즌별로 두고, 순위판에는 시즌 평점을 `arena:<시즌>:<1v1|2v2>` 로 덮어 쓴다.
- 재시작: 경주·경기·대회는 넘기지 않는다. 경기 중 정지 → 무승부 처리, 모두 원래 자리로. 경기장에 남은 채 접속한 사람은 저장된 자리로.

## 11. 명령

| 명령 | 권한 | 설명 |
|---|---|---|
| `/활동` (`/activities`) [의뢰\|낚시\|경주\|투기장\|탐험] | 모두 | 활동 수첩 |
| `/활동 투기장 [1대1\|2대2\|취소\|포기]` · `/활동 경주 [그만]` | 모두 | 큐 · 경주 그만두기 |
| `/rpgact status` · `/rpgact pacing` | `resona.admin` | 콘텐츠 수·진행 상태 · 경로별 만렙 시간(실제 설정으로 계산) |
| `/rpgact tournament start <id> [분]\|stop <id> [void\|later]\|claim` | 〃 | 대회(later = 모두 접속 안 한 것처럼 결과를 맡겨 두기, claim = 내 맡긴 결과 받기) |
| `/rpgact commission complete <slot>\|reroll <slot>\|reset\|board` | 〃 | 의뢰(board = 게시판 모델 다시 세우기) |
| `/rpgact race start <id>\|tp <id>\|reset` | 〃 | 경주 |
| `/rpgact arena duel <player>\|end\|tp` | 〃 | 투기장 |
| `/rpgact fish <item> [roll]` · `/rpgact explore check\|reset` | 〃 | 크기 굴림 시험(roll 0–0.999 고정, 0.99 = 보기 드문 크기) · 탐험 재검사 |

## 12. 아트

| 이름 | 종류 |
|---|---|
| `menu.bg.activity` (글꼴 `menu_activity`) | 활동 수첩 배경: 0열 탭 자리 5개, 1열 구분선의 깃발 메달, 2–8열 금테 7×5 칸, 아래 줄 45·48·49·50·53 |
| `gui/activity/tab_*`(+`_on`) | 탭 5종: 코르크 게시판, 낚싯대, 체크 깃발, 방패와 교차한 칼, 나침반. `_on` = 한 톤 밝게 + 빈 모서리 금빛 반짝임 |
| `gui/activity/commission_{craft,gather,fish}`(+`_weekly`), `commission_done` | 핀 꽂힌 공고문에 도장(망치와 모루·새싹·물고기). 주간 = 금띠 + 보라 밀랍 봉인, 끝 = 초록 체크 |
| `gui/activity/commission_header`(+`_weekly`), `commission_clock`, `ledger` | 펼친 두루마리(해 도장 / 봉인 리본), 모래시계, 활동 장부 |
| `gui/activity/tournament`(+`_live`), `fish_unknown` | 물고기 상장 장미 리본(진행 중 = 붉은 금 + 찌 물보라), 못 낚은 물고기 돌 실루엣 + 물음표 |
| `gui/activity/fish_plaque_{big,trophy,record}` | 물고기 박제 명판: 둥근 나무판에 청록 물고기, 테두리·이름판이 크기 등급(큰 놈 청동 / 월척 은 / 보기 드문 크기 금 + 반짝임). 낚시 탭에서 그 종의 최고 기록 등급으로 물고기 대신 보인다 |
| `gui/codex/lore_choice` | 도감: 갈림길이 그려진 종이(고른 길 금색, 안 고른 길 흐린 연필)와 붉은 밀랍. 선택값마다 열리는 기록(`unlocks` 의 `eq`)에 쓰고, 잠긴 칸은 "무엇을 골랐느냐에 따라 남는 이야기"로 알린다 |
| `gui/activity/medal_{gold,silver,bronze}`, `race_{foot,mount,any}` | 별 메달 3종, 날개 장화·말 머리·초시계 |
| `gui/activity/arena_{1v1,2v2}`(+`_on`), `arena_rules`, `arena_board`, `arena_forfeit`, `rank_0..3` | 교차한 칼·두 방패, 규칙서, 순위 명판, 흰 깃발, 방패 휘장(갈매기표 1–3개, 4단계 왕관) |
| `gui/activity/explore_{pois,zones,lore}`, `explore_done`, `explore_bonus` | 지도 핀, 접은 지도 경로, 깃펜 원고, 체크 지도, 금빛 나침반 별 |
| `currency/artisan_seal_{small,medium,large}`, `icon.currency.artisan_seal` | 장인 인장: 보라 밀랍에 금 모루 자국(1·2·3개), 8×8 글자 아이콘(`glyphs/icons_activity.yml`) |
| `activity/festival_fishing_rod` | 대회 우승 낚싯대(금 낚싯대, 파란 천 손잡이, 붉은 상 리본, `handheld_rod`) |
| `gui/feature/activities` | 메인 메뉴 타일: 초록 법랑 배지에 금 깃발(붉은 줄), `gen/gui_icons.py` |
| `activity/commission_board` | 3D: 이끼 낀 돌 위 기둥 두 개, 너와 지붕, 앞뒤 모두 공고문이 붙은 코르크 판(주간 공고 봉인), 왼쪽 기둥 등불 |
| `activity/race_arch` | 3D: 청동 띠 기둥과 하늘색 수정 꼭지, 체크 현판, 매단 체크 깃발, 빨강·파랑·금 삼각기. 앞뒤 같음 |
| `activity/race_ring`, `activity/race_ring_final` | 3D: 금 팔각 고리 + 빛나는 하늘색 안쪽 띠 / 체크 팔각 고리 + 금테 + 붉은 빛 띠 + 체크 깃발 두 개 |

생성기: `tools/pack/art/activity_icons.py`(아이콘·인장·낚싯대), `tools/pack/art/activity_models.py`(3D 4종, `--sheet` 로 미리보기),
`tools/pack/gen/activity.py`(메뉴 배경). 미리보기: `resourcepack/build/previews/diversity_activities.png`(모델·아이콘·메뉴·타일 한 장),
`resourcepack/build/previews/activity/`(아이콘 시트, 모델 4방향). 실제 클라이언트 검수: `tools/client/scripts/gen_activity_impl.py`.

## 13. 구현 현황 (코드 지도)

| 부분 | 위치 |
|---|---|
| 모듈·서비스 | `gg.resona.activity.ActivityModule`, `ActivityService`, `Act`(공용 지급 경로·데이터 키), `ActivityConfig` |
| 순수 규칙 | `activity.logic.*` — `FishSize`, `TournamentScore`, `CommissionRoller`, `ArenaMath`, `RaceCheck`, `Days`, `PathPacing` |
| 낚시 | `fishing.FishingRecords`(크기·기록), `fishing.TournamentDirector`(일정·점수·정산), `fishing.PendingResults`(접속 안 한 참가자 결과) |
| 의뢰 | `commission.Commissions`(굴림·진행·지급), `commission.CommissionBoard`(항구 게시판 표시 모델) |
| 탐험 | `explore.ExploreService`(마일스톤 검사·계정 경험치 보너스 `Stat.XP_BONUS`) |
| 경주 | `race.RaceService`(아치·링·검사·기록) |
| 투기장 | `arena.ArenaWorld`(빈 월드와 경기장 4면), `arena.ArenaService`(큐·경기·평점·PvP 규칙) |
| 메뉴·명령 | `menu.ActivityMenu`(탭 5개), `command.ActivityCommands` |
| 콘텐츠 | `content/fish_records`(17), `tournaments`(8), `commissions`(일일 53·주간 10), `explore_milestones`(15), `races`(7), `titles/activities.yml`(22), `shops/artisan_seals.yml`, `zones/arena.yml` |
| 퀘스트 분기 | 메인 4개 장(1장 선돌·브란, 2장 명찰·심장 태엽, 3장 길잡이·장부)과 사이드 12개(`fields_lost_sheep`, `fields_old_ram`, `rust_colossus_core`, `dune_guide_token`, `tundra_same_crest`, `tundra_dan_whistle`, `mire_witch_recipe`, `mire_hessa_knife`, `deep_three_names`, `deep_spoken_name`, `belfry_crown_shard`, `belfry_blindfolds`). 갈림 단계 7개(`ch1_07`, `ch2_06`, `ch3_06`). 선택값마다 도감 한 편(`codex/lore_choices.yml`, 45편). 뒷대사 NPC 16명(브리타·고드·오나·포포·도르카·피핀·셀마·보리·그렌·세엘·탈리·이브라·이수·툰·에델·카야) |
| 대화 연결 | 누리(`의뢰 게시판 관리인`): 장인 의뢰 → `commission_board`, 장인 인장 상점 `shop:artisan_seals`, 투기장 신청 → `arena_desk`. 메인 메뉴 아래 줄 50번 칸 `활동` |
| 시험 | `ActivityLogicTest`, `CommissionMatchTest`, `BundledActivityContentTest`(검증기 0건·분량·만렙 시간), `ActivityLangTest`, `QuestBranchingTest`, `LumenActivitySitesTest`(허브 경주 코스·의뢰 게시판이 `HubPlanner` 의 빈 바닥 위인지) |

성장 속도 시뮬레이션(`BundledActivityContentTest`, 기본 설정): 사냥 36.2시간, 낚시 61.2, 채집 63.2, 제작 60.3, 투기장 63.0. 모든 경로가
사냥의 1.0–2.0배 안에 든다. 이를 맞추려고 `modules/profession.yml` 의 캐릭터 경험치 비율을 채집 1.0, 낚시 1.6, 제작 0.5 로 올렸다.

퀘스트 일지의 단계 수와 진행률은 고르지 않은 갈림 단계를 빼고 센다(`Progression.visibleStep`).
탐험 `zones` 마일스톤은 투기장 같은 PvP 지역을 세지 않는다(`ExploreService.countZones`).
