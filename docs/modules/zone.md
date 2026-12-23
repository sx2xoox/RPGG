# 지역 모듈 (`zone`)

패키지 `gg.resona.zone`. 지역 정의와 판정, 진입·발견 연출, 월드 규칙(어드벤처 모드·보호), 공명 신전(웨이스톤),
허브 루멘 항구 자동 생성, 명소(POI), 관리자 명령을 맡는다. 의존: `combat`(PvP·레벨·부활 훅), `mob`(지역 조회 훅).
콘텐츠 디렉터리: `content/zones`, `content/waystones`, `content/points_of_interest`. 설정: `modules/zone.yml`.

```java
ZoneService zones = plugin.services().require(ZoneService.class);
WaystoneService waystones = plugin.services().require(WaystoneService.class);
```

## 1. 핵심 개념

- **지역(zone)**: 모양(`ring`·`cuboid`·`cylinder`·`polygon`·`layout`) + 종류 + 레벨 범위 + 규칙. 겹치는 곳은 `priority` 가 높은 지역,
  같으면 면적이 작은 지역, 그다음 id 순으로 이긴다. 예: 루멘 항구(10) 안의 훈련장 직육면체(20).
- **기본 배치**: 대륙 지역은 전부 `world/layout.yml` 레이아웃 모양(`{type: layout, region: <id>}`, `docs/WORLD.md` §11.1)이다.
  지형 래스터의 지역 층을 그대로 쓰므로 지형·바이옴·지역 판정이 일치하고, 레벨 기울기는 layout 의
  `regions.<id>.level`(입구 → 출구)을 따른다. 루멘 항구(허브), 속삭이는 들판(Lv.1–12), 녹슨 숲(12–25),
  유리 사구(25–40), 침묵의 설원(40–55), 잿빛 늪(55–70), 공허 심연(70–85), 무너진 종탑(85–100, 하늘섬+회랑, `min_y` 165),
  미지의 바다(`region: uncharted` = 래스터에서 지역이 없는 곳의 여집합, `priority: -1`, 진입 불가 — 부드러운 경계).
  마을·보스 투기장 하위 지역은 원기둥(`world: resona`, 우선순위 20/15)으로 얹는다.
- **종류(type)와 기본 규칙**

  | type | pvp | 몹 자연 생성 | 건축 | 낙하 피해 | 진입 | 진입 연출 |
  |---|---|---|---|---|---|---|
  | `safe_town` | ✗ | ✗ | ✗ | 0 | ✓ | 제목 |
  | `field` | ✗ | ✓ | ✗ | 1 | ✓ | 제목 |
  | `dungeon_entry` | ✗ | ✗ | ✗ | 0 | ✓ | 액션 바 |
  | `pvp` | ✓ | ✓ | ✗ | 1 | ✓ | 제목 |
  | `uncharted` | ✗ | ✗ | ✗ | 1 | ✗ | — |

- **판정**: 월드별 청크 캐시(`ZoneIndex`) — 청크와 겹치는 후보만 순서대로 저장해 조회는 해시 1회 + 도형 검사 몇 번.
  링의 빈 구멍 안 청크는 후보에서 빠진다. 스레드 안전.
- **추적**: 캐릭터별 현재 지역. 블록이 바뀐 이동만, 플레이어당 `move-throttle-ms` 간격으로 판정(진입 불가 지역과 맞닿은 청크는 매번).
  텔레포트·부활·월드 이동은 다음 틱에 재판정, 1초 주기 스윕이 탈것·활강·누락을 보정한다.
- **발견**: 처음 들어간 지역은 `새 지역 발견` 제목 + 경험치(`discovery_xp`, 지역 최소 레벨 기준 값). 레벨이 낮은 캐릭터는
  `xpToNext(플레이어) / xpToNext(지역 최소)` 비율로 줄여 지급(최대 100%). 기록은 캐릭터 데이터 `zone.progress`.

### 캐릭터 데이터 `zone.progress`
`zones`(발견 지역), `pois`(발견 명소), `waystones`(공명한 신전), `respawn`(부활 신전 id), `lastTravel`(마지막 공명 이동 시각 ms).

## 2. 공개 API

### `ZoneService`
| 메서드 | 설명 |
|---|---|
| `zones()`, `zone(idOrAlias)`, `canonical(idOrAlias)` | 지역 조회. 별칭(aliases)도 받는다. |
| `zoneAt(loc)`, `zoneAt(world, x, y, z)`, `stack(loc)` | 위치의 지역(없으면 null) / 겹친 지역 전부(우선순위 순). |
| `currentZone(player)` | 추적 중인 현재 지역(캐릭터 없으면 null). |
| `rules(loc)`, `levelAt(loc)`, `isSafe(loc)` | 위치의 규칙 / 권장 레벨(링은 안쪽 → 바깥쪽 보간) / PvP 없는 안전 지대 여부. |
| `danger(playerLevel, zone)`, `displayName(zone)` | 위험도 `DangerLevel`(NONE·TRIVIAL·EASY·FAIR·HARD·DEADLY, 팔레트 색) / 색 입힌 이름. |
| `isRpgWorld(world)` | 월드 규칙 적용 대상(메인 월드, 설정 `world-rules.worlds`, 인스턴스 월드). |
| `canEnter(loc)`, `canBuild(player, loc)`, `nearBorder(world, cx, cz)` | 진입 가능 / 건축 가능(우회 권한·창작 포함) / 경계 청크. |
| `allowInteraction(Predicate<Block>)`, `removeInteraction`, `whitelisted(block)` | 보호 구역에서도 쓸 수 있는 블록(제작대 NPC, 퀘스트 오브젝트 등)을 다른 모듈이 등록. |
| `discoveredZones(session)`, `hasDiscovered(session, id)`, `discoveredPois(session)` | 탐험 진행도. |
| `pois()`, `poi(id)`, `poisNear(loc)`, `world(poi)` | 명소 조회(청크 버킷 인덱스). |
| `anchor(name)`, `anchors(prefix)`, `anchors()` | 허브 앵커(§5) — NPC 모듈이 상인·훈련 허수아비 위치로 사용. |
| `bearing(player, target)` | 나침반 판독 `Compass.Reading(bearing, relative, distance, dy)`, `wind()` → `zone.compass.<n…nw>`. |
| `DATA` | 캐릭터 데이터 키 `zone.progress`. |

