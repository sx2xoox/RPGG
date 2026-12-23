# NPC 겉모습 설계 (스킨, 이름표, 월드 홀로그램, 대화 초상)

NPC와 월드 홀로그램이 실제 클라이언트에서 어떻게 보이는지 조사한 기록과, 이를 바꾸는 설계다.
대상은 NPC 스킨, NPC 이름표와 퀘스트 표식의 배치, 서버가 월드에 띄우는 글자(신전, 땅에 떨어진 아이템, 훈련용 허수아비),
대화 화면 초상이다. 상점·컨테이너 화면의 "가방" 표기는 조사만 하고 담당에게 넘긴다(§7). 몹 이름표(`gg.resona.mob.display.Nameplates`)와 피해 숫자는 다루지 않는다.

기준 문서: `docs/DESIGN_GUIDE.md`, `docs/ART.md`, `docs/WRITING.md` §7, `docs/modules/npc.md`, `docs/modules/screen.md`, `docs/WORLD.md`.
구현은 §10의 세 갈래(SKINS, PLATES, PORTRAITS)로 나누며, 갈래마다 고치는 파일이 겹치지 않는다.

---

## 1. 현황 조사

### 1.1 NPC 목록 (36명)

정의 위치는 `plugin/src/main/resources/content/npcs/` 의 세 파일이다. 퀘스트, 던전, 직업, 경제 모듈은 NPC를 따로 정의하지 않고 이 id를 가리킨다
(`content/quests` 의 `giver`/`turn_in`/`npc` 가 가리키는 id 36개는 모두 위 세 파일에 있다. 검토 때 대조함).
마네킹을 쓰는 다른 코드는 하나 있다: `combat/dummy/TrainingDummies` 가 훈련용 허수아비를 영속 마네킹으로 만든다(§1.2, §5).
대화 화면을 여는 곳은 둘이다: `npc/runtime/DialogueRunner`(NPC 대화)와 `quest/menu/QuestScenes`(퀘스트 장면, NPC가 없으면 "해설" 화자).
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
| kasim | 채찍 조련사 | trainer | wide/noor | 체인리퍼 교관 |
| haneui | 춤선생 | trainer | slim/makena | 윈드댄서 교관 |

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

**퀘스트 전용 (`quest_npcs.yml`·`quest_npcs_ch4_5.yml`·`quest_npcs_ch6_7.yml`, 8명)**

| id | 역할 | 지역 | 스킨 |
|---|---|---|---|
| brita | 갈대피리 마을 촌장 | whispering_fields | slim/makena |
| selma | 유리 상회 지부장 | glass_dunes | slim/noor |
| elsa_supply | 기사단 보급관 엘사 (4장) | hushed_tundra | wide/alex, 팩 스킨 `elsa_supply`(설원 호위 행사 대상 주인과 같은 사람) |
| tun_herbs | 약재상 툰 (5장) | ashen_mire | wide/steve, 팩 스킨 `tun_herbs`(늪 호위 행사 대상 주인과 같은 사람) |
| magda | 심연 탐사대장 (6장) | hollow_deep | slim/makena |
| niko | 심연 길잡이 (6장) | hollow_deep | wide/kai |
| hagen | 종지기 병참관 (7장) | fallen_belfry | wide/steve, 아이콘 guard |
| kaya | 결투장 교관 (7장) | fallen_belfry | slim/alex, 아이콘 guard |

바닐라 기본 스킨 9종을 36명이 나눠 쓴다. steve 하나를 ben, orban, bao, gord, norman, gren 6명이 함께 쓴다.

**예정이지만 아직 콘텐츠에 없는 NPC.** 1~7장 의뢰인은 위 표에 모두 있다.
`WORLD.md` 의 마을 시설에도 상점·교관 NPC 자리가 있다. 갈대피리 잡화·빵집, 순례단 훈련사, 톱니골 대장간, 경비 초소 훈련사,
대상 바자, 호위대 훈련장, 보급 막사, 약초 상점, 재 사냥꾼 막사, 광부 조합 상점, 심연 길잡이, 종지기 병참, 마지막 종지기 기사로 약 14명이다.
이 설계의 규칙(§3 역할 표지, §4 종류 색)은 이들에게도 그대로 적용한다.

### 1.2 월드 홀로그램 목록 (피해 숫자 제외)

| 종류 | 코드 | 지금 모습 |
|---|---|---|
| NPC 이름표 | `npc/runtime/NpcEntities.plate` | `TextDisplay` 1개가 마네킹에 탄다. 기본 글꼴, 그림자, 배경 투명, 가운데 정렬, 높이 0.22, 보이는 거리 28. 1줄째 이름, 2줄째 아이콘과 역할(`c:muted`) |
| 퀘스트 표식 | `npc/runtime/QuestMarkers` | NPC마다 표식 상태(받을 수 있음, 진행 중, 반복, 완료 보고)별로 숨긴 `TextDisplay` 가 하나씩 있고, 상태가 맞는 플레이어에게만 `showEntity` 로 보인다. 즉 디스플레이는 플레이어별이 아니라 **상태별로 여러 플레이어가 함께 쓴다**. 9×9 아이콘 글리프 2.4배, 1초마다 위아래로 흔들린다(`NpcRuntime.bob`, NPC당 기준 높이 `markerBase` 하나). 높이는 이름표 높이 + 줄 수×0.25 + 0.08 |
| 신전(웨이스톤) 이름 | `zone/WaystoneService.tickLabels` | 바닥 + 6.45, 2줄(`c:secondary` 신전 이름, `c:dim` 지역 이름), 1.6배, 그림자, 배경 투명. 플레이어가 40블록 안에 있을 때만 생긴다 |
| 땅에 떨어진 아이템 이름 | `item/drop/GroundDrops.spawnLabel` | 아이템 이름 1줄, 배경 ARGB(110,12,10,8), 0.75배, 높이 +0.55 |
| 훈련용 허수아비 | `combat/dummy/TrainingDummies` | **영속** 마네킹(`setPersistent(true)`)의 바닐라 `customName`("훈련용 허수아비 Lv.N")과 마네킹 설명 줄(`setDescription`). 설명 줄이 쉴 때 안내 문구, 맞을 때 250ms마다 바뀌는 DPS 줄이다. 프로필을 정하지 않아 바닐라 기본 스킨(사람 얼굴)으로 보인다 |
| 몹 이름표 | `mob/display/Nameplates` | 이 문서의 범위 밖. 2겹 글리프 이름표(뒤 판 + 0.015 앞 글자)의 본보기로만 쓴다 |

없는 것: 던전 균열 입구("보랏빛 장막")에는 이름이 없다. 마스코트 석상(`WORLD.md` §3.10)에는 명판이 없다.
추적 보드(`hud/runtime/TrackerBoard`)는 스코어보드라서 월드 홀로그램이 아니다.

### 1.3 실제 클라이언트에서 찍은 화면과 결함

1280×720, GUI 배율 2, 한국어. 비공개 서버 사본(포트 25571)에서 `tools/client` 로 찍었다.
화면은 `resourcepack/build/screens/npc/audit/`, `audit2/`, `audit3/` 에 있으며 아래 판단은 모두 화면을 직접 보고 적었다.
거리는 `/rpgnpc tp` 뒤 카메라를 ^−1, ^−5, ^−8 씩 **누적해서** 물린 값이라 근삿값이다(지형 높이도 따라간다).
쓸 수 없는 화면: `audit/09`(16블록 스킨 시험, 카메라가 하늘을 봄), `audit3/05`(카메라가 블록 안). 그래서 16블록에서 스킨 역할 표지가 읽히는지는 **아직 보지 않았다**(§3.3은 계산).
찍을 때 쓴 클라이언트 스크립트는 저장소에 없다. 구현 갈래는 스크립트를 `tools/client/scripts/npc_<갈래>_*.yml` 로 남긴다(§10).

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

> 지역 마을 NPC 24명의 스킨은 `tools/pack/art/town_skins.py` 에 있고 `npc_skins.py` 가 함께 그린다(규칙은 §3 과 같음).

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

