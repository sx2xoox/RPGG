# 외형·수집 (`cosmetic`) — GDD §0.8

옷장(외형 변환), 염색, 동료 펫, 탈것, 칭호 집계, 수집 화면. 패키지 `gg.resona.cosmetic`, 모듈 id `cosmetic`.
모듈 순서상 progression 다음, tutorial 앞에 켜진다. **모든 꾸밈은 능력치와 분리한다**: 외형 변환은 모델·장비 외형·염색 색만 바꾸고,
펫은 전투 판정이 없으며, 탈것은 모두 같은 이동 속도를 쓴다(`mounts.speed`). 탈것은 모습과 출처만 다르다. 현금 결제 경로는 없다. 모든 꾸밈은 플레이로 얻는다.

## 1. 시스템 한눈에

| 시스템 | 저장 | 데이터 키 | 얻는 법 | 쓰는 곳 |
|---|---|---|---|---|
| 외형(옷장) | 계정(수집) / 캐릭터(착용 외형) | `cosmetic.collection`, `cosmetic.wardrobe` | 입어 본 장비(귀속 장비는 내 것으로 귀속된 뒤), 업적 보상 | `/옷장`, 에미(방어구상) 대화 |
| 염료 | 계정(수집) / 캐릭터(부위별 색) | 같음 | 제작(연금술), 상점, 평판 보상, 드롭, 업적, 증표 | 옷장의 염색 칸 |
| 펫 | 계정(수집) / 캐릭터(데리고 다니는 펫) | `cosmetic.collection`, `cosmetic.companion` | 드롭, 평판, 제작, 시즌, 업적, 증표 | `/펫` |
| 탈것 | 계정(수집) / 캐릭터(즐겨 타는 탈것) | 같음 | 상점(골드), 제작, 평판, 드롭, 업적, 증표 | `/탈것`, `/탈것 타기` |
| 칭호 | progression 모듈 그대로 | `progression.titles` | 기존 | 수집 화면이 개수와 버튼만 제공 |
| 수집 화면 | — | — | — | `/수집`, 메인 메뉴 아래 줄 51번(옷장은 47번) |

펫·탈것·염료는 **해금 아이템**(`content/items/cosmetics.yml`, 분류 `token`)으로 세상에 나온다. 아이템을 손에 들고 우클릭하면
계정에 기록되고 아이템 하나가 사라진다. 이미 가진 꾸밈의 아이템은 쓰지 않는다(안내만). 아이템이라서 전리품 테이블, 상점, 제작,
평판·시즌 보상, 우편, 거래, 거래소를 **새 코드 없이** 그대로 탄다. 거래가 되므로 같은 것을 두 번 얻은 사람은 다른 사람에게 판다(골드 경제).

## 2. 옷장 (외형 변환)

- **수집 단위**: 장비 정의(`ItemDef`) 하나 = 외형 하나. 같은 모델·장비 외형을 쓰는 정의는 화면에서 한 칸으로 묶인다(어느 하나라도 가졌으면 보유).
  무기(분류 `weapon`)와 방어구 4부위(`helmet/chest/legs/boots`) 중 모델이 있는 것만. 장신구·유물은 겉모습이 없어 제외.
