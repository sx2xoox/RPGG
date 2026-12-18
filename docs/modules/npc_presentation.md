# NPC 겉모습 설계 (스킨, 이름표, 월드 홀로그램, 대화 초상, 가방 표기)

NPC와 월드 홀로그램이 실제 클라이언트에서 어떻게 보이는지 조사한 기록과, 이를 바꾸는 설계다.
대상은 NPC 스킨, NPC 이름표와 퀘스트 표식의 배치, 서버가 월드에 띄우는 글자(신전, 땅에 떨어진 아이템, 훈련용 허수아비),
대화 화면 초상, 상점·컨테이너 화면의 "가방" 표기다. 몹 이름표(`gg.resona.mob.display.Nameplates`)와 피해 숫자는 다루지 않는다.

기준 문서: `docs/DESIGN_GUIDE.md`, `docs/ART.md`, `docs/WRITING.md` §7, `docs/modules/npc.md`, `docs/modules/screen.md`, `docs/WORLD.md`.
구현은 §10의 세 갈래(SKINS, PLATES, PORTRAITS)로 나누며, 갈래마다 고치는 파일이 겹치지 않는다.

---

## 1. 현황 조사

### 1.1 NPC 목록 (36명)

정의 위치는 `plugin/src/main/resources/content/npcs/` 의 세 파일이다. 다른 곳(퀘스트, 던전, 직업 모듈)에는 NPC를 따로 만드는 코드가 없다.
퀘스트 수여자는 `content/quests` 가 이 id를 가리킨다. 초상 키(`portrait:`)를 쓴 NPC는 없어서 모두 기본값(NPC id)이고,
`screen.portrait.<id>` 글리프는 하나도 없다. 그래서 모든 대화가 `screen.portrait.unknown` 을 쓴다.

스킨 열의 `slim/alex` 는 `skin: {model: slim, fallback: alex}` 이다. 팩에 `resona:entity/npc/<id>` 가 없어서 36명 모두 바닐라 기본 스킨으로 보인다.

**루멘 항구 (`lumen_harbor.yml`, 19명, 지역 lumen_harbor)**

| id | 이름표 역할 | 아이콘 | 스킨 | 비고 |
|---|---|---|---|---|
| garon | 무기상 | merchant | wide/kai | 노점 차양 랜턴이 이름을 가린다 |
| emi | 방어구상 | merchant | slim/alex | |
| pio | 물약상 | merchant | wide/efe | |
| ben | 잡화상 | merchant | wide/steve | |
| rahim | 거래소 관리인 | market | wide/noor | |
| masa | 식료품상 | merchant | slim/makena | |
| cecil | 은행원 | banker | slim/zuri | |
| orban | 대장장이 | blacksmith | wide/steve | 바닐라 가죽 흉갑 |
| felix | 길드 관리인 | guild | wide/sunny | |
| nuri | 의뢰 게시판 관리인 | guide | slim/ari | 이름표가 처마와 겹친다 |
| ivan | 직업 교관 | trainer | wide/kai | 바닐라 철 흉갑 |
| zaha | 균열 관리인 | rift | slim/zuri | 장소 lumen_rift_court |
| mira | 등대지기 | guide | slim/alex | |
| bao | 늙은 선원 | - | wide/steve | |
| esa | 낚시꾼 | - | slim/sunny | |
| lu | 항구 꼬마 | - | slim/ari | 크기 0.72 |
| tobi | 짐마차꾼 | - | wide/makena | |
| kasim | 채찍 조련사 | trainer | wide/noor | 파공자 교관 |
| haneui | 춤선생 | trainer | slim/makena | 선무사 교관 |

**필드 (`field_zones.yml`, 15명)**

| id | 역할 | 아이콘 | 지역 | 스킨 | 비고 |
|---|---|---|---|---|---|
| popo | 목동 아이 | - | whispering_fields | slim/sunny | 크기 0.75 |
| gord | 방앗간 주인 | - | whispering_fields | wide/steve | |
| ona | 들꽃 순례자 | - | whispering_fields | slim/makena | 명소 singing_stones |
| dorka | 벌목장 반장 | trainer | rustwood | slim/zuri | |
| pippin | 태엽공 | - | rustwood | wide/efe | |
| ibra | 상회 측량사 | - | glass_dunes | slim/noor | |
| tali | 사막 길잡이 | - | glass_dunes | wide/kai | 크기 0.85 |
| norman | 퇴역 부채잡이 | trainer | hushed_tundra | wide/steve | |
| isu | 기사단 척후병 | - | hushed_tundra | slim/alex | |
| mor | 늪 뱃사공 | - | ashen_mire | wide/makena | |
| bori | 약초꾼 | - | ashen_mire | slim/ari | |
| gren | 늙은 광부 | - | hollow_deep | wide/steve | |
| edel | 교단 이탈자 | - | hollow_deep | slim/zuri | |
| seel | 종지기 기사 | - | fallen_belfry | slim/alex | 바닐라 철 흉갑 |
| lupo | 파편 밀수꾼 | - | fallen_belfry | wide/noor | |

**퀘스트 전용 (`quest_npcs.yml`, 2명)**

| id | 역할 | 지역 | 스킨 |
|---|---|---|---|
| brita | 갈대피리 마을 촌장 | whispering_fields | slim/makena |
| selma | 유리 상회 지부장 | glass_dunes | slim/noor |

바닐라 기본 스킨 9종을 36명이 나눠 쓴다. steve 하나를 ben, orban, bao, gord, norman, gren 6명이 함께 쓴다.

**예정이지만 아직 콘텐츠에 없는 NPC.** `quest_chapters.md` 에 따르면 4–7장에 수여자가 1명씩 더 필요하다(4명).
`WORLD.md` 의 마을 시설에도 상점·교관 NPC 자리가 있다. 갈대피리 잡화·빵집, 순례단 훈련사, 톱니골 대장간, 경비 초소 훈련사,
대상 바자, 호위대 훈련장, 보급 막사, 약초 상점, 재 사냥꾼 막사, 광부 조합 상점, 심연 길잡이, 종지기 병참, 마지막 종지기 기사로 약 14명이다.
이 설계의 규칙(§3 역할 표지, §4 종류 색)은 이들에게도 그대로 적용한다.

### 1.2 월드 홀로그램 목록 (피해 숫자 제외)