### `WaystoneService`
| 메서드 | 설명 |
|---|---|
| `waystones()`, `waystone(id)`, `site(id)`, `palette(def)` | 정의 / 해석된 위치(바닥 높이) / 적용 팔레트. |
| `arrival(id)`, `core(id)`, `at(block)` | 도착 지점(코어에서 `facing` 쪽 2칸, 신전을 바라봄) / 코어 블록 위치 / 블록 → 신전 id. |
| `isActivated(session, id)`, `activated(session)`, `activate(player, id)` | 공명(활성화). `starter: true` 신전은 모든 캐릭터에 자동 공명. |
| `respawnWaystone(session)`, `setRespawn(session, id)` | 부활 신전(없으면 첫 시작 신전). combat 의 `RespawnPointProvider` 로 등록됨. |
| `travelCost(fromId, fromPos, toId)`, `cooldownLeft(session)`, `gold(session)` | 비용(골드) / 남은 대기(초) / 보유 골드. |
| `canTravel(session, fromId, toId)` → `Refusal` | `NONE·UNKNOWN·SAME·LOCKED·COMBAT·COOLDOWN·GOLD·BUSY·UNRESOLVED`. |
| `travel(player, fromId, toId)`, `cancelTravel(player)`, `isTraveling(player)` | 3초 공명(시전) → 골드 차감(`WalletService`, 사유 `waystone:<도착 id>`) → 이동. |
| `use(player, id)` | 신전 우클릭과 같은 동작(공명 + 부활 지정 + 이동 메뉴). |
| `openTravelMenu(player, back)` | 원격 메뉴. `waystones.remote-travel: true` 일 때만(비용 × `remote-multiplier`). |

### 이벤트·활동
- `ZoneEnterEvent(player, zone, from, firstVisit)`, `ZoneLeaveEvent(player, zone, to)` — 지역이 바뀔 때(취소 불가).
- `RpgActivityEvent` — `REACH` `zone:<id>`(context `first`, `type`), `REACH` `poi:<id>`(context `first`, `zone`, `codex`),
  `INTERACT` `waystone:<id>`(context `first`). 퀘스트·업적·도감 모듈이 구독한다. id 는 항상 정식 지역 id.

### 다른 모듈에 등록하는 훅
| 대상 | 내용 |
|---|---|
| combat `PvpRule` | 공격자·대상 위치가 **둘 다** `pvp: true` 인 지역이어야 PvP 허용. |
| combat `ZoneLevelHook` | `levelAt(loc)` — 레벨 차 보정용 지역 레벨. |
| combat `RespawnPointProvider` | 부활 신전의 도착 지점. |
| mob `ZoneLookup` | `zoneAt` 은 사냥터만(safe_town·uncharted 는 null) **mob 지역 id**(별칭 첫 항목, 없으면 정식 id)로 반환, `area(id)` 는 별칭도 받는다. |
| 낙하 피해 | 바닐라 `FALL` 과 `RpgDamageEvent`(environment `fall`)에 `fall_damage` 배율 적용(0 이면 취소). |

## 3. 콘텐츠 YAML