- **해금 = 입어 봐야 열린다**: 갖고 있기만 해서는 열리지 않는다. 장비 칸(투구·흉갑·각반·장화, 손에 든 무기)에 올린 장비를
  렌더 문맥을 만들 때(`LookProvider.looks` → `CosmeticService.noteEquipped`) 다음 틱에 기록한다.
  - 귀속 없음(`bind: none`, 굴려 나온 일반 장비): 입으면 열린다. 누구나 시장에서 사서 입어 볼 수 있는 흔한 모양이다.
  - 귀속 장비(`on_equip`/`on_pickup`, 세트·전설 이상은 모두 `on_equip`): **내 계정에 귀속된 뒤에만** 열린다(`boundTo` = 내 계정).
    장착하면 다음 틱에 귀속되므로 첫 착용 바로 다음 갱신 때 열린다. 남에게 귀속된 물건을 빌려 입어도 열리지 않는다.
  - 이 규칙 때문에 "전설 한 벌을 돌려 입혀 길드 전원이 외형을 여는" 일이 생기지 않는다(입으면 그 사람에게 귀속되어 다시 넘길 수 없음).
    줍기·구매·거래·접속 때 소지품 검사·도감 기록 채우기는 하지 않는다(예전 판의 `seeded` 값은 읽기만 하고 쓰지 않는다).
  - **계정당 1회**: 기록은 계정 문서의 `appearances` 집합(외형 묶음 = 같은 모델·장비 외형의 장비 정의들)에 아이템 id 로 남고,
    이미 연 외형은 다시 기록하거나 새로 얻음 표시·토스트를 만들지 않는다(`grant` 가 묶음 보유를 먼저 확인). 남의 계정 기록에는
    영향이 없고, 귀속 장비는 귀속된 계정에만 열린다. 해금 판정은 순수 함수 `CosmeticService.teachesLook`(테스트
    `LookUnlockRuleTest`)이 맡는다.
  업적 보상으로 장비 없이 외형만 받기도 한다.
- **적용 규칙(종류 일치)**: 외형은 "종류"마다 따로 기억한다. 종류 = 무기 `weapon:<WeaponType>`, 방어구 `<부위>:<ArmorType>`.
  대검을 들면 대검 외형이, 한손검+방패로 바꾸면 그 종류의 외형이 저절로 쓰인다. 다른 종류 외형은 고를 수 없다(무게·실루엣 정체성 유지).
  투구 종류에는 특수 외형 **"투구 숨김"** 이 있다.
- **어떻게 보이나**: 장착 중인 그 아이템(투구·흉갑·각반·장화 칸, 손에 든 무기)에만 렌더링할 때 덮어쓴다.
  `TooltipContext.looks`(아이템 고유 id → `Look`)를 item 모듈의 렌더러가 읽어 `ITEM_MODEL`, `EQUIPPABLE.asset_id`, `DYED_COLOR` 만 바꾸고
  툴팁 맨 아래에 "외형: …" 한 줄을 붙인다. 이름·능력치·접사·등급·툴팁 테두리는 진짜 아이템 그대로다.
  패킷 단계 변환이 없으므로 이 세 컴포넌트는 **서버의 실제 `ItemStack` 에 쓰인다**(다른 사람에게도 같은 모습이 보이는 이유).
  외형 id 자체는 아이템 PDC 에 저장하지 않는다(렌더 서명만 남는다).
- **원래대로 돌아가는 경로**: 렌더 서명에 외형이 들어 있으므로 장비를 벗거나(가방 칸으로 이동), 남에게 건네거나(받는 사람의 문맥에는 그 id 가 없음),
  거래소·우편·은행처럼 일반 문맥으로 다시 그리는 곳에 넣으면 진짜 모습으로 돌아간다.
  플레이어 손을 떠나 **월드에 남는 경로**는 다시 그려 줄 문맥이 없으므로 `LookLeakGuard` 가 그 자리에서 일반 문맥으로 다시 그린다:
  아이템 버리기(`PlayerDropItemEvent`), 사망 드롭, 아이템 액자에 걸기, 갑옷 거치대에 입히기(다음 틱), 상자·통·화로 같은 블록 보관함과
  엔티티 보관함(수레 상자 등)에 넣기(다음 틱에 그 보관함 내용 전체). 따라서 땅·액자·거치대·상자에 놓인 장비는 진짜 모습이다.
  저장은 캐릭터 데이터에만 있으므로 재시작해도 남고, 아이템이 남의 손에 가도 따라가지 않는다.
  남은 틈: 다른 플러그인이 아이템을 직접 옮기는 경로(호퍼가 플레이어 인벤토리를 빨아들이는 일은 바닐라에 없음)는 다루지 않는다.
  그런 아이템도 누군가 줍는 순간 그 사람 문맥으로 다시 그려진다.