| 종류 | 코드 | 지금 모습 |
|---|---|---|
| NPC 이름표 | `npc/runtime/NpcEntities.plate` | `TextDisplay` 1개가 마네킹에 탄다. 기본 글꼴, 그림자, 배경 투명, 가운데 정렬, 높이 0.22, 보이는 거리 28. 1줄째 이름, 2줄째 아이콘과 역할(`c:muted`) |
| 퀘스트 표식 | `npc/runtime/QuestMarkers` | 플레이어별 `TextDisplay`(`showEntity`), 아이콘 글리프(받을 수 있음, 진행 중, 반복, 완료 보고) 2.4배, 1초마다 위아래로 흔들린다. 높이는 이름표 높이 + 줄 수×0.25 + 0.08 |
| 신전(웨이스톤) 이름 | `zone/WaystoneService.tickLabels` | 바닥 + 6.45, 2줄(`c:secondary` 신전 이름, `c:dim` 지역 이름), 1.6배, 그림자, 배경 투명. 플레이어가 40블록 안에 있을 때만 생긴다 |
| 땅에 떨어진 아이템 이름 | `item/drop/GroundDrops.spawnLabel` | 아이템 이름 1줄, 배경 ARGB(110,12,10,8), 0.75배, 높이 +0.55 |
| 훈련용 허수아비 | `combat/dummy/TrainingDummies` | 마네킹의 바닐라 `customName`("훈련용 허수아비 Lv.N"), 설명 줄, 250ms마다 바뀌는 DPS 줄 |
| 몹 이름표 | `mob/display/Nameplates` | 이 문서의 범위 밖. 2겹 글리프 이름표(뒤 판 + 0.015 앞 글자)의 본보기로만 쓴다 |

없는 것: 던전 균열 입구("보랏빛 장막")에는 이름이 없다. 마스코트 석상(`WORLD.md` §3.10)에는 명판이 없다.
추적 보드(`hud/runtime/TrackerBoard`)는 스코어보드라서 월드 홀로그램이 아니다.

### 1.3 실제 클라이언트에서 찍은 화면과 결함

1280×720, GUI 배율 2, 한국어. 비공개 서버 사본(포트 25571)에서 `tools/client` 로 찍었다.
화면은 `resourcepack/build/screens/npc/audit/`, `audit2/`, `audit3/` 에 있으며 아래 판단은 모두 화면을 직접 보고 적었다.

**NPC 이름표** (popo, brita, garon, mira, ivan, nuri를 3·8·16블록에서 찍음: `audit/10–12, 17–19, 21–23, 25–28`, `audit2/03–08, 12–14`, `audit3/02–03`)
1. 바닐라 기본 글꼴, 흰 글자에 그림자만 있고 바탕이 없다. 하늘과 풀밭 앞에서 글자 가장자리가 흐리다. 화면 글꼴(Galmuri)과도 다르다.
2. 3블록에서 너무 크다. brita의 역할 줄 "갈대피리 마을 촌장"은 가로 약 340px이다. 8블록에서는 작고, 16블록에서는 점 몇 개로 보여 읽을 수 없다(`audit3/02, 03`).
3. 역할 줄은 `c:muted` 회색이라 하늘 앞에서 대비가 낮다. 아이콘이 글자 왼쪽에 붙어 가운데 정렬이 어긋난다.
4. 높이가 0.22 하나로 고정이다. garon의 이름은 노점에 매단 랜턴 뒤에 숨는다(`audit/17, 18`). nuri의 이름표는 지붕 처마에 걸친다(`audit/28`).
5. 퀘스트 "!"는 2.4배라서 3블록에서 얼굴보다 크다(mira, `audit/21`). 16블록에서는 크기가 알맞다.
6. 상인, 시설, 교관, 주민을 이름표로 구별할 수 없다. 아이콘은 10px 남짓이라 8블록 밖에서는 보이지 않는다.

**스킨**
7. 36명 모두 바닐라 기본 스킨이다. 같은 얼굴이 여러 번 나오고, 지역과 역할이 옷에 드러나지 않는다.
8. ivan, seel은 바닐라 철 흉갑, orban은 바닐라 가죽 흉갑을 입는다. 바닐라 갑옷 무늬는 RESONA 장비와 어울리지 않는다.

**신전 이름** (`audit/13–15`, `audit2/09–11, 15`, `audit3/02–03`)
9. 바탕 없는 작은 글자다. 13블록에서 글자 높이가 약 8px이고, 27블록에서는 점으로 보인다. 광장 신전은 14블록 배경에서 읽을 수 없다.
10. 6블록 아래에서 보면 2줄째가 지붕 머릿돌과 겹친다(`audit2/10`). 높이 6.45가 루멘 광장 신전과 길섶 신전에 함께 맞지 않는다.

**훈련용 허수아비** (`audit3/04`)
11. 바닐라 이름 태그(회색 반투명 상자, 기본 글꼴)가 3블록에서 화면 폭의 3분의 1을 차지한다. 옆 허수아비의 태그와 겹쳐 읽기 어렵다.
    (`audit3/05` 의 8블록 화면은 카메라가 블록 안에 들어가 쓸 수 없었다.)

**대화 화면** (`audit/16, 24`)
12. 모든 NPC가 같은 초상을 쓴다. 두건 그림자 속에 눈이 빛나는 모습이라 마을 주민이 아니라 교단원이나 적처럼 보인다.
13. 화면 아래 플레이어 인벤토리에 "가방" 표기가 바닐라 글꼴 #404040으로 찍힌다(§7과 같은 결함).

**상점 화면** (`audit/20`, 항구 시장 무구점)
14. 제목 "항구 시장 무구점"은 바닐라 기본 글꼴 흰색이다. 자체 화면은 Galmuri 제목 글꼴을 쓰므로 둘이 섞여 보인다.
15. "가방"(바닐라 키 `container.inventory`)은 바닐라 위치(8, 높이−94)에 기본 글꼴 #404040, 그림자 없이 찍힌다.
    금색 탭 위에 놓여 대비가 낮고 글꼴도 다르다.

---

## 2. 스킨 적용 방식 검증 (실제 클라이언트)

| 확인 | 결과 | 화면 |
|---|---|---|
| 바닐라 명령으로 팩 텍스처 마네킹 소환 | 통과 | `audit/05, 06` |
| wide 모델 = 팔 4px, slim 모델 = 팔 3px | 통과 | `audit/05, 08` |
| 2겹(모자, 겉옷) 부위가 입체로 덧그려짐 | 통과(모자 챙, 겉옷 허리띠) | `audit/05, 06` |
| 128×128 텍스처 | 그려진다. 두 배 밀도(1px 체크 무늬가 보임) | `audit/07` |
| 팩에 없는 텍스처 이름 | 자홍·검정 체크 무늬. 그래서 `PackTextures` 검사가 꼭 필요하다 | 시험 중 확인 |
| 플러그인 경로: 번들 팩에 `popo.png`(slim), `garon.png`(wide) 추가 | 두 NPC가 그 스킨으로 보였다 | `audit2/04`, `audit/18` |

