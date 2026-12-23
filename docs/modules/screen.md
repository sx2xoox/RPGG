# 화면 프레임워크 (`ui.screen`)

패키지 `gg.resona.ui.screen`. 바닐라 Dialog(서버 경고 "!" 아이콘이 붙는 창) 대신 쓰는 RESONA 자체 화면.
컨테이너 GUI(상자 6줄, 모루) 위에 **제목 한 줄로 그린 패널 배경 + 위치 지정 텍스트 + 슬롯 버튼**을 얹는다.
`ui.menu.Menu` 위에 만든 계층이라 메뉴 서비스(클릭 취소, 클릭 간격 120 ms, 메뉴 아이템 표식)를 그대로 쓴다.
ARCHITECTURE 규칙 9(Dialog API 금지)에 따라 플러그인 어디에도 `io.papermc.paper.dialog` / `showDialog` / `closeDialog` 가 없어야 한다.

```java
ScreenService screens = plugin.services().require(ScreenService.class);   // MenuService 가 만들고 등록
```

## 1. 구성

| 클래스 | 용도 |
|---|---|
| `Screen` | 화면 기반 클래스(상자 6줄). `compose(Canvas)` 로 배경·텍스트, `render()` 로 버튼 |
| `ConfirmScreen` | 확인/취소 2버튼 (아이콘, 제목, 본문, 하단 안내) |
| `ChoiceScreen` | 목록(한 쪽 5개, 이전/다음 쪽, 뒤로) |
| `DialogueScreen` | NPC 대화: 화자 이름판, 초상, 쪽 나눔 본문, 응답 1–4개 |
| `TextInputScreen` | 모루 이름 칸을 쓰는 글자 입력(검증 메시지, 확인/취소) |
| `Canvas` | 제목 컴포넌트 조립기: 글리프와 텍스트 줄을 픽셀 좌표에 배치 |
| `Grid` | 좌표 상수(패널, 슬롯, 텍스트 줄 위치) |
| `Art` | 아트 에셋 이름과 GUI 전용 아이템(`icon`, `blank`, `display`) |
| `text.FontMetrics` / `TextLayout` / `Span` | 폭 표, 줄바꿈, 말줄임, 쪽 나눔 |
| `text.Josa` | 받침에 따른 조사(을/를, 이/가, 은/는, 으로/로): 화면 문구에 "을(를)" 같은 병기를 쓰지 않는다 |
| `ScreenPreview` | 관리자 명령 `/rpgscreen <종류> [플레이어]`(별칭 `rscreen`, 권한 `resona.admin`): 모든 화면 종류를 견본 내용으로 연다(§7) |

## 2. 사용법

### 확인 창
```java
ConfirmScreen.builder(player)
        .frame(Screen.Frame.INVENTORY)              // FULL 은 인벤토리가 빈 경우(대기 상태)만
        .title(Messages.get("x.title"))
        .icon(itemStack)                            // 선택: 가운데 장식 칸
        .medallion(Art.crest("vanguard", Art.CrestAt.MEDAL), false, tooltip)   // 선택: 아이콘 대신 메달 + 문장(true = 위험)
        .heading(Messages.get("x.heading"))
        .body(Messages.get("x.body"))
        .note(Messages.get("x.note"))               // FULL: 아래 패널, INVENTORY: 본문 뒤
        .confirm(Messages.get("x.ok"), Art.Style.PRIMARY, p -> doIt(p))   // DANGER = 붉은 판
        .cancel(Messages.get("x.cancel"), p -> back(p))                    // Esc 도 이것
        .build().show();
```

### 목록
```java
new ChoiceScreen(player, Screen.Frame.INVENTORY, title, intro, List.of(
        new ChoiceScreen.Option(icon, label, valueRightAligned, tooltipLines, p -> pick(p))), p -> back(p)).page(0).show();
```
- 양 날개(x -57 / 182)에 `screen.wing` 판. 5줄: 홈 막대 위 0열 뒤로(이전 화면이 없으면 닫기 아이콘과 "닫기") + 라벨(1–5열), 쪽이 둘 이상이면 6열 이전 · 7열 쪽 번호(`ui.screen.page_short` "1/2", 18 px 칸) · 8열 다음.
  화살표 받침은 갈 곳이 있을 때만 그린다(첫 쪽에 빈 받침 없음). 쪽 번호는 머리줄이 아니라 화살표 사이에 쓴다.