- **클래스 변형**: 방어구 외형은 착용자 클래스의 `<asset>__<class>` 변형 규칙을 그대로 쓴다(울림사제의 날개 달린 중갑 등).

## 3. 염색

- **색 구역**: 방어구 장비 외형마다 덧칠 층(`<asset>_dye`, `dyeable: {}` = 염색 안 하면 그리지 않음)을 둔다. 층은 빌드가
  원래 착용 텍스처에서 **천·가죽(주색) 구역**만 골라 명도만 남긴 회색으로 자동 생성한다(`tools/pack/rpack/dye_zones.py`, 구역 표
  `resourcepack/equipment/dye_zones.yml`: 장비 외형마다 칠할 팔레트 ramp 목록, 손으로 관리). 금속 장식·테두리(새김 금, 리벳, 버클)는
  원래 색 그대로 남는다 = **주색은 염색, 장식은 고정**. 판금 비중이 큰 중갑은 주 금속판(강철·청동)을 칠한 법랑 구역으로 쓴다.
- **부위별**: 투구·흉갑·각반·장화에 각각 다른 염료를 고를 수 있다(최대 4색 조합). 저장은 캐릭터의 옷장 데이터(아이템이 아님).
  외형을 바꿔도 부위 염색은 남는다. 3D 머리 장식 투구(장비 외형이 없는 모델)는 염색하지 않는다(화면이 알려 줌).
- **염료는 수집**: 한 번 얻은 염료는 몇 번이든 쓴다. 바르는 데 비용이 없다(실험을 막지 않는다).

## 4. 펫

- **표시**: `ItemDisplay` 하나(원본 3D 모델, `pet/<id>` + 대기 동작 프레임 `pet/<id>_b`), 고정 빌보드, 보기 거리 0.6(약 38블록).
  판정 상자·체력·AI 없음. 몬스터의 표적이 되지 않고 공격받지 않는다. `Keys.TRANSIENT` + `persistent=false` → 시작·청크 로드 때 정리.
- **따라오기**: `pets.follow-ticks`(기본 2틱)마다 주인 뒤쪽 옆자리(펫마다 `offset`)를 목표로 최대 `speed` 블록씩 다가간다.
  걷는 펫은 목표 지점 아래 땅을 찾아 서고(최대 4블록 아래까지 한 번 레이캐스트), 나는 펫은 `height` 만큼 떠 있다.
  나는 펫의 위아래 흔들림은 위치가 아니라 `Transformation` 의 높이를 ±0.12블록 사이로 28틱마다 바꾸고 클라이언트가 28틱 보간으로 그린다
  (서버는 1.4초에 1번 값만 보냄). 그래서 주인이 서 있으면 펫 위치는 그대로이고 순간 이동 패킷을 보내지 않는다
  (`PetMath.needsTeleport`: 0.02블록 넘게 움직였거나 높이 0.01블록·방향 2도 넘게 바뀔 때만).
  12블록 넘게 떨어지면 바로 옆으로 옮긴다. 이동은 `teleport_duration`(2틱) 보간으로 부드럽게, 방향은 움직이는 쪽을 본다.
- **대기 동작**: 프레임 교체(날개·꼬리·귀), 걷는 펫의 깡충 걸음(움직일 때 짧은 도약), 주인이 3초 멈추면 앉거나 둥실거림.
  모두 `Transformation` 보간으로 클라이언트가 그린다(서버는 몇 틱마다 목표값만 보냄).
- **규칙**: 캐릭터마다 1마리. 접속·캐릭터 선택 때 다시 부른다(저장: `cosmetic.companion.pet`). 순간 이동·월드 이동 뒤 1초에 다시 나타나고,
  사망 중에는 숨는다. `pets.disabled-zone-types` 지역에서는 숨는다(기본 없음). 서버 전체 상한 `pets.max-active`(기본 300).
- **남의 펫 숨기기**: 펫 창의 토글(계정 설정). `Player.hideEntity` 로 그 사람 화면에서만 숨긴다(사양 낮은 컴퓨터, 붐비는 마을).

## 5. 탈것