엔티티는 바닐라 `minecraft:mannequin` 이다. 프로필에 이름·UUID가 없으므로 Mojang 조회가 일어나지 않는다.

**데이터 형식 (확인한 그대로)**

```
# 바닐라 명령 (시험용)
summon minecraft:mannequin ~ ~ ~ {profile:{texture:"resona:entity/npc/test_wide",model:"wide"},hide_description:1b,immovable:1b}

# 플러그인이 만든 NPC (/data get entity <npc> profile)
{texture: "resona:entity/npc/garon", model: "wide"}          # 팩 스킨이 있을 때
{texture: "minecraft:entity/player/slim/alex", model: "slim"} # 없을 때(mira)
```

- 프로필 필드: `texture`(텍스처 id, 클라이언트는 `assets/<ns>/textures/<path>.png` 로 찾는다), `model`(`slim` 또는 `wide`, `default` 는 wide의 별칭).
  `cape`, `elytra` 도 쓸 수 있으나 NPC에는 쓰지 않는다.
- Paper 코드: `ResolvableProfile.resolvableProfile().skinPatch(p -> p.body(Key.key("resona:entity/npc/<id>")).model(SkinModel.SLIM | CLASSIC)).build()`
  (`NpcEntities.profile`, 이미 있다).
- 콘텐츠: `skin: {model: slim|wide, fallback: <바닐라 9종>, texture: <생략하면 resona:entity/npc/<id>>}`. 코드는 바꿀 필요가 없다.
- 팩 파일: `assets/resona/textures/entity/npc/<id>.png`. 서버는 시작할 때 플러그인 jar 안의 `pack/resona-pack.zip` 을 읽어 있는 텍스처만 쓴다.
  그러므로 팩을 먼저 빌드하고 jar를 빌드해야 하며, 둘은 언제나 한 쌍으로 빌드한다. 실행 중에는 `/rpgnpc reload-skins` 로 다시 입힌다.

---

## 3. 스킨 미술 방향

### 3.1 형식

- 64×64 RGBA, 바닐라 밀도. 128×128도 그려지지만 쓰지 않는다. 1px이 바닐라의 절반 크기가 되어, 64×32 장비 텍스처와
  RESONA 갑옷(`docs/ART.md` 장비 밀도)과 나란히 섰을 때 밀도가 어긋난다.
- 1겹(몸)은 모두 불투명(알파 255)이다. 2겹(모자, 겉옷, 소매, 바지 덧층)은 알파 0 또는 255만 쓴다. 반투명 픽셀은 클라이언트가 잘라 낸다.
- slim은 팔 3px 영역만 칠하고, 4열째(바닐라 wide 영역)는 비운다.
- 외곽선을 따로 긋지 않는다. 몸의 부위 경계는 명도 2단계 이상 차이로 나눈다(ART.md 그림자 규칙과 같다).
- 빛은 위에서 온다. 각 면의 위 2px을 한 단계 밝게, 아래 2px을 한 단계 어둡게 칠한다. 앞·뒤·옆 면이 같은 높이에서 이어지게 한다.

### 3.2 색: `palette.yml` 에 `character:` 묶음 추가

지금 팔레트에는 피부, 머리, 옷감 램프가 없다. 아래 묶음을 더한다(어두움 → 밝음, 4단계, 1번부터 센다).
이 값들은 초안이며 SKINS 갈래가 미리보기에서 서로 나란히 놓고 확정한다.

```yaml
character:
  skin_a:      ["#6b4a3e", "#a8786a", "#d9a894", "#f2d3c1"]   # 밝은 피부
  skin_b:      ["#5e3b2c", "#9a6347", "#cf9670", "#ecc3a0"]
  skin_c:      ["#4a2e20", "#7f4f33", "#b07a52", "#d6a57a"]
  skin_d:      ["#3a2217", "#66402a", "#94623f", "#bf8a5f"]
  skin_e:      ["#24140e", "#43281b", "#6a442e", "#8f6447"]   # 어두운 피부
  hair_dark:   ["#141012", "#2a2124", "#3f3335", "#5a4b4b"]
  hair_brown:  ["#23150e", "#44291a", "#6b4429", "#94653d"]
  hair_auburn: ["#2e120c", "#5e2616", "#93421f", "#c26a35"]
  hair_blond:  ["#5a4020", "#957037", "#cfa75a", "#f0d590"]
  hair_grey:   ["#3c3a3a", "#6c6966", "#a19d97", "#d8d4cc"]
  dye_indigo:  ["#151a33", "#283660", "#415a92", "#7a90c0"]
  dye_moss:    ["#1c2614", "#35482a", "#587245", "#8aa06e"]
  dye_ochre:   ["#3d2a0e", "#6e4c1b", "#a8792e", "#d6aa5c"]
  dye_slate:   ["#1f2429", "#3c454e", "#63707b", "#97a2aa"]
  dye_linen:   ["#6e6553", "#a39a84", "#d3cbb4", "#f0ead8"]
```

옷감은 위 `dye_*` 와 기존 `material.leather`, `material.cloth`, `material.wood`, `material.bronze`, `material.steel`, `material.ash` 를 쓴다.
`cyan` 은 공명, `vio` 는 불협과 적을 뜻하므로 옷 바탕색에 쓰지 않는다. 예외는 교단과 이어진 인물(edel)의 바랜 보라 안감 2px 정도다.

### 3.3 16블록에서 역할 구별하기

16블록에서 마네킹은 화면에서 약 64px 높이이고, 스킨 1px은 화면 약 2px이다. 작은 무늬는 사라지므로 역할은 큰 면의 색 배치와 머리 위 모양으로 알린다.
아래 표지는 역할마다 하나씩이고, 서로 섞지 않는다.

