# 열린 세계의 놀라움 (`adventure` 모듈) — 설계

GDD §0.4(열린 세계: 무작위 월드 이벤트, 숨겨진 장소, 보물 지도, 환경 퍼즐, 비밀 업적)와 §0.6(몬스터 변종)을 맡는다.
패키지 `gg.resona.adventure`, 모듈 id `adventure`. 설정 `modules/adventure.yml`, 문자열 `lang/ko_kr/adventure.yml`.
의존(활성화 순서상 앞): `hud`, `item`, `combat`, `mob`, `zone`, `economy`, `progression`. 모두 서비스로만 부른다.

```java
AdventureService adv = plugin.services().require(AdventureService.class);
```

## 0. 목표

1. **들판을 걷는 일 자체가 보상이다.** 같은 길을 백 번 지나도 가끔은 하늘에서 공명편이 떨어지고, 낯선 상인이 짐을 풀고,
   빛깔이 다른 들쥐가 지나간다. 놀라움은 드물어야 놀랍다 — 빈도는 낮게, 대신 보상과 연출은 확실하게.
2. **모든 길이 성장으로 이어진다(§0.3).** 이벤트·보물·퍼즐만 해도 레벨과 장비가 오른다. 단, 사냥보다 효율이 높아져
   "이벤트만 기다리는" 정답이 생기지 않게 시간당 기대값을 사냥의 0.8–1.1배로 맞춘다(§5).
3. **같은 것을 두 번 보지 않게.** 이벤트 5종 × 지역 7곳 × 내용 변주, 보물 지도는 지역마다 여러 발굴지, 퍼즐은 지역마다
   다른 장치, 변종은 지역마다 3종(희귀 색 2 + 강화형 1)과 지역 희귀 몬스터 1종.
4. **5,000시간 게임.** 수집 목표(변종 도감, 숨은 장소, 퍼즐 전부, 희귀 몬스터 전부)는 수백 시간에 걸쳐 자연스럽게 채워지고,
   반복 보상은 하루 단위로 상한이 있다. 능력치는 팔지 않는다 — 외형·칭호·도감·재료 중심.

## 1. 구성 요소

| 요소 | 콘텐츠 | 런타임 |
|---|---|---|
| 월드 이벤트 | `content/world_events` | `EventDirector` (1초 틱) + 이벤트 5종 |
| 보물 지도 | `content/treasure_maps` + 아이템 `content/items/adventure.yml` | `TreasureService` |
| 환경 퍼즐 | `content/puzzles` (+ 관리자 배치 `plugins/Resona/adventure/puzzle_sites.yml`) | `PuzzleService` |
| 몬스터 변종 | `content/mob_variants` + 몹 정의 `content/mobs/09_variants.yml`, 희귀 몬스터 `10_rares.yml` | `VariantService` (mob 모듈 `VariantHook`) |
| 숨겨진 장소 | `content/points_of_interest/hidden_places.yml` (`hidden: true`) + 전승 `content/codex/lore_adventure.yml` | zone·progression 모듈이 처리 |
| 비밀 업적 | `content/achievements/10_adventure_secret.yml` | progression 모듈 (활동 `INTERACT` 키) |
| 모험 수첩 | — | `/모험`(`/adventure`) 메뉴: 이벤트·보물·퍼즐·변종 4탭 |

## 2. 월드 이벤트

### 2.1 종류

| type | 흐름 | 성공 | 실패 |
|---|---|---|---|
| `shard_fall` 공명편 낙하 | 60초 예고(하늘에 빛줄기, 떨어질 자리 표시) → 낙하·충격(반경 안 피해, 예고 원) → 파편 N개 흩어짐 + 불협체 웨이브. 파편 앞에서 웅크려 오른쪽 클릭 = 3초 채집(피격 시 끊김) | 제한 시간 안에 파편 전부 채집 | 시간 초과 |
| `discord_invasion` 불협 침공 | 보랏빛 균열이 열리고 그 지역 스폰 그룹의 몹이 웨이브로 나온다. 마지막 웨이브에 이벤트 부관(이름 있는 정예) | 부관 포함 전 웨이브 처치 | 시간 초과 |
| `caravan_escort` 상단 호위 | 수레(3D 모델)와 상단주(마네킹)가 땅을 따라 정해진 길을 간다. 길목마다 매복. 적이 수레 6칸 안에 있으면 멈추고 수레 내구도가 깎인다 | 도착 | 수레 파손 / 시간 초과 |
| `rare_monster` 희귀 몬스터 출현 | 지역 희귀 몬스터 1마리(이름·전용 드롭·도감 메모). 조용히 나타나 근처에만 알린다 | 처치 | 수명 만료(사라짐) |
| `wandering_merchant` 떠돌이 상인 | 상인 4명 중 1명이 짐을 풀고 머문다. 클릭하면 그 상인의 상점(`content/shops/wandering_merchants.yml`) | — (보상 없음, 상점이 보상) | — |