- **구조**: 보이지 않는 말(`Horse`, 길들임, 소리 없음, 무적, 인식 끔, 장비 칸 잠금, 전투 대상 아님 `Keys.NO_COMBAT`) 위에 플레이어가 타고, 같은 말에 원본 3D 모델
  `ItemDisplay` 가 함께 탄다. 모델은 말이 돌 때 표시 엔티티의 방향(yaw)을 말에 맞춘다(2틱 보간). 높이와 흔들림만 `Transformation` 이 맡는다. 움직일 때는 걸음 프레임 2장을 번갈아 쓰고 위아래로 흔들린다.
  안장은 장비 외형이 없는 `EQUIPPABLE(saddle)` 아이템이라 보이지 않는다. 이동은 바닐라 말 조작 그대로(클라이언트 예측, 지연 없음).
- **속도**: **모든 탈것이 같다**. `mounts.speed`(기본 0.26 ≈ 초당 11블록, 허용 0.18..0.30)와 `mounts.jump`(기본 0.55, 0.4..0.8)를
  모든 탈것이 쓴다. 탈것 파일에 `speed`/`jump` 를 쓰면 파서가 오류로 거절한다. 등급·출처는 모습의 자랑거리일 뿐 빠르기와 무관하다
  ("가장 빠른 탈것" 이라는 정답이 생기지 않게). 탈것 창에는 공통 속도(초당 N블록) 한 줄만 보인다.
- **낙하**: 말의 `SAFE_FALL_DISTANCE` 를 타는 사람의 값(기본 3)으로, `FALL_DAMAGE_MULTIPLIER` 를 1로 맞춘다. 바닐라 말은 자기 낙하 피해가
  0보다 클 때만 승객에게 피해를 넘기므로, 이렇게 맞추면 탄 사람은 걸어서 떨어진 것과 같은 낙하 피해를 받는다(말은 무적이라 다치지 않음).
  낙하 피해를 받으면 "높은 데서 떨어져 내렸다" 로 내린다. 탈것으로 낭떠러지를 안전하게 내려가는 길은 없다.
- **부르기**: `mounts.summon-seconds`(기본 1.5초) 동안 서 있어야 한다(액션바 진행 표시). 움직이거나 피해를 받으면 취소.
  전투 중(`PlayerSession.inCombat`), 균열 안, 허용되지 않은 지역 유형에서는 부를 수 없다.
- **내리기(강제)**: 받은 피해(낙하 포함), 공격하려는 순간(아래), 스킬 사용(`SKILL_CAST`), 허용되지 않은 지역 진입, 순간 이동, 월드 이동, 사망,
  접속 종료, 말이 물에 잠김. 웅크리면 스스로 내린다. 강제로 내린 뒤 `mounts.resummon-cooldown-seconds`(기본 **4초**) 동안 다시 못 부른다.
- **채집·낚시**: 탄 채로 채집 노드를 우클릭하면(`ProfessionService.nodeAt`) 그 클릭에서 먼저 내린다("채집하려고 내렸다").
  낚싯대를 던져도 내린다. 채집 활동 기록이 탄 채로 들어오는 경로가 남아 있어도 그때 내린다(재소환 대기 없음 — 벌이 아니라 순서).
- **PvP 판정**: 탄 채로는 공격할 수 없다. 근접 휘두르기(`PrePlayerAttackEntityEvent`), RPG 피해(`RpgDamageEvent` 근접·투사체·스킬),
  활·쇠뇌 발사, 투사체 발사를 그 자리에서 취소하고 내린다("공격하려고 내렸다") → 안장 위에서 먼저 때리는 일이 없다.
  말 판정 상자는 타는 사람을 가려 주지 않는다: 말을 때리면 그 공격이 타는 사람에게 넘어가고(`Player.attack`, 공격 쿨다운·PvP 규칙 그대로),
  투사체는 말을 통과하며, 스킬 대상 찾기는 `NO_COMBAT` 말을 건너뛴다(`CombatService.resolve`).