### 3.1 지역 (`content/zones/*.yml`)
```yaml
rustwood:
  name: 녹슨 숲                # 필수. MiniMessage(<c:…>) 가능
  subtitle: 멈춘 톱니가 숨 쉬는 숲
  type: field                  # safe_town | field | dungeon_entry | pvp | uncharted (기본 field)
  level: [12, 25]              # 선택. 없으면 레벨 없음(마을)
  world: ""                    # 비우면 메인 월드
  priority: 0
  shape: {type: ring, center: [0, 0], inner: 400, outer: 800}
  # {type: cuboid, min: [x, y, z], max: [x, y, z]}              양 끝 블록 포함
  # {type: cylinder, center: [x, z], radius: 12, min_y: 60, max_y: 90}
  # {type: polygon, points: [[x, z], [x, z], [x, z]], min_y: 0, max_y: 255}
  # {type: layout, region: ashen_mire}  # world/layout.yml 지역 모양(지형 래스터 지역 층, 종탑은 하늘섬+연결 회랑,
  #                                     # uncharted 는 지역 없는 곳의 여집합). 레벨 기울기는 layout 의 regions.<id>.level
  # outer: infinite 가능. min_y/max_y 는 블록 높이(포함), 생략 시 무제한(cuboid 는 필수)
  color: primary               # 이름 팔레트 색(기본: 종류별)
  aliases: [rustwood_old]      # 다른 모듈이 쓰는 id. 첫 항목은 mob 지역 id
  discovery_xp: 4800           # 지역 최소 레벨 캐릭터 기준 발견 경험치(그 레벨 요구량의 약 30%)
  rules:                       # 종류 기본값 덮어쓰기
    pvp: false
    mob_spawning: true         # false 면 자연 생성(NATURAL·패트롤 등) 차단. 플러그인 생성은 허용
    build: false               # true 면 서바이벌 모드 + 블록 변경 허용
    fall_damage: 1.0           # 배율, 0 = 없음
    flight: false
    enterable: true            # false = 부드러운 경계(밀려남)
    weather: none              # none | clear | rain (플레이어별 날씨)
    time: none                 # 0..23999 이면 플레이어별 시간 고정
    ambient: {sound: minecraft:block.copper_bulb.turn_on, category: ambient, volume: 0.3, pitch: 0.8, interval: 45}
  title:
    style: full                # full(제목) | subtle(액션 바) | none
    fade_in: 0.5               # 초
    stay: 2.5
    fade_out: 1.0
    sound: minecraft:block.bell.use
  shrine:                      # 이 지역 신전의 블록 팔레트(역할별, 생략 역할은 기본값)
    floor: OXIDIZED_CUT_COPPER
    light: COPPER_LANTERN
  description: [한 줄 설명]
```
팔레트 역할: `foundation apron floor edge corner pillar light pedestal core crown beam cap lantern`.
`minecraft:` 사운드는 서버 레지스트리로 검증하고, 다른 네임스페이스(리소스 팩)는 형식만 검사한다.

### 3.2 공명 신전 (`content/waystones/*.yml`)
```yaml
rustwood_gate:
  name: 녹슨 문 신전
  zone: rustwood               # 필수. 정식 지역 id(별칭 불가 — 검증기가 알려 줌)
  location: [-800, -580]       # [x, z] = 지면 자동 배치(처음 높이를 재고 월드에 기록) / [x, y, z] = 바닥 블록 높이 고정
  world: ""
  facing: east                 # 코어 → 도착 지점 방향
  map_slot: 28                 # menu.bg.waystones 소켓 번호(2,3,7,16,13,22,19,28,24,33,30,31,36,37,40,41) 또는 -1
  starter: false               # true = 모든 캐릭터 자동 공명(부활 기본값)
  palette: ""                  # 다른 지역 팔레트 사용 시 지역 id
  build: true                  # false = 직접 지은 신전(블록 생성 안 함, 코어 위치만 사용)
  description: [한 줄 설명]
```
신전 구조(7×7): 바닥 slab 테두리, 5×5 정자(기둥 4개 + 빛 + 들보 + 천장, 가운데 천창 위에 빛나는 머릿돌), 결정 양옆 랜턴 4개,
중앙 받침(y+1)·코어(y+2)·결정(y+3)이 상호작용 블록.
지형은 바닥 아래를 메우고 위 6칸을 비운다. 상태(바닥 높이·팔레트 서명)는 월드 PDC `resona:zone_state_gz`(gzip JSON 바이트 — NBT 문자열은 65,535 바이트에서 막혀 부지 발자국이 쌓이면 월드 저장이 실패하던 것을 고침, 옛 문자열 `resona:zone_state` 는 읽은 뒤 지움)에 저장되어
`--fresh` 로 플러그인 데이터를 지워도 다시 짓지 않는다. 팔레트가 바뀌면 다음 시작 때 다시 짓는다.
**신전 좌표가 바뀌면**(콘텐츠·런타임 정의 이동) 기록된 옛 자리의 신전은 고아로 보고 다음 시작 때 정리한다:
새 자리 건설보다 먼저 대기열에 넣어, RPG 대륙 월드에서는 7×7 발자국과 기초 채움을 생성기 지형으로 되살리고
(구조물 재건설 복원과 같은 방식, `docs/WORLD.md` §8), 그 밖의 월드에서는 발자국 안에서 신전 팔레트 재질의
블록만 지운다(지면으로 다진 기초 패치는 남음). 기록 서명이 없으면(플러그인이 짓다 만 신전) 건드리지 않는다.
정리 도중 서버가 멈추면 기록이 옛 자리를 그대로 가리켜 다음 시작 때 다시 시도한다. NPC 는 비영속 엔티티라
신전 기준 오프셋으로 새 자리에 다시 서고, 옛 엔티티는 고아 제거가 치운다.

### 3.3 명소 (`content/points_of_interest/*.yml`)
```yaml
iron_oak:
  name: 쇠참나무 고목
  zone: rustwood
  location: [-660, -800]     # [x, z] 또는 [x, y, z](y 기준 ±height 안에서만)
  radius: 18                   # 2..128
  height: 24
  codex: lore_iron_oak         # 발견 시 도감 항목(progression 모듈 소유), REACH context 로 전달
  discovery_xp: 0
  hidden: false                # true = 발견 전 지도·나침반 표시 안 함
  description: [한 줄 설명]
```

