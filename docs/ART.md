# RESONA 아트 바이블 (Art Bible)

> **사용자 디자인 가이드 `docs/DESIGN_GUIDE.md` 를 반드시 함께 읽는다** (건축·갑옷·무기·UI/UX의 품질 기준과 검수 방향).
> 모든 2D/3D 에셋의 단일 기준. 리소스팩 소스는 `resourcepack/`, 빌드 도구는 `tools/pack/`.
> 임시 아트·플레이스홀더·노이즈 텍스처는 커밋하지 않는다. 모든 에셋은 직접 제작한 원본이며 바닐라 텍스처를 복사하지 않는다
> (바닐라 에셋은 형식·크기 확인용으로만 참고).

## 1. 톤과 원칙

| 원칙 | 의미 |
|---|---|
| 마인크래프트 픽셀 밀도 | 아이템 16px 격자, GUI 1px = 화면 1 GUI 픽셀. 서브픽셀·안티앨리어싱·블러 금지. |
| 따뜻한 잉크 + 금 | UI의 바탕은 따뜻한 잉크(`ink`), 장식은 새김 금(`gold`). 차가운 회색 UI 금지. |
| 공명 vs 불협 | 공명(플레이어·성장·마법)은 청록 `cyan`, 불협(적·침묵교단·저주)은 보라 `vio`. 두 색은 의미를 갖는다 — 장식용으로 섞지 않는다. |
| 종(鐘)과 울림 | 모티프는 금이 간 종, 동심원 울림(소리의 파문), 마름모 보석 장식. 한 화면에 모티프는 1–2곳만. |
| 정보 우선 | 장식은 테두리·모서리에만. 텍스트 영역에는 패턴·노이즈를 두지 않는다. 복잡한 정보는 툴팁/호버로. |

## 2. 마스터 팔레트

`resourcepack/palette.yml` 이 유일한 원본이다(`python3 tools/pack/preview.py` → `resourcepack/build/previews/palette.png`).
색은 `<램프>.<인덱스>` 로 참조한다(0 = 가장 어두움). 알파는 `@0-255` 접미사(예: `cyan.3@96`).

| 그룹 | 램프 | 용도 |
|---|---|---|
| core | `ink` 7단 (`#0d0a09`…`#64564a`) | 외곽선(`ink.1` = 표준 외곽선 `#1b1512`), 패널 바탕, 홈(recess) |
| core | `parch` 6단 | 양피지 패널(텍스트가 많은 화면: 퀘스트 일지, 도감, 대화) |
| core | `gold` 6단 (`gold.4` = `Palette.PRIMARY`) | 새김 금 장식, 테두리 트림, 강조 |
| core | `cyan` 6단 (`cyan.4` = `Palette.SECONDARY`) | 공명: 공명편, 마법, 진행, 플레이어 측 효과 |
| core | `vio` 6단 (`vio.4` = `Palette.ACCENT`) | 불협: 적, 침묵교단, 저주, 균열 |
| core | `ui` 4단 = `Palette.DARK/DIM/MUTED/TEXT` | UI 텍스트·비활성 |
| core | `feedback` = `ERROR/WARNING/SUCCESS/INFO` | 상태 알림 |
| core | `hp`, `mp`, `xp` 4단 (`.2` = `Palette.HP/MP/XP`) | 자원 바·숫자 |
| core | `currency` 2색 = `Palette.GOLD`, `Palette.SHARD` | 화폐 텍스트 색(아이콘은 `gold`/`cyan` 램프로 그린다) |
| rarity | `common…mythic`, `set` 4단 (`.2` = `Palette.<RARITY>`) | 희귀도: 툴팁 테두리, 아이템 이름, 보석, 드롭 연출 |
| element | `physical, fire, frost, lightning, void, holy` 3단 (`.1` = `Palette.<ELEMENT>`) | 원소 아이콘·피해 숫자·이펙트 |
| material | `steel, bronze, wood, leather, cloth, rust` 4단, `ash` 5단 (+ `crystal` = `cyan` 별칭) | 아이템·방어구 재질. `rust` = 부식 철(녹슨 숲·늪의 종), `ash` = 그을린 나무·그을음·재(잿빛 늪) |
| character | `skin_a…skin_e`, `hair_dark/brown/auburn/blond/grey`, `dye_indigo/moss/ochre/slate/linen` 4단 | NPC 스킨 전용(npc_presentation.md §3.2): 피부 5톤(밝음 → 어두움), 머리 5색, 물들인 옷감 5색. 모자 모델(`npc/<hat>`)도 쓴다 |

규칙
- 스프라이트와 생성기는 팔레트 색만 쓴다. 빌드가 팔레트 밖 색을 경고한다(알파는 자유).
- `Palette.java` 와 같아야 하는 값은 `palette.yml` 주석에 표시되어 있다. 한쪽을 바꾸면 다른 쪽도 바꾼다.
- 새 램프가 필요하면 `palette.yml` 에 추가하고 이 표를 갱신한다(임의 색 추가 금지).

## 3. 빛과 셰이딩

- **광원: 좌상단** (위 + 약간 앞). 모든 아이콘·아이템·UI 장식·3D 텍스처에서 동일. 대칭 장식을 좌우 반전할 때도 셰이딩은 반전하지 않는다
  (생성기는 반전 후 셰이딩을 계산한다 — `gen/draw.py: bevel_tones/gem_tones`).
- **램프 3–5단.** 재질 하나에 5단을 넘기지 않는다. 하이라이트 1단은 면적의 10% 이하.
- **색상 이동(hue shift).** 따뜻한 재질(금, 청동, 가죽, 나무)은 그림자에서 붉은 갈색 쪽으로, 하이라이트에서 노랑·크림 쪽으로.
  차가운 재질(강철, 공명편)은 그림자에서 남청 쪽으로, 하이라이트에서 흰색 쪽으로. 팔레트 램프가 이미 이렇게 구성되어 있다.
- **금지:** 필로우 셰이딩(외곽에서 중심으로 동심원 밝아짐), 단일 픽셀 노이즈, 무작위 텍스처, 그라데이션 띠(banding: 같은 두께의 계단이 평행하게 반복).
- **디더링:** 넓은 면(48px 이상)의 두 톤 경계에서 1px 체커 한 줄까지만. 아이콘·아이템에는 사용하지 않는다.
- **보석 베젤(소켓 링):** 마름모 소켓의 2px 금속 링은 `bevel_tones` 로 칠하지 않는다(대각 계단에서 밝음/어둠이 한 픽셀씩 번갈아 지글거림).
  면 방향으로 칠한다: 좌상단 면 밝음, 우상단·좌하단 면 기본, 우하단 면 그림자 — 두 겹 모두 같은 면 톤(`gen/hud.py: bezel_tones`).
- **볼륨 읽기:** 원통·구형 물체는 밝은 면 → 기본 → 코어 그림자 → 반사광(1px, 주변색 또는 `cyan.2`) 순서. 반사광은 그림자보다 밝되 기본색보다 어둡게.

## 4. 외곽선

- 표준 외곽선 `ink.1` (`#1b1512`, 따뜻한 검정). 순수 검정 `#000` 금지.
- **아이콘(8–9px)·HUD 요소:** 바깥 외곽선 전체를 `ink.1` 로 두른다(어떤 배경에서도 읽혀야 함).
- **아이템(16px):** 바깥 외곽선 `ink.1`. 셀렉티브 아웃라인 허용 — 빛을 받는 좌상단 가장자리의 외곽선을 해당 재질의 `.0` 톤으로 바꿀 수 있다.
  내부 선(부품 경계)은 외곽선 색이 아니라 재질 램프의 어두운 톤으로 그린다.
- 외곽선은 1px, 대각선은 계단 1:1 또는 2:1 규칙적 패턴. 이중 픽셀(L자 군더더기) 제거.
- 바(HP/MP/XP)의 채움(fill)에는 외곽선을 넣지 않는다 — 외곽선은 트로프(홈) 텍스처가 가진다.

## 5. 격자와 크기

| 종류 | 크기 | 비고 |
|---|---|---|
| 아이템(평면) | 16×16 | 기본. 실루엣이 1× 인벤토리에서 읽혀야 한다. 1px 투명 여백 권장. |
| 아이템(쇼케이스) | 32×32 | 전설·신화 무기 세트 단위로만. 한 세트·한 등급 안에서 16/32 혼용 금지. 가능하면 3D 모델 우선. |
| 3D 아이템 모델 | Blockbench, 텍스처 16 또는 32 px/블록 | 한 모델 안에서 텍셀 밀도 통일. 요소 좌표 −16…32, 회전 ±45°. |
| 방어구 장비 텍스처 | 64×32 (`humanoid`, `humanoid_leggings`) | 바닐라 레이아웃. 2:1 배수만 허용. |
| 인라인 아이콘 | 9×9 / 8×8 / 7×7 / 5×5 | 채팅·로어·메뉴 텍스트 안. 스탯·원소·클래스·퀘스트·NPC 역할·치명 = 9×9 ascent 8, 화폐·자물쇠·체크·X·화살표·별 = 8×8 ascent 7, 등급 보석·소켓 = 7×7 ascent 7, 티어 점 = 5×5 ascent 6 (§14.3). |
| 상태 아이콘 | 8×8 (+ 10×10 프레임) | `icon.status.*` 인라인 ascent 7, HUD 는 `@hud` 변형 + `hud.status.frame_*` (§13). |
| 클래스 문장 | 16×16 (메뉴), 9×9 (인라인) | 인라인 `icon.class.<id>` (ascent 8), 큰 문장 `icon.class.<id>.emblem` (ascent 11), 버튼 `gui/class/<id>` |
| HUD 자원 바 | 81×13 캔버스(몸체 11, 보석 소켓 13) | 핫바 좌/우 절반, 채움 65×7 (§13). |
| 스킬 슬롯 | 20×20 (아이콘 16×16 at 2,2), 재사용 대기 8단계 원형 | `hud.skill.slot`, `hud.skill.cooldown_<1-8>` (§13) |
| 경험치/보스 바 | 182×5 | 바닐라 스프라이트 대체(아래 §8). |
| 툴팁 | 40×40 나인슬라이스, 테두리 16 | §7 |
| 메뉴 배경 | 176 폭 × 컨테이너 높이 | `menu.bg.*`, ascent 13 (§9) |
| 팩 아이콘 | 128×128 (64px 아트 ×2) | `pack.png` |

## 6. UI 키트

### 잉크 패널 (기본)
- 바탕 `ink.1`, 안쪽 패널 `ink.2`, 경계 홈 `ink.0`.
- 테두리: 바깥 `ink.1` 외곽선 → `gold.2` 1px 새김선(좌상단 변은 `gold.3`, 우하단 변은 `gold.1`) → 안쪽 `ink.0` 림.
- 모서리 장식: 마름모 판(금/강철) + 중앙 보석. 중립 UI의 보석은 `cyan`, 적대·위험 UI는 `vio`.
- 공명 모티프: 패널 헤더 중앙에만 작은 종 실루엣 + 좌우 2겹 울림 호(`cyan.2`, `cyan.1`). 본문 영역에는 넣지 않는다.

### 양피지 패널 (텍스트 중심)
- 바탕 `parch.4`, 가장자리 2px `parch.3` → `parch.2`, 외곽선 `ink.1`. 본문 텍스트는 `ui.0`(DARK) — 그림자 없음.
- 퀘스트 일지, 도감 본문, NPC 서신 등. 버튼·슬롯은 잉크 키트를 그대로 사용(양피지 위에 놓인 금속 부품 느낌).

### 슬롯과 버튼
- 슬롯 18×18: 홈 형태 — 위·왼쪽 안쪽 `ink.0`(그림자), 아래·오른쪽 안쪽 `ink.3`(빛 받는 턱), 바닥 `ink.2`.
- 버튼 상태: 기본(금 트림), 호버(트림 `gold.4` + 안쪽 1px `cyan.1@96` 글로우), 누름(트림 `gold.1`, 내용 1px 아래), 비활성(트림 `ink.5`, 아이콘 `ui.1`).
- 아이콘 비활성 상태(`dim`): `resourcepack/items/ui_states.yml` 의 `dim` 패턴에 맞는 아이템 모델은 빌드가 `<id>_dim` 텍스처(모양은 그대로: 외곽선(휘도 < 0.16)은 `ink.1`, 나머지는 **아이콘 자신의 휘도 범위를 늘려** `ink.4, ink.5, ink.6, ui.1, ui.2` 5단에 얹는다 — 절대 휘도로 칠한 첫 램프는 중간 톤 법랑을 홈 바닥색(ink.3/4)으로 만들어 GUI 2 에서 안 배운 스킬이 사라졌다)를 만들고 `custom_model_data` 문자열 `dim` 일 때 그 모델을 고른다. 서버는 `IconState.dim(icon)` / `dimIf(icon, 조건)` 만 부르면 된다. 현재 패턴: `skill/*`, `spec/*`, `gui/spec/*`, `gui/feature/*`, `gui/arrow_prev/next`, `gui/mail/claim_all`, `gui/journal/tab_*`, `gui/cancel`, `gui/achievement/*`(못 깬 업적의 주제 아이콘).
- 구분선: `ink.0` 1px + 아래 `ink.3` 1px (새김선). 중앙에 3px 마름모 `gold.2` 가능.

## 7. 툴팁 (구현 완료)

`tooltip_style` 컴포넌트 = `resona:<희귀도>` → 스프라이트 `resona:tooltip/<style>_background` / `_frame`
(26.4 `TooltipRenderUtil` 에서 확인). 두 스프라이트 모두 텍스트 상자보다 사방 12px 크게 그려진다.

| 오프셋(스프라이트 가장자리 기준) | 내용 |
|---|---|
| 0–5 | 여백 — 모서리 장식이 여기까지 나올 수 있다 |
| 6 | `ink.1` 외곽선 |
| 7 | 테두리선: 위·왼쪽 변은 밝은 톤, 아래·오른쪽 변은 어두운 톤(좌상단 광원) |
| 8 | 안쪽 림 `ink.0` |
| 9 | 안쪽 글로우(영웅 이상, 희귀도 `.1@110`) |
| 12 | 첫 텍스트 픽셀 |

| 스타일 | 테두리선(밝음/어두움) | 모서리 |
|---|---|---|
| common | `common.1 / .0` | 모따기만 — 장식 없음 |
| uncommon | `uncommon.1 / .0` | 둥근 녹색 보석 구슬 |
| rare | `rare.2 / .1` | 강철 마름모(반경 3) + 십자형 파란 보석 |
| epic | `epic.2 / .1` + 글로우 | 강철 마름모(반경 4) + 보라 보석 |
| legendary | `legendary.2 / .1` + 글로우 | 고금(古金) 마름모(반경 5) + 주황 보석 |
| mythic | `mythic.2 / .1` + 글로우 | 금 마름모(반경 5) + 큰 장미색 보석(반경 3) |
| set | `set.2 / .1` + 글로우 | 청동 마름모(반경 4) + 청록 보석 |

바탕은 모든 스타일 공통 `ink.1@250`(242 에서는 뒤 메뉴의 금 받침 · 자물쇠가 툴팁 글자 둘레에 상자처럼 비쳤다). 한 줄 툴팁(높이 32)에서도 모서리가 겹치지 않는다(테두리 16 × 2 = 32).
아이템 이름 색은 희귀도 `.2`, 보조 정보는 `ui.2`(MUTED), 빈 슬롯/비활성은 `ui.1`(DIM).

## 8. 바닐라 HUD 대체 (구현 완료)

- 하트(모든 변형·용기), 허기, 방어, 공기 스프라이트는 **완전 투명**. 탈것 하트(`vehicle_*`)는 유지.
- 경험치 바: 잉크 홈 + 10칸 새김 눈금 + 금 끝기둥, 채움은 `xp` 램프(위 하이라이트 → 아래 그림자). **RPG 레벨 진행도 표시용으로 계속 보인다.**
- 보스 바: **WHITE 색은 배경·진행 모두 투명** — 상단 HUD 전용(제목 텍스트만 사용, 오버레이는 반드시 `PROGRESS`).
  RED(`hp`), PINK(`mythic`), BLUE(`mp`), GREEN(`uncommon`), YELLOW(`gold`), PURPLE(`vio`) 은 실제 보스 HP 용으로 재디자인.
  `notched_6/10/12/20` 오버레이는 새김 홈 형태(채움 위에서는 `ink.0@150`).
- 점프 바(탈것)도 같은 홈 + `cyan` 채움.
- 코어 셰이더는 사용하지 않는다(버전마다 깨짐).

## 9. 폰트와 타이포그래피

| 폰트 | 내용 | 규칙 |
|---|---|---|
| `minecraft:default` | 본문(한글 포함, 바닐라 유니폰트 폴백) | 색은 `<c:팔레트명>` 태그로만 |
| `resona:space` | 공백: `U+F000+n` → +n px, `U+F800+n` → −n px (n = 1…1024) | `Space.java` 와 동일해야 함 |
| `resona:icons` | 인라인 8–9px 아이콘 | ascent 7(8px) — 대문자처럼 기준선 위 |
| `resona:digits` (+`_<변형>`) | HUD 숫자 `font.digits.*` 3×5 + 외곽선(5×7) | 채움은 밝은 2톤이라 틴트 가능. 틴트는 램프의 밝은 끝(`hp.3`, `mp.3`, `xp.3`, `gold.4`)을 사용 — 어두운 틴트는 외곽선과 대비가 떨어진다. 글자 간격은 렌더러가 −1px(외곽선 겹침). |
| `resona:hud` (+`_<변형>`) | HUD 비트맵 | 같은 그림을 여러 높이에 쓰려면 glyph yml 의 `variants` 로 선언 |
| `resona:menu` | GUI 배경 | ascent 13 |

글리프 세로 위치(26.4 `GlyphBitmap.getTop` 확인): **글리프 윗변 = 텍스트 y + 7 − ascent**, 높이 = `height`.
- 컨테이너 제목은 GUI 기준 (8, 6) 에 그려지므로 `menu.bg.*` 는 ascent 13 이면 이미지 윗변이 GUI 윗변과 일치한다.
  가로는 `Menu.title` 이 −8px 이동하므로 이미지 왼쪽 = GUI 왼쪽.
- 클라이언트 제약: `ascent ≤ height ≤ 256`. 더 높이 올려야 하면 빌드가 비트맵 아래에 투명 행을 붙여 자동 처리한다.
- 글리프 폭(`glyphs.json` 의 `width`) = 오른쪽 끝 불투명 열 + 1(높이 스케일 적용) + 1 — 클라이언트 `BitmapProvider` 와 같은 계산.
- 텍스처 글리프는 그림자 없이(`ShadowColor.none()`) 흰색으로 그린다 — `Glyphs.component()` 가 처리.

## 10. 명명 규약 (ARCHITECTURE.md 와 동일)

| 대상 | 형식 | 예 |
|---|---|---|
| 글리프 이름 | 점 구분 소문자 `[a-z0-9_.]` | `hud.hp.frame`, `menu.bg.generic_6`, `icon.stat.strength`, `font.digits.7` |
| 글리프 변형 | `<이름>@<변형>` (폰트 `resona:<폰트>_<변형>`) | `font.digits.7@up12` |
| 아이템 모델 | `resona:<경로>` = `assets/resona/items/<경로>.json` | `weapon/rustwood_blade`, `skill/cleave`, `gui/arrow_next` |
| 장비(방어구) | `resona:<id>` = `assets/resona/equipment/<id>.json` | `bellwarden_plate` |
| 툴팁 스타일 | `resona:<희귀도>` | `resona:legendary`, `resona:set` |
| 스프라이트 소스 | `resourcepack/sprites/<분류>/<…>.yml` | `sprites/icon/currency/gold.yml` |
| 정적 PNG 소스 | `resourcepack/textures/<…>.png` (선언에서 참조해야 함) | `textures/menu/character.png` |
| 생성기 이미지 | `gen:<id>` (생성기가 등록) | `gen:digits/7` |

출력 경로: 글리프 `textures/font/<폰트>/<이름 점→슬래시>.png`, 아이템 `textures/item/<id>.png`,
장비 `textures/entity/equipment/<레이어>/<id>.png`, 툴팁 `textures/gui/sprites/tooltip/<style>_*.png`.

## 11. 제작 파이프라인

```
python3 tools/pack/build.py          # 빌드 → resourcepack/build/resona-pack.zip, manifest.json, sha1
                                     #       + plugin/src/main/resources/glyphs.json, pack/resona-pack.zip
python3 tools/pack/build.py --check  # 전체 파이프라인 + 검증만(쓰기 없음). 오류 시 종료코드 1
python3 tools/pack/build.py --strict # 경고도 실패 처리
python3 tools/pack/preview.py        # resourcepack/build/previews/*.png 검수 시트(×4, ×8, 어두운/중간 배경, 목업)
python3 tools/pack/selftest.py       # 파이프라인 자체 테스트(임시 픽스처)
```

소스 구조
- `resourcepack/palette.yml` 마스터 팔레트, `resourcepack/pack.yml` pack.mcmeta(설명·포맷 104).
- `resourcepack/sprites/**.yml` 팔레트 인덱스 텍스트 스프라이트:
  ```yaml
  keys: {o: ink.1, "5": gold.5, "4": gold.4}
  pixels: |
    ..oooo..
    .o4554o.
  ```
  `.` 과 공백은 투명. 키는 한 글자. 미사용 키·팔레트 밖 색은 경고.
- `resourcepack/glyphs/*.yml` 글리프 선언(`font`, `defaults`, `variants`, `glyphs: {이름: {sprite|png|gen, ascent, height?, variants?}}`).
  코드 포인트는 폰트별로 이름 정렬 순서대로 `U+E000` 부터 자동 배정(`U+F000–U+FFFF` 는 공백 폰트 전용으로 피함).
- `resourcepack/items/*.yml` 아이템 모델(`generated | handheld | handheld_rod | model`), 3D 는 `resourcepack/models/<id>.json`(Blockbench).
- `resourcepack/equipment/*.yml` 방어구 레이어.
- `tools/pack/gen/*.py` 절차적 생성기(툴팁, 바닐라 HUD, 팩 엠블럼, HUD 숫자). 대형 UI 패널도 여기서 만든다.
- `resourcepack/src/` 그대로 복사되는 정적 파일.

검증 항목: JSON 파싱, pack.mcmeta 포맷 필드, 폰트 파일 존재·ascent/height 제약, 코드 포인트 중복, 이름 중복,
아이템 정의 → 모델 → 텍스처 참조, 장비 레이어 텍스처, 나인슬라이스 크기, 팔레트 밖 색(경고),
참조되지 않은 `textures/` PNG(오류)·스프라이트·생성기 이미지(경고), 리소스 경로 문자 규칙.

## 12. 검수 체크리스트 (에셋 완료 기준)

1. ×1 에서 실루엣이 읽히는가(인벤토리 칸, 채팅 줄 높이에서).
2. 광원이 좌상단으로 일관적인가 — 반전된 장식 포함.
3. 팔레트 밖 색 없음(`build.py --strict` 통과).
4. 외곽선에 이중 픽셀·끊김·고립 픽셀이 없는가.
5. 밝은 배경(눈·하늘)과 어두운 배경(밤·동굴) 모두에서 읽히는가 — `preview.py` 의 dark/mid 시트로 확인.
6. 같은 계열 에셋과 나란히 놓았을 때 픽셀 밀도·채도·명도 단계가 맞는가.
7. 미리보기 시트를 직접 보고 승인하기 전에는 완료로 표시하지 않는다.

## 13. HUD 키트 A (구현 완료)

원본: `tools/pack/gen/hud.py`(모든 HUD 조각, `GROUPS`/`FONT_VARIANTS` 가 위치의 단일 기준),
상태 아이콘 `resourcepack/sprites/icon/status/*.yml`(작화 도구 `tools/pack/art/status_icons.py`).
글리프 선언 `resourcepack/glyphs/hud.yml`, `status.yml` 은 **생성 파일** — `python3 tools/pack/hud_catalog.py` 로 다시 쓴다
(`--check` 로 동기화 검사). 조합 목업: `python3 tools/pack/hud_preview.py` → `resourcepack/build/previews/hud_mock_<fields|snow|cave>[_bottom_x8|_top_x8].png`.
`hud_preview.py` 의 `compose()` 는 HUD 모듈이 그대로 옮길 수 있는 참조 구현이다.

### 13.1 배치 규칙 (클라이언트 26.4 에서 확인)
- 액션바 줄: 텍스트 윗변 y = H − 72 (`Hud.extractOverlayMessage`: H−68 이동 후 y −4), 가로 x0 = W/2 − 폭/2.
  HUD 는 **폭 0 인 컴포넌트**(끝에 펜을 원점으로 되돌리는 공백)로 만든다 → 펜 좌표 = 화면 중앙 기준 상대 x.
- 보스바 제목 줄: 윗변 y = 3 + 19·i (`BossHealthOverlay`: 12 시작, 제목 −9, 간격 19). 1번 줄 = 나침반, 2번 줄 = 지역/보스 이름판 + 보스 HP.
  HUD 용 보스바는 WHITE(투명, §8)·PROGRESS 오버레이만 사용. 실제 바닐라 보스바는 3번 줄(y 41)부터 겹치므로 쓰지 않는다.
- 글리프 윗변 = 줄 윗변 + 7 − ascent, 전진폭 = `glyphs.json` width(= 오른쪽 불투명 열 + 2). 같은 그룹 조각은 캔버스 높이·ascent 가 같아
  가로 위치만 관리하면 된다. 그리기 순서 = 문자열 순서(뒤가 위).
- 채움: 폭 1·2·4·8·16·32·64(보스 128) 런 글리프의 합으로 그린다(최대 7–8개). 런 n 의 전진폭은 n+1 이므로 **다음 런 x = 이전 x + n**
  (공백 −1). 끝 열 `*.edge` 를 마지막 픽셀 위치에 덧그린다(폭 ≥ 2 일 때).

| 그룹 | ascent | 캔버스 높이 | 화면 위치(GUI px) |
|---|---|---|---|
| `bar` (HP/MP) | −22 | 13 | 캔버스 H−43, 몸체 H−42…H−32, 채움 H−40…H−34. HP 왼쪽 끝 x = −91, MP 왼쪽 끝 x = +10 |
| `skill` | 1 | 20 (키 탭 23) | 슬롯 H−66…H−47, 아이콘 영역 (2,2)–(17,17) = H−64…H−49, 키 탭이 H−44 까지 내려옴. 5칸 x = −54 + 22·i |
| `status` | 13 | 10 | 프레임 H−78…H−69, 11px 간격(버프 → 3px 간격 → 디버프), 아이콘 `icon.status.<id>@hud`(ascent 12) 은 프레임 x+1 |
| `compass` | 10 | 15 | 1번 제목 줄: 캔버스 y 0…14, 리본 y 2…12. 프레임 x = −80, 표식 영역 상대 x −69…+69 |
| `plate` / `toast` | 10 | 14 / 15 | 해당 제목 줄의 텍스트가 판 안쪽 행 3…10 에 들어간다. 텍스트 좌우 여백 4/3px |
| `boss` | −5 | 15 | 이름판 줄의 12px 아래: 프레임 x = −95, 채움 x0 = −80, 폭 160, 단계 보석 x = x0 + 160·t − 3 |
| `mob` | 7 | 8 | TextDisplay 이름 아래 줄. 프레임 46 폭, 채움 x0 = 3, 폭 40 |
| 스킬 아이콘(아이콘 담당) | −1 | 16 | 슬롯 x + 2. `icon.skill.*` 를 만들 때 이 ascent 를 쓸 것 |

숫자: `hud.font.*`(4×5 굵은 표 숫자 + 외곽선, 셀 6×7) 와 `hud.small.*`(3×5, 셀 5×7). 문자: `0-9 comma slash k m b dot percent plus minus colon x`
(+ `hud.font.s`). 외곽선 겹침 간격 = 글리프마다 **공백 −2**(본문 사이 1px). 틴트는 밝은 램프 끝(`hp.3`, `mp.3`, `gold.4` …)만.
변형(폰트 `resona:hud_<변형>`): `@bar` −25(자원 바 채움 행 1–5), `@skill` −5(아이콘 중앙, 재사용 대기 초), `@stack` 8(상태 프레임 오른쪽 아래,
x = 프레임 x + 6), `@boss` −9(보스 채움 중앙). 기본 ascent 6 = 일반 텍스트 기준선(TextDisplay·채팅).
권장: 자원 바는 `hud.small@bar`, 99,999 초과 값은 `12.3K` 형식.

### 13.2 글리프 카탈로그
| 이름 | 크기 | 내용 |
|---|---|---|
| `hud.hp.frame` / `hud.mp.frame` | 81×13 | 금 트림 잉크 홈 + 바깥쪽 보석 소켓(HP 빨강, MP 파랑; MP 는 좌우 반전, 셰이딩은 좌상단 유지) + 안쪽 금 끝막이 + 4분할 새김 |
| `hud.hp.frame_low` / `hud.mp.frame_low` | 81×13 | 위험 맥동 프레임: 트림 빨강/파랑 + 홈 안쪽 글로우. 0.5초 간격으로 기본 프레임과 교대 |
| `hud.hp.fill_<n>` `hud.hp.low_<n>` `hud.hp.edge` | n×13 | HP 채움(7행), 맥동 교대용 밝은 채움, 1px 선단 |
| `hud.hp.shield_<n>` `hud.hp.shield_edge` | n×13 | 보호막: HP 끝에서 이어 그림(넘치면 잘라냄) |
| `hud.mp.fill_<n>` `hud.mp.edge` | n×13 | MP 채움(소켓 쪽=오른쪽에서 왼쪽으로 자람, 선단은 왼쪽 끝) |
| `hud.bar.trail_<n>` | n×13 | 최근 잃은 양(양피지색). 채움보다 먼저 그리고 0.5–0.8초에 걸쳐 줄인다 |
| `hud.skill.slot` / `_active` / `_ready` / `_empty` | 20×20 | 기본(금), 선택·시전 중(밝은 금 + 모서리 보석), 막 준비됨(청록), 미습득(무쇠 + 새김 종 문양) |
| `hud.skill.glow_ready` | 20×20 | 아이콘 위 안쪽 청록 글로우(준비 순간 ~0.5초) |
| `hud.skill.cooldown_<1-8>` | 20×20 | 원형 스윕, 남은 8분의 k 를 덮음(ink.0@168) + 청록 바늘. 남은 비율 r → k = ceil(8r) |
| `hud.skill.no_mana` / `hud.skill.silenced` | 20×20 | MP 부족 파랑 틴트 / 침묵 보라 틴트 |
| `hud.skill.key_<1-6>` | 20×23 | 슬롯 아래로 걸리는 키 탭(금 숫자). 6 = 공명 교차 슬롯 |
| `hud.status.frame_buff` / `_flash` | 10×10 | 이로운 효과: 금 링, 둥근 모서리. `_flash` = 만료 3초 전 깜빡임 |
| `hud.status.frame_debuff` / `_flash` | 10×10 | 해로운 효과: 빨강 링, 각진 모서리(색 + 형태로 구분) |
| `icon.status.<id>` | 8×8 | burn chill freeze shock bleed stun weaken silence haste shield regen empower fortify disrupted_echo(흐트러진 울림) |
| `hud.compass.frame` | 161×15 | 반투명 잉크 리본 + 금 트림 + 청록 보석 소켓, 중앙 새김 |
| `hud.compass.n/e/s/w` | 6–7×15 | 방위 글자(N 은 빨강). 각도 → x = round(상대각 × 0.75) |
| `hud.compass.tick` / `tick_major` / `needle` | | 15° 눈금, 45° 금 마름모, 고정 중앙 바늘(위·아래) |
| `hud.compass.quest` / `quest_main` / `waypoint` / `danger` / `party` | 9/9/7/7/5 폭 | 퀘스트(주황 큰 보석), 메인 퀘스트(금 보석 + 잉크 별 새김), 경유지(청록), 위험·보스(보라), 파티원(연두 둥근 구슬 — 마름모 목표 표식과 형태로 구분) |
| `hud.compass.world_boss` | 11 폭 | 월드 보스(진홍 해골 + 넓은 금 뿔): 공지된 자리와 살아 있는 보스. 지도의 보스 서식지 핀과 같은 계열, 마름모 표식과 실루엣으로 구분 |
| `hud.compass.above` / `below` | 5×15 | 대상이 위/아래에 있을 때: 리본 외곽선 위/아래에 얹힌 금 화살촉(x = 표식 중심 − 2) |
| `hud.compass.edge_left` / `edge_right` | 5×15 | 리본 밖 대상: 표식 영역 양 끝(상대 x −69 / +65) |
| `hud.plate.left` `right` `mid_<n>` | 13/13/n ×14 | 지역 이름판: 쉐브론 끝 + 보석 징 + 바깥 울림 호 2겹(청록) |
| `hud.plate_hostile.*` | | 보스·적대 지역 이름판(보라 트림, 무쇠, 보라 울림 호) |
| `hud.toast.left_<kind>` `right` `mid_<n>` | 14/6/n ×15 | 알림 띠. kind = info(청록, i) quest(주황, !) loot(보라, 반짝임) level(연두, ^) warn(빨강, ×) achieve(장미, 왕관) — 보석에 새긴 문양으로 색 없이도 구분 |
| `hud.boss.frame` / `frame_enrage` | 190×15 | 무쇠 소켓 + 보라 보석 / 격노: 고금 소켓 + 빨강 트림. 10% 새김 |
| `hud.boss.fill_<n>` `enrage_<n>` `trail_<n>` `shield_<n>` `edge` `enrage_edge` | n×15 | n = 1…128 |
| `hud.boss.pip` / `pip_spent` | 7×15 | 단계 경계 보석(앞으로 남은 단계 = 주황, 지난 단계 = 꺼진 무쇠) + 홈을 가로지르는 1px 새김 눈금. 채움 **뒤에** 그린다 |
| `hud.bossbar.<몹 id>.*` (폰트 `resona:bossbar`) | 200×7 | 보스 전용 체력바(§13.2): 흐르는 유체 `f<0..39>l/r`, 얇은 테두리 `frame_l/r`. 공용 `hud.bossbar.` `empty_<n>` `end_<1..3>` `veil<0..13>_<n>` `edge<0..2>_<0..9>` `rim…` `spray_<0..6>` `shield_<n>` `tick` `tick_spent` `rage_l/r` |
| `hud.mob.frame` / `frame_elite` / `frame_rare` | 46×8 | 일반(강철), 정예(금 + 주황 보석), 희귀 변종(보라 트림 + 보라 보석) |
| `hud.mob.hostile_<n>` `ally_<n>` `trail_<n>` `shield_<n>` | n×8 | n = 1…32. ally = 호위 대상·NPC |

### 13.2 보스 전용 체력바

원본 `tools/pack/gen/boss_bars.py`, 미리보기 `python3 tools/pack/preview_boss_bars.py [id…] [--k=4] [--rage] [--gif]`.
얼굴이나 물건 장식은 쓰지 않는다. 반 픽셀 테두리 하나와, 그 보스의 색 네 가지가 섞여 흐르는 유체가 전부다.
글자 1픽셀 = 텍셀 2개. 유체는 이어지는 그림 40장이고 플러그인이 0.1초마다 다음 장으로 넘긴다(격노하면 두 배 빠르고 테두리가 붉다).
맞으면 표면이 크게 출렁이고(`edge`/`rim` 세기 3단), 잃은 부분은 번쩍인 뒤 멀리부터 빛을 잃으며 빠지고(`veil` 14단), 작은 방울이 튄다(`spray`). 움직임은 `hud/layout/Drain`.
유체는 늘 전체를 그리고, 잃은 체력은 오른쪽부터 어두운 빈 홈으로 덮는다. 이름과 레벨은 가운데, 퍼센트는 오른쪽 위에 쓴다.
글자는 도트 글꼴이 아니라 세계 지도와 같은 함렛 명조를 1픽셀 4텍셀로 매끈하게 그린 그림이다(`<id>.name_<n>` 60px 조각, `num.<0..9|lv|percent>`).
이름은 콘텐츠의 `name` 을 읽어 만들므로 보스 이름을 바꾸면 팩을 다시 빌드한다.
새 보스는 `BARS` 에 색 네 개(어두움 → 바탕 → 둘째 색 → 빛)와 테두리 색을 넣는다.
전용 틀이 없는 보스는 공용 `hud.boss.*` 로 그린다. 모든 보스가 전용 틀을 갖는지는 `TopLayoutTest` 가 본다.

## 14. 메뉴 레이아웃 · 아이콘 세트 (UI 키트 B, 구현 완료)

원본: 메뉴 배경 `tools/pack/gen/menus.py`(레이아웃 등록부 `LAYOUTS`) + 부품 `tools/pack/gen/menu_kit.py`(틀·홈·트레이·버튼 받침·배너·이름판)
+ 세계 지도 `tools/pack/gen/worldmap.py`. GUI 버튼 텍스처 `tools/pack/gen/gui_icons.py`, 아이템 선언 `resourcepack/items/gui.yml`.
글리프 선언 `resourcepack/glyphs/menu.yml`, `icons_stat.yml`, `icons_ui.yml`(기존 `icons.yml` 의 gold/shard 유지). 인라인 아이콘 스프라이트
`resourcepack/sprites/icon/{stat,element,currency,class,ui}/`.
미리보기: `python3 tools/pack/preview_menus.py` → `resourcepack/build/previews/menus/<layout>.png`(×3, 바닐라 generic_54 위 합성 = 가림 검증),
`sheet_all.png`, `screen_gui1.png`/`screen_gui2.png`(1280×720, GUI 배율 1·2). 아이콘: `python3 tools/pack/preview_icons.py icon/stat` 등
(또는 `gen:gui/feature`) → `resourcepack/build/previews/icons/<tag>.png`, `<tag>_inline.png`(텍스트 줄 안 기준선 확인).

### 14.1 배치 규칙 (클라이언트 26.4 `ContainerScreen`/`ChestMenu` 에서 확인)
- 제목 = `Space(-8) + menu.bg.<name> + Space(-폭+8) + 제목`. 글리프 폭 176, 높이 = 18·rows + 113 (바닐라가 그리는 높이와 동일), ascent 13 → 윗변이 GUI 윗변.
- 컨테이너 슬롯 i 의 홈(18×18) 왼쪽 위 = (7 + 18·(i%9), 17 + 18·(i/9)). 플레이어 인벤토리 홈 윗변 = 18·rows + 30, 핫바 = 18·rows + 88.
- 바닐라 모서리는 3px 만 투명 → 배경 글리프도 같은 픽셀을 깎아 회색이 비치지 않는다. 제목(흰색 권장, 헤더 띠 y 4…14 안)과
  "Inventory" 라벨(바닐라 #404040, 바꿀 수 없음)은 어두운 잉크 위에서 안 읽히므로 라벨 자리 (5, 18·rows + 19) 에 **놋쇠 이름판**(60px + 뾰족 끝)을 깐다.
  라벨 번역문은 ≤ 56px 이어야 판 안에 들어간다.
- 버튼은 모두 `gui/<name>` 아이템 모델(16×16 평면). 배경의 "받침(seat)" = 볼록한 버튼 자리, "홈(well)" = 아이템이 놓이는 오목 칸,
  "장식 틀(ornate)" = 중요한 단일 슬롯(금 테 + 모서리 보석), "둥근 소켓" = 노드·보석·클래스 자리. 활성 탭 받침은 아래에 청록 밑줄.
- **내비게이션 줄 규약(6줄 메뉴 = 45…53)**: 45 뒤로(`gui/back`), 48 이전 쪽(`gui/arrow_prev`), 49 중앙(요약·현재 쪽·주 동작), 50 다음 쪽(`gui/arrow_next`),
  53 도움말(`gui/info`). 46·47·51·52 는 메뉴별 탭/필터. 레이아웃에 받침이 없는 자리는 빈 칸으로 둔다(배경에 그려진 홈/받침과 맞출 것).

### 14.2 레이아웃별 슬롯 맵
| 글리프 `menu.bg.` | 줄 | 기능 영역(슬롯 번호) |
|---|---|---|
| `generic_1`…`generic_6` | 1–6 | 전 칸 홈. 범용 보관함·목록 |
| `confirm` | 3 | 11 확인 받침, 13 대상(장식 틀), 15 취소 받침 |
| `equipment` | 6 | `EquipmentMenu` 와 일치: 1 투구, 10 갑옷, 19 다리, 28 신발 / 7 목걸이, 16 반지1, 25 반지2, 34 유물 / 40 무기(장식 틀) / 45 뒤로(메인 메뉴에서 열었을 때, 그 밖에는 닫기) / 49 능력치 요약, 53 도움말. 2…6 줄 중앙은 청록 실루엣(클릭 없음) |
| `main` | 6 | 기능 타일 16개: 열 1 영웅(10 캐릭터, 19 장비, 28 스킬, 37 특성), 열 3 승천(12 별자리, 21 시즌, 30 업적, 39 평판), 열 5 세계(14 일지, 23 도감, 32 공명 신전, 41 거래소), 열 7 동료(16 파티, 25 길드, 34 우편, 43 은행). 4 = 종 문장(장식), 45 캐릭터 선택, 49 프로필(장식 틀), 53 설정 |
| `character_select` | 6 | 캐릭터 6칸(열 1,2,3,5,6,7): 초상 10–12·14–16, 클래스 소켓 19–21·23–25, 3줄 = 로마 숫자 받침대. 45 뒤로, 49 시작(활성), 53 삭제 |
| `character` | 6 | 10 초상(장식 틀), 28 클래스, 37 홈. 1차 능력치 4,13,22,31,40 + 분배 받침 5,14,23,32,41. 2차 능력치 홈 7,16,25,34,43(열 8 = 분류 문양). 45/49/53 |
| `skills` | 6 | 스킬 목록 1–7·10–16·19–25(3줄×7, 안 배운 스킬 = `dim` 상태), 장착 1–5 = 37–41(숫자 새김), 43 공명 교차 슬롯(수정 테, 열리기 전 = `gui/slot_locked` + 설명 툴팁). 하단 45 뒤로, 49 포인트·초기화, 50 특성, 53 시전 설정(쪽 넘김 없음 → 48/50 화살표 홈 없음) |
| `talents` | 6 | 둥근 노드 = 열 0,2,4,6,8 × 줄 0–4 (슬롯 r·9 + c), 노드 사이 연결선, 줄마다 티어 홈. 노드 자리에 **홈·고리를 그리지 않는다**(`talent_junction`): 쪽마다(기초 · 전직 열 · 시너지) 빈 자리가 생기는데 빈 고리(금이든 새김이든)는 "여기 노드가 있다" 로 읽혔다(윈드댄서 1~5단 쪽은 25칸 중 13칸이 빈 고리였다). 자리는 격자 교차점이다: 줄 홈과 금 세로 막대가 이웃 자리 쪽으로만 칸을 지나가 가운데 작은 금 마름모에서 만난다. 노드 아이콘(16px, 자기 테)이 마름모를 덮고, 빈 자리는 연결선으로 읽힌다. NAV6 |
| `shop` | 6 | 상품 1–7·10–16·19–25·28–34, 되사기 37–41, 43 판매 받침. NAV6 |
| `forge_enhance` | 6 | 공통: 19 입력(장식), 25 결과(장식), 38·42 비용 홈, 40 실행(활성), 탭 46 강화·47 보석·51 재련·52 분해(현재 탭 활성), 45/49/53. 강화: 13 재료 받침, 22 촉매 소켓, 31 = 모루 새김 |
| `forge_gems` | 6 | 공통 + 21·22·23 보석 소켓, 13 청록 표식, 31 받침 |
| `forge_reforge` | 6 | 공통 + 4·13·22·31 접사 홈(세로 열) |
| `forge_salvage` | 6 | 입력 3×3 = 12–14·21–23·30–32, 등급 필터 받침 10·19·28, 25 결과, 공통 하단 |
| `crafting` | 6 | 레시피 목록 0–3·9–12·18–21·27–30·36–39, 재료 5,6,7,14,15,16, 33 결과(장식), 32/34 수량 −/+ 받침, 42 제작(활성). NAV6 |
| `professions` | 6 | `ProfessionMenu`: 금 테 트레이 하나에 두 띠 — 채집 문장 10·12·14·16 + 특성 소켓 19·21·23·25(청동 링, 안에 `gui/perk_pips/<고름>_<대기>` 메달), 제작 문장 28·30·32·34 + 37·39·41·43. 띠 사이 새김선, 왼쪽 열 0 에 띠 표식(녹색 새싹 = 채집, 청동 망치 = 제작), 오른쪽 열 8 에 같은 색 보석(망치 표식은 비스듬한 자루의 대장 망치 — 곧은 "T" 망치는 의자로 읽혔다). 47 음식·51 탕약 버프 소켓(바닥 줄), 45 뒤로, 49 요약(`gui/equipment_stats`), 53 도움말 |
| `bank` | 6 | 보관 0–44 (45칸, 강철 트레이), 45 뒤로, 46 개인(활성), 47 길드, 48/50 쪽, 49 쪽 번호, 51 정렬, 52 잠긴 탭, 53 |
| `mail` | 6 | 편지 5줄(r = 0…4): r·9 빈 봉인 자국(양피지에 눌린 고리 — 편지가 오면 `gui/mail/seal` 이 덮는다. 빨간 밀랍을 그려 두면 빈 우편함이 "편지 5통" 으로 읽혔다), r·9+1 편지, r·9+2 화살표 새김, r·9+3…+7 첨부, r·9+8 받기 받침. 45, 47 모두 받기(받을 것이 없으면 `dim` + 이유 툴팁), 48/49/50, 53 |
| `market` / `codex` / `achievements` | 6 | 분류 탭 0,9,18,27,36(열 0), 열 1 = 문양 + 금 구분선, 목록 7×5 = 열 2–8 × 줄 0–4. NAV6 (+ 거래소 46 내 등록, 47 판매, 51 정렬) |
| `journal` | 6 | 가죽 표지 + 양피지 두 쪽. 퀘스트 목록 1–3·10–12·19–21·28–30·37–39, 책등 탭 4,13,22,31,40, 15 선택 퀘스트(장식 — 탭이 비면 그 탭 아이콘의 `dim` + "없음" 과 어디서 받는지 툴팁. 목록 가운데 자물쇠는 "잠긴 퀘스트" 로 읽혀 뺐다), 보상 32–35, 42 추적 받침, 44 포기 받침. NAV6 |
| `constellation` | 6 | 0~4줄 = 9×5 칸 밤하늘 뷰포트(성운 띠와 별만, 소켓·연결선 없음). 노드와 연결선은 노드 아이템이 그린다(아래 성좌 연결선). 별자리판 탭 46,47,48,50,51,52, 45/49/53 |
| `reputation` | 6 | 세력 3개 = 열 1·4·7: 문장(장식) 1·4·7, 단계 보상 홈 = 같은 열 줄 1–4 (10,19,28,37 / 13,22,31,40 / 16,25,34,43). 45/53 |
| `season` | 6 | 4 시즌 문장(장식), 무료 보상 9–17, 진행 레일 18–26(`gui/season_progress[_empty]`), 프리미엄 보상 27–35(수정 트레이), 도전 37–43. NAV6 |
| `party` | 6 | 파티원 9,11,13,15,17(장식, 9 = 파티장 금 보석 — 빈 자리 = `gui/slot_member` 흉상 유령, 자물쇠 아님), 클래스 18,20,22,24,26, 행동 받침 29 초대 · 31 모집 게시(`gui/market/my_listings`) · 33 게시판 · 38 파티 대화(`gui/achievement/talk` 말풍선) · 40 파티원 표시 · 42 탈퇴/해산(파티가 없으면 `dim`). 45/53 |
| `guild` | 6 | 4 길드 문장(장식), 길드원 10–16·19–25·28–34, 기능 받침 37,38,39,41,42,43. NAV6 |
| `friends` | 6 | `FriendsMenu`: 4 요약(장식, 청록 깃발 — 길드의 파랑과 갈림, `gui/achievement/friends` 악수), 친구 7×4 = 10–16·19–25·28–34·37–43(강철 트레이, 열 0·8 기둥), 친구가 없으면 22 = `gui/slot_member`. 45 뒤로, 46 추가, 47 차단 목록(`gui/slot_locked` — 차단된 이름 칸과 같은 그림, 45 의 X 와 갈림), 48/49/50 쪽, 51 소셜 설정, 53 도움말(52 받침 없음) |
| `waystones` | 6 | 세계 지도 위 공명 신전 16칸(유리 렌즈 소켓: 금 링 안쪽은 지도가 램프 2단 어둡게 비침 — `worldmap.lens_socket`). 지역 기호는 소켓 사이 빈 칸에만 그린다: 2·3 툰드라, 7·16 종탑, 13·22 깊은 골, 19·28 녹슨 숲, 24·33 사구, 30·31 평원, 36·37 늪, 40·41 항구. 45/49/53 |
| `settings` | 5 | 설정 4줄(r = 0…3) × 2열: 아이콘 홈 r·9+1 / r·9+5, 토글 받침 r·9+3 / r·9+7(`gui/toggle_on/off`). 36 뒤로, 39 이전·40 중앙·41 다음, 44 도움말 |
| `trade` | 6 | 내 제안 0–3·9–12·18–21·27–30(금 트레이), 상대 5–8·14–17·23–26·32–35(강철 트레이), 4·13… 열 = 교환 새김. 36 내 골드, 38 내 확인, 40 중앙 상태, 42 상대 확인, 44 상대 골드. 45 취소, 49 확정(활성), 53 |

NAV6 = 45 뒤로, 48 이전, 49 중앙, 50 다음, 53 도움말. 48/50(은행 48/50, 우편 48/50, 설정 39/41)은 받침 바닥에 어두운 새김 화살표(`menu_kit.engraved_chevron`)가 있어 "넘길 쪽 없음" 이 빈 구멍이 아니라 꺼진 화살표로 읽히고, 쪽이 있으면 `gui/arrow_prev/next` 아이콘이 그 위를 덮는다. 위 맵 외의 슬롯을 쓰려면 배경 레이아웃을 먼저 고친다(`menus.py` 의 해당 `@layout`).

### 14.3 아이콘 세트
| 글리프 | 크기 / ascent | 내용 |
|---|---|---|
| `icon.stat.<Stat id>` (42 + `weapon_damage`) | 9×9 / 8 | `Stat.java` 의 모든 id. 원소 피해 % 는 원소 아이콘 재사용, 원소 저항은 원소색 방패 |
| `icon.element.<physical/fire/frost/lightning/void/holy>` | 9×9 / 8 | 원소 램프 색 |
| `icon.currency.gold` / `shard` | 8×8 / 7 | 기존 `icons.yml` |
| `icon.currency.bounty_token` / `rift_crystal` | 8×8 / 7 | 현상금 증표(금 방패 메달), 균열 수정(보라) |
| `icon.class.<vanguard/seeker/arcanist/cantor>` | 9×9 / 8 | 인라인. `.emblem` = 16×16 / 11 (`gui/class/<id>` 텍스처 공유). 문장 모티프: 뱅가드 = 대검(빨강 법랑), 윈드체이서 = 교차한 화살(초록), 아르카나 = 금 갈퀴에 물린 공명 수정 지팡이(파랑), 오라클 = 울림 호 사이의 금 간 종(청록). 인라인 9×9 도 같은 모티프(윈드체이서 인라인은 활) |
| `icon.ui.quest_available/repeatable/turnin/in_progress` | 9×9 / 8 | 주황 ! / 청록 ! / 금 ? / 회색 ? |
| `icon.ui.npc_merchant/blacksmith/banker/trainer/guide/guild/rift/market` | 9×9 / 8 | NPC 역할 표지 |
| `icon.ui.crit` | 9×9 / 8 | 치명타 피해 숫자 앞 |
| `icon.ui.lock/check/cross/arrow_left/right/up/down/star/star_empty` | 8×8 / 7 | |
| `icon.ui.socket_empty/socket_filled`, `icon.ui.rarity.<7 등급>` | 7×7 / 7 | 등급 보석 = 등급 램프 |
| `icon.ui.tier_dot` / `tier_dot_empty` | 5×5 / 6 | 강화 단계 점 |

### 14.4 GUI 버튼 (`item_model resona:gui/<name>`, 16×16)
- 배지 계열: 모서리 깎은 법랑판 + 테 + 좌상단 광택 + 외곽선 있는 상감 문양. 법랑 색이 분류를 말한다 —
  영웅(빨강) 승천(청록) 세계(연두) 동료(파랑) 시스템(강철) 대장간(구리) 확인(초록) 위험(빨강) 정보(파랑).
- `gui/feature/<character|equipment|skills|talents|constellation|season|achievements|reputation|journal|codex|waystones|market|party|guild|mail|bank|settings|character_select|forge_enhance|forge_gems|forge_reforge|forge_salvage>`
- `gui/close`, `cancel`, `confirm`, `back`, `arrow_next`, `arrow_prev`, `arrow_up`, `arrow_down`, `info`, `sort`, `slot_locked`, `equipment_stats`, `toggle_on`, `toggle_off`, `season_progress`, `season_progress_empty`
- `gui/perk_pips/<c>_<r>`(c 고른 특성 0–4, r 고를 수 있는 특성, c + r ≤ 4 — 15장): 전문 기술 특성 메달. 25·50·75·100 숙련 = 위 · 오른쪽 · 아래 · 왼쪽 보석 4개(시계 방향으로 채움), 금 = 고름, **속 빈** 초록 = 숙련은 됐고 고를 특성이 기다림(색 + 모양), 새김 = 아직. 청동 링 소켓 안에 앉도록 링 밖은 투명. 토글 스위치를 둥근 소켓에 얹으면 "설정" 으로 읽힌다
- `gui/class/<id>`(클래스 문장: 상감 마스크가 아니라 재질 색으로 직접 칠한 문양 — `gui_icons.PAINTED`, 외곽선 자동), `gui/slot_<EquipSlot id>`(빈 장비칸 유령 실루엣: main_hand helmet chest legs boots ring amulet relic), `gui/slot_member`(같은 새김 유령의 흉상 — 빈 파티 자리 · 친구 없음), `gui/rarity/<등급>`(등급 필터 보석)

## 15. 바닐라 GUI 리스킨 (UI 키트 C, 구현 완료)

원본: `tools/pack/gen/vanilla_gui.py`(컨테이너·핫바·슬롯·툴팁 기본값), `tools/pack/gen/vanilla_widgets.py`(버튼·슬라이더·체크박스·탭·
입력칸·스크롤바·토스트). 모두 `menu_kit` 의 잉크 패널 어휘(§6)를 그대로 쓴다. 미리보기: `python3 tools/pack/preview_vanilla_gui.py`
→ `resourcepack/build/previews/vanilla_gui/`(인벤토리·상자 1/3/6줄·제작대·화로·핫바·위젯 목업).

| 대상 | 경로(assets/minecraft/textures/gui/…) | 내용 |
|---|---|---|
| 생존 인벤토리 | `container/inventory.png` | 방어구 홈 열, 아치형 초상 벽감(키스톤 청록 보석, 금 아치선, 바닥 체커 1줄) + 금 테 받침대와 청록 울림 고리(모델 발밑), 왼손 홈, 놋쇠 이름판 위 "제작" 라벨, 2×2 제작 홈, 새김 화살표, 금 고리 결과 홈, 종 문장 + 울림 호 |
| 상자·통·엔더 상자 | `container/generic_54.png` | 두 조각 블릿(위 rows·18+17 px, 아래 v=126 부터 96 px)에 맞춰 1–6줄 모두 이음매 없음. 제목·"보관함" 라벨 뒤 놋쇠 이름판(86 / 60 px) |
| 제작대 | `container/crafting_table.png` | 3×3 홈(29,16), 26×26 결과 상자(119,30), 새김 화살표(90,35), 라벨 판(29,6)·(8,72) |
| 화로·훈연기·용광로 | `container/{furnace,smoker,blast_furnace}.png` + `sprites/container/<종류>/{lit,burn}_progress` | 제목은 가운데 정렬 → 이름판도 가운데(58…118). 불꽃 14×14·화살표 24×16 은 새김 홈 + 같은 실루엣의 점등 스프라이트(불 램프 / 금) |
| 셜커 상자 | `container/shulker_box.png` | 176×167, 3×9 홈(7,17), 제목판(5,5)·"보관함" 판(5,72) |
| 깔때기 | `container/hopper.png` | 176×133, 5칸 홈(43,19), 라벨 판(5,5)·(5,38) |
| 발사기·공급기 | `container/dispenser.png` | 제목 가운데 → 이름판 가운데(58…114), 3×3 홈(61,16) |
| 핫바 | `sprites/hud/hotbar*.png` | 잉크 홈 9칸(바닥 알파 220), 금 테. 선택 테두리 = 밝은 금 링 + 위쪽 청록 보석 홈 |
| 슬롯 강조 | `sprites/container/slot_highlight_{back,front}` | 뒤 = 완전 투명, 앞 = 홈 가장자리(3…20)의 금 모서리 괄호 4개(팔 4 px, 좌상 `gold.5` → 우하 `gold.3`) + 괄호 안쪽 청록 1 px. 채움·변선이 없어 화면 패널 글자 위로 번지지 않는다(§17) |
| 빈 방어구 칸 | `sprites/container/slot/{helmet,chestplate,leggings,boots,shield}` | `gui_icons.ghost` 와 같은 새김 실루엣 |
| 레시피 책 버튼 | `sprites/recipe_book/button[_highlighted]` | 금 테 잉크 버튼 + 가죽 장정 책(청록 보석) |
| 상태효과 배경 | `sprites/{container/inventory,hud}/effect_background[_ambient]` | 잉크 판 + 금 테(신호기 효과 = 강철 테) |
| 기본 툴팁 | `sprites/tooltip/{background,frame}` | `common` 스타일과 동일(희귀도 없는 아이템·위젯 툴팁) |
| 위젯 | `sprites/widget/{button,slider,slider_handle,checkbox,scroller,tab,text_field}*` | 버튼: 잉크 판 + 금 테(호버: 밝은 금 + 청록 밑줄, 비활성: 무쇠 테). 나인슬라이스 테두리는 우리 값(버튼 4)으로 mcmeta 를 함께 쓴다 |
| 토스트 | `sprites/toast/{advancement,recipe,tutorial,now_playing,system}` | 잉크 판 + 금 테. 업적·레시피 토스트는 아이콘(8,8) 자리에 금 고리 홈 + 세로 새김선(x 28) |

배치 규칙(26.4 클라이언트 확인): `InventoryScreen` 제목 (97,6), 레시피 버튼 (104, 61), 모델 시저 (26,8)–(75,78);
`CraftingScreen` 제목 x 29, 버튼 (5, 34); `AbstractFurnaceScreen` 제목 가운데, 불꽃 (56,36) 아래에서 위로, 화살표 (79,34) 왼쪽에서 오른쪽,
버튼 (20, 34); 모든 컨테이너 "보관함" 라벨 (8, 이미지 높이 − 94). 라벨 색 #404040 은 바꿀 수 없으므로 라벨 자리는 반드시 놋쇠/양피지 판 위에 둔다.

실제 클라이언트 검수: `python3 tools/client/scripts/gen_qa_final.py` → `tools/client/scripts/qa_final_<W>x<H>_g<S>.yml` 5종
(1280×720·1920×1080 × GUI 2·3·4). `session.py --script …` 결과는 `resourcepack/build/screens/qa_final/<W>x<H>_g<S>/`.
검수 계정은 `ResonaArtQA` 이다. 플러그인이 캐릭터 없는 플레이어를 캐릭터 선택 메뉴(림보)에 가두므로, 새 서버에서는 먼저
`session.py --script tools/client/scripts/qa_art_character.yml` 로 캐릭터를 한 번 만든다(1280×720 GUI 2 클릭 좌표 — 생성 대화창
배치가 바뀌면 좌표를 다시 잡는다). 스크립트는 시작 시 "리스폰" 자리를 한 번 눌러 이전 세션에서 죽은 상태를 풀어 준다.

## 무기 배치 B — 지팡이 · 마도서 · 종망치 · 종지팡이 (weapons-b, 구현 완료)

범위: `docs/modules/item.md` §8.3 의 staff · tome · bellhammer · bellstaff × 8 밴드(32종), 전설 무기 6종
(prism_heart, ashen_hymn, eye_of_hollow, dawn_bell, mire_requiem, last_toll), 세트 무기 2종(prism_sage_weapon = 지팡이,
ashen_choir_weapon = 종망치), 탄약 `ammo/resonant_quiver`. 선언은 `resourcepack/items/weapons_b.yml` 하나.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/weapons_b.py` | 평면 스프라이트 원본(행 문자열 + 템플릿). `python3 tools/pack/art/weapons_b.py` 로 `resourcepack/sprites/item/weapon_b/*.yml` 을 다시 쓴다. `--preview` 는 시트만 |
| `tools/pack/art/legendary_b.py` (+ `hero_kit.py`·`hero_designs.py`) | 3D 전설·세트 8종 원본(영웅 무기 기준, 2 텍셀/단위 = 32 px/블록, 부위별 재질). 실행하면 `resourcepack/models/weapon_b/<id>.json` 과 아틀라스 `resourcepack/sprites/item/weapon_b/3d/<id>.yml`, 미리보기 `build/previews/legendary_b/<id>.png`(정면·뒤·¾·¾뒤·옆·위 + 아이콘 5배경 1·2·3배) 를 쓴다. 손·바닥 변환은 `hero_display.PRESETS` 의 staff / bellhammer |
| `tools/pack/art/weapons_b_models.py` + `wb_model.py` | (옛 1차 모델, 16 px/블록 램프 상자) — 이제 `--legacy-write` 를 줄 때만 모델을 쓴다. 기본 실행은 미리보기만 |
| `tools/pack/art/wb_common.py` | 외곽선(4-이웃 ink.1, `*` 강제 / `_` 금지), 시트 렌더(×8 + 하늘·풀·어두운·중간 배경 ×1/×2) |
| `resourcepack/build/previews/weapons_b/` | `staff/bellstaff/bellhammer/tome/ammo/icons.png` 시트 (3D 미리보기는 `build/previews/legendary_b/`) |
| `tools/client/scripts/weapons_b_{legend,family,inv_g3}.yml` | (1차) 실제 클라이언트 검수(1·3인칭, 인벤토리, 툴팁, 바닥). 결과 `resourcepack/build/screens/weapons_b/<name>/` |
| `tools/client/scripts/gen_weapons_b_review.py` | 아트 디렉터 검수 한 세션(41종): 계열마다 핫바 8칸 1인칭, 마네킹 3블록(정면·좌우·뒤·¾)·10블록, 바닥·액자, 생존 인벤토리, `rpgitem give` 툴팁. `--gui 2|3` → `weapons_b_review_g{2,3}.yml`, 결과 `build/screens/weapons_b/review_g{2,3}/` |

새 팔레트 램프(§2 표에 반영): `material.rust`(부식 철 4단 — 녹슨나무 밴드·장송 종), `material.ash`(그을린 나무·그을음·재 5단 —
잿빛 수렁 밴드·잿빛 오라클). 둘 다 색상 이동 램프(어두운 쪽은 붉은/보랏빛 쪽으로).

### 쥐는 자세
(이제 밴드 32종의 손·바닥·액자 모습은 3D 전파 모델 `weapon3d/<id>` (`band_weapons.py` + `band_b.py`, 다른 담당) 이고, 아래 평면
스프라이트는 GUI 아이콘·파티클로 쓰인다. 아래 자세는 평면 스프라이트를 손에 들던 때의 기록 — 3D 전파 모델도 같은 밴드 디자인 표를 따른다.)
- 지팡이·종지팡이: `handheld_rod`(바닐라 낚싯대 자세). 막대는 왼쪽 아래 (1,13) → 오른쪽 위 45°, 머리는 오른쪽 위 7×7 안.
- 종망치: `handheld`. 머리는 "종 철퇴" — 종을 똑바로 세운 실루엣(입이 아래)으로 그려 1× 에서도 종으로 읽힌다. 자루는 (5,9)→(1,13).
- 마도서: (3D 전파 전) `generated` + 손 변환 덮어쓰기 `&tome_hold`. 바닐라 generated 3인칭은 책을 쟁반처럼 눕혀(정면에서 검은 선)
  1인칭은 화면 오른쪽 아래를 다 덮었다 → 영웅 마도서(`hero/tome_deep`, `PRESETS["tome"]`)와 같은 자세: 똑바로 세워 앞 표지가 든 사람 쪽,
  1인칭 0.32. 회전은 영웅 자세 × Ry(−90)(평면 스프라이트 앞면은 +Z, 영웅 책 앞면은 −X) = 3인칭 (90, 0, 0), 1인칭 (−15, 0, 0).
- 화살통: `generated`, 운반체 화살(ammo.yml 의 `model: ammo/resonant_quiver`). 가죽 통 + 금 띠 + 청록 징, 청록 입구에서 나무 살과
  결정 깃의 "울림 화살" 셋이 솟는다(살을 보여야 지팡이가 아니라 화살통으로 읽힌다).

### 밴드별 디자인 (같은 밴드 = 같은 재료 언어, 같은 계열 = 같은 실루엣 뼈대)
| 밴드 | 재료 언어 | 지팡이 | 종지팡이 | 종망치 | 마도서 |
|---|---|---|---|---|---|
| fields | 물푸레나무·노끈·청동 | 위·옆 두 갈래로 갈라진 가지 사이에 불씨 + 잎 한 쌍 | 나무 Γ 걸이 + 청동 종 | 청동 종 + 정수리 노끈 매듭 + 리벳 박은 쇠띠 + 자루 노끈 | 가죽 표지 + 불씨 문장 |
| rustwood | 부식 철(`rust`)·톱니 | 검은 쇠 막대 + 녹 톱니, 녹 톱니바퀴 머리, 불꽃 축 | 검은 쇠 막대·걸이 + 청동 톱니 관절, 쇠 테 두른 녹 종 | 녹 종 + 강철 관 + 부식 구멍 | 녹 철판 표지 + 톱니 + 녹 걸쇠 |
| dunes | 놋쇠·모래천·유리 | 금 갈퀴가 긴 프리즘을 쥠(분광 픽셀) | 놋쇠 Γ + 모래 술 + 유리 종 | 모래시계 종: 놋쇠 갓·허리 고리·입술, 유리 속 위쪽 남은 모래 + 흘러내림 + 입에 쌓인 호박빛 모래 | 햇볕에 그은 모래빛 양피지(`parch.3`) + 금 모서리 + 프리즘 |
| tundra | 서리 강철·얼음 | 면 친 얼음 조각 셋 | 강철 막대 + 고드름 + 둥근 방울 | 얼음 종 + 정수리·어깨에 쌓인 눈 + 서리강철 입술 아래 고드름 둘 | 서리 표지 + 오선 3줄 + 8분음표 하나 + 위 가장자리에 쌓인 눈 |
| mire | 그을음(`ash`)·불씨 | 그을린 막대(불씨 금) + 화로 + 재 끝 불꽃 | 재빛(`ash.2–4`) 종 + 불씨 금 + 금 입술 | 재빛 종을 정수리에서 입술까지 가르는 불씨 금(`fire.1/2`) + 오른쪽이 떨어져 나간 금 테 | 재 천 + 탄 모서리 + 금 종 문장 |
| deep | 공허 강철(`vio`)·공허빛 | 갈라진 막대 끝에 박힌 심연 결정 조각(빛나는 공허 결) + 감아 쥔 촉수 둘 (눈은 전설 공허의 눈 몫) | 공허 갈고리 + 등불 종 + 청록 빛 | 보라 종 + 세 가시 공허강철 관 + 입에서 고여 흘러나오는 공허빛(외곽선 없음) | 보라 가죽 + 사슬 띠 + 공허 눈 |
| belfry | 검은 철·금(침묵 교단) | 금 마름모 홀 + 보라 침묵 보석 | 금 지붕 덮개 + 금 종 | 금 종 + 새김 띠 + 강철 첨탑 | 검정 + 금 테 + 보라 자물쇠 |
| resonant | 금·청록 결정(공명) | 금 U 받침 + 청록 결정 | 금 초승달 걸이 + 결정 꼭지 + 청록 종 | 면 친 청록 결정 종 + 금 띠 | 크림 + 금 틀 + 청록 결정 |

색 규칙: 보라 = 불협·적(침묵 교단, 심연), 청록 = 공명·플레이어. belfry 의 보라 보석/자물쇠와 resonant 의 청록 결정은 이 규칙을 따른다.

### 3D 전설·세트 무기 (영웅 무기 기준, `legendary_b.py`)
영웅 무기 키트(`hero_kit.py`, 2 텍셀/단위 = 32 px/블록)로 부위를 하나씩 쌓았다. 지팡이 틀 = +Y 로 서고 자루 x = z = 8, 쥐는 점
(8, 1.5, 8). 종망치 틀 = 종을 입이 아래로 자루 위에 세운 "종 철퇴", 쥐는 점 (8, −4, 8). 손·바닥·액자 변환은 계열 영웅 무기와 같은
`hero_display.PRESETS["staff"|"bellhammer"]` (지팡이 1인칭 0.36·3인칭 z 45 / 종망치 1인칭 0.3·3인칭 z 35). 발광은 결정·눈·균열·불꽃에만
(프리즘 12, 눈 11 + 흰자 6, 균열 15, 불꽃 12–14, 새벽빛 10). 결정·불꽃은 축 상자 + 45° 상자(0.83)의 팔각 단면 — 26.4 손 자세에서 카메라는 축 상자의 서쪽 면을
정면으로 보고 그 면은 아이템 빛을 다 받지만(0.925), 45° 돈 면만으로 된 프리즘·불꽃은 두 면 다 빛 0.5 를 받아 회색 판·갈색 병으로 읽혔다
(실제 클라이언트에서 픽셀 값으로 확인, `shade: false` 는 손에 든 아이템 빛에 영향이 없다). 유리는 거의 흰색(`frost.2`)이 아니라 채도 있는 `frost.1` 몸 + 밝은 세로 반짝임 한 줄(흰 몸은 손 음영에서 회색 판으로 읽혔다).
종 입은 검은 뚜껑이 아니라 가운데로 어두워지는 계단 고리(`ink.4 → ink.2 → ink.1 → ink.0`) — 바닥에 눕혔을 때 속이 빈 종으로 읽힌다. GUI·액자·선반은 16×16 아이콘(`sprites/item/weapon_b/icon/<id>`).

| id | 3D 모델 (상자 수) | 이야기 부품 |
|---|---|---|
| prism_heart | 놋쇠 자루 + 바다유리 구슬 넷, 모래천 손잡이, 사암 받침 컵 + 금 테, 금 갈퀴 넷(둘은 넓은 면, 둘은 옆 면), 45° 돌린 프리즘 (49) | 얼음빛 유리 프리즘의 아래쪽 면이 빛을 색띠로 가르고, 옆으로 빨강·노랑·파랑 가른 빛 세 줄기가 뻗는다 |
| ashen_hymn | 불씨 결 하나가 굽이치는 그을린 자루, 검은 상복 천 손잡이, 그을음 쇠 향로 + 금 테 + 불씨 더미 (54) | 향로 위 네 갈빗대가 첨두 아치로 모이는 우리(금 쐐기돌) 안에 가늘어지는 찬가 불꽃(주황 껍질 + 옅은 금 심) + 끝에서 떠오르는 재 두 점 |
| eye_of_hollow | 어긋난 마디로 비틀린 공허강철 자루(보라 나선 상감 한 줄), 두 마디 갈퀴 넷 (51) | 갈퀴 사이에 떠 있는 눈알: 서·동 면에만 빛나는 홍채 + 세로 동공 (네 면 모두 홍채면 ¾ 시점에서 두 눈 = 얼굴로 읽혔다; 팔각 모서리는 홍채를 가리지 않게 0.68) |
| prism_sage_weapon | 상아 자루 + 흰 금 고리, 세트 청록 천 손잡이 (45) | 아스트롤라베: 넓은 면의 흰 금 자오선 고리 + 수평 적도 고리 안 작은 프리즘, 자오선 위 빨강·노랑·파랑 구슬 |
| dawn_bell | 옅은 물푸레 자루 + 크림 감개, 새긴 해 띠를 두른 금 종 철퇴 (39) | 정수리 위로 부채꼴 새벽빛 아홉 줄기(넓은 면) + 옆 네 줄기 |
| mire_requiem | 녹 띠 검은 쇠 자루 + 가죽 손잡이, 녹 흘러내림·부식 구멍·고인 녹 턱의 장송 종 + 걸이 고리 (54) | 입술에 사슬로 매달린 작은 죽은 종 둘(짧은 사슬 −Z, 긴 사슬 +Z — 비대칭 장식) |
| last_toll | 금 고리 검은 쇠 자루, 새긴 금 목, 1.25배 큰 금 종 + 금 첨탑 (47) | 입술에서 어깨까지 넓은 면 양쪽을 지그재그로 가르는 청록 균열(층마다 잘라 붙인 발광 띠, 둘레는 어두운 금) |
| ashen_choir_weapon | 그을음 강철 자루 + 크림 감개, 그을음 강철 종 + 흰 금 입술 (30) | 작은 종 입 무늬를 새긴 흰 금 오라클 띠, 정수리 흰 금 잔에 성화 |

### 아트 디렉터 검수 (weapons-b critique)
스크립트 `tools/client/scripts/gen_weapons_b_review.py --gui {2,3} [--groups st bs bh tm q leg]` → `weapons_b_review_g{2,3}.yml` →
`python3 tools/client/session.py --display <N> --script tools/client/scripts/weapons_b_review_g2.yml` 한 번에 41종(106장): 계열마다 핫바
8칸 1인칭, 마네킹 3블록 정면·좌우·뒤·¾ + 10블록, 바닥·액자, 생존 인벤토리, `rpgitem give` 툴팁. 결과
`resourcepack/build/screens/weapons_b/review_g2_before/`(고치기 전, 옛 팩 고정), `review_g2/`(고친 뒤, 3D 전파 모델 포함),
`review_g3a/`·`review_g3b/`·`review_g3/`(GUI 3, 전설·세트 2·3·4차 수정을 하나씩 확인 — 마지막이 기준 화면).

이름: 플러그인 참조 41개(밴드 32 + 전설 6 + 세트 2 + `ammo/resonant_quiver`) 모두 `manifest.json` 에 있음, 자홍(누락) 텍스처 없음.

고친 결함:
- 3D 전설·세트 8종(옛 `weapons_b_models.py`, 16 px/블록 램프 상자)이 3인칭에서 창처럼 수평으로 들렸고 종망치 머리는 옆으로 누워 상자·틀로
  읽혔다 → `legendary_b.py` 로 영웅 무기 기준(2 텍셀/단위, 부위별 재질, 30–54 상자)으로 다시 만들고 손 변환은 `hero_display.PRESETS`.
  공허의 눈은 팔각(45°) 상자 모서리가 네 축 면의 홍채를 가려 0.68 로 줄였고, 마지막 종소리 균열은 층마다 반지름이 달라 점선처럼
  끊겨 층마다 잘라 붙인 발광 띠로 바꿨다.
- 2차(실제 클라이언트): 프리즘(프리즘 심장·프리즘 현자)의 거의 흰 유리가 손 음영에서 회색 석판으로 읽힘 → 채도 있는 얼음빛 유리 + 반짝임
  한 줄 + 축 상자를 더한 팔각 단면(손에서 정면 면이 빛을 받는다, 분광 띠는 그 면에). 잿빛 찬가 불꽃이 회색 끝·갈색 몸의 "병"으로 읽힘 →
  가늘어지는 팔각 주황·금 불꽃 + 재 두 점. 공허의 눈이 ¾ 시점에서 두 홍채 = 유령 얼굴로 읽힘 → 홍채는 서·동 면에만(한 번에 하나).
  바닥에 눕힌 종망치의 입이 검은 사각 뚜껑으로 보임 → 가운데로 어두워지는 계단 고리.
- 평면 마도서 7종이 바닐라 generated 자세로 3인칭에서 쟁반처럼 눕고(정면에서 검은 선) 1인칭 화면을 덮었다 → `&tome_hold`
  (영웅 마도서 자세 × Ry(−90)). 지금은 3D 전파 모델이 손 모습을 맡는다.
- 밴드 스프라이트(지금은 GUI 아이콘 + 3D 전파의 디자인 기준): 종망치 fields·dunes·tundra·mire·deep 가 belfry 의 색만 바꾼 복제 →
  밴드마다 실루엣 하나씩(노끈 매듭·리벳 띠, 모래시계 종, 눈 + 고드름 둘, 불씨 금 + 떨어져 나간 테, 가시 관 + 흘러나오는 공허빛).
  staff_deep 이 전설 공허의 눈과 같은 "보라 눈" → 결정 조각 + 촉수 둘. staff_fields 가 staff_mire 와 같은 횃불 실루엣 → 두 갈래 가지 +
  불씨 + 잎. staff_rustwood 가 몽둥이처럼 읽힘 → 쇠 막대 + 녹 톱니바퀴. bellstaff_rustwood 가 뭉개짐 → 쇠 걸이 + 청동 톱니 관절 + 쇠 테 종.
  bellstaff_mire 대비 부족 → 재빛 몸 + 금 입술 + 불씨 금. tome_tundra 의 얼굴·다리처럼 읽히던 무늬 → 오선 + 8분음표 + 위 가장자리 눈.
  tome_dunes 가 tome_resonant(크림 + 금) 와 겹침 → 그은 양피지 `parch.3/2/1`.

확인만 하고 그대로 둔 것: 화살통은 바닐라 generated 자세(화살 운반체)로 문제없음. 평면 마도서의 뒷면은 앞 그림의 거울상(generated 의 본성) —
3D 전파 모델로 대체됨. 영웅 무기(staff_resonant, bellstaff_fields, bellhammer_rustwood, tome_deep)와 3D 전파 모델(`weapon3d/*`)은 각 담당 소유라
손대지 않았다 — 실제 화면에서 본 것은 아래 남은 일에 적는다.

남은 일(3D 전파 담당에게): `weapon3d/staff_dunes` 프리즘도 흰 유리 + 45° 면만이라 손에서 빛 0.5 의 회색으로 읽힘(위 프리즘 처방: 채도 있는 유리 + 축 상자), `weapon3d/bellstaff_tundra` 종이
회색 덩어리로 읽힘(얼음빛·고드름 대비 부족), 3D 종망치·종지팡이의 종 입도 바닥에서 검은 뚜껑이면 같은 계단 고리 처방.

## 무기 배치 A — 대검 · 검과 방패 · 쌍단검 · 활 (weapons-a, 구현 완료)

범위: `docs/modules/item.md` §8.3 의 greatsword · sword_shield · daggers · bow × 8 밴드(32종), 전설 무기 6종
(first_toll, frozen_vow, bellsplitter = 대검 / whisper_of_wind, glass_tear, silent_volley = 활), 세트 무기 2종
(bellwarden_oath_weapon = 대검, windrunner_weapon = 활). 모델 id 는 플러그인 기본값 `weapon/<id>`. 선언은
`resourcepack/items/weapons_a.yml` 하나.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/weapons_a.py` | 16×16 평면 스프라이트 원본(대각 좌표 d = x−y 칼날 방향, t = x+y 가로 방향 + 손으로 찍은 행 블록). 실행하면 `resourcepack/sprites/item/weapon/*.yml` 을 다시 쓴다. 밴드 재료 키(`MAT`)는 모든 계열이 공유 |
| `tools/pack/art/wpn_canvas.py` | 캔버스(대각 채우기, 선, 스탬프, 4-이웃 ink.1 외곽선, `_` 금지 / `*` 강제) |
| `tools/pack/art/legendary_a.py` | 전설 무기 6종의 진짜 3D 모델(영웅 무기 키트 `hero_kit.py` 로 부위를 하나씩 쌓는다: 금속·감개·보석 재질, 2 텍셀/단위). 실행하면 `resourcepack/models/weapon/<id>.json`(+ 활 `_pulling_0..2`, 아틀라스 공유), 텍스처 `sprites/item/weapon/<id>_3d.yml`, 미리보기 `resourcepack/build/previews/legendary_a/<id>.png`(정면·뒤·¾·옆·위) 를 쓴다. 손 변형은 `hero_display` 의 대검/활 값 |
| `tools/pack/art/weapons_legendary.py`, `weapons_a_3d.py` + `voxel.py` | (옛 방식) 16 px 디자인 복셀 돌출. `weapons_a_3d.py` 는 이제 `--voxel` 을 줄 때만 쓴다 — 기본 실행은 아무것도 덮어쓰지 않는다(`BOW_DISPLAY`·`rescaled` 는 `hero_display` 가 계속 쓴다) |
| `tools/pack/preview_weapons.py` | `python3 tools/pack/preview_weapons.py greatsword_ --tag gs` → `resourcepack/build/previews/weapons/<tag>.png` (×8 어두운/중간 배경 + 슬롯 ×1·×2·×3) |
| `tools/pack/preview_3d.py` | `python3 tools/pack/preview_3d.py weapon/first_toll weapon/glass_tear_pulling_2 …` → `previews/weapons/3d_<id>.png` (모델 JSON 에서 복셀을 다시 세워 정면·왼쪽 위 ¾·동쪽 옆면으로 그린다 — 두께·부위 돌출 확인용) |
| `tools/client/scripts/gen_weapons_a_review.py` | 아트 디렉터 검수용 한 세션 스크립트 `weapons_a_review_g{2,3}.yml`: 새 계정 생성 → 계열마다 핫바 8칸 1인칭, 활은 `toggleUse` 로 실제 당김 3순간 + F5 자기 시점(쉼/당김), 마네킹 3블록(정면·좌우·뒤·¾)·10블록, 바닥·액자, 생존 인벤토리, 마지막에 `rpgitem give` 툴팁. 계열 시작마다 `time set noon`, 화면마다 채팅 지움. 끝나면 `options.txt` 의 `toggleUse` 를 false 로 되돌린다(헤더 명령) |
| `tools/client/scripts/gen_weapons_a.py` | 실제 클라이언트 검수 스크립트 생성: `weapons_a_<greatsword|sword_shield|daggers|bow|legendary>_g{2,3}.yml` (1인칭, 마네킹 3인칭 정면·측면·왼손, 바닥 아이템·액자, 생존 인벤토리, 칸마다 툴팁). 결과 `resourcepack/build/screens/weapons_a/<group>_g<S>/` |

### 쥐는 자세와 파이프라인
- 대검·검과 방패·쌍단검: `handheld`. 손잡이 왼쪽 아래 → 끝 오른쪽 위. 대검 틀: 칼날 d −1..12(t 13..16), 가드 d −3..−2,
  손잡이 d −9..−4, 폼멜 d −12..−10. 쌍단검은 앞 단검 + 좌우 반전한 뒤 단검(각자 외곽선). 검과 방패는 방패(왼쪽 위, (1,1) 띄움) 앞에 검.
- 활: `type: bow` → 부모 `minecraft:item/bow`(바닐라 활 손 자세). 몸체는 왼쪽 위로 휘고, 시위는 오른쪽 위 끝 ↔ 왼쪽 아래 끝,
  당긴 화살은 x = y 대각선(촉이 왼쪽 위). `pulling: [p0, p1, p2]` 를 주면 빌드가 아이템 정의를
  `condition(using_item) → range_dispatch(use_duration × 0.05, 0.65 / 0.9)` 로 감싼다(바닐라 bow.json 과 동일). 시위·화살은
  외곽선 없이 그린다(외곽선이 붙으면 시위가 두꺼운 검은 줄이 된다).
- 3D 전설: `type: model` + `pulling: [weapon/<id>_pulling_0..2]`(활) + `icon:` → 빌드가
  `select(display_context: gui → <id>_icon, 나머지 → 3D)` 로 감싼다. 인벤토리·핫바는 16×16 아이콘, 손·바닥·액자·머리는 3D.
  `validate.py` 는 정의 트리 안의 모든 모델 참조를 검사한다.
- (옛 방식, 지금은 쓰지 않음) 복셀 돌출(`voxel.py`): 디자인 픽셀 하나 = 0.5 단위 기둥, 두께는 부위별(칼날 가장자리 0.25, 면 0.5, 등줄기 0.75, 가드·폼멜
  1.25–1.75, 보석 1.5, 시위 0.15). 같은 두께가 이어지는 가로 구간은 한 요소로 합치고, 남쪽 면 = 그림, 북쪽 면 = 좌우 반전,
  옆면 = 1 px 띠, 가려진 옆면은 생략, 회전 없음. 외곽선 픽셀은 이웃 중 가장 두꺼운 부위의 두께를 받아 테두리가 부피를 감싼다.
- 손 크기: 대검 손잡이는 모델 (4,4), 활 손잡이는 (4,11.5)(바닐라와 같은 자리). 1인칭/3인칭 크기를 줄일 때
  `rescaled()` 가 손잡이가 손에 남도록 이동값을 보정한다(대검 1인칭 0.56·3인칭 0.72, 활 0.64·0.85). 왼손은 바닐라처럼 오른손의
  y/z 회전만 뒤집는다.

### 밴드별 디자인 (밴드 = 재료 언어, 계열 = 실루엣 뼈대, 위 밴드일수록 장식이 늘어난다)
| 밴드 | 재료 언어 | 대검 | 쌍단검 | 검과 방패 | 활 |
|---|---|---|---|---|---|
| fields | 회색 철·물푸레·황갈 가죽, 장식 없음 | 넓고 밋밋한 철 칼날, 나무 가로대 | 쥐잡이 칼 | 판자 버클러 + 철 돌기 | 짧은 물푸레 활 |
| rustwood | 부식 철·톱니·청동 녹 | 등 쪽 톱니, 녹 꽃, 볼트 박힌 청동 가드 | 마디 진 거미 다리 발톱 | 녹슨 히터 방패 + 톱니바퀴 | 덩굴 철 장궁 + 덩굴손 |
| dunes | 바다유리·사암·청동 | 배가 부른 유리 칼날 + 햇빛 반짝임, 초승달 가드, 호박 구슬 | 유리 독침 + 호박 독주머니 | 청동 테 유리 거울 원형 방패 | 모래금 리커브 + 유리 끝 |
| tundra | 서리 강철·서리 결정·푸른 감개 | 날 끝 서리, 얼음 조각, 서리 가드 | 상아 송곳니 | 푸른 카이트 방패 + 눈송이 | 뼈흰 활 + 서리 시위 고리 |
| mire | 그을음 강철·불씨·탄 천 | 각진 그을음 칼날 + 불씨 날, 재 종 폼멜 | 물결 크리스 + 녹색 독 | 탄 히터 방패 + 금 간 청동 종 + 불씨 | 그을린 장궁 + 불씨 |
| deep | 공허 강철·보라 균열·촉수 | 보라 균열 + 갈고리 미늘, 촉수 가드 | 빨판 달린 촉수 칼날 | 어두운 원형 방패 + 보라 눈 | 촉수 활 + 공허빛 시위 |
| belfry | 밝은 강철·새김 금·루비 | 금 홈, 넓게 벌어진 금 가드, 루비 종 폼멜 | 바늘 스틸레토 + 금 십자 + 보라 술 | 금 테 강철 히터 방패 + 종 문장 | 강철·금 활 + 손잡이 밑 종 |
| resonant | 청록 공명 결정·금 고리 | 면 친 결정 칼날 + 금 고리 후광 | 결정 조각 | 금 테 결정 면 + 고리 + 보석 | 청록 결정 활 + 금 + 청록 시위 |

### 3D 전설 · 세트 무기
| id | 3D 모델 | 16×16 아이콘 |
|---|---|---|
| first_toll | 넓은 강철 대검, 금으로 꿰맨 청록 균열(첫 종소리), 입이 손 쪽인 금 종 가드(금 간 자국), 청록 보석 금 폼멜 | 청록 균열 + 금 꺾쇠 + 금 종 가드 |
| frozen_vow | 차가운 강철 + 얼음 홈, 양날에서 돋는 얼음 결정, 고드름 달린 서리 가드, 마름모 봉인 결정 폼멜 | 양날 얼음 가시 + 서리 가드 |
| bellsplitter | 종 청동 쪼가리로 만든 클리버: 위로 넓어지며 계단처럼 깨진 끝(이빨 3개), 등에 말린 종 입술(금), 새김 고리 2쌍(홈에 청록 녹청), 면을 가로지르는 금속 광택 사선 2줄, 흰 금빛 지그재그 균열, 검은 철 가드 + 금 리벳, 종추 폼멜 | 청동 클리버 + 녹청 고리 + 흰 균열 + 금 입술 |
| whisper_of_wind | 피리처럼 금 테 구멍이 뚫린 상아 몸체, 금 덮개, 돌풍처럼 말린 금 끝 + 흰 깃털, 손잡이에 묶여 날리는 초록 리본 | 상아 활 + 금 끝 말림 + 초록 리본 |
| glass_tear | 번개 맞은 유리(풀구라이트) 몸체 + 가운데 번갯빛 맥(갈래 2개), 모래 소매, 두 갈래 결정 끝, 금줄에 매달린 눈물 결정 | 유리 활 + 번개 반짝임 + 눈물 |
| silent_volley | 무광 검은 옻칠 + 보라 상감, 강철 묶음 손잡이, 감은 눈 인장 2개(금 눈꺼풀·보라 속눈썹), 강철 칼날 끝, 보라 깃 화살 | 검은 활 + 보라 상감 + 강철 끝 |
| bellwarden_oath_weapon (평면) | — | 청록 에나멜 서약 홈(세트색), 종 어깨처럼 처진 청동 가드 + 작은 종, 청록 감개, 금 고리 폼멜 + 세트 보석 |
| windrunner_weapon (평면, 당김 3단) | — | 짙은 주목 장궁 + 청록 가죽 띠, 끝 아래 청록 바람 리본, 손잡이 깃털 부적 |

색 규칙은 배치 B 와 같다(보라 = 침묵 교단·심연, 청록 = 공명·플레이어, 세트 = `rarity.set` 청록).

검수: `python3 tools/pack/build.py --strict` → `python3 tools/client/scripts/gen_weapons_a.py` →
`python3 tools/client/session.py --script tools/client/scripts/weapons_a_<group>_g2.yml`(g2 스크립트는 캐릭터가 없으면 생성
클릭을 한다; g3 전에는 g2 나 `qa_art_character.yml` 을 먼저 돌린다). 스크립트는 스폰 바닥의 구멍을 메우고(`fill … keep`)
y 100 의 검수 발판으로 이동한다. (옛 기록) 하네스 클릭은 블로킹이라 활을 당긴 상태의 실제 화면은 찍지 못한다 — 아래 "아트 디렉터 검수" 의 `toggleUse` 방식으로 해결. 당김 단계는
아이템 정의(JSON)와 아틀라스로 검증했다.

(배치 B 1차 모델 기록 — 지금 배치 B 3D 는 `legendary_b.py` + `hero_display.PRESETS` 를 쓴다) 손 자세 보정(26.4 클라이언트에서 변형 9종을 한 세션에 들고 비교해 고름): 3D 지팡이는 높이 ≈46 텍셀(−14…32)이라 16 px 아이템
기준값을 그대로 쓰면 1인칭에서 머리가 화면 밖으로 나간다. 지팡이 1인칭 `[0, 90, −20]`·이동 `[0, 1, 0]`·배율 0.42(머리가 화면
오른쪽 아래 ⅓), 3인칭 `[0, 90, 10]`·`[0, 4, 1.5]`·0.85(걷는 지팡이처럼 곧게). 종망치 1인칭 `[0, 90, −20]`·`[0, 0.5, 0]`·0.45,
3인칭 `[0, 90, 10]`·`[0, 3, 1]`·0.7. 종망치 머리는 종의 축을 모델 Z 로 둔다(`swap_xz`) — 손 변형에서 모델 +X 가 시선 방향이라,
X 축 종은 3인칭 정면에서 입(검은 네모)만 보여 "액자"처럼 읽혔다. Z 축이면 1·3인칭 모두 종 옆모습이 보인다.
prism_sage_weapon 의 아스트롤라베 고리도 같은 이유로 YZ 평면에 둔다(X 평면이면 손에서 칼날처럼 옆면만 보였다).

검수 스크립트는 매번 새 계정(`ResonaWB<난수>`)으로 캐릭터를 만든다(헤더의 sed 한 줄). 공용 QA 계정은 다른 세션이 공허 위
위치를 저장해 접속 즉시 "심연으로 추락" 하는 일이 반복됐다. 스크립트는 생성 직후 관전 모드 + `spreadplayers 24 24` 를 여러 번
보내 땅 위에 세운 뒤 창작 모드로 바꾼다. 바닥 검수는 `q` 대신 `summon item …{PickupDelay:32767}` 로 발 앞 고정 위치에 놓는다.

### 아트 디렉터 검수 (weapons-a critique)
스크립트 `tools/client/scripts/gen_weapons_a_review.py --gui {2,3}` → `weapons_a_review_g{2,3}.yml` →
`python3 tools/client/session.py --display <N> --script tools/client/scripts/weapons_a_review_g2.yml` 한 번에 40종 전부(156장).
결과 `resourcepack/build/screens/weapons_a/review_g{2,3}/` (기준 화면은 고친 뒤 다시 찍은 `review_g3/` — `review_g2/` 의 전설 묶음은 시간 고정 전이라 밤 화면). 활 당김은 클라이언트 옵션 `toggleUse: true` 로 잡는다(오른쪽 클릭 한 번 =
당기기 시작, 다음 클릭 = 발사) — 당김 0.25 / 0.75 / 1.5 초 3장 + F5 자기 시점(쉼/당김). 세션 뒤 `options.txt` 의 `toggleUse` 를
false 로 되돌린다(다른 세션이 영향받지 않게).

이름: 플러그인 참조 40개(밴드 32 + 전설 6 + 세트 2) 모두 `manifest.json` 에 있음, 자홍(누락) 텍스처 없음.

고친 결함:
- 전설 6종이 "외곽선 두른 평면 스프라이트를 밀어낸" 복셀이라 영웅 무기 기준에 못 미쳤다(검은 테두리 판, 옆면 1 px 띠) →
  `legendary_a.py` 로 부위를 쌓은 진짜 3D 로 다시 만듦(20–53 상자, 대검 128 / 활 64 아틀라스, 활 당김 3단은 아틀라스 공유).
  first_toll 의 종 가드는 피라미드처럼 읽혀 입술·소리테·허리·어깨·정수리 단으로 다시 깎았고, 균열은 굵은 체크무늬로 보여
  한 텍셀 폭 청록 선 + 금 꺾쇠 3개로 줄였다. whisper_of_wind 리본은 막대 인형처럼 보여 제비꼬리 하나로 바꿈.
  bellsplitter 는 해 질 녘 손에서 "나무 판자" 로 읽혀 새김 고리 홈에 녹청(`set.0/1`)과 면을 가로지르는 금속 광택 사선 2줄을
  넣었다(16 px 아이콘에도 녹청 고리 2줄).
- 심연(deep) 밴드 4계열이 보라 점 노이즈로 형태가 안 읽혔다 → 대검(한 줄 균열 + 공허빛 마디 2개, 미늘 2개, 촉수 가드, 공허
  구슬 폼멜), 쌍단검(빨판 달린 촉수 칼날), 검과 방패(어두운 방패의 보라 눈 하나 — 검과 겹치지 않게), 활(고른 촉수 몸체 + 안쪽
  빨판 2쌍) 을 다시 그림.
- 재(mire) 밴드가 거의 검정이라 배경에 묻혔다 → 대검 가드·방패 테/면·활 몸체를 `ink` 에서 `ash.1–4` 로 올림.
- greatsword_tundra 의 얼음 조각이 칼날에서 떨어져 떠 있었다 → 칼날에 붙은 서리 돌기 2개 + 얼음 끝 가드 + 얼음 마름모 폼멜.
- glass_tear 아이콘 시위가 번개 노랑(`lightning.0`)이라 3D(서리빛 시위)와 달랐다 → `frost.1`.
- 검수 스크립트: 세션이 길어 밤이 되어 전설 화면이 어두웠다 → 계열마다 `time set noon`. 채팅 스팸이 왼쪽 아래를 가려 화면마다
  `clear_chat`.

확인만 하고 그대로 둔 것: 평면 대검·검과 방패·쌍단검은 바닐라 `handheld` 크기(검과 방패는 16 px 를 꽉 채워 1인칭에서 오른쪽
아래를 크게 차지하지만 바닐라 검과 같은 자세라 그대로 둠). fields 와 rustwood 검과 방패는 둘 다 갈색이지만 방패 모양(판자
버클러 / 톱니 히터)이 달라 구별된다. 영웅 무기(greatsword_belfry, sword_shield_tundra, daggers_mire, bow_dunes)는 영웅 무기
담당 소유라 손대지 않음.

## 방어구 아이콘 배치 (armor-icons, 구현 완료)

범위: `docs/modules/item.md` §8.3 의 `armor/<heavy|light|robe>_<helmet|chest|legs|boots>_<구간>` 96종 + 세트 부위
`armor/<세트id>_<helmet|chest|legs|boots>` 16종(= 112). 모델 id 는 플러그인 기본값 `<category>/<id>`. 선언은
`resourcepack/items/armor.yml` 하나(전부 `generated` 16×16 — 방어구는 손에 쥐는 물건이 아니므로 바닐라 평면 아이템 자세가 맞다).

| 위치 | 내용 |
|---|---|
| `tools/pack/art/armor_icons.py` | 공통(역할 글자, 4-이웃 `ink.1` 외곽선, 쓰기, 검수 시트). 실행하면 `resourcepack/sprites/item/armor/*.yml` 과 `items/armor.yml` 을 다시 쓴다. `--preview [--only heavy_helmet fields sets …]` 는 시트만 |
| `tools/pack/art/armor_icons_{heavy,light,robe,sets}.py` | 손으로 찍은 16행 그림(밴드별 키 `K`, 그림 `D`) |
| `resourcepack/build/previews/armor/` | `<type>_<slot>.png`(밴드 8종 ×8 어두운/중간 + 슬롯 ×1·×2·×3), `band_<band>.png`(한 밴드 12부위), `sets.png`, `inventory_x1/x2.png`(112종 바닐라 슬롯 격자) |
| `tools/client/scripts/gen_armor_icons.py` | 실제 클라이언트 검수 스크립트 `armor_icons_<heavy|light|robe|sets>_g{2,3}.yml`. 결과 `resourcepack/build/screens/armor_icons/<group>_g<S>/` |

역할 글자(모든 그림 공통, 밴드 키가 색을 정한다): `1–5` 주재질(1 = 빛 받는 면), `a–d` 테·띠·버클, `p–s` 보조 재질(사슬·모피·천·스카프),
`x y z` 강조(보석·발광·불씨·서리), `i`/`k` 투구·두건 안쪽(`ink.2`/`ink.0`). 좌상단 광원: 왼쪽 면·윗면이 밝고 오른쪽 아래가 어둡다.

### 실루엣 규약 (같은 부위 = 같은 자리·크기, 무게 = 형태 언어)
| 부위 | 중갑(heavy) | 경갑(light) | 로브(robe) |
|---|---|---|---|
| 머리 | 앞모습 투구(행 1–13, 폭 12). 밴드마다 윗선이 다르다: 둥근 모자·톱니 볏·놋쇠 첨탑·서리 결정·평평한 통투구·뿔과 첨두·종 모양·결정 이마 장식 | 얼굴을 감싼 두건(아래가 어깨로 퍼짐) | 위로 뾰족한 고깔(행 0–13). 모자 끝 형태가 밴드 표지(처진 끝, 금 장식, 종, 둥근 끝) |
| 몸통 | 어깨받이 + 흉갑 + 팔 + 허리 아래 장식(치마·타바드·판) | 소매가 보이는 셔츠 위 조끼(V 깃) | 넓은 종 소매 + 발목까지 오는 로브, 앞 띠·허리끈 |
| 다리 | 판금/사슬 다리 두 개 + 무릎 보호대 | 가죽 바지(무릎·정강이 감개) | 통 넓은 하카마형 바지(주름선, 앞 띠, 단) |
| 발 | 바깥을 향한 철장화 한 쌍(행 3–11) | 같은 틀의 가죽 장화(접힌 목, 끈) | 낮은 신발 한 쌍(행 5–10) |

### 밴드 재료 언어 (무게가 달라도 같은 밴드는 같은 색·모티프 — 장비(착용) 텍스처도 이 표를 따른다)
| 밴드 | 중갑 | 경갑 | 로브 |
|---|---|---|---|
| fields | 사슬(`steel` 고리 줄무늬) + 철 코가리개 모자, 가죽 어깨·허리띠, 청동 버클 | 풀색 두건·셔츠(`uncommon`), 황갈 가죽(`leather`), 흰 깃털, 나무 허리띠 | 적갈 양모(`cloth`) + 생마 테(`parch`), 밧줄 |
| rustwood | 녹철(`rust`) 판금, 닳아서 드러난 철(`steel`), 청동 리벳·톱니 볏·톱니바퀴 | 나무껍질 가죽(`wood`) + 어두운 결, 녹빛 셔츠·바늘땀, 청동 버클 | 녹물 들인 은자 로브, 나무껍질 덧댐, 밧줄 + 청동 톱니 펜던트, 해진 단 |
| dunes | 하늘빛 유리강(`frost`/`cyan`) + 반짝임, 놋쇠(`gold`) 테, 모래천 목가리개·띠 | 모래천 감기(`parch`) + 얼굴 가리개, 갈색 가죽, 금화·유리 구슬 | 크림 비단 + 금 띠, 스펙트럼 프리즘(빨강·노랑·청록·보라) |
| tundra | 차가운 강철 + 흘러내린 서리, 흰 모피 테, 고드름, 남색 허리띠 | 흰 모피 목도리·단 + 짙은 갈색 가죽, 서리 구슬 띠 | 차가운 회색 양모 수도복, 입을 가린 흰 베일, 서리 묵주, 남색 띠 |
| mire | 그을음 강철(`ash`) + 불씨(`fire`) 틈·눈구멍, 탄 적갈 천 | 그을음 가죽 + 해진 이끼색 천(`xp`), 불씨 바늘땀·눈 | 잿빛 사제복, 금 작은 종, 그을려 타들어 가는 단 |
| deep | 보랏빛 공허강철(`vio`) + 빛나는 균열(`void`), 뿔·갈고리 가시 | 보랏빛 가죽 + 먹색 감개, 공허빛 눈·징 | 보라 사제복 + 공허의 눈 문장, 촉수 술 |
| belfry | 밝은 강철 + 새김 금 종 문양·테, 진홍 타바드(`hp`), 루비 | 검은 가죽 + 금 장식·탄띠, 진홍 스카프 | 침묵교단: 검은 수도복 + 보라 봉인 베일·영대, 금 자물쇠 |
| resonant | 청록 법랑 판(`cyan`) + 금 고리, 면 친 공명 결정 | 청록 가죽 + 금 자수, 크림 셔츠, 결정 걸쇠 | 청록 비단 + 크림 앞판, 금 테, 결정 |

색 규칙은 무기 배치와 같다: 보라 = 불협(심연·침묵교단), 청록 = 공명·플레이어. `rarity.set`(초록빛 청록)은 세트에만 쓴다.

### 세트(부위마다 같은 문장)
| 세트 | 무게 | 재료 | 공통 문장 |
|---|---|---|---|
| bellwarden_oath | 중갑 | 밝은 강철 + 금, 세트 청록 법랑 | 금 간 금빛 종(투구 이마, 흉판, 다리 덮개, 장화 끈) |
| windrunner | 경갑 | 짙은 가죽 + 세트 청록 바람 리본 | 바람에 날리는 청록 리본 끝, 흰 깃털 부적 |
| prism_sage | 로브 | 차가운 흰 비단(`common`) + 보라 테(`epic`) | 청록 프리즘 결정 + 스펙트럼 띠 |
| ashen_choir | 중갑 | 그을음 강철 + 흰 금(`holy`) | 성화(聖火)와 파이프 오르간 창살(투구 면갑, 허리 판) |

검수: `python3 tools/pack/art/armor_icons.py` → `python3 tools/pack/build.py --strict` → `python3 tools/client/scripts/gen_armor_icons.py`
→ 계정 이름을 바꿔(`sed "s/ResonaARQA/ResonaAR$RANDOM/"`) `session.py --script …`. 검수 스크립트는 바닐라 `item replace … [item_model=…]`
로 아이콘을 놓으므로 테스트 서버 플러그인 jar 가 새 팩을 품었는지와 무관하다(이름·툴팁 스타일은 컴포넌트로 흉내).
캐릭터 생성은 화면 프레임워크(상자 176×222) 순서(빈 슬롯 I → 직업 목록 → 뱅가드 상세 → "이 직업으로" → "생성")를
클릭으로 밟는다(`CREATE` 좌표, `screen_a_1280_g2.yml` 과 같은 흐름). 화면 배치가 바뀌면 `CREATE` 만 고치면 된다.
`/home/user/server` 가 다른 프로세스에 잡혀 있으면(`world/session.lock: already locked`) 서버 폴더를 복사해
`server-port` 를 바꾸고 `RESONA_SERVER=<복사본>` + 클라이언트 `join: "localhost:<포트>"` 로 돌린다.

### 아트 디렉터 검수 (armor-icons critique)
규칙(이후 아이콘에도 적용):
- **캔버스 가장자리(0·15열/행)에 색 픽셀을 두지 않는다.** 그 바깥쪽 외곽선이 없어 칸에서 잘린 것처럼 보인다(로브 소매 끝, 고깔 꼭지,
  다리 오른쪽 단, 발끝 발톱 등 41종에서 발견). `armor_icons.outline()` 이 이제 가장자리 색 픽셀을 외곽선으로 바꾼다 — 꼭지가 0행에
  닿던 그림(로브 고깔 5, 심연 투구·흉갑, 프리즘·잿빛 오라클 투구)은 한 행 내려 그렸다.
- **발광(불씨·공허)은 이어진 선으로.** 판 위에 흩뿌린 1px 점은 16px 에서 얼룩·물방울무늬로 읽힌다. 착용 텍스처처럼 균열 하나를
  1:1 계단(밝은 심 `x` + 끝 `y/z`)으로 긋는다: 잿빛 늪 중갑 다리·장화(대각 불씨 이음매), 심연 중갑 흉갑·다리·장화(번개꼴 공허 균열),
  늪 경갑 조끼(앞섶을 꿰맨 불씨 지그재그 끈 = 착용 텍스처의 불씨 끈), 심연 경갑 다리·장화(먹색 감개 띠 + 띠 위 공허 징 하나).
- 1px 돌기(심연 무릎 가시)는 고립 픽셀로 읽힌다 → 바깥·위로 휜 2px 갈고리.
- 대칭 장식 안의 어두운 점 두 개는 눈으로 읽힌다(맹세 다리의 금 간 종 무릎 → 금 간 표시를 빼고 어두운 입술 `gold.1` 한 줄).
- 같은 밴드는 착용 텍스처와 명도도 맞춘다: 늪 로브 아이콘이 착용 모습(`ash.3…0`)보다 한 단 밝아 다른 옷처럼 보였다 → 같은 램프.
- 무늬 덧댐은 한 벌에 1–2곳(녹슨 숲 로브: 흩어진 2×2 덧댐 → 허벅지 덧댐 하나, 흉갑 덧댐 3 → 2). 신발은 신발 틀로(프리즘 현자 장화가
  작은 고깔 두 개로 읽혀 로브 신발 틀 + 발목 스펙트럼 띠로 다시 그림).
- **밴드 구분은 색만으로 하지 않는다.** 같은 부위는 같은 자리·크기(실루엣 규약)지만, 밴드마다 실루엣 한 곳(볏·가시·단·발끝·덧댐)이나
  구조 장식(균열·종·톱니·감개·프리즘 띠) 하나는 달라야 한다. 검사: 같은 `<무게>_<부위>` 8밴드의 채움 마스크가 서로 다른 개수
  (`armor_icons.check()` 결과를 집합으로 비교). 밴드 전개 첫 판(`armor_band_icons.py`)은 다리·장화 전부와 경갑·로브 흉갑이 8밴드 모두
  같은 마스크(1/8) — 색만 바꾼 복제라 불합격(아래 남은 일). 이전 밴드별 그림(`armor_icons_{heavy,light,robe,sets}.py`)은 3–7/8.
- 밴드 전개 판에서 세트 다리·장화(맹세 = 중갑 사슬 그대로, 잿빛 오라클 = 무늬 없는 판, 프리즘 현자 장화 = 무늬 없음)는 세트 문장이 빠졌다
  — "세트(부위마다 같은 문장)" 표 위반. 어두운 경갑·로브 장화(늪·심연·종탑)는 RESONA 어두운 칸에서 거의 사라진다(실제 클라이언트).
위 그림 수정(불씨·공허 선, 무릎 갈고리, 종 무릎, 늪 로브 명도, 녹슨 숲 로브 덧댐, 프리즘 장화)은 밴드별 그림 모듈에 들어가 있고
`armor_icons.all_icons()` 가 `armor_band_icons` 로 덮어쓰는 동안은 출하되지 않는다. 가장자리 외곽선 규칙은 `outline()` 이라 모든 판에 적용된다.
실제 클라이언트: `tools/client/scripts/gen_armor_icons_crit.py` (한 세션에 112종 — 무리마다 인벤토리 + 실제 장비 에셋을 입힌 인형 +
툴팁, 손 1·3인칭, 바닥·액자) → `resourcepack/build/screens/armor_icons/crit_g2/`·`crit_g3/`.

## 방어구 착용 텍스처 배치 (armor-worn, 구현 완료)

범위: `docs/modules/item.md` §8.4 의 장비 에셋 `resona:<밴드>_<heavy|light|robe>` 24종 + 세트 `resona:set_<세트>` 4종(= 28).
플러그인 `equipment_asset`(`content/items/armor_*.yml`, `set_items.yml`)과 이름이 같아야 한다. 각 에셋은 `humanoid`
(투구 + 흉갑·팔 + 장화)와 `humanoid_leggings`(허리 + 다리) 두 층, 각 64×32(바닐라 26.4 장비 형식).

| 위치 | 내용 |
|---|---|
| `tools/pack/art/armor_worn.py` | 틀(`Worn` 클래스: 면별 행 그림 → 64×32 UV 그물, 좌우 거울 처리, 무늬 함수 `diag`/`grain`, 검사, 쓰기). 실행하면 `resourcepack/sprites/equipment/<id>.yml`·`<id>_legs.yml`(56) 과 `resourcepack/equipment/armor.yml` 을 다시 쓴다. `--check` 는 검사만 |
| `tools/pack/art/armor_worn_{heavy,light,robe,sets}.py` | 손으로 찍은 면별 그림(밴드별 키) |
| `tools/pack/preview_armor.py` | **빌드된 팩 zip** 에서 장비 텍스처를 읽어 기본 스티브 피부 위에 입혀 그린다(앞·뒤·좌·우·3/4 앞뒤, ×6, 어두운/중간 배경 + 실제 크기 띠 + UV 그물 ×8). `--all` → `resourcepack/build/previews/armor_worn/<id>.png` |
| `tools/client/scripts/gen_armor_worn.py` | 실제 클라이언트 검수 `armor_worn_<heavy|light|robe|sets>_g{2,3}.yml`. 결과 `resourcepack/build/screens/armor_worn/<group>_g<S>/` |

### 26.4 기하 (client.jar `HumanoidModel` 에서 확인)
- HEAD 슬롯은 머리(+1.0) **와 그 자식 hat(+1.5)** 을 함께 그린다 → 투구는 껍질이 두 겹. 바깥 껍질(UV 32,0)은 투명 바탕에
  장식만 찍는다: 볏·깃털·고깔 삼각형·뿔·결정·리본. 64×32 형식은 실루엣을 늘릴 수 없으므로 뾰족한 고깔·뿔은 이 껍질에 그린다.
- CHEST = 몸통 + 두 팔(+1.0), LEGS = 몸통(허리, +0.5) + 두 다리(`humanoid_leggings`), FEET = 두 다리(+1.0, `humanoid`).
- 왼팔·왼다리는 오른쪽 UV 를 거울로 쓴다 → 팔·다리 그림은 **좌우 대칭**으로 그리고(바깥/안쪽 면을 혼동하지 않게), 비대칭
  장식(어깨띠, 대각 리본)은 몸통에만 둔다.
- 갑옷은 cutout 렌더 → 반투명 없음. 모피·해진 단의 들쭉날쭉한 아랫단은 투명 픽셀로 낸다.

### 그리기 규약
- 광원은 위(모델이 사방으로 돌기 때문에 좌상단 대신 위에서 오는 빛): 각 판의 윗줄이 밝고 아랫단이 어둡다. 이랑은 밝은/그늘 두 픽셀 짝.
- 판 경계·띠·테는 연속된 형태로. 낱점 리벳·노이즈 금지, 같은 간격 가로줄 반복(밴딩) 금지 — 팔다리는 판 2–3장 + 띠 하나 정도.
- 사슬·결·감개는 구조적 무늬 함수로만 만든다(`wraps(lit, base, shade)` 감은 천 — 2칸에 1칸 내려가는 완만한 4px 감개, `grain(…)` 엇갈린 나무결, 체크 = 사슬 고리). 무작위 없음. 45° 1px 사선은 폭 4px 팔다리 면에서 자갈처럼 부서진다(게임에서 확인).
- 얼굴: 투구 앞면은 눈 줄(행 4)을 면갑 틈·눈구멍으로 맞춘다. 두건·고깔은 얼굴을 비워 피부가 보이게 하고 테만 두른다.
- 무게별 뼈대: 중갑 = 판금·사슬 + 어깨받이·무릎 보호대·철장화, 경갑 = 두건 + 셔츠 위 조끼·가죽 바지·감개, 로브 = 고깔(hat 껍질의
  삼각형 + 다이아몬드 윗면) + 넓은 소매·발목까지의 치마 자락(허리 층이 허벅지를 덮고 다리 층이 이어 받는다).
- 고깔(로브 hat 껍질): 앞면 행 0–2 에 삼각형, 윗면에 면 나눈 다이아몬드(`pyramid`), 행 3 에 모자띠. **옆·뒷면은 띠 위로 비워 둔다.**
  옆면에 삼각형을 파면 비스듬한 각도에서 머리 옆에 떠 있는 가는 막대로, 꽉 채우면 머리 위로 0.5px 솟은 검은 "귀"로 보인다(둘 다 게임에서
  확인). 삼각형의 잘린 윗모서리 뒤로 보이는 두건 앞면은 두건 그늘색(`3`) 그대로 — 가장 어두운 톤으로 칠해도 귀처럼 읽힌다.
- hat 껍질 블록을 3토큰으로 쓰면 셋째 토큰은 **뒷면**이다(왼쪽 면은 오른쪽의 거울). 깃털·뿔·목도리처럼 한쪽 옆에만 있어야 할 장식을
  셋째 토큰에 거울로 다시 그리면 뒤통수에 찍힌다 — 4토큰(`오른쪽 앞 왼쪽 뒤`)으로 쓴다.
- 장화 층(FEET, +1.0)은 다리 층(+0.5)을 같은 행에서 덮는다. 로브 치마 단·불씨 단처럼 발목 높이 장식은 장화 층에 그린다
  (다리 층에 그리면 가려지고 틈으로 한두 픽셀만 샌다 — 게임에서 확인).
- 홀로 떨어진 1px 점(바늘땀, 주름 점, 리벳 한 쌍)은 게임 거리에서 얼룩·구멍·"뒤통수의 눈"으로 읽힌다. 장식은 이어진 선·띠·판으로.
- 밴드 색·모티프는 위 "밴드 재료 언어" 표를 그대로 따른다(아이콘과 착용 모습이 같은 물건으로 읽혀야 한다).
  세트는 "세트" 표의 문장을 투구·흉판·허리·장화에 반복한다(종, 리본, 프리즘, 성화·오르간 창살).

### 검수
`python3 tools/pack/art/armor_worn.py` → `python3 tools/pack/build.py --strict` → `python3 tools/pack/preview_armor.py --all`
(시트 검토) → `python3 tools/client/scripts/gen_armor_worn.py` → `sed "s/ResonaAWQA/ResonaAW$RANDOM/" … > /tmp/a.yml` →
`python3 tools/client/session.py --script /tmp/a.yml`. 검수 스크립트는 바닐라 가죽 방어구에
`minecraft:equippable={slot,asset_id:"resona:<id>"}` 를 붙여 입히므로(플러그인 `ItemStacks` 와 같은 컴포넌트) 서버 jar 와 무관하다.
단계: ① QA 플레이어가 그룹의 모든 세트를 입고 3인칭 뒤(F5)·앞(F5 두 번), HUD 숨김(F1) ② 인벤토리 인물(커서 좌·중·우)
③ 세트마다 마네킹 한 줄을 몸 방향 180(앞)·145(3/4)·90/270(옆)·0(뒤)·35(3/4 뒤)로 다시 소환해 전경 + 두 명씩 근접.
3인칭 카메라는 플레이어 뒤를 따라오므로 옆모습은 `tp` 로 플레이어를 돌려서는 얻을 수 없다 — 옆·3/4 은 마네킹 회전으로 본다.
마네킹은 회전마다 다시 소환하고, 이전 줄은 `tp … ~ -200 ~` 로 공허에 떨어뜨린 뒤 지운다(제자리 `kill` 은 다음 캡처에 죽음 연기를
남긴다). 인벤토리 인물은 서바이벌 모드에서 연다(크리에이티브의 E 는 크리에이티브 탭이다).

### 아트 디렉터 검수 (armor-worn critique)
36 에셋(8 밴드 × 뱅가드·오라클·경갑·로브 + 세트 4)을 3D 투구와 함께 다시 보았다. 이름은 플러그인 `equipment_asset` 28종 + `__cantor` 8종이
팩 manifest 와 모두 일치(빠진 것 없음, 게임에서 마젠타 없음). 고친 것과 규칙:
- **팔·다리 껍질에 투명 구멍 금지.** 심연 뱅가드 어깨받이 아랫단의 `4..4` 홈이 착용자의 피부(셔츠·살색)를 비쳐 어깨에 색 점 두 개가
  찍혔다(게임에서 확인). 홈은 사슬 톤(`4NN4`)으로 채운다. 투명은 아랫단(모피·해진 단)과 허리 판 틈처럼 **아래층 장비가 받치는 자리**만.
- **경갑·로브 틀의 밴드 복제 금지.** `light()`·`robe()` 틀과 판금 다리·장화는 7 밴드가 색만 바꾼 같은 그림이었다(규칙 "색만으로 구분하지
  않는다" 위반). 이제 `armor_band_worn.py` 의 `light_motif`·`robe_motif`·`knee_motif`·`cantor_emblem` 이 밴드 재료 표의 모티프를 하나씩
  더한다(`Worn.paint` 데칼, `_` = 아래 유지):
  경갑 — 들판 등 화살통(크림 깃 3), 녹목 나무껍질 결 + 청동 톱니 버클, 사구 모래천 감은 소매 + 금화 탄띠 + 유리 구슬, 늪 어깨끈 대신
  불씨 지그재그 끈 + 등의 해진 이끼 천, 심연 공허빛 어깨끈 + 먹색 팔 감개, 종탑 금 탄띠 + 등으로 넘긴 진홍 스카프 꼬리, 공명 결정 걸쇠 +
  등의 금 자수 울림 고리, 바람걸음 세트 청록 띠 매듭 + 날리는 꼬리.
  로브 — 들판 꼰 밧줄 띠, 녹목 해진 단·소맷부리 + 등의 나무껍질 덧댐, 사구 금 띠(어깨→엉덩이, 앞뒤) + 스펙트럼 보석, 늪 타서 뚫린 단 +
  불씨 선, 심연 촉수 술 + 등의 공허의 눈, 종탑 금 자물쇠, 공명 등의 금 울림 고리 + 결정, 프리즘 현자 등의 청록 프리즘 + 단의 스펙트럼 띠.
  판금 무릎·정강이 — 녹목 청동 보스, 사구 놋쇠 테 + 허벅지 유리 반짝임, 늪 불씨 이음매, 심연 공허 균열, 종탑 금 테·발끝, 공명 금 테 + 결정.
  오라클 겉옷 문장 — 녹목 톱니 보스, 사구 해 원반, 늪 불씨 균열, 심연 눈, 종탑 루비 종, 공명 결정(들판은 기본 청동 종).
- **3D 투구·망토가 덮는 자리에 모티프를 두지 않는다.** 경갑 두건의 목 주름·두건 꼬리는 등 위 2–3행, 로브 고깔의 어깨 망토는 몸 위 2행을 가린다
  — 등 모티프는 행 3 아래(스카프 꼬리는 두건 꼬리 옆 열)에 그린다.
- 같은 대칭 장식 안의 어두운 점 한 쌍 = 눈(맹세 정강이 종의 `k` 금 → 금 종 실루엣만), 무릎의 흰 점 두 개 = 이빨(공명 → 청록 면 결정).
- 고깔 꼬리(들판 liripipe)는 고깔 뒷면에 붙인다: 1단위 떨어진 꼬리는 옆에서 머리 옆에 떠 있는 막대로, 밝은 끝(`A`)은 어깨 사이의 낱점으로
  보였다. 심연 고깔의 뒤쪽 술 끝도 어둡게(앞의 두 술만 공허빛).
- 녹목 판의 "닳은 쇠" 테(`w`)가 `steel.3` 이면 녹 위에서 흰 가로줄 반복(사탕 줄무늬)으로 읽힌다 → `steel.2`.
검수 스크립트: `tools/client/scripts/gen_armor_worn_crit.py` (36명 × 마네킹 6방향 3 m, QA 플레이어 3인칭 앞·뒤, GUI 3 인벤토리 인물 좌·우,
2.6 m 앞·뒤·옆; `gamerule advance_time false` — 긴 세션은 해가 져서 뒤쪽 캡처가 밤이 된다) → `resourcepack/build/screens/armor_worn/crit_g2/`,
`crit_g3/`, 고치기 전 `crit_g2_before/`.
- 밝은 천 위의 금 띠는 등에서 사라진다(사구 로브: 크림 위 `gold.4/3`) → 등 쪽은 한 단 어두운 `gold.3/2` 두 줄로 그린다.
남은 것(알고 둔 것): 경갑·로브의 다리·장화는 무게 틀을 공유(모티프는 몸통·단·무릎에만), 오라클 망토의 지그재그는 직업 표지라 밴드 공통,
녹목 경갑의 나무결은 가까이서만 읽힌다.

## 방어구 디자인 언어 — 영웅 세트 (armor-hero)

`docs/DESIGN_GUIDE.md` 방어구 항목(구조 부위 · 겹과 깊이 · 재질 구분 · 직업 실루엣 · 실제 크기 검수)을 무게마다 한 벌씩 최종 품질로
만든 기준 세트. 밴드는 `tundra`(서리강철 · 흰 모피 · 남색 천 · 서리 장식). 나머지 밴드·세트를 다시 그릴 때 이 절을 따른다.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/armor_hero_worn.py` | 착용 텍스처: `tundra_heavy`(뱅가드), `tundra_heavy__cantor`(오라클, 망토 포함), `tundra_light`, `tundra_robe`. `armor_worn.py` 가 같은 id 의 밴드 그림 대신 쓴다 |
| `tools/pack/art/armor_hero_helms.py` | 3D 투구 4종(아이템 모델): 뱅가드 개주둥이 투구, 오라클 종 투구, 경갑 모피 두건, 로브 고깔 |
| `tools/pack/art/armor_hero.py` | 투구 모델·아틀라스 → `resourcepack/models/armor_hero/`, `sprites/item/armor_hero/`, `items/armor_hero.yml`, 미리보기 `build/previews/armor_hero/helms_3d.png` |
| `tools/pack/art/armor_hero_icons.py` | 인벤토리 아이콘 14종(12 + `__cantor` 투구·흉갑). `armor_icons.py` 가 같은 id 의 밴드 아이콘 대신 쓴다 |
| `tools/client/scripts/gen_armor_hero.py` | 실제 클라이언트 검수 `armor_hero_g{2,3}.yml` → `resourcepack/build/screens/armor_hero/g<S>/` |
| `gg.resona.item.render.ItemModels` / `ItemStacks` | 직업 변형·3D 투구 선택(`docs/modules/item.md` §8.4) |

### 무게별 언어 (실루엣이 먼저, 색은 나중)
- **중갑** = 단단한 판의 겹. 몸통은 용골(가운데 세로 이랑)이 선 흉판 + 그 아래 허리띠 + 가운데가 갈라진 허리 판(faulds). 팔은
  어깨받이 → 사슬 → 팔목받이, 다리는 허벅지 판(cuisse) → 무릎(poleyn) → 정강이(greave). **판 2–3장 + 사슬 하나**로 끊는다(가로줄 반복 금지).
- **경갑** = 부드러운 덩어리와 끈. 두건(얼굴을 연다) + 목 모피 + 가죽 조끼 위의 대각 어깨끈(baldric) + 쇠 버클 허리띠 + 갈라진 자락.
  소매는 양모(세로 주름), 팔목은 X 끈, 모피 소매단, 장갑. 장화는 들쭉날쭉한 모피 단 + 감개. 금속은 버클·징 정도만.
- **로브** = 길고 수직. 높은 고깔(뒤로 기우는 3단 꼭지) + 깊은 챙 + 짙은 남색 베일 + 어깨 망토 고리. 몸판은 가운데 남색 여밈을 흰 테가
  감싸고, 허리끈 매듭과 꼬리는 오른쪽 엉덩이, 묵주는 대각. 소매는 넓게 + 흰 소맷부리 + 어두운 소매 입. 여밈은 다리 층까지 이어진다.

### 직업 언어 (같은 무게 안에서 색만 바꾸지 않는다)
- **뱅가드(중갑 기본)**: 작고 단단하다. 개주둥이 투구(앞으로 2단 튀어나온 부리 + 면갑과 부리를 **끊김 없이 가로지르는 눈 틈 하나** +
  착용자 오른쪽 뺨에만 숨구멍 무리 + 뒤로 3단 쓸린 볏 + 바닷가재 목 가리개), 망토 없음. 강철 위주 + 남색 허리띠 + 서리 버클 한 점.
- **오라클(중갑 `__cantor`)**: 종의 형태. 투구 자체가 종(곧은 강철 허리 → 두 번 좁아지는 어깨 → 청동 종 고리, 아래로 두 겹 벌어지는 청동
  입[소리 테 + 입술]), T 자 면갑 = 첫 타종의 금. 남색 겉옷(tabard)에 금 간 청동 종 문장, 가죽 허리띠, 뒤로 **청동 테를 두른 남색 망토**(직업 표지
  — 뒤 25 m 에서도 읽힌다). 청동은 종이 가장 두껍고 매달리는 곳(입·고리)과 문장·망토 테에만, 판과 종 몸통은 밴드 강철 그대로.
- **경갑(윈드체이서/체인리퍼)**: 두건 + 고르지 않은 모피 테(두꺼운 이마 말이, 착용자 오른쪽이 더 길고 이마로 덩이 두 개가 늘어진다 — 뺨의 덩이는 얼굴에 붙은 상자로 읽혀 뺐다) + 목 주름 +
  두건 꼬리. **로브(아르카나/윈드댄서)**: 고깔 + 남색 베일 + 망토 고리.
  나머지 직업 변형(`__seeker`, `__lasher`, `__arcanist`, `__dancer`, `__vanguard` 등)은 같은 규약으로 더할 수 있다(아래).

### 겹과 깊이
- 투구: 3D 아이템 모델이라 64×32 껍질의 한계가 없다 — 면갑·주둥이·볏·종 입술·두건 꼬리·망토 고리가 실제로 튀어나온다.
- 흉갑 층(+1.0)은 허리 층(+0.5)을 덮는다 → 허리 판 틈·자락 틈으로 아래층(사슬·바지)이 보이게 그려 겹을 만든다.
- 장화 층(+1.0)은 다리 층 위에 한 겹 더 — 무릎 판·장화 단이 다리 위에 얹혀 보인다.
- 망토: 흉갑 장비 에셋의 `wings` 층(겉날개 모델, 10×20×2, 서 있을 때 15° 뒤로 · 웅크리면 벌어짐). 뒷면 UV (36,2) 10×20, 0열이 바깥(어깨)
  가장자리. 옆에서는 얇은 판으로 보이고 웅크리면 넓게 펴진다(게임 확인, 보기 좋다). 직업 표지 하나에만 쓴다(오라클) — 모두에게 주면 표지가 아니다.

### 재질 (한 화면에서 섞여도 구분되게)
- 금속: 차가운 4단 램프(`steel`) + 위로 향한 모서리에만 서리 하이라이트(`frost.2`), 판마다 아래로 어두워짐, 두 픽셀 이랑. 사슬 = 2톤 체크.
- 가죽: 따뜻한 갈색(`leather`), 가장자리만 밝게, 끈·바느질은 이어진 선.
- 천: 양모 회색(`ash` 위쪽 톤) 세로 주름, 흰 천(`common`) 테, 남색(`mp`) 여밈. 모피: 크림(`parch` 위쪽) 들쭉날쭉한 단(투명 픽셀).
- 청동(`bronze`) = 종의 금속, 오라클 전용. **금속으로 칠한다**: 몸 = `bronze.2`, `bronze.3` 은 빛 받는 테두리와 반짝임 한 점에만,
  아래·안쪽은 `bronze.1`/`bronze.0`. 몸 전체를 `bronze.3` 으로 칠하면 옅은 목재(판자)로 읽힌다(첫 검수).

### 3D 투구 (26.4 클라이언트에서 확인)
- 머리 슬롯 아이템에 `equippable` 이 있고 **`asset_id` 가 없으면** `HumanoidArmorLayer` 대신 `CustomHeadLayer` 가 아이템 모델을 `head`
  표시로 머리에 그린다. 아이템 정의는 `minecraft:select` on `minecraft:display_context` — `head` 는 3D 모델, 인벤토리·손·바닥·액자는 평면 아이콘.
- `display.head.scale = 2` → 모델 1단위 = 피부 1.25px(바닐라 갑옷 껍질과 같은 크기). 머리 = 4.8..11.2, 피부 모자층 = 4.4..11.6, 바닐라 껍질 = 4..12.
  모델 북쪽(-z)이 착용자 앞, 동쪽(+x)이 착용자 오른쪽(거울 없음).
- **껍질은 4..12 정육면체(얼굴 구멍 제외)를 반드시 덮는다.** 그보다 좁거나 낮으면 피부 모자층(머리카락)이 비져 나온다(첫 검수에서 뱅가드 정수리·
  오라클 종 어깨에 주황 머리카락 확인 → 4..12 로 올리고 좁아지는 부분은 머리 위 y 12 이상에 둔다).
- **얼굴로 읽히는 배치를 피한다.** 튀어나온 덩어리 양옆의 어두운 구멍 두 개 = 눈과 코, 앞면의 어두운 점 두 개 = 콧구멍, 눈 밑의 흰 덩어리 =
  수염(첫 검수: 뱅가드 주둥이가 돼지코, 로브의 흰 베일이 흰 수염으로 읽혔다). 눈 틈은 한 줄로 이어 그리고, 숨구멍은 한쪽 뺨에 무리로,
  얼굴 아래 천은 어두운 색으로.
- 같은 재질 띠를 번갈아 쌓지 않는다(청동–강철–청동 꼭대기 = 층 케이크). 위를 향한 넓은 청동 고리를 `bronze.3` 으로 칠하면 어깨 위 나무 쟁반으로 읽힌다 — 입술은 얇고 어둡게. 한 재질을 길게 잇고 다른 재질은 끝(입·고리)에 둔다.
- 테두리는 두께를 고르게 두르지 않는다 — 같은 두께의 고리는 액자처럼 읽힌다. 덩이·길이 차이로 끊는다.
- 빛: 클라이언트가 면 방향으로 음영(위 1.0, 옆 0.6–0.8, 아래 0.5)을 준다 — 텍스처는 위 빛만 더한다.

### 직업 변형 규약
팩에 `items/<model>__<직업>.json` · `equipment/<asset>__<직업>.json` 을 두면 플러그인이 소지자 직업에 따라 고른다(없으면 기본). 변형이 필요한
부위만 만든다(오라클: 투구·흉갑 모델 + 장비 에셋; 다리·장화 아이콘은 기본 그대로). 직업이 바뀌면 다음 툴팁 갱신 때 다시 그린다(게임 확인:
`rpgclass setclass` → 종 투구·망토 ↔ 개주둥이 투구).

### 아이콘
착용 모습과 같은 물건: 투구 아이콘은 3D 투구의 정면, 흉갑은 몸판 + 어깨, 같은 키(재질) 램프. 오라클 흉갑 아이콘에는 망토 테가 어깨 뒤로 보인다.
16×16, `armor_icons.outline()` 의 자동 외곽선, 1px 낱점 없음. 두건·고깔의 얼굴 구멍은 투명으로 두지 않고 어두운 그늘(`ink.0`)로 채운다
(투명 구멍은 칸 색이 비쳐 액자로 읽힌다). 장화처럼 작은 아이콘의 바닥 행은 `steel.1`/`ash.1` 이상 — `*.0` 만으로 된 행은 외곽선(`ink.1`)과
붙어 어두운 칸에서 윤곽이 사라진다.

### 검수
`python3 tools/pack/art/armor_hero.py` → `python3 tools/pack/art/armor_worn.py` → `python3 tools/pack/art/armor_icons.py` →
`python3 tools/pack/build.py` → (jar 빌드) → `python3 tools/pack/preview_armor.py --helmet armor/heavy_helmet_tundra tundra_heavy` 등
(3D 투구 · 망토 포함 시트) → `python3 tools/client/scripts/gen_armor_hero.py` → `sed "s/ResonaAHQA/ResonaAH$RANDOM/" … > /tmp/a.yml` →
`python3 tools/client/session.py --script /tmp/a.yml --install-pack yes --deploy-plugin --lock-timeout 6000`.
단계: 3인칭 앞·뒤, 서바이벌 인벤토리(16개 + 착용 인형), 1인칭 손, 마네킹 5방향 × 3·10·25 m + 근접, 웅크린 오라클(망토), 바닥, 플러그인 경로
(`rpgitem give` 로 받은 실제 아이템을 오라클이 입고 → 뱅가드로 직업 변경).
2차 검수(아트 디렉터 비평 후) 결과: `resourcepack/build/screens/armor_hero/crit_g2/`·`crit_g3/`(GUI 2·3, 각 53장) — 머리카락 비침 없음,
뱅가드 눈 틈·오라클 종·로브 남색 베일·경갑 모피 테 확인. 오프라인 시트: `resourcepack/build/previews/armor_hero/worn_<세트>.png`.

### 밴드 전개 (armor-bands) — 7 밴드 × 무게 + 아이템 세트 4종
위 언어를 나머지 밴드(`fields` `rustwood` `dunes` `mire` `deep` `belfry` `resonant`)와 아이템 세트(`bellwarden_oath` `windrunner`
`prism_sage` `ashen_choir`) 전부에 적용했다. 툰드라 영웅 세트는 그대로 둔다(기준). 무게·직업 실루엣은 툰드라와 같고(뱅가드 = 작은 판 투구, 오라클 =
종 투구 + 망토, 경갑 = 두건 + 목 감개, 로브 = 고깔 + 베일), **밴드는 재료 언어 표(위 armor-icons 절)의 색과 모티프 하나로만** 갈린다.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/armor_band_helms.py` | 3D 투구 32종: 밴드마다 `heavy_helmet_<b>`(뱅가드) · `__cantor`(종 투구) · `light_helmet_<b>`(두건) · `robe_helmet_<b>`(고깔) + 세트 투구 4. 밴드 키 표 `P` 는 역할 글자(판 w1234 · 장식 BCDE · 천 abc · 빛 xyz · 두건 LMNO · 테 pqrs · 로브 천 5–9) |
| `tools/pack/art/armor_band_worn.py` | 착용 에셋 32종(`<b>_heavy`, `<b>_heavy__cantor`, `<b>_light`, `<b>_robe`, `set_<세트>`) — 영웅 착용 틀을 밴드 키로 다시 칠하고 밴드 모티프를 몸판에 더한다 |
| `tools/pack/art/armor_band_icons.py` | 아이콘 114종(밴드 7 × 14 + 세트 16). 투구 아이콘은 3D 투구와 같은 키에서 색을 받는다(두건 천이 조끼와 다른 밴드가 있다) |
| `tools/client/scripts/gen_armor_bands.py` | 실제 클라이언트 검수 `armor_bands_g{2,3}.yml` → `resourcepack/build/screens/armor_bands/g<S>/` (플랫폼 x 6760..6840, z 6790..6840) |

밴드별 뱅가드 투구 · 모티프(오라클 종 투구와 몸판에도 같은 모티프 하나):
- `fields` 코받이 달린 둥근 투구 + 사슬 두건, 가죽 테. 사슬 갑옷 + 어깨끈 + 누빔 자락. 오라클 종 꼭지 = 밧줄, 경갑 두건 = 깃털.
- `rustwood` 바르부타(Y 자 얼굴 구멍) + 이가 난 청동 톱날 볏. 녹 판 + 톱니 어깨받이 + 톱니바퀴 문장. 로브 고깔 = 기운 천 + 톱니바퀴.
- `dunes` 유리 돔(계단) + 놋쇠 첨탑, 볼 가리개, 모래 차양(havelock). 놋쇠 테 + 허리띠 천 + 유리 반짝임. 로브 = 동전 베일.
- `mire` 깡통 위로 넓은 납작 뚜껑 + 불씨 눈 틈 + 오른쪽 뺨 가로 숨 틈 두 줄 + 탄 밤색 망토 자락. 몸판 = 불씨가 새는 용골 균열.
- `deep` 뾰족한 턱 + 큰 계단 뿔 + 가시 3개, 판 = 어두운 보라 램프. 몸판 = 왼어깨 → 오른엉덩이 균열(빛). 경갑 두건 꼬리 = 촉수.
- `belfry` 금 띠 + 이마의 금 종, 날 선 면갑 턱 + 민 아래 판, 금 목가리개, 진홍 깃 + 루비. 오라클 종 투구 = 루비 꼭지 + 등 뒤로 늘어진 진홍 종줄과 술.
- `resonant` 청록 두개 + 금 관테 + 빛나는 눈 틈 + 수정 3개(옆 둘은 기울임) + 관자놀이 수정 지느러미 + 목 가리개. 크림 천 + 수정 고리.

세트 = 밴드 위에 문장 하나: `bellwarden_oath` 청록 띠 + 이마 띠 위의 금 종 부조 + 정수리 종 꼭지(뱅가드 판), `ashen_choir` 정수리를 가로지르는
금 오르간 파이프 다섯 개(가운데가 가장 높다) + 가운데 파이프에서 오르는 성화(빛) + 눈 틈 위 백금 선, `windrunner` 두건 + 뒤로 날리는 세트 청록 띠 두 가닥 + 매듭, `prism_sage` 보라 챙 고깔 + 프리즘 + 수정 꼭지.

검수에서 고친 것(같은 실수를 반복하지 않게): 면갑의 가로 홈 줄 = 이빨(벨프리·애션 → 판 면갑 + 세로 숨 사다리, 파이프는 눈 위로);
투구 앞면의 둥근 고리·용골 = 보물 상자(공명 → 고리 제거, 관 계단 · 지느러미 · 목 가리개로 실루엣); 머리 위 갈고리 두 개 = 고양이 귀(심연
오라클 → 제거); 두건 둘레의 대비색 띠 = 액자, 떠 있는 목도리 끝 = 버그(→ 두건 색 감개 + 목 매듭); 정수리의 가로 막대 = 손잡이(종지기 →
종 꼭지); 뒤로 날리는 띠는 머리 안으로 들어가지 않게 음(-) 각도로; 밝은 분홍처럼 보이는 와인 천은 한 단 어둡게.

검수 순서: `armor_hero.py` → `armor_worn.py` → `armor_icons.py` → `build.py --strict` → jar 빌드 → `preview_armor.py <b>_heavy --helmet
armor/heavy_helmet_<b>` (밴드 · 무게마다, 오라클은 `--class cantor)` → `gen_armor_bands.py` → `session.py --script … --install-pack yes
--deploy-plugin --lock-timeout 6000`. 단계: 인벤토리 4쪽(아이콘 114 + 착용 인형) GUI 2·3, 1인칭 손, 마네킹 32명 한 줄 앞·옆·뒤 25 m, 반씩 10 m,
네 명씩 앞·옆·뒤·3/4 3 m, 웅크린 오라클 7명(망토), 바닥, 플러그인 경로(`rpgitem give` 녹목 중갑 → 오라클이 입으면 `__cantor`).

#### 아트 디렉터 검수 (armor-bands critique)
`docs/DESIGN_GUIDE.md` 2절(구조 · 겹 · 재질 · 직업 실루엣 · 실제 크기)과 상용 MMORPG 장비 기준으로 32명 전부를 다시 보았다(오프라인 근접 시트
알렉스 피부 앞 · 3/4 · 옆 · 뒤 + 실제 클라이언트). 직업 실루엣(뱅가드 판 투구 / 오라클 종 + 망토 / 두건 / 고깔)과 밴드 색은 25 m 에서 읽혀 그대로 둔다.
고친 것과 규칙:
- **얼굴 위의 반복 무늬 = 이빨.** 잿빛 오라클 파이프 면갑(검은 격자 위 금 파이프)은 정면에서 이를 드러낸 입이었다 → 파이프를 정수리로 올려
  가로 한 줄 오르간 정면(가운데가 가장 높은 5개, 금 받침대)으로, 얼굴은 눈 틈 하나 + 백금 이마 선의 민 면갑. 파이프 꼭대기를 밝게 칠하면 촛불로
  읽힌다 → 몸통 `holy.0`, 위 끝 어둡게(열린 관), 성화는 가운데 파이프에서만.
- **얼굴판 가운데의 장식 + 어두운 틈 = 열쇠 구멍·코.** 종지기 맹세 투구의 금 간 종(가운데 `k`)이 눈 틈 아래 자물쇠로 읽혔다 → 종 부조를 이마의
  청록 띠 위로 올리고 금 간 표시를 뺐다(위가 좁은 3×3 종, 아랫단 `gold.1`). 눈 틈 아래는 민 판.
- **숨구멍은 가로 틈으로.** 늪 뱅가드의 체크무늬 숨구멍(`k3k/3k3/k3k`)은 X·크리퍼 얼굴로 읽혔다 → 한쪽 뺨에 2칸 가로 틈 두 줄(한 줄 띄움).
  종탑 면갑의 1×2 세로 숨구멍은 구멍으로, 나란한 두 개는 눈 틈 아래의 두 번째 눈으로 읽혀 아래 판을 민 판으로 두었다.
- **얼굴 아래 천은 피부·머리와 다른 색 가족으로.** 사구 경갑의 갈색 얼굴 베일 + 밝은 체크 = 수염(알렉스 · 스티브 모두) → 남색-청록(`cyan.2…0`,
  유리 색의 가장 어두운 단) 베일. 밝은 청록(`cyan.4`)은 수술용 마스크로 읽혀 두 단 어둡게. 아이콘도 같은 색(`V X`).
- **두건 안쪽 벽(jamb)은 천의 그늘 톤(`9`).** `ink` 를 쓰면 밝은 천(사구 크림, 프리즘 흰 비단)에서 얼굴 옆 검은 막대로 보였다(3/4 · 옆에서).
- **두건이 머리카락으로 읽히지 않게.** 녹목 두건(`wood.3…0`)이 피부 · 머리색과 같은 명도라 단발머리로 보였다 → 한 단 어둡게(`wood.2…ink.2`),
  이끼 목도리와 명도 대비.
- **천 두건 입구 = 그늘진 아치(2차 검수).** 명도를 내려도 천 · 가죽 두건 6종 + 바람걸음은 정면 3–10 m 에서 염색한 단발머리로 읽혔다(두건 색 옆선이
  얼굴 옆으로 곧게 떨어지고, 이마선이 평평하고, 그 아래로 앞머리가 보임 = 머리 위의 머리). `hood()` 감개를 바꿨다: 이마 말이를 y 9.5 까지 내려
  앞머리를 덮고(윗줄만 밝은 접힘, 아랫면 어둡게), 입구 위 두 모서리를 천으로 채워 아치로, 옆 감개의 **얼굴 쪽 열과 안쪽 벽을 두건의 가장 어두운 톤**
  (`O`)으로 칠해 얼굴이 두건 그늘 안에 들어앉게 했다. 바깥 열은 두건 색 그대로(대비색 테 = 액자 규칙 유지). 뾰족한 꼭지는 쓰지 않는다(로브 표지).
  아이콘 `LIGHT["helmet"]` 도 입구 위 모서리를 천으로(아치). 털 테(툰드라 · 늪)는 그대로.
- **아이콘도 밴드 모티프를 갖는다.** 다리 · 장화 · 경갑 조끼 · 로브 · 오라클 겉옷 아이콘은 무게 공통 그림을 색만 바꿔 썼다(8밴드 1종) →
  `armor_band_icons.DECALS` 가 착용 텍스처의 `knee_motif` · `light_motif` · `robe_motif` · `cantor_emblem` 과 같은 장식 하나를 같은 자리에 찍는다
  (녹목 청동 보스, 사구 놋쇠 테 + 유리 반짝임, 늪 불씨 이음매, 심연 공허 균열, 종탑 금 테 · 금 발끝, 공명 금 테 + 결정, 맹세 청록 무릎 띠,
  오라클 백금 테 + 성화 선, 바람걸음 청록 매듭 끈, 프리즘 스펙트럼 단). 같은 칸 안에 다른 색 점 두 개를 나란히 두지 않는다(사구 로브 신발의
  청록 + 빨강 = 눈) — 보석은 같은 색 2칸 띠로. 아이콘 키는 3D 의 역할 글자를 그대로 따른다(심연 두건 촉수 끝이 `w`(= `F` 청동)로 찍혀 주황 점 →
  `x` 공허빛).
- 그대로 둔 것(판단): 심연의 보라 판금. 판을 먹색 · 강철로 바꾼 시안은 25 m 에서 검은 덩어리이거나 늪(재 강철)과 겹쳐, 밴드 정체성(보라 + 공허빛)을
  지키는 쪽이 낫다. 녹목의 녹 단일 계열도 같은 이유(녹 + 이끼 + 청동 이 밴드 표지).
검수 결과: `resourcepack/build/screens/armor_bands/crit_g2/` (1차 비평 후), `crit2_g2/`·`crit2_g3/` (2차: 두건 아치 · 아이콘 키, GUI 2 · 3),
고치기 전 `g2/`·`g3/`.

## 기타 아이템 배치 (misc-items, 구현 완료)

범위: `docs/modules/item.md` §8.3 의 장신구 `accessory/ring_<밴드>`·`accessory/amulet_<밴드>`(16), 유물 `relic/relic_<밴드>`(8),
재료 `material/<id>`(21), 대장간 소모품 `material/resonant_drill`·`material/reforge_stone_1..3`·`scroll/protection|blessing`(6),
물약 `consumable/health_potion_1..8`·`mana_potion_1..8`(16), 화폐 더미 `currency/<gold|shard|bounty_token|rift_crystal>_<small|medium|large>`(12),
보석 `gem/<ruby|sapphire|topaz|emerald|amethyst|diamond>_<1..10>`(60), 그리고 아직 없던 GUI 버튼 `gui/character_create`·`gui/slot_skill`
(clazz.md §8.1), `gui/socket_empty`(item.md), `gui/waystone[_current|_locked]`·`gui/zone/<지역 id 8종>`(zone.md §10.2) = 153 모델.
선언은 `resourcepack/items/misc_items.yml` 하나(전부 16×16 `generated`, 송곳만 `handheld`). 기존 `gui/slot_relic` 유령 실루엣은
과녁처럼 읽혀 받침 위 결정(성유물함) 모양으로 다시 그렸다(`gen/gui_icons.py GHOSTS`).

| 위치 | 내용 |
|---|---|
| `tools/pack/art/misc_items.py` | 공통(4-이웃 `ink.1` 외곽선, `*`/`_` 표식, `noline`, 쓰기, 검수 시트). 실행하면 `resourcepack/sprites/item/misc/**.yml` 과 `items/misc_items.yml` 을 다시 쓴다. `--preview [--only ring gem …]` 은 시트만 |
| `tools/pack/art/misc_{accessories,materials,consumables,currency,gems,gui}.py` | 손으로 찍은 16행 그림(아이콘마다 키 맵) |
| `resourcepack/build/previews/misc/` | `rings/amulets/relics/materials/forge/potions/currency/gems_a/gems_b/gui.png`(×8 어두운/중간 + 슬롯 ×1·×2·×3), `gems_board.png`·`potions_board.png`(등급 진행 ×4), `inventory_x1/x2.png` |
| `tools/client/scripts/gen_misc_items.py` | 실제 클라이언트 검수 `misc_items_<jewelry|materials|potions|gems_a|gems_b|gui>_g{2,3}.yml`(인벤토리, 툴팁, 1·3인칭, 바닥, 액자). 결과 `resourcepack/build/screens/misc_items/<group>_g<S>/`. 서버 잠금이 붐빌 때는 `misc_items_all_g{2,3}.yml` 한 세션으로 6 묶음을 모두 찍는다(파일 이름 앞에 `<group>_`, 결과 `screens/misc_items/all_g<S>/`) |

### 장신구 · 유물
- 반지 8종은 같은 띠 뼈대(12 px 타원, 뒤쪽 1 px·앞면 2–3 px, 가운데 투명 구멍)를 공유하고 띠 재질 + 받침이 지역을 말한다:
  들판 = 구리 띠 + 초록 유리알 + 노래풀 잎, 녹슨 숲 = 녹철 띠 + 강철 톱니바퀴, 사구 = 놋쇠 + 프리즘(분광 픽셀), 설원 = 강철 + 서리꽃,
  늪 = 그을음 띠의 불씨 금 + 숯불 받침, 심연 = 공허강철 + 갈고리 발톱 속 공허 진주, 종탑 = 무거운 금 인장(검은 면에 금 종), 공명 = 금 + 결정 + 울림 호.
- 목걸이 8종은 위 모서리에서 내려오는 V 사슬(외곽선 없는 두 톤 고리)과 고리(bail)를 공유: 바람 부적(뼈 원반 + 바람결 + 깃털),
  쇠도토리 목걸이(철 도토리 — 금속 숲의 열매), 모래시계, 얼음 눈물, 재 묻은 성물함(금 지붕 + 불씨 창), 심연의 눈, 종의 심장(금 종 + 진홍 보석), 공명 결정.
- 유물 8종은 지역마다 다른 실루엣: 소용돌이 조개, 녹슨 태엽 열쇠, 받침 달린 프리즘 렌즈(7색 분광), 얼음 속 8분음표, 대각으로 누운 그을린 종추
  (세워 그리면 물약병으로 읽혀 눕혔다), 공허 파편, 사슬로 묶어 보라 밀랍으로 봉한 금 종(침묵교단), 금 자이로 고리 속에서 공명편이 도는 균열 나침반.

### 재료 · 대장간
- 21 재료는 GDD 지역 위협에서 나온 물건 하나씩: 깃털, 들쥐 가죽(귀·꼬리), 노래풀 다발, 녹철 나무껍질(길이 방향 균열), 톱니 거미 다리(청동 관절),
  녹슨 톱니바퀴, 유리 모래 더미, 프리즘 전갈 독침(유리 마디 + 호박 독주머니 + 검은 갈고리 — 무기 배치 A 사구 단검과 같은 재료 언어),
  프리즘 파편, 서리 송곳니, 서리 늑대 모피 말이, 소리 갇힌 얼음(가시 얼음 결정 + 어두운 심장), 탄 종 조각(부러진 종 머리 + 불씨 균열),
  두꺼비 분비샘(분홍 살덩이 주머니 + 비쳐 보이는 초록 독 주머니 — 초록 공으로 그리면 과일로 읽혔다), 늪 이탄 벽돌, 공허 촉수(굵은 밑동 → 말린 끝, 빨판), 빛 먹는 가루 주머니, 심연 진주(조개), 대종 파편(세로로 쪼개진 금 종 반쪽),
  침묵 서약 인장(꿰맨 입 문양의 보라 밀랍), 종탑 성유(금 순례 앰풀라 — 유리병이 아니라 금속이라 물약과 헷갈리지 않는다).
- 재련석 1–3 은 같은 숫돌 막대(3/4 시점) + 결정 맥: 회색 + 초록 맥 → 청회색 + 파랑 맥 → 흑요석 + 빛나는 보라 맥(떠오르는 티끌 2개).
- 주문서 두 장은 같은 말린 양피지: 보호 = 방패를 찍은 강철색 밀랍 + 파랑 리본, 축복 = 종을 찍은 금 밀랍 + 신성 리본 + 네 갈래 반짝임 2개.

### 물약 (구간 = 새 실루엣 + 장식)
1 코르크 유리관 → 2 작은 둥근 플라스크 → 3 큰 둥근 플라스크(노끈 코르크) → 4 원뿔 플라스크(가죽 목 감개, 밀랍 코르크) → 5 각진 어깨 병(청동 마개·띠·굽)
→ 6 키 큰 면 친 병(강철 마개·굽) → 7 금 세공 우리 속 큰 플라스크 → 8 금테 마름모 공명 유리병(결정 마개). 생명력/공명력은 같은 병, 액체만 `hp`/`mp`.
액체 위 빈 유리는 반투명(`frost.1@110`, `frost.0@150`) + 왼쪽 흰 광택 열.

### 화폐 더미
단위 도장(누운 동전 밝음/그늘, 선 동전, 결정 조각, 방패 메달, 보라 결정)을 뒤에서 앞으로 찍고, 앞 도장이 뒤 도장과 겹치는 곳에 `ink.1` 분리선을
넣는다(`misc_currency.comp`) — 한 덩어리로 뭉치지 않고 동전 하나하나가 1× 에서 읽힌다. 모티프는 인라인 아이콘(`icon.currency.*`)과 같다.

### 보석 (계열 = 색 + 실루엣, 등급 = 크기 + 장식)
| 계열 | 램프 | 컷 | 원석 |
|---|---|---|---|
| ruby | `hp` | 쿠션(모서리 둥근 정사각) | 납작한 조약돌 |
| sapphire | `rare` | 세로 타원 | 육각 술통 |
| topaz | `lightning` + `gold.1` | 물방울(끝이 위) | 피라미드 끝 각기둥 |
| emerald | `uncommon` | 팔각 계단컷(세로 직사각) | 평평한 육각 기둥 |
| amethyst | `epic` | 트릴리언(역삼각) | 결정 송곳 무리 |
| diamond | `common` + `frost.1` 반사 | 브릴리언트 옆모습(크라운 + 파빌리온) | 팔면체 |

등급: 1 무광 조각(램프 한 단 어둡게, 광택 없음, 금) → 2 금 간 원석 → 3 흐린 원석(불투명 유백 반점 — 반투명 픽셀은 아이템에서 구멍처럼 비친다)
→ 4 작은 컷 → 5 표준 컷 → 6 큰 컷 → 7 하이라이트(크라운 모서리 2점 + 테이블 반사 2 px 사선 — 1× 에서도 6과 구별) → 8 + 네 갈래 반짝임 → 9 금 발톱 받침 + 금 잔 → 10 + 청록 울림 호.
컷 셰이딩(`misc_gems.facet`): 1–2 px 크라운 띠를 변 방향별 한 톤(좌상단 밝음 → 우하단 어둠)으로 칠하고, 테이블은 대각선으로 갈라
**왼쪽 위 절반을 어둡게, 오른쪽 아래 절반을 밝게**(파빌리온 반사) — 크라운과 반대로 뒤집어야 공처럼 보이지 않고 깎은 보석으로 읽힌다.

### GUI 버튼
- `gui/character_create` 금 아치 초상 액자(청록 쐐기돌) + 잉크 홈 + 상아 `+`. `gui/slot_skill` 잉크 홈(위·왼쪽 안벽 그림자, 아래·오른쪽 턱 빛) + 옅은 청록 고리 2겹.
- `gui/socket_empty` 2 px 금 마름모 베젤을 면 방향으로 칠함(§3 보석 베젤 규칙), 가운데 투명.
- `gui/waystone*` 작은 돌 오벨리스크 + 계단 받침. zone.md 는 "보라 결정"이라 했지만 신전은 공명(플레이어 측)이므로 §1 색 규칙에 따라 **청록**
  결정으로 그렸다(기존 `gui/feature/waystones` 배지와도 일치). `_current` = 발치의 금 후광 고리, `_locked` = 차가운 회색 + 꺼진 결정.
- `gui/zone/<id>` 지역 머리 아이콘(판 없는 물건 아이콘): 등대(빨강 띠 + 빛줄기), 밀 이삭 + 청록 바람결, 톱니 가장자리 녹철 잎, 유리로 굳은 사구 + 해,
  얼음에 갇힌 종 + 고드름, 재 덮인 부들 + 불씨, 심연의 눈 + 촉수, 꼭대기가 부러진 종탑 + 금 종 + 떠다니는 보라 잔해.
- `gui/equipment_stats` 는 명세의 "두루마리 + 저울" 대신 기존 막대 그래프 문서를 유지했다 — 저울은 이미 `gui/feature/market` 의 문양이라 겹친다.

검수: `python3 tools/pack/art/misc_items.py` → `python3 tools/pack/build.py --strict` → `python3 tools/client/scripts/gen_misc_items.py`
→ `sed "s/ResonaMIQA/ResonaMI$RANDOM/" tools/client/scripts/misc_items_<group>_g2.yml > /tmp/m.yml` → `python3 tools/client/session.py --script /tmp/m.yml`.

## 무기 배치 C — 채찍 · 사슬낫 · 철선 · 쌍선 + 체인리퍼·윈드댄서 아이콘 (weapons-c)

범위: `docs/modules/clazz_new_classes.md` §11 — whip · chain_sickle · war_fan · twin_fans × 8 밴드(32종), 3D 전설 6종
(dune_thunder, breaking_note, mire_reaper, pilgrims_breeze, snowfall_duet, last_dance), 스킬 아이콘 16, 전직 메달 4, 직업 문장,
상태 아이콘 `bind`·`tempo`, 효과 디스플레이 `fx/twin_fan`·`fx/tornado`·`fx/wind_crescent`.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/weapons_c.py` | 평면 스프라이트 원본(계열마다 뼈대 하나 + 밴드 덧칠). `resourcepack/sprites/item/weapon_c/<id>.yml`, 전설 아이콘 `.../weapon_c/icon/<id>.yml`. `--preview` → `build/previews/weapons_c/<계열>.png` |
| `tools/pack/art/weapons_c_models.py` | 3D 전설 + 효과 모델. `resourcepack/models/weapon_c/<id>.json`, `models/fx/<id>.json`, 아틀라스 `sprites/item/weapon_c/3d/`, `sprites/item/fx/`. 미리보기 `3d_<id>.png`(옆모습·뒷모습·¾·옆날·위) |
| `tools/pack/art/skill_icons_c.py` | 스킬 아이콘 `sprites/item/skills/<lasher\|dancer>/<id>` + 전직 메달 `sprites/item/specs/<id>`. 판·메달·합성은 `skill_icons.py` 것을 그대로 쓰고 직업색만 더한다. 선언 `items/skill_icons_c.yml`(`skill/<id>`, `gui/spec/<id>`, `spec/<id>`), `glyphs/skill_icons_c.yml`(`icon.skill.<id>`, ascent −1). `--preview` → `build/previews/skill_icons_c.png` |
| `resourcepack/items/weapons_c.yml` | 무기 38종 + `fx/*` 선언 |
| `tools/client/scripts/gen_weapons_c.py` | 실제 클라이언트 검수 스크립트 생성(1·3인칭, 바닥, 액자, 인벤토리 툴팁, 효과 디스플레이). 결과 `build/screens/weapons_c/g2/` |

### 다시 그린 계열 (채찍 · 철선 · 쌍선 · 마도서 = `band_e.py`, 활 = `band_f.py`, 날붙이 = `band_g.py`, 지팡이 · 사슬낫 = `band_h.py`, 2026-12-23)
사용자 요구 "무기 디자인 퀄리티가 미흡하다, 특히 채찍·부채·마도서·활" 로 새로 그렸다. 이 절이 위아래의 옛 설명보다 우선한다.
- **부채에는 손잡이(봉)가 없다**(사용자 결정). 2D 아이콘처럼 맨 끝의 사북에서 바로 살이 펼쳐지고, 손은 그 끝을 쥔다. 사북 아래에는 짧은 술만
  달린다. 잎은 주름마다 앞뒤로 접히고(`fan_leaf`), 살은 잎 아래와 잎 끝에서만 보여 그림을 가리지 않는다(`fan_ribs(leaf=…)`).
- **쌍선은 한 손에 하나씩**: `<id>_main` 이 두 손에 보인다. 보조손 것은 `<id>_offhand` 를 `OffhandShieldDisplay` 가 패킷으로만 보여 준다
  (방패와 같은 방식, 실제 아이템 아님). 바닥과 액자에서는 두 개를 겹쳐 놓은 모델.
- **채찍**은 두 바퀴 감아 쥔 모습이고 지역마다 끈의 재료가 다르다(가죽 땋기, 강철 줄, 뱀, 척추뼈, 숯 가시덩굴, 오징어 팔, 종 줄, 결정).
- **마도서**는 펼친 책이다. 지역마다 책장 그림이 다르고 책 위에 표식이 떠 있다.
- **활**은 지역마다 윤곽부터 다르다(판스프링, 뿔, 사슴뿔, 덩굴, 수금 …). 당김 3단은 같은 아틀라스를 쓴다.
- **날붙이**(대검 · 검과 방패의 검 · 단검 = `band_g.py`): 칼날 윤곽이 지역마다 다르다 — 보습(초원), 톱(녹슨숲), 태양 곡도(사구), 자라난 얼음(설원),
  부러진 처형검(잿늪), 물결날(심연), 종탑 첨탑(하늘 종탑), 떠 있는 결정 조각(공명). 윤곽 함수 하나를 날 · 경사면 · 능선 세 겹으로 쌓고 앞 경사면은
  밝게, 뒤는 어둡게 칠한다. 한 지역의 세 무기는 같은 대장장이의 물건이라 같은 도안을 크기만 바꿔 쓴다(`GREAT` · `SWORD` · `DAGGER`).
- **단검도 한 손에 한 자루씩** 든다(쌍선과 같은 방식, `daggers_of`). 어시장 칼은 두 자루가 서로 다르다(`<id>_second`).
- **지팡이**는 머리가 지역의 상징이다: 호박 씨앗을 품은 산 가지, 등불이 든 물레바퀴, 바다유리 해, 사슴뿔과 얼음, 숯 발톱과 불덩이, 눈을 감싼 촉수,
  장미창, 깨진 후광과 뜬 결정. **사슬낫**은 날 모양부터 다르다: 넓은 벌낫, 반쪽 톱, 초승달, 얼음 송곳니와 엄니, 부러진 탄 날, 말린 촉수, 오선 무늬 날,
  실에 꿴 결정 조각. 띠 모양 부품은 `arc`(폭과 칠을 길이의 함수로) 하나로 그린다.
- 채찍과 지팡이 아이콘은 모델에서 뽑고(`drawn_icon`), 부채와 활은 손으로 그린 아이콘을 쓴다.
- 전설·세트 중 쥐불 부채, 줄광대 합죽선, 뱃사공 닻줄, 관측 일지, 압수한 찬송가, 어시장 칼, 까마귀 부리는 `gear_unique_weapons.py` 에서 같은 부품으로 그린다.

### 밴드 재료 언어 (배치 A·B 와 같은 표)
| 밴드 | 채찍 | 사슬낫 | 철선 | 쌍선 |
|---|---|---|---|---|
| fields | 땋은 가죽 + 노끈 크래커 | 밧줄 사슬 + 나무 자루 | 나무살 2폭 + 노끈 | 들꽃 비단 |
| rustwood | 녹 철사 꼬임 + 강철 가시 + 톱니 | 톱니 날 + 녹 | 녹 테 밖 톱니(3폭마다) | 톱니 테 |
| dunes | 모래 가죽 + 유리 구슬 + 술 | 호박 전갈 솔기 + 구슬 | 금·청동 + 해 원반 | 분광 반짝임 |
| tundra | 흰 가죽 + 털 깃 + 얼음 끝 | 서리 발톱 + 서리꽃 | 테 밖 깃털 끝 | 눈꽃 오림 구멍 |
| mire | 재 + 가시 + 불씨 | 재 날 + 불씨 금 | 불씨 테 + 탄 홈 | 불씨 먹은 가장자리 |
| deep | 굵은 촉수 + 빨판 + 말린 끝 | 보라 갈고리 + 미늘 + 공허 사슬 | 검정 + 보라 금 | 보라 비늘 |
| belfry | 검은 끈 + 금 고리 + 납 끝 + 루비 | 금 등 + 종추 | 금 테 + 종 장식 + 루비 리벳 | 검은 옻칠 + 금 테 + 루비 술 |
| resonant | 금 끈 + 청록 결정 마디 | 결정 면 + 금 사슬 | 청록 판 + 금 + 면 반짝임 | 청록 결정 + 금 |

### 3D 전설 무기
- 모델은 YZ 평면에 그린다(손 변환 y 90° 에서 +X = 시선, YZ = 카메라가 보는 면). 요소 회전은 한 축 ±45° 안이라
  곡선은 **마디 사슬**로 만든다: 방향이 수직에서 45° 안이면 Y 로 긴 상자를 X 축으로 기울이고, 그 밖이면 Z 로 긴 상자를 기울인다.
- 부채 잎은 실제 쥘부채처럼 **살을 X 로 0.2 텍셀씩 포개 쌓은** 판이다. 판마다 잎 전체 그림을 월드 좌표로 샘플해 칠하므로
  주름(살마다 명암 교대)·테·그림(last_dance 종탑)이 살을 가로질러 이어진다. 잎·날 판은 `shade: false`(옆면 0.6 음영 없이 비단 색 유지).
- 아이콘: GUI·액자·선반은 16×16 아이콘(`icon_contexts: [gui, fixed, on_shelf]`), 손·바닥·머리는 3D.
- 크기(클라이언트에서 맞춤): 채찍 1인칭 0.36 · 3인칭 0.6 · 바닥 0.3, 사슬낫 0.38 · 0.7 · 0.32, 부채 0.3 · 0.45 · 0.3.
- 부채 3인칭은 Z 로 90° 더 돌린다(오른손 `[0, 90, 90]`, 왼손 `[0, -90, -90]`). `[0, 90, 0]` 은 잎이 팔을 따라 눕고,
  `[0, 90, -90]` 은 잎이 주먹 아래로 거꾸로 선다.

| id | 모델 |
|---|---|
| dune_thunder | 놋쇠 손잡이 + 모래 가죽 감기, 금 고리 낀 모래 끈, 세 갈래 크래커 끝마다 번개 유리 구슬(발광 12) |
| breaking_note | 흰 금 손잡이, 마디마다 청록 균열(발광 15), 갈라진 종 입술 끝 + 가운데 청록 솔기 |
| mire_reaper | 그을린 자루 + 가죽 감기, 그을음 강철 초승달 날(연마한 안날, 등 강철, 녹, 불씨 홈), 녹 사슬(면 교대) 끝 죽은 종추 |
| pilgrims_breeze | 물푸레 살 13폭 + 크림 들꽃 비단, 사북 초록 리본 두 가닥 |
| snowfall_duet | 흰 비단 · 옅은 하늘 비단 두 장(9폭씩), 레이스 줄 오림 구멍, 엇갈린 손잡이를 묶은 서리 끈 |
| last_dance | 검은 옻칠 13폭 + 금 의장 테·안쪽 금선, 펼친 면을 가로지르는 금 종탑 실루엣, 루비 리벳 |

### 스킬 · 전직 · 문장 · 상태 · 효과
- 스킬 아이콘(16×16): 아래 skills-fx 배치의 판 규약을 그대로 따른다(`skill_icons.plate`·`compose`, 그림 둘레 ink.1 자동 외곽선).
  직업색 테 `.3/.2/.1`: 체인리퍼 `legendary`, 윈드댄서 `mythic`. 같은 스프라이트가 아이템 모델 `skill/<id>` 와 HUD 글리프
  `icon.skill.<id>` 를 함께 만든다.
- 체인리퍼 그림에는 테와 같은 호박색을 주재료로 쓰지 않는다(테에 녹아 그림이 사라진다). 끈은 가죽(`leather`) + 흰 균열 끝,
  소리·메아리는 청록(`cyan`, 파열음의 고리·가두리의 창살), 번개는 노랑(`lightning`). 호박색은 휘감기의 끈처럼 테에서 떨어진 작은 몫만.
- 같은 직업 안 구분(실루엣 먼저): 파공 S 끈 + 균열 별 / 되감기 뒤로 가는 화살 + 앞으로 터지는 끈 / 난타 나란한 끈 셋 /
  벽력 번개 + 소리 호 / 낚아채기 쇠갈고리 + 양옆에서 끌려오는 표식 / 파열음 흰 균열 별 + 양쪽 청록 메아리 / 가두리 청록 새장 안의 표식.
  디딤새 반쯤 편 부채 + 뒤로 남는 속도선, 꽃잎 회오리 흰 바람 세 갈래 소용돌이 + 끝마다 꽃잎.
- 고리 + 막대 하나는 돋보기로 읽힌다(소울바인더 수갑 시안, 체인리퍼 감은 끈 인라인 시안 모두 실패) — 고리에는 무게(쇠공)나 둘째 고리를 단다.
- 전직 메달(16×16): `skill_icons.medallion` 원형(직업색 테 + 어두운 바탕). binder 쇠공에 사슬로 이은 쇠고랑 · thunderlash 번개 감긴 가죽 끈 끝 ·
  bladedancer 접은 철선과 엇갈린 칼날 · rhythmist 삼태극 소고와 북채(장구는 1배에서 나비넥타이로 읽혀 버렸다). `gui/spec/<id>`(ClassParser 기본)와 `spec/<id>`(설계 문서) 둘 다 선언.
- 직업 문장 `gui/class/lasher|dancer`(gui_icons `ENAMEL`·`PAINTED`·`BADGES`): 호박 법랑 + 금 손잡이에서 휘어 오르는 가죽 끈과 흰 균열 별 /
  장미 법랑 + 사북이 왼쪽 아래인 반쯤 편 부채(크림·장미 주름, 장미 테) + 바람 호. 인라인 `icon.class.<id>` 9×9 도 같은 모티프.
  화면 문장(`screen.crest.*`)과 깃발(`screen.banner.legendary|mythic`)은 선택 화면 작업분(`screen_crests.py`, `screens.py`).
- 상태: `icon.status.bind`(발목을 두 번 감은 호박 끈 + 가죽 장화), `icon.status.tempo`(장미 8분음표 + 박 점 둘).
- 효과: `fx/twin_fan` 은 XZ 평면에 누운 300° 부채(12폭) — FxPlayer 가 Y 축으로 돌려 어느 각도에서도 도는 원반으로 읽힌다.
  디스플레이 `fixed` 에서 X 로 35° 기울여, 눈높이에서 봐도 가장자리 한 줄이 아니라 원반으로 보인다.
  `fx/tornado` 는 위로 갈수록 넓어지고 22.5° 씩 비틀린 흰·하늘 사각 고리 11단(모델 높이 1.5블록, 콘텐츠 scale 1.2; 벽 하나씩 비워 소용돌이 줄무늬).
  `fx/wind_crescent` 는 빌보드용 16×16 평면 초승달(외곽선 없음).
- 전문화 스킬 · 궁극기 아이콘 14(`tools/pack/art/skill_icons_c_adv.py`, 합성은 `skill_icons_c.py`; 궁극기 둘은 금 궁극기 판).
  실루엣: 옭아매기 한 줄 끈에 묶인 표식 셋 / 목줄 걸기 팽팽한 대각 목줄 + 호박 목걸이를 찬 큰 표식 + 양옆 표식과 안쪽 흰 꺾쇠 / 조이기 쇠 매듭으로 조인
  올가미 안에 겹쳐 눌린 표식 둘 + 양쪽에서 조이는 흰 꺾쇠(나란한 두 머리는 얼굴로 읽혀 어긋나게 겹쳤다) / 번개 채찍질 가로로 곧게 뻗은 끈 + 끝에 떨어지는 벼락 / 벼락 터뜨리기 노란 터짐 + 아래 감전 점 셋 /
  끝내기 아치로 넘어간 끈 끝에서 벼락과 흰 섬광이 표식 하나를 친다, 땅에 거리 눈금 둘 / 금 가는 소리 머리 위 끈 + 앞으로 쩍 갈라진 땅 + 청록 메아리.
  바람 가르기 접은 철선 + 표식 셋을 꿰는 대각 한 줄 / 맞받기 막아 세운 편 철선 + 앞으로 되받는 호 / 휘모리 표식 위로 엇갈린 네 칼,
  마지막 칼만 장미색 / 장단 맞추기 장미 음표의 박 점이 아군 둘에게 / 추임새 북돋는 장미 획 가운데 공명력 방울 / 한달음 내려꽂히는 장미 획 +
  착지 고리 안에 선 큰 금 방패 / 열두 부채 크림·장미 부채가 번갈아 둥글게 선 고리. 고리 + 막대 함정(돋보기) · 표식 둘 + 고리(얼굴)는 피했다.
  1차 수정(목줄 걸기·조이기·끝내기·한달음): 1배에서 가는 끈 한 줄만 보여 무엇인지 안 읽혔다. 표식을 키우고 동작(조임·끌림·섬광)을 흰 꺾쇠·섬광으로 따로 보였다.
- 궁극기 연출(`tools/pack/art/skill_fx_c.py`, 선언 `items/fx_skills_c.yml`): `fx/ult/great_whip` YZ 평면(앞 = −Z) 큰 가죽 끈,
  손잡이 없이 오른 어깨 위 허공에서 가늘게 나와 굵어졌다가 앞으로 휘어 내려가고, 바깥 절반에 노란 번개가 감기며 끝에 흰·노랑 균열
  별(세 평면 교차). 큰 손잡이는 3인칭 카메라 바로 앞을 가려 뺐다. FIXED 변환으로 평면을 4px 오른쪽에 두고 12.5° 안쪽으로 틀어, 끝은
  가운데 줄에 떨어지고 시전자 시점에서도 호가 휘어 보인다(앞뒤로 곧은 평면은 뒤에서 기둥으로 보인다). 콘텐츠는 돌리지 않고
  `rise: -0.8` 로 앞으로 내리친다. `fx/ult/great_sickle` 눕힌 사슬낫(속이 빈 고리 사슬 + 번개 날 초승달) + 날 뒤로 240° 끌리는 반투명
  회전 띠, 허리 높이(`height: 1.4`)에서 두 바퀴 돈다. 통짜 고리는 3~4배 크기에서 벽돌 줄로 보인다. `fx/ult/guard_fan` 의장대 부채: 검은 옻칠 살, 크림 안쪽 · 진홍 바깥 비단, 금 테 · 금 띠 · 금 사북, 진홍 술.
  양면에 그려 세 바퀴 돈다. 큰 `spin` 은 SkillRuntime 이 90° 이하 단계로 나눠 보낸다(클라이언트 보간이 최단 경로라 720 · 1080 을
  한 번에 보내면 돌지 않는다). 미리보기 `build/previews/followup/advanced_art/`.
  배치(1차 수정, 클라이언트 확인): 큰 채찍은 1.8→2.6배, 시전자 오른쪽 0.9칸(`show` 의 `side`). 가운데 두면 1인칭 시선을 기둥처럼 막고,
  4.5배까지 키우면 앞 3인칭 화면을 다 덮었다. 의장대 부채 열둘은 피해 범위 테두리(반경 5칸)에 세운다. 3인칭 카메라(뒤 4칸)보다
  안쪽에 서면 시전자와 카메라 사이에 끼어 화면 아래 절반을 가렸다. 증거 `build/screens/followup/advanced/fix1/bc/`.

## 스킬 · 전직 · 효과 배치 — 뱅가드 · 윈드체이서 · 아르카나 · 오라클 (skills-fx)

범위: `docs/modules/clazz.md` §8 — 네 직업의 스킬 아이콘 60(직업마다 기본 8 + 전직 2×3 + 궁극기 1), 전직 메달 8, 스킬이 쓰는
효과 디스플레이 14(`fx/*`, `fx/ult/*`). 체인리퍼·윈드댄서 아이콘과 `fx/twin_fan`·`fx/tornado`·`fx/wind_crescent` 는 weapons-c 배치 몫.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/skill_icons.py` | 판(plate)·메달 생성 + 합성 + 미리보기. 그림은 직업별 모듈 `skill_icons_{vanguard,seeker,arcanist,cantor,specs}.py`(12×12 격자, 등록 `skill_icons_reg.py`). 출력 `sprites/item/skills/<직업>/<id>.yml`, `sprites/item/specs/<id>.yml`, 선언 `items/skills.yml`(`skill/<id>`, `gui/spec/<id>`), `glyphs/skills.yml`(`icon.skill.<id>`, 글꼴 `icons`, ascent −1). `--zoom a,b` 확대, `--dry` 미리보기만 |
| `tools/pack/art/skill_fx.py` | 효과 모델 14. `models/fx_skills/<id>.json`, `models/fx_skills/ult/<id>.json`, 아틀라스 `sprites/item/fx_skills/`, 선언 `items/fx_skills.yml`(id 는 콘텐츠 그대로 `fx/<id>`, `fx/ult/<id>`). 미리보기 `build/previews/skills/fx_<id>.png`(앞·옆·¾·위·뒤 + 아틀라스) |
| `tools/client/scripts/gen_skills_fx.py` | 실제 클라이언트 검수: 효과 디스플레이 진열, 글리프 채팅, 직업마다 `/skills` 메뉴·툴팁·칸 장착·자세 HUD·시전. 결과 `build/screens/skills_fx/g2/` |

### 스킬 아이콘 규약
- 판: 모서리 깎은 ink.1 외곽 + 직업색 1px 테(왼쪽 위 `.3/.2` 밝음, 오른쪽 아래 `.1` 어둠, 왼쪽 위 반짝임) + ink.2 바탕,
  바탕 위·왼쪽 첫 줄은 ink.1 그림자(테가 떠 보이게). 직업색: 뱅가드 `hp`, 윈드체이서 `uncommon`, 아르카나 `rare`, 오라클 `set`.
- 그림: 안쪽 12×12. 바탕 위에만 4방향 ink.1 외곽선을 자동으로 두르고(`_` 금지, `*` 강제, `noline` 키 제외), 테와 같은 색의
  그림(뱅가드의 빨강)은 테에서 1px 띄우고 끝을 흰색으로 밝힌다. 디더링·잡음 없음, 왼쪽 위 빛.
- 궁극기: 금 테 + 안쪽 금 고리 + 네 모서리 별(흰 심 + 금 팔). 직업은 그림의 색으로 읽힌다.
- 같은 직업 안 구분: 실루엣이 먼저 다르게(가로 화살 셋 / 꿰뚫린 마름모 / 세로 촉), 색은 둘째. 비슷하던 쌍은 그림을 바꿨다:
  frost_lance(창날 + 대각) ↔ resonance_beam(가로 빛줄기 + 결정), time_warp(시계 눈금 소용돌이) ↔ time_collapse(안으로 무너지는 시계판),
  holy_smite(빛살 철퇴) ↔ verdict(종망치가 내려치는 큰 금 십자), bell_of_judgment(하늘의 종 + 따로 떨어지는 빛줄기 셋과 땅의 불꽃) ↔
  sanctuary(바닥 금 고리에서 솟는 빛기둥) ↔ final_sentence(떨어지는 흰 칼날 + 갈라진 종).
- 전직 메달: 원형(스킬 = 사각, 직업 문장 = 방패), 직업색 테 + 어두운 바탕 + 금속 문장(breaker 갈라진 망치, guardian 방패,
  sniper 조준경, trapper 덫, elementalist 세 원소, chronomancer 모래시계, hymnist 악보, judicator 저울).
- HUD: 20×20 `hud.skill.slot` 안 x+2 에 16×16, 1× 에서 읽히는지 `hud_<직업>_x3.png`(실제 빌드 zip 의 칸 그림 위)로 본다.

### 효과 디스플레이 (FxPlayer 동작에 맞춘 형태)
- ItemDisplay, 표시 맥락 `fixed`(= 모델 `display.fixed`), 밝기 15 고정. 모델 중심 (8,8,8) = 엔티티 위치(콘텐츠 `height` 가 높이).
- `spin: false` → 빌보드 CENTER: 남(+Z)면이 늘 카메라를 본다. 그래서 덫(`snare_trap` −50°, `blast_trap` −35°)은 `display.fixed` 에서
  X 로 미리 눕혀 윗면이 보이는 "임포스터"로, 토템은 서 있는 모습으로 만든다. `fireball` 은 16×16 평면(외곽선 없는 흰 심 불덩이).
  눕힌 덫은 앞 가장자리가 중심 아래로 처진다(−50° 에서 6 px, −35° 판 가장자리 8 px). 콘텐츠 높이가 0.1–0.15 라 그대로 두면 땅에 묻히므로
  `display.fixed.translation` y 로 들어 올린다(`snare_trap` +4, `blast_trap` +6: 가장 낮은 점 = 땅 위 0.02–0.05 블록).
- `spin` · `show` → 빌보드 FIXED, 요(yaw) = 시전 방향, 렌더러가 180° 돌리므로 모델 북(−Z) = 앞. 회전은 엔티티 위 축.
  `frost_lance` 는 −Z 로 향한 팔각 창(앞에서 보면 십자 지느러미), 비행 중 Y 회전에도 앞뒤가 비슷해 보이게 했다.
- 바닥 문양(`time_warp`, `titan_crater`, `arrow_sigil`, `toll_wave`)은 두께 0 수평면 하나(위면만, 32×32, 알파 그라데이션).
- 원·종 같은 둥근 단면은 **팔각 기둥** = 2r × 2r·tan22.5° 판 넷(축 정렬 둘 + ±45° 둘)의 합집합(정팔각형과 정확히 같다).
  속 빈 종 치마는 팔각 벽 판 8장. 활 팔다리는 점 사이를 잇는 막대(Z 축 회전, ±45° 넘으면 세로 상자로 바꿔 기울임).

| id | 모델 |
|---|---|
| fx/fireball | 평면 불덩이: 흰 심(왼쪽 아래로 치우침) → 노랑 → 불꽃 → 반투명 불씨 가장자리, 위로 핥아 오르는 불혀 셋(동심원 공 금지) |
| fx/frost_lance | 팔각 얼음 창날 3단 + 십자 지느러미 깃 + 띠 두른 얼음 자루 + 꼬리 결정 |
| fx/snare_trap | 강철 턱 고리(팔각) + 안쪽 이빨 16 + 좌우 판 스프링 + 가운데 발판 + 사슬 |
| fx/blast_trap | 경고 줄무늬 테 강철 발판 + 금 테 붉은 화약통 둘 + 불붙은 심지(발광) |
| fx/guardian_totem | 청록 룬 석판 받침 + 기둥 넷 + 금 종 + 녹 지붕 2단 + 금 첨탑 |
| fx/time_warp | 보라 시계판 문양: 금 눈금 12(3시마다 밝게) + 휘어 감기는 바늘 두 줄 |
| fx/ult/titan_blade | 길이 32 검은 쇠 대검(끝 −Y), 붉은 공명 균열, 금 테 손잡이 + 루비 |
| fx/ult/titan_crater | 그을린 중심 + 붉은 균열 8줄 + 붉게 빛나는 가장자리 |
| fx/ult/sky_bow | 반투명 초록 하늘 활(32 폭) — 당긴 시위, 금 손잡이, 아래로 부채꼴 빛 화살 셋 |
| fx/ult/arrow_sigil | 초록 과녁 고리 + 가운데를 향한 화살 8 |
| fx/ult/singularity_core | 검은 구(팔각 기둥 셋 교차) + 흰 안쪽 테 + 22.5° 기운 보라 강착 원반 |
| fx/ult/singularity_ring | 보라 팔각 고리 + 흰 입자 줄 |
| fx/ult/grand_bell | 높이 24 금 종: 팔각 어깨·허리(청록 공명 고리 각인)·속 빈 치마·입술 + 강철 추 |
| fx/ult/toll_wave | 금 소리 고리 셋, 밖으로 갈수록 옅어짐 |

## 영웅 무기 — 계열마다 하나씩 진짜 3D (hero-weapons)

계열 12개(대검 · 검과 방패 · 쌍단검 · 활 · 지팡이 · 마도서 · 종망치 · 종지팡이 · 채찍 · 사슬낫 · 철선 · 쌍선)마다 밴드 무기
하나를 골라 **부품을 따로 설계한 상자 모델**로 다시 만들었다. 평면 스프라이트를 두께만 준 것이 아니라 칼날(날 · 면 · 등 3겹),
가드, 손잡이, 폼멜, 이음새, 장식이 각자의 두께 · 단면 · 재질을 가진다. 이 12종이 남은 밴드 무기를 3D 로 옮길 때의 기준이다.

| 계열 | 고른 무기 | 한 줄 설계 |
|---|---|---|
| 대검 | `weapon/greatsword_belfry` | 넓은 평행 날(날 · 면 · 등 3겹, 등에 금 홈), 리카소 위 금 종 문장 + 루비, 패링 돌기, 위로 감아 올린 금 가드(왼쪽 끝에만 작은 종), 금 고리로 나뉜 두 손 손잡이, 루비 박힌 종 폼멜 |
| 검과 방패 | `weapon/sword_shield_tundra` | 서리강철 한손검(2:1 계단 뾰족 끝, 서리 홈, 얼음 결정 가드 끝, 푸른 끈 손잡이, 얼음 폼멜) + 칼 뒤(+X)에 매단 푸른 연(鳶)방패(흰 8갈래 서리 맹세, 강철 보스 · 등줄, 뒷면 판자 + 가죽 끈 둘) |
| 쌍단검 | `weapon/daggers_mire` | 물결 크리스 둘을 폼멜끼리 매듭 끈으로 이었다: 하나는 쥐고 하나는 주먹 아래로 거꾸로 매달림. 그을음 강철, 독 홈(옅은 초록 발광), 갈고리 비대칭 가드, 초록 눈 청동 두꺼비 폼멜 |
| 활 | `weapon/bow_dunes` | 사암 손잡이 + 모래 감개 + 청동 선반, 모래 · 금 적층 리커브 팔(청동 배 띠), 끝에 바다유리, 유리 창, 모래 술. 당김 3단은 같은 아틀라스를 나눠 쓴다 |
| 지팡이 | `weapon/staff_resonant` | 옻칠 자루(금 상감 고리 셋), 크림 감개 손잡이, 작은 U 받침 위에 **떠 있는** 청록 결정 기둥(45° 돌림, 발광) + 12각 금 후광 + 청록 반짝임 셋 |
| 마도서 | `weapon/tome_deep` | 보라 표지(맹압 테두리), 줄무늬 책장, 등 띠 넷, 공허강철 모서리, 앞 표지의 반쯤 감긴 공허의 눈(발광), 허리를 감은 사슬 + 아래로 늘어진 사슬 끝 고리 |
| 종망치 | `weapon/bellhammer_rustwood` | 톱니 폼멜, 가죽 손잡이, 리벳 박힌 녹슨 강철관 자루, 깃 톱니, 위로 선 부식 쇠 종 머리(팔각 층, 입술 띠, 녹 흘러내림), 톱니 왕관 + 3단 가시 |
| 종지팡이 | `weapon/bellstaff_fields` | 옹이 진 물푸레 가지(잔가지 · 잎 한 쌍), 가지 끝에서 +Z 로 뻗은 교수대 팔에 노끈으로 매단 팔각 청동 손종 + 추, 노끈 손잡이, 노래풀 한 줄기, 쇠 발 |
| 채찍 | `weapon/whip_belfry` | 루비 박힌 금 손잡이 끝, 검은 땋은 자루, S 로 휘며 가늘어지는 땋은 끈(6마디마다 금 고리), 납 추 끝 |
| 사슬낫 | `weapon/chain_sickle_deep` | 보라 끈 자루, 갈고리 날(보라 안날) + 미늘 + 뒤 가시, 면이 번갈아 도는 사슬이 −Z 로 처져 팔각 공허 추(빛나는 균열)로 끝남 |
| 철선 | `weapon/war_fan_rustwood` | 11폭 검은 쇠판(접힌 선), 녹 테, 그린 청동 톱니, 1·4·7·10 살에 강철 톱날, 리벳 박힌 굵은 겉살, 칼받이 갈고리, 사북 톱니 + 핀, 가죽 손잡이 + 고리 |
| 쌍선 | `weapon/twin_fans_resonant` | 7폭 부채 두 장(−100°..−12° / 12°..100°, X 로 엇갈려 겹침), 청록 비단 · 금 테 · 공명 고리 그림, 결정 끝(발광), 금 살, 같은 사북 + 청록 보석, 금 손잡이 둘, 술 |

### 파이프라인
| 위치 | 내용 |
|---|---|
| `tools/pack/art/hero_kit.py` | 모델 키트: 1 단위 = 2 텍셀(32 px/블록). 면마다 재질 함수가 텍셀 하나하나를 칠한다(모델 좌표를 알아서 이웃 상자와 무늬가 맞는다). `seg`/`seg_xy`(두 점 잇는 기운 막대), `diamond`(45° 사각), `fan`(부채 살), `catmull`, `share_atlas`(상태 모델 아틀라스 공유). 같은 면은 아틀라스 칸 하나를 같이 쓴다 |
| `tools/pack/art/hero_designs.py` | 12 설계(부품별 함수) + 재질 램프. 각 설계는 `m.hold` = 쥐는 점 |
| `tools/pack/art/hero_icons.py` | 인벤토리 아이콘 16×16 `sprites/item/hero/icon/<id>`. 3D 와 실루엣이 같은 밴드 스프라이트는 그대로, 3D 에서 더한 표지(종 · 사슬 · 녹 · 대검 금 홈)는 덧칠, 형태가 달라진 것(지팡이 후광, 철선 + 톱니 문장, 쌍선, 종망치)은 새로 그림. 종망치는 r5 에서 다시 그렸다: 밴드 그림은 머리가 한쪽으로만 벌어져 도끼로 읽혔다 → 좌우 대칭 종(왕관 가시 + 톱니, 녹 흘러내림 두 열, 왼쪽이 밝은 녹 입술, 어두운 입 속으로 자루가 들어감) |
| `tools/pack/art/hero_display.py` | 계열별 손 · 바닥 · 액자 변환(`PRESETS`). 쥐는 점이 배치 B/C 기준점 (8,4,8) 에 오도록 `place()` 가 이동량을 더한다. 활은 배치 A `BOW_DISPLAY` 를 쥐는 점 (4,11.5) 기준으로 축소 |
| `tools/pack/art/hero_weapons.py` | 생성기: `models/hero/<id>.json`, 아틀라스 `sprites/item/hero/3d/<id>.yml`, 아이콘, 미리보기 `build/previews/hero/<id>.png`(옆 · 뒤 · ¾ · ¾뒤 · 옆날 · 위 + 아이콘 5배경 1·2·3배) |
| `resourcepack/items/weapons_{a,b,c}.yml` | 해당 밴드 id 를 `type: model` + `hero/<id>` + 아이콘(gui · fixed · on_shelf) + 파티클 = 옛 밴드 스프라이트로 바꿈 |
| `tools/client/scripts/gen_hero_weapons.py` | 실제 클라이언트 검수(1인칭, 마네킹 3 · 10 · 25 블록 정면 + 3 블록 좌우 · 뒤, 바닥, 액자, 인벤토리). 결과 `build/screens/hero/<run>/`. 4개씩 묶음(`h1`–`h3`, `legend`: 3 블록 화면에 네 마네킹이 다 들어간다), `--extended` = 휘두르기 프레임 + 왼손(1인칭 · 마네킹 보조손 3방향), `--bow` = 실제 활 당기기(1인칭 + 자기 몸 3인칭, `mouse` 단계), `--inventory` = 아이콘 15종 생존 인벤토리, `--size 1920x1080 --gui 3` = GUI 3(선택 화면 클릭 ×1.5) |

### 계열 디자인 언어 (전파 단계에서 지킬 것)
- **무게가 형태를 정한다.** 무거운 것(대검 · 종망치 · 철선): 넓고 무딘 90° 끝, 무게가 가드/머리에 몰림, 두 손 손잡이는 가운데 고리로
  나눔, 돌기 · 리벳 · 톱니 같은 "무게 표지". 가벼운 것(검 · 쌍단검 · 채찍 · 쌍선): 2:1 이상 뾰족한 계단 끝, 얇은 옆날, 가는 손잡이.
  마법(지팡이 · 마도서 · 종지팡이): **떠 있는 부품**과 틈(받침과 결정 사이, 후광), 발광은 결정 · 눈 · 균열에만.
- **옆날이 실제로 두껍다.** 칼날 = 날(가장 얇음, 밝은 테) · 면(그림자 선) · 등(가장 두꺼움, 홈) 3겹. 가드 · 폼멜은 날보다 튀어나온다.
  ¾ 시점에서 층이 보여야 한다.
- **비대칭 장식 하나.** 계열마다 실루엣을 깨는 장식을 꼭 하나 둔다(대검 왼쪽 가드의 작은 종, 철선 칼받이, 마도서 늘어진 사슬,
  쌍단검의 매달린 두 번째 날, 종지팡이 교수대 팔). 같은 계열의 다른 밴드는 이 자리를 유지하고 밴드 모티프로 바꾼다.
- **원소/능력은 형태로.** 서리 = 얼음 결정 끝 · 폼멜, 공허 = 눈 · 균열, 공명 = 떠 있는 결정 · 후광, 독 = 물결 날의 홈, 녹 = 흘러내림
  (점 노이즈 금지, 정해진 열에만 — 층진 머리의 윗면(턱)도 마찬가지: 바깥 테 한 줄은 닳은 밝은 쇠, 안쪽은 고인 녹. r5 전에는 윗면이
  해시 점무늬라 ¾ 에서 바둑판으로 보였다). 발광 값: 결정 12–13, 눈 11, 균열 10, 독 4–7. 발광은 작은 면적에만.
- **1인칭 시야.** 1인칭 크기는 계열 기준표(아래)를 넘기지 않는다. 화면 아래 오른쪽 1/4 안에 무기 전체가 들어가고, 칼끝이 십자선
  근처까지 오지 않게 한다. 큰 장식(방패, 매달린 날)은 손 아래/뒤(−Y, +X)에 둔다.
- **아이콘은 3D 의 실루엣.** 3D 에서 형태가 바뀌면 아이콘도 새로 그린다(16×16, 외곽선 ink.1, 1배에서 읽혀야 함).

### 밴드 진행 규칙 (위 밴드일수록 "빛"이 아니라 "구조"가 바뀐다)
| 밴드 | 구조 단계 |
|---|---|
| fields · rustwood | 정직한 재료: 나무 · 쇠 · 가죽 · 노끈, 리벳과 이음새가 보인다. 발광 없음. 부품 수 적고 덩어리가 크다 |
| dunes · tundra | 재료가 다듬어짐: 적층, 유리 · 얼음 박이, 계단 끝이 날카로워짐. 원소가 **부품**(결정 끝, 유리 창)으로 들어온다. 발광 없음 또는 아주 작게 |
| mire · deep | 형태가 변형됨: 물결 날, 갈고리, 미늘, 사슬 · 매단 부품, 눈 · 균열. 발광이 균열/홈 한 줄로 등장 |
| belfry | 장식 구조: 문장(종) · 상감 · 보석 세팅 · 비대칭 장식이 부품으로 붙는다(금은 테와 상감에만, 덩어리 금 금지) |
| resonant | 부품이 떨어져 뜬다: 결정 · 후광 · 고리가 본체와 틈을 두고 떠 있고, 형태 자체가 공명 모티프(동심 고리)를 따른다 |
같은 계열 안에서 밴드가 올라가도 **쥐는 점 · 길이 · 비대칭 장식 자리**는 그대로 둔다(손 변환을 계열 하나로 공유하기 위해).

### 손 · 바닥 변환 (26.4 클라이언트에서 확인, `hero_display.PRESETS`)
- 손에 들면 카메라는 모델의 **−X(서)면**을 본다. +X 는 플레이어 앞쪽(방패 앞면은 마주 선 사람에게 보인다), +Y 는 날 방향이고
  z 회전이 "정면(0) → 똑바로 위(90)" 사이의 들어 올린 각이다. 그래서 방패 · 매단 날 같은 큰 부품은 +X(뒤) · −Y(손 아래)에 둔다.
- 기준 크기(모델 길이 L 단위): 1인칭은 무기 전체가 화면 오른쪽 아래 1/4 안 — 대검 · 종망치 · 채찍 · 철선 · 쌍선 0.3, 검과 방패 0.36,
  지팡이 · 종지팡이 0.36, 사슬낫 0.38, 마도서 0.32 · 이동 y 6(r4 는 0.36 · y 4.5 로 화면 아래가 잘렸다 — r5 에서 사슬 고리까지 화면 안 확인), 활 0.42, 쌍단검 0.5. 3인칭은 긴 무기가 1.2–1.6 블록(0.55–0.6), 마도서는 똑바로
  세워(z 90) 0.5. 바닥은 긴 변이 약 1 블록(대검 0.36, 지팡이 0.34, 그 밖 0.4–0.5). 인벤토리 · 액자 · 선반은 16×16 아이콘.
- 채찍 3인칭: 땋은 S 가 한 평면에만 휘어 (0, 90, 20) 이면 옆에서 막대처럼 보였다(r5). 회전 (20, 45, 0) = 같은 자세를 끈 축으로
  −45° 돌린 것(Ry(90) Rz(20) Ry(−45) 를 XYZ 로 분해) — 앞에서도 옆에서도 곡선이 읽힌다. 한 평면에만 휜 부품(채찍 · 사슬)은 3인칭에서
  축 돌림을 먼저 본다.
- 1인칭 크기 미리 재기: 바닐라 손 변환(오른손 기준점 (0.56, −0.52, −0.72), 손 시야 70°)으로 모델 상자 꼭짓점을 화면에 투영하면
  실제 화면과 몇 px 안에서 맞는다(r4 대검 · 지팡이로 확인). 마도서 값은 이렇게 고른 뒤 r5 에서 확인했다.
- 활: 배치 A `BOW_DISPLAY`(XY 판, 쥐는 점 (4, 11.5)) 를 1인칭 0.42 · 3인칭 0.8 로 줄임. 당김 3단은 `hero/bow_dunes_pulling_N`.
- **전설 대검 1인칭 수정**: `first_toll` · `frozen_vow` · `bellsplitter` 는 1인칭이 0.56, z 25 라 화면 오른쪽 1/3 을 덮었다.
  `weapons_legendary.GREATSWORD_FP` = 회전 (0, −90, 35), 이동 (1.13, 1.782, 0.76), 크기 0.42 — 날 끝까지 화면 안, 십자선과 멀리
  (`weapons_a_3d.py` 의 `hand_poses`, 왼손은 y · z 회전 반전). 지금 전설 대검은 `legendary_a.py` 가 영웅 대검
  프리셋으로 짓므로 아래 1인칭 날 방향 결정을 따른다.
- **검 1인칭 자세 = 바닐라 검 (사용자 결정, 2026-12-23)**: 대검 · 검과 방패 · 단검(전설 포함)은 바닐라 검(`item/handheld`)과 같은 각도로
  든다 — 넓은 면은 옆, 날은 앞, 칼은 거의 서고 칼끝이 눈 쪽으로 20도 기운다. 주먹 자리도 바닐라와 같다(`hero_display.VANILLA_FIST`,
  계열별 크기 · 이동은 `FIRST_PERSON`). "3인칭과 같은 세계 방향" 이던 옛 규칙은 폐기: 칼이 눈에서 50도 멀어져 토막처럼 보였다.
- **아래로 처지는 세팅 금지 (사용자 피드백 5)**: 칼끝·무기 끝이 수평 아래로 처지는 각도는 1인칭 · 3인칭 모두 금지.
  대검은 3인칭 `("edge", −42, 0, 0.74)`(세계각 −24)와 그 1인칭 대응값이 처짐이라 `("edge", 12, 6, 0.74)`(세계각 30)로
  올렸고, 사슬낫 3인칭도 `("edge", −12, …)`(세계각 6, 자루 수평 · 갈고리 처짐)에서 `("edge", 8, …)`(세계각 26)로 올렸다.
  전 무기 계열 전수 점검(1인칭 13 · 마네킹 정면/옆, `weapon_hold_audit_before/after`)에서 처짐은 이 둘뿐이었다.
  채찍 끈 · 종지팡이 종 · 마도서 사슬이 매달리는 것은 모델 설계라 해당 없음.

### 검수 기록
- `build/screens/hero/r3/`(46장): 1인칭 13, 마네킹 3 블록 정면 · 좌 · 우 · 뒤, 10 · 25 블록, 바닥 + 액자, 생존 인벤토리(GUI 2),
  당김 0 · 2 단, 전설 대검 1인칭 후보 4. 여기서 축 방향 · 크기를 잡았다(대검 · 종망치 · 마도서 · 활 1인칭이 너무 컸고, 지팡이 3인칭
  2.5 블록, 바닥 지팡이 3 블록). `r4/`(42장)가 고친 값의 확인: 1인칭 전부 화면 오른쪽 아래 안, 전설 대검 3종 날 끝까지 보임,
  3인칭 지팡이 · 종지팡이 · 마도서가 서서 들림, 바닥 약 1 블록.
- GUI 3: `r5_g3/`(1920×1080 GUI 3, 선택 화면 클릭 ×1.5) 생존 인벤토리 + 핫바에 아이콘 15종 — 전부 읽힘(오프라인 3배 칸 `build/previews/hero/<id>.png` 와 같음).
- `r5/`(97장, 아트 디렉터 검수): 4개씩 묶어 1인칭 · 왼손 1인칭 15종, 마네킹 3 블록 오른손 4방향 + 보조손 3방향, 10 · 25 블록,
  바닥 + 액자, 인벤토리(아이콘 15종 한 화면). 확인: 마도서 1인칭이 사슬 고리까지 화면 안(0.32 · y 6), 왼손 1인칭 · 3인칭이 오른손의
  거울상, 종망치 머리 윗면 턱이 바둑판 없이 테 + 녹으로 읽힘, 새 종망치 아이콘이 핫바에서 종 철퇴로 읽힘. 찾은 결함: 채찍이 3인칭
  옆에서 막대(→ 축 돌림), 휘두르기 프레임이 안 찍힘(50 ms 클릭이 프레임 사이에 빠짐 → `mouse` 누름 유지), 활 당기기 안 됨(생존 + 화살
  없음 → 창작 + 화살).
- `r6/`(29장): 채찍 3인칭 앞 · 옆 · 뒤 모두 곡선, 휘두르기 프레임(채찍 · 대검 · 종망치 · 쌍선 — 카메라를 뚫지 않고 화면 안에서 휘어
  내려감), 실제 활 당기기(1인칭 초반 · 최대 당김: 시위가 화살 끝까지 당겨지고 화살이 보임, 자기 몸 3인칭 앞 · 뒤).

### 검수 (실제 클라이언트, `gen_skills_fx.py`)
- `build/screens/skills_fx/g2/`(1280×720 GUI 2)·`skills_fx/1920x1080_g3/`: 효과 진열(앞·위·옆, 궁극기 앞·45° 돌림), 글리프 60개 채팅,
  전직 메달 핫바, 직업마다 `/skills` 미습득·습득·툴팁(일반/궁극기)·칸 장착, 자세 HUD(평상·재사용 대기), 시전 중 효과(자세 키 + `castskill`).
- 플러그인은 jar 에 묶인 팩(`pack/resona-pack.zip`)에 있는 모델만 가리킨다(`PackModels`). 팩을 고친 뒤에는 jar 를 다시 빌드·배포해야
  메뉴·HUD·효과에 새 그림이 나온다(그 전에는 바닐라 운반 아이템과 빈 HUD 칸).
- 스크립트 주의: `/rpgclass castskill` 은 시전하며 재사용 대기를 남기므로 배우기는 메뉴 우클릭으로, 넓은 판(65×65)과
  `gamerule fall_damage false`(도약·돌진 스킬), 허수아비는 지속 엔티티라 끝에 그 자리에서 `rpgcombat dummy remove` 반복.

### 아트 디렉터 검수 (skills-fx critique)
`tools/client/scripts/gen_skills_fx_ad.py`(6 직업 전부, 글리프 76, `gui/spec`·`spec` 메달 12) → `build/screens/skills_fx_ad/g2/`(85장),
`skills_fx_ad/1920x1080_g3/`. 오프라인은 `skill_icons.py --preview`·`--dry`(review 시트 ×7 + 풀밭·하늘·어둠 ×1/×2).
- 이름: 플러그인 참조(스킬 `icon` 기본 `skill/<id>`, `icon.skill.<id>`, `gui/spec/<id>`, 콘텐츠의 `display.model`) 전부 매니페스트에 있음.
  빠져 있던 것: 핵심 4 직업 전직 메달의 `spec/<id>` 별칭 8개(체인리퍼·윈드댄서는 있었다) → `items/skills.yml` 에 추가.
- 1배에서 무엇인지 안 읽히던 아이콘을 다시 그렸다:
  `shadow_leap`(회색 덩어리 → 강철빛 인물이 연기 구름에서 뒤로 뛰고 머리 위 흰 궤적), `venom_arrow`(곡괭이처럼 읽힘 → ↗ 화살 + 촉에서 떨어지는 독),
  `storm_of_arrows`(화살 격자 잡음 → 위 초록 하늘 활, 아래로 떨어지는 화살 둘, 그 사이 노란 번개), `aegis_wall`(청록 캡슐 → 엇갈려 선 유리판 셋),
  `chain_lightning`(꺾은선 그래프 → 세 표적 반짝임을 잇는 굵은 지그재그), `temporal_lance`(서리 창과 같은 대각 막대 → 시곗바늘: 꿰뚫린 고리 + 삽 끝 + 금 축),
  `quake`(빨간 그릇 → 돌기둥이 솟는 돌 원판 + 붉은 균열 고리), `purify`(바탕과 같은 ink 얼룩이라 안 보임 → 떨어져 나가는 보라 오염 + 빛 조각),
  `bell_of_judgment`(빛 원뿔이 `sanctuary` 빛기둥과 겹침 → 종 아래 따로 떨어지는 빛줄기 셋), `verdict`(뭉친 철퇴 → 종망치가 내려치는 큰 금 십자),
  전직 `judicator`(갈색 버섯 덩어리 → 기둥이 종망치인 저울), 체인리퍼 `hook_and_reel`(글자 J → 미늘 달린 갈고리).
- `fx/fireball`: 동심원 공(필로우)이 아니라 위로 솟는 불혀 셋 + 왼쪽 아래로 치우친 흰 심.
- `fx/snare_trap`·`fx/blast_trap`: 눕힌 임포스터의 앞 가장자리가 땅에 묻혀(덫 고리 앞 절반, 경고 줄무늬 판이 안 보임) `display.fixed`
  translation y 를 올렸다(위 효과 디스플레이 절). 진열·시전 화면에서 고리 전체와 줄무늬 판이 보인다.
- 실제 클라이언트에서 확인: 메뉴 목록·장착 칸·툴팁·자세 HUD(재사용 대기 덮개·초 숫자 포함)에 새 그림, 보라·분홍 깨진 텍스처 없음, 효과 14종 앞·위·옆.
- 스크립트 주의: 실행 중 다른 작업이 jar 를 빌드하면 서버에 잘린 jar(`zip END header not found`)가 깔려 플러그인 없이 돈다 — HUD·`/skills`
  가 없으면 `plugins/Resona-*.jar` 를 `unzip -t` 로 먼저 본다. `:99` 를 오래 쥔 Xvfb 가 있으면 `--display N`.

## 무기 3D 전파 — 모든 밴드 · 전설 · 세트 무기를 영웅 무기 언어로 (weapon3d)

영웅 무기 12종(위 절)의 키트 · 계열 틀 · 손 변환을 그대로 써서 **남은 밴드 무기 전부(12 계열 × 7 = 84)** 와 배치 A 세트 무기 2종
(`bellwarden_oath_weapon`, `windrunner_weapon`), 배치 C 전설 6종(16 px/블록 옛 모델 → 32 px/블록 키트로 다시)을 부품 설계 3D 로
옮겼다. 영웅 12종 · 배치 A/B 전설(`legendary_a.py` / `legendary_b.py`, 이미 키트 기준) · 배치 B 세트 무기는 건드리지 않았다.
활 8종은 당김 3단(`_pulling_0..2`)까지 3D. 철선 · 쌍선은 전투 엔진에 펼침/접힘 상태가 없어(항상 펼침) 상태 모델이 없다.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/band_reg.py` | 등록부 `reg(id, family, batch, icon=)` + 추가 재료 램프(IRON · ASHWOOD · TWINE · SOOT · VSTEEL · FROSTSTEEL · CRYSTAL …), `crystal` · `ice` 재질, `chain` |
| `tools/pack/art/band_a.py` | 대검 · 검과 방패 · 쌍단검 · 활(+ 세트 2종) |
| `tools/pack/art/band_b.py` | 지팡이 · 종지팡이 · 종망치 · 마도서 |
| `tools/pack/art/band_c.py` | 채찍 · 사슬낫 · 철선 · 쌍선 + 배치 C 전설 6종 |
| `tools/pack/art/band_weapons.py` | 생성기: `models/weapon3d/<id>.json`, 아틀라스 `sprites/item/weapon3d/<id>.yml`, 새로 그린 아이콘 `sprites/item/weapon3d/icon/<id>.yml`, 미리보기 `build/previews/weapon3d/<id>.png` + 계열 시트 `_<family>.png`(옆 · ¾ · 뒤 + 아이콘). `--preview` 는 미리보기만, `--family`, `--yml` = `items/weapons_{a,b,c}.yml` 항목을 3D 로 바꿈(멱등) |
| `tools/client/scripts/gen_band_weapons.py` | 실제 클라이언트 검수 `band_weapons_{a,b}.yml`(a = 1280×720 GUI 2, b = 1920×1080 GUI 3). 계열마다 3 밴드 + 전설/세트 1, 그리고 전설 · 세트 전부 |

- **아이콘**: 검수가 끝난 밴드 스프라이트를 인벤토리 아이콘으로 그대로 쓰고 3D 가 그 실루엣 · 색을 따른다(파티클도 밴드 스프라이트).
  쌍선만 3D 가 영웅 쌍선의 나비 실루엣(두 장이 반대로 펼쳐짐)이라 밴드 7종 + `snowfall_duet` 아이콘을 영웅 쌍선 아이콘 틀로 다시 그렸다
  (오른쪽 부채 비단 키를 따로 둬 두 장의 색이 다를 수 있다). 배치 C 전설의 기존 아이콘은 유지.
- 옛 출력 정리: 3D 가 된 활의 평면 당김 스프라이트(`bow_<band>_pulling_N`, `windrunner_weapon_pulling_N`)와 배치 C 전설 옛 모델
  (`models/weapon_c/`, `sprites/item/weapon_c/3d/`)은 지웠고, `weapons_a.py` · `weapons_c_models.py` 는 더 이상 그것들을 쓰지 않는다.

### 밴드별 구조 (같은 계열 안에서 "빛"이 아니라 구조가 바뀐다)
| 계열 | fields · rustwood | dunes · tundra | mire · deep | belfry | resonant |
|---|---|---|---|---|---|
| 대검 | 쇠 평날 + 물푸레 가드 + 노끈 고리 / 녹 날 + 톱니 등 + 볼트 청동 가드 | 바다유리 배불뚝 날 + 청동 심 + 초승달 가드 / 얼음 홈 + 날에 자란 얼음 결정 둘 | 끌 끝 그을음 날 + 불씨 한 줄 / 보라 균열 + 미늘 둘 + 촉수 가드 | (영웅) | 결정 날 + 떠 있는 공명 고리 |
| 검과 방패 | 쇠 단검 + 판자 둥근 방패 / 녹 히터 방패 + 톱니 보스 | 바다유리 거울 방패 + 해 원반 / (영웅) | 불탄 판자 방패 + 깨진 청동 종 보스 / 비늘 방패 + 눈꺼풀 보라 눈 | 금 종 문장 히터 방패 + 루비 종 폼멜 | 금 틀 결정 방패 + 떠 있는 공명 고리 · 보석 |
| 쌍단검 | 쥐잡이 칼 + 매듭 노끈 / 거미 다리 마디 발톱 + 녹 사슬 | 유리 침 + 호박 독주머니 / 상아 송곳니 + 털 깃 | (영웅) / 빨판 촉수 날(끝이 말림) + 공허 사슬 | 사각 바늘 날 + 금 종 폼멜 + 보라 술 | 두 번째 날이 끈 없이 주먹 아래 떠 있음 |
| 활 | 물푸레 단궁 + 노끈 / 쇠 덩굴 감은 검은 쇠 장궁 | (영웅) / 뼈 마디 팔 + 얼음 끝 | 그을린 장궁 + 팔마다 불씨 금 / 빨판 촉수 팔 + 공허 시위 + 손잡이 눈 | 새긴 금 띠 강철 리커브 + 루비 + 손잡이 아래 종 | 금 심 리커브 + 떠 있는 결정 판 · 끝 |
| 지팡이 | 갈래 물푸레 + 그린 불씨 / 축 갈래 위 열린 톱니바퀴 | 프리즘 + 금 발톱 넷 / 얼음 조각 셋 | 화로 + 불꽃 / 두 갈래 + 심연 조각 + 촉수 | 금 마름모 틀 + 보라 침묵 보석 + 매단 종 | (영웅) |
| 종지팡이 | (영웅) / 볼트 쇠 팔 + 사슬 녹 종 | 놋쇠 갈고리 팔 + 바다유리 종 / 눈 쌓인 팔 + 고드름 + 썰매 방울 | 불씨 균열 종 + 그을음 사슬 / 목자 갈고리 + 보라 등불 종 + 청록 미끼 | 작은 금 종탑 안의 종 | 금 초승달 아래 떠 있는 결정 종 |
| 종망치 | 청동 종 + 쇠 띠 + 노끈 고리 / (영웅) | 모래시계 머리 / 얼음 종 + 눈 + 고드름 | 불씨 균열 + 깨진 금 띠 / 공허 가시 왕관 + 입에서 흐르는 공허 방울 | 새긴 띠 + 루비 + 3단 강철 첨탑 | 결정 종 + 떠 있는 금 띠 둘 + 떠 있는 결정 끝 |
| 마도서 | 불꽃 문장 + 노끈 묶음 + 갈피 끈 / 녹 쇠판 + 톱니 + 걸쇠 + 사슬 열쇠 | 프리즘 + 금 모서리 + 술 / 오선 + 음표 + 눈 + 고드름 | 그을린 모서리 + 금 종 + 탄 갈피 / (영웅) | 금 틀 + 종탑 문장 + 보라 자물쇠 | 금 고리 속 떠 있는 결정 + 떠 있는 조각 |
| 채찍 | 두 색 땋은 가죽 + 노끈 끝 / 꼰 녹 철사 + 가시 + 갈고리 끝 | 바다유리 구슬 + 모래 술 / 흰 가죽 + 털 깃 + 얼음 끝 | 검은 가시 + 불씨 매듭 / 빨판 촉수 끈 | (영웅) | 결정 마디 금 끈 + 떠 있는 결정 끝 |
| 사슬낫 | 노끈 밧줄 + 강돌 추 / 안날 톱니 + 녹 사슬 + 톱니 추 | 호박 상감 + 유리 구슬 + 전갈 독침 추 / 얼음 가시 + 서리꽃 + 얼음 추 | 불씨 균열 + 향로 추 / (영웅) | 금 사슬 + 루비 종추 | 결정 날 + 금 고리 속 떠 있는 결정 추 |
| 철선 | 쇠판 + 물푸레 + 노끈 / (영웅) | 금 · 청동판 + 해 무늬 / 흰 부엉이 깃(테 밖으로) | 불탄 홈 테 + 불씨 / 보라 균열 + 공허 눈 | 금 테 + 루비 리벳 + 겉살 끝 종 둘 | 결정 판 + 테 밖 떠 있는 결정 |
| 쌍선 | 들꽃 무명 + 장밋빛 / 녹 비단 + 톱날 끝 | 신기루 띠 + 유리 구슬 / 수놓은 파란 눈송이 + 얼음 끝 | 불에 먹힌 테 + 불씨 / 물결 비늘 선 + 갈고리 | 검은 옻 · 진홍 + 루비 술 둘 | (영웅) |

### 오프라인 검수에서 고친 것
- 점 노이즈 금지가 가장 자주 걸렸다: 녹 활의 불씨 점(→ 팔마다 금 한 줄), 녹 단검 다리의 이발소 줄(→ 마디 근처에만 녹),
  철선 deep 의 텍셀 단위 균열(→ 앞뒤 면에 이어진 선 상자), 쌍선 deep 비늘(판마다 끊겨 바둑판 → 이어진 물결선 두 줄).
- 팔각(45° 돌린 상자) 머리의 넓은 면은 꼭짓점이 1.17r 튀어나와 가운데 무늬를 가린다 → 장식은 가운데에서 비켜 칠한다(종망치 mire 균열).
- 겉살 끝에 매단 장식이 부채 판 뒤에 숨지 않게: 판 더미 앞뒤(x 6.75 / 9.4)에 선을 두고, 종은 테 밖 아래에.

### 실제 클라이언트 검수 (`build/screens/weapon3d/`)
- `a/`(209장, 1280×720 GUI 2): 16 묶음 × (1인칭 4, 마네킹 3 블록 정면 · 좌 · 뒤 · 우, 10 · 25 블록, 바닥 + 액자, 인벤토리),
  아이콘 4쪽, 활 당기기(`bow_belfry` · `bow_resonant`: 초반 · 최대 당김에서 시위가 V 로 당겨지고 화살이 보임, 자기 몸 3인칭 앞 · 뒤).
  확인: 1인칭 전부 화면 오른쪽 아래 안(전설 철선 `pilgrims_breeze` 가 가장 커서 오른쪽 끝에 닿는 정도), 3인칭 · 바닥 크기가 영웅과 같은
  계열 값, 떠 있는 부품(결정 · 고리 · 두 번째 단검)이 3 블록에서 틈째로 읽힘, 철선 belfry 의 겉살 종 · 쌍선 나비 실루엣 · 낫 사슬이
  10 블록에서도 계열로 구분됨. 아이콘 118종 모두 1배에서 읽힘(쌍선 새 나비 아이콘 포함).
- 여기서 찾아 고친 것: ① 쌍선 tundra · `snowfall_duet` 의 눈송이 **구멍**이 1인칭에서 풀밭이 비쳐 초록 얼룩으로 보였다 → 구멍 대신
  파란 실로 수놓은 눈송이(아이콘도 같게). 구멍은 테가 타서 먹힌 자리(mire 철선 · 쌍선)처럼 실루엣 가장자리에만 쓴다.
  ② 종지팡이 tundra 의 썰매 방울이 손에서 상자로 보였다 → 팔각 층 3 → 5, 아래쪽 슬릿 + 소리 구멍, 작은 반짝임 하나.
- `g3/`(1920×1080 GUI 3): 아이콘 4쪽, 고친 4종 재확인, `windrunner_weapon` 당기기(GUI 2 실행에서는 앞 활 다음 입력이 씹혀 안 당겨졌다) — 전부 확인(눈송이 수 · 둥근 방울, 시위 + 화살, 자기 몸 3인칭 앞 · 뒤).
- 3인칭 쥐는 자세(주먹이 코등이를 쥠, 날의 넓은 면이 정면을 봄, `docs/feedback/weapons_hold.md`)는 아래 절에서 고쳤다.

### 3인칭 쥐는 자세 (`hero_display.THIRD_PERSON`, r7 → r9)
3인칭만 따로 고친다(1인칭 · GUI · 바닥 · 액자는 검수 끝난 `PRESETS` 값 그대로). 생성기 셋(`hero_weapons.py` · `band_weapons.py` ·
`legendary_a/b.py`)이 모두 `display_for` 를 쓰므로 표 한 곳을 고치고 다시 돌리면 모든 무기에 퍼진다.
- **아이템 공간**(바닐라 ItemInHandLayer 사슬로 측정): +X = 몸에서 바깥(오른손 기준), +Y = 앞, +Z = 팔을 따라 어깨 쪽. 주먹 중심
  `FIST = (0, -2, 1.5)` px. 마네킹 팔은 18° 앞으로 들려 있다.
- **날 계열 `("edge", elev, lean, s)`**: 모델 +Y(날)가 앞 · 위로 `elev` 도, 넓은 면(모델 ±X)은 옆을 보고 **날이 앞**을 본다(휘두르는
  방향으로 벤다). 손잡이 점(`hold`)이 주먹에 오게 옮긴다. 대검 50°(r11, 아래 절) · 검과 방패 30°(r10) · 쌍단검 25°(매듭 끈의 두 번째 단검이
  주먹 뒤 아래로) · 사슬낫 −12°(자루 앞, 갈고리가 세로 면에서 몸 쪽 안날).
- **r10 (피드백 3 "검을 조금 낮춰 들어야, 손의 각도와 맞지 않아")**: r7 의 대검 45° + 바깥 6° 기울임은 날이 주먹의 선에서 너무
  세워져 코등이가 손 앞을 가리고 손잡이 · 폼멜이 손 아래로 ~4 px 매달렸고, 정면에서 날이 수직인 팔과 어긋나게 기울었다. 30° · 기울임 0:
  손잡이가 주먹을 꿰뚫고(코등이는 주먹 앞면, 폼멜은 주먹 아래 뒤로 살짝), 세계 각 ~48°로 r5 의 창 같은 각(35° + 코등이 쥠)보다는
  여전히 높다. 정면에서 날이 팔과 나란하다. 검과 방패 35 → 30, 쌍단검 30 → 25 도 같은 이유.
- **주먹 계열 `("fist",)`**(지팡이 · 종지팡이 · 종망치 · 채찍): 검수된 회전 그대로, 손잡이 점만 주먹으로. 마도서 · 철선 · 쌍선은 면이
  디자인이라 검수된 자세 유지(주먹 중심 평면으로 돌리면 팔뚝을 자른다).
- **왼손(r9)**: ItemTransform 은 `lefthand` 항목을 왼팔 공간(+X 가 몸 **안쪽**)에서 S·T·S(S = X 거울: y/z 회전 · x 이동 부호 반전)로
  적용한다. 예전처럼 y/z 를 미리 뒤집어 쓰면 오른손 회전이 거울 없이 들어가 대검 끝이 머리 위로 엇갈리고, 종지팡이 교수대 팔 · 채찍
  곡선이 몸 쪽으로 돌았다(`hold_r8` 왼손 샷). → **왼손 = 오른손과 같은 항목**(거울 자세: 모델 Z 쪽 비대칭은 바깥, X 쪽은 안).
  비대칭이 +X 에 있는 계열(`"spin"`, 검과 방패의 방패)은 왼손에서 날을 축으로 180° 돌려 방패가 다시 바깥을 본다.
- **검과 방패 3인칭 변형**: 한 아이템이라 방패가 주먹에 붙어 엉덩이를 파고들고 옆에서 초승달로만 보였다. 3인칭 전용 모델
  `<id>_tp_r` / `<id>_tp_l`(방패 부품 = x ≥ 9 + strap/buckle 상자)을 팔뚝 쪽으로 돌리고 옮겨 **칼은 주먹, 방패는 팔뚝**에 찬다(r11 값은 아래 절)
  (`hero_display.forearm_shield`, 생성기가 자동으로 씀). 아이템 정의는 `items.py` 의 새 `context_models`(display_context 선택,
  같은 텍스처 · display 공유, 아이콘 선택이 바깥에서 우선)로 `thirdperson_righthand` / `thirdperson_lefthand` 에만 붙는다.
- 검수 기록: `build/screens/weapon3d/hold_r8/`(102장: 7 묶음 × 마네킹 3 블록 정면 · 좌 · 뒤 · 우 · ¾ 둘, 왼손 셋, 10 · 25 블록 + 자기
  몸 1인칭 · F5 앞뒤 · 휘두르기), `hold_r10/`(r10 각도: 대검 둘 · 검과 방패 · 쌍단검 묶음 + 자기 몸), `hold_r9/`(69장: 검과 방패 · 대검 · 주먹 계열 다시, 새 전설 넷의 1인칭 · 휘두르기 · 왼손 · 3/10/25 블록 · 바닥 · 액자 · 인벤토리, 자기 몸 F5). 확인: 방패가 양손 모두 팔뚝 바깥에서 앞면을 보이고 엉덩이를 파지 않음, 왼손 대검 끝이 머리 밖으로, 종지팡이 종이 바깥에 매달림, 1인칭 · 아이콘은 그대로. 채찍이 왼손 정면 샷에서 가슴을 가로지르는 것은 앞으로 뻗은 끈의 원근(옆 샷에서 앞으로 뻗음). 스크립트
  `tools/client/scripts/gen_weapon_hold.py`(`--groups`, `--detail` = 1인칭 · 왼손 · 바닥 · 액자 · 인벤토리까지, `--own`).

### r11 무기 시각 보정 (vanguard 후속: 대검 양손 · 방패 팔뚝 · 얼어붙은 맹세 · 1인칭 크기)
- **대검 3인칭 `("edge", 50, 0, 0.78)`**: 30° · 0.6 은 10 블록에서 한손검으로 읽혔다(정면에서 날이 몸 높이 막대). 무겁게 세워 든다:
  세계 각 ~68°(칼끝이 머리 바로 위, 어깨선 앞), 0.78 배(엉덩이에서 머리 위까지), 긴 양손 손잡이와 폼멜이 주먹 아래로 보인다.
  주먹 위치는 계열 손잡이 점이 아니라 **코등이 바로 밑**: `tp_hold` 가 모델의 손잡이 위(`grip_top_of` = grip/wrap/handle 상자의
  최대 y)에서 주먹 앞면까지의 거리(2 / cos(elev) / s)와 `GUARD_FIST["greatsword"] = 0.25` 를 빼 밴드마다 손잡이 길이가 달라도
  주먹이 코등이 밑에 붙는다. 한손검 · 단검은 손잡이가 주먹 하나 길이라 기존 손잡이 중심 그대로. 날 앞 · 넓은 면 옆도 그대로.
- **검과 방패 3인칭(`forearm_shield`)**: r9 는 방패 부품을 옮기기만 해 긴 축이 칼을 따라(팔에서 30° 어긋나, 아래 끝이 주먹 밑) 갔다.
  이제 방패 부품을 모델 X 축으로 팔뚝 쪽으로 돌린다(정확히는 60°, 요소 회전 한계 45° 라 45° - 팔에서 15° 어긋나지만 팔을 따라 찬 것으로
  읽힘). 끈 쪽 면이 팔뚝 바깥면(`SHIELD_FOREARM` inner 2.05 px), 팔 앞뒤 가운데(y −2), 팔 위로 5 px. 이미 돌아간 부품(rustwood 톱니,
  resonant 고리)은 45° 를 넘으면 상자 안에서 4분의 1 회전(가운데를 돌리고 y/z 크기 교환, 면 이동)으로 바꿔 남은 각만 쓴다.
- **반대 팔(왼팔) 방패는 하지 않는다**: display 변환은 쥔 팔에 붙어 다녀, 방패를 왼팔 자리로 옮기면 걷기 · 휘두르기에서 몸을 지나간다.
  보조손 표시 전용 방안(`Player#sendEquipmentChange` 로 다른 사람에게만 보조손 방패를 보이기)도 검토: 클라이언트 쪽 가짜 장비라 복제 ·
  악용은 없지만 ① 자기 F5 에서는 안 보인다(자기 인벤토리 보조손 칸에 넣으면 인벤토리가 서버와 어긋나고 HUD 보조손 칸에 뜸), ② 추적
  시작 · 장비 재전송 때마다 보는 사람별로 다시 보내야 하고 실제 장비 패킷이 덮으면 깜박인다, ③ 실제 보조손(활 · 횃불 등)을 가린다.
  얻는 것에 비해 깨지는 곳이 많아 쓰지 않았다. 팔뚝에 찬 방패가 display 로 할 수 있는 최선.
  (r13 에서 뒤집음: 칼을 든 팔에 방패가 붙은 것 자체가 검수 결함이라, 아래 r13 절의 보조손 표시 전용 방패로 바꿨다.)
- **`sword_shield_deep` 재설계**: 둥근 판 + 짧은 자루가 프라이팬으로 읽혔다 → 겹친 공허강 비늘의 키 큰 **아몬드 방패**(높이 17, 최대 폭
  9.5 가 위 40%, 아래 끝이 길게 빠짐), 눈꺼풀 달린 보라 눈은 칼에 가리지 않게 위쪽으로, 끈 둘. 아이콘도 새로 그림(`sprites/item/weapon3d/icon/sword_shield_deep.yml`,
  `items/weapons_a.yml` 이 이 아이콘을 가리킴).
- **`frozen_vow`(얼어붙은 맹세) 재설계**: 같은 높이로 좌우 대칭인 수정 다섯이 가시 검으로 읽혔다. 설원에 꽂아 둔 검: 한쪽 날(−Z)
  코등이 쪽에 **울퉁불퉁한 얼음 껍질**(겹친 덩어리 10 + 기운 덩어리 2, 날 3분의 1 높이까지 가늘어짐)과 거기서 비어져 나온 뭉툭한
  조각 둘, 반대 날에는 서리 조금(덩어리 2 + 작은 조각 1). 넓은 면에는 코등이에서 올라오는 **서리 선**(얼음 쪽이 가장 높고 혀 모양
  몇 개), **코등이 위 눈 더미**(얼음 쪽 끝이 가장 두껍고 반대로 얇아짐), 코등이 끝 얼음 덩이도 좌우 크기가 다르다. 파란 홈 · 고드름 ·
  폼멜 봉인 수정은 유지. 아이콘(`weapons_a.py` `ic_frozen_vow`)도 가시 대신 밝은 날 쪽 얼음 껍질 · 날 뿌리 서리 · 왼쪽 코등이 눈.
- **1인칭 크기 규칙(`PRESETS` fp)**: 손 점이 화면 (0.82 W, 0.90–0.96 H) 근처, 긴 무기 끝은 0.42–0.47 H, 짧은 무기는 0.55–0.6 H 까지.
  철선이 화면 4분의 1을 덮고 손잡이가 화면 밖으로 나가던 것을 0.3 → 0.24(이동 y 2.9), 쌍선 0.3 → 0.25, 채찍 0.28(y 2.75),
  사슬낫 0.4(y 3.5), 대검 0.29(y 2.25), 검과 방패 0.34(y 2.5), 종망치 0.28(y 2.0), 지팡이 · 종지팡이 0.34(y 2.25)로 맞췄다.
  1인칭 왼손 항목은 그대로(클라이언트가 ry/rz 를 뒤집어 설계한 −X 면이 카메라를 봄).
- 검수 기록(실제 26.4 클라이언트, 1280×720 GUI 2): `build/screens/followup/vanguard/art/r11/`(229장: 대검 세 묶음 · 검과 방패 두 묶음
  (`sword_shield_deep` 포함) · 쌍단검 · 사슬낫 · 주먹 · 면 계열 마네킹 3 블록 정면 · 좌 · 뒤 · 우 · ¾ 둘 · 왼손 셋 · 10 · 25 블록, 대검 둘 ·
  검과 방패 · 사슬낫 · 주먹 · 면 묶음의 1인칭 오른손 · 휘두르기 · 왼손, 바닥 · 액자 · 인벤토리), `r11_own/`(자기 몸 1인칭 · F5 앞뒤 ·
  휘두르기 8종, W 를 누른 채 걷기 앞 · 뒤 대검 · `frozen_vow` · 방패 둘). 미리보기 `build/previews/followup/vanguard/art/`
  (`frozen_vow.png`, `sword_shield_deep.png`, 계열 시트, 1인칭 비교 `fp_consistency_r11.png`, 걷기 `walk_r11.png`). 확인: 대검이 10 블록
  정면에서 엉덩이부터 머리 위까지 서고 옆에서 코등이 밑 주먹 · 긴 손잡이 · 폼멜이 보임, 날 앞 · 넓은 면 옆 유지, 방패가 양손 모두
  팔뚝 바깥을 따라 서서 서기 · 걷기 · 휘두르기에서 몸을 파지 않음, 1인칭 손 점이 모든 계열에서 화면 오른쪽 아래 같은 자리이고 철선
  손잡이 끝이 화면 안, `frozen_vow` 얼음이 한쪽 코등이 쪽에 몰려 보이고 아이콘과 같음, 새 아몬드 방패 아이콘이 모델과 같음.
  남은 것: 정면 3 블록 샷의 바깥쪽 마네킹은 원근 때문에 날의 넓은 면이 비스듬히 보인다(r10 과 같음, 가운데 마네킹은 모서리).

### r12 무기 시각 보정 (vanguard 후속 fix1: 칼 기울기 · 방패 앞면 · 심연 방패 · 얼어붙은 맹세)
- 사용자 피드백 4(`docs/feedback/weapons_hold.md`: 검을 거의 수직으로 세워 잡음)를 따른다. r11 대검 `("edge", 50, …)` 는 칼끝이 머리
  위로 서서 이 피드백에 걸렸다. **대검 `("edge", -28, 0, 0.74)`**: 세계 각 약 −10°, 칼끝이 앞으로 뻗고 수평보다 조금 아래(무거운 칼을
  내려 든 자세). **검과 방패 `("edge", 15, 0, 0.6, "spin")`**: 세계 각 약 33°(수직에서 57° 앞으로). 쌍단검 25 → 20. 날 앞 · 넓은 면 옆은 유지.
- **팔뚝 방패 앞면(`SHIELD_FOREARM` face 45°)**: r11 방패는 앞면이 팔 바깥만 봐 정면 · 뒤에서 1 px 선이었고 10 블록 · 걷기에서 사라졌다.
  방패 판을 모델 X 축으로 정확한 4분의 1 회전(상자 좌표와 면을 함께 옮김)한 뒤 요소 회전 하나(±45°)를 주는 조합 중, 앞면이 바깥-앞
  45° · 위쪽이 팔뚝 위를 보는 것에 가장 가까운 것을 손마다 찾는다(`_shield_pose`, 두 손 모두 q=±90 · z 축 44°, 앞면 법선 바깥 0.72 ·
  앞 0.67). 크기 1.12 배, 팔 상자 안에 들어가는 텍셀 없음. 정면에서 앞면, 뒤에서 끈 쪽 면이 보인다. 35° 는 키 큰 심연 아몬드 방패가 정면에서 가늘었다.
- **`sword_shield_deep` 낮 가독성**: 먹색 비늘이 낮에 솔방울로 읽혔다 → 비늘을 보라(`vio.2`/`vio.1`, 이음매 `ink.1`), 긴 축을 따라 보라 능선,
  눈을 두 배로 키우고 눈동자를 거의 꽉 채운 밝은 보라(`vio.4`/`vio.3`) + 한 텍셀 세로 동공 + 반사광, 테두리만 어둡게. 밤에는 눈이 빛난다.
- **`frozen_vow` 얼음 범위**: 얼음이 코등이 근처 한쪽 끝에만 있어 `greatsword_tundra` 와 구별되지 않았다 → 서리 선을 날 3분의 2까지 올리고
  그 위로 고사리 모양 서리 획, 얼음 덩어리를 앞날을 따라 y≈22 까지, 반대 날에도 작은 서리, 등줄기 발광 9(밤에 청록 줄).
- 검수 기록: `build/screens/followup/vanguard/fix1/art/`(133장: 마네킹 정면 · 좌 · 뒤 · 우 · ¾ 둘 · 10 블록 · 근접, 왼손, 밤, 자기 몸
  1인칭 · F5 · 걷기 · 휘두르기), `fix1/play/a2_*`(face 45° 와 새 눈 다시 확인). 1인칭은 바꾸지 않았다.

### r13 무기 시각 보정 (vanguard 후속 fix2: 왼팔 방패 · 무거운 대검 · 들판 쌍단검)
- **검과 방패 = 오른손 칼 + 왼팔 방패**: 한 아이템 모델을 쪼갠다. `<id>_blade`(칼만, 손 4 문맥 `context_models`)와
  `<id>_offhand`(방패만, 아이템 정의 `weapon/<id>_offhand`). 팔뚝 방패(`forearm_shield`, `SHIELD_FOREARM`, `_tp_r/_tp_l`)는 지웠다.
  방패는 플러그인 `OffhandShieldDisplay` 가 보는 사람마다 장비 패킷으로 **보조손**에 보여 준다(규칙 · 악용 방지는 `docs/modules/item.md`
  §2 장비). 실제 보조손이 비어 있을 때만이라 활 · 횃불 등 진짜 보조손 물건이 항상 이긴다. 바닐라가 보조손 물건을 든 왼팔을
  ITEM 자세로 들어 주므로 방패가 걷기 · 휘두르기에서 왼팔과 함께 움직이고 몸을 지나가지 않는다.
- **보조손 방패 변환**(`hero_display.offhand_shield`, `OFFHAND_SHIELD`): 방패 판 앞면(모델 +X)이 팔 바깥-앞 45°(`face`), 위쪽이
  팔 위, 끈 쪽 면이 팔뚝 바깥-앞 모서리(`ARM_EDGE` (2, 0))에서 0.15 px 떨어져 닿고, 판 가운데가 주먹 위 4 px(`z`), 크기 0.72.
  오른손 · 왼손 항목은 바닐라 왼손 거울(S·T·S)을 따져 따로 계산한다(크리에이티브 등 오른손에 쥘 때도 바깥을 봄). 1인칭은 화면 왼쪽
  아래에 앞면이 안쪽 28° 로 돌아간 방패(0.4 배), 인벤토리 보조손 칸 · 액자 · 바닥은 정면 방패.
- **대검 무게**: 바닐라에는 양손 근접 팔 자세가 없어(보조손에 아무것도 없으면 왼팔은 늘어짐, 활 · 쇠뇌 자세는 조준 자세) 양손 쥠은
  못 한다. 대신 칼끝을 더 내려 무겁게 든다: `("edge", -42, 0, 0.74)`(세계 각 약 −24°, r12 −10°). 주먹은 손잡이, 날은 앞, 넓은 면은 옆,
  칼날은 서지 않음(`docs/feedback/weapons_hold.md` 1–4 유지).
- **`daggers_fields` 1인칭**: 칼날이 6 계단으로 좁아져 계단 끝이 톱니처럼 읽혔다 → 10 계단 + 뿌리를 조금 넓혀(`ze = 6.3 + 2.5·k^2.2`)
  매끈한 잎날. 1인칭에서 평면이 보인다.
- 검수 기록: `build/screens/followup/vanguard/fix2/`(아래 검수 절차 참고: 마네킹 8종 · 다른 플레이어(봇) 시점의 실제 패킷 ·
  자기 몸 1인칭 · F5 · 인벤토리 · 크리에이티브 · 대검 · 쌍단검).

### r14 무기 쥐는 자세 전수 재점검 (사용자 피드백 6: 사슬낫 등 이상하게 들고 있음)
- 검수: 계열 대표 13종 + 전설 3종(`mire_reaper`·`dune_thunder`·`pilgrims_breeze`)을 1인칭, 마네킹 2.8블록
  정면/옆/반대옆, 자기 몸 F5 앞뒤로 실촬영(`build/screens/weapon_hold_reaudit_before/` 70장). 후보 각도는
  모델 상자를 정면/옆/1인칭으로 투영하는 오프라인 시뮬레이션으로 먼저 고르고 클라이언트로 확인했다
  (`weapon_hold_reaudit_after/` 70장 + 마도서·부채·활 당기기 재확인 `weapon_hold_reaudit_after2/` 20장).
- **사슬낫** `("edge", 24, 10, 0.66, 40)` + `TP_HOLD_Y -2`: 옛 값(elev 8, spin 없음)은 자루가 정면을 향해
  단축되고 갈고리 평면(YZ)이 옆면이라 정면에서 거의 안 보였고, 옆에서는 갈고리가 팔뚝 위에 얹혔으며
  주먹이 자루 한가운데였다. 자루 축 spin 40°(새 `edge` 5번째 값)로 갈고리 평면을 바깥쪽으로 열어 정면에서
  호가 읽히고, 주먹은 자루 끝쪽, 사슬·추는 다리 옆으로 늘어진다. 1인칭도 같은 세계 방향(42°·lean 10·spin 40,
  회전 (−41.218, 47.044, −9.818), 0.3배) — 옛 1인칭은 사슬·추가 화면 밖이었다.
- **채찍** `("edge", 15, 12, 0.56, 25)`: 코드의 lean 18·0.64가 모델에 재생성되지 않아(0.6·lean 없음) 지팡이처럼
  땅에 끌렸다. spin 25°로 끈 곡선이 정면에서 읽히고 0.56배로 끝이 땅에서 떨어진다. 자루 세계각 33° 유지
  (`band_c.THONG` 수직 설계). 1인칭도 같은 방향 0.24배 — 옛 값은 손잡이 조각만 보였다.
- **검류 각도 상향, lean 축소**: 대검 elev 12→20(세계각 38)·lean 6→4, 검과 방패 15→26(44°)·lean 14→8,
  쌍단검 20→30(48°)·lean 16→8. 낮은 각도는 정면에서 엉덩이 높이 실선, 옆에서 창처럼 뻗었다. 날 모서리
  정면·넓은 면 옆, 수직 금지, 처짐 금지는 유지. 1인칭 회전도 같은 세계각/lean으로 다시 계산했고
  쌍단검 1인칭은 0.6→0.5배(코등이가 곡괭이처럼 보였다).
- **활**: 바닐라 3인칭 이동값이 손잡이를 주먹보다 3.8px 아래에 매달아 허리 높이에서 활이 손 아래에 있었다
  → `bow_display`가 손잡이를 `FIST`에 앉힌다(당기기 자세에서도 주먹 중심이 맞다, 실촬영 확인). 1인칭은
  0.42→0.38배, 오른쪽 가장자리에서 안쪽으로 이동.
- **마도서·철선·쌍선** `("fist", tilt, forward)` + 부채 `TP_HOLD_Y`(철선 −3, 쌍선 −4): 옛 이동값은 책이
  윗모서리로 주먹 아래 매달리고 부채는 사북을 쥐어 손잡이가 허벅지를 따라 늘어졌다. 손잡이를 주먹에
  앉히되 판 위를 앞으로 기울이고(마도서 18°·부채 28°) 조금 앞으로 내밀어 팔뚝 뒤에 숨지 않게 했다.
  쌍선 1인칭은 yaw 70°로 두 장이 겹쳐 한 장으로 보이지 않게 했다.
- **지팡이·종지팡이·종망치**: 3인칭 기울기 45°→40°(세계각 58°), 종망치 35°→30°(48°)로 수직에서 더 눕혔다.
- 생성기 넷(`hero_weapons`·`band_weapons`·`legendary_a`·`legendary_b`)을 모두 다시 돌려 전 밴드·전설 모델에
  반영했다. 팩 `build.py --strict` 경고 0.

### 아트 디렉터 검수 (weapon3d critique, r8)
- **전설 재설계**(`band_c.py`): `dune_thunder` — 모래 땋은 끈이 45% 지점 그을린 고리에서 **발광 번개 유리(풀구라이트) 끈**으로 바뀌고,
  양쪽으로 번갈아 갈라지는 두 획 가시 + 세 갈래 유리 번개 끝, 놋쇠 손잡이에 번개 유리 상감. 그림자를 `lightning.0` 으로 둬 불(주황)로
  읽히지 않게. `breaking_note` — 흰 금 **종 파편** 마디(두께 교대, 끝으로 갈수록 넓어지는 틈) 사이로 발광 청록 실이 보이고 마지막 셋은
  실 없이 떠 흩어진다, 금 간 종 폼멜(청록 균열) + 갈라진 종 입술 끝. `pilgrims_breeze` — 접힌 판 위로 이어 그린 **풀밭**(풀잎 17 ·
  꽃 6), 살 다섯이 테 밖으로 줄기 + 씨앗 머리로 뻗고 홀씨 셋이 바람에 날림, 초록 리본 둘 유지. 아이콘도 새 실루엣으로 다시 그림
  (`sprites/item/weapon3d/icon/pilgrims_breeze.yml`).
- **색 일치**(`band_b.py`): `bellstaff_tundra` 썰매 방울이 회색 서리강철이라 검수된 얼음 파랑 아이콘과 달랐다 → `ICEBELL` 램프.
- 결함이 아니라고 판단한 것: `pilgrims_breeze` 1인칭은 다른 철선과 같은 변환 · 크기(화면 끝에 닿지 않음), 쌍단검 아이콘의 X 자
  교차(계열 관례), GUI 2 인벤토리 쪽의 툴팁(하네스 커서 위치).

## 몬스터 비주얼 배치 (mob-visuals, 구현 완료)

범위: `docs/modules/mob.md` §9 — 몬스터 장비·투사체 아이템 모델 `resona:mob/*` 19종(+ 유리 활 당김 3단)과 이름표 배지 글리프 5종.
공격 범위 예고는 그림(`tools/pack/art/omen_fx.py` → `fx/slash/omen_*`, `mob/ability/Omens.java`; 입자 `Telegraphs.java` 는 예산 초과 때의 대체), 체력 틀·채움(`hud.mob.*`)과 보스 바(§8, §13 `hud.boss.*`)는 이미 완료,
접사는 이름표에 색 글자로만 표시되어(`Nameplates.affixLine`) 아이콘을 참조하지 않는다.

| 위치 | 내용 |
|---|---|
| `tools/pack/art/mob_visuals.py` | 공통(4-이웃 `ink.1` 자동 외곽선, `*`/`_`, `noline`, 쓰기, 검수 시트). 실행하면 `resourcepack/sprites/item/mob/*.yml`, `resourcepack/sprites/icon/mob/*.yml`, `items/mob.yml`, `glyphs/icons_mob.yml` 을 다시 쓴다. `--preview` 는 시트만 |
| `tools/pack/art/mob_visuals_items.py` | 손으로 찍은 16행 무기 그림, 유리 활 프레임(당김 상태는 시위 꼭짓점 + 화살을 코드로 얹음), 투사체(번개·프리즘·서리는 대칭 생성, 불·공허는 손 그림) |
| `tools/pack/art/mob_visuals_glyphs.py` | 배지 8×8 / 9×8 (외곽선까지 손으로 찍음, 글꼴 `resona:icons`, ascent 7) |
| `resourcepack/build/previews/mob/` | `weapons_a/b.png`, `glass_bow.png`, `projectiles.png`(×8 + 슬롯 ×1·×2·×3), `projectiles_world.png`(하늘·풀·눈·밤 위 0.6배 빌보드 근사), `inventory_x1/x2.png`, `badges.png`, `nameplates_x1/x3.png`(실제 `hud.mob.frame_*` 위 이름표 목업) |
| `tools/client/scripts/gen_mob_visuals.py` | 실제 클라이언트 검수 `mob_visuals_g{2,3}.yml`: 인벤토리·툴팁·1/3인칭·바닥·액자 → 콘텐츠와 같은 운반체·갑옷·염색·크기의 NoAI 진열 → 떠 있는 투사체 디스플레이 + 배지 판 → 지역별 `/rpgmob spawn` 실전(서바이벌 전환으로 무기 들기·구체 발사·실제 이름표). 결과 `resourcepack/build/screens/mob_visuals/g<S>/`. **`--deploy-plugin` 필수** — `PackModels` 는 플러그인 jar 에 묶인 팩에 모델이 있어야 `item_model` 을 붙인다(없으면 운반체 바닐라 아이템) |

### 지역 재료 언어 (무기 배치 표와 같은 어휘 — 몬스터 장비가 플레이어 장비와 같은 세계의 물건으로 읽히게)
| 지역 | 몬스터 장비 |
|---|---|
| 들판(도적) | 정직한 쇠·물푸레·싸구려 천·청동: `bandit_dagger` 끝이 위로 휜 짧은 단검(등에 녹 얼룩 한 덩이, 청동 가드, 천 감은 손잡이) · `bandit_cleaver` 긴 자루 위 고기칼 슬래브(날에 이 빠진 홈, 등에서 흘러내린 녹) · `bran_cleaver` 45° 넓은 두 손 식칼(연마한 밝은 날 + 두 톤 면 + 두꺼운 어두운 등, 사각 끝 + 매다는 구멍, 검은 받침쇠 + 금 리벳 한 쌍, 받침쇠 아래 붉은 천 매듭 + 꼬리 하나) · `thrown_knife` 잎날 + 천 손잡이 + 고리 폼멜 |
| 녹슨 숲 | `rust_greataxe` 두 손 벌목 도끼: 자루와 직각인 긴 곧은 윗날 + 자루에서 홈으로 떨어진 깊은 턱수염(둥근 덩어리로 읽히지 않게), 부식 철(`steel.1/0`) 면에 눈(eye)에서 번지는 주황 녹(`rust`), 2톤 강철 연마 날이 톱니(x 2/3 교대), 청동 띠 |
| 유리 사구 | `glass_bow` 바다유리(`frost`) 리커브 + 흰 반짝임 + 놋쇠 손잡이 + 크림 시위. 당김 3단은 바닐라 활 프레임(시위 꼭짓점이 오른쪽 아래로, 화살 x = y, 촉 왼쪽 위) |
| 침묵의 설원 | 차가운 강철 + 서리: `hushed_blade` **가는 2 px 날**(어두운 강철, 빛 받는 날에만 서리가 끊겨 번짐)·짧은 일자 가드·남색 손잡이·서리 폼멜 · `hushed_greatsword` **넓은 4 px 날**(얼음 테 → 밝은 강철 → 하늘색 서리 홈 → 강철 → 그림자) + 긴 가드 중앙 서리 종 상감 + 두 손 손잡이 — 같은 재료, 두 배의 질량(실루엣으로 구분) · `orvin_blade` 어두운 왕의 강철, 등에서 자라는 얼음 결정 셋, 금 왕관 가드 + 얼음 보석, 보라 손잡이 |
| 잿빛 늪 | 그을음(`ash`) + 불씨: `bell_clapper` 그을린 곤봉 끝에 쇠띠로 박은 6 px 배 모양 종추(좌상단 빛 → 우하단 그을음, 위에 매달던 고리, 대각 불씨 균열), 노끈 손잡이 · `ash_harpoon` 잿빛 긴 자루 + 미늘 두 개 작살촉 + 노끈 묶음과 늘어진 고리 |
| 무너진 종탑(침묵교단) | 검은 쇠 + 새김 금: `hush_axe` 자루와 직각인 곧은 윗날 + 홈으로 떨어진 턱수염의 검은 쇠 날(빛 쪽 연마 강철), 눈 자리의 금 종 상감(꼭지·몸·입), 뒤 가시, 가는 검은 자루 + 금 고리 · `executioner_axe` 자루 위쪽을 등으로 삼는 커다란 D자 반달 날(빛 쪽 연마 테, 검은 쇠 면, 잉크 등판 + 금 리벳 둘) + 날 아래 검은 천 매듭과 꼬리 둘(자루는 짙은 나무 — 검은 자루면 천과 뭉친다) · `hush_halberd` 금 고리 둘 + 금 물미의 검은 장대, 강철 끝 가시, 어두운 목으로 소켓에 붙은 벌어진 도끼날, 뒤 갈고리에 고리 하나로 매단 작은 금 종 |

### 투사체 (ItemDisplay 0.6배, CENTER 빌보드, 밝기 15 — `Projectiles.display`)
외곽선 없음(빛나는 물체), 원소마다 **실루엣이 다르다**: 번개 = 작은 흰 심 → 진한 노랑 플라스마 + 오른쪽 아래 짙은 금 초승달(구체감) + 그림자 쪽이 짙은 금으로 가라앉는 반투명 가장자리(단단한 테가 없어 동전으로 읽히지 않는다) + 네 방향 지그재그 번개(각각 이어진 한 줄, 꺾인 곳에 짙은 금 1 px), 프리즘 = 정면에서 본 팔면체(하늘 2면 / 보라 2면, 흰 능선),
서리 = 8갈래 눈결정(직교 팔 끝 V 가지), 불 = 위로 혀를 내미는 불덩이(흰 노랑 심 → 주황 → 검붉은 밑), 공허 = 좌상단이 밝은 보라 껍질 속 그림자 쪽으로 가라앉은 검은 심 + 심에서 테까지 라벤더 균열 하나 + 반투명 후광 한 겹(흩뿌린 점 없음).
`thrown_knife` 는 같은 0.6배 빌보드라 대각 하나로 1배에서도 칼로 읽히게 했다.

### 이름표 배지 (`icon.mob.*`, 8–9×8, ascent 7 — "Lv." 앞 대문자 자리)
| 글리프 | 그림 |
|---|---|
| `rank_elite` | 금 테 히터 방패 + 어두운 바탕 + 주황 보석 하나(`hud.mob.frame_elite` 와 같은 금·주황) |
| `rank_champion` | 같은 방패를 모서리에서 모서리로 가로지르는 두 칼날(끝은 테 위, 발치의 주황 보석 폼멜 둘) — 정예와 실루엣은 같고 내용으로 한 단계 위 |
| `rank_boss` | 세 꼭지 금 왕관 + 보라 띠 + 보라 보석(`frame_rare` 와 같은 보라) |
| `rank_world_boss` | 금 간 금 종(무너진 종탑) + 검붉은(`hp.0`) 테두리 — 테두리를 외곽선 자리에 둬 어떤 배경에서도 읽히면서 붉게 보인다 |
| `enraged` | 붉은 뿔 해골 + 밝은 주황 눈. 콘텐츠 `icon:` 으로만 쓰인다(현재 지정한 몬스터 없음) |

### 바닐라 몸체 제약 (검수에서 확인할 것)
- 약탈자·변명자(vindicator)는 **공격 상태일 때만** 손의 무기를 그린다(평상시 팔짱). 들판 도적·두목·브란·교단 광신자의 무기는 교전 중에만 보인다 —
  검수 스크립트는 실전 단계에서 서바이벌로 바꿔 어그로를 끈 뒤 찍는다.
- 몸체 크기(`scale`)가 장비도 함께 키운다(오르빈 1.9배). 16×16 평면 아이템이 바닐라 몹 장비와 같은 텍셀 밀도라 크기가 커져도 갑옷과 어울린다.
- 장비 없는 몸체(쥐·골렘·거미·늑대 등 49종 중 대부분)는 바닐라 텍스처 그대로다. 지역별 외형 차이를 더 내려면 콘텐츠 `equipment.head`
  에 `{material, model}` 로 머리 장식 모델을 지정해야 한다(콘텐츠·플러그인 쪽 작업 — 아래 "남은 일").

검수: `python3 tools/pack/art/mob_visuals.py` → `python3 tools/pack/build.py --strict` → (플러그인 jar 재빌드: `gradlew shadowJar`) →
`python3 tools/client/scripts/gen_mob_visuals.py` → `sed "s/ResonaMVQA/ResonaMV$RANDOM/" tools/client/scripts/mob_visuals_g2.yml > /tmp/mv.yml` →
`python3 tools/client/session.py --script /tmp/mv.yml --deploy-plugin`.
실전 단계의 몬스터 레벨은 일부러 낮췄다(QA 캐릭터는 1레벨 — 지역 레벨 그대로 종탑 무리를 부르면 어그로 창 안에 죽어 뒤 단계가 사망 화면만 찍힌다).
레벨은 이름표 숫자만 바꾸고 외형은 같다. NoAI 진열의 익사체(늪 사냥꾼)는 낮 하늘 아래 불이 붙는다 — 바닐라 언데드 연소이며 실제 콘텐츠 몬스터와는 무관.

### 아트 디렉터 검수 (mob-visuals critique)
이름 대조: 플러그인이 참조하는 `resona:mob/*` 19종(콘텐츠 `model:`·`attack.model`·`projectile_volley.model`), `icon.mob.*` 5종,
`hud.mob.*`·`hud.boss.*` 가 모두 `build/manifest.json` 에 있다(빠진 이름 0, 실제 클라이언트에서 마젠타 0). 공격 범위 예고는 `fx/slash/omen_*`, 접사는 글자만.

고친 것 (x12 시트 + 실제 클라이언트 `build/screens/mob_visuals/g2·g3/`):
- `rust_greataxe` — 볼 전체를 `rust.2/3` 로 칠해 **닭다리·막대사탕**으로 읽혔다. 곧은 윗날 + 홈으로 떨어진 턱수염 실루엣으로 다시 그리고 면은 부식 철 + 눈에서 번지는 녹으로.
- `hush_axe` — 타원 머리 한가운데 금 덩이라 **탁구채·둥근 방패**로 읽혔다. 벌목 도끼와 같은 도끼 문법(곧은 윗날·턱수염)에 작은 날, 금 종은 눈 자리로.
- `bell_clapper` — 가는 막대 위 5 px 타원이 좀비 손에서 **라켓**으로 읽혔다. 6 px 배 모양 추(빛 → 그을음 구체감) + 쇠띠 + 대각 불씨 균열.
- `orb_lightning` — 넓은 흰·옅은 노랑 심이 낮 하늘에서 바랬다(실제 화면에서 창백한 해). 심을 줄이고 노랑을 진하게, 그림자 쪽 가장자리를 짙은 금으로.
- `icon.mob.rank_champion` — 4×3 칸 안의 2 px 교차가 **가면·얼굴**로 읽혔다. 방패를 모서리에서 모서리로 가로지르는 5 px 대각 둘 + 주황 폼멜 둘.
- 검수 스크립트 실전 단계 — 근접 몹이 카메라까지 달려와 `aggro` 컷이 얼굴 한 장으로 찼고 이름표가 겹쳤다. 카메라 4.5블록 앞 투명 방벽(barrier) + 몹 간격 3블록,
  지역 7곳 모두(들판·녹슨 숲·사구·설원·늪·심연·종탑 + 시전자·등급) 생성하도록 넓혔다.

남은 것(팩 밖 — 콘텐츠/플러그인 몫): 장비 모델이 있는 몸체는 71종 중 14종뿐이다. 나머지는 바닐라 몸체 + 가죽 염색이라 같은 몸체(좀비 = 허수아비·벌목꾼·
사구 구울·순례자·종지기·광부, 철 골렘 = 녹슨 골렘·고철 거인·적막의 전령, 소환사 = 이세라·심연 사제·대주교)가 지역을 넘어 비슷해 보인다. 바닐라 엔티티 텍스처를
팩에서 바꾸면 모든 지역의 같은 몸체가 한꺼번에 바뀌므로 해법이 아니다. 지역 구분을 더 내려면 콘텐츠 `equipment.head` / `main_hand` 에 지역 모델
(예: `mob/rust_cog_helm`, `mob/sand_wrap_hood`, `mob/frost_pilgrim_hood`, `mob/soot_bell_hood`, `mob/miner_lamp_helm`)을 지정하고 아트가 그 이름으로 그린다.

### 원본 몬스터 몸체 — 공용 도구와 규칙 (mob_bodies 배치 1, 전체 계획 `docs/modules/mob_bodies.md`)
> 2026-12-24부터 몸체 생성기는 `resourcepack/mob_src/` 에 조각만 쓴다. 출하 모델은 `mob_finish.py` 가 만든다(`docs/modules/mob_remake.md` §9).

| 위치 | 내용 |
|---|---|
| `tools/pack/art/mob_bodies_common.py` | `Body`(3D 리그 부품·3D 머리·손, `cosmetic_models.Creature` 문법: 발 y=0, 앞 −Z, x 중심 8), `Shell`(64×32 장비 층 `humanoid`·`humanoid_leggings`·`wings`·`wolf_body`), 쓰기(`write_bodies`·`write_shells`), 미리보기(`body_sheet`·`humanoid_sheet`·`wolf_sheet`). 배치 생성기는 import 만 한다 |
| `tools/pack/art/mob_bodies_legacy.py` | 지역 리메이크(`mob_remake_<region>.py`, `docs/modules/mob_remake.md`)가 그대로 둔 옛 리그 5가족만 남은 생성기: 메아리 쥐(+흰), 프리즘 전갈(+황혼)·프리즘 여왕, 모래 굴착충, 종불씨(+차가운)·종불씨 조각(+차가운). 출력 `models/mob_body/*`·`textures/item/mob_body/*`·`items/mob_bodies_legacy.yml`, 미리보기 `resourcepack/build/previews/mob_bodies/legacy/`. 옛 배치 1–4·custom·swap·weapons 생성기와 그 장비 껍질·손 모델·목 부품은 2026-12-20 다듬기에서 지웠다(`mob_remake.md` §7) |

- **피격 틴트.** 숨긴 몸(R)은 바닐라 붉은 피격 색이 없다. `Body` 는 모든 면에 `tintindex 0`, 아이템 선언에 `custom_model_data` 색 틴트(기본 흰색)를 붙이고, 리그가 10틱 동안(바닐라 피격 색과 같은 길이) `0xFF7070` 을 준다. 그래서 리그 부품 텍스처는 흰 틴트 = 원래 색으로 칠한다(따로 밝게 보정하지 않는다).
- **방향.** 아이템 디스플레이는 모델을 180° 돌려 그린다: 모델 −Z = 몸 앞, 모델 **+X = 몸 오른쪽**. 비대칭(오른팔·왼뿔)은 이 기준으로 놓는다.
- **크기.** 리그 몸은 게임 속 최종 크기로 그린다(16단위 = 1블록, 바닐라 몹과 같은 텍셀 밀도). 콘텐츠 부품 `scale` = 1 / 콘텐츠 `scale`, `at` 높이 = (8 − 발 y) × scale / 16. 변종(09)은 원본과 같은 `scale` 을 써서 콘텐츠 크기 차이만큼 커진다. 좌표 범위(−16..32)를 넘는 큰 몸(거상)은 발을 y = −8 에 둔다.
- **머리 따라 도는 부품.** 바닐라 머리 위 부품(뿔·관)은 `neck: [오른쪽, 높이, 앞]` 을 준다 — 기반의 머리 yaw·pitch 로 그 점을 돌아간다(숫양 뿔: 염소 머리 축 `[0, 0.625, 0]`).
- **반투명 몸.** 점액처럼 속이 비치는 몸은 팔레트 알파(`rust.3@140`)로 껍질을 칠하고 불투명 심을 안에 둔다(아이템은 반투명 시트로 그려진다).
- **기반 단위로 그리기(배치 2).** 변종과 모양을 나누는 몸(전갈·유리 망령·회오리)은 바닐라 크기 1 기준으로 그리고 부품 `scale` 1.0 을 준다 — 리그가 콘텐츠 `scale` 을 곱한다. 좌표 범위 안에서 텍셀을 늘리고 싶은 큰 정예는 같은 그림을 `Scaled(k, zc)` 로 키워 그린 뒤 `scale` = k / 콘텐츠 크기(전갈 여왕 1.3 / 2.1)와 `at.z`(몸 중심을 히트박스 중심에)로 맞춘다.
- **유리 몸.** 유리 망령·눈보라 망령 날개는 팔레트 알파 175–215(`frost.1@175`, `parch.5@205`)로 칠한다. 한 모델 안 반투명 면끼리는 정렬되지 않으므로 겹치는 유리 상자를 피하고, 얼굴 속 그림자 같은 "안쪽" 그림은 겉면 텍셀에 직접 칠한다.
- **도는 부품.** 고리·궤도 조각은 모델 중심 (8, 8, 8) 을 축으로 그려 `spin` 을 준다(회오리 고리 셋은 방향과 속도를 달리하고 두 칸씩 비워 도는 게 보이게). 궤도 조각은 중심에서 13단위 떨어뜨려 둔다.
- **약탈자 계열 H+P.** 소환사는 장비 층을 그리지 않으므로(§4.5) 이세라는 3D 머리(`Body(kind="head")`, 일리저 머리 10칸: 모델 y 4..14) + 손(시전 중에만) + 보이는 몸 위 부품(`hide_base: false`: 치마·등 부채)으로 입힌다.
- **마녀 P(배치 3).** 마녀는 장비 층·머리 아이템을 안 그리고 손 아이템은 팔짱 속에 그린다 → 몸 전부를 부품으로 입힌다. 마녀 몸은 주민 모델 × 0.9375(일리저와 같은 비례)라 배치 4 로브 재단이 맞고, 바닐라 모자는 `neck` 머리 부품(`neck` [0, 1.40625, 0])으로 덮는다. 모자 끝(텍셀 y 44.5)이 모델 범위를 넘으므로 머리 부품은 텍셀 y − 18 로 내려 그리고 `at` y 1.5234375 를 준다. 덮개는 챙보다 한 텍셀 넓게(머리 회전 지연 여유). 들고 있는 물건(사발·국자)은 드레스 부품에 넣는다.
- **보스 실루엣(배치 4).** 보스는 같은 지역 일반 몹과 겹치지 않는 큰 덩어리 하나를 몸 바깥으로 낸다: 세르반 = 등 뒤 장미창 원판, 적막의 전령 = 어깨 뒤 가로 멍에(몸 폭 1.5배) + 끊긴 쇠사슬 + 몸 둘레를 도는 종 파편 5(`spin` 24, 반지름 19.5–21 단위). 발광 강조색은 하나(전령 = 보라: 종 속 빛·균열·눈·파편 단면). `spin` 은 세로축 회전뿐이라 등 뒤 원판(장미창)을 바퀴처럼 돌릴 수는 없다 — 돌리면 몸을 쓸고 지나간다.
- **숨긴 몸의 바닐라 눈(배치 1).** 바닐라 `EyesLayer` 는 투명한 거미·팬텀·엔더맨에도 빛나는 눈을 그린다(톱니 거미 위 붉은 눈 블록, 들판 매 아래 초록 네모로 실제 클라이언트에서 확인). 콘텐츠의 거미·팬텀·엔더맨 15종이 모두 R 리그이고 RPG 월드는 바닐라 적 자연 생성을 막으므로, `resourcepack/src/assets/minecraft/textures/entity/{spider/spider_eyes,phantom/phantom_eyes,enderman/enderman_eyes}.png` 를 완전 투명으로 덮었다. 눈은 리그 모델에 직접 칠한다. `breeze_eyes`(배치 2 회오리)는 건드리지 않았다(미확인).
- **큰 점액의 승객 높이(배치 1).** 26.4 클라이언트는 큰 슬라임(크기 3: 서버 기준 승객 높이 1.51블록)의 승객을 서버가 말하는 높이보다 높이 앉혀 리그가 몸 위에 뜬다(녹물 점액 실제 클라이언트, 약 1.5블록). 그래서 `MobFactory.body()` 는 리그가 붙는 크기 2 이상 슬라임을 크기 1 + `SCALE` 속성(크기 × 콘텐츠 배율)으로 바꾸고 최대 체력·속도를 그 크기의 바닐라 값으로 되돌린다. 히트박스는 같다. 배치 3 의 불씨·공허 점액도 이 경로를 탄다.

## 16. 바닐라 GUI 리스킨 — 나머지 화면 (vanilla-rest, 구현 완료)

원본: `tools/pack/gen/vanilla_stations.py`(작업대 10종 + 부속 스프라이트), `tools/pack/gen/vanilla_panels.py`(창작 인벤토리·
레시피 책·발전 과제·메뉴 배경·팝업·경고 버튼), `tools/pack/gen/vanilla_hud.py`(XP 바 노치). §6/§15 의 잉크 패널 어휘를 그대로 쓰고,
화면마다 "이 작업대가 무엇을 하는지" 말하는 모티프는 하나만 둔다(§1: 모티프는 1–2 곳). 미리보기:
`python3 tools/pack/preview_vanilla_screens.py` → `resourcepack/build/previews/vanilla_screens/<화면>_{dark,mid}.png`, `sheet_dark.png`.
실제 클라이언트: `python3 tools/client/scripts/gen_vanilla_rest.py` → `vanilla_rest_1280x720_g{2,3}.yml`
(`session.py --script …` 결과 `resourcepack/build/screens/vanilla_rest/1280x720_g<S>/`).

| 화면 | 텍스처 | 모티프 · 내용 |
|---|---|---|
| 모루 | `container/anvil.png` + `anvil/{text_field,error}` | 왼쪽 위 강철 모루 + 대각 망치 인레이, 이름 칸 홈, 금 고리 결과 홈. 오류 = 붉은 인장 X(투명 바탕, 새김 화살표가 비친다) |
| 대장장이 작업대 | `container/smithing.png` + 템플릿·재료 유령 | 청동 화덕 벽감(갑옷 거치대 시저 (121,20)–(161,80) 뒤), 망치 + 주괴 + 불티 |
| 숫돌 | `container/grindstone.png` | 두 입력 홈이 박힌 숫돌 바퀴(반지름 23.5) + 참나무 기둥 + 쇠 축 |
| 마법 부여대 | `container/enchanting_table.png` + `enchanting_table/{enchantment_slot*,level_*}` | 떠 있는 책 뒤 아치 벽감, 청록 울림 문턱. 선택지 = 양피지 판(호버 청록, 비활성 어두운 양피지), 레벨 = 청록 결정 1–3 |
| 양조대 | `container/brewing_stand.png` + `brewing_stand/{fuel_length,brew_progress,bubbles}` | 구리 증류기: 연료 홈 → 연료 게이지, 재료 홈 → 세 플라스크 홈으로 가는 관 |
| 신호기 | `container/beacon.png` + `beacon/{button*,confirm,cancel}` | 공명 탑: 효과 줄마다 단 표시(1–3단), 보조 패널에 관 쓴 첨탑. 라벨 #E0E0E0 → 어두운 패널 |
| 상인 | `container/villager.png`(512×256) + `villager/{trade_arrow*,experience_bar*,out_of_stock,discount_strikethrough,scroller*}` | 거래 장부 쟁반 + 금 저울 인레이. 제목 `merchant.title` = "%s · %s" |
| 베틀 | `container/loom.png` + `loom/{pattern*,scroller*,error}` | 참나무 베틀 틀(날실), 배너 걸이 벽감 |
| 석공대 | `container/stonecutter.png` + `stonecutter/{recipe*,scroller*}` | 입력 홈 아래 톱날 인레이 |
| 지도 제작대 | `container/cartography_table.png` + `cartography_table/{map,duplicated_map,scaled_map,locked,error}` | 양피지 책상 + 새긴 나침반 장미 |
| 창작 인벤토리 | `container/creative_inventory/tab_{items,item_search,inventory}.png` + `tab_{top,bottom}_{selected,unselected}_{1..7}` | 패널 모서리 보석 없음(첫/끝 탭이 모서리를 덮는다). 인벤토리 탭: 아치 모델 벽감 + 청록 바닥 고리, 붉은 고리 버림 칸, 종 문장 |
| 레시피 책 | `recipe_book.png`(147×166, (1,1) 부터) + `recipe_book/*` | 돋보기, 검색·필터 홈, 레시피 격자 홈, 쪽 번호 띠. 타일: 제작 가능 = 금 테, 불가 = 붉은 테, 여러 개 = 뒤 카드. 필터 = 깔때기(켜짐 청록 / 꺼짐 무쇠) + 격자/불꽃 |
| 발전 과제 | `advancements/window.png` + `advancements/{box_*,title_box,*_frame_*,tab_*}` | 창 모서리 보석 없음(탭이 네 변 어디에나 붙는다). 틀: 과제 = 사각, 목표 = 팔각, 도전 = 팔각별(청록 끝 보석). 획득 = 금, 미획득 = 무쇠 |
| 메뉴 배경 | `{,inworld_}menu_background.png`, `{,inworld_}menu_list_background.png`, `{,inworld_}{header,footer}_separator.png` | 32×32(1 텍셀 = 1 GUI px): 잉크 + 조용한 마름모 격자 / 목록은 평평한 잉크. 구분선 = 잉크 + 금 선, 32 px 마다 밝은 금 점 |
| 팝업 · 경고 | `popup/background`, `social_interactions/background`(236×34, 테두리 6), `dialog/warning_button*`, `widget/{cross_button,page_forward,page_backward}*` | 잉크 판 + 금 테 + 금 리벳, 금 경고 삼각형, 닫기 X(호버 붉음), 금 쪽 화살표(호버 청록) |
| XP 레벨 | `hud/experience_bar_{background,progress}` | 가운데 노치(x 79–102): 숫자(H−36…H−28)가 바 윗테를 덮지 않고 노치 안에 앉는다. 노치 안은 채움 1줄 |

탭 생성기(`vanilla_panels.tab_sprite`): 탭 = 패널 테두리 4겹(잉크 · 금 · ink.0 · 밝은/어두운 베벨)을 탭 모양으로 접은 것. 선택 탭은
클라이언트가 패널 위에 그리고 마지막 4줄(레시피 책은 3줄)이 패널 테두리와 겹친다 — 그 자리에서 패널 선이 탭 옆선으로 꺾여 탭이 패널로
열린다. 첫/끝 탭(`flush`)은 패널 바깥 변을 곧게 잇는다. 비선택 탭은 패널 뒤에 그려지므로 더 어둡고(ink.2, 어두운 금) 끝에서 2–4 px 물러나
있다.

배치 규칙(26.4 클라이언트 확인): 모든 플레이어 인벤토리 홈은 아이템 좌표 −1 (예: 아이템 (8,84) → 홈 (7,83));
`Sheet.inventory_at(x, y)` 는 아이템 좌표를 받는다. 창작 탭 x = 27·열(왼쪽 묶음), 오른쪽 묶음은 오른쪽 정렬(검색 = 169), y = −28 / 132,
아이콘 (5, 9 / 7). 레시피 탭 35×27, x −30(선택 −32), y 3 + 27i. 발전 과제 탭: 위 28×32 x = 32i, y −28; 왼쪽 32×28 x −28.
라벨 #404040 은 바꿀 수 없으므로 모든 제목·"가방" 라벨 뒤에 놋쇠 판을 둔다(한글 1자 ≈ 8 GUI px).

언어 덮어쓰기: `resourcepack/src/assets/minecraft/lang/{ko_kr,en_us}.json`(같은 내용, 한국어) — 컨테이너 제목을 RPG 어휘로
(가방 · 제작 · 모루 · 단조대 · 숫돌 · 마법 부여 · 연금 양조대 · 공명 신호기 · 베틀 · 석공대 · 지도 제작대 · 거래 목록 …). 라벨이 판 폭에
맞도록 짧게 짓는다. en_us 도 한국어인 이유: 플러그인 UI 전체가 한국어라 영어 클라이언트에서도 라벨과 판이 어긋나지 않게 한다.

팩으로 못 바꾸는 것(정직한 한계): 대화 화면(DialogScreen)은 프레임 스프라이트가 없다(전체 화면 메뉴 배경 + 위젯) — 배경·버튼·경고 버튼만
바뀐다(26.4 실측: 일시정지 · 설정 · 대화 화면 모두 흐린 월드 위에 `inworld_menu_background` 를 깐다). 발전 과제 배경 타일은 각 발전 과제 JSON 이 고른 블록 텍스처다. XP 숫자 색(#80FF20)과
검은 외곽선은 코드 고정이라 노치로 겹침만 푼다.

### 검수 (실제 26.4 클라이언트, ko_kr, `ResonaArtQA`)
`vanilla_rest_1280x720_g2.yml` 은 캐릭터가 없는 계정이면 먼저 뱅가드 캐릭터를 만든다(선택 메뉴 클릭 4번, GUI 640×360 좌표 —
선택/생성 화면 배치가 바뀌면 다시 잡는다). 두 스크립트 모두 접속 직후 캐릭터를 x/z 3300 발판으로 옮기고 사망 화면이면 "리스폰"을 누른다
(이전 세션이 허브 원점 −60 에 로그아웃시키면 벽 속에서 질식한다 — 정리 단계는 `spreadplayers 0 0` 으로 안전한 지면에 둔다).
확인한 것: 모든 작업대의 홈 · 판 · 결과/오류 스프라이트 위치, 대장장이 갑옷 거치대가 화덕 벽감 안에 서는 것, 신호기 효과 버튼(호버 툴팁),
상인 거래(품절 ✕, 경험치 막대), 베틀 무늬 격자 + 배너 미리보기, 석공대 레시피 목록, 레시피 책(인벤토리 · 제작대, 쪽 띠, 붉은 불가 타일),
발전 과제 창(네더 배경 위 금/무쇠 틀, 팔각별 도전 틀), 창작 탭 7+7(선택 탭이 패널로 열린다, 오른쪽 묶음 정렬), 설정 · 리소스 팩 목록(목록 배경 ·
금 구분선), 메뉴 배경(타이틀 · 멀티플레이 · 연결 끊김 화면), XP 숫자가 노치 안에 앉는 것.

### 아트 디렉터 검수 (vanilla-rest critique)
새 실제 클라이언트 캡처: `python3 tools/client/scripts/gen_artdir_vr.py` → `artdir_vr_1280x720_g{2,3}.yml`
(`resourcepack/build/screens/artdir_vr/1280x720_g<S>/`: 일시정지 메뉴 · 아이콘 호버 · 다른 플레이어(소셜) 창 · 설정 · 바닐라 Dialog
화면 · 모루 이름 바꾸기/39 레벨 비용 · 지도 제작대 · 단조대 · 석공대 · 베틀 · 신호기 · XP 레벨). 1차 검수가 찍지 않은 화면을 채운다.

| 결함 | 고친 것 |
|---|---|
| 게임 안 메뉴 배경(일시정지 · 설정 · 대화)이 철망처럼 보임: 얇은 베일(ink.0@110) 위에 더 진한 선(ink.1@150) → 한낮 하늘이 그대로 비치고 흰 제목이 묻힘 | `lattice_tile` 은 베일과 격자가 같은 알파, 격자는 한 단계 밝은 잉크. 게임 안 = ink.0@175 + ink.1 선 + gold.0 징, 타이틀 = ink.0@205 + ink.2 선 + gold.1 징 |
| 모루 "가방" 새김선이 수리 비용 줄(오른쪽 정렬, x ≈ 90–168)과 마름모 징에 겹침 | 모루는 새김선 없음(`inv_label(rule_to=False)`) — 2자리 비용 · "너무 비쌉니다!" 까지 확인 |
| 지도 제작대 제목판(폭 62)이 지도 책상 틀에 닿음, "가방" 새김선이 책상 아래 테두리를 가로지름 | 판 폭 50(끝 x 59, 책상 66), 새김선 없음 |
| 베틀 "가방" 새김선이 결과 칸 틀 아래로 지나감 | 새김선을 x 128 에서 끝냄(결과 틀 138) |
| 모루 · 단조대 망치 머리가 체커보드(대각 격자 걷기가 한 패리티만 채움) — §3 디더링 금지 위반 | `diag_tool` 머리를 회전 좌표에서 채운 꽉 찬 직사각형으로 |
| 모루 몸통이 거의 전부 하이라이트(steel.3) 한 톤 — 부피 없음 | `shade_faces`: 기본 steel.2, 빛 받는 면 steel.3, 그늘 steel.1, 타격면 광택 · 허리에 지는 그림자 · 발판 윗면 |
| 단조대 주괴가 베이지 빵처럼 읽힘 | 달군 주괴(fire 램프, 금 광택) + 짧은 강철 모루면 — "단조 중" 으로 읽힌다 |
| 석공대 톱날이 하얀 덩어리(인레이 = 전부 하이라이트) | 중간 강철 원판 + 새긴 허브 고리 + 래칫 톱니(12°/18°) |
| 신호기 단 표시(1–3단 탑)가 외곽선·명암 없는 평평한 금 덩어리 | 중간 금 몸체 + 노출된 턱은 밝게, 위 단 아래는 그늘 이음, 단마다 돌 이음 1개, 꼭대기 광택 |
| 일시정지 아이콘 버튼 4종이 바닐라 흰 평면 그림(키트와 이질적) | 손으로 찍은 아이콘: `friends/friends`(양피지 인물 + 금 하트), `pause_menu/other_players`(세 사람, 뒤 두 명 그늘), `pause_menu/bug`(붉은 껍질 딱정벌레), `pause_menu/feedback`(양피지 말풍선) |
| 26.4 소셜 · 친구 창이 바닐라 회색 창 — 이 화면은 `social_interactions/background` 가 아니라 `friends/*` 를 쓴다(client.jar 확인) | `friends/background`(236×34, 테두리 8: 잉크 + 금 테 + 리벳 + 오목한 안쪽 턱), `background_dark`(테두리 6), `background_light`(목록 바탕 ink.2), `list_separator_top`, `tab{,_highlighted,_selected,_focused}`(200×20, 테두리 3/3/1/1), `toast_background`, `profile{,_highlighted}`, `sort_presence`(청록 접속 보석), `send_request`(붉은 밀랍 봉인 편지), `cancel`, `accept`/`reject`(+ 호버) |

남은 한계(정직하게): 대화(Dialog) 화면은 26.4 에 창 프레임 스프라이트가 없어 "RPG 대화창" 테두리를 팩으로 그릴 수 없다 — 베일 · 버튼 ·
경고 버튼만 우리 것이다(플러그인 NPC 대화는 이미 자체 컨테이너 화면이라 영향은 바닐라 `/dialog` 뿐). `friends/illustrations_00`(빈 친구 목록
그림), `friends/presence_*`(눈 아이콘 3종), `friends/sort_alphabetical` 은 오프라인 계정으로 열 수 없는 친구 탭 전용이라 바닐라 그대로다.
위치 표시줄: 다른 플레이어가 가까이 오면 26.4 는 XP 바 자리에 위치 표시줄을 그린다(레벨 숫자는 그대로 위에 뜬다). 그래서
`hud/locator_bar_background` 도 같은 노치 홈(눈금 없음, 182×5 나인슬라이스)으로 바꿨다. 점·화살표는 클라이언트가 색을 입히는 흰 마스크라
바닐라 그대로다(실제 클라이언트에서는 다른 플레이어 없이 확인하지 못함 — 오프라인 QA 계정 하나뿐). 조준점은 HUD 배치 몫이다.

## 기타 아이템 배치 — 아트 디렉터 검수 + 빠진 모델 보충 (misc-items review)

검수 중 플러그인 콘텐츠(`plugin/src/main/resources/**.yml`, 모듈 문서 GUI 표)가 부르는 모델을 manifest 와 대조했더니 기본 경로
(`category/id`, `profession/<id>`, `gui/talent_<분류>[_available|_locked]`)로 163 개가 비어 있었다. 모두 같은 파이프라인(`misc_items.py`)으로 채웠다.

| 묶음 | 모델 | 소스 |
|---|---|---|
| 생활 금속 | `material/<광석·주괴>` 16 + `material/rough_<보석>` 6 | `tools/pack/art/misc_prof_metals.py` |
| 생활 자연 | `material/<통나무>` 8 + 수지·호박·약초·버섯 11 | `misc_prof_nature.py` |
| 낚시 | 물고기 17 + 잡동사니 3 + 낚싯대 2(`handheld_rod`) | `misc_prof_fish.py` |
| 요리 · 강장제 | 요리 18 + `material/<ox|swallow|owl|crane|bear>_tonic_<1..4>` 20 | `misc_prof_food.py` |
| 메뉴 버튼 | `gui/quest/*` 12, `gui/journal/tab_*` 5, `gui/shop/*` 2, `gui/mail/*` 8, `gui/bank/shared`, `gui/market/*` 8 | `misc_menu_buttons.py` |
| 특성 노드 | `gui/talent_<offense|defense|utility|mastery|keystone|synergy>[_available|_locked]` 18 | `misc_menu_buttons.talents` |
| 직업 문장 | `profession/<mining…jewelcrafting>` 8 (판 + 상감 배지) | `gen/gui_icons.py` `prof_*` 마스크, `items/gui.yml` |

### 규칙
- 광석 = 깎인 바위 덩어리(두 가지 면 템플릿) + 금속별 알갱이·맥. 주괴 = 사다리꼴 측면(윗면 밝음 / 앞면 / 끝면 어둠) + 금속별 표식
  (연철 두드림 자국, 금박 청동 벗겨진 금박, 은 거울 띠, 흑철 은 테두리, 종금속 종 각인, 운철 가는 격자). 원석 = 흙덩이 + 계열 결정(보석 표와 같은 램프).
- 통나무 = 타원 나이테 끝면 + 껍질 골. 종류는 색이 아니라 상태로 구별: 어린(가늘고 옅음), 녹 묻은, 마른(쪼개짐), 언(눈 모자·고드름), 늪(이끼·물방울),
  짙은(촘촘한 나이테), 단단한(붉은 갈색 + 못 머리), 벼락 맞은(번개 흉터 + 불씨). 송진 = 껍질 위 금 방울, 호박 = 곤충이 든 덩어리(둘이 같아 보여 갈랐다).
- 물고기 = 가는/높은 몸 템플릿 2종 + 종마다 무늬(고등어 지그재그, 송어 붉은 점, 산천어 파 마크, 메기 수염, 가물치 가늘어지는 몸, 장어 S, 칠성장어 호 + 구멍).
- 요리 = 접시 / 토기 / 전골 그릇 3종 받침 + 음식, 김은 체커가 아닌 반투명 물결 두 줄. 강장제 1 반쯤 찬 작은 병 → 2 각진 병 → 3 짙은 약 + 붉은 밀랍 →
  4 회색 토기 단지(천 마개 + 노끈, 색은 유약 띠). 색은 재료 동물마다 램프 하나(소 나무, 제비 세트, 부엉이 에픽, 학 일반, 곰 녹).
- 메뉴 버튼은 판 없는 물건 아이콘(두루마리 = 붉은 끈 양피지, 우편 = 봉투 맥락 속 밀랍 봉인). 특성 노드는 고리 마스크 + 분류 문양(공격 교차 검, 방어 방패,
  유틸 원 속 물결, 숙련 마름모 + 별, 핵심 팔각 보석 + 안쪽 고리, 시너지 맞물린 고리). 상태 = 습득(금 고리, 원색) / 가능(**청록** 고리 — clazz.md 는
  "강조색"이라 했지만 §1 에서 보라는 불협 전용이라 진행 = 청록으로 그렸다) / 잠김(회색).

### 기존 배치에서 고친 것
- `material/rust_bark`: 체커 디더 → 이어진 사선 균열. `material/bell_fragment`: 부러진 막대처럼 읽혀 휘어진 종 조각(톱니 위 가장자리, 두 줄 띠, 벌어진 입술)으로.
- `gui/slot_helmet` 유령: 머리카락처럼 읽혀 코 가리개 + 볼 가리개가 있는 열린 투구로 다시 그림(`gen/gui_icons.py GHOSTS`).
- 남긴 것: 재련석 맥이 약간 얼룩, 슬롯 유령은 명세의 `ui.1` 대신 잉크 갈색(기존 결정), `material/echo_rat_pelt` 는 1× 에서 박쥐처럼 보일 수 있음.

검수: `misc_items.py --preview --only prof_metals prof_nature prof_fish prof_food prof_tonics menu_quest menu_economy talents` →
`build.py --strict`(752 모델, 경고 0) → `gen_misc_items.py` → `misc_items_review_g{2,3}.yml`(8 묶음 한 세션, 결과 `screens/misc_items/review_g<S>/`).

## NPC 스킨 (npc-skins, 구현 완료)

명세는 `docs/modules/npc_presentation.md` §3 이다. 콘텐츠 NPC 36명과 `training_dummy` 에게 64×64 플레이어 형식 스킨을 하나씩 그렸다.

- 원본: `tools/pack/art/npc_skins.py`(NPC마다 함수 하나) + `npc_wear.py`(몸·얼굴·머리·옷 조각) + `skinlib.py`(UV 펼침, 면 좌표, 위 광원 셰이딩).
  `python3 tools/pack/art/npc_skins.py` 가 `resourcepack/textures/entity/npc/<id>.png` 와 `resourcepack/npc_skins.yml` 을 쓴다.
  모자 7종은 `tools/pack/art/npc_hats.py` → `models/npc/<hat>.json`, `textures/item/npc/<hat>.png`, `items/npc_hats.yml`(머리 칸 `model: npc/<hat>`).
- 빌드: `tools/pack/rpack/skins.py` 가 크기, 몸 층 불투명, 겉 층 알파 0/255, 슬림 팔 넷째 열, 모델(wide/slim) 일치를 검사하고
  `assets/resona/textures/entity/npc/<id>.png` 로 넣는다. 플러그인은 `PackTextures` 로 이 경로를 보고 마네킹 프로필에 붙인다(코드 변경 없음).
- 색: `character` 램프(§2 표)와 재질 램프만 쓴다. 청록·보라는 옷 바탕색으로 쓰지 않는다(균열 관리인 가장자리, 에델 안감, 그렌 등불만).
- 역할 표지(§3.3): 상인 = 앞치마 + 등 X 끈, 시설 = 무릎 길이 짙은 겉옷 + 금 2px 앞선, 훈련관 = 직업색 3px 사선 띠(앞뒤 이어짐),
  균열 = 두건 + 긴 겉옷 + vio.3 2px 가장자리, 경비 = RESONA 방어구. 주민은 엉덩이 길이까지만 입고 예약 표지를 쓰지 않는다.
- 미리보기: `python3 tools/pack/preview_skins.py` → `resourcepack/build/previews/npc_skins.png`(지역별 앞·3/4·옆·뒤, 풀·하늘·밤 바탕)
  + `previews/npc_skins/<id>.png`(확대 + UV 펼침).
- 실제 클라이언트 검수: `tools/client/scripts/gen_npc_skins.py` → `npc_skins_r1_g{2,3}.yml`(바닐라 마네킹 줄 세우기 3·8·16칸, 낮·밤,
  앞·뒤·옆 + `/rpgnpc tp` 로 실제 NPC). 결과 `resourcepack/build/screens/npc/skins/r1/g<S>/`.

검수에서 고친 것: 회색 머리 결이 흰 점으로 보여 회색은 어두운 결만 넣었다. 대장장이 앞치마가 피부색과 같아 맨몸처럼 보여 짙은 가죽으로 바꿨다.
노먼의 마름모 누빔과 모자 털이 체커처럼 보여 가로 누빔과 세로 털결로 바꿨다. 이브라는 흰 단색이라 남색 허리천과 가죽 지도 가방을 더했다.
균열 관리인 다리 앞 보라가 넓은 판으로 보여 2px 가장자리 + 짙은 안감으로 줄였다. 그렌 모자 등불은 높이가 모자라 청록이 그려지지 않아 키웠다.
훈련 허수아비는 흩뿌린 점이 자갈처럼 보여 짚 줄기·삼베 능직·나뭇결로 다시 그렸다. 바지의 밀가루 점은 3칸 거리에서 구멍처럼 보여 뺐다. 이후 사용자 지적으로 재디자인: 십자 바느질 눈·꿰맨 입·볼 패치, 짚모자(겉 층), 기운 이끼색 조끼와 소매, 과녁 아래 작은 종 그림. 튜토리얼 훈련장에 서는 본서버 오브젝트라 종 모티프를 넣었다.

## 17. UI/UX 체크리스트 — 새 화면·메뉴가 통과해야 할 기준 (uiux pass)

새 모듈의 메뉴(`ui.menu.Menu`)나 자체 화면(`ui.screen.Screen`)은 아래를 모두 통과해야 "완료" 다. 근거는
`DESIGN_GUIDE.md` 의 UI/UX 항목과 이 패스에서 26.4 클라이언트로 확인한 사실이다.

### 17.1 정보 전달
- [ ] 아이콘만 있는 버튼·칸은 **모두** 툴팁이 있다: 첫 줄 = 무엇인지(이름), 다음 줄 = 누르면 무슨 일이 생기는지, 못 누르면 왜인지.
- [ ] 배경에 그려진 받침·홈은 모두 뜻이 있다. 아직 기능이 없는 홈에는 잠긴 자리 아이템(`gui/slot_locked`) + 언제 열리는지 툴팁을 둔다
      (예: 스킬 메뉴 43 공명 교차 칸). 비어 있는데 설명 없는 금 테 홈은 "버그" 로 읽힌다.
- [ ] 같은 정보를 두 곳에 쓰지 않는다(제목과 첫 줄이 같은 말 반복 금지). 숫자는 단위와 함께(골드, 초, %).
- [ ] 화면을 처음 연 사람이 3초 안에 "여기서 무엇을 하는지" 알 수 있게, 주 행동 버튼은 하나만 밝게(활성 받침) 둔다.

### 17.2 배치
- [ ] 칸 격자: 슬롯 (r,c) 왼쪽 위 = (7+18c, 17+18r). 버튼 받침·홈은 이 격자에만 그린다. 하단 줄은 NAV6(45 뒤로 · 48/50 쪽 · 49 중앙 · 53 도움말)
      을 따르고, 그 메뉴에 없는 기능 자리는 받침을 그리지 않는다(스킬 메뉴처럼 쪽 넘김이 없으면 48/50 홈도 없다).
- [ ] 자체 화면 글자는 칸 줄 가운데(`rowTop(r)`)나 칸이 없는 띠에만 놓는다. 본문 12 px 줄(`bodyTop`)이 버튼 줄 위를 지나면 안 된다
      — 지나면 글자가 홈 테두리에 닿고 마우스 강조 괄호와도 겹친다(전직 화면에서 고친 실제 사례).
- [ ] 한 줄 길이 한도(`screen.md` §6): 넘쳐서 말줄임표가 나오면 먼저 문구를 줄이거나 배치를 바꾼다. 그래도 잘리는 자리(예: 전직 화면의 설명은 첫 문장만,
      긴 고유 효과 이름)는 **전문이 그 칸이나 판의 툴팁에 있어야** 한다. 잘린 글의 원문을 어디서도 못 보면 불합격.
- [ ] 자체 화면 글자 줄은 **그려지는 글꼴로 잰다**: `Canvas` 는 펜 위치를 잰 폭으로만 따라가므로, 제목 글꼴(Galmuri11)로 그릴 줄을 본문 글꼴(Galmuri9)
      `fit(...)` 으로 재면 한글 한 자에 2 px 씩 모자라 그 뒤의 모든 홈·버튼·글자가 오른쪽으로 밀린다(전직 화면: 열마다 6 px, 오른쪽 정보 아이콘이 선택 판을 덮음).
      제목 글꼴 줄은 `TextLayout.fit(spans(c), fonts.heading(), w)` 또는 `Canvas.text(face, top, x, Component, align, max)`.
- [ ] 기능마다 맞는 배치: 목록은 격자, 비교는 좌우 두 열, 진행은 사다리/레일, 확인은 가운데 두 버튼. 모든 화면을 같은 틀로 찍어내지 않되,
      뒤로(45, 왼쪽 아래)·도움말(53, 오른쪽 아래)·주 행동(가운데) 자리는 모든 화면에서 같다.

### 17.3 상태와 피드백
- [ ] 선택 / 비활성 / 호버가 **모양으로** 구별된다(색만으로 구별 금지).
  - 선택: 반짝임(`glint`) 또는 활성 받침 + 툴팁 첫 줄 "선택됨".
  - 비활성·안 배움·잠김: 아이콘 `dim` 상태(`IconState.dim` / `dimIf`, ART §6) 또는 `gui/slot_locked`. 새 아이콘 계열이 비활성으로 보일 일이 있으면
    `resourcepack/items/ui_states.yml` 의 `dim` 패턴에 추가한다(빌드가 회색 모델을 만든다 — 손으로 회색 PNG 를 그리지 않는다).
  - 호버: 바닐라 강조 = 금 모서리 괄호(ART §15). 26.4 는 이것을 패널 글자 **위에** 그리므로 채움 있는 강조 스프라이트로 되돌리지 않는다.
- [ ] 쪽 넘김이 끝났을 때 화살표 자리는 비우지 않는다: 상자 메뉴는 꺼진 새김 화살표(배경, NAV6 48/50), 자체 화면은 회색 화살표 아이콘(`noPage`).
- [ ] 진행 중·대기 중 상태(쿨다운, 요청 처리 중)는 툴팁이나 패널 글자로 남은 시간을 보여 준다.

### 17.4 소리
- [ ] 누르는 버튼 하나에 소리는 **하나**. `MenuService` 가 처리기 있는 버튼마다 딸깍(UI_BUTTON_CLICK 0.35 / 1.4)을 내므로,
      자기 소리를 내는 버튼(거부음, 책장, 구매 성공 등)은 `Button.silent` 로 만들거나, 소리 도우미(`click()`·`deny()`·`sound()`)
      첫 줄에서 `MenuService.ownSound()` 를 부른다 — 그러면 그 누름의 기본 딸깍은 처리기 뒤에서 건너뛴다(§17.10, 같은 버튼이 때로는 거부음,
      때로는 아무 소리 없이 끝나는 경우에 맞는 방법). 자체 화면은 `action`/`toggle` 이 이미 한 소리 규칙을 지킨다(처리기가 `sound` 를 부르면 그 소리만) — 거부는 `disabled(...)`(베이스음), 쪽은 `pager(...)`(책장), 목록 끝은 `noPage(...)`.
- [ ] 거부(돈 부족, 잠김, 가방 가득)는 낮은 음 + 채팅/액션바 한 줄 이유. 성공(구매, 강화, 장착)은 밝은 음. 둘이 같은 소리면 불합격.

### 17.5 가독성
- [ ] 1280×720 과 1920×1080 에서 GUI 배율 2·3·4 로 찍어 본다(배율 4 는 1920×1080 만 — 1280×720 은 3 까지). 6줄 상자(176×222) + 위 패널이 화면 안에 들어오는지,
      작은 글꼴(Galmuri9)이 배율 2 에서 뭉개지지 않는지 본다.
- [ ] 글자 색 대비: 어두운 잉크 판(`ink.1`) 위 본문은 `ui.3`(TEXT) / `ui.2`(MUTED, 약 6:1). `ui.1`(DIM, 3.5:1) 은 부가 정보·비활성 표시에만, 한 툴팁에서 DIM 줄이
      본문보다 많으면 안 된다. 양피지 위는 `ui.0`(DARK).
- [ ] 채팅창이 화면 아래 HUD 스킬바와 겹칠 수 있다(1920×1080 배율 3 에서 확인). 화면 하단 HUD 근처에 중요한 메시지를 띄우지 말고 액션바/제목을 쓴다.

### 17.6 검수 절차
1. `python3 tools/pack/build.py --check --strict` 경고 0, `./gradlew compileJava` 통과. jar 와 팩을 **짝으로** 빌드한 뒤 클라이언트를 돌린다.
2. `tools/client/session.py` 스크립트로 화면마다: 연 직후, 각 버튼 위 호버(툴팁), 비활성 칸 호버, 클릭 후 상태 변화를 찍는다.
3. 최소 두 해상도·배율(1280×720 GUI 2, 1920×1080 GUI 3)로 찍고 **모든 장을 직접 본다**. 말줄임표, 글자-홈 겹침, 설명 없는 빈 홈, 같은 모양의 활성/비활성,
   두 번 나는 소리(로그의 sound 이벤트)를 찾는다.

### 17.7 다른 모듈 담당자에게 남기는 메모 (이 패스에서 코드는 건드리지 않음)
- **economy (상점 `menu.bg.shop`)**: (되사기 빈 칸 툴팁은 §17.9 에서 고침) 되사기 줄 37–41 홈이 비어 있을 때 아무 설명이 없다 → 빈 칸마다 `gui/slot_locked` 대신 흐린 자리표시 아이템 +
  "판 물건이 여기 남는다" 툴팁 권장. 살 돈이 모자란 상품은 `IconState.dimIf(icon, !affordable)` 로 회색 처리하면 목록에서 바로 구별된다
  (`ui_states.yml` 에 해당 아이템 패턴 추가 필요). 거부 처리기는 `Button.silent` 로(딸깍 + 거부음 두 번 남). 46·47·51·52 탭 받침은 `economy.md` 의 기존 메모대로.
- **social (친구 `FriendsMenu`)**: (§17.9 에서 전용 배경 `menu.bg.friends` 와 아이콘을 고침) 전용 배경 없이 `menu.bg.generic_6` 위에 버튼 몇 개만 떠 있어 45칸 빈 홈이 "고장 난 상자" 처럼 보인다. 친구가 없을 때의
  빈 상태(가운데 안내 아이콘 하나)는 좋지만, 목록 영역만 홈으로 그린 전용 배경(`menus.py` 의 `@layout`)이 필요하다. 하단 줄의 같은 X 아이콘 두 개(45 닫기, 47 거절)는 모양으로 구별되지 않는다.
- **npc (대화 `DialogueScreen` / 선택지 `ChoiceScreen`)**: 화면 틀은 이 패스 기준을 통과했다. 대사 문구는 대화 본문 22자 × 줄 수 한도 안에서 쓰고,
  응답 라벨은 13자 이하로(넘치면 말줄임표). 응답이 많아 쪽이 생기면 `ChoiceScreen` 화살표는 이미 `pager`(책장 소리)를 쓴다 — NPC 쪽에서 소리를 덧붙이지 않는다.

### 17.8 아트 디렉터 검수 (uiux critique)
새 실제 클라이언트 캡처(새 계정으로 캐릭터 생성부터, 69장씩): `resourcepack/build/screens/uiux_ad/a_1280_g2/`(1280×720 GUI 2),
`a_1920_g3/`, `a_1920_g4/`(1920×1080 GUI 3·4). 스크립트 생성기는 uiux 패스의 것에 전문 기술 레벨(채광 55 · 대장 30)과 특성 메달 호버를 더했다.

| 결함 | 고친 것 |
|---|---|
| 전직 화면 아래 두 줄이 오른쪽으로 밀림: 왼쪽 홈·버튼 +6 px, 오른쪽 +12 px — 뒤로 아이콘 옆에 빈 홈, 정보 아이콘이 선택 판 끝을 덮음. 전직 이름(제목 글꼴)을 본문 글꼴 폭으로 잰 탓(§17.2) | `SpecSelectScreen` 이름 줄을 제목 글꼴로 잰다. [뒤로][선택 3칸] 틈 [선택 3칸][정보] 가 칸 격자에 정확히 앉음 |
| 안 배운 스킬 · 꺼진 기능의 `dim` 아이콘이 홈 바닥과 같은 색(ink.3/4)이라 GUI 2 에서 거의 안 보임 — "무엇을 배울 수 있는지" 를 못 읽음 | `_dim_image`: 외곽선은 ink.1, 나머지는 아이콘 자기 휘도 범위를 ink.4…ui.2 5단에 늘림(§6). 색은 빠지고 모양은 읽힌다(skill · spec · gui/feature · 쪽 화살표, 빌드가 만드는 138장 공통) |
| 특성 판의 빈 금 고리 12개가 판에서 가장 밝은 것 — 쪽마다 비는 자리가 "노드 자리" 로 읽힘 | 노드 자리를 새김 홈 고리로(§14.2). 노드 아이콘만 떠오른다 |
| 전문 기술 특성 소켓에 토글 스위치(`gui/toggle_off`)가 둥근 청동 링에 잘려 얹힘 — "설정" 으로 읽히고 몇 개 골랐는지 안 보임 | `gui/perk_pips/<고름>_<대기>` 메달 15장(§14.4): 숙련 25/50/75/100 보석 4개, 금 = 고름, 속 빈 초록 = 고를 수 있음, 새김 구멍 = 아직. `ProfessionMenu` 가 상태를 센다 |
| 제작 띠 표식 망치가 곧은 "T" 라 의자처럼 읽힘 | 비스듬한 자루의 대장 망치 |
| 툴팁 바탕 알파 242 — 뒤 메뉴의 금 받침 · 자물쇠가 툴팁 글자 둘레에 상자처럼 비침 | 모든 툴팁 바탕 `ink.1@250`(§7) |

유지한 것(검토 후 그대로): 화면 레일의 회색 석판 두 개 — 바닐라 "가방" 라벨(#404040, 모든 언어)을 지우는 장치라 줄이거나 색을 바꾸면 다른 언어 클라이언트에서
라벨이 드러난다. 금 모서리 괄호 호버, 꺼진 새김 화살표, 대화 쪽 나눔, 전직 화면 툴팁 전문은 이전 패스 그대로 좋다.

남은 것(코드 주인 몫, 이 검수에서 고치지 않음):
- (§17.9 에서 고침) 직업 카드 별칭이 잘린다("가장 먼저 뛰어드는…", "공명편을 파고드는…") — 카드 폭은 한글 약 9자. 툴팁에 전문이 있어 §17.2 는 통과하지만, 별칭을 9자 안으로 줄이는 것이 낫다(콘텐츠 `classes/*.yml epithet`).
- (§17.9 에서 고침) 전직 역할 줄이 같은 말을 되풀이한다("광역 강타 · 광역") — 역할 문구와 원형(archetype) 이름이 겹친다.
- (§17.9 에서 고침) 퀘스트 일지: 고른 퀘스트가 없으면 오른쪽 장식 틀(15)이 설명 없이 빈다. 우편: 편지가 없어도 배경의 밀랍 봉인 5개가 "편지 5통" 처럼 보이고 47(모두 받기) 홈이 빈다.
  파티: 빈 자리의 클래스 소켓 · 42 홈이 비어 있다. 상점 되사기 줄은 §17.7 그대로.
- 대장간 49 의 보호 잠금 토글은 뜻은 맞지만(켜기/끄기) 가운데 받침에서는 아이콘만으로 기능을 알기 어렵다 — 툴팁이 있다.

### 17.9 아트 디렉터 재검수 (uiux critique 2)
새 실제 클라이언트 캡처: `resourcepack/build/screens/uiux_ad2/b_1280_g2/`(89장, 메뉴 26종 + 자체 화면 + 진행도 6종),
`cs_1280_g3/`(24장, 1280×720 GUI 3 — `/rpgselect` 로 캐릭터 선택 → 직업 목록 2쪽 → 상세 → 생성 확인, 그리고 고친 메뉴 재확인),
`cs2_1280_g2/01_select.png`(GUI 2 캐릭터 선택), `s_1920_g3/`(1920×1080 GUI 3, 전직 · 일지 · 상점까지 — 이후 클라이언트가 메모리 부족으로 죽음).
검수 스크립트 주의: 새 계정은 접속하자마자 연락선 도착 대화(HUD 대화)로 들어가므로 직업 선택 화면은 `/rpgselect` 로 다시 연다.
캐릭터 선택의 빈 슬롯 카드는 오른쪽(열 5–8) — 왼쪽 카드(열 0–3)를 두 번 누르면 그 캐릭터로 바로 들어간다. 테스트 계정이 예전 스폰
자리(허브 재생성 뒤 허공)에서 떨어져 죽은 채 접속할 수 있으니, 시작할 때 "Respawn" 을 누르고 `spreadplayers 16 12 0 48 false <이름>` 으로 땅에 세운다.

| 결함 | 고친 것 |
|---|---|
| 직업 카드 별칭 2개가 말줄임표로 잘림(카드 글자 폭 100 px) | `classes.yml` 별칭: "먼저 뛰어드는 전사"(88 px), "공명편을 캐묻는 학자"(98 px). 카드 폭 안 한글 ≈ 9자 규칙을 `clazz.md` 예시에 적음 |
| 전직 역할 줄이 같은 말을 되풀이("광역 강타 · 광역", "단일 고피해 · 단일")하고, 크로노맨서는 "가속 · 감속 · 지속 피해 · …" 로 잘림 | `SpecSelectScreen.roleLine`: 역할 문구가 원형 이름을 이미 담고 있거나 열 폭(136)을 넘으면 원형을 뺀다(`clazz.spec.screen.role_only`) |
| 빈 우편함에 빨간 밀랍 봉인 5개가 그려져 "편지 5통" 으로 읽힘, 47 모두 받기 홈이 설명 없이 빔 | 배경 봉인을 양피지에 눌린 빈 고리로(§14.2). 받을 첨부가 없으면 47 = `gui/mail/claim_all` 의 `dim` + 이유 툴팁 |
| 퀘스트 일지: 탭이 비면 목록 가운데 자물쇠(= "잠긴 퀘스트")만 있고 오른쪽 장식 틀(15)은 빈 금 테 | 자물쇠를 빼고 15 에 그 탭 아이콘의 `dim` + "진행 중인 … 없음" + 어디서 받는지 한 줄 |
| 파티: 빈 자리 4칸이 자물쇠(잠긴 자리처럼 읽힘), 31 모집 게시와 53 도움말이 같은 "i", 38 파티 대화가 우편 봉투, 42 홈이 파티 없을 때 빔 | 빈 자리 = `gui/slot_member`(새 흉상 유령, 장비칸 유령과 같은 새김), 31 = `gui/market/my_listings`(핀 꽂힌 게시 쪽지), 38 = `gui/achievement/talk`(말풍선), 42 = 보이지 않는 툴팁 운반체(`Art.blank`) + "파티에 속해 있지 않음" — 회색 X 는 45 닫기 X 와 같은 모양이라 쓰지 않았다 |
| 친구: 전용 배경 없이 `generic_6` 45칸 빈 홈("고장 난 상자"), 45 닫기와 47 차단 목록이 둘 다 X, 4 요약 · 46 추가가 같은 영웅 배지, 빈 목록이 도움말과 같은 "i" | 새 배경 `menu.bg.friends`(길드와 같은 문법 — 장식 틀 + 깃발, 깃발은 청록, 트레이는 강철, §14.2). 47 = `gui/slot_locked`(차단된 이름 칸과 같은 그림), 4 = `gui/achievement/friends`(악수), 빈 목록 = `gui/slot_member` |
| 상점 되사기 줄 37–41 이 비면 아무 설명이 없음(§17.7) | 빈 칸마다 보이지 않는 툴팁 운반체: "되사기 자리 · 비어 있음 / 이 상점에 판 물건이 최근 5개까지 여기 남는다" |
| 업적: 못 깬 업적의 주제 아이콘이 원색(art-final 남은 것) | `AchievementMenu` 가 `tier == 0` 이면 `IconState.dim`, `ui_states.yml` 에 `gui/achievement/*` |
| 칭호: 49 쪽 표시와 53 현재 칭호가 둘 다 "i" | 53 = `gui/title/worn` |
| 성좌: 쓴 점수가 없으면 53 홈이 빔 | 53 = 툴팁 운반체 "이 성좌에 쓴 점수가 없어 되돌릴 것이 없다" |
| 대화: 쪽 넘김 "계속" 은 화살표 배지, 장면 대사의 "계속" 응답은 선택지 마름모 — 같은 말 두 모양. 라벨 "계속 ▸" + 띠 끝 › + 화살표 = 화살표 셋 | `DialogueScreen.Response.advance` — 장면의 "계속" 도 쪽 넘김과 같은 `gui/arrow_next`. 라벨은 "계속" 만 |

규칙으로 남길 것:
- **빈 자리의 두 가지 처리.** 그 자리에 올 것이 정해져 있고 지금만 못 쓰면(모두 받기, 못 깬 업적, 빈 일지 탭) 그 아이콘의 `dim`. 지금 상태에서 그 기능 자체가
  뜻이 없으면(파티 없는 탈퇴, 점수 없는 초기화, 빈 되사기 칸) 홈은 비워 두고 `Art.blank` 툴팁 운반체로 이유만 준다 — 회색 X · 회색 휴지통처럼 다른 버튼과 같은
  모양이 화면에 하나 더 생기는 것보다 낫다.
- **자물쇠는 "조건을 채우면 열린다" 에만.** 빈 자리(파티), 없음(일지)에는 쓰지 않는다. 사람 자리는 `gui/slot_member`.
- **한 화면 안에서 같은 아이콘은 한 기능.** 같은 메뉴에 "i" 가 둘, X 가 둘이면 하나를 바꾼다(도움말 = `gui/info`, 닫기 = `gui/close`, 차단 = `gui/slot_locked`).
- 툴팁 한 줄은 슬롯 오른쪽 끝(열 6–8)에서도 화면 안에 들어오게 한글 20자 안팎으로 끊는다 — 넘치면 클라이언트가 줄을 아무 데서나 꺾는다(일지 15 에서 확인).

유지한 것: 금 모서리 괄호 호버, `dim` 램프, 꺼진 새김 화살표, 전문 기술 메달, 특성 새김 고리, 대화 쪽 나눔 — 이번 캡처에서도 그대로 좋다.

남은 것: 도감 탭 열의 5번째 받침(36)은 탭이 4개라 빈다(시장·업적과 배경 공유). 입력 화면의 "확인 불가" 는 자물쇠다(규칙상 허용, `gui/confirm` 의 `dim` 이 더 정확).
대장간 실행 받침(40)의 "재료 없음" 빨간 X 도 같은 종류. 상점의 살 돈 모자란 상품 회색 처리(§17.7)는 아직이다 — 상품 아이콘이 무기·방어구 전체라 `dim` 모델이 수백 개 늘어난다.

### 17.10 아트 디렉터 3차 검수 (uiux critique 3)
대상: 17.9 이후 새로 생긴 메뉴(옷장 · 동료/탈것 · 증표 교환 · 수집 · 모험 일지 · 활동 · 파티 찾기 · 숙련 · 균열 문/순위 · 길드 창고/기록/목표)와
모든 메뉴에 걸친 공통 규칙(소리, 아이콘 뜻). 실제 클라이언트 캡처 경로와 결과는 아래 "확인" 에 적는다.

| 결함 | 고친 것 |
|---|---|
| **한 번 눌러 소리 두 번** — 32곳. 처리기가 자기 딸깍·거부음을 내는데 버튼은 `Button.of` 라 `MenuService` 의 기본 딸깍이 먼저 또 남(옷장 탭·염료 우물·무기 전환·쪽 넘김, 동료·교환 탭, 진행도 메뉴 전부(도감·칭호·업적·시즌·평판), 제작·전문 기술, 균열 문, 공명 교차, 활동·모험 탭) | 틀에서 고침: `MenuService.ownSound()` — 처리기(또는 그 메뉴의 `click()`/`deny()`/`sound()` 도우미)가 부르면 그 누름의 기본 딸깍을 건너뛴다. 기본 딸깍은 이제 처리기 **뒤에** 판단한다. 각 메뉴의 소리 도우미 첫 줄에 한 줄씩 넣었다(§17.4). 옷장·동료·교환의 자기 소리 버튼은 `Button.silent` 로도 바꿨다 |
| **쪽 표시가 도움말과 같은 "i"** — 옷장 · 동료 · 모험 일지 · 활동 · 도감 · 칭호 · 업적은 49(쪽 표시)와 53(도움말)이 같은 파란 "i", 친구 · 길드 · 길드 기록 · 파티 찾기는 49 쪽 표시가 정렬 막대(`gui/sort`) | 새 배지 `gui/page`(강철 바탕, 양피지 두 장 — 앞 장에 글줄 셋, 뒤 장이 위·오른쪽으로 보임). 쪽 표시는 모든 메뉴에서 이 하나다. [◀][쪽][▶] 가 한 묶음으로 읽히고, "i" 는 도움말만 뜻한다 |
| **빈 목록 표시도 "i"** — 친구(차단 목록) · 길드 목표 · 길드 기록 · 파티 찾기 · 제작 · 우편 · 시장 · 균열 순위(빈/불러오는 중/실패) · 균열 문(변형 없음)의 가운데 안내가 53 도움말과 같은 "i" | 새 유령 아이콘 `gui/slot_empty`(점선으로 새긴 빈 틀, 장비칸 유령과 같은 새김 3단). "여기 아무것도 없다" 를 모양으로 말하고 이유는 툴팁에 |
| **타이머가 "i"** — 거래 카운트다운(40) · 길드 창고 하루 한도(51) · 길드 목표 초기화(49, 정렬 막대) | 모래시계 `gui/activity/commission_clock`(활동 의뢰의 마감 표시와 같은 그림 — 시간은 어디서나 모래시계) |
| 신전 메뉴 53 "지역별 목록 보기" 가 도움말 "i" | 목록 막대 `gui/sort` |
| 동료/탈것 47(펫 넣기 · 내리기) 받침이 불러 둔 것이 없으면 설명 없이 빔 | `Art.blank` 툴팁 운반체: "펫 넣기 / 불러 둔 펫이 없다…", "내리기 / 지금 타고 있는 탈것이 없다…"(§17.9 빈 자리 규칙 2 — 회색 X 는 명령으로 열었을 때 45 닫기 X 와 같은 모양이라 쓰지 않음) |
| 증표 교환 아래 줄: 쪽이 없는데 NAV6 꺼진 화살표 48/50 과 빈 받침 49 · 53 이 그려짐 | 배경 `menu.bg.cosmetic_exchange` 의 아래 줄을 45 뒤로만(§17.2 "없는 기능 자리는 받침을 그리지 않는다"). 증표 설명은 이미 19 메달 툴팁에 있다 |

규칙으로 남길 것:
- **아이콘 뜻 표(메뉴 전체 공통).** 도움말 = `gui/info` 만. 쪽 표시 = `gui/page`. 빈 목록 = `gui/slot_empty`. 남은 시간·마감 = 모래시계. 정렬·목록 보기 = `gui/sort`.
  잠김(조건을 채우면 열림) = `gui/slot_locked`. 사람 빈 자리 = `gui/slot_member`. 새 메뉴는 이 표에서 고르고, 없는 뜻이면 새 아이콘을 만든다 — 비슷해 보이는 기존 아이콘을 빌리지 않는다.
- **소리 도우미는 `ownSound()` 부터.** 메뉴가 `click()`·`deny()` 같은 자기 소리 도우미를 두면 첫 줄에 `MenuService.ownSound()`. 처리기에서 `playSound` 를 직접 부를 때도 같다.

## 최종 통합 검수 — 팩 전체를 게임 안에서 한 번에 (art-final)

모든 배치가 들어간 팩을 실제 클라이언트에서 한 세션 묶음으로 찍어, 한 게임으로 읽히는지(팔레트 흐름, 외곽선 굵기, 장식 밀도, 가독성) 봤다.

### 방법
- `tools/client/scripts/gen_art_final.py` → `art_final_{world,items,menus,prog}_g{2,3}.yml` (1280×720 GUI 2 / 1920×1080 GUI 3). 결과 `resourcepack/build/screens/art_final/<part>_g<S>/`.
  - world: 8 지역 웨이스톤을 돌며 NPC·HUD(낮/저녁/밤/비)·대화 화면, 지역별 몬스터 10마리 줄(01_fields … 08_world_bosses)을 넓게 + 좌우 근접.
  - items: 밴드별 무기 A/B/C · 방어구 · 전설 · 기타 인벤토리 쪽 + 툴팁, 1~9 슬롯 1인칭/3인칭 들기, 땅에 떨어진 아이템(낮·밤), 착용 세트 앞/뒤, 마네킹 14체.
  - menus: 플레이어 명령 메뉴 24종 + 상점 5 + 자체 화면 8종(대화·선택·확인·위험·입력) + 바닐라 인벤토리·일시정지, 메뉴마다 호버 4칸.
  - prog: 진행도를 실제로 준 뒤(공명 레벨·업적·도감 이야기·칭호·평판·시즌 점수) 성좌 / 도감 4탭 / 업적 탭 / 칭호 / 평판 / 시즌.
- 서버 한 대 락이 길게 밀려 있어 서버 사본(포트 25591, 자체 락)으로 돌렸다. jar 와 팩은 짝으로(17.6) — 진행도 아이콘은 jar 안의 팩 목록으로 판정되므로 새 팩을 넣은 jar 로 돌려야 보인다.

### 판정
- HUD(나침반·지역 명판·HP/MP·레벨), 메뉴 틀(잉크 판 + 금 테 + 청록 보석), 툴팁, 대화 초상은 지역·시간·비와 관계없이 같은 언어로 읽힌다.
- 무기 A/B/C·전설·방어구 아이콘은 같은 외곽선(ink.1 1px)·같은 광원(왼쪽 위)·밴드 램프를 공유해 인벤토리에 섞어 놓아도 배치 경계가 보이지 않는다.
- 깨진 곳은 두 군데였다: (1) 전설 종망치 `last_toll` 이 `dawn_bell` 과 거의 같은 그림, (2) 진행도 메뉴 6종이 **바닐라 아이콘**(좀비 머리·상자·지도·마법책·종이·회색 염료)으로 떠서
  다른 메뉴와 완전히 다른 게임처럼 보였다(progression.md §7 모델 0개).

### 고친 것
- `last_toll` 아이콘(`tools/pack/art/weapons_b.py icon_last_toll`): 금 첨탑 + 한 단 어두운 고금색 종 + 어깨에서 입술까지 청록 지그재그 균열(먼 벽 gold.0). `dawn_bell` 과 실루엣·색·장식이 갈린다.
- 진행도 아이콘 전부(`tools/pack/art/progression_icons.py`, 스프라이트 `resourcepack/sprites/item/progression/`, 모델 `resourcepack/items/progression_icons.yml`):
  - 그린 것 65: 성좌 노드 13(`start_lit`, `normal|magic|rare|keystone_{lit,open,dim}` — 4/6/8각 별을 다각형으로 래스터, 켜짐 채움·고를 수 있음 윤곽·꺼짐 회색, 핵심 별은 전설 주황 고리 + 금 간 회색),
    별자리 문장 6(밤하늘 원판 + 금 테 + 성운 띠 + 별 잇는 선: 망치·등대·갈대피리·낙타·늑대·종탑), 도감 탭 4 + `_on` 4(같은 그림, 바깥 외곽선만 금빛) · `unknown` 쪽지 · 이야기 표지 5,
    업적 메달 동/은/금(리본 색이 등급마다 다름: 이끼·파랑·빨강) · `locked`(점선 원) · `secret`(자물쇠 메달) · 주제 아이콘(나침반, 오르는 화살표, 곡괭이, 악수, 균열 문, 감은 눈, 뿔 해골·왕관 해골·금 간 해골,
    모루, 말풍선, 동료 셋, 월계관 별, 길드 깃발, 마법서), 칭호 이름표 5, 시즌 꾸러미, 세력 문장 3, 평판 단계 칸 3.
  - 다시 그리지 않은 것 45(별칭): 이미 팩에 같은 사물이 있는 주제는 그 스프라이트를 가리킨다(금화 더미, 현상 증표, 공명 조각, 웨이스톤, 퀘스트 책, 보상 상자, 모래시계, 약초, 통나무, 낚싯대, 물약, 보석, 교차 검, 저울, 주머니).
    같은 주제는 인벤토리·퀘스트 일지·업적 어디서든 같은 그림이다.
  - `gui/achievement/gold` 는 등급 메달이자 콘텐츠 `icon: gui/achievement/gold`(경제) 이기도 하다 — 모델 하나라 금 메달로 그렸다.
- `menu.bg.constellation`(`tools/pack/gen/menus.py`): 고정 소켓 14개와 연결선을 지웠다(§7.2). 성운 띠와 별만 남은 하늘 위에 노드 아이콘이 자기 테두리를 가지고 놓인다.
- **성좌 연결선**(`tools/pack/art/progression_icons.py`): 노드 아이템은 별 + 방향마다 팔 하나를 겹친 합성 모델이다(`cmd_overlays`, 상태 규칙은 docs/modules/progression.md §7.3).
  팔 모델 `models/progression/constellation_link_<n|e|s|w>.json`(별 가운데 열 7·줄 7 에서 칸 밖 1px, z 7..7.25 로 별 뒤), 텍스처 `link_lit`(금 `gold.4`)·`link_open`(청록 `cyan.3`)·`link_dim`(`ink.6` 점선).
  두 노드의 반쪽 팔이 칸 사이 2px 틈 가운데서 만나 한 줄로 이어진다. `open` 별은 윤곽만 그리던 것을 속을 밤하늘색으로 채웠다(팔이 별 속으로 비치지 않게). 노드 아이템에 `oversized_in_gui: true`.

### 남은 것 (코드 쪽, 이 패스에서 Java 는 건드리지 않음)
- (해결) 성좌 노드 사이 연결선: 노드 아이템이 방향별 팔을 상태마다 그린다(위 성좌 연결선, UI 구멍 패스).
- (해결) 못 깬 업적의 주제 아이콘: `AchievementMenu` 가 `tier == 0` 이면 `IconState.dim` 을 건다(`gui/achievement/*` 는 `ui_states.yml` 의 회색 모델이 있다).
- **가장 큰 통합 구멍: 몬스터 몸체.** 지역 도감 줄(`bestiary_*`)에서 71종 중 장비 모델이 있는 14종 말고는 바닐라 몸체(거미, 엔더맨, 철 골렘, 슬라임,
  북극곰, 블레이즈, 마그마 큐브, 개구리…)가 그대로라, 손에 든 무기·방어구·메뉴의 완성도와 어긋난다. 팩에서 바닐라 엔티티 텍스처를 바꾸면 모든 지역이 함께 바뀌므로
  해법은 콘텐츠 `equipment.head/main_hand` 지역 모델(mob-visuals "남은 것")이다.
- (해결) NPC 이름표가 큰 모자·투구에 가리던 것: `nameplate.head-lift` 로 머리에 쓴 것마다 판과 표식을 올린다(docs/modules/npc_presentation.md §4.4.1).
- 플레이어가 클래스에 맞지 않는 방어구(뱅가드의 경갑·로브)를 입으면 플러그인이 벗겨 가방으로 돌린다 — 착용 검수는 세트마다 `rpgclass setclass` 로 클래스를 맞춘다. 착용 레벨보다 높은 방어구도 같은 식으로 벗겨진다(EquipmentManager LEVEL) — 착용 컷은 `rpgclass setlevel 100` 으로 찍는다. 마네킹은 이 검사를 받지 않아 14벌 줄 세우기(heavy 4 band · light 3 · robe 3 · 세트 4)가 그대로 입혀진다.
- `effect resistance 255` 를 걸어도 플러그인 피해는 들어와 늪에서 검수 캐릭터가 죽었다(지역 순회는 크리에이티브로 돈다).
- 대화 화면의 쪽 넘김 "계속" 버튼 모양이 응답 버튼의 "계속"과 다르다(사소).
- `/rpgnpc tp <npc>` 는 그 NPC 의 웨이스톤 청크가 로드돼 있어야 한다 — 검수 스크립트는 먼저 `spreadplayers` 로 웨이스톤에 간다.
- 하네스: `tools/client/session.py` 의 `/tmp/resona-qa-probe.png` 를 동시에 도는 세션이 같이 써서 반쯤 쓰인 PNG 를 읽는 일이 있다(러너에서 경로를 세션별로 바꿔 우회). 동시 서버·클라이언트가 많으면 클라이언트가 메모리 한도로 죽는다.
  팩을 다른 작업자가 다시 빌드해 글리프가 늘면 jar 속 `glyphs.json` 과 클라이언트 팩의 코드포인트가 어긋나 메뉴 배경이 **다른 메뉴의 배경**으로 뜬다
  (GUI 3 평판 창에 시즌 배경). 검수 때는 jar 에 넣은 그 팩 zip 을 `--pack` 으로 클라이언트에 준다(17.6 "짝으로").

## 열린 세계의 놀라움 — 월드 이벤트 · 보물 지도 · 수수께끼 · 변종 (diversity-world)

명세는 `docs/modules/diversity_world.md` §10 이다. 미리보기 한 장: `resourcepack/build/previews/diversity_world.png`.

- 3D 표시 모델 20종: `tools/pack/art/adventure_models.py` → `resourcepack/models/adventure/<name>.json`,
  아틀라스 `sprites/item/adventure_models/`, 선언 `items/adventure_models.yml`(id `adventure/<name>`).
  공명편 낙하(떨어지는 결정 `shard_fall`, 캐는 파편 `shard_node`), 불협 균열 `rift_tear`(수직 빌보드),
  상단 수레 `caravan_cart`, 보물 상자 `treasure_chest`, 종 수수께끼(`puzzle_bell`, `puzzle_bell_frame`, `listening_stone`),
  발판 `rune_plate_1..5`, 단서 비석 `clue_tablet`, 빛줄기(`beam_emitter`, `beam_mirror`, `beam_target`, `beam_blocker`, `light_beam`).
  모델마다 땅선은 파일 머리말의 표(Java 오프셋·배율 → 모델 y)를 따른다. 플러그인은 `adventure.fx.Displays` 로 띄운다.
- 2D 아이콘 49장: `tools/pack/art/adventure_icons.py` → `sprites/item/adventure/`, `items/adventure_icons.yml`.
  변종 전리품 21종(변종마다 하나, 원래 몬스터 실루엣 + 그 변종의 색·흠), 보물 지도 7장(말린 양피지 한 가족,
  지역마다 봉인·끈·주인의 흔적이 다름: 밀가루 손자국, 나무 번호, 물방울, 서리 물결, 번진 먹, 광산 화살표, 종탑 도면),
  모험 수첩 탭(+ 금테 `_on`), 이벤트·수수께끼·변종 종류, 모르는 항목 `?`, 요약, 보물 사용법.
- HUD·메뉴: `tools/pack/gen/adventure.py` → 나침반 표식 `hud.compass.event`(금 종 + 청록 울림 선)·`hud.compass.treasure`(양피지 쪽지에 빨간 X),
  모험 수첩 배경 `menu.bg.adventure`(금테 어두운 판, 탭 4칸 + 내용 4줄 + 요약 칸).
- NPC 스킨 9장: `tools/pack/art/adventure_skins.py`(npc_skins.py 의 `NPCS` 에 등록) → `textures/entity/npc/<id>.png`.
  떠돌이 상인 `wanderer_oso`(고글·가죽 앞치마 땜장이)·`wanderer_safira`(황토 머릿천 향신료 상인)·`wanderer_bello`(안경·지도 가방)·
  `wanderer_hera`(흰 쪽머리·남색 숄 골동품 노파), 상단주 `hans_grain`(들판)·`irma_timber`(녹슨 숲)·`karim_caravan`(사구)·
  `elsa_supply`(설원 누빈 겉옷)·`tun_herbs`(늪 두건). 미리보기 `resourcepack/build/previews/npc_skins/<id>.png`.
  이 9명은 `content/npcs` 가 아니라 `content/world_events` 의 `skin:`(·`slim:`)으로 쓰인다. 팩 검사(`tools/pack/rpack/skins.py`)는
  두 곳을 모두 보고, 체형(wide/slim)이 이벤트 정의와 다르면 오류를 낸다.
- 색: 공명·균열은 vio/teal 램프를 발광 면에만, 나머지는 재질 램프(나무·놋·강철·양피지). 공명편은 보라 결정 + 청록 반짝임,
  균열은 vio.4 중심에서 ink 가장자리로 번진다.

실제 클라이언트 검수(`tools/client/scripts/gen_adventure_impl.py`, 결과 `resourcepack/build/screens/diversity/world/impl/`,
`impl/retest/`, `impl/retest2/`)에서 확인한 것: 떨어지는 결정·파편 5개·균열·수레+상인 마네킹·종 틀 6개+듣는 돌·
발판 5장·빛줄기(거울에서 꺾임)·변종 발광이 모두 제 높이에 서고, 수첩 탭·툴팁·요약이 배경 칸에 맞는다.
검수에서 고친 것: 보물 지도를 든 채 종·거울·상인을 우클릭하면 지도가 펼쳐지던 문제(엔티티 클릭 직후 250 ms 동안 지도 열기 무시).
남은 사소한 것: 수첩 36번 칸의 놋쇠 나침반 장식이 빈 칸처럼 보일 수 있다.

## 빌드 다양성 — 공명 각인 · 교차 · 고유 효과 아트 (diversity-builds)

명세는 `docs/modules/diversity_builds.md` 이다. 미리보기 한 장: `resourcepack/build/previews/diversity_builds.png`.

- 2D 아이콘 49장: `tools/pack/art/builds_icons.py` → `sprites/item/builds/`, `items/builds_icons.yml`. 그리는 말은 기타 아이템 배치와 같다
  (16×16 행 글자, 자동 1 px ink.1 외곽선, 왼쪽 위 빛).
  공명 탁본 3단계(숯 탁본 → 청록으로 빛나는 문양 → 금 문양 + 붉은 밀랍 인장), 신화 유물 6종(직업마다 하나, 모두 mythic 장밋빛 발광:
  종루 쐐기·다섯 갈래 깃·식지 않는 운석·금 간 종추·매듭 쇠줄·열세 번째 부채살), 전설 장신구 6종(legendary 주황 테·구슬),
  장신구 세트 3벌 × 4(반지 둘·목걸이·유물, set 청록 포인트), 걸작 6종, 각인 메뉴 아이콘(`gui/engrave/element|form|extra|clear`),
  교차 홈 `gui/cross_socket`(금 고리와 보라 고리가 맞물림).
- 소환체 `fx/summon/*` 5장(메아리 화살·눈 부채·메아리 도깨비불·종 정령·태엽 방울새): 빌보드(Billboard.CENTER)로 뜨는 평면 스프라이트,
  반투명 가장자리는 `@알파` 램프. 원소 구슬 `fx/element/<원소>` 6장: 원소 각인을 낀 투사체가 원래 모델 대신 쓰는 빛 구슬.
- 메뉴 배경: `tools/pack/gen/builds_menus.py`(폰트 `resona:menu_builds`, `glyphs/menu_builds.yml`) →
  `menu.bg.engrave`(위 4번 칸 장식 받침과 금 팔, 금 줄기가 네 카드 칸 19·21·23·25 로 갈라지는 금테 받침대, 40번 둥근 "빼기" 홈)·
  `menu.bg.cross`(4번 칸 수정 테, 맞물린 고리 상감, 직업 탭 11–15 금 레일, 28–34·37–43 금테 7×2 격자).


## 엔드게임 고유 장비 외형 (gear-unique)

커밋 8ecbcc4 의 전설 무기·세트·신화 유물·시즌 장신구가 지역 공용 모델을 빌려 쓰던 것을 하나씩 고유 외형으로 바꿨다.
생성기: `tools/pack/art/gear_unique.py`(→ `items/gear_unique.yml`), 검수 시트: `resourcepack/build/previews/gear_unique/`.

- 무기 12종(`gear_unique_weapons.py`): 밴드 무기와 같은 히어로 키트·가족 틀(검방패·쌍단검·서책·종지팡이·사슬낫·채찍·부채)에
  이름 그대로의 물건을 얹었다(냄비 뚜껑 방패, 막사 문짝, 생선 칼, 까마귀 부리, 관측 일지, 압수 찬송가, 등대 장대, 상엿소리 요령,
  뱃사공 갈고리, 쥐불 부채, 닻줄 채찍, 합죽선). 손에 든 모습은 밴드 무기의 3인칭 규칙(날 앞, 넓은 면 옆, 주먹이 손잡이)을 그대로 쓴다.
- 신화 유물 6종(`gear_unique_relics.py`): 전설 장신구는 평면 아이콘이고 신화는 손·땅·액자에서 3D 물건이다(인벤토리는 16×16).
  등급 표시는 둘: 이야기에 붙은 장밋빛 발광 핵/균열, 물건에서 떨어져 떠 있는 장밋빛 조각(메아리 고리·불티·서리 알갱이).
- 장신구 9종(`gear_unique_icons.py`): 시즌 전설·헐거운 반지는 legendary 주황, 굴 광부 세트는 set 청록 포인트.
- 세트 방어구 2벌(`gear_unique_armor.py`, armor_band_* 에 등록): 늪 뱃사공(3D 삿갓, 도롱이, 잠방이·행전, 짚신 → `set_mire_boatman`),
  줄타기 패(3D 갓과 구슬 갓끈, 색동 소매 두루마기, 대님 바지, 미투리 → `set_tightrope_troupe`).


## 누락 아트·바닐라 문구 채우기 (missing-art)

`/rpgadmin validate`(·시작 자가 점검)가 "없음"으로 적던 글리프·모델과, 한국어 클라이언트에 남은 바닐라 기본 문구를 채운 작업.

| 무엇 | 파일 | 생성기 |
|---|---|---|
| 메뉴 배경 7장 `menu.bg.party_finder` · `guild_bank` · `guild_progress` · `guild_log` · `profession_mastery` · `rift` · `rift_leaderboard` (상자 6줄 176×221, 폰트 `resona:menu_extra`) | `resourcepack/glyphs/menu_extra.yml` | `tools/pack/gen/menus_extra.py` (칸 위치는 각 Java 메뉴의 `set()` 칸을 그대로 따름) |
| 탭 목록 로고 `tab.logo` 96×14 (ascent 13, 폰트 `resona:tab`) | `resourcepack/glyphs/tab.yml` | `menus_extra.py` `tab_logo` |
| 파티장 왕관 `icon.ui.party_leader` 9×8 (폰트 `resona:icons_extra`, 파티 HUD 이름 앞) | `resourcepack/glyphs/icons_extra.yml`, `sprites/icon/ui/party_leader.yml` | 손으로 그린 스프라이트 |
| 캐릭터 정보 `gui/stat/*` 11종, 튜토리얼 `gui/tutorial/*` 13종, 균열 `gui/rift/*` 10종, 꾸밈 상점 `gui/shop` | `resourcepack/items/polish_icons.yml`, `sprites/item/polish/` | `tools/pack/art/polish_icons.py` (+ `_stat`, `_tutorial`, `_rift`) |
| 도감 몬스터 초상 `gui/codex/mob/<id>` 99종(도감에 오르는 몬스터 전부) | `resourcepack/items/codex_portraits.yml`, `sprites/item/codex/mob/` | `tools/pack/art/codex_portraits.py` (+ `_a` 들판·녹슨 숲, `_b` 사구·설원, `_c` 늪·심연, `_d` 종탑·월드 보스·변종·희귀) |
| 파티 아이콘 다시 그림: 허브 `gui/feature/party`, 업적 `gui/achievement/party` | `tools/pack/gen/gui_icons.py` `PAINTED["party"]`, `tools/pack/art/progression_icons.py` | |
| 갑판장 대화 초상 `screen.portrait.deckhand` 48×48 | `resourcepack/glyphs/portraits.yml` | `tools/pack/gen/portraits.py` `deckhand_skin` (게임 속 NPC 엔티티가 없는 인물이라 초상용 스킨을 직접 칠함: 남색 털모자, 그을린 얼굴, 짧은 수염, 목에 감은 밧줄, 반쯤 감은 눈) |
| 바닐라 문구 덮어쓰기 | `resourcepack/src/assets/minecraft/lang/ko_kr.json` = `en_us.json` (같은 내용) | 손으로 씀 |

### 도감 초상 규칙
- 모든 초상이 같은 16×16 틀을 쓴다: 잉크 외곽선 + 모서리를 깎은 1텍셀 테, 테 금속 = 등급(일반 강철, 정예 금, 챔피언 보라,
  보스 금 + 붉은 모서리 보석, 월드 보스 금 + 청록 보석), 안쪽 12×12 바탕 = 지역 색(위 반은 밝게, 위·왼쪽 테 아래 1텍셀 그림자).
  지역 색: 들판 `dye_moss`, 녹슨 숲 `rust.0`/`ink.1`, 사구 `cyan.1/0`, 설원 `dye_indigo.1/0`, 늪 `set.1/0`(짙은 청록),
  심연 `vio.1/0`, 종탑 `legendary.1`/`cloth.1`(노을 호박 위 포도주색). 늪·종탑은 처음에 검은 바탕이었는데, 재·그을음·흑암 몸
  (잿빛 까마귀, 종지기, 침묵교단 두건, 가고일)이 바탕에 묻혀 밝은 바탕으로 바꿨다.
- 흉상은 14×14 모티프를 틀 위에 얹는다. 가운데 줄 아래는 테가 흉상을 자르고(어깨가 틀에서 끝남), 위쪽은 뿔·귀·모자 챙·관이
  테를 넘어 나올 수 있다 — 1배에서 초상마다 실루엣이 달라지는 이유.
- 각 초상은 게임 속 몸 브리프(docs/modules/mob_bodies.md §5)의 실루엣·재질·강조색 하나를 따른다. 변종(09)·희귀(10)는 원본 그림에
  브리프의 재채색·표식을 덧댄다(`variant(..., patch=[(줄, "??M??")])`, `?` = 원본 유지). 09·10 의 지역은 파일 안 지역 머리 주석에서 읽는다.
- 어두운 천·돌 몸은 한 톤으로 칠하지 않는다: 왼쪽 위 밝은 가장자리(`ink.6`) · 몸(`ink.4`/`ink.5`) · 오른쪽 그림자(`ink.2`/`ink.3`)
  세 톤(침묵교단 광신도·처형인, 가고일 날개 뼈대).
- 미리보기: `python3 tools/pack/art/codex_portraits.py --preview` → `resourcepack/build/previews/codex/`
  (`codex_portraits_x2.png`·`_x3.png` = 도감 칸 크기 GUI 2·3, `_zoom.png` = 8배 + 이름).
- 검수용 명령 `/rpgprog codex kills <player> <mob|all> <n>`(처치 수를 바로 정함)으로 모든 초상을 도감 창에 띄운다.

### 파티 아이콘
허브 버튼(`gui/feature/party`)은 사람 셋이 한 덩어리로 뭉쳐 보이던 마스크를 앞사람(밝고 온전) + 뒷사람(한 단 어둡고 앞사람
외곽선에 가려짐) 둘로 다시 그렸다. 업적(`gui/achievement/party`)은 회색 투구 셋이 아령처럼 읽히던 그림을, 머리 사이에 외곽선
2px 를 둔 세 사람(가운데 사람이 한 머리 크고 앞, 피부색 셋·머리색 셋, 빨강·초록·파랑 겉옷)으로 바꿨다.

### 바닐라 문구 (ko_kr · en_us 덮어쓰기)
게임 UI 말투(평서형, 짧게)로 덮는 키: 사망 화면(`deathScreen.title` "쓰러졌다", 하드코어 "여정이 끝났다", 점수 줄 두 키는 빈 문자열로
숨김, `respawn` "다시 일어나기", `titleScreen` "서버에서 나가기", 나가기 확인), 일시 정지(`menu.*`), 설정 첫 화면(`options.*` 항목 이름),
접속·접속 끊김·추방(`connect.*`, `disconnect.*`, `multiplayer.disconnect.*`), 발전 과제 알림(`advancements.toast.*`, 채팅 알림),
채팅 입력창·링크 확인(`chat.*`, `chat_screen.*`), 주변 플레이어 창, 소리 분류, 상자·작업대 제목, 바닐라 튜토리얼 알림.
`en_us.json` 은 영어 클라이언트에서도 같은 문구가 나오게 같은 내용이다. 경어체("~습니다", "~세요")는 남기지 않는다.

### 검수 기록
- 실제 클라이언트 GUI 2: 갑판장 대화 초상(HUD 대화 상자) `resourcepack/build/screens/polish/art/impl/run1_g2/01_deckhand_offer_first.png`.
- 실제 클라이언트 GUI 2: 도감 몬스터 1쪽 35장(틀·지역 바탕·흉상이 칸 크기에서 구별됨) `resourcepack/build/screens/polish/art/impl/run3_g2/03_codex_p1.png`.
- 도감 초상 99장 미리보기(GUI 2·3 칸 크기, 8배): `resourcepack/build/previews/codex/`.
- 검수 스크립트: `tools/client/scripts/gen_missing_art_impl.py` → `missing_art_impl_g2.yml`·`_g3.yml`
  (도감 1–4쪽, 캐릭터 정보, 업적, 파티·파티 찾기, 길드 금고·성장·기록, 숙련, 균열·순위, 튜토리얼, 탭 목록, 채팅, 발전 과제 알림,
  일시 정지·설정, 사망 화면, 추방 화면). 결과는 `resourcepack/build/screens/polish/art/impl/g2`·`g3`.
  공용 상자에서 클라이언트가 5분쯤 지나 메모리 부족으로 죽어서, 같은 단계를 짧은 두 부분 `_menus`·`_vanilla`
  (출력 `g2_menus`·`g2_vanilla` …)로도 만든다.

## 전투 숫자

- `tools/pack/gen/damage_font.py` 가 7x11 손그림 마스크 하나로 기울어진 숫자를 만든다. 색을 입히는(tint) 방식이 아니라 종류마다
  따로 칠한다: 속성 여섯 가지, 치명타(`crit`), 내가 입은 피해(`hurt`), 회복(`heal`). 글리프 이름은 `font.damage.<종류>.<글자>`.
- 치명타는 뾰족한 판(`font.damage.burst_s`/`burst_l`)을 뒤에 깐다. 판을 먼저 그리고 펜을 되돌려 숫자를 얹는다.
- 숫자끼리는 `KERN` 만큼 겹친다. `IndicatorText.Look` 의 값과 같아야 한다.
- 움직임은 `IndicatorMotion`: 적중은 좌우로 번갈아 튀고, 치명타는 내리꽂히고, 내 피해는 가라앉고, 회복은 떠오른다.

## 채찍 휘두르기

- 채찍은 평소 감겨 있다가 칠 때 풀려 뻗는다. 자세 7장을 `band_e.py` 의 `STRIKE` 에 (앞, 위) 좌표로 그리고,
  팔이 도는 각도(`FP_TILT`, `TP_LIFT`)만큼 되돌려 1인칭·3인칭 모델을 따로 만든다(`<id>_strike_fp0..6`, `_tp0..6`, 전용 아틀라스 `<id>_strike`).
- 휘두른 사람의 화면은 아이템 재사용 대기(`minecraft:cooldown`, 묶음 `resona:whip_strike`)로 자세를 고른다. 인벤토리는 건드리지 않는다.
  다른 사람에게는 장비 패킷의 `custom_model_data` 문자열 `strike_<n>` 으로 보낸다(`WhipMotion`).
- 새 채찍은 `band_e.coil()` 로 그리면 자세가 저절로 만들어진다.
- 모션과 스킬의 박자: 전체 길이의 2/7 에서 채찍이 끝까지 뻗는다(`WhipMotion.REACH` = `items.py` 의 `STRIKE_ENDS`). `lash` 그림의
  터지는 장면도 세 번째 장(2틱)이고, 적중 섬광은 끝이 닿을 때까지 기다린다. 스킬의 터짐·고리는 `delay: 2`(사슬은 3)로 맞춘다.
- 채찍 스킬은 선을 그리는 `drawn` 에 `arm: true` 를 단다. 빠지면 감긴 채로 이펙트만 나간다(`WhipMotionTest` 가 막는다).
  대상에게 잇는 사슬은 `actions` 에 둔다. `on_cast` 의 기준점은 시전자라서 뒤로 그려진다.