- **지역**: `mounts.allowed-zone-types`(기본 `field, pvp, dungeon_entry, uncharted`). 마을(`safe_town`)은 `mounts.allow-in-towns`(기본 false). 균열은 항상 불가.
- **악용 방지**: 말·모델은 영속 안 함 + `TRANSIENT`, 다른 사람이 타거나 손댈 수 없음(상호작용 취소), 탄 채로 E 를 누르면 말 가방 대신
  탈것 창이 열린다(아래쪽 가방 칸 포함; 다른 플러그인이 말 가방을 억지로 열어도 위쪽 칸 클릭·이동 차단), 줄·번식·장비 불가, 탄 채로 스킬을 쓰면 먼저 내린 뒤 스킬이 나간다(돌진기와 속도 중첩 없음),
  모든 탈것 같은 속도, 낙하 피해 그대로, 말이 사라질 때 승객도 확실히 내린다.

## 6. 수집 화면 · 증표 교환

- `/수집`(메인 메뉴 아래 줄 51번 타일, 옷장은 47번): **수집 장부**. 다섯 줄(외형·염료·펫·탈것·칭호)이 한 줄에 하나씩, 왼쪽 칸에 아이콘,
  그 오른쪽에 이름·진행 막대·보유/전체가 화면에 바로 그려진다(툴팁을 열지 않아도 읽힌다). 줄 어디를 눌러도 그 창으로 간다.
  막대는 금빛 채움 조각(1·2·4·8·16·32픽셀, 줄마다 높이 변형)을 이어 붙여 56픽셀 홈을 채운다. 하나라도 있으면 1픽셀 이상,
  다 모으기 전에는 꽉 차지 않는다(`CollectionMenu.fillWidth`). 칭호 개수는 숨은 칭호를 얻기 전까지 전체에서 뺀다.
  칭호는 progression 의 칭호 창(`titles` 동작)을 연다. 아래 줄에 꾸밈 증표 잔액(화면에 글자로)과 **증표 교환** 버튼, 정보, 닫기.
- **증표 교환**: `sources` 에 `{type: tokens, cost: N}` 이 있는 꾸밈. `AchievementService.spendTokens` 로 차감 후 기록한다(확인 창, 차감과 기록은 한 틱 안에서).
- 각 꾸밈 툴팁의 "얻는 곳" 은 `sources` 에서 만든다. 아직 없는 것은 회색(`dim`) + 얻는 곳.

## 7. 콘텐츠 형식

공통 키: `name`, `description`(목록), `rarity`(common…mythic), `region`(fields/rustwood/dunes/tundra/mire/deep/belfry/harbor/any),
`item`(해금 아이템 id, 펫·탈것·염료는 필수), `sources`(아래), `hidden`(얻기 전까지 목록에 안 보임), `order`.

### 7.1 `content/pets/*.yml`
```yaml
reedpipe_finch:
  name: 피리새
  description: [갈대 피리 소리를 흉내 내는 작은 새.]
  rarity: uncommon
  region: fields
  item: pet_reedpipe_finch
  model: pet/reedpipe_finch            # 기본 프레임
  frames: [pet/reedpipe_finch, pet/reedpipe_finch_b]   # 대기 동작(1~4장)
  frame-ticks: 8
  movement: hover                      # walk | hop | hover
  scale: 0.8                           # 0.2..2
  height: 1.3                          # hover 높이(블록)
  offset: [-0.8, -0.7]                 # 주인 기준 [옆, 앞] (음수 = 왼쪽·뒤)
  speed: 0.5                           # 한 번에 다가가는 최대 거리(블록)
  sources: [{type: drop, table: zone_fields_elite}, {type: tokens, cost: 20}]
```

### 7.2 `content/mounts/*.yml`
```yaml
reed_ram:
  name: 갈대밭 숫양
  rarity: common
  region: fields
  item: mount_reed_ram
  model: mount/reed_ram                # 서 있을 때
  stride: [mount/reed_ram_a, mount/reed_ram_b]   # 걸음 프레임
                                       # speed/jump 는 쓰지 않는다(모든 탈것 공통: modules/cosmetic.yml)
  scale: 1.0
  seat: -1.05                          # 모델을 안장 높이에서 아래로 내리는 거리(블록)
  sources: [{type: shop, shop: outfitter}]
```