### 3.4 검증 (`ZoneValidator`)
별칭 중복, 신전·명소의 지역 참조(별칭이면 정식 id 안내), 지도 소켓 범위·중복, 좌표가 실제로 해당 지역 안인지(경고),
진입 불가 지역의 신전(오류), 시작 신전 없음(경고), 마을에 레벨 범위(경고).

### 3.5 실제 맵으로 교체
1. 지역 `shape` 를 `polygon`/`cuboid` 로 바꾸고 `priority` 로 겹침을 정리한다. 링 대신 다각형이면 `levelAt` 은 범위 중간값.
2. 직접 지은 신전은 `build: false` + `location: [x, y, z]`(바닥 블록 높이). 코어는 `(x, y+2, z)`.
3. `modules/zone.yml` `hub.generate: false`, `plugins/Resona/zone/hub_anchors.yml` 좌표를 직접 수정(이후 이 파일이 기준).
4. mob 모듈의 `zones.rings` 는 링 배치 전용 — 실제 맵에서는 `ZoneLookup.area` 가 지역 모양에서 생성 위치를 뽑는다.

## 4. 월드 규칙 (`runtime/WorldRules`)
RPG 월드(`isRpgWorld`)에서, `resona.zone.bypass` 권한·창작 모드는 예외.
- `build: false` 지역: 어드벤처 모드, 블록 파괴·설치·양동이 차단, 농지·거북알 밟기 차단, 블록 사용은 문·다락문·울타리 문·버튼·종과
  `allowInteraction` 등록 블록만. 컨테이너·간판·독서대·뼛가루 차단.
- 엔더 상자 사용 차단(은행 안내), 침대·리스폰 정박기 차단(신전 부활 안내), 겉날개 활공 차단, 차원문 생성·이동 차단, 습격 차단.
- 폭발은 블록을 부수지 않음, 불 번짐·연소 차단, 비플레이어 블록 변경(엔더맨·파괴수) 차단, 액자·그림·갑옷 거치대·탈것 보호.
- `mob_spawning: false` 지역은 자연 생성 차단, 팬텀은 어디서나 차단.
- 게임 규칙(`world-rules.gamerules`): `mob_griefing false`, `raids false`, `spawn_phantoms false`, `spawn_patrols false`,
  `spawn_wandering_traders false`, `fire_spread_radius_around_player 0`, `tnt_explodes false`,
  `allow_entering_nether_using_portals false`, `projectiles_can_break_blocks false`. 월드 로드 때마다 다시 적용.

## 5. 허브 — 루멘 항구
`hub.generate: true` 이고 월드 PDC 에 허브 기록이 없으면 `hub.center` 에 자동 생성(한 번만, 중단되면 다음 시작에 이어서).
틱당 `build-millis-per-tick` 만큼 비동기 청크 로드 + 메인 스레드 배치. 지름 125 원형 부지(잔디·흙), 위 32칸 정리.
설계가 바뀌면(`HubManager.VERSION`, 신전은 `WaystoneService.SHRINE_VERSION`) 다음 시작 때 기록된 위치·높이로 다시 짓는다. 허브를 다시 지으면 지형 정리 범위(반경 63) 안의 신전도 다시 놓는다.

구성: 동심 문양 광장과 분수, 목조 종틀에 매달린 금 간 첫 울림 종(11칸 입술·잘록한 허리·어깨의 종 윤곽, 풍화 구리 몸체와 문양 띠, 정수리에서 흘러내린 녹청, 남쪽 균열과 떨어지다 멈춘 파편, 빛나는 추, 받침돌·버팀대·랜턴이 달린 짙은 참나무 종틀), 이중 가로등, 북·동·서 대로(경계석·마모 변주·끝은 흙길)와
아치 문, 시장 노점 6곳(줄무늬 2단 차양, 품목별 장식), 은행(석영 기둥 현관·금고), 대장간(개방형·화덕·굴뚝), 길드 회관(목조 박공),
의뢰 게시판, 훈련장(울타리·허수아비 자리 4·과녁), 균열 광장(흑암석, 영혼 화로, 우는 흑요석 첨두 아치와 보라 장막),
항구(석조 안벽으로 둘러싼 선거 — 매끈한 안벽 테두리·물때 낀 수면선·계선주·가로등·화물, 동쪽 잔교와 매어 둔 나룻배 2척, 남쪽 운하 끝 수문 — 두 탑·아치·반쯤 올린 내림창살·닫힌 목조 문, 모래 바닥과 해초, 섬과 등대 — 방해석/짙은 프리즈머린 띠, 회랑, 바다 랜턴 등실, 구리 지붕), 낚시 부두,
꽃 정원 고리와 진달래 울타리, 나무, 광장 신전 자리, 북쪽 대로·항구 앞·서문의 줄집 18채(`worldgen.HubHouses` — 폭·층·박공·벽색·지붕이 집마다 다르고 뒤뜰은 밭·꽃밭·장작 마당), 풍차, 북동쪽 과수원(`HubManager.VERSION` 8, `docs/WORLD.md` §3.1 "허브 마을 집"). 하늘 위(`limboY`, 기본 바닥+280 이내)에 캐릭터 선택 대기실(17×17, 장미창·천창).