### 대화 화면 (npc 모듈)
```java
DialogueScreen.builder(player)
        .speaker(Messages.get("npc.bron.name"))            // 왼쪽 위 이름판 (Galmuri11)
        .role(Messages.get("npc.bron.role"))               // 오른쪽 위 작은 글씨 (쪽 번호와 함께)
        .portrait("bron")                                  // 글리프 screen.portrait.bron (없으면 screen.portrait.unknown)
        .text(Messages.get("npc.bron.talk.mine"))          // 길이 제한 없음: 자동 줄바꿈 + 쪽 나눔 + "계속"
        .response(DialogueScreen.Response.of(Messages.get("npc.bron.ask.mine"), p -> next(p)))
        .response(new DialogueScreen.Response(label, tooltip, icon, p -> ...))     // 최대 4개
        .response(DialogueScreen.Response.advance(p -> next(p)))   // 다음 장면으로만 넘기는 "계속": 쪽 넘김과 같은 화살표 배지
        .onClose(p -> {})                                  // Esc · 마지막 쪽 "닫기"
        .build().show();
```
- 본문은 x 2..230, 첫 줄 위 22, 줄 간격 12. 7줄이 한 쪽. 마지막 쪽은 응답 수만큼 줄이 줄어든다(0–1개 7줄, 2개 5줄, 3개 4줄, 4개 2줄).
  긴 글은 **문장 단위**로 쪽을 나눈다: 남은 글이 마지막 쪽에 안 들어가면, 다음 쪽은 7줄 안에 들어가는 가장 긴 "온전한 문장들"을 가져가고
  (문장 끝 . ? ! … 따옴표 뒤 공백 — 줄 가운데여도 된다), 쪽마다 따로 줄을 바꾼다. 한 문장이 7줄보다 길 때만 줄 단위로 자른다.
  머리띠 오른쪽의 쪽 수(1/3)는 잘리지 않는다 — 긴 역할 글이 먼저 줄어든다.
  빈 줄로 쪽을 시작하지 않는다. 마지막 쪽에 응답과 남은 줄을 둔다. 쪽 사이 이동은 맨 아래 줄 "계속"(`gui/arrow_next` 배지 + 띠 끝 ›). 말만 넘기는 응답도 `Response.advance` 로 같은 모양을 쓴다(ART §17.9).
- 응답은 아래 줄부터 위로 쌓이는 선택지 판(`screen.option`, 줄 전체가 클릭 영역). 라벨은 x 28..165(한글 약 13자).
- 초상은 48×48 글리프 `screen.portrait.<id>`(위 23, x -56)로 `resourcepack/glyphs/` 에 선언하면 자동으로 쓰인다.

### 글자 입력
```java
TextInputScreen.builder(player)
        .title(title).label(fieldLabel).prompt(prompt).subject(iconItem)
        .validator(s -> s.isEmpty() ? Messages.get("x.empty") : ok(s) ? null : Messages.get("x.bad"))
        .confirmLabel(..).cancelLabel(..)
        .onSubmit((p, text) -> ...).onCancel(p -> ...)
        .coverInventory(true)              // 기본 true: 인벤토리 자리까지 패널(대기 상태 전용)
        .build().show();
```
- `coverInventory(true)` 라도 플레이어가 아이템을 들고 있으면 `build()` 가 인벤토리 변형으로 바꾼다(들고 있는 아이템이 패널 글자 위에 그려지기 때문).
- 인벤토리 변형에서 안내문(prompt)은 0번 칸 툴팁에 들어간다. `subject` 를 주지 않으면 0번 칸에 `gui/info` 판을 보여 준다(빈 틀 대신, 마우스를 올리면 안내문).
모루 칸: 0 = 대상(이름 칸을 켜는 GUI 전용 아이템), 1 = 취소, 2 = 확인. 입력 중에는 2번 칸이 검증 결과를 보여 주고(통과 시
확인 아이콘, 실패 시 잠금 아이콘 + 이유), 실패한 확인 클릭은 저음과 함께 이유를 패널에 띄우고 입력한 글자는 그대로 둔다.
최대 50자, 경험치 비용 0.