### 7.3 `content/dyes/*.yml`
```yaml
indigo:
  name: 쪽빛 염료
  family: blue                         # red/orange/yellow/green/blue/purple/pink/brown/neutral/metal
  color: "#7a90c0"                     # 염색 색(밝은 면 색). 팔레트 ramp[tone] 과 같아야 한다(테스트)
  ramp: dye_indigo
  tone: 3
  item: dye_indigo
  sources: [{type: craft, recipe: alch_dye_indigo}]
```

### 7.4 `sources` 종류

| type | 키 | 자동 지급 | 검증 |
|---|---|---|---|
| `drop` | `table` | 아니요(아이템이 떨어짐) | 테이블이 있고 그 아이템을 (중첩 포함) 넣고 있음 |
| `shop` | `shop` | 아니요 | 상점이 있고 그 아이템을 팖 |
| `craft` | `recipe` | 아니요 | 제작법이 있고 결과가 그 아이템 |
| `reputation` | `faction`, `rank` | 아니요(평판 보상 상자에 아이템) | 세력 단계 보상에 그 아이템 |
| `season` | `season`, `tier` | 아니요(시즌 보상에 아이템) | 시즌 보상에 그 아이템 |
| `achievement` | `id`, `tier` | **예**(업적 단계 달성·접속 때) | 업적과 단계가 있음 |
| `tokens` | `cost` | 수집 화면 교환 | 1..200 |
| `event` | `note` | 관리자 지급 `/rpgcosmetic grant` | — |
| `starter` | — | **예**(계정 첫 접속) | — |

모든 꾸밈은 출처 1개 이상, 희귀(rare 이상)는 서로 다른 출처 2개 이상(검증 경고). 한 가지 활동만 하는 사람도 수집을 이어 갈 수 있게 한다.

### 7.5 업적 지표
progression `StateMetric.COSMETICS` (param `appearances|dyes|pets|mounts`, 생략 = 합계). `08_collections.yml` 의 수집 업적 4종이 쓴다.
꾸밈을 얻으면 `AchievementService.requestStates` 로 다시 평가한다.

## 8. 보상 설계 (5,000시간 기준 페이스)

| 묶음 | 개수 | 첫 획득 | 다 모으는 데 (대략) |
|---|---|---|---|
| 외형 | 장비 정의 수(300+) | 처음 줍는 장비 | 장비 사냥 전 과정 — 세트·전설은 드롭 운 |
| 염료 | 18 | 시작 2종 + 연금술 1레벨 염료 | 연금술 성장 + 평판 + 업적: 수백 시간 |
| 펫 | 10 | 들판 정예 2% / 순례단 평판 3 | 지역마다 1~2마리, 우두머리 드롭 2~3%, 균열 수호자 1% |
| 탈것 | 6 | 15레벨에 무구점에서 골드로 숫양 | 평판 5~6단계, 제작, 설원 우두머리 2%, 월드 보스 1.5% + 업적 |
| 칭호 | 80(보이는 64 + 숨은 16, 이 중 수집 업적 칭호 2) | — | 기존 |

- 첫 탈것은 15레벨 골드 구매로 일찍 준다(이동 자유도). 상위 탈것은 속도가 아니라 모습·출처의 자랑거리다(모든 탈것 같은 속도).
- 드롭 확률은 우두머리 1회 처치 기준 1~3%: 평균 30~100회 — 우두머리 반복 사냥의 목표가 된다. 같은 것을 또 얻으면 거래로 판다.
- 증표 가격 15~60: 업적에서 나오는 증표는 계정 평생 약 200개라 칭호(10~60)와 서로 경쟁한다(고르는 재미).

## 9. 균형 한계