앵커(`plugins/Resona/zone/hub_anchors.yml`, `/rpgzone anchors`):
`spawn`(config `world.spawn`), `limbo`(config `world.limbo`), `plaza`, `tutorial_start`, `guide`, `harbor`, `fishing`, `lighthouse`,
`market`, `vendor_weapons`, `vendor_armor`, `vendor_potions`, `vendor_general`, `vendor_market`, `vendor_provisions`, `bank`,
`blacksmith`, `guild_hall`, `guild_hall_door`, `quest_board`, `trainer`, `training_dummy_1..4`, `rift_gate`,
`gate_north`, `gate_east`, `gate_west`. `hub.manage-spawn: true` 면 config.yml 의 `world.spawn`·`world.limbo` 를 앵커로 기록하고
월드 스폰도 맞춘다(값이 같으면 저장하지 않음).

허브 하위 지역(`lumen_training_yard`, `lumen_rift_court`)은 허브 중심 `(0, 0)` 기준 좌표다 — `hub.center` 를 바꾸면 함께 옮긴다.

RPG 대륙 월드(`resona`)에서는 허브 둘레와 등불곶을 `gg.resona.zone.build.hub` 의 부지 계획이 채운다(`HubPlanners` 가 `Planners` 에 등록,
`StructureService` 가 한 번 짓고 기록, 버전이 바뀌면 되돌린 뒤 다시 짓기). 설계·실측은 `docs/WORLD.md` §3.1 구현 기록.
- `listening_pilgrim`(우선순위 20, `ListeningPilgrim.VERSION`): 바다 기둥 위 귀 기울인 순례자 석상 + 기단 바위 + 등불곶 징검돌(`LanternCauseway`).
- `lumen_outskirts`(우선순위 50, `LumenOutskirts.VERSION`): 바깥 항구 방파제 2개와 빨강·초록 등탑, 닻 내린 배, 어부 오두막 3채, 해안 바위·사구 풀,
  대로 가로등·이정 돌무더기, 텃밭, 가장자리 덤불, 해안 초원. 허브 반지름 62 안은 건드리지 않는다(허브 앵커·계획과 겹치지 않음).
- 공용 도구: `sculpt.Forms`(방향 타원체·고리·결정·둥근 삼각형·`drape` 천 — 곡선 등뼈를 따라 폭·감김·주름이 바뀌는 두꺼운 천, `Drape.at` 으로 천 좌표를 재질에 넘김),
  `Voxelizer.Options.squareSteep`(수직에 가까운 면의 계단·반블록 조각 정리), `kit.Rocks.TIDAL`(밟는 윗면이 이끼 조약돌인 조간대 바위 팔레트).

## 6. 공명 신전 사용 흐름
1. 신전 블록 우클릭(400ms 디바운스) → 처음이면 공명(메시지·소리·입자, `INTERACT waystone:<id>`), 부활 지점 지정, 이동 메뉴.
2. 메뉴 지도 보기(`menu.bg.waystones`): 신전은 `map_slot` 소켓에. 45 닫기/뒤로, 49 요약(공명 수·부활 신전·골드·대기), 53 지역별 목록.
   목록 보기(`menu.bg.generic_6`): 0열 지역 머리(레벨 위험도 색·발견 여부), 1–8열 신전, 쪽당 5지역, 45 지도, 48/50 쪽 넘김.
   툴팁: 지역·레벨, 설명, 부활 표시, 비용(골드 아이콘, 0 이면 무료), 거리·방위, 거절 사유.
3. 클릭 → 3초 공명(액션 바 진행 막대, 입자). 0.6블록 이상 이동·전투 진입·피해 시 취소. 완료 시 골드 차감, 30초 대기 시작.
   이동(텔레포트)이 거부되면 골드(사유 `waystone_refund:<id>`)와 대기를 되돌린다.
4. 비용: `base + per-block × 수평 거리`, `[min, max]` 로 제한, 다른 월드는 `cross-world`, 원격은 × `remote-multiplier`.
   기본값으로 허브 → 가장 먼 신전 약 222 골드.
5. 신전 이름표: 플레이어가 `label-range`(최소 48) 안에 있을 때만 만드는 글리프 판(`gg.resona.ui.world`, `docs/modules/npc_presentation.md` §5).
   0–14블록 1.4배 두 줄(신전 이름 청록, 지역 이름), 14–48블록 3.0배 신전 이름만. 판 아래 끝은 머릿돌 윗면보다 1.0 위(`floor + 7.0`, `ShrinePlanner.LABEL_DY`).

## 7. 명령어 · 권한
| 명령 | 설명 |
|---|---|
| `/rpgzone info` | 현재 위치의 지역 스택·규칙·근처 명소·가까운 신전·건설 대기열. |
| `/rpgzone list` | 모든 지역(종류·레벨·모양). |
| `/rpgzone anchors` | 허브 앵커 좌표. |
| `/rpgzone tp <zone>` | 지역 중심 지면으로 이동(별칭 가능). |
| `/rpgzone rebuild hub\|waystones` | 강제 재건설(허브는 기록된 높이 사용, 앵커 파일 다시 씀). |
| `/rpgzone setwaystone <id> <name>` | 현재 위치에 신전 등록(바라보는 방향 = facing) → `plugins/Resona/zone/waystones_runtime.yml`, 즉시 반영·건설. 같은 id 의 콘텐츠 정의를 덮어쓴다. |
| `/rpgzone unlock <players> [waystone\|all]` | 신전 공명 지급. |