### 직접 만드는 화면
```java
final class MyScreen extends Screen {
    MyScreen(Player p) { super(p, Frame.INVENTORY); }
    @Override protected void compose(Canvas c) {
        header(c, Messages.get("x.title"), Messages.get("x.right"));
        c.glyph(Art.seat(5, false), Grid.slotX(0));
        c.text(fonts.body(), Grid.rowTop(5), Grid.slotX(1) + 3, Messages.get("x.label"), Canvas.Align.LEFT, 120);
        block(c, wrap(Messages.get("x.body"), Grid.TEXT_WIDTH), Grid.BODY_FIRST, Grid.bodyTop(5), Grid.TEXT_LEFT, Canvas.Align.LEFT);
    }
    @Override protected void render() {
        set(Grid.slot(5, 0), action(Art.icon("gui/back", label, List.of()), ctx -> back()));   // 한 번만, 다른 화면으로
        set(Grid.slot(2, 4), toggle(Art.icon(...), ctx -> { state++; reopen(); }));         // 제자리 갱신
    }
    @Override protected void onEscape() { back(); }
}
```
- `action`: 화면을 떠나는 버튼. 한 번 열린 화면에서 한 번만 실행되고, 처리기가 다른 화면을 열지 않았으면 화면을 닫는다.
- `toggle`: 제자리 변경(선택, 쪽). `reopen()` 으로 다시 그린다(커서 위치 유지).
- 소리: 클릭 하나에 소리 하나. `action`/`toggle` 은 처리기 안에서 `sound(...)` 를 부르면 그 소리만, 안 부르면 기본 딸깍(0.35 / 1.4)만 난다(`MenuService` 의 일반 딸깍과 겹치지 않음).
- `pager`: 쪽 넘김·이전/다음 화살표용 `toggle`. 일반 딸깍 소리 대신 책장 넘김 소리 하나만 낸다.
- `noPage(prev)`: 쪽 목록의 끝. 화살표 자리를 비우지 않고 회색(`dim`) 화살표 + "첫 쪽이다/마지막 쪽이다" 툴팁 + 거부음.
- `disabled`: 못 누르는 판·잠긴 칸·현재 선택. 툴팁(왜 안 되는지 적을 것)은 보이고, 누르면 낮은 "거부" 음(베이스 노트) 하나만 난다. 모든 거부 처리기는 `Button.silent` 로 만들어 `MenuService` 의 일반 딸깍 소리와 겹치지 않게 한다.
- `span` / `spanRow`: 넓은 판·선택지 줄처럼 여러 칸에 같은 버튼(빈 아이템 `Art.blank` 에 툴팁).
- `wrap` / `fit` / `block` / `header`: 텍스트 도우미. 문자열은 언어 파일 + `<c:팔레트>` 만(규칙 4).

## 3. 동작 규칙

- **스레드**: `show()` 는 어느 스레드에서 불러도 주 스레드에서 연다. 버튼 처리기는 주 스레드.
- **연타·지난 화면 방지**: 플레이어마다 현재 화면과 세대 번호. 다른 화면이 열리면 이전 화면의 버튼은 무시된다.
  화면 동작 간격 250 ms(메뉴 서비스 120 ms 와 별도). 일반 좌/우/Shift 클릭만 받고 숫자 키·더블클릭·드래그는 막는다.
  창이 바뀌는 순간 Esc가 겹치면 바닐라 서버는 새 창을 닫지만 화면에는 남는다(버튼이 아이템처럼 집힘). `MenuService.onStaleClose` 가 그 창을 화면에서도 닫는다.
  외부 코드는 `screens.token(p)` / `screens.isCurrent(p, token)` 로 비동기 작업 뒤 화면이 그대로인지 확인할 수 있다.