- 탈것 속도는 하나(`mounts.speed`, 0.18..0.30). 탈것에서는 공격·스킬·채집·낚시를 하지 않는다(그 순간 내림). 따라서 전투 능력치와 무관.
- 펫: 능력치·버프·자동 줍기 없음(편의 기능이 붙으면 그 펫이 정답이 된다). 소리는 가끔(우는 확률 낮음, 주인 근처만).
- 외형: 무기 종류·방어구 무게를 넘나들지 않는다(중갑 판정을 천옷처럼 보이게 하지 않음 — PvP 에서 상대 장비를 읽을 수 있어야 한다).

## 10. 악용 방지 요약

- 해금 아이템 사용: 서버가 아이템 id·수량을 확인하고 1개 차감 → 기록(같은 틱). 이미 가졌으면 차감하지 않는다. 우클릭 간격 500 ms.
- 외형 해금은 착용 기준(§2): 소지·거래·구매로는 열리지 않고, 귀속 장비는 내 계정에 귀속된 뒤에만 열린다 → 한 벌 돌려 입히기 불가.
- 외형은 아이템 PDC 에 남지 않음(§2). 렌더 서명이 문맥(착용 id)과 묶여 있어 거래·우편·거래소로 외형이 새지 않고,
  버리기·사망 드롭·액자·거치대·월드 보관함은 `LookLeakGuard` 가 진짜 모습으로 되돌린다.
- 탈것: 낙하 피해 그대로, 탄 채로 공격 불가(먼저 내림), 말을 맞혀도 타는 사람이 맞는다(판정 상자 방패 없음).
- 알림: 외형을 여러 개 한꺼번에 열면 5틱 모아 토스트 하나("외형 수집 ○○ 외 N개")로 알린다. 창을 열어 둔 동안은 닫을 때까지 미룬다.
- 증표 교환: 차감 성공 뒤에만 기록. 이미 가진 꾸밈은 교환 불가.
- 펫·탈것 엔티티: 비영속 + `TRANSIENT`, 상호작용·피해·표적·가방 차단(§4, §5).
- 관리자 명령만 임의 지급(`resona.admin`).

## 11. 성능 예산

- 펫: 접속자 N명에 대해 `follow-ticks`(2틱)마다 O(N) 계산 + 실제로 움직였을 때만 순간 이동 패킷 1개(나는 펫의 흔들림은 1.4초마다 변환 1개). 땅 찾기 레이캐스트는 목표 칸이 바뀔 때만(블록 좌표 캐시).
  프레임 교체는 펫마다 `frame-ticks` 에 1번. 200명 기준 틱당 약 100회 산술 + 수십 패킷.
- 탈것: 탄 사람마다 매 틱 방향 비교 1번, 바뀌었을 때만 모델 방향·변환 갱신. 걸음 프레임은 4틱마다.
- 외형: 렌더 문맥 계산 때 장착 장비 최대 5개를 맵에서 찾는 비용뿐(해금 검사도 같은 5개, 새로 열 것이 있을 때만 다음 틱 작업 1개). 렌더 서명이 같으면 다시 그리지 않는다(기존 `TooltipRefresher`).
- 수집 화면 개수 계산은 콘텐츠 세대가 바뀔 때만 캐시를 다시 만든다.

## 12. 저장 · 재시작

| 키 | 범위 | 내용 |
|---|---|---|
| `cosmetic.collection` | 계정 | `appearances`, `dyes`, `pets`, `mounts`(id 집합), `fresh`(새로 얻음 표시), `seeded`(예전 판 값, 읽기만), `hideOthersPets` |
| `cosmetic.wardrobe` | 캐릭터 | `looks`(종류 → 외형 id / `hidden`), `dyes`(부위 → 염료 id) |
| `cosmetic.companion` | 캐릭터 | `pet`(데리고 다니는 펫), `mount`(즐겨 타는 탈것) |

- 콘텐츠에서 사라진 id 는 보존하되(되살아날 수 있음) 화면과 적용에서 무시한다. 외형 id 가 사라진 아이템 정의를 가리키면 원래 모습.
- 펫·탈것 엔티티는 저장하지 않는다. 접속·캐릭터 선택 때 펫만 다시 부른다. 서버가 꺼질 때 모두 지운다(`disable`).