별칭 `/rzone`. 권한: `resona.admin`(명령), `resona.zone.bypass`(월드 규칙·어드벤처 모드·경계 예외, 등록되지 않은 권한이라 OP 기본).

## 8. 설정 (`modules/zone.yml`)
`world-rules`(enabled·worlds·adventure-mode·gamerules), `tracking`(move-throttle-ms 200·cache-chunks),
`presentation.repeat-cooldown-seconds`(60, 같은 지역 재진입 제목 생략), `border.message-cooldown-seconds`(3),
`hub`(generate·world·center·manage-spawn·build-millis-per-tick 12),
`waystones`(build·channel-seconds 3·cooldown-seconds 30·move-tolerance 0.6·remote-travel false·label-range 40·
cost{base 20·per-block 0.08·min 10·max 2000·cross-world 500·remote-multiplier 2}). 플러그인 전체 다시 읽기(`ResonaPlugin.reloadAll`) 때 함께 반영된다.

## 9. 성능
- 이동 판정: 블록 변경 + 200ms 스로틀, 청크 캐시 1회 조회. 경계 청크만 매 이동.
- 건설: 단일 대기열, 틱당 12ms 예산, 같은 블록이면 건너뜀(재건설이 싸다), 청크는 플러그인 티켓으로 비동기 로드 후 해제.
  허브 약 1.9만 칸 + 지형 열 연산(서버 기준 약 3초), 신전 133칸.
- 명소·신전 근접 판정: 청크 버킷 인덱스.

## 10. Art requirements (아트 요구 사항)

### 10.1 글리프 (기존, 사용만 함)
| 글리프 | 크기 | 용도 |
|---|---|---|
| `menu.bg.waystones` | 177×221 (6줄) | 이동 메뉴 지도 보기. 소켓 2,3,7,16,13,22,19,28,24,33,30,31,36,37,40,41 은 `tools/pack/gen/menus.py` `WAYSTONES` 와 일치. |
| `menu.bg.generic_6` | 177×221 (6줄) | 지역별 목록 보기. |
| `icon.currency.gold` | 9×8 | 비용·보유 골드 줄. 없으면 `zone.menu.gold_fallback`. |

### 10.2 아이템 모델 (신규 필요, 16×16, `resona:gui/...`)
| 모델 | 용도 | 없을 때 |
|---|---|---|
| `gui/waystone` | 공명한 신전 아이콘(보라 결정이 박힌 작은 석조 탑) | `AMETHYST_SHARD` |
| `gui/waystone_current` | 지금 서 있는 신전(같은 탑 + 금빛 테두리 고리) | `RECOVERY_COMPASS` |
| `gui/waystone_locked` | 미공명 신전(빛 꺼진 회색 탑) | `GRAY_DYE` |
| `gui/zone/<zone_id>` | 목록 보기 지역 머리 아이콘: `lumen_harbor`(등대), `whispering_fields`(밀 이삭), `rustwood`(녹슨 톱니 잎), `glass_dunes`(유리 사구), `hushed_tundra`(얼어붙은 종), `ashen_mire`(재 덮인 갈대), `hollow_deep`(심연 눈), `fallen_belfry`(부서진 종탑), 그 외 지역은 선택 | `FILLED_MAP` |

기존 모델 사용: `gui/back`, `gui/close`, `gui/info`, `gui/arrow_prev`, `gui/arrow_next`, `gui/feature/waystones`(요약 칸).
모델 존재 여부는 시작 시 리소스 팩 zip 에서 읽는다(`PackModels`) — 모델이 추가되면 코드 변경 없이 바뀐다.

### 10.3 3D 월드 구조물
허브·신전은 바닐라 블록으로 절차 생성하므로 리소스 팩 에셋이 필요 없다. 사운드는 바닐라 키(종·구리·자수정).

## 11. 번들 콘텐츠
- 지역 27: 허브 3(루멘 항구·훈련장·균열 광장), 레이아웃 사냥터 7, 미지 1, RPG 대륙 월드 전용 하위 지역 16
  (등불곶, 마을 7, 보스 투기장 8).
- 신전 15: 허브 1(시작) + 지역별 2. 좌표·`facing`·`map_slot` 은 `world/layout.yml` 신전과 같다(검사 있음).
- 명소 78(숨김 14, 큰 지형물 22). 큰 지형물 명소는 `Giants` 가 세운 자리이며 `GiantsTest` 가 좌표를 맞춰 본다. 부지 명소는 layout 부지 좌표와 같고(유리 호수만 남동쪽 길목으로 비킴), 도감 id `lore_*` 는
  있는 것만 연결한다(신규 명소 도감은 progression 몫). 등불곶 `listening_pilgrim` 은 `world: resona` 전용.
- 메시지 `lang/ko_kr/zone.yml`.

