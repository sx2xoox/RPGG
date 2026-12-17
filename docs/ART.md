# RESONA 아트 바이블 (Art Bible)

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
| material | `steel, bronze, wood, leather, cloth` 4단 (+ `crystal` = `cyan` 별칭) | 아이템·방어구 재질 |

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
| 인라인 아이콘 | 8×8 | 채팅·로어·메뉴 텍스트 안: `icon.stat/element/currency/ui`. ascent 7. |
| 상태/표시 아이콘 | 9×9 | 바닐라 하트 크기: `icon.status.*`, HUD 표시기. |
| 클래스 문장 | 16×16 (메뉴), 9×9 (인라인) | `icon.class.*` |
| HUD 자원 바 | 81×9 프레임 | 바닐라 하트/허기 줄 위치를 대체(핫바 좌/우 절반). |
| 스킬 슬롯 | 20×20, 재사용 대기 오버레이 18×18 × 9프레임 | `hud.skill.slot`, `hud.skill.cooldown_<0-8>` |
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

바탕은 모든 스타일 공통 `ink.1@242`. 한 줄 툴팁(높이 32)에서도 모서리가 겹치지 않는다(테두리 16 × 2 = 32).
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