### 2.2 데이터 형식 (`content/world_events/*.yml`)

```yaml
fields_shard_fall:
  type: shard_fall            # shard_fall | discord_invasion | caravan_escort | rare_monster | wandering_merchant
  zones: [whispering_fields]  # zone 모듈 id
  weight: 10                  # 같은 지역 후보끼리 가중치
  duration: 300               # 초 (예고 포함)
  cooldown: 1800              # 같은 이벤트가 같은 지역에 다시 열리기까지 초
  min_players: 1              # 지역 안 플레이어 수 하한
  rewards:
    xp: 22                    # "그 레벨 일반 몹 몇 마리 분량"의 경험치 (Balance.mobXp × 이 값)
    gold: [40, 70]
    loot: adv_event_fields    # 참가자별 개인 굴림
    map_chance: 0.25          # 보물 지도 확률 (기여도 배율 적용)
  shard_fall: {shards: 6, harvest: 3, waves: 3, wave_size: 3, mobs: [echo_rat, song_boar]}
  # discord_invasion: {waves: 4, wave_size: 5, mobs: [...], lieutenant: fields_invasion_lieutenant}
  # caravan_escort:   {length: 120, speed: 1.6, cart_hp: 100, ambushes: 3, ambush_size: 3, mobs: [...]}
  # rare_monster:     {mob: rare_fields_bellwether}
  # wandering_merchant: {merchant: wren}
```

`mobs` 를 생략하면 그 지역 스폰 그룹의 일반 몹을 쓴다. 이벤트 몹은 태그 `adv:<인스턴스>` 를 달고 스폰되어 mob 모듈의
자연 소멸에서 빠지며(`SpawnOptions.tag`), 경험치·전리품은 몹 자체 규칙을 따른다(이벤트 보상은 따로).

### 2.3 스케줄러 (`EventDirector`)

- 1초마다 진행 중인 이벤트를 틱. `check-seconds`(기본 75초)마다 **플레이어가 있는 지역**만 검사한다.
- 시작 조건: 전역 동시 수 < `global-cap`(4), 지역 동시 수 < `zone-cap`(1), 지역의 마지막 이벤트 후 `zone-gap`(300초) 경과,
  지역 안 플레이어 ≥ `min_players`, 이벤트별 지역 쿨다운 경과. 조건을 통과한 지역마다 `start-chance`(0.3)로 굴린다.
  기대 간격: 지역에 사람이 있으면 대략 6–10분에 한 번.
- 위치: 지역 안 무작위 플레이어 기준 `place-min`–`place-max`(28–80칸) 고리에서 최대 12번 표본 → 지역 모양 안, 마른 땅, 안전 지역 아님,
  경사 2칸 이하, 다른 이벤트와 64칸 이상. 실패하면 이번 검사는 넘긴다.
- 알림: 반경 `announce-radius`(240칸) 안 플레이어에게 HUD 알림(QUEST 띠) + 나침반 표식 `EVENT`(금빛 종 모양 마름모),
  상단주 수레·희귀 몬스터는 `trackEntity` 로 따라간다. 반경에 새로 들어온 사람도 표식을 받는다. 끝나면 표식 제거.
- 성능: 이벤트 하나의 틱은 O(근처 플레이어 + 이벤트 엔티티). 엔티티 스캔 없음(이벤트가 자기 엔티티 UUID 목록을 가진다).
  이벤트당 몹 상한 `max-mobs`(14), 표시 엔티티 상한 30. 사람이 다 떠난 이벤트는 `abandon-seconds`(90) 뒤 조용히 정리.

### 2.4 참가와 보상

- **기여 점수**: 이벤트 몹에 준 피해(RpgPostDamageEvent, 적용된 양), 파편 채집(1회 = 이벤트 몹 평균 체력의 60%),
  호위 중 수레 24칸 안에 머문 초(초당 = 평균 체력의 2%). 희귀 몬스터는 피해만.
- **자격**: 이벤트가 끝날 때 접속 중 + 점수가 최고 점수의 10% 이상(`min-share`) + 마지막 120초 안에 기여.
  10% 규칙으로 "옆에 서 있기"와 막타 도둑을 막는다.