## 12. 테스트
`src/test/java/gg/resona/zone/`: 도형(경계 포함/제외, 표본·중심), `ZoneIndex`(우선순위, 면적, 높이 띠, 음수 좌표, 캐시 한도,
경계 청크), `PointIndex`, 이동 비용, 나침반, 위험도, 발견 경험치, 번들 콘텐츠(오류·경고 0, 레이아웃 지역·레벨 연속성, 모든 좌표의 소유 지역,
mob 링 폴백 id, layout 부지·신전·명소 좌표 일치, 레벨 기울기), 블록 계획(키 패킹, 회전, 울타리·벽·판유리 연결, 축 상태, 신전·허브 계획의 블록 이름과
상태·앵커), 언어 키(사용된 모든 `zone.*` 키 존재, 팔레트 색만, 어투).
`build/RestoreFootprintTest`: 재건설 복원이 옛 계획이 쓴 열만 되살림(넓고 성긴 부지의 bbox 안 마을은 그대로), 다음 버전 footprint 가 옛 열을 이어받음, footprint 없는 옛 기록은 허브 원판을 건드리지 않음.
`HubTownTest`: 허브 줄집 — NPC 자리(앵커 + `content/npcs/lumen_harbor.yml` 오프셋)가 비어 있음, 문 18개 이상이 빈 땅으로 열림, 북쪽 대로·서쪽 길·안벽 길이 막히지 않음, 대로·항구 양쪽에 집이 있음.
`HubSitesTest`: 순례자 계획(유효 블록·결정성, 해수면 + 40 이상, 빛, 흰 돌 대 녹청 비율), 허브 바깥(유효·결정성, 허브 반지름 안 0칸, 등탑 빨강·초록, 오두막 3채).

## 13. 한계
- mob 모듈은 짧은 지역 id(`fields`, `dunes`…)를 쓴다 — 별칭으로 연결했고 `ZoneLookup` 은 mob id 를 돌려준다. 퀘스트·활동은 정식 id.
  장기적으로 mob 콘텐츠를 정식 id 로 옮기면 별칭을 지울 수 있다.
- 허브 하위 지역 좌표는 허브 중심 `(0, 0)` 가정(§5).
- 신전 아이콘·지역 아이콘 모델(§10.2)이 아직 없어 바닐라 아이템으로 표시된다.
- 블록 상태는 서버 없이 이름 규칙으로만 테스트한다 — 실제 상태 검증은 건설 시(잘못된 상태는 블록당 1회 경고 후 기본 상태).

## 14. RPG 대륙 지형 (`gg.resona.zone.terrain`)
설계·측정·검수 기록은 `docs/WORLD.md` §5–6, §16. 요약:
- **월드**: `WorldBootstrap.ensure(plugin)` 이 모듈 생성 전에 `resona` 월드를 만든다/불러온다(`ResonaChunkGenerator` + `ResonaBiomeProvider`,
  `WorldType.FLAT` 위임 — Paper 26.4 에서 사용자 지형 생성을 켜는 방법). `make-main` 이면 `plugin.mainWorld()` 가 이 월드를 돌려준다(설정 파일은 바꾸지 않음).
- **바이옴**: 플러그인 jar 의 데이터팩 `datapack/resona_world`(바이옴 35·배치 지형지물 32·설정 지형지물 15)를 부트스트래퍼(`gg.resona.ResonaBootstrap`,
  `paper-plugin.yml bootstrapper`)가 `DATAPACK_DISCOVERY` 에서 등록한다. 바이옴이 레지스트리에 없으면 월드를 만들지 않는다. JSON 은 `python3 tools/world/biomes.py` 로 다시 만든다(손으로 고치지 않음).
- **지형 함수**: `TerrainModel.sample(x, z)` — layout.yml(`world/layout.yml`)만으로 정해지는 순수 함수. 구조물 계획·몹 생성 셀이 같은 함수를 쓴다(청크 불필요).
- **월드 유지**(`freeze-world`): 날씨 고정·무작위 틱 0·눈 쌓임 0, 날씨로 인한 얼음·눈 생성/녹음, 불 번짐, 잎 부패를 `resona` 월드에서만 막는다.

설정 `modules/zone.yml terrain`:
| 키 | 기본 | 설명 |
|---|---|---|
| `enabled` | true | 끄면 아무 것도 하지 않음 |
| `world` | resona | 월드 이름 |
| `make-main` | auto | auto: 기본 월드가 평지가 아니면 메인으로(공유 평지 테스트 서버는 영향 없음). true/false |
| `always-load` | false | 메인이 아니어도 만들기/불러오기 |
| `freeze-world` | true | 위 월드 유지 규칙 |
| `view-distance` / `simulation-distance` | 12 / 6 | 월드에 거는 값 |
| `allow-missing-biomes` | false | 데이터팩 바이옴 없이도 만들기(시험용 — 대체 바이옴이 청크에 저장됨) |
| `pregen.max-inflight` | 48 | 사전 생성 동시 요청 상한 |

명령 `/rpgworld`(별칭 `/rworld`, `resona.admin`): `info`, `pregen start all|land|region <id>|radius <블록>`, `pregen status|pause|resume|cancel`,
`tp hub|<지역>|<부지>|<신전>|<하늘섬>|<x> <z>`. 사전 생성 진행은 `plugins/Resona/terrain/pregen.yml` 에 저장되어 재시작 후 `resume` 된다.

시험 서버에서 RPG 월드를 보려면: 서버 복사본의 `plugins/Resona/modules/zone.yml` 에 `terrain.make-main: true` → 시작 → `/rpgworld pregen start land`
(약 3–4분, 약 200 MB). 다 쓴 월드는 `world/dimensions/minecraft/resona/` 와 `plugins/Resona/terrain/` 를 지운다.