- **닫힘**: Esc/인벤토리 키 → 다음 틱에 `onEscape()`(확인 창 = 취소, 대화 = onClose). 다른 화면으로 교체 → 아무것도 안 함.
  플러그인이 닫음(`ScreenService.close`) → 조용히 끝. 사망·순간 이동 등 → 다음 틱 `onInterrupted(reason)`. 접속 종료 → 정리만.
- **진짜 아이템 없음**: 모든 칸은 `Keys.MENU_ITEM` 표식이 있는 GUI 전용 아이템. 모루 화면이 닫힐 때 위쪽 칸을 비워 바닐라가
  아이템을 돌려주지 않는다. 플레이어 인벤토리 클릭도 화면이 막는다.
- **대기 상태(limbo)**: 인벤토리가 비어 있으면 `Frame.FULL` 로 인벤토리 자리까지 패널을 덮어 아래 패널에 안내 문구를 쓴다.
  인벤토리에 물건이 있는 플레이어에게는 `Frame.INVENTORY`(기본 인벤토리가 보이는 T자 패널).

## 4. 좌표와 글꼴

좌표는 상자 GUI 왼쪽 위 기준 GUI 픽셀(`Grid`). 패널은 x -64..239(304 px), 상자 바깥 양옆 64 px 날개까지 쓴다.
1280×720 GUI 3(426×240)에서도 들어간다. GUI 4 이상은 클라이언트가 화면 크기에 맞게 낮춘다.

| 위치 | 값 |
|---|---|
| 슬롯 (r, c) 칸 왼쪽 위 | (7 + 18c, 17 + 18r) — `Grid.slotX/slotY` |
| 머리줄 | 제목(Galmuri11, 기본 금색) 위 5, 가운데 x 88, 양옆 장식 · 오른쪽 작은 글씨(muted) 위 6, 오른쪽 끝 x 230 |
| 본문 줄(위쪽 패널) | 위 22 + 12k (22..118) — `Grid.bodyTop(k)` |
| 슬롯 줄 가운데 | 위 22 + 18r (22, 40, 58, 76, 94, 112) — `Grid.rowTop(r)` |
| 아래 패널(FULL) | 위 142..202, 6줄. 텍스트 x -54..230 |
| 레일(FULL) | y 125..138. 바닐라 인벤토리 라벨("Inventory"/"인벤토리", (8,128))은 클라이언트가 ARGB `0xFF404040`, 그림자 없이 그린다. 인벤토리를 덮는 패널에서는 가리킬 것이 없으므로 왼쪽 **점판암 명판**(얼굴색이 정확히 `#404040` = 팔레트 `label.0`, x 5..60 + 뾰족 끝 4 px, 글자 줄 129..136 평면)이 라벨을 삼킨다: 어느 언어로든 글자가 보이지 않는다. 오른쪽 명판은 대칭 장식. 인벤토리가 보이는 패널(`INVENTORY`, `input_inventory`)은 ART 규칙대로 놋쇠 이름판 위에 라벨이 보인다 |
| 모루 | 이름 칸 (59..168, 20..35) 투명 구멍, 칸 (27, 76, 134 × 47), 아래 패널 줄 위 94..142, 레일 y 70..81 |

**텍스트 글꼴**: OFL 픽셀 글꼴 Galmuri(npm `galmuri` 2.40.3, 원본 그대로) — 본문 Galmuri9(10 px, 한글 9×9, 전진 10),
제목 Galmuri11(12 px, 한글 11 px, 전진 12). 리소스팩 `assets/resona/font/screen/` 에 TTF와 라이선스(`galmuri_ofl.txt`)를 넣는다.
**줄 위치는 글꼴로 정한다**: 줄마다 `shift` 가 다른 `ttf` 제공자를 가진 글꼴 `resona:screen/<face>_<top>` 하나씩.
가로 위치는 기존 `resona:space` 글꼴로 펜을 옮긴다.
- 원본: `resourcepack/fonts/screen/fonts.yml` (face별 파일, 크기, 줄 위 목록). 새 줄 위가 필요하면 여기에 추가.
- 빌드(`tools/pack/rpack/ttf.py`)가 TTF의 cmap/hmtx 를 직접 읽어 **폭 표**를 만들고(`plugin/src/main/resources/screen_fonts.json`,
  같은 폭이 이어지는 구간 [시작, 끝, 폭]) 플러그인은 이 표로 줄바꿈·가운데 정렬을 픽셀 단위로 정확히 계산한다.