**증거의 범위 (검토 때 화면과 서버 기록으로 다시 확인).** 경로 자체는 증명되었다: `audit/server.log` 에 `data get` 결과
`{texture: "resona:entity/npc/garon", model: "wide"}` 와 팩 스킨이 없는 NPC의 `minecraft:entity/player/slim/alex`, `.../wide/kai` 가 찍혀 있고,
`audit/18`(garon)과 `audit2/04`(popo)에서 두 NPC가 바닐라 스킨이 아닌 시험 스킨으로 보인다. 한계는 다음과 같다.
- 넣은 그림은 시험용 단색 스킨이다(화면으로 보아 `test_wide`, `test_slim` 과 같은 그림). 실제 미술의 읽힘은 아직 아무도 보지 않았다.
- 시험은 비공개 서버 사본의 jar에만 넣었다. 저장소의 `plugin/src/main/resources/pack/resona-pack.zip` 에는 `entity/npc/` 가 없다(검토 때 확인). 이것이 맞다.
- 크기 바꾼 마네킹(popo 0.75)에 slim 스킨이 입혀지는 것은 `audit2/04` 에서 보였다. 2겹 모자 덧층이 slim에서 입체로 보이는지는 `audit/05` 의 wide에서만 보았다.
- 옆·뒤 모습은 `audit/06`(뒤) 한 장뿐이고 16블록 화면은 실패했다(§1.3).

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
- 1겹(몸)은 모두 불투명(알파 255)이다. 내려받은 플레이어 스킨은 클라이언트가 1겹을 불투명으로 고치지만, 팩 텍스처로 입힌 스킨은 그런 처리를
  거치지 않으므로 1겹에 투명 픽셀이 있으면 몸에 구멍이 뚫린다. 2겹(모자, 겉옷, 소매, 바지 덧층)은 알파 0 또는 255만 쓴다
  (반투명 2겹이 어떻게 그려지는지는 확인하지 않았다. 쓰지 않으면 확인할 필요도 없다).
- slim은 팔 3px 영역만 칠하고, 4열째(바닐라 wide 영역)는 비운다.
- 외곽선을 따로 긋지 않는다. 몸의 부위 경계는 명도 2단계 이상 차이로 나눈다(ART.md 그림자 규칙과 같다).
- 빛은 위에서 온다. 각 면의 위 2px을 한 단계 밝게, 아래 2px을 한 단계 어둡게 칠한다. 앞·뒤·옆 면이 같은 높이에서 이어지게 한다.

### 3.2 색: `palette.yml` 에 `character:` 묶음 추가

지금 팔레트에는 피부, 머리, 옷감 램프가 없다. 아래 묶음을 더한다(어두움 → 밝음, 4단계).
번호는 `palette.yml` 의 규칙대로 **0부터** 센다(`skin_a.0` = 가장 어두움, `skin_a.3` = 가장 밝음). 이 문서의 모든 색 참조도 0부터 센다.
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

16블록에서 마네킹은 화면(720p, 시야각 70)에서 약 58px 높이이고, 스킨 1px은 화면 약 1.8px이다(계산값, 화면 확인 전).
작은 무늬는 사라지므로 역할은 큰 면의 색 배치로 알린다. 다만 스킨 2겹은 몸에서 0.5px 떠 있을 뿐이라 **외곽선(실루엣)을 바꾸지 못한다.**
DESIGN_GUIDE의 "고유한 실루엣"을 마네킹에서 만들 수 있는 수단은 세 가지뿐이다: 손에 든 물건, 머리 칸 모델(§3.6), 몸 크기(아이에게만).
그래서 종류마다 **외곽선 표지 1개 + 색 면 표지 1개**를 정하고, 둘 다 앞·옆·뒤 어느 쪽에서도 보이게 그린다.
멀리서 종류를 확실히 알리는 일은 이름표의 종류 색 보석과 아이콘(§4)이 맡고, 스킨 표지는 그것을 거든다.

| 종류 | 대상 아이콘 | 외곽선 표지 | 색 면 표지 (16블록에서 보이는 것) |
|---|---|---|---|
| 상인 | merchant, market, blacksmith | 손에 파는 물건 하나(무기상 한손검, 물약상 병, 식료품상 바구니, 대장장이 망치). 머리 칸은 비우거나 낮은 머릿수건 | 앞치마. 몸통 앞 가운데 6×10px과 다리 위쪽 4px을 바탕옷보다 2단계 밝은 한 색으로 덮고, **등에는 같은 색 X자 끈 2px**(뒤에서도 보이게). 대장장이는 가죽 앞치마 |
| 시설 | banker, guild, guide | 손에 낮은 물건(장부, 종이 묶음, 망원경)만. 머리 칸 비움 | 무릎까지 오는 어두운 긴 겉옷(바지 2겹 위쪽 6px까지)과 앞단 금색 세로선 2px(gold.3). 단추 1px는 16블록에서 사라지므로 세로선으로 대신한다 |
| 교관 | trainer | 손에 담당 직업 무기(RESONA 모델) | 어깨에서 반대쪽 허리로 내려가는 사선 띠 3px, **앞과 뒤가 이어지게**. 담당 직업 색(아래) |
| 균열 | rift | 두건(머리 2겹, 얼굴 둘레 1px 그늘) + 손에 RESONA 등불 | 겉옷 가장자리 vio.3 띠 **2px**(1px은 16블록에서 사라진다). 긴 겉옷이지만 금색 세로선을 쓰지 않아 시설과 구별된다 |
| 경비·기사 | guard (새 아이콘, §4.2) | RESONA 투구 + 갑옷(§3.6) | 갑옷 자체 |
| 주민 | 아이콘 없음 | 지역 모자(§3.4) | 지역 옷. 아래 "예약 표지"를 쓰지 않는다 |

**예약 표지.** 위 색 면 표지는 그 종류만 쓴다. 주민의 겉옷은 엉덩이 아래 2px까지만 내려오고(무릎 길이 금지),
앞치마 모양 밝은 앞판, 사선 띠, 금색 세로선, vio 가장자리를 쓰지 않는다. 주민의 손 물건은 생활 도구(낚싯대, 지팡이, 삿대)로,
상인의 "파는 물건"이나 교관의 무기와 겹치지 않게 한다.

직업 색(교관 띠): 뱅가드 `hp.2`, 윈드체이서 `rarity.uncommon.2`, 아르카나 `rarity.rare.2`, 오라클 `rarity.set.2`, 체인리퍼 `rarity.legendary.2`, 윈드댄서 `rarity.mythic.2`
(가장 밝은 3단계는 옷감 위에서 분홍·하늘색으로 바래 보이므로 2단계). ivan(직업 교관, 전 직업)은 금색 `gold.4` 띠를 쓴다.
dorka(벌목장 반장)는 아이콘이 trainer이지만 대화에 직업 훈련 동작이 없다. 띠는 `material.leather.3` 가죽 띠로 하고, 손 물건은 콘텐츠에 이미 있는 `chain_sickle_rustwood` 다.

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
| zaha | slim | skin_e / hair_dark | 짙은 잉크색 긴 겉옷, vio.3 가장자리 2px | 두건, 손에 RESONA 등불 |
| mira | slim | skin_a / hair_auburn | 남색 긴 겉옷(바닷바람에 맞춰 짧은 망토 2겹) | 손에 망원경 |
| bao | wide | skin_d / hair_grey 수염 | 남색 줄무늬 셔츠, 걷은 바지 | 선원 모자 |
| esa | slim | skin_b / hair_blond | 리넨 셔츠, 이끼색 조끼 | 밀짚모자, 낚싯대 |
| lu | slim | skin_c / hair_brown | 남색 줄무늬 셔츠, 짧은 바지 | - |
| tobi | wide | skin_b / hair_brown | 황토색 셔츠, 가죽 조끼 | 손에 고삐 |
| kasim | wide | skin_e / hair_dark | 가죽 조끼, `rarity.legendary.2` 사선 띠 | 손에 RESONA 채찍 |
| haneui | slim | skin_a / hair_dark 올림머리 | 리넨 겉옷, `rarity.mythic.2` 사선 띠 | 손에 RESONA 부채 |
| popo | slim | skin_b / hair_auburn | 이끼색 셔츠, 짚 색 허리띠 | 밀짚모자, 목동 지팡이 |
| gord | wide | skin_a / hair_grey | 리넨 셔츠, 밀가루 얼룩(dye_linen.3, 2곳, 앞판 모양이 아닌 흩어진 얼룩) | - |
| ona | slim | skin_c / hair_brown 긴 머리 | 리넨 순례복, 황토색 띠 | 갈대 모자 |
| dorka | slim | skin_b / hair_auburn | 가죽 조끼, 녹 색 셔츠, 가죽 사선 띠(§3.3) | 손에 사슬낫(`chain_sickle_rustwood`, 콘텐츠 그대로) |
| pippin | wide | skin_a / hair_blond | 걷은 소매, 가죽 앞판, 도구 띠 | 작업 고글 |
| ibra | slim | skin_d / hair_dark | 헐렁한 리넨 겉옷, 청동 띠 | 머리 감싼 천, 측량 막대 |
| tali | wide | skin_d / hair_dark | 황토색 겉옷, 리넨 띠 천 | 얼굴 가리개 천 |
| norman | wide | skin_a / hair_grey 수염 | 누빈 슬레이트 겉옷, 털 깃, 윈드댄서색 사선 띠 | 털모자, 부채 |
| isu | slim | skin_b / hair_brown | 남색 누빈 겉옷 | RESONA 설원 경갑과 투구, 아이콘 guard |
| mor | wide | skin_c / hair_dark | 기름 먹인 재색 짧은 겉옷(엉덩이 길이), 허벅지 장화 | 두건, 삿대 |
| bori | slim | skin_a / hair_brown | 이끼색 겉옷, 허리 약초 주머니 | 두건 |
| gren | wide | skin_d / hair_grey | 슬레이트 작업복, 무릎 덧댐 | 광부 모자 |
| edel | slim | skin_a / hair_grey 짧은 머리 | 재색 겉옷, 바랜 보라 안감 | 손에 이름 쪽지 묶음(`notice_bundle`) |
| seel | slim | skin_c / hair_dark | (갑옷 아래) 청동 띠 | RESONA 종탑 중갑(`heavy_chest_belfry` 등)과 투구, 아이콘 guard |
| lupo | wide | skin_b / hair_auburn | 잉크색 겉옷, 가죽 띠 | 낮은 두건 |
| brita | slim | skin_a / hair_grey 올림머리 | 이끼색 겉옷, 황토색 숄 | 갈대 모자 |
| selma | slim | skin_d / hair_dark | 리넨 겉옷, 금 띠, 청동 단추 | 머리 감싼 천 |
| elsa_supply | wide | skin_a / hair_blond 땋은 머리 | 슬레이트 누빈 겉옷, 회색 털 깃·소매, 셈 주머니 | 손에 기록판 |
| tun_herbs | wide | skin_d / hair_grey 염소수염 | 기름 먹인 재색 겉옷, 약초 다발·약병 띠 | 이끼색 두건, 약병 |
| magda | slim | skin_b / hair_dark 올림머리 | 황토 캔버스 겉옷, 지도통 사선 끈, 나침반 버클 | 작업 고글, 놋쇠 나침반 |
| niko | wide | skin_c / hair_brown | 슬레이트 셔츠, 가죽 등반 멜빵, 어깨에 밧줄 | 광부 모자, 밧줄 타래 |
| hagen | wide | skin_a / hair_grey 콧수염 | 바랜 진홍 누비옷, 가죽 작업 조끼, 붕대 감은 무릎 | 손에 기록판, 아이콘 guard |
| kaya | slim | skin_d / hair_dark 짧게 묶음 | 남색 누비옷, 청동 어깨받이, 가죽 팔목 보호대 | 칼집에 든 칼, 아이콘 guard |

