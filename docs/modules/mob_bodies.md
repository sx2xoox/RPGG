# 몬스터 몸체 (mob_bodies) — 원본 몸체 계획

> 2026-12-20: 배치 1–4·custom·swap·weapons 생성기와 그 출력(장비 껍질, 손 모델, 3D 머리·목 부품, `*_rig` 리그)은 지역 리메이크(`docs/modules/mob_remake.md`)로 대체되어 지웠다. 아직 쓰는 옛 리그(메아리 쥐·프리즘 전갈·모래 굴착충·종불씨)는 `tools/pack/art/mob_bodies_legacy.py` 하나가 만든다(`mob_remake.md` §7). 아래 생성기 이름은 기록으로만 남는다.

상태: **계획 + 기법 검증 완료. 공유 Java·배치 1–4 아트와 콘텐츠 연결 들어감, 실제 클라이언트 검수 일부(§6.4–6.7).** 이 문서는 바닐라 몸체를 그대로 쓰는 몬스터 전부에 RESONA 고유 몸체를 입히는 계획이다.
검증 스크린숏: `resourcepack/build/screens/polish/mobs/proto/`. 관련: `docs/modules/mob.md` §9(장비 모델), `docs/ART.md` "몬스터 비주얼 배치",
`docs/WORLD.md` §3(지역 팔레트), `docs/DESIGN_GUIDE.md`, `docs/modules/diversity_cosmetics.md` §8(펫·탈것 디스플레이 모델 — 같은 모델 문법).

## 1. 인벤토리 (2026-12-18, `plugin/src/main/resources/content/mobs/*.yml`)

| 파일 | 수 | 등급 |
|---|---|---|
| `01_fields`–`07_belfry` (지역 7곳) | 70 (지역마다 10) | 지역마다 일반 7 · 정예 2 · 보스 1 |
| `08_world_bosses` | 1 | 월드 보스(`herald_of_silence`) |
| `09_variants` | 21 | 정예(변종 — 지역 일반 몹의 색·특징 변주) |
| `10_rares` | 7 | champion(희귀 — 지역마다 하나) |
| **합계** | **99** | 일반 49 · 정예 35 · 보스 7 · champion 7 · 월드 보스 1 |

**RESONA 몸체를 입은 몬스터: 0.** ART.md 의 "71종 중 14종"은 장비(손 무기) 모델 수였다 — 지금은 99종 중 **16종이 손 무기 모델**
(`resona:mob/*`: `field_bandit` `bandit_captain` `bandit_king_bran` `bandit_duelist` `logger_foreman` `dune_sniper` `hushed_knight` `hushed_captain`
`silent_king_orvin` `ash_bellringer` `mire_hunter` `hush_zealot` `zealot_flagellant` `rare_bell_thief` `hush_executioner` `hush_vanguard`),
13종이 투사체 모델(`attack.model`, 몸 아님)을 쓰고, 13종은 바닐라 갑옷·가죽 염색만(허수아비의 조각한 호박 포함) 입는다. 나머지 몸은 전부 바닐라 텍스처다.

### 1.1 바닐라 몸체 재사용 (지역 띠 F 들판 · R 녹슨 숲 · D 사구 · T 설원 · M 늪 · Dp 심연 · B 종탑 · WB 월드 보스 · var 변종 · rare 희귀)
| 바닐라 몸체 | 수 | 몬스터 |
|---|---|---|
| zombie | 10 | `scarecrow_sentinel`(F) `rusted_logger`(R) `logger_foreman`(R) `dune_ghoul`(D) `frostbitten_pilgrim`(T) `ash_bellringer`(M) `entranced_miner`(Dp) `logger_veteran`(var R) `dune_ghoul_waterbearer`(var D) `miner_foreman_lost`(var Dp) |
| vindicator | 7 | `field_bandit`(F) `bandit_captain`(F) `bandit_king_bran`(F) `hush_zealot`(B) `bandit_duelist`(var F) `zealot_flagellant`(var B) `rare_bell_thief`(rare B) |
| spider | 7 | `cog_spider`(R) `cog_queen_clocara`(R) `prism_scorpion`(D) `prism_matriarch`(D) `hollow_crawler`(Dp) `prism_scorpion_dusk`(var D) `rare_saw_mother`(rare R) |
| wolf | 7 | `cog_hound`(R) `glass_jackal`(D) `frost_wolf`(T) `pack_alpha`(T) `cog_hound_soot`(var R) `glass_jackal_spotted`(var D) `frost_wolf_black`(var T) |
| skeleton | 6 | `rust_sentry`(R) `dune_sniper`(D) `hushed_knight`(T) `hushed_captain`(T) `silent_king_orvin`(T) `abyss_archer`(Dp) |
| evoker | 4 | `mirror_queen_isera`(D) `abyss_priest`(Dp) `abyss_hierarch`(Dp) `archbishop_serban`(B) |
| silverfish | 4 | `echo_rat`(F) `sand_burrower`(D) `bog_leech`(M) `echo_rat_white`(var F) |
| phantom | 4 | `breeze_hawk`(F) `rime_wing`(T) `belfry_gargoyle`(B) `belfry_gargoyle_moss`(var B) |
| goat | 4 | `old_ram`(F) `frosthorn_goat`(T) `frosthorn_goat_screamer`(var T) `rare_old_horn`(rare T) |
| slime | 4 | `rust_ooze`(R) `null_ooze`(Dp) `rust_ooze_verdigris`(var R) `null_ooze_clear`(var Dp) |
| frog | 4 | `plague_toad`(M) `toad_mother`(M) `plague_toad_pale`(var M) `rare_toad_king`(rare M) |
| iron_golem | 3 | `rust_golem`(R) `scrap_colossus`(R) `herald_of_silence`(WB) |
| hoglin | 3 | `song_boar`(F) `song_boar_gilded`(var F) `rare_reed_king`(rare F) |
| vex | 3 | `glass_wraith`(D) `wraith_lord`(D) `hush_echo`(B) |
| enderman | 3 | `hollow_tendril`(Dp) `tendril_mass`(Dp) `rare_lamp_eater`(rare Dp) |
| 2종씩 | 18 | pillager `field_bandit_archer`(F) `hush_crossbowman`(B) · drowned `ash_bogkeeper` `mire_hunter`(M) · witch `mire_witch` `bog_matron_hessa`(M) · polar_bear `snow_stalker` `snow_stalker_elder`(T) · magma_cube `ember_ooze` `ember_ooze_swollen`(M) · parrot `ash_crow` `ash_crow_scarlet`(M) · zoglin `hollow_boar` `hollow_boar_pale`(Dp) · illusioner `hush_cantor` `grand_cantor`(B) · blaze `bell_ember` `bell_ember_cold`(B) · piglin_brute `hush_executioner` `hush_vanguard`(B) |
| 1종씩 | 6 | allay `reed_wisp`(F) · endermite `clockwork_beetle`(R) · breeze `sand_breeze`(D) · zombie_villager `frozen_chorister`(T) · ravager `devourer_amur`(Dp) · husk `rare_salt_widow`(rare D) |

지역을 넘어 같은 몸이 겹치는 곳: **zombie(5지역), skeleton(4), spider(3), wolf(3), iron_golem(2 + 월드 보스), evoker(3), vindicator(2), phantom(3), goat(2), slime(2), silverfish(3), hoglin/zoglin(들판·심연 멧돼지)**.
몬스터별 공격 방식·능력은 각 YAML 의 `attack`·`abilities` 그대로이며 몸체 계획은 그것을 바꾸지 않는다(리그의 `attack` 프레임이 능력 시전에 반응할 뿐).

## 2. 기법 검증 (26.4 실제 클라이언트)

시제품: RESONA 플러그인 없이 바닐라 Paper 26.4 + 일회용 플러그인 `MobProto`(리그 추종·비용 측정) + 시험용 팩(현재 `resona-pack.zip` + 시험 에셋 3개:
`resona:proto_full` 사람형 전면 덮개, `resona:proto_wolf` 늑대 몸 층 — 둘 다 검증용 임시 그림이며 저장소 팩에는 넣지 않았다).
개인 서버 사본(포트 25571)을 공유 잠금 아래에서 돌렸다. 결과·스크립트·소스: `resourcepack/build/screens/polish/mobs/proto/`(1차 `01_…`–`12_…`, 2차 `run2_…` 접두)(`src/` 에 `MobProto.java`,
`mkpack.py`, 스크립트 생성기 2개). 1280×720, GUI 2, 정오.

### 2.1 판정 요약
| 기법 | 판정 | 증거 |
|---|---|---|
| (a) 장비 에셋 층으로 사람형 몸 전체 덮기 | **된다** — zombie · husk · drowned · skeleton · stray · bogged · piglin_brute · zombie_villager. 불투명 층이면 바닐라 몸이 전혀 안 보인다. `wings` 층은 망토로 그려진다. **약탈자 계열·마녀·주민·벡스·알레이·구리 골렘은 그리지 않는다** | `01_a1`(오른쪽 4: 전면 덮개, 왼쪽 2: 망토 층), `03_a3`(뒤 — 망토), `02_a2`(16블록), `04_b1`(약탈자 계열에 같은 덮개 — 안 보임) |
| (a′) 몸을 숨긴 사람형 + 층 | **된다** — `setInvisible`/투명화 몹도 장비 층·머리 아이템·손 아이템을 그린다 → 바닐라 몸 0, 층만 남는 몸 | `01_a1` 투명 좀비(층 + 모자만), 투명 해골(망토 층 + 미늘창) |
| (b) 머리 슬롯 3D 아이템 모델 | **된다** — 사람형 전부 + vindicator · evoker · pillager · illusioner · villager · copper_golem(머리 층 있음). **witch · vex · allay 는 안 된다**(마녀는 바닐라 모자 그대로) | `01_a1`(stray·bogged·piglin_brute·zombie_villager 모자), `04_b1` |
| (c) 손 모델(주·보조) | **된다** — zombie(양손), skeleton(활), piglin_brute(도끼), pillager(평상시에도 듦), witch(코 앞), villager·copper_golem(팔짱 속), vex, allay. vindicator·evoker·illusioner 는 공격·시전 중에만 그린다 | `05_c1`, `04_b1` |
| (d) 디스플레이 리그(승객 ItemDisplay) | **된다** — 바닥 몸을 따라 움직이고 몸 방향으로 돈다(변환 회전), 걸음 프레임 교대. 비용 §2.5 | `08_d1`–`11_d4`, `12_d5`(100기), `run2_04_f1`·`run2_05_f2`(고친 높이: 거미 머리 투구·개구리 등 등불·바닥 딱정벌레가 제자리) |
| (e) 크기 속성 `minecraft:scale` | **된다** — 장비 층·손 모델·늑대 층이 몸과 함께 커진다(0.7 / 1.0 / 1.5 / 2.2) | `05_c1`, `06_c2`(16블록), `07_w1`(1.6 늑대) |
| (W) 늑대 몸 층 `wolf_body` | **된다** — 길들이지 않은 늑대도 그린다. 운반체는 `wolf_armor` 가 아니어도 된다(종이 + `equippable{slot:body}`) | `07_w1`(오른쪽부터 맨몸 · wolf_armor · 종이 운반체 · 1.6배) |

26.4 클라이언트의 장비 층 종류(`EquipmentClientInfo$LayerType`): `humanoid`, `humanoid_baby`, `humanoid_leggings`, `wings`, `wolf_body`, `horse_body`, `llama_body`,
`happy_ghast_body`, `nautilus_body`, 안장 9종. 우리 명단에 쓸 수 있는 것은 `humanoid`·`humanoid_leggings`·`wings`·`wolf_body` 뿐이다.
렌더러별 층(클라이언트 jar 의 클래스 참조로 확인): 장비 층 = `HumanoidMobRenderer`(zombie·husk·drowned·skeleton 계열·piglin 계열·zombie_villager·giant)·
`ArmorStandRenderer`, 머리 층 = 그 위 + `IllagerRenderer`·`VillagerRenderer`·`WanderingTraderRenderer`·`CopperGolemRenderer`, 망토(`wings`) = `HumanoidMobRenderer`·
`ArmorStandRenderer`, 늑대 층 = `WolfRenderer`.

### 2.2 (a) 장비 에셋 층 — 형식
- 팩: `assets/resona/equipment/<id>.json` = `{"layers": {"humanoid": [{"texture": "resona:<id>"}], "humanoid_leggings": [{"texture": "resona:<id>"}], "wings": [{"texture": "resona:<id>"}]}}`,
  텍스처 `assets/resona/textures/entity/equipment/<층>/<id>.png` 64×32(바닐라 갑옷 UV — 머리 (0,0) 8³, 몸 (16,16) 8×12×4, 팔 (40,16) 4×12×4, 다리 (0,16) 4×12×4; `wings` 는 겉날개 UV).
- 저장소: `resourcepack/equipment/*.yml` 의 `equipment: <id>: {humanoid: {sprite: equipment/<id>}, humanoid_leggings: {sprite: …}, wings: {sprite: …}}`
  (빌드 `tools/pack/rpack/items.py: build_equipment`, 플레이어 갑옷 28벌과 같은 길).
- 아이템: 운반체 + `minecraft:equippable {slot: "chest"|"legs"|"feet", asset_id: "resona:<id>"}`. Paper: `Equippable.equippable(EquipmentSlot.CHEST).assetId(Key.key("resona", id)).build()`.
  검증 명령: `summon zombie … {equipment:{chest:{id:"minecraft:iron_chestplate",components:{"minecraft:equippable":{slot:"chest",asset_id:"resona:proto_full"}}}}}`.
- **손 끝 면을 칠할 것**: 플레이어 갑옷 텍스처는 팔 아랫면(손)을 비워 둬서 좀비에게 입히면 초록 손이 보인다(`05_c1`). 몬스터 껍질은 팔·다리 아랫면(장갑·신발 밑)을 칠한다 — 전면 덮개(`01_a1`)는 손까지 가려졌다.
- **좀비 팔 자세**: 좀비 계열은 팔을 늘 앞으로 뻗어 손 무기가 위로 선다(`05_c1`). 무기를 쥔 사람(도적·기사·처형인)은 piglin_brute·skeleton 몸이 자연스럽다(무기 쥐는 자세 피드백 — `docs/feedback/weapons_hold.md`).
  좀비는 비틀거리는 망자·허수아비처럼 팔을 뻗는 게 어울리는 몬스터에만.
- 머리 층(`humanoid` 의 머리 부분)은 8×8×8 상자를 1:1 로 덮는다 — 실루엣이 바뀌지 않으므로 머리는 3D 모델(§2.3)로 한다.

### 2.3 (b) 3D 머리 · (c) 손 — 형식
- 머리: 머리 슬롯 아무 운반체(종이) + `minecraft:item_model "resona:<model>"`. 모델 JSON 의 `display.head` 변환으로 머리에 앉는다(`npc_hats.py` 의 모자들이 그대로 맞았다).
  머리는 몸과 따로 돈다(몬스터가 고개를 돌리면 모자·투구가 함께 돈다).
- 한 슬롯에 둘 중 하나만: `equippable` 에 `asset_id` 가 있으면 장비 층으로 그리고 3D 모델은 안 그린다. 3D 머리는 `asset_id` 없이(플레이어 투구와 같은 방식 — `ItemStacks`).
- 손: 운반체 + `item_model`(기존 `resona:mob/*` 와 같은 문법, `display.thirdperson_righthand/lefthand`).

### 2.4 (d) 디스플레이 리그 — 형식
- 기반: 콘텐츠 몬스터 그대로(AI·히트박스·능력 유지). R 은 `setInvisible(true)`, P 는 보이는 채로.
- 부품: `ItemDisplay`(종이 + `item_model`), 변환 `NONE`, 빌보드 `FIXED`, 엔티티 회전 0, `view_range` 1.0(64블록), 기반에 `addPassenger`.
- 방향: 승객 디스플레이의 자기 회전은 탈것을 따라가지 않는다(`MountController` 주석과 같은 결과). 변환이 방향을 맡는다 —
  `translation = rotY(−bodyYaw)·(x, 0, z) + (0, y − attach, 0)`, `left_rotation = axisAngle(−bodyYaw, Y)`, `scale = s`, 보간 2틱(회전)·4틱(걸음), 지연 0.
  기반 `getBodyYaw()` 가 1.5° 넘게 바뀌었거나 걸음 프레임이 넘어갈 때만 보낸다.