- 줄바꿈: 띄어쓰기 단위, 한 줄보다 긴 어절은 음절 사이에서 자른다. 닫는 문장부호는 줄 머리에, 여는 괄호는 줄 끝에 오지 않는다.
  `\n`(`<newline>`)은 강제 줄바꿈. 글꼴에 없는 글자는 `?` 로 측정·표시(✓ ✕ 없음; ★☆·…▸▶◀→■◆「」 있음).
- 색은 팔레트(`<c:…>`), 굵게는 글자마다 +1 px(폭 표가 반영). 어두운 패널 위에서는 `dim` 색을 쓰지 않는다.

## 5. 아트 에셋 (이름 고정 — 화가는 그림만 바꾼다)

모두 `tools/pack/gen/screens.py` 가 그리고 `resourcepack/glyphs/screen.yml`(단일) / `screen_rows.yml`(슬롯 줄용, `@r1..@r5` = 18 px씩 아래)에 선언.
글꼴 `resona:screen`. ascent = 13 − (GUI y 위치).

| 글리프 | 크기 | 위치 | 설명 |
|---|---|---|---|
| `screen.frame.full.l` / `.r` | 152×222 ×2 | x -64 / 88, y 0 | 인벤토리까지 덮는 패널: 금테 + 모서리 보석·금사 장식, 머리줄 바닥(y 4..15, 금 실선 16), 위 판, 레일(가운데 마름모 메달 + 좌우 대칭 점판암 명판 두 개, 금사), 아래 판 |
| `screen.frame.inventory.l` / `.r` | 152×222 ×2 | 〃 | 위 넓은 패널 + 기본 인벤토리(라벨 판, 칸) |
| `screen.frame.input.l` / `.r` | 152×166 ×2 | 〃 (모루) | 모루 전체 패널, 이름 칸 구멍, 칸 3개, 레일(점판암 명판 두 개 + 메달), 아래 패널 |
| `screen.frame.input_inventory.l` / `.r` | 152×166 ×2 | 〃 | 모루 + 기본 인벤토리 |
| `screen.title.flourish.l` / `.r` | 46×12 | 제목 양옆(간격 4) | 제목 장식: 글자 쪽 보석 마름모 + 가늘어지는 금사 + 끝 보석. `Screen.drawHeader` 가 자리를 재서 놓는다 |
| `screen.title.flourish_short.l` / `.r` | 16×12 | 〃 | 제목이 길어 46 px 가 안 들어갈 때 |
| `screen.speaker` | 130×16 | x -60, y 2 | 대화 화자 이름판(금테 + 어두운 안쪽 선, 오른쪽 끝 뾰족, 보이는 부분 x -56부터). 이름은 x -49, 폭 104, 제목 글꼴 금색 |
| `screen.well` | 18×18 | slotX, 줄 | 오목한 칸 |
| `screen.seat` / `screen.seat.active` | 18×18 | slotX, 줄 | 볼록한 버튼 받침 / 선택됨(청록 밑줄) |
| `screen.ornate` | 28×28 | slotX − 5 | 강조 칸 장식 틀 |
| `screen.button.3` / `.5` (+`.primary`, `.danger`, `.disabled`) | 54 / 90 × 18 | 첫 칸 slotX | 넓은 버튼 판(양끝 징). primary = 금, danger = 붉은 테, disabled = 무광 강철. 라벨은 판 가운데 rowTop |
| `screen.option` / `screen.option.selected` | 164×18 | x 6 | 선택지 줄(왼쪽 아이콘 칸 + 오른쪽 갈매기 표) |
| `screen.choice` / `screen.choice.selected` | 82×18 | 첫 칸 slotX (4칸 + 10 px) | 고르기 판(시작 무기 등): 0..17 아이콘 칸, 라벨 x +21 폭 57, 오른쪽 위 테 보석(선택 = 청록 + 밑줄) |
| `screen.navbar` | 164×18 | x 6 | 버튼 줄 뒤 홈 막대(`Art.navbar(row)`) |
| `screen.card.l` / `screen.card.r` | 145×36 | x -58 / 90 | 직업 카드(두 슬롯 줄). 안쪽 끝에 문장 자리(어두운 홈 + 금 입술), y 18 새김선 |
| `screen.card.l.selected` / `.r.selected` | 145×36 | 〃 | 고른 캐릭터 카드: 판 가장자리 안쪽 금테, 청록 새김선 + 청록 보석(선택 화면) |
| `screen.crest.empty` / `screen.crest.locked` (+ 변형) | 32×32 | 직업 문장과 같음 | 빈 슬롯(속 빈 방패 + 금 십자) / 잠긴 슬롯(강철 테 방패 + 자물쇠) |
| `screen.card.accent` | 2×24 | 카드 바깥 끝, 카드 위 + 6 | 직업 색 막대(tint, 지금은 안 씀) |
| `screen.crest.<class>` (+`@card2`, `@banner`, `@medal`) | 30×32 | 카드 0줄 y 19 / 카드 2줄 y 55 / 깃발 x -46 y 32 / 메달 x 72 y 25 | 직업 문장 방패(`gen/screen_crests.py`): 금테, 직업색 바탕, 위 청록 보석, 뱅가드 대검 · 윈드체이서 엇갈린 화살 · 아르카나 수정 지팡이 · 오라클 금 간 종과 울림 호. `Art.crest(id, CrestAt)` |
| `screen.medallion` / `.danger` | 46×46 | x 65, y 18 | 확인 창 가운데 메달(금 고리, 징 8개). danger = 보라 징 + 붉은 안쪽 고리(삭제). 안에 문장 |
| `screen.facts` | 228×37 | x 2, y 32 | 직업 상세 사실 판(줄 위 34/46/58, 점선 구분) |
| `screen.table.l` / `.r` | 142×61 ×2 | x -54 / 88, y 140 | 아래 패널 비교 표: 머리줄 위 142 + 금선, 줄무늬 줄 154..190 |
| `screen.divider@y<top>` | 252×5 | x -38 (`Art.DIVIDER_X`) | 본문 줄 자리의 장식 구분선 |
| `screen.portrait.frame` | 56×60 | x -60, y 19 | 초상 틀(모서리 보석, 쐐기돌) |
| `screen.wing` | 52×105 | x -57 / 182, y 19 | 목록 화면의 빈 날개 판(한 단 낮은 홈, 흐린 금 안쪽 선, 금 척추 + 마름모 + 보석 메달). 좌우 같은 그림 |
| `screen.portrait.unknown` / `screen.portrait.<id>` | 48×48 | x -56, y 23 | 초상(기본: 두건 실루엣) |
| `screen.banner.<ramp>` | 56×104 | x -58 또는 178, y 18 | 직업 색 깃발(금실 테두리, 수놓은 마름모 3개, 술, 보석 끝 막대). hp, uncommon, rare, set |
| `screen.emblem.<class>` | 16×16 | 깃발 x + 20, y 40 | 작은 직업 문장(`gui/class/<id>` 사본, 예전 배치용) |