테스트(`src/test/java/gg/resona/zone/terrain/`): `TerrainModelTest`(레이아웃 검증·해시, 지역 판정, 허브 Y 66 평지, 경계가 직선이 아님, 해안 부호·해저,
충돌구 단면, 강이 아래로 흐름, 마을 부지 평탄, 하늘섬 윗면, 높이 범위, 신전이 마른 평지, 길 경사, 1회 비용, 잡음 결정성), `BiomeDatapackTest`(팩 형식, 바이옴마다 11단계,
동굴 없음·적대 몹 없음, 지형지물 순서 일관, 벌집·동굴 지형지물 없음, 길 재질이 흙 태그 아님). 개발 도구(환경 변수가 없으면 건너뜀):
`TerrainMapRender`(`RESONA_RENDER` → 지도 PNG), `ProbeTest`(`RESONA_PROBE="x,z;..."`), `ViewpointScript`(`RESONA_VIEWS` → 클라이언트 검수 스크립트).

## 15. 부지 구조물 (`gg.resona.zone.build`)
설계·검수 기록은 `docs/WORLD.md` §18(속삭이는 들판), §19(녹슨 숲), §21(침묵의 설원), §22(유리 사구), §24(공허 심연), §25(무너진 종탑)과 §3.1 구현 기록(허브). 요약:
- **계획**: 부지마다 `SitePlanner`(`site()`·`version()`·`priority()`·`plan(SiteContext)`) — 지형 모델과 layout.yml 만의 순수 함수(청크 불필요, 같은 입력 → 같은 칸).
  지역별 등록은 `build/<지역>/<지역>Planners`(예: `FieldsPlanners`, `HubPlanners`, `RustPlanners`, `DunesPlanners`, `TundraPlanners`, `DeepPlanners`, `BelfryPlanners`). 도구: `sculpt`(SDF·`Frame`·`Voxelizer`·`Skin`), `kit`(집·지붕·길·소품·나무·바위·선돌·덮개,
  사막 건축: `Desert` 마감·`Arches` 아치/이완·`Domes` 돔/드럼/꼭지·`Palms` 야자·`Canopy` 차양/노점/그늘막·`Adobe` 사막 집·바람탑,
  절벽·비계: `CliffStair` 벽 등고선을 따라 꺾이는 절벽 계단·`Scaffold` 비계 탑/갑판/버팀/쇠사슬 고정줄,
  고딕·하늘섬: `Cathedral` 신랑/뾰족창/장미창/버팀벽/플라잉 버트레스/묶음 기둥/리브·`SkyBridges` 쇠사슬 다리/부서진 돌다리/떠 있는 징검돌).
- **건설**: `StructureService` 가 계획을 비동기로 만들고 `BuildQueue` 가 틱당 예산 안에서 놓는다. 다 지으면 `BuiltState` 에 서명
  `부지:버전:레이아웃 해시:TerrainModel.VERSION` 과 경계 상자를 기록 — 부팅 때 서명이 같으면 건너뛰고, 다르면 옛 상자를 지형으로 되돌린 뒤 다시 짓는다(중간에 꺼져도 이어 짓기).
  계획을 바꾸면 반드시 그 부지의 `version()` 을 올린다. 앵커는 `plugins/Resona/zone/site_anchors.yml`.
- **설정** `modules/zone.yml terrain.structures`: `enabled`(true), `millis-per-tick`(12), `millis-with-players`(6, 접속자가 있을 때 예산),
  `regions`(자동 건설할 지역 id, 비우면 전부 — 시험 서버에서 검수할 지역만).
- **명령**: `/rpgworld build status`(부지별 상태·대기열), `/rpgworld build rebuild <부지|지역|all>`(강제 재건설).
- **테스트**: `BuildPlanTest`, `HubSitesTest`, `build/FieldsPlansTest`(들판: 부지마다 계획, 결정성, 밀랍 구리·`persistent` 잎만, 틱 도는 블록 엔티티 ≤ 20, 신전 반지름 9.5 비움, 필수 앵커), `build/rust/RustwoodPlansTest`(녹슨 숲: 같은 규칙 + 사슴 석상 반지름 32 비움, 북로 다리 갑판 — docs/WORLD.md §19), `build/dunes/DunesPlansTest`(유리 사구: 같은 규칙 + 전갈 석상 반지름 32 비움, 마른 우물과 장부 상자, 보스 자리 — §22), `build/tundra/TundraPlansTest`(침묵의 설원: 같은 규칙 + 빛 > 11 근처 눈 층·얼음 없음, 얼음 위 눈 층 없음, 깎은 길·바닥에 흙이 드러나지 않음, 손으로 깎은 인물(`Figures.carved`) 네 방향 모양, 늑대 석상 반지름 32 비움, 오르빈 보스 자리 발밑·머리 위 — §21), `build/deep/DeepPlansTest`(공허 심연: 같은 규칙 + 따뜻한 빛·물 없음, 등불나방 반지름 32 비움, 종추 보스 자리 — §24), `build/belfry/BelfryPlansTest`(무너진 종탑: 같은 규칙 + 물·용암 없음, 가고일 반지름 32 비움, 세르반·벨카르 보스 자리, 모든 섬 연결에 갑판 — §25).
  미리보기(서버 없이): `RESONA_PLAN_DUMP=<부지,...> RESONA_PLAN_OUT=<dir> ./gradlew test --tests gg.resona.zone.build.PlanDump` → `python3 tools/world/planview.py <dir>/<부지>.txt --iso se`.