| 종류 | 대상 아이콘 | 표지 (16블록에서 보이는 것) |
|---|---|---|
| 상인 | merchant, market, blacksmith | 앞치마. 몸통 앞면 가운데 6×10px과 다리 위쪽을 바탕옷보다 2단계 밝은 한 색으로 덮는다(2겹 겉옷). 대장장이는 가죽 앞치마 |
| 시설 | banker, guild, guide | 무릎까지 오는 어두운 긴 겉옷(바지 2겹 위쪽 6px까지 이어짐)과 금단추 한 줄(gold.4) |
| 교관 | trainer | 어깨에서 반대쪽 허리로 내려가는 사선 띠 3px, 담당 직업 색(아래). 손에 그 직업 무기 |
| 균열 | rift | 겉옷 가장자리에 vio.3 띠 1px, 손에 등불(바닐라 `soul_lantern` 아닌 RESONA 아이템) |
| 경비·기사 | (seel, isu, 예정 경비) | 바닐라 갑옷 대신 RESONA 갑옷 아이템을 장비 칸에 입힌다(§3.6) |
| 주민 | 아이콘 없음 | 지역 옷과 모자(§3.4). 앞치마·긴 겉옷·사선 띠를 쓰지 않는다 |

직업 색(교관 띠): 선봉 `hp.3`, 추적자 `rarity.uncommon.3`, 비전술사 `rarity.rare.3`, 성가대 `rarity.set.3`, 파공자 `rarity.legendary.3`, 선무사 `rarity.mythic.3`.
ivan(직업 교관, 전 직업)은 금색 `gold.4` 띠를 쓴다.

몸 크기 차이(`scale`)는 아이에게만 쓴다(lu 0.72, popo 0.75, tali 0.85). 어른 NPC의 크기를 바꿔 역할을 나타내지 않는다.

### 3.4 지역별 방향

| 지역 | 바탕색 | 옷 겹 | 모양 단서 |
|---|---|---|---|
| 루멘 항구 | dye_linen, dye_indigo, gold 포인트 | 흰 셔츠 위 남색 조끼, 선원은 가로 줄무늬(2px 간격, 16블록에서는 남색 면으로 보이게 줄 폭 2px 유지) | 선원 모자, 머릿수건 |
| 속삭이는 들판 | dye_ochre, dye_moss, dye_linen | 리넨 셔츠, 이끼색 바지, 짚 색 허리띠 | 밀짚모자, 갈대 모자 |
| 녹슨 숲 | material.rust, material.leather, material.cloth | 두꺼운 가죽 앞판, 소매 걷어 올림, 장갑 | 작업 고글(모자 2겹 이마 띠), 짧은 챙 모자 |
| 유리 사구 | dye_linen, dye_ochre, material.bronze | 헐렁한 겉옷, 허리 띠 천 2겹 | 머리를 감싼 천(모자 2겹), 얼굴 아래를 가리는 천 |
| 침묵의 설원 | dye_slate, dye_indigo, hair_grey(털) | 누빈 겉옷, 깃과 소맷부리에 털 2겹 | 털모자 |
| 잿빛 늪 | material.ash, dye_moss, material.leather | 기름 먹인 겉옷, 허벅지까지 오는 장화 | 두건 |
| 공허 심연 | dye_slate, material.ash, cyan 불빛 1점 | 작업복, 무릎 덧댐 | 광부 모자(이마에 cyan.4 등불 2×1px) |
| 무너진 종탑 | material.bronze, gold, ink | 종지기는 청동 단추와 띠, 교단 이탈자는 바랜 보라 안감 | 기사는 RESONA 갑옷, 밀수꾼은 낮게 눌러쓴 두건 |

**다른 작품의 인물을 베끼지 않는다.** 유명 게임·만화 인물을 알아볼 수 있는 옷 조합, 머리 모양, 상징 무늬를 쓰지 않는다.
옷은 위 지역 팔레트와 역할 표지에서 출발해 그린다. 검수 때 "누구 닮았다"는 말이 나오면 다시 그린다.

### 3.5 NPC별 설계 (초안)

| id | 모델 | 피부/머리 | 옷 | 모자·손 |
|---|---|---|---|---|
| garon | wide | skin_c / hair_dark 짧은 머리 | 남색 조끼, 가죽 앞치마 | 손에 RESONA 한손검 |
| emi | slim | skin_b / hair_auburn 묶은 머리 | 리넨 셔츠, 남색 앞치마 | 머릿수건 |
| pio | wide | skin_d / hair_brown | 이끼색 셔츠, 리넨 앞치마, 허리에 병 3개(2겹) | - |
| ben | wide | skin_a / hair_grey | 황토색 셔츠, 남색 앞치마 | - |
| rahim | wide | skin_e / hair_dark 수염 | 리넨 셔츠, 남색 앞치마, 금 허리띠 | 손에 장부 |
| masa | slim | skin_c / hair_dark 단발 | 리넨 셔츠, 이끼색 앞치마 | - |
| cecil | slim | skin_e / hair_dark 올림머리 | 남색 긴 겉옷, 금단추 | - |
| orban | wide | skin_d / hair_brown 수염 | 걷은 소매, 두꺼운 가죽 앞치마(바닐라 흉갑 제거) | 손에 망치 |
| felix | wide | skin_b / hair_blond | 남색 긴 겉옷, 금단추, 길드 휘장 2×2(gold.5) | - |
| nuri | slim | skin_a / hair_brown 땋은 머리 | 슬레이트 긴 겉옷, 금단추 | 손에 종이 묶음 |
| ivan | wide | skin_c / hair_grey 짧은 머리 | 슬레이트 바지, 금색 사선 띠 | 바닐라 철 흉갑 대신 RESONA 경갑, 손에 교습용 검 |
| zaha | slim | skin_e / hair_dark | 짙은 잉크색 긴 겉옷, vio.3 가장자리 | 손에 등불 |
| mira | slim | skin_a / hair_auburn | 남색 긴 겉옷(바닷바람에 맞춰 짧은 망토 2겹) | 손에 망원경 |
| bao | wide | skin_d / hair_grey 수염 | 남색 줄무늬 셔츠, 걷은 바지 | 선원 모자 |
| esa | slim | skin_b / hair_blond | 리넨 셔츠, 이끼색 조끼 | 밀짚모자, 낚싯대 |
| lu | slim | skin_c / hair_brown | 남색 줄무늬 셔츠, 짧은 바지 | - |
| tobi | wide | skin_b / hair_brown | 황토색 셔츠, 가죽 조끼 | 손에 고삐 |
| kasim | wide | skin_e / hair_dark | 가죽 조끼, `rarity.legendary.3` 사선 띠 | 손에 RESONA 채찍 |
| haneui | slim | skin_a / hair_dark 올림머리 | 리넨 겉옷, `rarity.mythic.3` 사선 띠 | 손에 RESONA 부채 |
| popo | slim | skin_b / hair_auburn | 이끼색 셔츠, 짚 색 허리띠 | 밀짚모자, 목동 지팡이 |
| gord | wide | skin_a / hair_grey | 리넨 셔츠, 밀가루 묻은 앞판(dye_linen.4 얼룩 2곳) | - |
| ona | slim | skin_c / hair_brown 긴 머리 | 리넨 순례복, 황토색 띠 | 갈대 모자 |
| dorka | slim | skin_b / hair_auburn | 가죽 조끼, 녹 색 셔츠, 선봉색 사선 띠 | 손에 도끼 |
| pippin | wide | skin_a / hair_blond | 걷은 소매, 가죽 앞판, 도구 띠 | 작업 고글 |
| ibra | slim | skin_d / hair_dark | 헐렁한 리넨 겉옷, 청동 띠 | 머리 감싼 천, 측량 막대 |
| tali | wide | skin_d / hair_dark | 황토색 겉옷, 리넨 띠 천 | 얼굴 가리개 천 |
| norman | wide | skin_a / hair_grey 수염 | 누빈 슬레이트 겉옷, 털 깃, 선무사색 사선 띠 | 털모자, 부채 |
| isu | slim | skin_b / hair_brown | 남색 누빈 겉옷 | RESONA 설원 경갑 |
| mor | wide | skin_c / hair_dark | 기름 먹인 재색 겉옷, 장화 | 두건, 삿대 |
| bori | slim | skin_a / hair_brown | 이끼색 겉옷, 허리 약초 주머니 | 두건 |
| gren | wide | skin_d / hair_grey | 슬레이트 작업복, 무릎 덧댐 | 광부 모자 |
| edel | slim | skin_a / hair_grey 짧은 머리 | 재색 겉옷, 바랜 보라 안감 | - |
| seel | slim | skin_c / hair_dark | (갑옷 아래) 청동 띠 | RESONA 종탑 중갑(`heavy_chest_belfry` 등) |
| lupo | wide | skin_b / hair_auburn | 잉크색 겉옷, 가죽 띠 | 낮은 두건 |
| brita | slim | skin_a / hair_grey 올림머리 | 이끼색 겉옷, 황토색 숄 | 갈대 모자 |
| selma | slim | skin_d / hair_dark | 리넨 겉옷, 금 띠, 청동 단추 | 머리 감싼 천 |