**한 글리프는 256×256 을 넘을 수 없다**(클라이언트 글리프 아틀라스 한 장). 넘으면 클라이언트가 그 글자를 버리고 빈 네모(tofu, 위 줄 높이)
를 그리며 전진폭도 틀어져 뒤 글자가 모두 밀린다. 그래서 패널·표는 반쪽으로 나눈다. `screens.py` 가 빌드 때 이를 검사한다.

색 의미(ART.md): 금 = 제목·주 버튼, 청록 = 공명/플레이어 쪽 선택(고른 무기, 선택 보석), 보라 = 적·위험(삭제 메달 징)만.
직업 이름은 직업색(뱅가드 hp, 윈드체이서 uncommon, 아르카나 rare, 오라클 set), 라벨은 muted, 값은 text.

아이템 모델: `screen/blank`(투명 — 툴팁만 있는 칸), `screen/option`(목록 글머리표). 버튼 아이콘은 기존 `gui/*`(back, arrow_prev/next,
confirm, cancel, close, slot_locked) 를 쓴다. 바닐라 재스킨: `container/anvil/text_field(_disabled)` 를 잉크색으로(모루 이름 칸이 패널 구멍 안에 보인다).

### 캐릭터 생성 · 삭제 화면 배치 (`clazz.select`)