- **배율** `f = 0.5 + 0.5 × min(1, share / 0.5)` — 최고 점수의 절반 이상이면 전액.
- **경험치** = `Balance.mobXp(이벤트 레벨, NORMAL) × rewards.xp × f × Balance.levelDiffXpFactor(이벤트 레벨, 플레이어 레벨)`.
  이벤트 레벨 = 위치의 지역 레벨(`ZoneService.levelAt`). 레벨이 한참 높은 사람은 사냥처럼 줄어든다.
- **골드** = `rewards.gold` 굴림 × f. **전리품** = `rewards.loot` 를 참가자마다 개인 굴림(아이템 레벨 = 이벤트 레벨).
- **오늘의 첫 이벤트**: 이벤트 종류별로 하루 첫 성공은 경험치 ×2, 전리품 1회 추가(캐릭터 데이터, 서버 시간대 자정 초기화).
- **실패해도** 참가자는 경험치의 25%를 받는다(헛걸음 방지). 전리품·지도는 없다.
- 활동: 성공·실패 모두 `RpgActivityEvent(INTERACT, "event:<type>", 1, {event, zone, result, share})`.

## 3. 보물 지도

- 지역마다 지도 하나(`treasure_map_<지역>`, 7종). 얻는 곳: 몹 처치(일반 0.12%, 정예 1.2%, 챔피언 3%, 보스 10%),
  낚시(0.6%), 이벤트 보상, 떠돌이 상인(하루 1장), 일부 퍼즐 보상. 확률은 설정값.
- **펼치기**(오른쪽 클릭): 처음 펼칠 때 발굴지 하나를 정해 아이템에 새긴다(`resona:adv_map` = uid·발굴지·좌표). 같은 지도를
  다시 펼치면 같은 곳. 화면(확인 창 틀)에 **손글씨 단서**("노래하는 선돌에서 남동쪽으로 백 걸음쯤. 순례길이 꺾이는 곳")와
  기준 명소에서의 대략 방위·거리 띠가 나온다.
- **발굴지 목록**(`sites`): 명소 기준 `poi + offset`, 사이트 앵커 기준 `anchor + offset`, 고정 좌표 `at`, 무작위 `random: N`
  (펼칠 때 지역 안에서 표본 → 마른 땅·안전 지역 아님 확인, 가장 가까운 명소를 기준으로 단서를 만든다).
- **찾기**: 발굴지 48칸 안에 들어오면 "지도가 떨린다" 알림 + 나침반 `TREASURE` 표식. 12칸 안에서는 그 플레이어에게만
  흙먼지 입자가 보인다.
- **파기**: 지도를 들고 발굴지 2.5칸 안에서 웅크려 오른쪽 클릭 → 2.5초 파기(움직이거나 맞으면 끊김) → DB 테이블
  `adventure_map_claims(uid PK)` 에 INSERT. 성공해야만 상자(3D 모델)가 솟아오르고 전리품이 개인 드롭된다. 이미 있는 uid
  (복사된 지도)는 거절하고 그 지도를 없앤다. 지도는 성공 시 소모.
- **변수**: `guardians`(확률로 수호 몹 웨이브, 처치 후 상자), `chain`(확률로 다음 지도 대신 **숨은 장소** 단서 — 그 장소 명소를
  발견하면 전승과 업적).
- 활동: `INTERACT "treasure:<map id>"` {zone, chain}.
- 지도를 손에 든 채 종·파편·상인 같은 엔티티를 오른쪽 클릭하면 클라이언트가 뒤이어 아이템 사용도 보낸다. 엔티티 클릭 뒤 250ms 안의
  공중 클릭은 지도를 펼치거나 읽지 않는다(`AdventureListener`).

## 4. 환경 퍼즐

### 4.1 종류

| type | 장치 | 푸는 법 |
|---|---|---|
| `bell_sequence` | 종(3D 모델) N개. 기준 장치(제단·돌)를 누르면 정답 가락이 한 번 울린다 | 같은 순서로 종을 친다. 틀리면 불협음과 함께 처음부터 |
| `light_beam` | 광원 1, 거울(3D 모델, 클릭마다 45° 회전) N개, 수정 받침 1. 빛줄기는 표시 엔티티 막대 | 빛이 거울을 거쳐 수정에 닿게 한다(격자 위 반사 추적) |
| `pressure_plates` | 발판 N개(바닐라 발판 블록 디스플레이) + 순서 단서(돌판 그림) | 정해진 순서로 밟는다. 순서가 틀리면 모두 꺼진다 |