- 모델 공간: 코스메틱 모델과 같다(발 y = 0, −Z 를 봄, x 8 중심, 16 = 1블록). `NONE` 은 모델 중심 (8,8,8) 을 엔티티 원점에 두므로 발을 땅에 두려면 중심 높이 `y = 0.5·s`.
- 승객 높이 `attach`: 탈것 종류·크기마다 다르다 — 실측 zombie 2.0125(키 1.95), frog×2.2 0.825(키 1.1), spider×1.3 0.9945(키 1.17), spider 0.765(키 0.9), phantom 0.3375(키 0.5). 표로 박지 말고 **실행 중에 잰다**: `attach = display.getY() − base.getY()`. 단 디스플레이가 탈것 위에서 한 번 이상 틱한 뒤(나이 ≥ 3틱)에만 맞다 — 생성 틱에 재면 0 이 나와 덧붙이는 부품(개구리 등불·거미 모자)이 공중에 뜬다(1차 시험 `08_d1`–`11_d4` 의 뜬 부품이 이것, 2차 `run2_04_f1` 에서 고침). 첫 3틱은 부품을 보이지 않게(scale 0) 두고 잰 뒤 켠다.
- 걸음: 기반이 0.02블록/틱 넘게 움직이면 4틱마다 프레임 아이템 교대(`_a`/`_b`), 몸 위아래 0.04.
- 피격: 보이는 바닥 몸(P — 거미·개구리)은 바닐라 빨간 피격 색이 그대로 든다. 숨긴 바닥(R — 딱정벌레)은 **아무 표시도 없다**(`run2_06_f3`, `run2_07_f4`). 시험한 10틱 빨간 발광 테두리는 스크린샷이 0.53초 뒤에 찍혀 이미 꺼져 있었다 — **미검증**. 배치 1 은 피격 시 부품을 `_hurt` 빨간 프레임으로 4틱 바꾸는 방식을 넣고 실제 클라이언트에서 확인한다(발광 테두리는 보조).
- 비행형: phantom 바닥 위 부품은 바닥을 따라 넓게 돌고 기울기(`left_rotation` 에 pitch 추가)가 먹는다 — 다만 시험 화면에는 `run2_10_g3` 가장자리에만 작게 잡혔다. 동작은 확인, 가독성(16블록 실루엣)은 배치 1 이 고정 카메라로 다시 찍는다.
- 사람형 + 부품(P): 보이는 사람형 위에 상자+등불 짐을 얹으면 몸 방향을 따라 등에 붙어 돈다(`run2_02_e2` 옆, `run2_03_e3` 뒤). 3D 털모자(머리 슬롯, §2.3)도 좀비에 그대로 맞는다(`run2_01_e1`). 화면에서는 작게 잡혔다 — 크기는 브리프 기준으로 키운다.

### 2.5 리그 비용 (측정, Paper 26.4, 4 vCPU, 시뮬레이션 거리 4)
| 상황 | 리그 작업 시간 | 부품·틱당 | 변환 갱신/틱(= 시청자당 메타데이터 패킷) | 서버 MSPT(거미 AI 포함 전체) |
|---|---|---|---|---|
| 리그 4기 · 부품 5, 거의 정지 | 11 µs/틱 | — | 0 | 4.9 |
| 리그 4기 · 부품 5, 배회 | 152 µs/틱(첫 생성 창 포함) | — | 1.0 | 2.7 |
| 리그 100기 · 부품 400, AI 켬(배회) — 생성 직후 10초 | 309 µs/틱 | 0.86 µs | 38.4 | 5.9 |
| 같은 것 — 안정 후 10초 ×2 | **100–116 µs/틱** | **0.25–0.29 µs** | 38.5–41.2 | 4.4–4.8 |
결론: 서버 비용은 무시할 수준(100기 400부품에 0.1 ms/틱 ≈ 틱 예산 50 ms 의 0.2%). 실제 비용은 시청자당 패킷 — 움직이는 리그 100기 ≈ 40 패킷/틱.
지역당 동시에 깨어 있는 몬스터는 수십 단위이므로 여유가 크다. 정지한 리그는 패킷을 보내지 않는다(변경 없을 때 건너뜀).

## 3. 공통 외형 규칙

### 3.1 지역 띠 (몬스터용 재료 언어 — `WORLD.md` §3 팔레트에서 뽑음)
몬스터 몸체는 지역 무기 배치(ART.md "지역 재료 언어")와 같은 재료로 칠한다. 같은 바닐라 몸체라도 지역이 다르면 **재료·색 온도·실루엣 모티프**가 모두 다르다.

| 띠 | 지역 | 색 온도 · 재료 (팔레트 램프) | 실루엣 모티프 (그 지역만 쓴다) |
|---|---|---|---|
| F | 속삭이는 들판 Lv1–12 | 따뜻한 금빛: 밀짚(`parch`), 가죽(`leather`), 이끼 초록(`dye_moss`), 가문비(`wood`), 싸구려 붉은 천(`hp`/`fire` 낮은 단), 풍화 구리 한 점 | 넓은 챙·풀 다발·천 매듭, 둥글고 부드러운 덩어리 |
| R | 녹슨 숲 Lv12–25 | 호박색: 녹(`rust`), 구리 4단(구리→노출→풍화→녹청 `cyan` 낮은 단), 무쇠(`steel` 어두운 단), 짙은 참나무, 호박 전구 눈 | 톱니·리벳·쇠나무 껍질 덩어리, 비대칭 기계 관절 |
| D | 유리 사구 Lv25–40 | 눈부신 밝음: 바랜 리넨(`dye_linen`), 사암·붉은 모래(`dye_ochre`), 놋쇠(`bronze`), 바다유리(`frost`·`cyan` 밝은 단), 프리즘(흰·하늘·보라 면) | 겹겹 천 감기·늘어진 끈, 각진 유리 결정 |
| T | 침묵의 설원 Lv40–55 | 차가운 흰빛·푸른 그림자: 서리(`frost`), 차가운 강철(`steel`), 남색 천(`dye_indigo`), 회색 털(`hair_grey`), 얼음 결정 | 고드름 끝·종 모양 투구·긴 털 갈기, 위로 쌓인 눈 윗선 |
| M | 잿빛 늪 Lv55–70 | 무거운 회녹: 그을음(`ash`), 불씨 균열(`fire` 밝은 단), 유황 노랑, 진흙·맹그로브 갈색, 녹청 종 파편 | 종 모양·늘어진 넝마·혹, 아래로 처진 덩어리 |
| Dp | 공허 심연 Lv70–85 | 어둠 + 두 빛: 심층암(`ink`·`steel` 어두운 단), 보라 공허(`vio`·`void` = 불협, 적만), 청록 광부 빛(`cyan` = 공명, 광부만) | 긴 촉수·구멍·자수정 결정 군집, 빛나는 균열 |
| B | 무너진 종탑 Lv85–100 | 멈춘 석양: 검은 쇠(`ink`·`steel`), 새김 금(`gold`), 교단 보라(`vio`), 종 청동(`bronze`), 녹청 종 파편 | 고딕 첨두·종·종추·찢긴 망토, 길고 날카로운 수직선 |

### 3.2 읽힘 (16블록)
- 16블록(실제 클라이언트, GUI 2, 1280×720)에서 **실루엣만으로** 종류가 구분돼야 한다. 텍스처 디테일은 3블록용, 덩어리·색 대비는 16블록용.
- 몸체 한 개에 강조색은 **하나**(눈·심·보석 중 하나). 지역 띠 바깥 색은 쓰지 않는다.
- 3D 모델은 ART.md §3 조명 규칙(윗면 밝음, 아랫면 어두움, 옆면 위 1줄 밝음·아래 1줄 어두움), 노이즈 금지, 텍셀 밀도는 바닐라 몹과 같게(1블록 = 16 텍셀).
- 머리 위 이름표(`Nameplates`, 높이 `nameplateHeight + plateLift`)를 가리지 않는다. 높은 투구·뿔은 `plateLift` 를 함께 올린다(콘텐츠 키, 각 배치 소유).

### 3.3 등급 구분 (같은 지역 안에서)
| 등급 | 규칙 |
|---|---|
| 일반 | 지역 띠 기본 재료, 강조색 없음 또는 작게. 크기 0.8–1.2 |
| 정예 | 일반과 **같은 실루엣 계열 + 한 단계 큰 덩어리 하나**(볏·망토·뿔·등 장식) + 금(`gold`) 장식 한 점(이름표의 정예 금·주황과 같은 언어). 크기 1.1–1.6 |
| 보스 | 고유 실루엣(같은 지역 일반 몹과 겹치지 않음), 크기 1.5 이상, 빛나는 강조색 한 군데(밝기 15 부품 또는 발광 텍스처), 정면·측면·후면 모두 고유 |
| 변종(09) | 원본과 **같은 모델**, 텍스처 색만 다르거나 작은 부품 하나 추가(로어의 한 가지 특징). 원본을 알아보고 "다른 놈"인 걸 알게 |
| 희귀(10, champion) | 원본 계열 실루엣 + 큰 부품 하나 + 보라(`vio`) 테 한 점(이름표 `frame_rare` 와 같은 보라) |

## 4. 공유 Java — 배치 1 소유 (다른 배치는 이 API 가 들어올 때까지 콘텐츠 연결·실제 클라이언트 검수를 기다린다)

배치 2–4 는 기다리는 동안 아트(생성기·스프라이트·모델·미리보기 시트)를 먼저 만든다. 포맷은 §2 에서 확정됐으므로 Java 없이도 팩 빌드와
미리보기가 된다. 콘텐츠 키를 넣는 것과 실제 클라이언트 검수만 API 이후다.

### 4.1 콘텐츠 스키마 (추가분만, 기존 키는 그대로)
```yaml
rusted_logger:
  equipment:
    head:  {material: paper, model: mob_body/rusted_logger_head}        # 기존 문법: 3D 머리(머리 문맥 모델)
    chest: {material: leather_chestplate, asset: mob_rusted_logger}     # 신규 asset: 장비 에셋 층(슬롯 = 키)
    legs:  {material: leather_leggings,  asset: mob_rusted_logger}
    feet:  {material: leather_boots,     asset: mob_rusted_logger}
    main_hand: {material: iron_axe, model: mob/rust_felling_axe}
cog_hound:
  equipment:
    body: {material: wolf_armor, asset: mob_cog_hound}                  # 신규 슬롯 body: wolf_body 층
rust_golem:
  body:                                                                 # 신규 섹션: 디스플레이 리그
    hide_base: true          # R = 기반 몸 숨김(setInvisible). false = P(바닐라 몸 + 부품)
    shadow: 0.7              # 숨긴 몸은 그림자가 없다 → 리그가 그린다(블록)
    plate_lift: 0.4          # 이름표를 리그 키만큼 올림(블록)
    box: 0.8                 # 실제 몸(맞는 크기·걷는 폭) 배율 = 몹 scale × box. 그림 크기는 그대로(기본 1). `tools/pack/audit_mob_size.py` 로 그림과 비교
    pitch: false             # 비행형: 부품이 기반 피치를 따른다(매·가고일·까마귀)
    squash: false            # 점액: 점프·착지 때 0.85/1.15 찌그러짐
    bob: 0.0                 # 떠 있는 몸: 위아래 흔들림 폭(블록)
    hurt: tint               # tint(기본) = 10틱 붉은 틴트(아이템 custom_model_data 색 0xFF7070, 모든 면 tintindex 0 — 숨긴 몸은 바닐라 붉은 피격 색이 없다) | none
    death: topple            # topple = 10틱 옆으로 쓰러짐 후 제거 | fade | none
    parts:
      - model: mob_body/rust_golem
        at: [0, 1.4, 0]      # [오른쪽, 모델 중심 높이(지면 기준), 앞] 블록, 기반 크기 1 기준
        scale: 1.0
        walk: [mob_body/rust_golem_a, mob_body/rust_golem_b]   # 움직이는 동안 4틱마다 교대
        attack: mob_body/rust_golem_atk                        # 공격·능력 시전 6틱
        spin: 0              # 별 부품 지속 회전(도/초, 고리·파편)
        neck: [0, 0.625, 0]  # (선택) 머리 회전축 [오른쪽, 높이, 앞]: 부품이 기반의 머리 yaw·pitch 로 이 점을 돌아간다(바닐라 머리 위 뿔·관). 없으면 몸만 따른다
        glow: 15             # (선택) 0–15: 디스플레이 밝기를 고정(빛나는 파편·고리가 밤에도 밝게)
        pulse: 0.12          # (선택) 0–0.5: 30틱 주기로 크기가 1±pulse 로 숨쉰다(중심 기준, 5틱마다 보냄)
    ambient: {particle: glow, count: 2, spread: 0.9, speed: 0.01, at: [0, 2.6, 0.2], every: 8}   # (선택) 상시 파티클. every 5–200틱, 몹마다 시차
    fx:                      # (선택) 공격·시전이 시작되는 순간 한 번 터지는 파티클(시전 중이면 cast 우선), 최소 10틱 간격
      attack: {particle: scrape, count: 18, speed: 0.35, ring: 0.5, at: [0.75, 0.25, 0.9]}   # ring 0–8 = 그 반경 원 위에서 바깥으로 퍼짐
      cast: {particle: glow, count: 20, speed: 0.25, ring: 0.6, at: [0, 1.74, 0.26]}
old_ram:
  body: {hide_base: false, vanilla_horns: false, parts: [{model: mob_body/old_ram_horns, at: [0, 1.2, 0.55]}]}
plague_toad:
  body: {hide_base: false, frog_variant: cold, parts: [{model: mob_body/plague_boils, at: [0, 0.9, -0.1]}]}
```
- `asset` 은 장비 에셋이 묶인 팩(`assets/resona/equipment/<asset>.json`)에 있을 때만 붙는다(없으면 운반체 바닐라 갑옷 — 지금 `model` 과 같은 대체 규칙).
  머리 슬롯에 `asset` 을 주지 않는다: 머리는 3D 모델이 맡는다(에셋 머리 층과 3D 머리는 한 슬롯에서 함께 그려지지 않는다, §2).
- `body.parts[].model` 이 팩에 없으면 그 몬스터는 리그 없이 바닐라 몸을 보인다(`hide_base` 무시) — 아트가 덜 들어와도 투명 몬스터가 생기지 않는다.
- 부품 없는 몸 `body: {hide_base: false, plate_lift: 0.35}` 도 받는다 — 리그 없이 이름표만 올린다(3D 투구·관이 이름표 체력바를 덮는 사람형, 예: `hushed_captain`).
  `hide_base: true` 는 부품이 있어야 한다.
- `ambient`·`fx` 의 `at` 은 부품과 같은 몸 좌표(기반 크기 1 기준, 몸 yaw 로 돈다)이고, 파티클은 데이터 없는 종류만 받으며 32블록 안 플레이어에게만 보낸다.
- `spin` 부품은 매 2틱이 아니라 `BodyMath.spinPeriod`(120° 한 걸음, 2–10틱) 간격으로 보내고, 보낸 보간 끝 시점의 각도를 실어 클라이언트 보간이 끊기지 않는다(60°/s → 10틱, 600°/s → 4틱).

### 4.2 Java 작업 목록 (배치 1)
| 파일 | 변경 |
|---|---|
| `mob/model/EquipSpec.java` | `asset` 필드 추가 |
| `mob/content/MobParser.java` | `asset` 키, `body` 슬롯(`EquipmentSlot.BODY`), `body:` 섹션 → `BodySpec` |
| `mob/model/MobDef.java` | `BodySpec body` 필드 |
| `mob/runtime/PackModels.java` | `assets/resona/equipment/*.json` 도 읽어 `hasEquipment(id)` |
| `mob/runtime/MobFactory.java` | `item()` 에 `EQUIPPABLE(slot, assetId)`, BODY 슬롯 비우기·드롭 0, 고트 뿔·개구리 변종, 생성 직후 리그 부착 |
| `mob/body/**` (신규) | `BodySpec`, `BodyParser`, `BodyRig`(몬스터 하나의 부품·상태), `BodyRigs`(1틱 작업 하나 — 회전·걸음·공격·피격·사망, 청크 언로드·사망·디스폰 정리) |
| `mob/runtime/ActiveMob.java` | `BodyRig rig` 참조 |
| `mob/runtime/MobListener.java` | 피격 → `rig.hurt()`, 사망 → `rig.die()`, 공격·능력 시전 → `rig.attack()` |
| `mob/content/MobContentValidator.java` | `asset`/`model` 이 팩 매니페스트에 없으면 경고, `body` 키 검사 |
| `plugin/src/test/java/gg/resona/mob/body/**` | 파서·변환 수학(오프셋 회전, 각도 감김, 프레임 순서) 단위 테스트 |
| `docs/modules/mob.md` §3.1 | 새 키 세 줄 |

리그 수학은 시제품(§2.4)과 `cosmetic/companion/MountController` 를 따른다: 부품 디스플레이는 기반의 승객, 엔티티 회전 0, 방향은 변환 회전(−bodyYaw)이 맡고,
오프셋은 같은 각으로 돌린다. 기반 몸 방향이 1.5° 넘게 바뀌었거나 걸음 프레임이 넘어갈 때만 변환을 다시 보낸다(보간 2–4틱).
승객 높이(`attach`)는 첫 틱에 `display.y − base.y` 로 재서 쓴다(크기·종마다 다르다).
이름표(`Nameplates`)도 승객이라 순서는 상관없지만 리그 키가 이름표를 덮지 않게 `plate_lift` 를 `ActiveMob.plateLift` 에 더한다.
탈것·승객 몬스터(`mount`/`passengers`)에도 리그가 붙는다 — 탈것의 승객 높이를 쓰는 리그는 탑승자 승객이 늘어도 영향이 없다(디스플레이 승객은 탑승 순서 밖).
순간이동은 거리와 상관없이 승객 파트의 회전을 도착 방향으로 바꾼다. 리그가 `teleported`와 매 틱 `straighten`으로 0으로 되돌린다(안 하면 몸 전체가 비스듬히 틀어진다).

### 4.3 기다리는 배치가 미리 할 수 있는 것
생성기, 스프라이트·모델·텍스처, `resourcepack/{items,equipment}/mob_bodies_<n>.yml`, 미리보기 시트, `build.py --strict`.
API 가 들어오면: 콘텐츠 키 → jar + 팩 짝 빌드 → `--deploy-plugin` 실제 클라이언트 검수.

### 4.4 성능 예산
§2.4 측정값 기준. 리그 몬스터는 깨어 있는 몬스터만 계산(MobBrain 의 깨움과 같은 기준 — 플레이어 근처). 부품 수 상한: 일반 1–2, 정예 3, 보스 5. 한 번에 하나만 나오는 보스는 `body.solo: true` 로 10개까지.