## 13. 공개 API (`CosmeticService`, 메인 스레드)

| 메서드 | 설명 |
|---|---|
| `owns(s, Kind, id)`, `grant(s, Kind, id, notify)`, `revoke(...)` | 수집 기록(Kind = APPEARANCE, DYE, PET, MOUNT) |
| `count(s, Kind)`, `total(Kind)` | 수집 화면·업적 지표 |
| `openCollection(p, back)`, `openWardrobe(p, back)`, `openPets(p, back)`, `openMounts(p, back)` | 화면 |
| `summonPet(p, id)`, `dismissPet(p)`, `summonMount(p, id)`, `dismount(p, reason)`, `isMounted(p)` | 동료 |

동작 등록(`ActionRegistry`): `collection`, `wardrobe`, `pets`, `mounts`. NPC 열기 대상(`DialogueService.registerAction`): `wardrobe`, `pets`, `mounts`.
대화 확장: `modules/cosmetic.yml` 의 `npc-services`(기본 에미 = 옷장, 카심 = 탈것)에 선택지를 더한다(대화 파일을 고치지 않음).

## 14. 명령어 · 권한

| 명령 | 권한 | 설명 |
|---|---|---|
| `/수집` (`/collection`) | 모두 | 수집 화면 |
| `/옷장` (`/wardrobe`) | 모두 | 옷장 |
| `/펫` (`/pet`) [`넣기`] | 모두 | 펫 창 / 펫 들여보내기 |
| `/탈것` (`/mount`) [`타기`] | 모두 | 탈것 창 / 즐겨 타는 탈것 부르기 |
| `/rpgcosmetic` (`/rcos`) | `resona.admin` | `grant|revoke <플레이어> <appearance|dye|pet|mount> <id|all>`, `info <플레이어>`, `reset <플레이어>`, `pet|mount <플레이어> <id>` |

## 15. 설정 (`modules/cosmetic.yml`)
`pets.follow-ticks`, `pets.max-active`, `pets.view-range`, `pets.disabled-zone-types`,
`mounts.summon-seconds`, `mounts.speed`, `mounts.jump`, `mounts.resummon-cooldown-seconds`, `mounts.allowed-zone-types`, `mounts.allow-in-towns`,
`npc-services`, `player-commands`. 잘못된 값은 경고 후 기본값.

## 16. 아트

- 메뉴 배경(`menu.bg.collection`, `menu.bg.wardrobe`, `menu.bg.companions`, 폰트 `resona:menu_cosmetic`): `tools/pack/gen/cosmetic_menus.py`.
  수집 장부의 진행 막대 채움 조각 `menu.cosmetic.fill_{1,2,4,8,16,32}`(줄 변형 `@r1..r4`, `resourcepack/glyphs/menu_cosmetic_rows.yml`)도 같은 생성기.
- 아이콘(`gui/cosmetic/*`, 해금 아이템 `cosmetic/pet/*`, `cosmetic/mount/*`, `cosmetic/dye/*`): `tools/pack/art/cosmetic_icons.py`.
- 펫·탈것 3D 모델(`pet/*`, `mount/*`, 프레임 포함): `tools/pack/art/cosmetic_models.py`. 실루엣이 겹치지 않게 한다:
  태엽 사슴은 구리빛 녹청 판금에 가는 다리, 짧은 머리, 넓게 갈라지는 뿔(금빛 끝), 황동 말은 금빛 통짜 몸에 긴 얼굴과 갈기.
- 염색 구역: 표 `resourcepack/equipment/dye_zones.yml`(외형마다 ramp 목록) → 빌드 `tools/pack/rpack/dye_zones.py` 가 `<asset>_dye` 층을 만든다.
- 검수 시트: `resourcepack/build/previews/diversity_cosmetics.png`. 실제 클라이언트: `resourcepack/build/screens/diversity/cosmetics/impl/`, 리뷰 수정 확인 `…/cosmetics/fix/`.