같은 지역에서 피부와 머리 조합이 겹치지 않게 했다. 콘텐츠에 들어올 예정 NPC도 이 표에 한 줄씩 더한다.
주민 줄의 "겉옷"은 모두 엉덩이 길이다(§3.3 예약 표지). 무릎 길이 겉옷은 시설과 균열 NPC만 입는다.

### 3.6 모자와 갑옷

- **모자**: 머리 칸에 RESONA 모델 아이템(`equipment: {head: {model: straw_hat}}`, 종류 MODEL)을 입힌다. 만들 모델: `straw_hat`, `reed_hat`, `sailor_cap`,
  `fur_cap`, `miner_helmet`, `work_goggles`, `head_wrap`, `drover_hood`. 모자 2겹만으로 충분한 경우(머릿수건)는 모델을 쓰지 않는다.
  **미확인**: 머리 칸의 아이템 모델이 마네킹에서 `head` 표시 변환으로 그려지는지 아직 클라이언트에서 보지 않았다. SKINS 갈래가 첫 작업으로 확인한다.
- **갑옷**: ivan, isu, seel은 바닐라 철·가죽 흉갑을 빼고 RESONA 갑옷 아이템(종류 ITEM)을 입힌다. RESONA 갑옷이 마네킹에 장비 텍스처로 그려지는지도
  **미확인**이다. 그려지지 않으면 갑옷을 스킨 2겹에 직접 그린다.
- **훈련용 허수아비**: 지금은 바닐라 기본 스킨(사람 얼굴)이다(`audit3/04`). 허수아비 스킨 1장 `training_dummy.png`(wide, 짚 자루 몸통,
  삼베 머리에 바느질 눈 없음, 나무 기둥 다리, 가슴에 과녁 원 2겹)을 SKINS가 그리고, 프로필은 PLATES가 `TrainingDummies.spawn` 에서
  `resona:entity/npc/training_dummy` 로 입힌다(파일 하나를 한 갈래만 고치도록). 선언 검사의 "id가 `content/npcs` 에 있음"에서 이 id는 예외로 둔다.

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
(빌보드 디스플레이의 변환은 카메라를 향한 좌표에서 적용되므로 z+ 가 카메라 쪽이다. `Nameplates.FILL_DEPTH` 가 이미 이렇게 쓴다.)
판의 가로 길이는 `GlyphLine`(픽셀 단위 배치, 2의 거듭제곱 폭 조각)으로 글자 폭에 맞춘다. 글자 폭은 `screen_fonts.json`(`FontMetrics`)의 앞으로 가기 폭을 쓴다.

판 글리프는 새 글꼴 `resona:plate` 에 둔다(`resourcepack/glyphs/plate.yml`, 생성기 `tools/pack/gen/plates.py`). 모든 글리프는 256px 이하다.

```
 ┌◆────────────────◆┐   ◆ = 종류 색 보석(3×3), 판 위 테 1px gold.3
 │   가론            │   이름: Galmuri11 (heading_5) ui.3
 │  [아이콘] 무기상   │   역할: Galmuri9 (body_22) 종류 색
 └───────▼──────────┘   바탕 ink.2, 테두리 ink.1, 안쪽 위 1px ink.4
                        ▼ = 종류 색 꼬리표(9×5), 판 아래 테 가운데에 매단다
```

- 바탕 `ink.2`, 테두리 `ink.1`, 위 안쪽 1px `ink.4`(빛), 위 테 1px `gold.3`. 양 끝에 종류 색 보석.
- **두 줄을 줄바꿈으로 쌓지 않는다.** 클라이언트는 TextDisplay의 줄 간격을 글꼴과 상관없이 기본 글꼴 줄 높이(9px)로 쌓으므로,
  11px Galmuri 이름 아래에 줄바꿈으로 역할을 놓으면 두 줄이 붙거나 겹친다. 대신 이미 있는 줄 글꼴을 **한 줄 안에** 놓는다:
  이름은 `resona:screen/heading_5`(글자 위 끝 = 줄 위 끝 −1px), 역할은 `resona:screen/body_22`(글자 위 끝 +16px)로 쓰고,
  `GlyphLine` 이 `resona:space` 로 두 줄을 각각 가운데에 맞춘다(이름을 쓰고, 뒤로 물러나 역할을 쓰고, 끝을 판 폭에 맞춤).
  뒤 판도 같은 한 줄 구조라서 두 디스플레이의 기준점이 같다. 새 TTF 높이는 더하지 않는다(§8).
- 판 픽셀 높이(배율 1 기준): 두 줄 판 33px(테 1 + 빛 1 + 여백 2 + 이름 11 + 간격 6 + 역할 9 + 여백 2 + 테 1), 한 줄 판 18px.
  `body_22` 글자는 줄 상자 아래로 내려가므로, 디스플레이 기준점 보정값은 구현 때 화면으로 맞추고 `PlateStyle` 에 상수로 둔다.
- 이름 색 `ui.3`(TEXT). 역할 줄은 종류 색(§4.2).
- **꼬리표.** 판 아래 테 가운데에 종류 색 에나멜 꼬리표(`plate.pointer.<종류>`, 9×5, 아래를 가리키는 오각형, 잉크 테두리,
  밝은 면·바탕·그늘 3면, parch.5 반짝임 1px)를 매단다. 판이 어느 머리의 것인지 가리키고, 종류 색이 보석 3×3보다 넓게 판 밖에 보여
  모든 NPC 판이 같은 검은 막대로 보이던 문제(검수 7)를 줄인다. 한 줄 판(18px)과 두 줄 판(33px) 아래에 각각 맞춘 두 글리프가 있다.
  허수아비는 경비 색(steel) 꼬리표를 쓴다. 꼬리표는 앞 글자 디스플레이에 있으므로 판 높이와 표식 자리는 바뀌지 않는다.
- 아이콘(기존 `icon.ui.npc_*`, 9×9)은 역할 줄 앞에 두고 아이콘과 글자를 합친 폭을 가운데에 맞춘다. 지금처럼 왼쪽으로 쏠리지 않는다.
- 좌우 여백 4px. 판 폭은 두 줄 중 긴 쪽을 따르고 상한을 두지 않는다. 대신 역할 문구를 한글 10자 이하로 쓰게 `NpcValidator` 가 경고한다
  (지금 가장 긴 것: "의뢰 게시판 관리인" 9자, "갈대피리 마을 촌장" 9자). 말줄임과 글꼴 줄이기는 쓰지 않는다.

### 4.2 종류 색

종류는 아이콘 하나로 정하고, 아이콘이 없는 NPC는 주민이다. 덮어쓰기 표를 따로 두지 않는다.
경비·기사(seel, isu, 예정 경비)는 새 아이콘 `guard`(`icon.ui.npc_guard`, 9×9, 방패와 창)를 받는다. 이름표에 역할 아이콘이 생겨 다른 종류와 같은 규칙이 된다.
아이콘에서 종류를 고르는 함수는 `npc/model/NpcKind.java` 한 곳에만 두고, 이름표(PLATES)와 초상(PORTRAITS)이 함께 부른다.