- 관리자 명령 `/rpgselect [플레이어]`(별칭 `rselect`, 권한 `resona.admin`): 접속 중인 플레이어를 캐릭터 선택(대기 상태)으로 보낸다(검증용).
- **직업 목록**(`ClassListScreen`, FULL): 0–1줄 / 2–3줄에 나비 모양 카드 두 쌍(왼쪽 x -58, 오른쪽 x 90, 가운데 x 88 대칭).
  문장은 카드 안쪽 끝, 이름(제목 글꼴, 직업색)·별칭(본문)은 바깥쪽. 클릭 영역 0–3열 / 5–8열(4열은 틈). 4줄 안내 문장,
  5줄 navbar + 뒤로(0열, 라벨 1열부터) + 쪽 화살표(6/8열, 쪽 수 7열, 쪽이 둘 이상일 때). 아래 패널은 비교 표(직업·역할·주 능력치·난이도)와 각주.
- **직업 상세**(`ClassDetailScreen`): 왼쪽 날개 깃발 + 문장, 별칭(위 22), 사실 판(역할 | 난이도, 주 능력치 | 방어구, 전직 — 값 x 62, 둘째 열 라벨 x 162 · 값 x 196),
  "◆ 시작 무기"(위 70), 4줄 고르기 판 두 개(0열, 5열), 5줄 뒤로 · 이전 · "이 직업으로"(5칸 primary) · 다음. 아래 패널은 설명 + 고른 무기 요약(청록).
- **캐릭터 선택**(`CharacterSelectScreen`, FULL, 대기 상태): 직업 목록과 같은 나비 카드 4장이 한 쪽(0–1줄 / 2–3줄). 문장 자리는
  캐릭터의 직업 문장, 빈 슬롯 `screen.crest.empty`(금 십자), 잠긴 슬롯 `screen.crest.locked`(자물쇠). 카드 이름(제목 글꼴, 위 21/57)과
  정보 줄(본문, 위 40/76: "Lv.1 · 3분 38초", "슬롯 Ⅱ · 비어 있음", "슬롯 확장 필요"). 고른 캐릭터는 `screen.card.*.selected`.
  4줄: 안내 문장, 열린 슬롯이 넷을 넘으면 0/8열 쪽 화살표. 5줄: 0열 나가기(접속 종료) · 2–6열 "게임 시작"(5칸 primary, 고른 캐릭터가 없으면
  disabled "캐릭터 미선택") · 8열 삭제(고른 캐릭터가 있을 때). 아래 패널: 고른 캐릭터 표(직업 Lv · 별칭 / 레벨 | 공명 레벨 / 플레이 시간 | 마지막 접속 /
  역할 / 주 능력치 | 방어구) + 각주, 고른 캐릭터가 없으면 가운데 환영 문장. 고르지 않은 카드 클릭 = 고르기(제자리 갱신),
  고른 카드 다시 클릭 = 시작, 빈 슬롯 = 직업 목록, 잠긴 슬롯 = 표시만. Escape · 끊김은 2틱 뒤 다시 연다(대기 상태 유지).
- **생성 확인 / 삭제 확인**(`ConfirmScreen` + 메달): 가운데 메달 속 문장, 아래 줄 위 70부터 이름·요약, 아래 패널 안내는 세로 가운데.
  삭제는 danger 메달과 danger 버튼, 이어서 모루 입력 화면(직업 이름 입력).