### 4.2 자리 잡기

- 퍼즐마다 `site`: `anchor: <site>.<anchor>` + `offset`(월드 빌드 앵커가 있으면 그 기준), 없으면 `poi` + `offset`,
  그것도 없으면 **관리자 배치**(`/rpgadv puzzle place <id>` — 지금 서 있는 자리를 원점으로 `puzzle_sites.yml` 에 저장).
  원점이 정해지지 않은 퍼즐은 비활성(관리자 목록에 "배치 필요" 표시). 월드 빌더는 나중에 앵커만 추가하면 된다.
- 장치 위치는 원점 기준 상대 좌표(x, z, 높이는 지면에 붙임; `y` 를 주면 고정 높이).
- 장치는 플레이어가 반경 48칸 안에 있을 때만 생성(청크 로드 + 근처 플레이어), 아무도 없으면 60초 뒤 걷는다. 비영속 엔티티 +
  태그 `resona:adv_entity` → 재시작·청크 로드 시 남은 것은 정리.

### 4.3 상태와 보상

- 상태는 **장치 공유**(같은 자리에 있는 사람이 함께 푼다)이며 60초 동안 손대지 않으면 초기화. 풀리면 반경 16칸 안에서
  손을 댄 사람 + 그 파티원이 함께 인정된다.
- 첫 해결(캐릭터): 전승 해금(계정), 보상 상자(`rewards.first`), 업적용 활동 `INTERACT "puzzle:<id>"` {type, first: true, clean}.
  `clean` = 한 번도 틀리지 않음(숨은 업적 "단번에").
- 반복 해결: 캐릭터당 하루 1회 작은 보상(`rewards.daily`). 그 이상은 연출만(무한 농사 방지).
- 퍼즐은 해결 뒤 30초 동안 정답 상태를 보여 주고 초기화된다.

## 5. 몬스터 변종

- `content/mob_variants/*.yml`:
  ```yaml
  echo_rat_pale:          # 변종 몹 id (content/mobs/09_variants.yml 에 완전한 몹 정의)
    base: echo_rat        # 이 몹이 자연 스폰될 때 대신 나올 수 있다
    kind: colour          # colour(희귀 색) | empowered(강화형)
    chance: 0.006         # 기본 몹 스폰 1회당
    glow: white           # 발광 테두리 색(팀 색) 또는 none
    entity_variant: none  # 바닐라 변형(wolf: black/ashen/..., frog: cold/warm, parrot: gray/..., fox: snow, goat: screaming)
    announce: local       # none | local(64칸) | server
  ```
- 변종 몹은 이름·외형(장비 염색·모델·크기·오라·발광)·드롭 테이블·도감(별도 몹 id → 별도 도감 항목, 사냥 메모)이 따로다.
  등급은 `elite`(도감 단계 1/10/100/1000)로 두고 접두 수는 0(희귀 색) 또는 고정 1(강화형). 경험치·골드는 정예 규칙.
- 드롭: 지역 재료 + **변종 증표**(트로피, 판매·제작 재료, 수집 목표) + 희귀 색은 염료 재료 → 외형 시스템으로. 능력치 장비 없음.
- 상한: 변종은 스폰 그룹당 동시에 1마리, 같은 그룹은 변종이 나온 뒤 `variant-group-cooldown`(600초) 동안 굴리지 않는다.
  `announce: server` 변종은 서버 전체 알림 쿨다운 15분.
- 지역 희귀 몬스터(7종, `10_rares.yml`)는 자연 스폰되지 않고 `rare_monster` 이벤트로만 나온다. 등급 `champion`, 전용 드롭.

## 6. 숨겨진 장소와 비밀 업적

- 숨은 명소 지역당 2곳(14곳, `hidden: true` — 발견 전 나침반·지도에 없음). 각자 전승 1편. 보물 지도 `chain` 과 퍼즐 보상
  단서가 이곳을 가리킨다. 발견 활동은 zone 모듈의 `REACH "poi:<id>"`.
- 비밀 업적(??? 표시, 칭호 일부): 첫 이벤트, 파편 채집 100회, 상단 무사 도착 10회, 침공 막기 25회, 희귀 몬스터 7종 전부,
  변종 처치 1·50회, 서버 알림 변종 처치, 보물 첫 발굴·100회, 숨은 장소 14곳, 퍼즐 전부, 퍼즐 단번에, 떠돌이 상인 4명 모두와 거래.

## 7. 밸런스 한도 (악용 방지 포함)