같은 지역에서 피부와 머리 조합이 겹치지 않게 했다. 콘텐츠에 들어올 예정 NPC도 이 표에 한 줄씩 더한다.

### 3.6 모자와 갑옷

- **모자**: 머리 칸에 RESONA 모델 아이템(`equipment: {head: {model: straw_hat}}`, 종류 MODEL)을 입힌다. 만들 모델: `straw_hat`, `reed_hat`, `sailor_cap`,
  `fur_cap`, `miner_helmet`, `work_goggles`, `head_wrap`, `drover_hood`. 모자 2겹만으로 충분한 경우(머릿수건)는 모델을 쓰지 않는다.
  **미확인**: 머리 칸의 아이템 모델이 마네킹에서 `head` 표시 변환으로 그려지는지 아직 클라이언트에서 보지 않았다. SKINS 갈래가 첫 작업으로 확인한다.
- **갑옷**: ivan, isu, seel은 바닐라 철·가죽 흉갑을 빼고 RESONA 갑옷 아이템(종류 ITEM)을 입힌다. RESONA 갑옷이 마네킹에 장비 텍스처로 그려지는지도
  **미확인**이다. 그려지지 않으면 갑옷을 스킨 2겹에 직접 그린다.

### 3.7 파일 배치와 이름

| 파일 | 내용 |
|---|---|
| `resourcepack/npc_skins.yml` | NPC별 선언: `<id>: {model: slim\|wide, region: <zone>, kind: <종류>, src: textures/entity/npc/<id>.png}` |
| `resourcepack/textures/entity/npc/<id>.png` | 원본 64×64. 파일 이름은 NPC id와 같다. 표정이나 계절 변형은 만들지 않는다 |
| `tools/pack/rpack/skins.py` | 빌드 단계. 선언을 읽어 `assets/resona/textures/entity/npc/<id>.png` 로 복사하고 검사한다: 크기 64×64, 1겹 불투명, 알파 0/255, slim 4열 비움, 모든 색이 팔레트에 있음, 선언 id가 `content/npcs` 에 있음 |
| `tools/pack/build.py` | 단계 호출 1줄 추가(`build_npc_skins(ctx)`, `build_equipment` 다음) |
| `tools/pack/preview_skins.py` | 미리보기: NPC별 앞·옆·뒤 8배, 지역별 나란히 보기, 64px 높이로 줄인 "16블록" 보기 |

선언에 없는 PNG가 `resourcepack/textures` 에 있으면 기존 검사기가 오류를 낸다. 그러므로 그림을 넣을 때 선언도 같이 넣는다.

---

## 4. NPC 이름표

### 4.1 구조

몹 이름표와 같은 2겹 방식을 쓴다. 한 `TextDisplay` 안에서 글리프끼리 겹치면 깊이 다툼이 생기므로,
**뒤 판**(글리프 판) 디스플레이와 **앞 글자** 디스플레이를 따로 두고 앞 글자를 0.015 앞으로 옮긴다. 둘 다 배경 투명, 그림자 없음, 밝기 15, 가운데 기준 빌보드.
판의 가로 길이는 `GlyphLine`(픽셀 단위 배치, 2의 거듭제곱 폭 조각)으로 글자 폭에 맞춘다.

판 글리프는 새 글꼴 `resona:plate` 에 둔다(`resourcepack/glyphs/plate.yml`, 생성기 `tools/pack/gen/plates.py`). 모든 글리프는 256px 이하다.

```
 ┌◆────────────────◆┐   ◆ = 종류 색 보석(3×3), 판 위 테 1px gold.3
 │   가론            │   이름: 제목 글꼴(Galmuri11) ui.4
 │  [아이콘] 무기상   │   역할: 본문 글꼴(Galmuri9) 종류 색 밝은 단계
 └──────────────────┘   바탕 ink.2, 테두리 ink.1, 안쪽 위 1px ink.4
```

- 바탕 `ink.2`, 테두리 `ink.1`, 위 안쪽 1px `ink.4`(빛), 위 테 1px `gold.3`. 양 끝에 종류 색 보석.
- 이름은 `resona:screen/heading_*` 계열과 같은 Galmuri11, 색 `ui.4`(TEXT). 역할 줄은 Galmuri9, 종류 색의 밝은 단계.
- 아이콘(기존 `icon.npc_*`, 9–10×9)은 역할 줄 앞에 두고 아이콘과 글자를 합친 폭을 가운데에 맞춘다. 지금처럼 왼쪽으로 쏠리지 않는다.
- 좌우 여백 4px, 위아래 여백 2px. 역할 줄이 이름보다 길면 판은 역할 줄 폭을 따른다.
- 역할 문구는 짧게 쓴다(한글 8자 이하 권장). "갈대피리 마을 촌장"처럼 긴 것은 그대로 두되 판 폭 상한 160px을 넘으면 말줄임 대신 글꼴을 줄이지 않고 판을 넓힌다.