### 4.5 기반 엔티티 교체 (swap) — 승인·구현 완료 (2026-12-19)
약탈자 계열(vindicator·evoker·illusioner)과 마녀는 **장비 에셋 층을 그리지 않는다**(§2.1). 원본 몸을 입히는 길은 둘이다.
1. **swap(권장)**: 콘텐츠 `entity` 를 사람형 렌더러로 바꾸고 S 를 입힌다 — 근접(vindicator) → `piglin_brute`(공격 시 도끼 드는 팔 자세가 같다),
   시전자(evoker·illusioner·witch) → `zombie_villager`(같은 주민형 몸 비례, 공격 시 두 팔을 앞으로 = 시전 자세, 장비 층 + 머리 층 + 손을 모두 그린다).
   바뀌는 것: 히트박스(거의 같음), 바닐라 목표(피글린 브루트의 바닐라 공격, 좀비 주민의 주민 공격 — 둘 다 플레이어를 노리므로 MobBrain 과 충돌 없음을 실전 검수로 확인),
   소리(콘텐츠 `sounds`/`silent` 로 맞춤), 소환사의 바닐라 주문(evoker 의 송곳니·벡스는 사라진다 — 플러그인 능력이 대신하는지 확인).
   대상 15종: `field_bandit`, `bandit_captain`, `bandit_king_bran`, `bandit_duelist`, `mirror_queen_isera`, `mire_witch`, `bog_matron_hessa`,
   `abyss_priest`, `abyss_hierarch`, `hush_zealot`, `zealot_flagellant`, `rare_bell_thief`, `hush_cantor`, `grand_cantor`, `archbishop_serban`.
   swap 하는 배치는 그 몬스터의 `entity` 키도 소유하고, 실전 검수(어그로·평타·능력 하나·사망)를 스크린숏과 함께 남긴다.
2. **대안(H+P)**: 바닐라 몸 유지 + 3D 머리(어깨까지 덮는 큰 두건·관) + 손 모델(약탈자는 교전 중에만 보임) + 몸 앞뒤를 덮는 망토·튜닉 부품(P).
   교전 중 들린 팔이 망토 부품 앞으로 나온다(소매 달린 망토처럼 읽히게 부품 앞판에 팔 구멍 그림자). 바닐라 회색 피부 손·얼굴 일부가 남는다.
`field_bandit_archer`·`hush_crossbowman`(pillager)은 석궁 조준 자세가 필요해 swap 하지 않고 H+P 로 간다.

### 4.6 중간 프레임 · 몸 전체 움직임 · 발광 (2026-12-24)
- **프레임 순서(`BodyFrames`).** 팩에 `<프레임>_in`(쉬는 자세와의 중간)과 `<공격>_wind`(준비)가 있으면 끼워 넣는다. 걷기는 a → a_in → 쉼 →
  b_in → b → … 로 돌고, 없으면 원래 프레임만 쓴다. 중간 프레임은 `tools/pack/art/mob_finish.py` 가 만든다(`mob_remake.md` §9).
- **몸 전체 움직임(`BodyPose`).** 방식(`move:`)마다 기울기·위아래 흔들림·늘었다 줄기·방향 전환 시 몸 숙임을 리그 전체에 더한다.
- **발광.** `MobService.glow(entity, color)` 만 쓴다. `Entity.setGlowing` 은 보이지 않는 운반체의 바닐라 모양을 비춘다.
- **비용(소프트웨어 렌더링 클라이언트, 0/16/40마리).** 이전 13/12/11 fps · 서버 틱 평균 5.0→5.7ms, 지금 16/14/11–13 fps · 4.3→4.8ms
  (지금 쪽은 40마리가 모두 깨어 돌아다니는 상태).

## 5. 몬스터별 외형 브리프