| 종류 | 아이콘 | 보석 | 역할 글자 |
|---|---|---|---|
| 상인 | merchant, market, blacksmith | gold.4 | gold.5 |
| 시설 | banker, guild, guide | feedback.3(#7fb8f0) | mp.3 |
| 교관 | trainer | hp.2 | hp.3 |
| 균열 | rift | vio.4 | vio.5 |
| 경비·기사 | guard | material.steel.2 | material.steel.3 |
| 주민 | 없음 | parch.4 | parch.5 |

(팔레트 번호는 0부터: `ui` 는 0–3, `hp`·`mp`·`material.steel` 은 0–3이다. 원래 초안의 `ui.4`, `hp.4`, `mp.4`, `steel.4` 는 없는 색이었다.)
`cyan` 은 신전(공명)에만 쓴다(§5). 상인 보석 gold.4는 판 위 테 gold.3과 붙어 묻히므로, 상인 보석만 바깥 1px을 ink.1로 둘러 테와 떨어뜨린다.

### 4.3 거리별 모습

TextDisplay는 거리와 함께 작아지므로 크기가 다른 판 **네 벌**을 만들고, 각 판은 그 거리 단계에 있는 플레이어에게만 보인다
(`visibleByDefault=false`, `showEntity`; 한 판을 그 단계의 모든 플레이어가 함께 쓴다).
720p, 시야각 70 기준으로 계산했다(배율 1에서 글꼴 1px = 0.025블록, 화면 px ≈ 블록 크기 / 거리 × 514).
목표: 이름 글자 높이가 어느 거리에서나 **화면 13–26px**(720p 화면 높이의 1.8–3.6%). GUI 배율 2의 본문 글자가 18px이므로 그와 비슷한 크기다.
한 단계 안에서 크기는 거리에 반비례하므로, 목표 폭(2배)에 맞춰 단계 경계도 2배씩 늘린다.

| 단계 | 거리(들어옴/나감, 히스테리시스 0.5) | 배율 | 내용 | 이름 글자 높이(화면) | 판 높이(블록) |
|---|---|---|---|---|---|
| A 가까이 | 0–4 | 0.37 | 이름 + 아이콘·역할 | 2블록 26px, 3블록 17px, 4블록 13px (역할 4블록 11px) | 0.31 |
| B 가까운 중간 | 4–8 | 0.74 | 이름 + 아이콘·역할 | 4블록 26px, 8블록 13px (역할 8블록 11px) | 0.61 |
| C 먼 중간 | 8–16 | 1.47 | 아이콘 + 이름 한 줄 | 8블록 26px, 16블록 13px | 0.66 |
| D 멀리 | 16–32 | 2.95 | 보석 + 이름 한 줄 | 16블록 26px, 32블록 13px | 1.33 |

- 판 위치: 모든 단계에서 판 아래 끝을 머리 위 `height`(기본 0.22)에 둔다. 판이 위로 자라므로 단계가 바뀌어도 머리와의 간격은 같다.
- 원래 초안(가까이 0–8 단계 0.6배)은 3블록 28px, 2블록 42px로, 결함 2(3블록에서 너무 큼)를 그대로 남겼다. 대화 거리(2–3블록)에서 17–26px이 되도록 고쳤다.
- 2블록보다 가까우면 더 커지지만(1블록 52px), 그 거리에서는 NPC 몸이 화면을 거의 채우므로 받아들인다.
- 32블록 밖에서는 이름표가 보이지 않는다(퀘스트 표식만, §4.4). `nameplate.view-range` 를 28에서 33으로 올린다.
- **해상도와 설정.** 월드 글자는 GUI 배율과 상관이 없다(GUI 배율 2/3/4 어느 것이든 같은 크기). 1080p에서는 모든 값이 1.5배가 된다.
  시야각 90이면 0.70배(이름 9–18px, 역할 7–8px)가 되므로 검수는 시야각 70과 90 둘 다 찍는다. 클라이언트의 "개체 거리" 설정은 보이는 거리를 줄이므로(50%면 16블록),
  D 단계가 안 보일 수 있다. 이것은 플레이어 설정으로 받아들인다.
- **겹침 정리.** `PlateBands` 는 단계를 고른 뒤 플레이어마다 한 번 더 걸러, 화면에서 다른 판과 겹치는 판을 숨긴다.
  판마다 눈에서 본 방위각·앙각 사각형(판 폭 × (판 높이 + 보석 돋음))을 만들고, 가까운 판부터(거리 ÷ `weight`) 차례로 놓아
  이미 놓인 판과 겹치는 판은 그 플레이어에게만 숨긴다. 이미 보이던 판은 맞닿기만 해도 남기고, 숨은 판은 각도 0.012 이상 떨어져야 다시 보인다
  (경계에서 깜빡이지 않게). NPC 이름표는 `weight` 2라서 같은 거리의 허수아비·아이템 판보다 먼저 놓인다. 표식(§4.4)은 거르지 않는다.
  그래서 시장 줄(lu, mira, bao)처럼 이웃 NPC의 판이 서로 덮는 일은 가까운 쪽 하나만 남기는 것으로 끝나고, 덮어쓰기로 D 단계를 끌 필요가 없다.

### 4.4 퀘스트 표식 자리

퀘스트 표식은 지금처럼 `QuestMarkers` 하나만 맡는다. 이름표 안에는 퀘스트 아이콘을 넣지 않는다.
표식 디스플레이는 상태별로 여러 플레이어가 함께 쓰므로(§1.2) 플레이어마다 높이를 옮길 수 없다. 그래서 표식도 **상태 × 단계** 별로 하나씩 만든다
(필요할 때 만들고, NPC당 최대 4상태 × 5단계). 플레이어에게는 자기 상태와 자기 단계가 맞는 것 하나만 보인다.
흔들림(`NpcRuntime.bob`)은 디스플레이마다 기준 높이를 따로 갖도록 `markerBase` 를 디스플레이별 값으로 바꾼다.

| 단계 | 표식 배율 | "!" 높이(화면) | 표식 아래 끝(이름표 기준 높이 위) |
|---|---|---|---|
| A | 0.6 | 2블록 35px, 4블록 17px | 0.31 + 0.06 |
| B | 1.2 | 4블록 35px, 8블록 17px | 0.61 + 0.06 |
| C | 2.4 | 8블록 35px, 16블록 17px | 0.66 + 0.08 |
| D | 4.7 | 16블록 34px, 32블록 17px | 1.33 + 0.10 |
| E 표식만 | 7.0 | 32블록 25px, 48블록 17px | 0.10 (이름표 없음) |

표식은 이름보다 조금 크게(1.3배 남짓) 보이고, 3블록에서 얼굴보다 작다(지금 2.4배는 3블록에서 약 90px, 결함 5).
지금 2.4배가 16블록에서 17px로 알맞다는 조사 결과를 모든 단계의 작은 쪽 기준으로 삼았다. 표식 탐색 거리 48은 그대로 둔다.

### 4.4.1 모자·투구 높이

머리 칸에 무언가를 쓴 NPC는 이름표 판과 퀘스트 표식을 `nameplate.head-lift` 만큼 더 올린다(`NpcEntities.headLift`). 모자
꼭대기가 `nameplate.height`(0.22) 보다 높고, 넓은 챙은 눈높이에서 판 아래 끝을 가렸다. 쓴 것의 id(`npc/straw_hat`, 아이템
id, 재료 이름)로 먼저 찾고, 없으면 종류(`model`·`item`·`material`) 값. 판 높이 + 머리 올림 + 단계 `lift` 순서로 더한다.

```yaml
nameplate:
  head-lift: {model: 0.14, item: 0.16, material: 0.08, npc/straw_hat: 0.2, npc/fur_cap: 0.18, npc/work_goggles: 0}
```

### 4.5 NPC별 덮어쓰기

차양, 처마, 랜턴에 가리는 NPC를 위해 `modules/npc.yml` 에 덮어쓰기 표를 둔다. 콘텐츠 파일(`content/npcs`)은 SKINS 갈래가 고치므로 여기에 넣지 않는다.

```yaml
nameplate:
  profiles:
    stall:                            # 시장 노점 6곳(garon, emi, pio, ben, rahim, masa)
      bands: [A, B, C]                # D 단계 큰 판은 차양과 기둥에 잘린다
      A: {forward: 0.6, lift: 0.25, scale: 0.85}
      B: {forward: 0.6, lift: 0.22, scale: 0.9}
      C: {ahead: 2.9, top: 2.95, scale: 0.8}
  npc:
    garon: {profile: stall}
    nuri:  {bands: [A, B, C]}         # 처마가 D 단계 큰 판을 자른다
```

- `forward`: 빌보드 좌표의 z 이동(카메라 쪽). 단계별 값이 없으면 모든 단계에 같이 적용한다. 원래 초안의 `height: 0.05` 는 garon을 고치지 못한다:
  `audit/17` 에서 랜턴은 이름보다 카메라 쪽에 매달려 있고 머리 바로 위까지 내려오므로, 판을 낮추면 얼굴을 가릴 뿐 랜턴 뒤에 그대로 있다.
- `bands`: 보일 단계 목록. 기본은 A–D.
- `profile`: `profiles` 의 묶음을 가져온다. NPC 줄에 적은 값이 묶음 값을 덮는다.
- 단계별 값(`A:`…`D:`): `forward`, `lift`(판 아래 끝을 기본 높이에서 더 올림, 블록), `scale`(단계 배율에 곱함),
  `ahead`·`top`(아래). 
- **노점 묶음의 근거**(`HubPlanner.stall`, NPC 발 기준, 허브 판 5): NPC는 진열대 가운데 빈 칸에 서고, 진열대 물건(모루, 양조대, 화분) 윗면 +2.0은
  머리보다 높지만 NPC 앞 1블록, 옆 1블록의 통 위에 있다. 랜턴은 옆 기둥(옆 2블록)에 매달려 있다. 차양 아랫면은 +3.0이고 NPC 앞으로 2.5블록 나와 있다.
  노점끼리는 8블록 간격이다. (판 4까지는 물건과 랜턴이 NPC 바로 앞·위에 있어서 A 판을 0.48–0.64 올려야 했고, 판이 머리에서 떠 보였다: `fix1/r2/03`.)
  - A, B: 판을 0.6 당기고 0.25/0.22 올린다. 정면 대화 거리에서는 판이 물건 사이 빈 칸 위에 오고, B 단계는 45°에서 봐도 판 아래 끝이 옆 물건 윗면 위에 있다.
    A 단계를 45°, 3블록에서 모루·양조대 쪽으로 보면 판 아래 끝이 물건에 조금 걸린다. 그것까지 막으려면 판을 머리 위 0.86까지 올려야 해서
    정면 대화 모습을 택했다(키 큰 물건을 뒷줄로 옮기는 일은 §9). 판 위 끝은 차양 아랫면(+3.0) 아래에 남는다(`NpcPlateConfigTest` 가 이 기하를 검사한다).
  - C(8–16블록): 머리 위에 두면 차양 아래에서 기둥과 차양 끝에 잘리므로, `ahead: 2.9` 로 판을 NPC 앞 2.9블록(차양 끝 2.5 바깥)의 간판 자리에 두고
    `top: 2.95` 로 판 위 끝을 차양 아랫면 높이에 맞춘다. 판은 머리를 타지 않는 고정 디스플레이다. 이 단계의 표식은 판 대신 머리 위 기본 자리에 둔다.
  - D: 끈다.
- 근본 해결은 월드 쪽이다. 랜턴을 옆 기둥으로, 진열대 물건을 옆 칸으로 옮기는 일은 허브 판 5에서 끝났다. 남은 것(차양 올리기, 키 큰 물건을 뒷줄로)은
  월드 건설 담당에게 넘긴다(§9). 덮어쓰기는 그때까지 쓴다.
- 경비·기사 종류는 아이콘으로 정하므로(§4.2) 이 표에 넣지 않는다.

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
| NPC 이름표 | 종류 색 | 이름 ui.3 | 아이콘 + 역할 | §4.3 (A–D) | 머리 위 |
| 신전 이름 | cyan.4 | 신전 이름 cyan.5 | 지역 이름 parch.4 | 바닥에서 5블록 안은 숨김(지붕 아래에서는 지붕이 판을 가리고, 사당은 이미 눈앞에 있다), 가까이(5–14) 1.4배 두 줄, 멀리(14–48) 3.0배 신전 이름만(14블록 30px, 48블록 9px). 거리는 판이 아니라 신전 바닥 기준으로 잰다 | 바닥 +7.0(`ShrinePlanner.LABEL_DY`). 가까이 판은 0.6 더 올려 두 줄째가 지붕 끝(+6.0) 위에 오게 한다 |
| 땅에 떨어진 아이템 | 등급 색 `rarity.<등급>.2`, 세트 아이템은 `set` 보석 | 아이템 이름(본문 글꼴, 지금 쓰는 등급 글자 색 그대로) | - | 한 단계, 0.75배, 보이는 거리 16(지금 22). 이름은 7블록까지 12px 이상이고, 그 밖에서는 보석 색과 아이템 자체로 알아본다 | 아이템 위 0.55, 보는 쪽으로 0.3(전설 이상의 빛기둥이 판 가운데를 지나가 이름을 가렸다). 반지름 3 안에 이미 판이 있으면 판 한 칸(0.45)씩 위로 쌓는다(4칸까지) |
| 훈련용 허수아비 | material.steel.2 | "훈련용 허수아비" ui.3 + "Lv.N" gold.5 | DPS 값 또는 쉼 안내(본문 글꼴) | NPC 이름표의 A, B 단계 배율(0–4 0.37, 4–8 0.74), 8블록 밖은 숨김 | 머리 위. 바닐라 `customName` 과 마네킹 설명 줄은 끈다 |
| 균열 입구 (예정) | vio.4 | 던전 이름 vio.5 | 권장 레벨 parch.4 | 신전과 같음 | 장막 위 |
| 석상 명판 (예정) | gold.4 | 석상 이름 | - | 한 단계 1.0배(5블록 28px), 보이는 거리 16 | 받침돌 앞면 위 (빌보드 대신 고정 방향, 앞 ±60° 안에서 읽힘) |

- 신전은 플레이어가 그 신전을 이미 활성화했는지에 따라 보석만 바꿀 수 있다(활성 cyan.4, 미활성 ui.2). 판과 글자는 같다.
- 아이템 이름은 등급 보석을 쓰되, 세트 아이템은 전설 보석 대신 세트 보석을 쓴다(검수 6). 여러 개가 한 자리에 떨어지면 판을 위로 쌓고,
  쌓아도 겹치는 판은 §4.3 겹침 정리가 숨긴다(아이템은 `weight` 1).
- 허수아비의 DPS 줄은 250ms마다 앞 글자만 바꾼다. 뒤 판은 가장 긴 값("DPS 999,999") 폭으로 고정해 판이 출렁이지 않게 한다.
  허수아비는 4블록 간격으로 서 있어서 C 단계(1.47배, 판 가로 약 4.7블록) 판이 서로 붙어 한 덩어리가 되고 교관 ivan의 판을 덮었다(검수 1).
  그래서 허수아비 판은 A, B 단계만 두고(B 판 가로 약 2.4블록), 그래도 겹치는 판은 §4.3 겹침 정리가 가까운 것 하나만 남긴다. ivan은 `weight` 2라서 먼저 남는다.
  허수아비는 영속 마네킹이지만 판 디스플레이는 비영속으로 만들고, 허수아비 마네킹이 청크와 함께 다시 불릴 때(엔티티 불림 이벤트) 판이 없으면 다시 단다. 서버를 다시 켜도 판이 두 벌 생기지 않게 판에는 `Keys.TRANSIENT` 표지를 단다.
  원래 초안의 0.8배(3블록 38px)는 결함 11과 같은 크기 문제를 남겨서 NPC 단계로 바꾸었다.
- 균열 입구와 석상 명판은 양식만 정한다. 실제 적용은 던전과 월드 건설 담당이 `gg.resona.ui.world` 를 불러 쓴다.
  석상 명판은 있어도 되고 없어도 된다: 석상 이름은 명소 발견 알림이 먼저 알려 주고, 명판은 가까이 온 사람에게만 필요하다.
- 범위 밖(양식을 정하지 않음): 몹 이름표, 피해 숫자, 다른 플레이어의 바닐라 이름표, 추적 보드(스코어보드).
  위 목록은 검토 때 `TextDisplay`·`customName` 을 쓰는 코드 전체(`grep`)와 대조했고, 빠진 종류는 없다.

**밤과 배경.** 판과 글자는 밝기 15로 고정이라 밤에도 같은 밝기다. 어두운 판(ink.2)이 밤하늘에 묻혀도 위 테 gold.3과 글자가 남으므로 읽힌다.
마네킹은 밝기를 고정할 수 없어서 밤에는 주변 빛을 따른다(`audit/28` 의 nuri는 랜턴 덕분에 보였다). NPC가 서는 칸의 밤 빛 레벨을 10 이상으로 두는 것을
월드 건설 담당에게 넘긴다(§9). 어두운 피부·어두운 옷 조합(skin_e + 잉크색 옷: cecil, zaha)은 밤 화면을 따로 찍어 확인한다.

---

## 6. 대화 초상

### 6.1 형식

- 크기 48×48, GUI 1px = 글리프 1px(`screen.portrait.<id>`, 위 끝 y 23, x −56, 틀 `screen.portrait.frame` 안). 지금 틀과 `DialogueScreen` 배치를 바꾸지 않는다.
- **표정마다 글리프 하나, 그림 파일 하나.** 원래 초안의 "가로 띠 한 장에 문자 여러 개"는 이 팩 빌더에서 쓸 수 없다:
  `tools/pack/rpack/fonts.py` 는 글리프마다 bitmap 공급자 하나(`chars: [ch]`)를 만든다. 48×48 글리프는 256px 제한과 상관없다.
  이름: `screen.portrait.<id>`, `screen.portrait.<id>.<mood>`. 선언 파일은 새 파일 `resourcepack/glyphs/portraits.yml`(`font: screen`, ascent −10)이다.
  한 글꼴을 여러 선언 파일이 함께 쓸 수 있으므로 `screen.yml` 은 고치지 않는다.
- **HUD 대화창 사본.** 같은 파일에 `variants: {dlg: {ascent: 36}}` 를 둔다(`hud_dialogue.md` §5.3). 모든 초상(표정 포함)에
  `screen.portrait.<id>@dlg`(글꼴 `resona:screen_dlg`)가 생기고, 빌드는 같은 텍스처를 가리킨다. 이 줄이 없으면 기본 대화 방식(HUD 상자)에서
  모든 화자가 초상 없는 배치로 그려진다(1차 검수 결함). `--write-decl` 이 이 줄을 쓰고, `NpcPortraitsTest` 가 모든 초상의 `@dlg` 를 검사한다.
- **초상은 스킨에서 만든다.** 월드 마네킹은 정육면체 머리라서, 따로 그린 사람 얼굴 초상은 월드 모습과 어긋난다(DESIGN_GUIDE 일관성).
  생성기가 그 NPC의 스킨 PNG를 읽어 머리와 어깨를 투영한다. 얼굴이 초점이 되는 가까운 구도다(1차 검수 뒤 바꿈):
  머리 앞면 텍셀당 4px(32×32), 옆면 깊이 텍셀당 1px(8px 폭), 살짝 내려다봐서 머리 윗면은 4px(깊이 텍셀당 0.5px)이다.
  머리 앞면 위 끝 y 5, 눈 줄 y 21–24, 그 아래로 어깨와 가슴. 모자가 높으면 꼭대기가 틀 위로 나간다(얼굴을 아래로 밀지 않는다).
  예전 구도(앞면 3px, 옆면 2px, 윗면 8px)는 머리 윗면과 머리카락이 틀의 35–40%를 차지해 얼굴이 작고 아래로 밀렸다.
  모자 2겹은 1px 떠 있게, 어깨와 가슴은 몸통 텍스처로. 얼굴은 오른쪽(대사 글이 있는 쪽)을 보므로 보이는 옆면은 머리의 왼쪽 면이다.
  스킨이 바뀌면 초상도 다음 빌드에서 따라 바뀐다.
- 얼굴을 덮는 머리 물건(전신 투구, 지금은 seel)은 작은 구도(앞면 텍셀당 2px)로 투구 실루엣·바깥선·어깨 갑옷·가슴이 틀 안에 들어오게 한다
  (깃털 끝만 틀 위로 나간다). 얼굴이 안 보이므로 표정 글리프를 만들지 않는다(`covers_face`, 같은 그림의 표정은 빌드 경고).
- 초상에서만 얼굴 텍셀을 두 가지 손본다(월드 스킨은 그대로). 어두운 피부(skin_d, skin_e)는 얼굴 앞면 피부 칸을 램프 한 단계 밝힌다:
  같은 램프 안이라 피부 톤은 그대로이고, 옆면(한 단계 어둡게 칠함)보다 앞면이 밝아져 어두운 머리·수염·눈썹과 갈린다(rahim, kasim, orban, cecil, zaha, tali).
  어느 피부든 가장 어두운 단계 칸이 거의 검은 머리·수염에 닿으면 한 단계 밝힌다. 그리고 얼굴이 자잘한 NPC는 텍셀 단위로 손본다
  (`FACE_FINISH`: bao, gren. 회색 동공을 거의 검게, 흰자를 밝게, 수염을 한 톤 + 빛 받는 칸 하나로, 콧수염·입술과 수염 사이에 어두운 입 줄).
  PNG가 아닌 텍셀 편집으로 둔 것은 표정이 같은 얼굴에서 그려지고 스킨이 바뀌어도 따라가게 하려는 것이다.
- 생성 뒤 사람이 손보는 경우 `resourcepack/textures/portrait/<id>.png` 를 두면 생성 결과 대신 쓴다. 손볼 때도 얼굴 텍셀 격자(4px)를 지킨다.
- 빛은 왼쪽 위에서 온다. 바깥선은 인물 실루엣에만 `ink.1`. 배경은 지역 색 2단계 세로 그러데이션(어두운 쪽 아래), 무늬를 넣지 않는다.
- 팔레트 밖 색을 쓰지 않는다. 반투명 없음.
- GUI 배율 2/3/4에서 정수배로 커지므로 흐려지지 않는다. 대화 화면 전체(날개 포함 GUI 폭 약 300px, 높이 222px)는 1280×720 배율 3(426×240),
  1920×1080 배율 4(480×270)에 들어간다(계산). 검수 때 이 두 조합과 기본 배율 2를 찍는다.

### 6.2 표정

| 키 | 쓰임 |
|---|---|
| (없음) | 기본, 담담한 얼굴 |
| `smile` | 반가움, 고마움 |
| `worry` | 걱정, 부탁 |
| `angry` | 화남, 경고 |
| `surprise` | 놀람 |

표정은 투영한 초상의 얼굴 앞면 위에 반 텍셀(2px) 단위로 그린다(`MOOD_EYES`, `MOOD_MOUTH` 마스크). 처음 방식(얼굴 텍셀 1–2칸 바꾸기)은
GUI 4 화면에서도 표정이 읽히지 않았다(1차 검수: brita의 걱정과 기본이 같아 보이고, 모자에 눈썹이 가린 selma의 화남이 놀람처럼 보임).
- smile: 위로 휜 넓은 입(이가 보임), 볼이 아래 눈꺼풀을 밀어 올림.
- worry: 가운데가 올라간 눈썹, 바깥쪽이 처진 윗눈꺼풀, 작고 아래로 굽은 입.
- angry: 코 쪽으로 내려오는 눈썹, 노려보는 눈꺼풀 선, 다문 이.
- surprise: 높이 올라간 둥근 눈썹, 둥글게 벌린 입.
스킨의 입 칸과 눈썹 칸은 먼저 맨 피부로 지운다. 모자 챙이나 앞머리가 눈썹 줄을 가리면 눈썹을 그 위에 그린다. 입은 수염 속으로는 열리지만
얼굴 가리개(tali의 천) 위에는 그리지 않는다. 그런 얼굴은 눈썹과 눈꺼풀만으로 표정을 낸다.
모든 NPC는 기본 표정 1장을 갖는다. 표정 변형은 퀘스트 수여자와 대사 노드가 많은 NPC(brita, selma, mira, ivan, zaha, edel 등)에만 그린다. 얼굴을 덮는 투구를 쓴 NPC(seel)는 뺀다.
대화 노드에 `mood: worry` 를 쓰면 `screen.portrait.<id>.worry` 를 찾는다. 퀘스트 장면(`QuestScenes`)은 지금 `mood` 를 받지 않고 기본 표정을 쓴다.

### 6.3 대체 순서

`<id>.<mood>` → `<id>` → `generic_<종류>` 순서로 있는 글리프를 쓴다. 화자가 NPC가 아니면(퀘스트 장면의 해설) `narrator` 를 쓴다.

- 고르는 일은 새 도우미 `npc/runtime/NpcPortraits.resolve(NpcDef, mood)` 한 곳에서 하고, 고른 id를 `DialogueScreen.Builder.portrait` 에 넘긴다.
  부르는 곳은 둘이다: `DialogueRunner`(265행 근처)와 `quest/menu/QuestScenes.screen`(`.portrait(npc.portrait())` 한 줄, 해설이면 `narrator`).
  원래 초안은 `DialogueRunner` 만 고쳐서 퀘스트 장면이 계속 두건 그림을 보였을 것이다.
- `screen.portrait.generic_<종류>` 6장: 얼굴 없는 흉상 대신 그 종류의 9×9 아이콘을 4배(36×36)로 다시 그린 문장을 종류 색 바탕 위에 둔다.
  얼굴 없는 사람 모양은 두건 그림처럼 섬뜩해 보이기 쉽다. 스킨이 있는 NPC는 초상이 자동으로 생기므로 이 그림은 스킨이 아직 없는 NPC만 쓴다.
- `screen.portrait.narrator`: 해설용. 금 테 안의 종 문장(cyan.4 울림 호 2줄), 배경 `ink.3`.
- `screen.portrait.unknown`(두건 속 빛나는 눈, 결함 12)은 화면 미술 담당의 `screens.py` 가 그리고 `screen.yml` 이 선언한다. PORTRAITS는 고치지 않는다.
  위 순서에서 NPC 화자는 언제나 `generic_*` 에서 멈추므로 `unknown` 은 플레이어에게 보이지 않게 된다. 그림을 바꿀지는 화면 미술 담당에게 넘긴다(§9).
  (선언을 옮기면 `screens.py` 의 그림이 참조되지 않아 `--strict` 빌드가 경고로 실패한다.)
- 팩 검사에 경고(오류 아님)를 더한다: 대화 화자이거나 퀘스트 수여자인데 스킨도 초상도 없는 NPC.

---

## 7. 상점·컨테이너 "가방" 표기 (이 문서에서 고치지 않음, 넘김)

원래 초안은 `container.inventory` 를 빈 문자열로 바꾸고 플러그인 메뉴에 "가방"을 직접 그리자고 했다. 검토 결과 이 설계에서 뺀다.
- `docs/ART.md` §14.1과 바닐라 화면 규칙이 이미 정한 방식이다: 라벨 색 #404040은 바꿀 수 없으므로 라벨 자리에 **놋쇠 이름판**을 깔고 그 위에 라벨을 둔다.
  `lang/{ko_kr,en_us}.json` 은 컨테이너 라벨 전체(가방 · 제작 · 모루 …)를 RPG 어휘로 바꾸는 바닐라 화면 담당의 파일이다. 빈 문자열로 바꾸면 모든 바닐라 상자에서 라벨이 사라진다.
- 남는 문제는 두 가지다: 바닐라 글꼴과 Galmuri가 섞여 보이는 것(결함 14, 15), 놋쇠 판 위 #404040의 대비. 둘 다 화면·바닐라 화면 담당에게 넘긴다(§9).
  `ui/menu/Menu.java`, `ui/screen/Screen.java`, `lang/ko_kr/economy.yml` 은 다른 작업 흐름(ui, economy)의 파일이라 NPC 갈래가 고치지 않는다.

---

## 8. 성능

- NPC 하나당 엔티티: 마네킹 1, 이름표 디스플레이 8(4단계 × 2겹), 퀘스트 표식은 필요한 상태 × 단계마다 1(보통 0–3).
  루멘 항구 19명이면 디스플레이 약 160개다. 숨긴 디스플레이는 그 플레이어에게 보내지 않으므로, 한 플레이어의 클라이언트가 받는 것은 NPC당 판 2개와 표식 0–1개다.
  디스플레이는 글자가 바뀌지 않으면 틱 비용이 없다. 흔들림과 허수아비 DPS만 갱신 패킷을 보낸다.
- 단계 맞추기는 10틱마다, 플레이어별로 40블록 안 NPC만 거리 비교한다. 플레이어 100명, NPC 40명이어도 한 번에 4천 번 미만의 거리 계산이다.
  히스테리시스 덕분에 경계에 선 플레이어에게 표시·숨김 패킷이 반복되지 않는다. 표식 단계도 같은 결과를 쓴다(따로 계산하지 않음).
- 신전 이름은 지금처럼 40블록 안에 플레이어가 있을 때만 만든다.
- 글꼴 메모리: Galmuri 높이별 공급자 하나가 클라이언트 메모리 약 5MB다. 판 글꼴은 bitmap 공급자만 쓰고, 이름·역할 글자는 이미 있는 `heading_5`,
  `body_22` 공급자를 다시 쓴다. 새 TTF 높이를 더하지 않는다.
- 팩 크기: 스킨 37장(허수아비 포함) × 약 3KB, 초상 약 60장 × 약 3KB, 판 글리프 약 20KB. 합쳐 400KB 아래다.

---

## 9. 남은 문제와 넘기는 일

- 머리 칸 모델 아이템(모자)과 RESONA 갑옷이 마네킹에 그려지는지 클라이언트에서 확인하지 않았다(§3.6).
- 16블록 스킨 표지(§3.3)와 모든 단계 배율(§4.3, §4.4, §5)은 계산값이다. 구현 뒤 아래 "검수 화면" 목록으로 다시 맞춘다.
- 서버가 플레이어에게 리소스 팩을 보내는 설정이 없으면 스킨, 판, 초상 모두 보이지 않는다. 팩 배포는 이 문서 범위 밖이며 따로 확인한다.
- 예정 NPC 약 18명(§1.1)은 콘텐츠가 들어온 뒤 §3.5 표에 더한다. 퀘스트 4–7장 수여자는 퀘스트 담당이 `quest_npcs.yml` 에 넣으므로, 그 파일의 `skin:` 줄은
  SKINS가 나중에 더한다(같은 파일을 동시에 고치지 않게 넣은 쪽이 끝난 뒤).
- 넘기는 일:
  - 월드 건설: (랜턴과 진열대 물건을 NPC 앞에서 옆으로 옮기는 일은 허브 판 5에서 했다.) 모루·양조대처럼 머리보다 높은 물건을 옆 칸 대신 뒷줄(z 2)에 두기
    (§4.5, A 단계 45° 가림), 차양을 +3.0에서 +3.5 이상으로 올리기(그러면 C 단계 간판 자리 대신 머리 위 판을 쓸 수 있다), NPC 자리 위 2.5블록 안에 매단 물건 두지 않기,
    NPC 자리 밤 빛 레벨 10 이상(§4.5, §5). 노점 NPC가 퀘스트를 갖게 되면 머리 위 표식이 차양 아래에 들어가므로 그 전에 차양을 올린다.
  - 화면 미술: `screen.portrait.unknown` 을 바꿀지(§6.3), 컨테이너 라벨 글꼴 섞임과 대비(§7).
  - 던전: 균열 입구 이름 판(§5). 월드 건설: 석상 명판(선택, §5).

### 검수 화면 (모든 갈래 공통)

실제 클라이언트로 찍고, 찍은 화면은 모두 열어 본 뒤 판단한다. 스크립트는 `tools/client/scripts/npc_<갈래>_*.yml` 로 남긴다.
- 거리: 2, 3, 6, 8, 12, 16, 24, 32블록(단계 경계 앞뒤 포함). 각도: 앞, 옆, 뒤, 내려다봄(계단 위), 올려다봄.
- 시간: 정오와 자정(`time set midnight`), 비 오는 낮 한 장.
- 설정: 1280×720 GUI 2 시야각 70(기본), 시야각 90, 1280×720 GUI 3, 1920×1080 GUI 4(대화 화면).
- 장소: 루멘 항구 시장 줄(겹침), garon 노점(가림), nuri 처마, 들판 맨땅(배경 대비), 밤의 늪(어두운 배경).

---

## 10. 구현 갈래와 맡는 파일

세 갈래는 서로 다른 파일만 고친다. 다른 모듈 담당과 겹칠 수 있는 파일은 "겹침"에 적었다. 공통 순서: 팩 빌드(`tools/pack/build.py --strict`) 다음 jar 빌드.
모든 갈래가 같은 작업 트리에서 동시에 일하므로, 같은 파일의 한 줄을 고칠 때는 고치기 직전에 다시 읽고 남의 줄을 지우지 않는다.

### SKINS (스킨, 모자, 갑옷 입히기, 콘텐츠 키)

| 파일 | 작업 |
|---|---|
| `resourcepack/palette.yml` | `character:` 묶음 추가(§3.2) |
| `resourcepack/npc_skins.yml` (새 파일) | NPC별 선언 |
| `resourcepack/textures/entity/npc/*.png` (새 파일) | 스킨 원본 36장 + `training_dummy.png` |
| `tools/pack/rpack/skins.py` (새 파일) | 빌드 단계와 검사 |
| `tools/pack/build.py` | `build_npc_skins(ctx)` 호출 1줄 |
| `tools/pack/preview_skins.py` (새 파일) | 미리보기 |
| `resourcepack/items/npc_hats.yml`, 모자 모델·텍스처 (새 파일) | §3.6 모자 아이템 |
| `plugin/src/main/resources/content/npcs/*.yml` | `skin:`, `equipment:` 키, 그리고 seel·isu의 `icon: guard` 두 줄. 다른 키는 고치지 않는다 |

겹침: `palette.yml`, `build.py` 는 미술 작업 흐름도 고친다. 한 줄 단위로 더하고 기존 줄은 건드리지 않는다.
`quest_npcs.yml` 은 퀘스트 담당이 4–7장 NPC를 더할 수 있다(§9).

### PLATES (NPC 이름표, 퀘스트 표식 자리, 월드 홀로그램)

| 파일 | 작업 |
|---|---|
| `resourcepack/glyphs/plate.yml`, `tools/pack/gen/plates.py` (새 파일) | `resona:plate` 판 글리프 |
| `resourcepack/sprites/icon/ui/npc_guard.yml` 와 `resourcepack/glyphs/icons_ui.yml` 의 `icon.ui.npc_guard` 1줄 | 경비 아이콘(§4.2) |
| `tools/pack/build.py` 의 `GENERATORS` 목록 | `"gen.plates"` 1개 추가 |
| `plugin/src/main/java/gg/resona/ui/world/*` (새 패키지) | `WorldPlate`, `PlateBands`, `PlateStyle` |
| `npc/model/NpcKind.java` (새 파일) | 아이콘 → 종류(§4.2). PORTRAITS가 부른다. PLATES의 첫 작업으로 만든다 |
| `npc/runtime/NpcEntities.java` | `plate`, `plateText`, `marker`, `display` 부분 |
| `npc/runtime/QuestMarkers.java`, `npc/runtime/NpcRuntime.java`, `npc/runtime/NpcHandle.java` | 표식 상태 × 단계, 디스플레이별 흔들림 기준, 단계 맞추기 호출 |
| `npc/NpcConfig.java`, `plugin/src/main/resources/modules/npc.yml` | `nameplate` 단계 설정과 `nameplate.npc` 덮어쓰기(`forward`, `bands`) |
| `npc/content/NpcValidator.java` 의 역할 길이 경고 1개 | §4.1 |
| `plugin/src/main/resources/lang/ko_kr/npc.yml` (`npc.plate.*`) | 이름표 문구 |
| `zone/WaystoneService.java` 의 `tickLabels`·`LABEL_SCALE`, `zone/worldgen/ShrinePlanner.java` 의 `LABEL_DY`, `lang/ko_kr/zone.yml` 의 `zone.waystone.label` | 신전 이름 |
| `item/drop/GroundDrops.java` 의 `spawnLabel` | 아이템 이름 |
| `combat/dummy/TrainingDummies.java` 의 이름·설명 줄·프로필 부분 | 허수아비 판과 스킨(§3.6) |

겹침: `zone/` 은 월드 건설 작업 흐름이 지금 고치고 있다(`ZoneService`, `worldgen/*`). `ShrinePlanner.LABEL_DY` 를 모양별 높이로 바꾸는 일은
월드 건설 담당과 먼저 맞춘다. item, combat 파일은 위에 적은 메서드만 고친다. `DialogueScreen.java` 와 `ui/menu`, `ui/screen` 은 고치지 않는다.

### PORTRAITS (대화 초상)

| 파일 | 작업 |
|---|---|
| `resourcepack/glyphs/portraits.yml` (새 파일, `font: screen`) | NPC별·표정별 초상, `generic_*` 6장, `narrator` 선언 |
| `tools/pack/gen/portraits.py` (새 파일) | 스킨에서 초상 투영, 표정 변형, `generic_*`, `narrator` |
| `resourcepack/textures/portrait/*.png` (새 파일, 있을 때만) | 손본 초상 |
| `tools/pack/build.py` 의 `GENERATORS` 목록 | `"gen.portraits"` 1개 추가 |
| `npc/model/DialogueNode.java`, `npc/content/DialogueParser.java` | `mood:` 키 |
| `npc/runtime/NpcPortraits.java` (새 파일) | 대체 순서(§6.3) |
| `npc/runtime/DialogueRunner.java` 의 초상 부분(265행 근처), `quest/menu/QuestScenes.java` 의 `screen` 안 `.portrait(...)` 1줄 | `NpcPortraits.resolve` 호출 |
| `tools/pack/check_portraits.py` (새 파일) | 초상 빠짐 경고 |

겹침: `screen.yml` 은 고치지 않는다(§6.1). `build.py` 의 `GENERATORS` 줄은 PLATES도 고치므로 고치기 직전에 다시 읽고 이름만 더한다.
`QuestScenes.java` 는 퀘스트 모듈 파일이다. 그 한 줄만 고친다.

### 순서와 확인

1. SKINS: 모자·갑옷 마네킹 확인(§3.6) → 팔레트 → 스킨 → 미리보기 → 실제 클라이언트 화면(§9 검수 화면).
2. PLATES: `NpcKind` → 판 글리프·경비 아이콘 → `ui.world` → NPC 이름표와 표식 → 신전 → 아이템 → 허수아비. 화면은 `resourcepack/build/screens/npc/plates/`.
3. PORTRAITS: `narrator`·`generic_*` → `NpcPortraits` 와 두 호출 → 스킨 투영 생성기 → (SKINS가 스킨을 넣는 대로) NPC별 기본 표정 → 표정 변형과 `mood:`.
   화면은 `resourcepack/build/screens/npc/portraits/`.

세 갈래는 대부분 동시에 진행할 수 있다. 기다리는 곳은 두 군데다: PORTRAITS의 `generic_*` 고르기는 PLATES의 `NpcKind` 가 있어야 하고,
NPC별 초상은 그 NPC의 스킨이 있어야 한다(초상을 스킨에서 만들기 때문).

---

## 11. 검토 반영

다른 에이전트가 쓴 초안을 코드, 화면(`audit/`, `audit2/`, `audit3/`), 서버 기록과 대조해 고친 것.

1. §1.1: NPC 정의 출처 확인(퀘스트가 가리키는 36개 모두 있음), 마네킹을 쓰는 다른 코드(`TrainingDummies`), 대화 화면을 여는 두 곳(`QuestScenes`)을 적었다.
2. §1.2: 퀘스트 표식은 플레이어별이 아니라 상태별 공유 디스플레이라는 점, 허수아비의 영속 마네킹·설명 줄·기본 스킨을 바로잡았다.
3. §1.3, §2: 거리가 누적 이동값인 점, 쓸 수 없는 화면(`audit/09`, `audit3/05`), 스킨 증거의 범위(시험 스킨, 16블록 미확인, 번들 팩에 남은 것 없음)를 적었다.
4. §3.1: "반투명 픽셀은 클라이언트가 잘라 낸다"는 확인되지 않은 말을 빼고, 1겹 불투명이 필요한 이유를 적었다.
5. §3.2, §4.2: 팔레트 번호를 0부터로 바로잡았다. 없는 색(`ui.4`, `hp.4`, `mp.4`, `material.steel.4`, `dye_linen.4`)을 고쳤다.
6. §3.3: 스킨 2겹은 외곽선을 바꾸지 못하므로 종류마다 외곽선 표지(손 물건, 머리 칸)와 앞·뒤에서 보이는 색 면 표지를 짝지었다.
   주민이 긴 겉옷을 입어 시설로 보이던 문제를 "예약 표지" 규칙으로 막고 §3.5의 해당 줄(mor, zaha, dorka, gord, isu, seel)을 고쳤다. 1px 표지는 2px 이상으로 바꾸었다.
7. §3.6: 허수아비 스킨을 더했다.
8. §4.1: TextDisplay 줄 간격이 9px 고정이라 Galmuri 두 줄이 겹치는 문제를 한 줄 안 줄 글꼴 배치로 바꾸고, 판 높이를 픽셀 단위로 다시 셈했다(원래 판 높이 0.33/0.40/0.66은 글자가 들어가지 않는 값). 판 폭 상한의 모순을 없앴다.
9. §4.2, §4.5: 경비 종류를 덮어쓰기 대신 새 아이콘 `guard` 로 정해, 이름표와 초상이 같은 `NpcKind` 를 쓰게 했다.
10. §4.3: 3단계(3블록 28px, 2블록 42px)를 4단계로 바꾸어 이름이 어느 거리에서나 13–26px이 되게 했다. 해상도, 시야각 90, 개체 거리 설정, GUI 배율과의 관계, 시장 줄 겹침을 적었다.
11. §4.4: 공유 표식은 플레이어마다 높이를 옮길 수 없으므로 상태 × 단계 디스플레이로 바꾸고, 흔들림 기준을 디스플레이별로 했다. 32–48블록 표식 단계를 더했다.
12. §4.5: `height: 0.05` 는 garon의 랜턴 가림을 고치지 못한다(`audit/17`). 카메라 쪽 당기기 `forward` 와 단계 끄기 `bands` 로 바꾸고, 근본 해결은 월드 쪽으로 넘겼다.
13. §5: 허수아비 배율을 NPC 단계로 바꾸고(0.8배는 3블록 38px), 영속 마네킹에 비영속 판을 다는 방법, 아이템 이름의 읽히는 거리, 밤 읽힘, 범위 밖 목록을 적었다.
14. §6: "띠 한 장에 문자 여러 개"는 팩 빌더가 지원하지 않아 표정마다 글리프 하나로 바꾸었다. 초상을 스킨에서 투영해 월드 모습과 맞추고,
    대체 순서를 `QuestScenes` 에도 적용하고, 얼굴 없는 `generic_*` 를 종류 문장으로, 해설용 `narrator` 를 더했다. `unknown` 은 화면 미술 담당 파일이라 고치지 않는다. GUI 배율 2/3/4 배치를 셈했다.
15. §7: `container.inventory` 비우기를 뺐다. ART.md의 놋쇠 이름판 규칙과 바닐라 화면 담당의 언어 파일을 깨고, ui·economy 파일을 건드리기 때문이다.
16. §8–§10: 엔티티 수와 팩 크기를 다시 셈했고, 검수 화면 목록(거리, 각도, 밤, 시야각, GUI 배율)을 더했다. 파일 소유를 다시 나누었다
    (`LABEL_SCALE` 은 `WaystoneService` 에 있음, `NpcKind`·`NpcPortraits`·경비 아이콘의 주인, zone 겹침, ui·economy 파일 제외).