### 4.2 종류 색

종류는 아이콘으로 정하고, 아이콘이 없는 NPC는 주민이다. 경비·기사처럼 아이콘으로 정할 수 없는 NPC는 `modules/npc.yml` 의 덮어쓰기(§4.5)로 정한다.

| 종류 | 아이콘 | 보석 | 역할 글자 |
|---|---|---|---|
| 상인 | merchant, market, blacksmith | gold.4 | gold.5 |
| 시설 | banker, guild, guide | feedback.info(#7fb8f0) | mp.4 |
| 교관 | trainer | hp.3 | hp.4 |
| 균열 | rift | vio.4 | vio.5 |
| 경비·기사 | (덮어쓰기) | material.steel.3 | material.steel.4 |
| 주민 | 없음 | parch.4 | parch.5 |

`cyan` 은 신전(공명)에만 쓴다(§5).

### 4.3 거리별 모습

TextDisplay는 거리와 함께 작아지므로 크기가 다른 판 세 벌을 만들고 플레이어마다 하나만 보여 준다(`visibleByDefault=false`, `showEntity`).
720p, 시야각 70 기준으로 계산했다(배율 1에서 글꼴 1px = 0.025블록, 화면 px ≈ 블록 크기 / 거리 × 514).

| 단계 | 거리(들어갈 때/나올 때) | 배율 | 내용 | 이름 글자 높이(화면) |
|---|---|---|---|---|
| 가까이 | 0–8 (8.5에서 나감) | 0.6 | 이름 + 아이콘·역할 두 줄 | 3블록 28px, 8블록 11px |
| 중간 | 8–18 (7.5에서 들어오고 18.5에서 나감) | 1.2 | 아이콘 + 이름 한 줄 | 8블록 21px, 18블록 9px |
| 멀리 | 18–32 (17.5에서 들어옴) | 2.0 | 보석 + 이름 한 줄 | 18블록 16px, 32블록 9px |

32블록 밖에서는 보이지 않는다. 단계가 바뀔 때 글자 크기가 두 배 가까이 뛰지만, 움직이는 중에만 일어나므로 받아들인다.
더 매끄럽게 하려면 단계를 넷으로 늘린다(NPC당 디스플레이 2개 추가).

판 위치: 이름표 아래 끝을 머리 위 `height`(기본 0.22)에 둔다. 판 높이(블록)는 가까이 0.33, 중간 0.40, 멀리 0.66이다.

### 4.4 퀘스트 표식 자리

퀘스트 표식은 지금처럼 `QuestMarkers` 하나만 맡는다. 이름표 안에는 퀘스트 아이콘을 넣지 않는다.
표식은 그 플레이어가 보는 단계의 판 위 끝에서 0.06 위에 둔다. 단계가 바뀌면 표식도 그 높이로 옮긴다(흔들림 패킷이 이미 1초마다 위치를 보낸다).

| 단계 | 표식 배율 | 표식 높이(이름표 기준) |
|---|---|---|
| 가까이 | 1.0 | 0.33 + 0.06 |
| 중간 | 1.6 | 0.40 + 0.06 |
| 멀리 | 2.4 | 0.66 + 0.06 |

가까이에서 1.0배이면 "!"가 얼굴보다 작아진다(지금 2.4배는 3블록에서 너무 크다, 결함 5). 표식 탐색 거리 48은 그대로 둔다.

### 4.5 NPC별 덮어쓰기

차양, 처마, 랜턴에 가리는 NPC를 위해 `modules/npc.yml` 에 덮어쓰기 표를 둔다. 콘텐츠 파일(`content/npcs`)은 SKINS 갈래가 고치므로 여기에 넣지 않는다.

```yaml
nameplate:
  npc:
    garon: {height: 0.05}        # 매단 랜턴 아래로
    nuri:  {height: 0.05}        # 처마 아래로
    seel:  {kind: guard}
    isu:   {kind: guard}
```

### 4.6 문구

`lang/ko_kr/npc.yml` 의 `npc.plate.*` 는 색 태그만 남기고 아이콘 자리를 판 생성 코드가 맡는다. 이름과 역할 외의 글자(괄호, 점)는 넣지 않는다.

---

## 5. 월드 홀로그램 통일 양식

모든 월드 글자는 §4의 판 방식(뒤 판 + 앞 글자, `resona:plate` 글꼴, Galmuri)을 쓴다. 공통 코드는 새 패키지 `gg.resona.ui.world` 에 둔다.

- `WorldPlate`: 뒤 판과 앞 글자 디스플레이 한 쌍을 만들고 지우는 도구. 입력은 줄 목록(글꼴, 색, 아이콘), 보석 색, 배율, 위치.
- `PlateBands`: 거리 단계와 히스테리시스, 플레이어별 `showEntity`/`hideEntity` 를 10틱마다 맞추는 도구.
- `PlateStyle`: 종류별 보석 색과 글자 색(§4.2, 아래 표).

| 종류 | 보석 | 1줄 | 2줄 | 배율과 거리 | 위치 |
|---|---|---|---|---|---|
| NPC 이름표 | 종류 색 | 이름 ui.4 | 아이콘 + 역할 | §4.3 | 머리 위 |
| 신전 이름 | cyan.4 | 신전 이름 cyan.5 | 지역 이름 parch.4 | 가까이(0–14) 1.4배 두 줄, 멀리(14–48) 3.0배 신전 이름만 | 지붕 맨 위 블록보다 1.0 위. `ShrinePlanner` 가 신전 모양별 높이를 넘긴다 |
| 땅에 떨어진 아이템 | 등급 색 3단계 | 아이템 이름(본문 글꼴, 등급 색 4단계) | - | 한 단계, 0.75배, 보이는 거리 22 | 아이템 위 0.55 |
| 훈련용 허수아비 | steel.3 | "훈련용 허수아비" ui.4 + "Lv.N" gold.5 | DPS 값(본문 글꼴) | 가까이(0–10) 0.8배, 중간(10–24) 1.4배 이름만 | 머리 위. 바닐라 `customName` 은 끈다 |
| 균열 입구 (예정) | vio.4 | 던전 이름 vio.5 | 권장 레벨 parch.4 | 신전과 같음 | 장막 위 |
| 석상 명판 (예정) | gold.4 | 석상 이름 | - | 한 단계 1.0배, 보이는 거리 16 | 받침돌 앞면 위 (빌보드 대신 고정 방향) |

- 신전은 플레이어가 그 신전을 이미 활성화했는지에 따라 보석만 바꿀 수 있다(활성 cyan.4, 미활성 ui.2). 판과 글자는 같다.
- 허수아비의 DPS 줄은 250ms마다 앞 글자만 바꾼다. 뒤 판은 가장 긴 값("DPS 999,999") 폭으로 고정해 판이 출렁이지 않게 한다.
  두 허수아비 이름표가 겹치는 것은 배치 간격 문제이므로, 허수아비 사이를 4블록 이상 두거나 이름표 높이를 서로 다르게 한다.
- 균열 입구와 석상 명판은 양식만 정한다. 실제 적용은 던전과 월드 건설 담당이 `gg.resona.ui.world` 를 불러 쓴다.

---

## 6. 대화 초상

### 6.1 형식

- 크기 48×48, GUI 1px = 글리프 1px(`screen.portrait.<id>`, 위 끝 y 23, x −56, 틀 `screen.portrait.frame` 안).
- 한 NPC의 표정은 한 장의 가로 띠에 둔다: 48×48 칸 최대 5개, 폭 240px로 256px 제한 안이다. bitmap 공급자 한 개에 문자 여러 개를 배정한다.
- 구도: 머리와 어깨, 3/4 측면, 얼굴은 오른쪽(대사 글이 있는 쪽)을 본다. 눈높이는 위에서 18–20px. 머리 위 여백 3px 이상.
- 빛은 왼쪽 위에서 온다. 바깥선은 인물 실루엣에만 `ink.1`. 배경은 지역 색 2단계 세로 그러데이션(어두운 쪽 아래), 무늬를 넣지 않는다.
- 스킨과 같은 얼굴, 머리, 옷 색을 쓴다(§3.5). 초상과 월드 모습이 다르면 안 된다.
- 팔레트 밖 색을 쓰지 않는다. 반투명 없음.

### 6.2 표정

| 키 | 쓰임 |
|---|---|
| (없음) | 기본, 담담한 얼굴 |
| `smile` | 반가움, 고마움 |
| `worry` | 걱정, 부탁 |
| `angry` | 화남, 경고 |
| `surprise` | 놀람 |

모든 NPC는 기본 표정 1장을 갖는다. 표정 변형은 퀘스트 수여자와 대사 노드가 많은 NPC(brita, selma, mira, ivan, zaha, edel, seel 등)에만 그린다.
대화 노드에 `mood: worry` 를 쓰면 `screen.portrait.<id>.worry` 를 찾는다.

### 6.3 대체 순서

`<id>.<mood>` → `<id>` → `generic_<종류>` → `unknown` 순서로 있는 글리프를 쓴다.

- `screen.portrait.generic_<종류>` 6장: 상인(앞치마 어깨), 시설(긴 겉옷 깃과 금단추), 교관(사선 띠), 균열(vio 가장자리), 경비(투구 없는 갑옷 어깨), 주민(리넨 셔츠).
  얼굴은 그리지 않고 어깨와 옷만 보이게 아래쪽 2/3를 채운다.
- `screen.portrait.unknown` 은 다시 그린다. 지금의 두건 속 빛나는 눈은 적처럼 보인다(결함 12). 새 그림은 눈 없는 중립 흉상 실루엣, `parch` 계열, 배경 `ink.3`.
- 팩 검사에 경고(오류 아님)를 더한다: 대화 화자이거나 퀘스트 수여자인데 `screen.portrait.<id>` 가 없는 NPC.

---

## 7. 상점·컨테이너 "가방" 표기

- `resourcepack/src/assets/minecraft/lang/ko_kr.json`, `en_us.json` 의 `container.inventory` 를 빈 문자열로 둔다. 바닐라가 #404040 기본 글꼴로 찍는 글자가 사라진다.
- 플러그인 메뉴(`gg.resona.ui.menu.Menu.title`)와 자체 화면 중 아래에 플레이어 인벤토리를 보이는 것(`Screen.Frame.INVENTORY`)은 제목 문자열 안에
  "가방"을 직접 그린다. 본문 글꼴의 해당 줄 공급자(6줄 상자 높이 222: `resona:screen/body_130`, 3줄 상자 높이 168: `body_76`)로 x 8에 놓는다.
  색은 `parch.5`, 그림자 없음. 아래 판(금색 탭)과 대비가 4.5:1 이상인지 미리보기에서 확인한다.
- 상점 제목(`economy.shop.title`, 예: "항구 시장 무구점")은 Galmuri 제목 글꼴 `heading_5`, 색 `gold.5` 로 바꾼다. 자체 화면 제목과 같은 글꼴이 된다.
- 플러그인이 그리지 않는 바닐라 컨테이너(상자, 화로 등)에서는 "가방" 글자가 없어진다. 인벤토리 칸 모양만으로 충분하다고 보고, 그림 안에 글자를 굽지 않는다
  (글자를 그림에 넣으면 언어를 바꿀 수 없다).

---

## 8. 성능

- NPC 하나당 엔티티: 마네킹 1, 이름표 디스플레이 6(3단계 × 2겹), 퀘스트 표식은 그 NPC 퀘스트가 있는 플레이어마다 1. 루멘 항구 19명이면 약 133개다.
  디스플레이는 글자가 바뀌지 않으면 틱 비용이 없다. 흔들림과 허수아비 DPS만 갱신 패킷을 보낸다.
- 단계 맞추기는 10틱마다, 플레이어별로 40블록 안 NPC만 거리 비교한다. 플레이어 100명, NPC 40명이어도 한 번에 4천 번 미만의 거리 계산이다.
  히스테리시스 덕분에 경계에 선 플레이어에게 표시·숨김 패킷이 반복되지 않는다.
- 신전 이름은 지금처럼 40블록 안에 플레이어가 있을 때만 만든다.
- 글꼴 메모리: Galmuri 높이별 공급자 하나가 클라이언트 메모리 약 5MB다. 판 글꼴은 bitmap 공급자만 쓰고, 이름·역할 글자는 이미 있는 `heading_5`,
  `body_22` 같은 공급자를 다시 쓴다. 새 TTF 높이를 더하지 않는다.
- 팩 크기: 스킨 36장 × 약 3KB, 초상 띠 약 40장 × 약 4KB, 판 글리프 약 20KB. 합쳐 300KB 아래다.

---

## 9. 남은 문제

- 머리 칸 모델 아이템(모자)과 RESONA 갑옷이 마네킹에 그려지는지 클라이언트에서 확인하지 않았다(§3.6).
- 서버가 플레이어에게 리소스 팩을 보내는 설정이 없으면 스킨, 판, 초상 모두 보이지 않는다. 팩 배포는 이 문서 범위 밖이며 따로 확인한다.
- §4.3 단계별 배율과 §5 신전 높이는 계산값이다. 구현 뒤 3·8·16·32블록 화면으로 다시 맞춘다.
- 예정 NPC 약 18명(§1.1)은 콘텐츠가 들어온 뒤 §3.5 표에 더한다.

---

## 10. 구현 갈래와 맡는 파일

세 갈래는 서로 다른 파일만 고친다. 다른 모듈 담당과 겹칠 수 있는 파일은 "겹침"에 적었다. 공통 순서: 팩 빌드(`tools/pack/build.py --strict`) 다음 jar 빌드.

### SKINS (스킨, 모자, 갑옷 입히기)

| 파일 | 작업 |
|---|---|
| `resourcepack/palette.yml` | `character:` 묶음 추가(§3.2) |
| `resourcepack/npc_skins.yml` (새 파일) | NPC별 선언 |
| `resourcepack/textures/entity/npc/*.png` (새 파일) | 스킨 원본 36장 |
| `tools/pack/rpack/skins.py` (새 파일) | 빌드 단계와 검사 |
| `tools/pack/build.py` | `build_npc_skins(ctx)` 호출 1줄 |
| `tools/pack/preview_skins.py` (새 파일) | 미리보기 |
| `resourcepack/items/npc_hats.yml`, 모자 모델·텍스처 (새 파일) | §3.6 모자 아이템 |
| `plugin/src/main/resources/content/npcs/*.yml` | `skin:`, `equipment:` 키만. 다른 키는 고치지 않는다 |

겹침: `palette.yml`, `build.py` 는 미술 작업 흐름도 고친다. 한 줄 단위로 더하고 기존 줄은 건드리지 않는다.

### PLATES (NPC 이름표, 퀘스트 표식 자리, 모든 월드 홀로그램, 가방 표기)

| 파일 | 작업 |
|---|---|
| `resourcepack/glyphs/plate.yml`, `tools/pack/gen/plates.py` (새 파일) | `resona:plate` 판 글리프 |
| `tools/pack/build.py` 의 `GENERATORS` 목록 | `"gen.plates"` 1개 추가 |
| `plugin/src/main/java/gg/resona/ui/world/*` (새 패키지) | `WorldPlate`, `PlateBands`, `PlateStyle` |
| `npc/runtime/NpcEntities.java` | `plate`, `plateText`, `display` 부분 |
| `npc/runtime/QuestMarkers.java`, `npc/runtime/NpcRuntime.java` | 표식 높이·배율, 단계 맞추기 호출 |
| `plugin/src/main/resources/modules/npc.yml` | `nameplate` 단계 설정과 `nameplate.npc` 덮어쓰기 |
| `plugin/src/main/resources/lang/ko_kr/npc.yml` (`npc.plate.*`) | 이름표 문구 |
| `zone/WaystoneService.java` 의 `tickLabels`, `zone/worldgen/ShrinePlanner.java` 의 `LABEL_DY`·`LABEL_SCALE`, `lang/ko_kr/zone.yml` 의 `zone.waystone.label` | 신전 이름 |
| `item/drop/GroundDrops.java` 의 `spawnLabel` | 아이템 이름 |
| `combat/dummy/TrainingDummies.java` 의 이름 부분 | 허수아비 판 |
| `resourcepack/src/assets/minecraft/lang/ko_kr.json`, `en_us.json` 의 `container.inventory` | 빈 문자열 |
| `ui/menu/Menu.java` 의 `title`, `ui/screen/Screen.java` 의 INVENTORY 틀 제목 | "가방" 그리기 |
| `lang/ko_kr/economy.yml` 의 `economy.shop.title` | 상점 제목 글꼴과 색 |

겹침: zone, item, combat, ui, economy 모듈 담당이 같은 파일을 고칠 수 있다. 위에 적은 메서드와 키만 고친다.
`DialogueScreen.java` 는 고치지 않는다.

### PORTRAITS (대화 초상)

| 파일 | 작업 |
|---|---|
| `resourcepack/glyphs/screen.yml` 의 `screen.portrait.*` 줄 | 초상 선언(틀 `screen.portrait.frame` 은 고치지 않는다) |
| `resourcepack/glyphs/portraits.yml` (새 파일, 선언이 많아지면 `screen.yml` 대신) | NPC별 띠 선언 |
| `tools/pack/gen/portraits.py` 또는 `tools/pack/art/npc_portraits.py` (새 파일) | 초상 그림, `generic_*` 6장, 새 `unknown` |
| `tools/pack/build.py` 의 `GENERATORS` 목록 | `"gen.portraits"` 1개 추가(생성기로 만들 때) |
| `npc/model/DialogueNode.java`, `npc/content/DialogueParser.java` | `mood:` 키 |
| `npc/runtime/DialogueRunner.java` 의 초상 결정 부분(265행 근처) | 대체 순서(§6.3)로 글리프 id를 골라 넘긴다 |
| `tools/pack/check_portraits.py` (새 파일) | 초상 빠짐 경고 |

겹침: `screen.yml` 은 화면 미술 담당도 고친다. `screen.portrait.*` 줄만 고친다. `build.py` 는 PLATES와 같은 `GENERATORS` 줄을 고칠 수 있으므로
먼저 들어간 쪽의 줄 위에 이름만 더한다.

### 순서와 확인

1. SKINS: 모자·갑옷 마네킹 확인(§3.6) → 팔레트 → 스킨 → 미리보기 → 실제 클라이언트 3·8·16블록 화면.
2. PLATES: 판 글리프 → `ui.world` → NPC 이름표와 표식 → 신전 → 아이템 → 허수아비 → 가방·상점 제목. 화면은 `resourcepack/build/screens/npc/plates/`.
3. PORTRAITS: `unknown` 다시 그리기 → `generic_*` → NPC별 기본 표정 → 표정 변형과 `mood:`. 화면은 `resourcepack/build/screens/npc/portraits/`.

세 갈래는 동시에 진행할 수 있다. 서로 기다리는 부분은 없다(초상의 `generic_<종류>` 는 아이콘으로 종류를 정하므로 PLATES의 설정을 읽지 않는다).