기법 약어(§2): **S** 껍질(장비 에셋 층 + 3D 머리), **H** 머리·손(3D 머리 + 손 모델), **W** 늑대 몸 층(`wolf_body`), **R** 디스플레이 리그(몸 숨김 + 부품·프레임),
**P** 바닐라 몸 + 디스플레이 부품, **swap→X** 기반 엔티티를 X 로 바꿔 S 를 쓰는 안(§4.5 — 승인·구현 완료).
에셋 이름: 장비 에셋 `resona:mob_<id>`(콘텐츠 `asset: mob_<id>`), 3D 모델 `resona:mob_body/<이름>`, 손 모델 `resona:mob/<이름>`(기존 mob/* 와 같은 폴더).
프레임 접미사: `_a`/`_b` 걸음 교대, `_atk` 공격, `_up`/`_down` 날갯짓, `_perch` 앉음. 크기는 현재 콘텐츠 `scale` 그대로(리그는 기반 크기를 따라 커진다).

### 5.1 속삭이는 들판 (띠 F) — 배치 1
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `echo_rat` | silverfish · 일반 · 1.7 | R | 통통한 들쥐(몸 1.1블록). 크고 둥근 귀 두 개(소리 듣는 쥐 = 메아리) + 몸 뒤에서 위로 S자로 감긴 긴 꼬리가 실루엣의 핵심. 털 밀짚 갈색 2톤(`leather`·`parch`), 크림 배, 흰 앞니 2px, 귀 안 분홍, 귀 테에 옅은 하늘 1줄(바람). 프레임 a/b 꼬리 반대 흔들림, atk 앞발 들고 이빨 | `mob_body/echo_rat{,_a,_b,_atk}` |
| `echo_rat_white` (09) | silverfish · 정예 · 1.87 | R (원본 모델) | 같은 모델, 눈 같은 흰 털 + 붉은 눈 + 귀에 꽂힌 밀 이삭 하나(방앗간 고드가 안 잡는 쥐) | `mob_body/echo_rat_white{,_a,_b,_atk}` |
| `field_bandit` | vindicator · 일반 | swap→piglin_brute + S (대안 H+P) | 기운 갈색 누빈 조끼(`leather` 2톤), 바랜 붉은 목도리 매듭 — 꼬리 둘이 등 뒤로(들판 도적 공통 표식), 흙 묻은 회갈 바지, 감발. 3D 머리 = 두건 + 코 가리개 천(눈만), 붉은 매듭 끝이 머리 뒤로. 손 기존 `mob/bandit_dagger` | `mob_field_bandit`, `mob_body/field_bandit_head` |
| `field_bandit_archer` | pillager · 일반 | H + P | 같은 붉은 목도리 + 챙 14px 넓은 짚모자(근접 도적과 16블록 구분), P = 등 볼트 묶음 화살통(천 덮개) + 몸 앞을 덮는 가죽 망토 부품. 석궁은 바닐라 유지(약탈자 조준 자세가 석궁 모델을 쓴다) | `mob_body/bandit_archer_hat`, `mob_body/bandit_quiver`, `mob_body/bandit_cape` |
| `bandit_duelist` (09) | vindicator · 정예 · 1.1 | 도적과 같음 | 왼쪽 소매가 비어 묶임 + 흰 결투 셔츠 + 붉은 목도리, 3D 머리 = 납작 모자 + 얼굴 사선 흉터 | `mob_bandit_duelist`, `mob_body/bandit_duelist_head` |
| `breeze_hawk` | phantom · 일반 · 0.7 | R (+피치) | 들판 매: 밀짚색 등, 크림 배, 첫째깃 사이 빈칸 3개(바람이 지나며 휘파람 — 실루엣 핵심), 부채 꼬리. 프레임 glide / `_up` / `_down`(4틱 교대), `_dive`(피치 < −30°에서 날개 접음) | `mob_body/breeze_hawk{,_up,_down,_dive}` |
| `song_boar` | hoglin · 일반 | R | 낮고 긴 몸(1.4×0.9블록), 뻣뻣한 갈색 털 2톤, 등 갈기에 서 있는 마른 갈대 다발(들판 모티프), 구멍 3개 뚫린 짧은 피리 모양 엄니(콧김이 운다). 프레임 a/b, atk 머리 숙임 | `mob_body/song_boar{,_a,_b,_atk}` |
| `song_boar_gilded` (09) | hoglin · 정예 · 1.15 | R (원본 모델) | 갈기 해 질 녘 밀 색(`gold` 낮은 단) + 엄니 금테 | `mob_body/song_boar_gilded{,_a,_b,_atk}` |
| `rare_reed_king` (10) | hoglin · 희귀 · 1.9 | R (멧돼지 계열) | 등에 갈대밭이 자란 덩어리(갈대 6–8대, 키 큰 실루엣) + 흰 센털 얼굴 + 엄니에 보라 끈 매듭 | `mob_body/reed_king{,_a,_b,_atk}` |
| `reed_wisp` | allay · 일반 · 1.2 | R (흔들림, 심 밝기 15) | 묶인 갈대 피리 5대(길이 다름)가 떠 있고 피리 구멍마다 옅은 노랑 번개빛, 아래로 풀린 갈대 잎 꼬리 2가닥. 사람 모양 없음(알레이 몸 숨김). 프레임 `_b` 꼬리, `_cast` 번개 심 밝게 | `mob_body/reed_wisp{,_b,_cast}` |
| `scarecrow_sentinel` | zombie · 일반 | S + P | 삼베 자루 몸(`parch` 2톤 + 굵은 바늘땀), 소매·바짓단 끝 노란 짚 술, 기운 갈색 조끼. 3D 머리 = 삼베 자루 얼굴(X 단추 눈, 꿰맨 입) + 처진 넓은 짚모자(챙 16px) + 까마귀 깃 하나. P = 어깨를 가로지르는 가문비 장대(양 끝 짚 다발) — 16블록에서 십자 실루엣. 손 = 새 갈퀴 | `mob_scarecrow`, `mob_body/scarecrow_head`, `mob_body/scarecrow_pole`, `mob/scarecrow_pitchfork` |
| `bandit_captain` | vindicator · 정예 · 1.15 | swap→piglin_brute + S (대안 H+P) | 도적 계열 + 큰 덩어리 = 어깨 늑대가죽 망토(`wings` 층, 회갈 털), 가죽 흉갑 금 단추 한 줄(정예 금), 3D 머리 = 깃털 꽂은 챙 모자 + 코 가리개, 목에 뼈 호루라기 | `mob_bandit_captain`, `mob_body/bandit_captain_head` |
| `old_ram` | goat · 정예 · 1.4 | P (바닐라 뿔 끔) | 염소 몸 위 두꺼운 크림 양털 덩어리(등·목, 2×2 곱슬 볼록 — 들판 숫양 석상과 같은 언어), 크게 말린 상아색 숫양 뿔 한 쌍, 왼쪽 뿔에 깊은 금 + 금 틈에 박힌 작은 풍경 하나(강조, 금). 바닐라 뿔은 `Goat#setLeftHorn/RightHorn(false)` | `mob_body/old_ram_fleece`, `mob_body/old_ram_horns` |
| `bandit_king_bran` | vindicator · 보스 · 1.5 | swap→piglin_brute + S + P (대안 H+P) | 항구 짐꾼 체형: 맨팔에 감은 하역 밧줄, 가죽 멜빵, 붉은 허리띠. P = 등에 진 지게틀(훔친 상자 하나 + 붉은 깃발 천 — 16블록 보스 실루엣, 강조색). 3D 머리 = 부러진 코 + 붉은 두건 + 짧은 수염(다른 도적과 달리 얼굴을 드러냄). 손 기존 `mob/bran_cleaver` | `mob_bandit_king_bran`, `mob_body/bran_head`, `mob_body/bran_frame` |

### 5.2 녹슨 숲 (띠 R) — 배치 1
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `rust_golem` | iron_golem · 일반 · 0.75 | R | 쇠나무 고목으로 위장하는 골렘: 굽은 몸통 = 쇠나무 줄기(무쇠 껍질 홈 + 주황 녹 번짐), 어깨에서 잘린 가지 둘, 땅까지 닿는 뿌리 팔(골렘 문법을 나무로), 가슴 틈 호박 전구 눈 하나(강조). 프레임 a/b, atk 양팔 들기 | `mob_body/rust_golem{,_a,_b,_atk}` |
| `cog_spider` | spider · 일반 | R | 몸 = 노출 구리 시계 케이스(뚜껑 이음매 리벳), 등 위 톱니 2개(16블록 실루엣), 다리 8 = 가는 무쇠 막대 + 구리 관절 구, 호박 전구 눈 4. 털 없음. 프레임 a/b, atk 앞다리 들기 | `mob_body/cog_spider{,_a,_b,_atk}` |
| `rare_saw_mother` (10) | spider · 희귀 · 1.8 | R (톱니 거미 계열) | 다리 8개가 전부 벌목 톱날(다리 윤곽이 톱니), 등에 매달린 새끼 톱니 거미 3, 보라 테 한 점 | `mob_body/saw_mother{,_a,_b,_atk}` |
| `rust_ooze` | slime · 일반 | R (찌그러짐) | 반투명 주황 녹물 덩어리 안에 떠 있는 녹슨 못·볼트·작은 톱니(불투명 심 2–3px), 바닥에 흘러내린 녹 띠. 슬라임 크기 1–4 는 기본 크기에 곱함. 점프·착지 때 변환 0.85/1.15 | `mob_body/rust_ooze` |
| `rust_ooze_verdigris` (09) | slime · 정예 · 1.0 | R (원본 모델) | 녹청 반투명 + 심이 구리 동전 | `mob_body/rust_ooze_verdigris` |
| `rusted_logger` | zombie · 일반 | S | 녹 얼룩 캔버스 작업복 + 한쪽 어깨·팔을 덮어 올라온 쇠나무 껍질 딱지(무쇠 홈 + 주황 녹 — 숲이 사람을 먹는 중), 가죽 장갑. 3D 머리 = 털 귀덮개 벌목 모자, 얼굴 반쪽이 쇠껍질, 틈에 호박 눈. 손 = 새 외날 도끼(조장 대도끼와 구분) | `mob_rusted_logger`, `mob_body/rusted_logger_head`, `mob/rust_felling_axe` |
| `logger_veteran` (09) | zombie · 정예 · 1.1 | S (벌목꾼 계열) | 같은 작업복 + 녹청 번짐 + 가슴 놋쇠 명찰(근속 20년), 쇠껍질이 얼굴 전부를 덮음 | `mob_logger_veteran`, `mob_body/logger_veteran_head` |
| `logger_foreman` | zombie · 정예 · 1.3 | S | 벌목꾼 계열 + 큰 덩어리 = 가죽 앞치마 위 철판 가슴막이(구리 리벳) + 어깨에 걸친 쇠사슬 두 줄, 품에 장부. 3D 머리 = 챙 넓은 단단한 모자 + 모자 앞 구리 등불(호박빛 강조) + 금 띠. 손 기존 `mob/rust_greataxe` | `mob_logger_foreman`, `mob_body/logger_foreman_head` |
| `clockwork_beetle` | endermite · 일반 · 2.6 | R | 녹슨 구리 등딱지 두 장(가운데 이음매), 등에 꽂힌 큰 태엽 열쇠(변환 회전 보간), 짧은 무쇠 다리 6, 붉은 주황 눈. 코스메틱 펫 `pet/clockwork_beetle`(밝은 놋쇠·둥근 비례)과 녹·각진 비례·태엽 열쇠로 구분 | `mob_body/clockwork_beetle{,_a,_b}`, `mob_body/clockwork_key` |
| `cog_hound` | wolf · 일반 | W | 늑대 몸 위 `wolf_body` 층 = 녹슨 가죽 작업 덮개(어깨 망토 + 쇠 징 목걸이 + 등 녹 얼룩) | `mob_cog_hound` |
| `cog_hound_soot` (09) | wolf · 정예 · 1.05 | W | 같은 덮개 + 그을음 검정 얼룩 | `mob_cog_hound_soot` |
| `rust_sentry` | skeleton · 일반 | S | 녹슨 사슬·풍화 구리 미늘 조끼, 팔·다리는 뼈가 보이게 비움(해골 정체 유지). 3D 머리 = 톱니 챙 투구(`rust_cog_helm`, 챙 톱니 8 — 16블록 실루엣) + 작은 망루 깃발. 활 = 새 쇠나무 장궁 | `mob_rust_sentry`, `mob_body/rust_cog_helm`, `mob/rust_longbow` |
| `scrap_colossus` | iron_golem · 정예 · 1.25 | R | 쓰러진 골렘 셋이 엉겨 붙은 비대칭 몸: 오른팔 굵은 쇠나무 골렘 팔, 왼팔 가는 기계 팔 + 집게, 가슴에 박힌 두 번째 얼굴(호박 전구), 어깨 위 세 번째 머리 잔해, 금 리벳 띠 한 점. 프레임 a/b, atk 내려찍기 | `mob_body/scrap_colossus{,_a,_b,_atk}` |
| `cog_queen_clocara` | spider · 보스 · 3.0 | R (다부품) | 톱니 거미 언어의 여왕: 몸통 뒤 구리 격자 알바구니 안 톱니바퀴 알 6(호박 전구 심 = 강조), 머리 위 왕관처럼 솟은 반쪽 톱니 고리, 다리 끝 톱날. 부품: 몸(a/b/atk), 알바구니(소환 때 흔들림), 왕관 톱니(느린 회전) | `mob_body/clocara{,_a,_b,_atk}`, `mob_body/clocara_sac`, `mob_body/clocara_gear` |

### 5.3 유리 사구 (띠 D) — 배치 2
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `prism_scorpion` | spider · 일반 · 1.15 | R | 사암색 마디 등딱지(붉은 사암 그림자) 위 프리즘 결정 3(흰·하늘·보라 면), 높이 휘어 올린 꼬리 5마디 + 유리 결정 독침(거미와 완전히 다른 실루엣), 큰 집게 둘. 프레임 a/b, atk 꼬리 앞으로 | `mob_body/prism_scorpion{,_a,_b,_atk}` |
| `prism_scorpion_dusk` (09) | spider · 정예 · 1.32 | R (원본 모델) | 붉은 모래 등딱지 + 주황·붉은 면 결정 | `mob_body/prism_scorpion_dusk{,_a,_b,_atk}` |
| `prism_matriarch` | spider · 정예 · 2.1 | R | 같은 계열 + 등의 결정 7개 군집이 왕관 실루엣, 꼬리 끝 두 갈래 결정, 집게 금테 | `mob_body/prism_matriarch{,_a,_b,_atk}` |
| `glass_wraith` | vex · 일반 · 1.3 | R (흔들림) | 반투명 하늘 유리로 굳은 사람 상반신(팔 없음), 아래는 깨진 유리 조각 꼬리 3, 얼굴 자리 금 간 판유리 속 어두운 사람 윤곽(갇힌 사람). 벡스 날개 없음. 프레임 `_b`, `_atk` | `mob_body/glass_wraith{,_b,_atk}` |
| `wraith_lord` | vex · 정예 · 2.0 | R | 유리 계열 + 어깨 뒤 부채꼴 거울 조각 망토(5조각), 얼굴 판 금테, 주위를 도는 유리 조각 2(별 부품) | `mob_body/wraith_lord{,_b,_atk}`, `mob_body/wraith_shard` |
| `dune_ghoul` | zombie · 일반 | S | 바랜 리넨 붕대(`dye_linen` 2톤, 사선 감김), 어깨·등 사암 딱지 + 녹아 붙은 유리 조각 2(하늘 반짝임), 맨발 감발. 3D 머리 = 얼굴까지 감은 모래 두건(`sand_wrap_hood`), 눈 틈 옅은 청록 빛. 왼손 = 빈 물통 | `mob_dune_ghoul`, `mob_body/sand_wrap_hood`, `mob/empty_waterskin` |
| `dune_ghoul_waterbearer` (09) | zombie · 정예 · 1.1 | S + P | 같은 껍질 + P = 어깨 물지게(장대 + 양 끝 새는 물통) | `mob_dune_ghoul`(공유), `mob_body/waterbearer_yoke` |
| `rare_salt_widow` (10) | husk · 희귀 · 1.3 | S | 소금 결정이 굳은 상복 드레스(흰·회백 결정 덩어리, 틈으로 검은 천), 3D 머리 = 결정 맺힌 레이스 면사포(어깨까지) + 보라 리본 | `mob_salt_widow`, `mob_body/salt_widow_veil` |
| `sand_breeze` | breeze · 일반 | R (회전) | 사암색 모래 띠 고리 3겹이 서로 반대로 회전(고리마다 별 부품, 변환 회전 보간), 가운데 떠 있는 금 간 웃는 놋쇠 축제 가면, 아래 모래 꼬리 | `mob_body/sand_breeze_mask`, `mob_body/sand_breeze_ring_{0,1,2}` |
| `glass_jackal` | wolf · 일반 · 0.9 | W | `wolf_body` 층 = 모래색 털 + 등줄기 유리 가루 가시 줄(하늘·흰 점), 검은 귀 끝. 마른 비례는 크기 0.9 로 | `mob_glass_jackal` |
| `glass_jackal_spotted` (09) | wolf · 정예 · 0.9 | W | 같은 층 + 갈색 점박이 | `mob_glass_jackal_spotted` |
| `dune_sniper` | skeleton · 일반 | S | 모래색 위장 넝마(늘어진 천 띠, 가장자리 들쭉날쭉), 팔은 붕대로 반만. 3D 머리 = 두건 + 놋쇠 테 유리 고글 두 알(하늘 반사 = 강조). 손 기존 `mob/glass_bow` | `mob_dune_sniper`, `mob_body/dune_sniper_head` |
| `sand_burrower` | silverfish · 일반 · 2.6 | R | 마디 7개 몸(사암 → 붉은 사암 배), 둥근 입 둘레 유리 이빨 고리(정면에서 별 모양), 몸 아래 1/3 은 모래색으로 묻힌 듯. 프레임 a/b S자, atk 입 벌림 | `mob_body/sand_burrower{,_a,_b,_atk}` |
| `mirror_queen_isera` | evoker · 보스 · 1.6 | swap→zombie_villager(몸 숨김) + S + P (대안 H+P) | 영주 딸: 사암·흰 비단 드레스(다리 층을 넓은 치마 무늬로), 가슴 금 상감, `wings` 층 = 등 뒤로 펼친 거울 조각 망토(프리즘 면). 3D 머리 = 깨진 거울 조각 왕관(높이 8px, 결정 5) + 얼굴 반쪽을 덮은 금 간 거울 가면. 손 = 거울 홀(끝 프리즘). 강조: 왕관 프리즘 | `mob_isera`, `mob_body/isera_head`, `mob/isera_scepter` |

### 5.4 침묵의 설원 (띠 T) — 배치 2
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `frost_wolf` | wolf · 일반 · 1.1 | W | `wolf_body` 층 = 서리 낀 회백 털 망토(목에서 어깨까지 긴 갈기 = 눈 윗선), 입가 얼음 수염 | `mob_frost_wolf` |
| `frost_wolf_black` (09) | wolf · 정예 · 1.21 | W | 검은 털 + 서리 테 | `mob_frost_wolf_black` |
| `pack_alpha` | wolf · 정예 · 1.6 | W + P | 서리 늑대 층 + P = 찢긴 귀 덮개 + 덫 쇠사슬 목걸이(금 고리 한 점) | `mob_pack_alpha`, `mob_body/pack_alpha_collar` |
| `hushed_knight` | skeleton · 일반 | S | 서리 낀 차가운 강철 판금(`steel` + `frost` 테), 가슴 문장 자리를 긁어 지운 사선 3줄(로어), 남색 허리 천. 3D 머리 = 종 모양 닫힌 투구(종 입술이 목 가리개, 좁은 눈 틈 — 종지기 기사단 모티프). 지금의 바닐라 철 갑옷을 대체. 손 기존 `mob/hushed_blade` | `mob_hushed_knight`, `mob_body/hushed_knight_helm` |
| `hushed_captain` | skeleton · 정예 · 1.25 | S | 같은 계열 + 투구 위 얼어붙은 말총 볏(뒤로 길게) + `wings` 층 남색 털 망토, 가슴 금 종 상감. 손 기존 `mob/hushed_greatsword` | `mob_hushed_captain`, `mob_body/hushed_captain_helm` |
| `silent_king_orvin` | skeleton · 보스 · 1.9 | S + P | 어두운 왕의 강철 + 어깨에서 자라 오른 비대칭 얼음 결정 무리(P, 크게 — 16블록 보스 실루엣), `wings` 층 찢긴 보라 왕실 망토(밑단 서리), 3D 머리 = 얼음 결정이 왕관처럼 솟은 투구 + 눈 틈 푸른 빛. 손 기존 `mob/orvin_blade` | `mob_orvin`, `mob_body/orvin_helm`, `mob_body/orvin_ice` |
| `snow_stalker` | polar_bear · 일반 | P | 북극곰 몸 + 엉덩이에 붙은 두 번째 얼굴 가면(눈 덮인 나무껍질 가면 — 어느 쪽이 머리인지 헷갈림 = 발자국 두 줄 로어) + 등 위 회색 긴 털 갈기 | `mob_body/snow_stalker_mask`, `mob_body/snow_stalker_mane` |
| `snow_stalker_elder` (09) | polar_bear · 정예 · 1.2 | P | 같은 부품 + 주둥이 흰 센털 덮개 | `mob_body/stalker_elder_muzzle` |
| `frozen_chorister` | zombie_villager · 일반 | S | 남색 오라클 가운 + 흰 중백의(서리 굳은 주름), 밑단 고드름. 3D 머리 = 입을 벌린 채 언 얼굴 + 오라클 모자, 입 안 얼음 결정(노래가 얼어붙음). 손 = 얼어붙은 악보 책 | `mob_frozen_chorister`, `mob_body/chorister_head`, `mob/frozen_hymnal` |
| `frosthorn_goat` | goat · 일반 · 1.3 | P (바닐라 뿔 끔) | 위로 곧게 뻗은 얼음 뿔 한 쌍(고드름 3단, 끝 투명 하늘) + 턱 얼음 수염 | `mob_body/frosthorn_horns` |
| `frosthorn_goat_screamer` (09) | goat · 정예 · 1.37 | P | 같은 뿔 + 부푼 목 주머니 부품 | `mob_body/screamer_throat` |
| `rare_old_horn` (10) | goat · 희귀 · 1.9 | P | 한쪽만 거대하게 휜 회색 돌 뿔, 반대쪽은 부러진 밑동, 흰 긴 수염, 등에 낡은 기사단 깃발 조각(보라 테) | `mob_body/old_horn_horn`, `mob_body/old_horn_banner` |
| `rime_wing` | phantom · 일반 · 1.2 | R (+피치) | 흰 반투명 천 같은 날개(가장자리가 눈송이처럼 흩어지는 계단), 몸통 대신 서리 결정 심(차가운 밝기). 매(깃털)·가고일(돌)과 재질이 다름. 프레임 `_up`/`_down` | `mob_body/rime_wing{,_up,_down}` |
| `frostbitten_pilgrim` | zombie · 일반 | S | 무거운 회남색 순례 망토(어깨에 눈), 목에 들꽃 순례단 표식(바랜 노랑 꽃 1px — 유일한 따뜻한 색 = 강조), 감발. 3D 머리 = 털 안감 두건 + 챙 고드름(`frost_pilgrim_hood`). 손 = 작은 종 달린 순례 지팡이 | `mob_frostbitten_pilgrim`, `mob_body/frost_pilgrim_hood`, `mob/pilgrim_staff` |

### 5.5 잿빛 늪 (띠 M) — 배치 3
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `ash_bogkeeper` | drowned · 일반 | S | 젖은 재색 넝마(아래로 처진 너덜 끝), 허리에 감은 맹그로브 뿌리, 가슴 틈 불씨 균열. 3D 머리 = 녹청 종 파편을 투구처럼 쓴 머리(입술에 연잎). 손 = 갈고리 장대 | `mob_ash_bogkeeper`, `mob_body/bogkeeper_helm`, `mob/bog_hook` |
| `mire_hunter` | drowned · 정예 · 1.3 | S | 늪지기 계열 + `wings` 층 왜가리 깃 망토(회흑 깃) + 맹그로브 뿌리 가면, 금 귀고리 한 점. 손 기존 `mob/ash_harpoon` | `mob_mire_hunter`, `mob_body/mire_hunter_head` |
| `plague_toad` | frog · 일반 · 2.2 | P | 개구리 몸 + 등 위 회녹 혹 덩어리 부품(유황 노랑 고름 점 3). 개구리 변종은 `cold` 고정(콘텐츠 `frog_variant` 키 — §4.2) | `mob_body/plague_boils` |
| `plague_toad_pale` (09) | frog · 정예 · 2.31 | P | 같은 혹(연하게) + 변종 `temperate`(흰 배) | `mob_body/plague_boils_pale` |
| `toad_mother` | frog · 정예 · 3.3 | P | 큰 혹 + 등에 매달린 반투명 녹색 알 덩어리 + 부푼 울음주머니(정예 덩어리) | `mob_body/toad_mother_eggs`, `mob_body/toad_mother_sac` |
| `rare_toad_king` (10) | frog · 희귀 · 3.4 | P | 연잎 왕관 + 갈대 수염 + 보라 띠 | `mob_body/toad_king_crown` |
| `ember_ooze` | magma_cube · 일반 | R (찌그러짐) | 검은 종 기름 덩어리(윤기 하이라이트 1줄), 속에서 비치는 불씨 균열(밝은 주황 + 디스플레이 밝기 블록광 15), 연기는 콘텐츠 aura | `mob_body/ember_ooze` |
| `ember_ooze_swollen` (09) | magma_cube · 정예 · 1.0 | R | 같은 모델을 1.3배 부풀림 + 균열 넓게 | `mob_body/ember_ooze_swollen` |
| `mire_witch` | witch · 일반 | swap→zombie_villager + S (대안 P) | 이끼·진흙 물든 누더기 앞치마 드레스, 허리에 약병 4, 3D 머리 = 처진 버섯 갓 모자(버섯불 주황 점) + 긴 회색 머리채. 손 = 김 나는 약사발. 바닐라 마녀 모자·코 없음 | `mob_mire_witch`, `mob_body/mire_witch_head`, `mob/hex_bowl` |
| `ash_bellringer` | zombie · 일반 | S | 그을린 검은 종지기 로브(소매 끝 불씨 균열), 굵은 밧줄 허리. 3D 머리 = 종 모양 그을음 두건(`soot_bell_hood` — 종 입술이 어깨까지, 눈 틈 불씨). 손 기존 `mob/bell_clapper` | `mob_ash_bellringer`, `mob_body/soot_bell_hood` |
| `ash_crow` | parrot · 일반 · 1.5 | R (+피치) | 재로 된 깃(회흑 + 깃 끝 회백 계단 = 흩날리는 재), 굵은 흑암 부리, 불씨 눈. 프레임 `_perch`/`_up`/`_down` | `mob_body/ash_crow{,_perch,_up,_down}` |
| `ash_crow_scarlet` (09) | parrot · 정예 · 1.65 | R (원본 모델) | 붉은 머리깃 | `mob_body/ash_crow_scarlet{,_perch,_up,_down}` |
| `bog_leech` | silverfish · 일반 · 2.0 | R | 납작한 마디 몸(회녹 → 진흙 갈색 배), 앞뒤 빨판(앞 빨판 이빨 고리), 등 유황 노랑 줄 2. 프레임 a/b 자벌레식 수축·늘임 | `mob_body/bog_leech{,_a,_b}` |
| `bog_matron_hessa` | witch · 보스 · 1.7 | swap→zombie_villager + S + P (대안 P) | 산파: 재 묻은 흰 앞치마(붉은 갈색 얼룩) + 검은 숄, P = 등에 진 큰 약초 바구니(말린 약초·병·작은 종 — 16블록 보스 실루엣), 3D 머리 = 머리에 감은 숄 + 늙은 얼굴 + 불씨 눈. 손 = 쇠 국자(끝 불씨) | `mob_hessa`, `mob_body/hessa_head`, `mob_body/hessa_basket`, `mob/hessa_ladle` |

### 5.6 공허 심연 (띠 Dp) — 배치 3
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `hollow_tendril` | enderman · 일반 | R | 멀리선 사람: 가늘고 긴 회흑 인영(심층암 결), 어깨에서 땅까지 닿는 촉수 팔 2(끝 갈라짐), 얼굴 대신 구멍(보라 테 + 검은 심). 엔더맨과 얼굴 구멍·촉수 끝으로 구분. 프레임 a/b, atk | `mob_body/hollow_tendril{,_a,_b,_atk}` |
| `tendril_mass` | enderman · 정예 · 1.6 | R | 촉수 인영 셋이 한 덩어리, 얼굴 구멍 셋이 서로 다른 쪽을 봄, 묶은 자리 작은 금 고리 | `mob_body/tendril_mass{,_a,_b,_atk}` |
| `rare_lamp_eater` (10) | enderman · 희귀 · 1.4 | R | 긴 인영 + 배 속에 삼킨 광부 등불 3개가 비침(하나만 청록, 둘은 꺼져 가는 회색), 길게 찢어진 입, 보라 테 | `mob_body/lamp_eater{,_a,_b,_atk}` |
| `abyss_priest` | evoker · 일반 | swap→zombie_villager + S (대안 H+P) | 침묵교단 심연 분파 사제복: 검은 천 + 은실 동심원 구멍 무늬, 심층암 회색 영대. 3D 머리 = 얼굴을 덮은 은실 구멍 베일 두건. 손 = 구멍 원판 향로. 종탑 교단(금·보라)과 같은 교단, 은·검정으로 분파 구분 | `mob_abyss_priest`, `mob_body/abyss_priest_head`, `mob/void_censer` |
| `abyss_hierarch` | evoker · 정예 · 1.3 | swap→zombie_villager + S (대안 H+P) | 사제 계열 + 높은 주교관형 두건(앞면 큰 구멍 문양) + `wings` 층 검은 망토 + 금 고리 한 점 | `mob_abyss_hierarch`, `mob_body/abyss_hierarch_head` |
| `hollow_crawler` | spider · 일반 · 1.3 | R | 작은 몸 + 몸의 3배 길이 심층암 다리(끝이 바닥에서 살짝 뜸 — 로어), 등에 보라 균열 하나. 톱니 거미·전갈과 비례가 다름 | `mob_body/hollow_crawler{,_a,_b,_atk}` |
| `null_ooze` | slime · 일반 | R (찌그러짐) | 반투명 회흑 겉 + 안쪽 면만 검게 불투명(속이 비쳐야 할 자리가 안 비침), 가장자리 보라 테 1px | `mob_body/null_ooze` |
| `null_ooze_clear` (09) | slime · 정예 · 1.05 | R | 맑은 회색 반투명 + 안에서 녹는 청록 광석 | `mob_body/null_ooze_clear` |
| `entranced_miner` | zombie · 일반 | S | 심층암 먼지 광부 작업복 + 무릎 덧댐 + 어깨에서 자란 자수정 결정(불협). 3D 머리 = 광부 등불 투구(`miner_lamp_helm`), 등불 유리가 자수정에 덮여 보라로 빛남. 손 = 새 금 간 곡괭이 | `mob_entranced_miner`, `mob_body/miner_lamp_helm`, `mob/miner_pick_cracked` |
| `miner_foreman_lost` (09) | zombie · 정예 · 1.1 | S (광부 계열) | 같은 작업복 + 목 호루라기 + 놋쇠 견장, 등불은 아직 청록(유일하게 안 홀린 빛) | `mob_miner_foreman_lost`, `mob_body/miner_foreman_helm` |
| `hollow_boar` | zoglin · 일반 | R | 눈 없는 회흑 멧돼지(눈 자리 매끈), 등뼈 자수정 결정 줄, 아래로 휜 엄니. 들판 멧돼지와 같은 몸 문법 · 다른 재질 | `mob_body/hollow_boar{,_a,_b,_atk}` |
| `hollow_boar_pale` (09) | zoglin · 정예 · 1.05 | R (원본 모델) | 털 빠진 흰 피부 | `mob_body/hollow_boar_pale{,_a,_b,_atk}` |
| `abyss_archer` | skeleton · 일반 | S | 갱도 버팀목 판자를 덧댄 해골(나무 판 + 쇠사슬), 3D 머리 = 광부 모자 + 눈구멍 보라 빛. 활 = 새 검은 활대 + 보라 시위 | `mob_abyss_archer`, `mob_body/abyss_archer_head`, `mob/void_bow` |
| `devourer_amur` | ravager · 보스 · 1.5 | R (다부품) | 바닥으로 오인되는 넓고 낮은 등(심층암 판 + 점적석·자수정 무리), 정면 거대한 원형 입(이빨 고리 3겹, 안쪽 보라 빛 = 강조), 굵은 앞다리 둘. 부품: 몸(a/b), 입(`_open` 은 atk) | `mob_body/amur{,_a,_b}`, `mob_body/amur_maw{,_open}` |

### 5.7 무너진 종탑 (띠 B) + 월드 보스 — 배치 4
| id | 몸체 · 등급 · 크기 | 기법 | 외형 브리프 | 에셋 |
|---|---|---|---|---|
| `hush_zealot` | vindicator · 일반 | swap→piglin_brute + S (대안 H+P) | 윤기 없는 검은 교단 로브 + 금 새김 띠 한 줄, 보라 허리띠. 3D 머리 = 입 자리에 금실 X 자가 꿰매진 검은 두건 가면(침묵). 손 기존 `mob/hush_axe` | `mob_hush_zealot`, `mob_body/zealot_hood` |
| `zealot_flagellant` (09) | vindicator · 정예 · 1.1 | 광신도 계열 | 같은 로브, 등이 찢겨 붉은 상처 줄, 손 = 새 채찍 | `mob_zealot_flagellant`, `mob/flagellant_scourge` |
| `rare_bell_thief` (10) | vindicator · 희귀 · 1.15 | swap→piglin_brute + S (대안 H+P) | 회색 도둑 망토 + 허리에 훔친 종추 3개, 3D 머리 = 얼굴 가린 회색 두건 + 보라 천 조각 | `mob_bell_thief`, `mob_body/bell_thief_hood` |
| `hush_cantor` | illusioner · 일반 | swap→zombie_villager + S (대안 H+P) | 검은 찬가 로브 + 보라 영대 + 금 종 단추, 3D 머리 = 입을 크게 벌린 금 가면(소리 없는 노래, 입 안 검정) | `mob_hush_cantor`, `mob_body/cantor_mask` |
| `grand_cantor` | illusioner · 정예 · 1.25 | 독창자와 같음 | 독창자 계열 + 높은 오라클장 관 + `wings` 층 보라 망토, 손 = 끝에 금 종 달린 지휘봉 | `mob_grand_cantor`, `mob_body/grand_cantor_head`, `mob/cantor_baton` |
| `bell_ember` | blaze · 일반 | R (흔들림 + 회전) | 깨진 종 청동 조각 하나(두꺼운 곡면 + 깨진 단면 주황 불빛, 밝기 15), 주위를 도는 작은 파편 3(별 부품), 아래 불씨 꼬리. 블레이즈 막대 없음 | `mob_body/bell_ember`, `mob_body/bell_ember_shard` |
| `bell_ember_cold` (09) | blaze · 정예 · 1.05 | R (원본 모델) | 녹청·하늘 차가운 단면 | `mob_body/bell_ember_cold`, `mob_body/bell_ember_shard_cold` |
| `hush_executioner` | piglin_brute · 일반 · 1.15 | S | 검은 가죽 처형인 조끼 + 맨팔 붕대 + 무거운 장화, 3D 머리 = 눈구멍만 있는 검은 원뿔 두건(끝이 뒤로 처짐 — 16블록 실루엣) + 두건 위 금 종 한 점. 손 기존 `mob/executioner_axe` | `mob_hush_executioner`, `mob_body/executioner_hood` |
| `belfry_gargoyle` | phantom · 일반 · 1.6 | R (+피치) | 윤기 낸 흑암 피부 + 금맥, 박쥐 날개(흑암 뼈대 + 어두운 반투명 막 — 종탑 석상과 같은 언어), 뿔 끝 금, 보라 눈. `_perch` 웅크린 석상, 날 때 `_up`/`_down` | `mob_body/gargoyle{,_perch,_up,_down}` |
| `belfry_gargoyle_moss` (09) | phantom · 정예 · 1.76 | R (원본 모델) | 날개에 창백한 이끼 반점 | `mob_body/gargoyle_moss{,_perch,_up,_down}` |
| `hush_crossbowman` | pillager · 일반 | H + P | 3D 머리 = 검은 쇠 챙 모자(케틀 햇) + 금 테, P = 등 볼트통(종이쪽 감긴 볼트) + 앞을 덮는 검은 교단 튜닉 부품. 석궁은 바닐라 유지 | `mob_body/hush_kettle_hat`, `mob_body/hush_quiver`, `mob_body/hush_tunic` |
| `hush_echo` | vex · 일반 · 1.2 | R (흔들림) | 반투명 흰 종이 띠 두루마리가 사람 입 모양 윤곽을 그리며 떠 있음(글자 없는 빈 종이), 가운데 진주빛 심. 유리 망령·눈보라 망령과 재질이 다름 | `mob_body/hush_echo{,_b}` |
| `hush_vanguard` | piglin_brute · 정예 · 1.35 | S | 설원 무음 기사와 같은 종 투구 형태를 검게 칠하고 금으로 새 맹세 문양을 새긴 판금 + `wings` 층 보라 교단 망토, 3D 머리 = 종 투구(검정 + 금 테, 볏 대신 금 종). 형태는 친척, 색은 반대(기사단에서 빼 온 기사). 손 기존 `mob/hush_halberd` | `mob_hush_vanguard`, `mob_body/vanguard_helm` |
| `archbishop_serban` | evoker · 보스 · 1.6 | swap→zombie_villager + S + P (대안 H+P) | 보라·검정 대주교 제의 + 금 자수 띠, 가슴에 지우다 만 기사단 종 문장, `wings` 층 긴 금테 망토, P = 등 뒤에 떠 있는 깨진 장미창 고리(보라·자홍 유리 + 흑암 틀, 느린 회전 — 보스 실루엣). 3D 머리 = 높은 주교관(금 종 꼭지). 손 = 종 모양 홀 | `mob_serban`, `mob_body/serban_mitre`, `mob_body/serban_rose`, `mob/serban_crozier` |
| `herald_of_silence` | iron_golem · 월드 보스 · 2.8 | R (다부품) | 부서진 종 조각을 모은 거상: 몸통 = 추 없는 거대한 종(속 빈 종 입이 배, 안은 어둠), 어깨·팔 = 녹청 산화 구리 + 종 청동 금 파편 판, 머리 = 작은 종을 거꾸로 쓴 얼굴 + 우는 흑요석 보라 눈. 부품: 몸(a/b), 팔(atk), 종 안 보라 빛(밝기 15, 실드 단계에서 밝기 변화) | `mob_body/herald{,_a,_b,_atk}`, `mob_body/herald_core` |

### 5.8 같은 바닐라 몸체 — 지역별 구분 확인
| 바닐라 몸체 | 몬스터 → 구분 열쇠(실루엣 / 재질) |
|---|---|
| zombie ×10 | 허수아비(십자 장대 + 넓은 짚모자) · 벌목꾼(귀덮개 모자 + 쇠껍질 반쪽 얼굴) · 조장(등불 모자 + 사슬) · 노장(전면 쇠껍질) · 모래 망자(얼굴 감은 두건 + 물통) · 물지게(어깨 장대) · 순례자(고드름 두건 + 지팡이) · 종지기(종 두건) · 광부(등불 투구 + 자수정 어깨) · 십장(청록 등불 + 견장) |
| skeleton ×6 | 망루지기(톱니 챙) · 매복꾼(고글 두건) · 무음 기사(종 투구) · 단장(말총 볏 + 망토) · 오르빈(얼음 왕관 + 결정 어깨) · 갱도 궁수(판자 갑옷 + 광부 모자) |
| iron_golem ×3 | 녹슨 골렘(나무 줄기) · 고철 거인(비대칭 세 몸) · 적막의 전령(종 몸통) |
| spider ×7 | 톱니 거미(시계 몸 + 톱니) · 톱날 어미 · 클로카라(알바구니 + 톱니 관) · 전갈(꼬리 + 결정) · 노을 전갈 · 전갈 여왕 · 벽거미(긴 다리) |
| wolf ×7 | 들개(녹슨 작업 덮개) · 검댕 들개 · 자칼(유리 가시) · 점박이 · 서리 늑대(서리 갈기) · 검은 서리 · 우두머리(찢긴 귀 + 쇠사슬) |
| evoker ×4 | 이세라(거울 왕관 + 거울 망토) · 심연 사제(은실 구멍 베일) · 대사제(구멍 주교관) · 세르반(금 주교관 + 장미창 고리) |
| vindicator ×7 | 도적·결투꾼(붉은 목도리 두건) · 두목(깃털 모자 + 늑대가죽) · 브란(지게틀 + 깃발) · 광신도·고행자(금실 X 가면) · 종 도둑(회색 두건 + 종추) |
| phantom ×4 | 들판 매(깃털, 빈 깃 칸) · 눈보라 망령(흰 반투명 천) · 가고일·이끼 가고일(흑암 박쥐 날개) |
| goat ×4 / frog ×4 / slime ×4 / silverfish ×4 | 뿔 모양(상아 숫양·얼음 곧은 뿔·외뿔) / 등 부품(혹·알·연잎 관) / 심(못·동전·검은 속·광석) / 몸(쥐·모래벌레·거머리) |

## 6. 배치 (지역별 4개, 파일 소유가 겹치지 않음)

변종(09)·희귀(10)는 **원본 몸체와 같은 배치**에 둔다: 변종은 원본 모델·껍질을 재사용하므로 원본 작업자가 같이 그려야 계열이 맞는다.

| 배치 | 지역 | 몬스터 id | 수 |
|---|---|---|---|
| 1 | 들판 + 녹슨 숲 (+ 공유 Java) | 01: `echo_rat` `field_bandit` `field_bandit_archer` `breeze_hawk` `song_boar` `reed_wisp` `scarecrow_sentinel` `bandit_captain` `old_ram` `bandit_king_bran` · 02: `rust_golem` `cog_spider` `rust_ooze` `rusted_logger` `clockwork_beetle` `cog_hound` `rust_sentry` `scrap_colossus` `logger_foreman` `cog_queen_clocara` · 09: `echo_rat_white` `song_boar_gilded` `bandit_duelist` `cog_hound_soot` `rust_ooze_verdigris` `logger_veteran` · 10: `rare_reed_king` `rare_saw_mother` | 28 |
| 2 | 유리 사구 + 침묵의 설원 | 03: `prism_scorpion` `glass_wraith` `dune_ghoul` `sand_breeze` `glass_jackal` `dune_sniper` `sand_burrower` `prism_matriarch` `wraith_lord` `mirror_queen_isera` · 04: `frost_wolf` `hushed_knight` `snow_stalker` `frozen_chorister` `frosthorn_goat` `rime_wing` `frostbitten_pilgrim` `hushed_captain` `pack_alpha` `silent_king_orvin` · 09: `glass_jackal_spotted` `prism_scorpion_dusk` `dune_ghoul_waterbearer` `frost_wolf_black` `frosthorn_goat_screamer` `snow_stalker_elder` · 10: `rare_salt_widow` `rare_old_horn` | 28 |
| 3 | 잿빛 늪 + 공허 심연 | 05: `ash_bogkeeper` `plague_toad` `ember_ooze` `mire_witch` `ash_bellringer` `ash_crow` `bog_leech` `toad_mother` `mire_hunter` `bog_matron_hessa` · 06: `hollow_tendril` `abyss_priest` `hollow_crawler` `null_ooze` `entranced_miner` `hollow_boar` `abyss_archer` `abyss_hierarch` `tendril_mass` `devourer_amur` · 09: `plague_toad_pale` `ash_crow_scarlet` `ember_ooze_swollen` `null_ooze_clear` `hollow_boar_pale` `miner_foreman_lost` · 10: `rare_toad_king` `rare_lamp_eater` | 28 |
| 4 | 무너진 종탑 + 월드 보스 | 07: `hush_zealot` `hush_cantor` `bell_ember` `hush_executioner` `belfry_gargoyle` `hush_crossbowman` `hush_echo` `hush_vanguard` `grand_cantor` `archbishop_serban` · 08: `herald_of_silence` · 09: `bell_ember_cold` `belfry_gargoyle_moss` `zealot_flagellant` · 10: `rare_bell_thief` | 15 |

배치 4 는 수가 적지만 월드 보스(다부품 리그)·대주교·가고일 비행 리그가 있고, swap 대상이 가장 많다(5).

### 6.1 기법별 수 (99)
| 기법 | 수 | 바닐라 몸체 |
|---|---|---|
| R (리그, 몸 숨김) | 43 | silverfish 4 · endermite 1 · spider 7 · phantom 4 · hoglin 3 · zoglin 2 · slime 4 · magma_cube 2 · iron_golem 3 · vex 3 · enderman 3 · blaze 2 · parrot 2 · allay 1 · breeze 1 · ravager 1 |
| S (사람형 몸 그대로) | 22 | zombie 10 · skeleton 6 · drowned 2 · piglin_brute 2 · husk 1 · zombie_villager 1 (이 중 3종은 + P 부품: 허수아비 장대, 물지게, 오르빈 얼음 결정) |
| swap → S | 15 | vindicator 7 → piglin_brute, evoker 4 · illusioner 2 · witch 2 → zombie_villager (완료 §6.8; 이세라는 숨긴 리그라 껍질 없이 기반만 교체) |
| P (바닐라 몸 + 부품) | 10 | goat 4 · frog 4 · polar_bear 2 |
| W (늑대 몸 층) | 7 | wolf 7 (`pack_alpha` 는 + P) |
| H + P | 2 | pillager 2 |

### 6.2 파일 소유 (배치 n = 1…4, 서로 겹치지 않음)
| 종류 | 경로 | 소유 |
|---|---|---|
| 생성기 | `tools/pack/art/mob_bodies_<n>.py` | 배치 n |
| 공용 도우미 | `tools/pack/art/mob_bodies_common.py`(3D 상자·아틀라스는 `cosmetic_models.py`, 사람형 층 칠하기는 `armor_worn.py` 문법) | 배치 1 이 **가장 먼저** 만든다. 다른 배치는 import 만, 수정 요청은 본 세션을 거친다 |
| 아이템 모델 선언 | `resourcepack/items/mob_bodies_<n>.yml` (3D 머리·리그 부품·**새 손 모델 `mob/*`** — `items/mob.yml` 은 `mob_visuals.py` 가 다시 쓰므로 넣지 않는다) | 배치 n |
| 장비 에셋 선언 | `resourcepack/equipment/mob_bodies_<n>.yml` | 배치 n |
| 스프라이트 · 모델 · 텍스처 | `resourcepack/sprites/equipment/mob_<id>{,_legs,_wings,_wolf}.yml`, `resourcepack/models/mob_body/<이름>*.json`, `resourcepack/textures/item/mob_body/<이름>.png`, 새 손 모델 `resourcepack/sprites/item/mob/<이름>.yml` | 자기 몬스터 이름만 |
| 콘텐츠 | `content/mobs/0x.yml`·`09_variants.yml`·`10_rares.yml` 의 **자기 몬스터의 `equipment:` 와 `body:` 키만**(swap 승인 시 그 몬스터의 `entity`·`sounds` 도) | 배치 n |
| 검수 | `tools/client/scripts/gen_mob_bodies_<n>.py`, `mob_bodies_<n>_g{2,3}.yml`, 결과 `resourcepack/build/screens/polish/mobs/<n>/`, 미리보기 `resourcepack/build/previews/mob_bodies/<n>/` | 배치 n |
| Java | §4.2 목록 | 배치 1 만 |
| 문서 | 이 문서의 자기 배치 표 행(완료 표시·검수 경로) | 배치 n. `docs/ART.md` 몬스터 절 갱신은 마지막 배치가 끝난 뒤 본 세션 |

09·10 파일은 다양성 확장 워크플로도 편집한다 — 키 단위로 작게 덧붙이고, 파일을 통째로 다시 쓰지 않는다.

### 6.3 순서 · 완료 기준
1. 배치 1: `mob_bodies_common.py` → Java API(§4) + 단위 테스트 → 기법별 대표 4종(`rusted_logger` S, `cog_hound` W, `rust_golem` R, `old_ram` P)을 실제 클라이언트에서 확인 → 나머지 들판·녹슨 숲.
2. 배치 2–4: 1의 공용 도우미가 들어오면 바로 아트 시작(오프라인), API 가 들어오면 콘텐츠 연결·검수.
3. 몬스터마다 완료 = (a) x8 미리보기 시트에서 정면·측면·후면·3/4, (b) 실제 클라이언트 3블록·16블록, 낮·밤(심연·늪은 안개 속), (c) 걷기·공격·피격·사망 각 한 컷(리그),
   (d) 같은 지역 다른 몹·다른 지역 같은 바닐라 몸과 나란히 한 장(§5.8 구분 확인), (e) `build.py --strict` 경고 0 + jar 짝 빌드, (f) 콘솔 경고 0.

### 6.4 배치 2 진행 (2026-12-18)
생성기 `tools/pack/art/mob_bodies_2.py`(그림 모듈 `mob_bodies_2_{heads,hands,skins,wolves,parts,rigs}.py`), 미리보기 `resourcepack/build/previews/mob_bodies/2/`
(`heads.png`·`hands.png`·`skins.png`·`coats.png`·`parts.png`·`rigs_1..5.png`·`rig_heads.png`), 실제 클라이언트 검수 `tools/client/scripts/gen_mob_bodies_2.py`
(`--rigs` → `mob_bodies_2_rigs_g2.yml`, `--rest` → `mob_bodies_2_rest_g2.yml`, 인자 없음 → 전체 `mob_bodies_2_g2.yml`), 결과 `resourcepack/build/screens/polish/mobs2/impl/{rigs,rest}/`.

| 몬스터 | 들어간 것 | 남은 것 |
|---|---|---|
| `dune_ghoul` | S `mob_dune_ghoul` + 3D 머리 `sand_wrap_hood` + 왼손 `mob/empty_waterskin` | — |
| `dune_ghoul_waterbearer` (09) | S `mob_dune_ghoul`(공유) + `sand_wrap_hood` + P `waterbearer_yoke` | — |
| `rare_salt_widow` (10) | S `mob_salt_widow` + 3D 머리 `salt_widow_veil` | — |
| `dune_sniper` | S `mob_dune_sniper` + 3D 머리 `dune_sniper_head`(활 `mob/glass_bow` 그대로) | — |
| `glass_jackal` · `glass_jackal_spotted` (09) | W `mob_glass_jackal` · `mob_glass_jackal_spotted` | — |
| `hushed_knight` | S `mob_hushed_knight` + 3D 머리 `hushed_knight_helm` | — |
| `hushed_captain` | S `mob_hushed_captain`(+ `wings` 남색 털 망토) + 3D 머리 `hushed_captain_helm` | — |
| `silent_king_orvin` | S `mob_orvin`(+ `wings` 찢긴 보라 망토) + 3D 머리 `orvin_helm` + P `orvin_ice`(오른 어깨) | — |
| `frozen_chorister` | S `mob_frozen_chorister` + 3D 머리 `chorister_head` + 왼손 `mob/frozen_hymnal` | — |
| `frostbitten_pilgrim` | S `mob_frostbitten_pilgrim` + 3D 머리 `frost_pilgrim_hood` + 오른손 `mob/pilgrim_staff` | — |
| `frost_wolf` · `frost_wolf_black` (09) | W `mob_frost_wolf` · `mob_frost_wolf_black` | — |
| `pack_alpha` | W `mob_pack_alpha`(찢긴 오른 귀) + P `pack_alpha_collar` + `neck` 부품 `pack_alpha_ears`(정수리 남색 끈, 왼쪽 귀 강철 귀덮개, 잘린 오른 귀 자리의 꿰맨 가죽 덧댐과 찢겨 늘어진 자락 — 머리 회전축 = 머리 중심 [0, 0.656, 0.4375]) | — |
| `prism_scorpion` · `prism_scorpion_dusk` (09) | R `mob_body/prism_scorpion{,_a,_b,_atk}` · `prism_scorpion_dusk{…}` (같은 모양, 붉은 모래 등딱지 + 주황·빨강 결정). 기반 단위로 그려 부품 `scale` 1.0 — 리그가 콘텐츠 크기(1.15 / 1.32)를 곱한다 | — |
| `prism_matriarch` | R `mob_body/prism_matriarch{,_a,_b,_atk}`: 같은 전갈을 1.3배(`Scaled` k=1.3, z 기준 −17)로 그려 텍셀이 많다. 결정 7개 왕관 군집, 두 갈래 유리 독침, 집게 금테(정예 금 한 점). 부품 `scale` 1.3/2.1 = 0.619, `at.z` +0.215(몸 중심을 히트박스에) | — |
| `glass_wraith` · `wraith_lord` | R `mob_body/glass_wraith{,_b,_atk}` · `wraith_lord{…}` + 별 부품 `wraith_shard`(spin 60). 반투명 하늘 유리(`frost.1@175`) 몸통, 얼굴 = 금 간 판유리 속 갇힌 사람 그림자, 깨진 유리 꼬리 3. 군주 = 금테 판 + 어깨 뒤 거울 조각 부채 5. 벡스는 늘 떠다녀 걸음 프레임(`_b` ↔ 기본)이 꼬리를 흔든다 | — |
| `sand_breeze` | R `mob_body/sand_breeze_mask{,_b,_atk}`(웃는 놋쇠 축제 가면 + 모래 꼬리, `_atk` = 눈·입이 빛나는 덮개 발광 15) + 고리 `sand_breeze_ring_{0,1,2}`(지름 14 / 11 / 8, 높이 1.25 / 0.85 / 0.45 블록, spin +120 / −160 / +200 °/s, 고리마다 두 칸 빠져 도는 게 보인다) | — |
| `sand_burrower` | R `mob_body/sand_burrower{,_a,_b,_atk}`: 최종 크기(2.6)로 그린 7마디 모래벌레, 아래 1/3 모래 덮임, 둥근 입 + 유리 이빨 8(정면 별), a/b S자, atk 머리 들고 이빨 벌림. 부품 `scale` 0.385 | — |
| `rime_wing` | R `mob_body/rime_wing{,_up,_down}`: 최종 크기(1.2)로 그림. 흰 반투명 천 날개(가장자리 눈송이 조각), 몸 대신 서리 결정 심(발광 10 = 강조), 꼬리 넝마 3. `pitch: true`, 걸음 프레임 = 날갯짓 | — |
| `snow_stalker` · `snow_stalker_elder` (09) | P `snow_stalker_mask`(엉덩이의 두 번째 얼굴 — 나무껍질 곰 얼굴 가면) + `snow_stalker_mane` · 정예는 `snow_stalker_mane_elder`(더 길고 흰 갈기) + `neck` 부품 `stalker_elder_muzzle`(주둥이를 덮는 회백 센털, 고드름처럼 언 턱 털 3, 옆 수염 — 회전축 [0, 0.875, 1.0]) | 곰이 일어설 때(공격) 부품은 머리 yaw·pitch 와 몸 방향만 따르고 일어서는 자세는 따르지 않는다 |
| `frosthorn_goat` · `frosthorn_goat_screamer` (09) | P `frosthorn_horns` · `frosthorn_horns_screamer`(얼음 뿔 3단 + 얼음 수염, 정예는 + 부푼 목 주머니), `neck` 피벗 + `vanilla_horns: false` | — |
| `rare_old_horn` (10) | P `old_horn_horn`(한쪽 휜 돌 뿔 + 부러진 밑동 + 흰 수염, `neck`) + `old_horn_banner`(등의 찢긴 기사단 깃발, 보라 테) | — |
| `mirror_queen_isera` | R(기반 교체 없음 — 소환사를 숨기면 바닐라 몸·얼굴·팔이 하나도 안 남는다): `isera_body{,_a,_b,_atk}`(사암 속치마 위로 앞이 ㅅ자로 갈라진 흰 비단 종 모양 드레스 7단 반 텍셀 계단, 거울 마름모 금 상감 가슴판, 종 소매, 오른손 거울 홀, 거울 장식 사암 망토 — atk 는 홀을 앞으로 찌르고 왼팔을 펼침), `neck` 부품 `isera_head`(갈색 피부 얼굴, 금 구슬 긴 검은 머리, 오른쪽 반 금 간 거울 가면, 얇은 금 고리 위 거울 조각 왕관 5 — 발광 12 = 보스 강조), `isera_cape`(어깨 뒤에 떠 있는 거울 판 5장 반원 부채, 금 뒷면 — 16블록 실루엣). `plate_lift` 0.45. 미리보기 `isera.png` | — |

메모:
- 3D 머리는 배치 1 의 `Body(kind="head")`(머리 배율 1.6) 가 아니라 `wb_model.Model`(머리 배율 2.0, 1단위 = 1.25 피부 텍셀, 머리 상자 4.8..11.2)로 그렸다 — 갑옷 껍질(+1 텍셀) 위로
  덮이는 크기. 피격 붉은 색(tintindex)은 없다: 보이는 바닐라 몸의 머리 슬롯이라 바닐라 갑옷처럼 붉어지지 않는다.
- 사람형 껍질은 `armor_worn.Worn` 문법(면별 글자 그림)으로 그리고 `mob_bodies_common.Shell` 로 바꿔 공용 `write_shells` 로 쓴다. 늑대 털은 `Shell` 로 바로 그린다 — 얼굴 눈 두 텍셀만 비워
  바닐라 눈(화난 눈 포함)이 비친다. 털이 몸 전체를 덮으므로 서버가 고르는 바닐라 늑대 변종과 상관없이 같은 색이다.
- 새 손 모델 스프라이트는 `resourcepack/sprites/item/mob_body/<이름>.yml`(아이템 id 는 `mob/<이름>`) — `mob_visuals.py` 가 실행 때마다 `sprites/item/mob/` 를 지우기 때문이다.
  배치 1 의 `rust_felling_axe` 는 `sprites/item/mob/` 에 있어 `mob_visuals.py` 를 다시 돌리면 사라진다(본 세션 확인 필요).
- 콘텐츠: 기존 운반체·염색은 그대로 두고 `asset:`·`model:` 을 덧붙였다(팩에 없으면 예전 모습). 늑대는 배치 1 과 같이 `body: {material: wolf_armor, asset: …}`
  (몹 피해는 `setHealth` 로 들어가 늑대 갑옷 흡수와 상관없다).
- 검수 상태 (2026-12-19): 팩 `build.py --strict` 경고 0, jar 짝 빌드, 단위 테스트 1125개 중 실패 2개(`LangKeysTest`·`EngravingContentTest` — 직업 후속 작업의
  진행 중 키·각인 콘텐츠, 몬스터와 무관; `MobBodyContentTest`·`BodyRigTest`·`MobContentTest` 통과). **서버 쪽 확인**(개인 서버 사본, 클라이언트 없음 —
  콘솔 `rpgmob spawn` 후 `data get entity`): 28종 모두 콘텐츠 경고 없이 생성되고, 사람형은 `equippable.asset_id = resona:mob_<id>`(가슴·다리·발) + 머리 `item_model`
  + 손 모델, 늑대는 `body` 슬롯 `asset_id`, 리그·부품은 승객 `ItemDisplay` 의 `item_model`(전갈 3종·모래벌레·회오리 가면+고리 3·유리 망령·군주+조각·눈보라 망령·
  이세라 치마·망토·설인 가면·갈기·산양 뿔·늙은 뿔+깃발·물지게·목걸이·오르빈 얼음)이 붙는다. **실제 클라이언트 검수는 아직 없다**: 2026-12-18 23:50–12-19 01:56
  다섯 번 시도했지만 상자 부하(load 25–120, 4코어)·메모리(가용 1–5 GB, OOM 종료)로 클라이언트가 접속 전에 죽거나, 접속해도 청크를 그리지 못해 하늘만 찍혔다.
  검수 스크립트 `mob_bodies_2_g2.yml`(28종 × 3·8·16블록 × 낮·밤 × 정지·공격, 피격·사망)은 준비돼 있다 — 부하가 낮을 때 `gen_mob_bodies_2.py` 주석의 명령으로 돌린다.

### 6.5 배치 3 진행 (2026-12-18)
생성기 `tools/pack/art/mob_bodies_3.py`(그림 모듈 `mob_bodies_3_{rigs,shells,casters}.py`), 미리보기 `resourcepack/build/previews/mob_bodies/3/`
(`bodies_1..8.png` = 리그·부품·로브 네 방향, `heads.png` = 3D 머리, `shells.png` = 사람형 껍질, `hands.png` = 새 손 모델), 실제 클라이언트 검수
`tools/client/scripts/gen_mob_bodies_3.py` → `mob_bodies_3_g2.yml`, 결과 `resourcepack/build/screens/polish/mobs3/impl/`.

| 몬스터 | 들어간 것 | 남은 것 |
|---|---|---|
| `ash_bogkeeper` | S `mob_ash_bogkeeper`(젖은 재 넝마 + 맹그로브 뿌리 허리 + 가슴 불씨 균열) + 3D 머리 `bogkeeper_helm`(녹청 종 파편 투구, 입술의 연잎) + 손 `mob/bog_hook` | — |
| `mire_hunter` | S `mob_mire_hunter`(+ `wings` 회흑 왜가리 깃 망토) + 3D 머리 `mire_hunter_head`(맹그로브 뿌리 가면, 금 귀고리) | — |
| `ash_bellringer` | S `mob_ash_bellringer` + 3D 머리 `soot_bell_hood`(종 입술이 어깨까지, 눈 틈 불씨) | — |
| `plague_toad` · `plague_toad_pale` (09) | P `plague_boils` · `plague_boils_pale`(등 혹, 유황 고름 점) + `frog_variant` cold · temperate | — |
| `toad_mother` | P `toad_mother_boils` + `toad_mother_eggs`(반투명 알 덩어리) + `toad_mother_sac`(울음주머니) | — |
| `rare_toad_king` (10) | P `toad_king_crown`(연잎 관 + 보라 띠 + 갈대 수염) | — |
| `ember_ooze` · `ember_ooze_swollen` (09) | R `ember_ooze` · `ember_ooze_swollen`(검은 종 기름 덩어리, 밝기 15 불씨 균열 판, 정예 = 옆구리 물집 + 넓은 균열), `squash` | — |
| `ash_crow` · `ash_crow_scarlet` (09) | R `ash_crow{,_up,_down,_atk}` · `ash_crow_scarlet{…}`(재 계단 깃 끝, 불씨 눈 15, 정예 = 붉은 볏), `pitch` | — |
| `bog_leech` | R `bog_leech{,_a,_b,_atk}`(자벌레식 수축·늘임, 이빨 고리 빨판) | — |
| `mire_witch` | P(§4.5 대안, 기반 교체 없음): `mire_witch_dress`(이끼 숄 + 진흙 드레스 + 얼룩 앞치마 + 약병 4 + 너덜 밑단 + 등 뒤 회색 땋은 머리 + 소매에 든 김 나는 나무 사발) + 머리 부품 `mire_witch_cap`(`neck` — 키 큰 먹물버섯 갓이 바닐라 마녀 모자를 덮음, 먹물 흘러내린 테, 발광 12 주황 버섯불 점 5, 회색 머리채) | 손 모델 `mob/hex_bowl` 은 만들지 않았다 — 마녀 손 아이템은 팔짱 속에 그려져 드레스에 가린다, 사발은 드레스 부품의 일부. 바닐라 마녀 얼굴(코·사마귀)은 남는다 |
| `bog_matron_hessa` | P: `hessa_robe`(재 술 검은 숄 + 검은 드레스 + 얼룩진 산파 앞치마 + 오른 소매에 세운 쇠 국자, 국자 속 불씨 발광 15 = 보스 강조) + 머리 부품 `hessa_head`(`neck` — 모자 위로 감은 검은 숄, 뒤로 접힌 꼭지, 흰 머리띠 + 말린 약초) + `hessa_basket`(등의 버들 바구니 + 약초 다발 4 + 병 + 리넨 두루마리 + 청동 종, 어깨끈) | 손 모델 `mob/hessa_ladle` 대신 국자는 드레스 부품(위와 같은 이유). 불씨 눈은 없다(바닐라 얼굴이 보인다) |
| `hollow_tendril` | R `hollow_tendril{,_a,_b,_atk}`(심층암 결 인영, 땅까지 닿는 촉수 팔, 보라 테 구멍 얼굴 12) | — |
| `tendril_mass` | R `tendril_mass{…}`(인영 셋, 구멍 셋이 다른 쪽, 허리 금 고리) | — |
| `rare_lamp_eater` (10) | R `lamp_eater{…}`(반투명 배 속 등불 셋 — 하나만 청록 15, 귀까지 찢어진 입, 보라 넝마) | — |
| `abyss_priest` | H+P(§4.5 대안): 3D 머리 `abyss_priest_head`(검은 두건 + 은실 이중 고리 구멍 베일, 점판암 영대 깃) + 로브 `abyss_priest_robe`(배치 4 `mob_bodies_4_cult.robe` 재단 — 같은 교단 — 금 대신 은실: 가슴 고리 구멍, 치마 가운데 작은 고리 줄, 점판암 영대·소매) + 손 `mob/void_censer`(시전 중에만) | 바닐라 소환사 팔(시전 때 로브 밖으로 나옴)은 회색 소매 그대로 |
| `abyss_hierarch` | H+P: 3D 머리 `abyss_hierarch_head`(베일 두건 위 높은 주교관 + 앞면 큰 구멍 문양 — 보라 테 발광 8, 꼭지 금 고리 = 정예 금 한 점) + 로브 `abyss_hierarch_robe`(사제 로브 + 은테 긴 검은 망토 + 은 걸쇠) + 손 `mob/void_censer` | 위와 같음 |
| `hollow_crawler` | R `hollow_crawler{,_a,_b,_atk}`(몸의 3배 다리, 등 보라 균열 12) | — |
| `null_ooze` · `null_ooze_clear` (09) | R `null_ooze` · `null_ooze_clear`(반투명 껍질 + 불투명 검은 심 + 보라 테 / 맑은 껍질 + 녹는 청록 광석), `squash` | — |
| `entranced_miner` · `miner_foreman_lost` (09) | S `mob_entranced_miner` · `mob_miner_foreman_lost` + 3D 머리 `miner_lamp_helm`(자수정에 덮인 보라 등불) · `miner_foreman_helm`(청록 등불) + 손 `mob/miner_pick_cracked`, 광부는 P `miner_crystals`(어깨 자수정) | — |
| `hollow_boar` · `hollow_boar_pale` (09) | R `hollow_boar{…}` · `hollow_boar_pale{…}`(눈 없는 얼굴, 등뼈 자수정 7, 아래로 휜 엄니) | — |
| `abyss_archer` | S `mob_abyss_archer`(갱도 판자 + 쇠사슬) + 3D 머리 `abyss_archer_head` + 활 `mob/void_bow`(검은 활대 + 보라 시위, 당김 3단) | — |
| `devourer_amur` | R `amur{,_a,_b}` + `amur_maw{,_open}`(이빨 고리 3겹 입, 안쪽 보라) | — |

메모:
- **마녀(witch)**: 장비 층·머리 아이템을 그리지 않고 손 아이템은 팔짱 속에 그린다. 그래서 몸 전부가 부품이다. 마녀 몸은 주민 모델 × 0.9375 라 일리저와 비례가 같아
  배치 4 로브 재단이 그대로 맞는다(`at` [0, 0.46875, 0], `scale` 0.9375). 모자를 덮는 머리 부품은 `neck` [0, 1.40625, 0](머리 축 = 지면 위 24 텍셀)으로 머리와 함께 돈다.
  바닐라 마녀 모자는 머리 위 12 텍셀(텍셀 y 44.5)까지 올라가 모델 좌표 범위(−16..32)를 넘으므로, 머리 부품은 텍셀 y − 18 로 내려 그리고 `at` y = 26 텍셀 × 0.9375 / 16 = 1.5234375 를 준다.
  모자 챙(x 3..13, y 32..34)보다 한 텍셀 넓게 덮어야 머리를 돌릴 때(부품 갱신 2° 문턱 + 2틱 보간) 모자가 비치지 않는다. 헤사 바구니도 약초가 텍셀 y 37.6 까지 올라가 8 내려 그렸다(`at` y 0.9375).
- 소환사 로브는 배치 4 의 `robe()` 를 import 해 쓴다(같은 침묵교단, 심연 분파는 금 대신 은·점판암). 배치 4 가 `robe()` 를 바꾸면 사제 로브도 바뀐다.

검수 (2026-12-19):
- 팩·서버: `build.py --strict` 경고 0. 배치 3 내용이 가리키는 모델(`mob_body/*`, `mob/*`) 과 장비 자산(`mob_*`) 이 팩에 모두 있다(오프라인 대조). 서버 자가 점검의 내용 오류 8 건은 전부 `items/unique_effects` 로 몬스터와 무관.
- `./gradlew build`: 1149 테스트 중 5 실패, 모두 이 배치 밖(CrossingBalanceTest, EngravingContentTest `wind`, ItemContentTest ×2·ProfessionContentTest `minecraft:chain`). 몬스터 테스트 8 클래스는 통과.
- 실제 클라이언트: 기계 과부하(부하 30~100, 메모리 cgroup OOM 이 클라이언트를 반복해서 죽임)로 `mire_folk` 줄의 앞부분(3 m 가운데, 8·16 m 낮·밤, 16 m 공격)만 찍혔다.
  재 늪지기·늪지기 사냥꾼·재 종지기가 8·16 m 에서 껍질·머리·손 모델을 다 단 채 서로 다른 실루엣으로 보인다.
  같은 실행의 3 m 좌우 컷은 몸이 카메라 자리까지 걸어와 텍스처만 보였다 — 얼리기(NoAI)가 2초 늦게 걸려서다. 생성기가 이제 소환 직후 같은 명령 묶음에서 그 칸의 몸을 얼린다.
  행 일부만 다시 찍는 인자도 생겼다(`gen_mob_bodies_3.py mire_casters deep_casters mire_folk` → `mob_bodies_3_<행>_g2.yml`).
- **소환사 넷(`mire_witch`·`bog_matron_hessa`·`abyss_priest`·`abyss_hierarch`)과 나머지 줄은 실제 클라이언트에서 아직 보지 못했다.** 미리보기(`bodies_7..8.png`, `heads.png`)로만 확인했다.
  특히 볼 것: 버섯 갓이 머리를 돌릴 때 바닐라 마녀 모자를 다 덮는지, 헤사 바구니·국자 위치, 사제 두건이 소환사 머리·코를 덮는지, 시전 때 향로가 보이는지.

### 6.6 배치 4 진행 (2026-12-19)
생성기 `tools/pack/art/mob_bodies_4.py`(그림 모듈 `mob_bodies_4_{cult,rigs}.py`), 미리보기 `resourcepack/build/previews/mob_bodies/4/`
(`heads_1..2.png` = 3D 머리, `robes_1..2.png` = 로브·망토 부품, `rigs_1..4.png` = 리그, `shells.png` = 피글린 브루트 껍질, `hands.png` = 새 손 모델),
실제 클라이언트 검수 `tools/client/scripts/gen_mob_bodies_4.py` → `mob_bodies_4_g2.yml`, 결과 `resourcepack/build/screens/polish/mobs4/impl/`.
약탈자 계열(vindicator·illusioner·evoker·pillager) 기반 교체(§4.5 swap)는 결정이 없어 **하지 않았다** — 전부 문서의 대안 H+P 다.

| 몬스터 | 들어간 것 | 남은 것 |
|---|---|---|
| `hush_zealot` | H+P, **기반 숨김**(`hide_base: true`): 3D 머리 `zealot_hood`(입 자리 금실 X 자 검은 두건 — 일리저 머리·코를 모두 덮음) + 로브 `zealot_robe`(검은 교단 로브 + 금 새김 띠 + 보라 허리띠, 팔짱 위를 덮는 앞판, 발끝까지) + 손 `mob/hush_axe`(기존) | 교전 중 도끼가 소매 없이 로브 앞에 뜬다(손·팔이 안 그려짐) |
| `zealot_flagellant` (09) | 기반 숨김, 같은 두건 + `flagellant_robe`(등이 찢겨 붉은 상처 줄) + 손 `mob/flagellant_scourge`(새 채찍) | 같음 |
| `rare_bell_thief` (10) | 기반 숨김, 3D 머리 `bell_thief_hood`(회색 두건 + 보라 천 조각) + `bell_thief_cloak`(회색 도둑 망토 + 허리 종추 3, 보라 테) | 같음 |
| `hush_cantor` | 3D 머리 `cantor_mask`(입을 크게 벌린 금 가면, 입 안 검정) + `cantor_robe`(검은 찬가 로브 + 보라 영대 + 금 종 단추) | 교전 중 바닐라 환술사의 파란 소매가 로브 앞으로 나온다 — 환술사는 투명해도 몸을 그려서(바닐라 `IllusionerRenderer`) 기반 숨김이 안 된다 |
| `grand_cantor` | 3D 머리 `grand_cantor_head`(가면 + 높은 오라클장 관) + `grand_cantor_robe`(로브 + 뒤로 늘어진 보라 망토) + 손 `mob/cantor_baton` | 같음 |
| `archbishop_serban` (보스 1.6) | 기반 숨김(시전 때 드는 소환사 팔이 안 보임), 3D 머리 `serban_mitre`(높은 금테 주교관 + 금 종 꼭지, 흰 수염) + `serban_vestment`(보라·검정 제의, 금 자수 띠, 지우다 만 기사단 종 문장, 금테 긴 망토) + 등 뒤 `serban_rose`(깨진 장미창 고리, 보라·자홍 유리 + 흑암 틀 — 보스 실루엣) + 손 `mob/serban_crozier`(종 모양 홀) | 장미창은 돌지 않는다: 부품 `spin` 은 세로축 회전이라 등 뒤 원판이 몸을 쓸고 지나간다. 바퀴처럼 도는 회전(앞뒤 축)은 리그 API 에 없다 |
| `hush_crossbowman` | H+P: 3D 머리 `hush_kettle_hat`(검은 쇠 케틀 햇 + 금 테) + `hush_tunic`(검은 교단 튜닉) + `hush_quiver`(종이쪽 감긴 볼트통). 석궁 바닐라 | — |
| `hush_executioner` | S `mob_hush_executioner`(검은 가죽 조끼 + 맨팔 붕대 + 무거운 장화) + 3D 머리 `executioner_hood`(눈구멍 원뿔 두건, 끝이 뒤로 처짐, 금 종 한 점) + 손 `mob/executioner_axe`(기존) | — |
| `hush_vanguard` | S `mob_hush_vanguard`(검은 판금 + 금 맹세 문양 + `wings` 보라 교단 망토) + 3D 머리 `vanguard_helm`(검은 종 투구 + 금 테, 볏 대신 금 종) + 손 `mob/hush_halberd`(기존) | — |
| `bell_ember` · `bell_ember_cold` (09) | R `bell_ember{,_b,_atk}` · `bell_ember_cold{…}`(앞이 찢긴 작은 종, 찢긴 틈의 불빛 15, 불씨 꼬리 / 녹청 + 얼음빛) + 별 부품 `bell_ember_shard{,_cold}`(spin 120), `bob` | — |
| `belfry_gargoyle` · `belfry_gargoyle_moss` (09) | R `gargoyle{,_up,_down,_atk}` · `gargoyle_moss{…}`(흑암 피부 + 금맥, 흑암 뼈대 박쥐 날개, 보라 눈, 이끼 반점), `pitch` | `_perch`(앉은 석상) 프레임 없음 — 바닐라 팬텀은 앉지 않는다 |
| `hush_echo` | R `hush_echo{,_b}`(흰 종이 띠가 입 모양 윤곽을 그리는 두루마리 + 진주빛 심), `bob` | — |
| `herald_of_silence` (월드 보스 2.8) | R `herald{,_a,_b,_atk}` + `herald_core`(종 입 속 보라 빛 15) + **`herald_shards`(이번 회차 추가)** | 아래 |

`herald_of_silence` 이번 회차 변경(보스는 보스처럼 — 크기·고유 실루엣·겹친 디테일):
- **멍에(headstock)**: 종을 매달던 검은 쇠 멍에가 어깨 뒤에 가로로 박혀 있다(모델 x −14..30, 몸 폭의 1.5배). 양 끝 금 마개 + 끊긴 쇠사슬 4마디(걸음 프레임마다 반대로 흔들림, 공격 때 뒤로 젖혀짐). 16블록에서 T 자 실루엣 — 고철 거인·녹슨 골렘과 겹치지 않는다.
- **보라 균열**: 찢긴 종 입에서 종 몸을 타고 오르내리는 발광 균열 7조각(`vio.3`, 밝기 15). 밤에 보스 위치가 보인다. 강조색은 종 속 빛과 같은 보라 하나.
- **도는 종 파편** `herald_shards`: 깨진 종 입술 조각 5개(금 입술 + 청동 판 + 보라 발광 끊긴 단면)가 몸 둘레 19.5–21 단위(콘텐츠 크기 2.8 에서 약 3.5블록)를 24°/초로 돈다. 보스 부품 수 3(상한 5).
- **종 몸 가로줄 정리**: 모든 단에 있던 금 가로줄을 소리 띠(bow)와 어깨에만 남겨 몸통이 계단 피라미드가 아니라 하나의 종으로 읽히게 했다.

### 6.7 배치 1 진행 (2026-12-19)
공유 Java(§4.2): `gg.resona.mob.body.{BodySpec,BodyRigs,BodyMath}`, `mob.content.BodyParser`, `MobFactory.body()`·`MobListener`·`MobEngine` 연결, 테스트
`MobBodyContentTest`·`BodyRigTest`(13). 리그 부품은 저장하지 않는 승객 `ItemDisplay`(TRANSIENT·PART 태그)라 사망·디스폰·청크 해제·`/reload` 때 기반과 함께 지워진다.
갱신 예산 틱당 480 부품, 승객 높이 측정 3틱 뒤, 공격 프레임 6틱, 피격 틴트 10틱, 사망 쓰러짐 10틱.
생성기 `tools/pack/art/mob_bodies_1.py`(+ `_rigs`·`_shells`·`_bandits`, 공용 `mob_bodies_common.py`), 미리보기 `resourcepack/build/previews/mob_bodies/1/`
(`bodies_1..7.png`·`heads.png`·`shells.png`·`coats.png`), 실제 클라이언트 검수 `tools/client/scripts/gen_mob_bodies_1.py`
(`--only fields` 처럼 줄을 골라 → `mob_bodies_1_<줄>_g2.yml`, 줄 = `fields`·`bandits`·`rustwood`·`rustwood2`), 결과 `resourcepack/build/screens/polish/mobs1/impl/<줄>/`.

| 몬스터 | 들어간 것 |
|---|---|
| `echo_rat` · `echo_rat_white` (09) | R `mob_body/echo_rat{,_a,_b,_atk}` · `echo_rat_white{…}` |
| `breeze_hawk` | R `breeze_hawk{,_up,_down,_atk}`, `pitch` |
| `song_boar` · `song_boar_gilded` (09) · `rare_reed_king` (10) | R `song_boar{,_a,_b,_atk}` · `song_boar_gilded{…}` · `reed_king{…}` |
| `reed_wisp` | R `reed_wisp{,_b,_cast}`, `bob` |
| `scarecrow_sentinel` | S `mob_scarecrow` + 3D 머리 `scarecrow_head` + P `scarecrow_pole` |
| `old_ram` | P `old_ram_fleece` + `old_ram_horns`(`neck`, `vanilla_horns: false`) |
| `field_bandit` · `bandit_duelist` (09) · `bandit_captain` · `bandit_king_bran` · `field_bandit_archer` | H+P(§4.5 대안, 기반 교체 없음): 3D 머리 `field_bandit_head`·`bandit_duelist_head`·`bandit_captain_head`·`bran_head`·`bandit_archer_hat` + 등 부품 `bandit_cape`·`bandit_captain_mantle`·`bran_frame`·`bandit_quiver` + 손 `mob/bandit_dagger`·`bandit_cleaver`·`bran_cleaver` |
| `rust_golem` · `scrap_colossus` | R `rust_golem{,_a,_b,_atk}` · `scrap_colossus{…}` |
| `cog_spider` · `rare_saw_mother` (10) · `cog_queen_clocara` | R `cog_spider{…}` · `saw_mother{…}` · `clocara{…}` + `clocara_sac` |
| `rust_ooze` · `rust_ooze_verdigris` (09) | R `rust_ooze` · `rust_ooze_verdigris`, `squash` |
| `clockwork_beetle` | R `clockwork_beetle{,_a,_b}` + 태엽 열쇠 `clockwork_key` |
| `rusted_logger` · `logger_veteran` (09) · `logger_foreman` | S `mob_rusted_logger` · `mob_logger_veteran` · `mob_logger_foreman` + 3D 머리, 벌목꾼 둘은 P `rusted_logger_bark`(어깨 쇠껍질) + 손 `mob/rust_felling_axe`·`rust_greataxe` |
| `cog_hound` · `cog_hound_soot` (09) | W `mob_cog_hound` · `mob_cog_hound_soot` |
| `rust_sentry` | S `mob_rust_sentry` + 3D 머리 `rust_cog_helm` + 활 `mob/rust_longbow` |

실제 클라이언트에서 찾아 고친 것:
- **바닐라 눈 발광**: 숨긴 거미·팬텀 위에 바닐라 `EyesLayer` 눈이 그대로 떴다(톱니 거미·톱날 어미 위 붉은 눈 블록, 들판 매 아래 초록 네모). 콘텐츠의 거미·팬텀·엔더맨 15종이 모두 R 이라
  `textures/entity/{spider/spider_eyes,phantom/phantom_eyes,enderman/enderman_eyes}.png` 를 투명으로 덮었다(`ART.md` 몬스터 몸체 규칙).
- **큰 점액 리그가 뜸**: 녹물 점액(크기 3)의 리그가 몸 위 약 1.5블록에 떴다. 서버 쪽 값(승객 높이 1.513, 변환 y −0.958)은 맞았다 — 26.4 클라이언트가 큰 슬라임의 승객을 더 높이 앉힌다.
  `MobFactory.body()` 가 리그 슬라임을 크기 1 + `SCALE` 속성으로 바꾸고 최대 체력·속도를 그 크기의 바닐라 값으로 되돌린다(배치 3 점액도 같은 경로).
- **검수 배치**: 몹이 정지(NoAI) 전에 자리를 떠나 화면 밖으로 나가고, 명령 피드백이 화면을 가렸다. 검수 생성기가 몹마다 소환한 틱에 바로 그 몹만 NoAI·방향을 주고, 채팅을 지우고, 명령 피드백 규칙을 끈다.

검수 상태 (2026-12-19 03:00):
- 팩 `build.py --strict` 경고 0(검수용 사본 — 본 저장소는 다른 작업의 NPC 스킨 id 9개 미완으로 strict 가 실패), jar 짝 빌드, 단위 테스트 1129개 중 실패 2개
  (`LangKeysTest`·`EngravingContentTest`, 몬스터와 무관). 몬스터 테스트(`MobBodyContentTest`·`BodyRigTest`·`MobContentTest`·`MobLogicTest`·`SpawnLogicTest` 등) 통과.
- 실제 클라이언트 증거(둘 다 위 두 수정 **전** 빌드): `impl/` 바로 아래 01–54 = 들판 줄 3·8·16블록 낮·밤, 피격·공격·사망(몹이 자리를 떠난 회차라 일부 칸이 비었다),
  `impl/rustwood_rustwood2/01–18` = 녹슨 숲 6종 3블록 세 방향. 확인: 리그가 그려지고 걷고, 사망 때 붉게 쓰러진 뒤 사라진다. 골렘·톱니 거미·톱날 어미·벌목꾼·허수아비·
  도적 궁수는 브리프대로 읽힌다.
- **아직 못 본 것**: 눈 투명화와 점액 수정의 실제 클라이언트 확인, 숨긴 몸의 피격 틴트(쥐가 맞는 칸에 없었다), 공격 프레임, 녹슨 숲 둘째 줄(태엽 딱정벌레·톱니 사냥개·
  녹슨 파수꾼·고철 거상·클로카라), 도적 줄, 늙은 숫양 뿔. 이후 회차는 상자 부하(load 35–60, 가용 메모리 1–3 GB, cgroup OOM)로 클라이언트가 접속 전에 죽었다.
  남은 줄은 `gen_mob_bodies_1.py` 주석의 명령으로 줄마다 돌린다(전체 스크립트 `mob_bodies_1_g2.yml` 은 `impl/` 를 통째로 지우므로 줄 단위로).

### 6.8 기반 교체 swap 완료 (2026-12-19, 사용자 승인)
대상 15종 전부 콘텐츠 `entity` 교체: 근접 7종(`field_bandit`·`bandit_duelist`·`bandit_captain`·`bandit_king_bran`·
`hush_zealot`·`zealot_flagellant`·`rare_bell_thief`) vindicator → `piglin_brute`, 시전자 8종(`mirror_queen_isera`·
`mire_witch`·`bog_matron_hessa`·`abyss_priest`·`abyss_hierarch`·`hush_cantor`·`grand_cantor`·`archbishop_serban`)
evoker·illusioner·witch → `zombie_villager`. 석궁수 2종(`field_bandit_archer`·`hush_crossbowman`)은 조준 자세 때문에
pillager 유지.

- 껍질 14종 신규(`tools/pack/art/mob_bodies_swap.py` → `resourcepack/equipment/mob_bodies_swap.yml`,
  `mob_field_bandit`·`mob_bandit_duelist`·`mob_bandit_captain`·`mob_bandit_king_bran`·`mob_hush_zealot`·
  `mob_zealot_flagellant`·`mob_bell_thief`·`mob_mire_witch`·`mob_hessa`·`mob_abyss_priest`·`mob_abyss_hierarch`·
  `mob_hush_cantor`·`mob_grand_cantor`·`mob_serban`): 기존 3D 머리·로브/망토 부품 아래 몸통·팔·손·다리를 덮는다.
  이세라는 숨긴 전신 리그가 몸을 다 덮어 껍질 없이 기반만 교체(장비 층은 투명 기반 위에도 그려져 리그와 겹친다).
- 머리 보정: 도적·광신도·종 도둑 머리에 피글린 귀를 덮는 넓은 옆판과 주둥이를 덮는 넓은 코 상자, 도적 얼굴 피부톤을
  약탈자 회색에서 사람 피부로. 마녀 2종은 목 부품에 전용 얼굴을 그려 좀비 주민 얼굴이 안 보인다. 로브·드레스 부품은
  0.9375 배율(약탈자·마녀 렌더러 축소)에서 실물 배율 1로 조정.
- 소리: 교체 몹은 원래 기반 소리를 콘텐츠 `sounds`로 유지(vindicator·evoker·illusioner·witch ambient/hurt/death),
  침묵 계열 3종은 기존 `silent` 유지, 세르반 사망 종소리 유지. 피글린·좀비 주민 소리는 나지 않는다.
- 바닐라 행동 충돌 확인(코드 + 실전): 근접은 `MobBrain.vanillaAttack`이 피글린 브루트의 바닐라 근접을 그대로 쓰고
  (약탈자와 같은 경로), 시전자는 뇌가 평타·능력을 운전하며 `MobListener`가 바닐라 목표 지정·주문 시전
  (`EntitySpellCastEvent`)·물약 효과·발사체를 취소한다. 기반 자체가 바뀌어 소환사 송곳니·벡스, 마녀 물약, 환술사
  분신·실명은 발생 경로가 없다. 좀비 주민 햇빛 연소와 피글린 좀비화는 `MobFactory`가 막고, 변환 이벤트도 취소된다.
  환술사 숨김 불가 문제는 기반 교체로 해소됐다(독창자·독창자장 로브+껍질+가면, 파란 소매 없음).
- 검수: 팩 `build.py --strict` 경고 0(7,757파일), 컴파일 메인 1,223 + 테스트 236, 테스트 1,213개 중 1개 실패
  (`MobBodyContentTest` — 헤사 에셋 id 불일치) 수정 후 해당 테스트 통과. 서버 부팅 self-check OK(모듈 21/21,
  콘텐츠 2,878 오류·경고 0). 실촬영 전/후 17종(대상 15 + 석궁수 2) `tools/client/scripts/mob_swap_qa.yml`,
  실전 7종(도적·광신도·마녀·심연 사제·독창자·석궁수 2) `mob_swap_combat.yml`: 어그로·접근·평타·능력·석궁 조준·발사 확인.
  이미지 `~/workspace/your_files/resona-previews/mobs-swap/{before,after,combat}/` + 콘택트시트 3장.

### 6.9 전부 자체 제작 전환 (2026-12-20, 사용자 지시 "바닐라모델을 이상하게쓰지말고 자체 제작을 해 몬스터")
swap 후에도 바닐라 몸·자세가 보이던 41종을 전부 디스플레이 리그(R)로 교체했다. 기반 엔티티는 AI·히트박스용으로만 쓰고
`hide_base: true`로 숨긴다. 생성기 `tools/pack/art/mob_bodies_custom.py` → `mob_body/<id>_rig{,_a,_b,_atk}` 41종 164프레임,
선언 `resourcepack/items/mob_bodies_custom.yml`, 미리보기 `resourcepack/build/previews/mob_bodies/custom/`.
- 사람형 24종: 껍질(S) 22종(허수아비·벌목꾼 3·모래 망자 2·소금 과부·망루지기·매복꾼·무음 기사 3·언 성가대·순례자·
  늪지기 2·종지기·광부 2·갱도 궁수·처형인·선봉대장)은 실촬영 판정에서 좀비 팔 뻗기·해골 활 자세·피글린 자세가
  바닐라로 읽혀 전부 리그로 교체. 석궁수 2종(들판 도적 석궁수·교단 석궁수)도 조준 자세를 유지하는 자체 몸+머리
  (기존 3D 모자)로 교체해 약탈자 얼굴이 사라졌다. 기존 3D 머리·손 모델·등 부품은 유지(투명 기반 위에도 그려짐),
  장비 껍질 층은 콘텐츠에서 제거했다. 몸 색·무늬는 기존 껍질 스프라이트를 샘플링해 계열 정체성을 유지한다.
- 늑대 7종: `wolf_body` 층 제거, 자체 네발 리그(대각선 다리 교대·꼬리 흔들림·공격 때 머리 숙임, 자칼 등 유리 파편,
  들개·우두머리 목걸이). 염소 4종: 자체 몸(양털 등·수염·대각선 걸음·공격 머리 숙임) + 기존 뿔·양털 부품 유지.
  개구리 4종: 자체 두꺼비 몸(눈 혹·접은 뒷다리), 걸음 프레임은 웅크림↔도약, 공격은 혀 내밀기 + 기존 등 부품 유지.
  곰 2종: 자체 곰 몸(어깨 혹·굵은 다리), 공격 프레임은 일어서기 + 기존 가면·갈기 부품 유지.
- 움직임 한계: 리그 공통으로 관절 애니메이션 없이 프레임 교대다. 늑대 앉기·개구리 혀의 바닐라 동작, 곰 일어서기의
  연속 동작은 프레임으로 대체했다. ~~석궁은 바닐라 석궁 모델을 손에 든 채 조준 자세 리그와 맞춘다.~~ 석궁도 리그에 그린다(§6.11).

### 6.10 마지막 14종 리그 교체 완료 (2026-12-20, 사용자 지시 "온리 모델링만으로 자체제작, AI·스킬 움직임도 제작")
§6.8 swap 후에도 껍질+로브 부품으로 보이는 기반(piglin_brute/zombie_villager) 자세가 읽히던 마지막 14종을
전부 자체 제작 리그로 교체했다. 이로써 **99종 전부 기반 숨김 리그**다(8번째 시전자 이세라는 §6.4부터 리그).
생성기 `tools/pack/art/mob_bodies_custom.py` 확장(55종 220프레임, 기존 41종 모델 무변경 확인).
- 근접 7종(`field_bandit`·`bandit_duelist`·`bandit_captain`·`bandit_king_bran`·`hush_zealot`·
  `zealot_flagellant`·`rare_bell_thief`): 껍질 층 제거, `hide_base: true`. 걷기는 팔·다리 반대 교대,
  공격 프레임은 무기 든 오른팔을 앞으로 수평으로 내리찍고 왼팔을 뒤로 던지는 런지 자세(기존 손 무기·3D 머리·
  망토/맨틀/프레임 부품 유지(종 도둑 클로크는 리그를 덮어 제거, 허리 종은 리그에 그림) — 무기는 바닐라 피글린 스윙을 따라 같은 전방 위치로 온다).
  광신도 2종은 로브 부품을 리그의 긴 치마 패널+금 중심선+보라 벨트로 대체, 채찍질꾼은 등 붉은 줄.
- 시전자 7종(`mire_witch`·`bog_matron_hessa`·`abyss_priest`·`abyss_hierarch`·`hush_cantor`·
  `grand_cantor`·`archbishop_serban`): 껍질+로브/드레스/제의 부품 제거, 종소매 커프+발목까지 긴 치마+
  영대/앞치마/단추 등 정체성 악센트를 리그에 그림. **시전 프레임은 양팔 135° 상승**으로, 능력 시전 내내
  (`cast != null`)와 기본 공격 발사 순간에 보인다(`MobBrain.drive`가 발사·휘두르기 시점에
  `bodies.attack` 호출 — 기존에는 피해가 닿을 때만 번쩍였다). 향로·지휘봉·홀·국자·사발은 손 장비에서
  리그에 베이킹해 올린 손을 따라간다(숨긴 좀비 주민 손 위치에 떠 있던 문제 제거). 머리·모자·바구니·
  장미창 부품은 유지.
- 피격은 리그 공통 10틱 붉은 틴트, 사망은 topple 쓰러짐(§4). 걷기·공격/시전·피격·사망 프레임은
  `tools/client/scripts/mob_rigs_qa{,2,3}.yml`로 실촬영, 전후 이미지는
  `~/workspace/your_files/resona-previews/playtest-fixes/mob-rigs/{before,after,combat}/`
  (before = §6.8 swap 실촬영본, 같은 몸).
- 전수 감사: `python3 tools/pack/audit_mob_bodies.py` — 99종 전부 기반 숨김, 껍질 에셋 0, 리그 모델·걷기·
  공격 프레임 존재(예외 8종: squash 점액 6·태엽 딱정벌레·침묵 메아리는 설계상 공격 자세 없음).
  같은 규칙을 `MobBodyContentTest.everyMobIsAFullyCustomRig`가 테스트로 강제한다.
  ~~바닐라 물건이 남은 곳은 석궁수 2종의 손 석궁 모델뿐이다(§6.9).~~ §6.11에서 손·머리 장비까지 리그로 옮겨 0이 됐다.
- 검수: 팩 `build.py --strict` 경고 0(8,421파일). Gradle 데몬 연결 실패로 메인 전체 javac 컴파일 +
  몹 테스트 79개 수동 실행 전부 통과(신규 감사 테스트 포함), jar는 새 클래스·콘텐츠·팩으로 교체 조립.

### 6.11 손 무기·머리도 리그로 (2026-12-20, 사용자 규칙 "바닐라가 보이면 안 됨")
기반을 숨겨도(`setInvisible`) 바닐라는 장비를 그대로 그린다 — 숨긴 팔·머리 뼈 위에 바닐라 스윙으로 도끼·석궁·투구가
떠 있었다(§6.6 광신도 도끼 등 36종). 이제 숨긴 기반에는 **보이는 장비가 하나도 없다**.
- **무기 29종 → 리그 프레임에 3D로 베이킹** (`tools/pack/art/mob_bodies_weapons.py`, `mob_bodies_custom.py`가 프레임마다
  호출): 리그 자신의 주먹 위치에서 팔 각도를 따라 그린다 — 걷기 흔들림·공격 내리찍기와 함께 움직인다. 날은 X로 얇아
  날이 앞, 면이 옆(`docs/feedback/weapons_hold.md`), 평소엔 팔 선을 따라 앞으로 낮게, 공격 프레임엔 앞으로 내리친다.
  창·지팡이·미늘창·작살은 가운데를 쥐고 세운다. 활 3종은 왼손에 세로로(공격 프레임은 시위를 당기고 화살을 건다),
  석궁 2종은 두 손 조준 자세 앞에 수평, 물주머니·성가집은 왼손에 매달림. 모델 범위(−16..32)·지면 아래로 안 들어가는
  각도를 22.5° 격자에서 자동으로 고른다(`place`). 기존 2D 손 모델(`mob/*`)은 몹에서 더 쓰지 않는다.
- **머리 36종 → `neck` 부품**: 머리 슬롯 3D 모델을 같은 모델 그대로 리그 부품으로(`at: [0, 1.75, 0]`, 크기 = 0.625 ×
  display.head 배율, `neck: [0, 1.5, 0]` — 바닐라 머리 위치·크기 그대로, 머리 yaw·pitch를 따라 돈다). 석궁수 2종의 모자는
  리그에 얼굴이 있으므로 목 회전 없이 리그 머리 상자에 맞춘다(배율 0.775).
- **원거리 AI 유지**: 바닐라 원거리 목표(스켈레톤 활·필리저 석궁)는 손에 활/석궁이 있어야 쏜다. `rust_sentry`·`dune_sniper`·
  `field_bandit_archer`·`hush_crossbowman` 4종만 `main_hand: {material: bow|crossbow}`를 남기고, `MobFactory.configure`가
  숨긴 기반이면 그 외 장비는 전부 버리고 남긴 발사기에 빈 아이템 모델 `resona:mob/hidden`(`resourcepack/items/mob_hidden.yml`,
  요소 0개)을 씌운다 — 아이템 종류는 그대로라 AI는 그대로, 화면엔 아무것도 없다(패킷 위장 없이 장비 변경·재추적에도 안전).
  `abyss_archer`(공허 원소)는 뇌가 쏘므로 활도 없다.
- **공격 프레임 시점**: 바닐라 근접(좀비·스켈레톤·피글린 브루트 기반)은 `MobListener.onVanillaSwing`(바닐라
  `doHurtTarget` = 휘두르는 순간의 피해 이벤트, RPG 판정 전)에서, 바닐라 원거리는 발사(`onLaunch`)와 함께 활을 당기는/석궁을
  장전하는 동안 내내(`BodyRigs`: `vanillaAttack && isHandRaised()`) 공격 프레임을 보인다. 뇌가 모는 몹은 기존대로
  `MobBrain.drive`의 휘두르기·발사 시점.
- 강제: `python3 tools/pack/audit_mob_bodies.py`(석궁 허용 목록 제거 — 숨긴 기반의 장비는 바닐라 원거리 몹의 모델 없는 발사기만
  통과, `mob/hidden` 선언 확인), `MobBodyContentTest.hiddenBasesShowNoVanillaItem`. 미리보기
  `resourcepack/build/previews/mob_bodies/custom/`. 실촬영 검수는 아직(클라이언트 미실행).

## 7. 위험 · 미해결
- ~~swap 15종의 자세~~: §6.10에서 마지막 14종까지 리그로 교체해 해소. 바닐라 몸·자세가 보이는 몹은 0종이다.
- **리그 몬스터의 피격·사망 표현은 바닐라와 다르다.** 숨긴 몸에는 붉은 피격 색이 없어 부품에 10틱 붉은 틴트(`hurt: tint`)를 준다. 실제 클라이언트 확인은 §6.7.
- **리그는 팔다리 관절 애니메이션이 없다**: 걸음·날갯짓은 2–3장 프레임 교대 + 변환 보간이다(펫·탈것과 같은 수준). 엔더맨·골렘처럼 큰 몸은 프레임을 3장(a/idle/b)으로 해 뚝뚝 끊기지 않게.
- **비행 리그(팬텀·앵무새)**: 바닐라 팬텀은 몸 피치가 크게 변한다. `pitch: true` 부품은 피치까지 변환에 넣어야 하고, 승객 높이가 몸 방향과 함께 돌지 않는다 — 큰 날개는 몸 중심에 붙인다.
- **슬라임 크기**: `size` 가 큰 점액은 승객 높이가 크기에 따라 다르다 — 첫 틱 측정(`attach`)으로 해결되지만 분열(작은 슬라임 생성)은 플러그인 몹이 아니면 리그가 없다. 콘텐츠 점액이 분열하는지 배치 1/3 이 확인. 26.4 클라이언트는 큰 슬라임의 승객을 서버보다 높이 앉혀, 리그 슬라임은 크기 1 + `SCALE` 로 바꾼다(§6.7).
- **W 층**은 늑대 모델 형태를 바꾸지 못한다(층은 몸을 감쌀 뿐). 자칼의 마른 비례는 크기로만 낸다.
- **팩 크기**: 몬스터별 64×32 장비 텍스처 2–3장 + 3D 모델 아틀라스. 99종 × 평균 20 KB ≈ 2 MB 증가 예상 — `build.py` 의 팩 크기 경고 한도를 배치 1 이 확인.
- **jar 짝 빌드**: 플러그인은 jar 에 묶인 팩에 있는 모델·에셋만 붙인다(`PackModels`). 아트만 바꾸고 jar 를 다시 빌드하지 않으면 바닐라 몸으로 보인다.
- 이 문서의 브리프는 실루엣·재료·강조색 수준이다. 텍스처 단위 디자인은 각 배치가 x8 시트로 그리고 이 표 옆에 미리보기 경로를 남긴다.