| 항목 | 한도 | 이유 |
|---|---|---|
| 이벤트 경험치 | `rewards.xp` 15–40 마리분 / 3–6분 → 같은 시간 사냥(분당 6–9마리)과 비슷 | 이벤트만 기다리는 정답 방지 |
| 이벤트 보상 자격 | 최고 점수의 10% + 마지막 120초 기여 + 접속 | AFK·구경꾼·로그아웃 회피 |
| 같은 이벤트 중복 보상 | 인스턴스당 1회(UUID 집합) | 재접속 반복 수령 방지 |
| 보물 | uid 서버 전역 1회(DB PK), 파기는 서버 판정·거리·시전 | 복사 지도, 원격 파기 |
| 지도 소지 | 펼친 지도는 팔 수 없음(`sell_value` 0, 거래 가능) — 안 펼친 지도만 시장 거래 의미 | 좌표 재판매 시장 왜곡 감소 |
| 퍼즐 | 하루 1회 보상, 해결 인정은 손댄 사람 + 파티 | 무한 농사, 원격 무임승차 |
| 변종 | 그룹당 동시 1, 그룹 쿨다운, 서버 알림 쿨다운 | 스폰 캠핑 상한 |
| 상인 | 능력치 장비 없음, 품목은 하루/주 한도 | 경제 붕괴 방지 |

## 8. 영속성과 재시작

- 캐릭터 데이터 `adventure.progress`: 퍼즐별 첫 해결 시각·마지막 보상 날짜·단번 여부, 이벤트 종류별 마지막 첫-보상 날짜,
  참가·성공 횟수, 보물 발굴 수, 만난 상인.
- 계정 데이터 `adventure.account`: 변종 첫 처치 기록(수첩 표시용).
- 서버 공유: `adventure_map_claims` 테이블(uid, 계정, 지도 id, 시각). 퍼즐 관리자 배치는 `plugins/Resona/adventure/puzzle_sites.yml`.
- 이벤트·퍼즐 장치는 **재시작을 넘기지 않는다**: 모든 엔티티는 비영속 + 태그, 시작·청크 로드 때 태그 있는 엔티티를 지우고,
  이벤트 몹은 `MobService.despawnTagged`. 정지·리로드 시 진행 중 이벤트는 보상 없이 정리(로그). 지역별 쿨다운은 메모리 — 재시작
  직후 첫 이벤트까지 `boot-delay`(180초).

## 9. 명령

| 명령 | 권한 | 설명 |
|---|---|---|
| `/모험` (`/adventure`) | 모두 | 모험 수첩 |
| `/rpgadv event list\|start <id>\|stop <instance\|last>\|win <instance\|last>\|clear` | `resona.admin` | 이벤트 관리. `last` = 가장 최근에 시작한 진행 중 이벤트, `win` = 성공으로 끝내고 보상 지급, `clear` = 보상 없이 전부 정리 |
| `/rpgadv map give <map> [player]`, `map reveal` | 〃 | 지도 지급 / 들고 있는 지도의 발굴지로 텔레포트(검수용) |
| `/rpgadv puzzle list\|place <id>\|clear <id>\|reset <id>\|tp <id>` | 〃 | 퍼즐 배치·검수 |
| `/rpgadv variant spawn <id>`, `variant list` | 〃 | 변종 소환 |
| `/rpgadv status` | 〃 | 동시 이벤트·쿨다운·장치 수 |

## 10. 아트

`tools/pack/art/adventure_icons.py`(2D 아이콘), `tools/pack/art/adventure_models.py`(3D 표시 모델), HUD 표식은
`tools/pack/gen/adventure.py`(나침반 `hud.compass.event`/`treasure`, 메뉴 배경 `menu.bg.adventure`). 미리보기
`resourcepack/build/previews/diversity_world.png`. 목록과 검수 기록은 `docs/ART.md` "열린 세계의 놀라움" 절.
떠돌이 상인 4명과 상단주 5명의 스킨은 `tools/pack/art/adventure_skins.py`(npc_skins.py 가 불러 같은 `npc_skins.yml` 에 넣는다).
상인은 상인 표지(밝은 앞치마 + 등 X자 끈), 상단주는 자기 지역 옷을 입은 주민 표지(docs/modules/npc_presentation.md §3.3–3.4).
마네킹은 머리 칸 모델을 쓰지 않으므로 모자 없이도 읽히게 그렸다. 스킨이 팩에 없으면 `fallback_skin`(바닐라 기본 스킨)으로 대신한다.