## 6. 한계

- 텍스트는 정해진 줄 위(`fonts.yml`)에만 놓을 수 있다. 새 위치마다 글꼴 제공자가 하나 늘고, 클라이언트는 제공자마다 TTF를 따로
  읽는다(Galmuri9 약 4.6 MB, Galmuri11 약 5.4 MB 메모리). 지금 본문 20줄 + 제목 3줄(위 5, 21, 57 — 57 은 직업 카드 아래 줄 이름) ≈ 110 MB(클라이언트 네이티브 메모리).
  줄을 늘리기 전에 기존 줄 위를 쓸 수 있는지 먼저 본다. 팩 크기는 TTF 두 개로 약 1.5 MB 늘었다.
- 한 줄 길이: 본문 패널 전체 폭 284 px ≈ 한글 28자, 대화 본문 228 px ≈ 22자, 응답 라벨 ≈ 13자, 3칸 버튼 라벨 ≈ 4자, 5칸 ≈ 8자.
  넘치면 `fit` 이 말줄임표로 자른다(제목·라벨) 또는 줄바꿈(본문).
- 마우스 오버로 패널 글자를 바꿀 수 없다(제목은 열 때 정해짐). 오버 정보는 아이템 툴팁으로.
- 칸 위 마우스 강조는 26.4 클라이언트가 제목(패널 전체) **다음에** 그리므로 서버가 막을 수 없다. 그래서 강조 스프라이트를 채움 없는 금 모서리 괄호로 바꿨다(ART §15, §17): 칸 줄 가운데(`rowTop`)에 놓인 글자는 건드리지 않고, 본문 12 px 줄(`bodyTop`)이 칸 위를 지날 때만 괄호 끝 몇 픽셀이 겹친다. 글자는 칸이 비어 있는 자리라도 버튼 칸 위에 놓지 않는다. 넓은 판의 클릭 영역은 칸 단위.
- `Frame.FULL` 은 플레이어 인벤토리를 가리므로 인벤토리가 빈 상태에서만 쓴다(아이템이 가려진 채로 클릭될 수는 없다: 화면이 막음).
- 모루 화면 이름 칸은 바닐라 위젯이라 글자색·글꼴이 바닐라다. 첫 글자 입력 전에는 대상 아이템의 이름(빈 문자열)으로 시작한다.

## 7. 검증

- 미리보기: `/rpgscreen <종류> [플레이어]` — `dialogue`(3쪽 긴 대화 + 초상 + 응답 4개: 1 짧은 대화, 2 목록, 3 글자 입력, 4 선택 알림),
  `dialogue_short`, `dialogue_end`, `choice`(7곳 2쪽, 고르면 이동 확인 → 취소 시 같은 쪽으로), `confirm`, `danger`, `input`, `input_full`(아이템을 들고 있으면 인벤토리 변형으로 열린다).
  입력한 글자는 `Placeholder.unparsed` 로만 채팅에 넣는다(MiniMessage 태그 주입 불가).
- 단위 테스트: `plugin/src/test/java/gg/resona/ui/screen/TextLayoutTest.java` (폭 표, 줄바꿈, 말줄임, 쪽 나눔, 문장 끝 쪽 나눔), `DialoguePagingTest.java` (문장 단위 대화 쪽 나눔),
  `.../text/JosaTest.java` (을/를, 으로/로).
- 실제 클라이언트: `tools/client/scripts/screen_{a..e}_*.yml` (1280×720 GUI 2·3, 1920×1080 GUI 2·3·4, 계정 ScreenQAA..E — 새 계정이어야 한다).
  선택 → 목록 → 상세(더블 클릭, 무기, 툴팁, 넘기기) → 생성 확인(Escape, 뒤로, 더블 클릭) → 월드 → `/rpgscreen` 미리보기 전부 → `/rpgselect` → 삭제(잘못된 이름, 바른 이름).
  `python3 tools/client/session.py --script tools/client/scripts/screen_a_1280_g2.yml --deploy-plugin`
