# HUD 대화창 (`hud.dialogue`)

NPC 대화를 상자 화면(컨테이너) 대신 **게임 화면 위에 그리는 HUD 상자**로 보여 준다. 사용자 결정(2026-12-18): 대화 중에
상자 화면 아래 "가방"(플레이어 인벤토리)이 보이지 않아야 한다. 대화창은 팩 글리프로 그리고, 커서 없이 키로 조작한다.
물건을 옮기는 화면(상점·보관함·제작·강화·보상 고르기)은 지금처럼 상자 화면으로 남는다.

관련 문서: `hud.md`(액션바 줄 좌표계, 알림), `screen.md`(상자 화면 프레임워크), `npc.md`·`npc_presentation.md`(대화
데이터·초상화), `DESIGN_GUIDE.md`, `ART.md` §6·§9·§13, `WRITING.md`(대사 문체).

- 시제품: `gg.resona.hud.dialogue.DialogueProbe`(관리자 전용 `/rpgdlgproto`), 시험 팩
  `tools/client/scripts/dialogue_proto/gen_proto_pack.py`, 클라이언트 스크립트 `tools/client/scripts/dialogue_proto/`.
  RUNTIME 트랙이 지운다(§15.3).
- 검증 화면: `resourcepack/build/screens/dialogue/proto/<크기>_g<배율>/`.

---

## 0. 결정 요약

| 항목 | 결정 | 근거(§2) |
|---|---|---|
| 그리는 수단 | **액션바 한 줄**. 높은 ascent 의 비트맵 글리프 + 새 높이의 Galmuri 줄 폰트 | 26.4 클라이언트에서 GUI 2·3·4, 1280×720·1920×1080 확인 |
| 상자 위치 | 화면 아래 중앙, 핫바·경험치 숫자 바로 위. 선택지 상자는 그 위 오른쪽 | 핫바·경험치와 겹치지 않음, 채팅과는 왼쪽 아래가 겹침(채팅이 위) |
| 입력 | F·좌클릭·우클릭(NPC) = 넘기기·다음·확인, 1–4 = 선택지(같은 번호 한 번 더 = 확인), 휠 = 위·아래, Shift = 떠나기 | §2.2 |
| 이동 잠금 | `setWalkSpeed(0)` + 점프 수정자. 속성 수정자만 쓰면 화면이 확대된다 | §2.3 |
| 타자 효과 | 서버가 틱마다 다시 보냄, 초당 30–40자 | §2.4 |
| 초상화 | 기존 `screen.portrait.<id>` 의 변형 `@dlg`(ascent 36) | §2.5 |
| 팩이 없을 때 | 채팅 줄 + 누를 수 있는 선택지 | §12 |

---

## 1. 대화·선택 화면을 여는 곳과 처리

"HUD" = 이 문서의 대화창으로 바꾼다. "상자" = 지금 상자 화면 그대로.

| 호출 지점 | 지금 | 처리 | 비고 |
|---|---|---|---|
| `npc/runtime/DialogueRunner.render` (NPC 대화 마디, 선택지 4개까지) | `DialogueScreen` | **HUD** | 대화 내용·조건·행동은 그대로. 그리는 곳만 바뀐다 |
| `DialogueRunner.openMore` (확장 선택지 5개 이상 → "다른 용건") | `ChoiceScreen` | **HUD** | HUD 선택지 쪽 넘김(§6.4). 아이콘은 안 그린다 |
| `DialogueRunner` 행동 `Action.Open` (상점·은행·우편·시장·길드·대장간·전직·스킬·특성·장비·제작) | 기능 화면 | 상자 | 대화는 `PAUSED`(§6). `back` 이 있으면 화면을 닫을 때 HUD 대화로 돌아온다 |
| `npc/runtime/BuiltinActions` `skill_reset` 확인 | `ConfirmScreen` | **HUD** | HUD 예/아니요(§6.5). 비용·잔액은 본문 줄 |
| `BuiltinActions` forge·spec_change·skills·talents·equipment | 기능 화면 | 상자 | |
| `quest/menu/QuestScenes.offer` | `DialogueScreen` | **HUD** | 의뢰 카드 쪽(§6.6): 목표·보상 줄 |
| `QuestScenes.progress` | `DialogueScreen` | **HUD** | 목표 진행 줄 |
| `QuestScenes.talk` / `finishTalk` 답 | `DialogueScreen` | **HUD** | |
| `QuestScenes.complete` | `DialogueScreen` | **HUD** | 보상 카드 쪽 |
| `QuestScenes.stanceThenClaim` | `DialogueScreen` | **HUD** | |
| `QuestScenes.chooseReward` | `ChoiceScreen`(실제 아이템 아이콘) | 상자 | 아이템을 보여 주고 고르는 화면 |
| `quest/runtime/QuestDialogue` 확장 선택지·`turnIn` | (DialogueRunner 경유) | **HUD** | `turnIn` 은 HUD 를 닫고 `chooseReward`(상자)를 연다 |
| `QuestDialogue` `bounty_board` | 게시판 화면 | 상자 | |
| `quest/runtime/QuestPresenter.openDialogue` | `ds.open` | **HUD** | 전투 중·대화 중이면 건너뜀(그대로) |
| `tutorial/menu/TutorialScreens.offer` (첫 상륙 제안, 갑판장) | `DialogueScreen` | **HUD** | 선택지 3개 |
| `TutorialScreens.skipConfirm` | `ConfirmScreen` | **HUD** | HUD 예/아니요 |
| `TutorialScreens.guideTalk` (안내 NPC) | `DialogueScreen` | **HUD** | |
| `TutorialScreens.classWelcome` | `ConfirmScreen`(직업 카드) | 상자 | 아이콘·능력치 표가 있는 정보 화면 |
| `TutorialScreens.stepDetail`·`menu`·`steps`·`tips`·`tipDetail`·`attributes` | 상자 화면 | 상자 | 메뉴에서 여는 안내서 |
| `progression/ui/CodexMenu.showText` (도감 설명) | `DialogueScreen` | 상자 | 메뉴 안에서 여는 글. 뒤로 가기가 메뉴 |
| `dungeon/run/RiftManager.confirmLeave`, 상점·은행·시장·길드·파티·친구·특성·전직·칭호·별자리·숙련 `ConfirmScreen` | `ConfirmScreen` | 상자 | 메뉴 안의 확인 |
| `MarketFilterScreen`, `PartyMenu`·`GuildMenu`·`FriendsMenu` `ChoiceScreen` | `ChoiceScreen` | 상자 | 메뉴 |
| `clazz/select/CharacterScreens` 확인 | `ConfirmScreen` | 상자 | 캐릭터 선택 화면 안 |
| `ui/screen/ScreenPreview` | 미리 보기 | 상자 + HUD | `/rpgscreen preview dialogue` 는 그대로, HUD 미리 보기 `/rpgdialogue preview <scene>` 추가(§15.2) |

규칙: **NPC 가 말하는 장면은 HUD**, 메뉴 안에서 여는 글·확인과 물건을 보여 주는 화면은 상자. `DialogueScreen`
클래스 자체는 지우지 않는다: 도감·미리 보기가 쓰고, 계정 설정 `dialogue.mode: screen` 과 HUD 를 못 쓸 때(§12)의
대체 수단이다.

---

## 2. 시제품 검증 (26.4 클라이언트, 2026-12-18)

환경: Paper 26.4(build 71), `tools/client/session.py`, 비공개 서버 사본(포트 25613), 시험 팩 =
`resona-pack.zip` + `resona:dlgproto` 폰트. NPC = 루멘 항구 미라 앞 3블록. 대사 = 브리타의 기존 대사
(`content/dialogues`), 이름 "브리타", 초상화 `brita`.

### 2.1 그리는 곳 (액션바 줄)

| 확인 | 결과 | 화면 |
|---|---|---|
| 상자·초상화 틀·이름 탭·본문 3줄·키 안내·선택지 상자 4줄 | 설계 좌표 그대로 그려짐. 픽셀 1:1, 번짐 없음 | `1280x720_g2/02_choose_full.png` |
| 선택 강조 이동(2번) | 강조 판·`>` 표시가 2번 줄로 | `03_choose_sel2.png` |
| 잠긴 선택지 | 흐린 글자 + 자물쇠, 번호 칩 회색 | `04_choose_locked.png` |
| 선택지 없는 대사(다음 화살표) | `▼` 가 8틱마다 1px 오르내림 | `05_text_wait.png` |
| 초상화 없음 | 빈 틀만(§4.2 대체 배치로 바꿈) | `06_noportrait.png` |
| 채팅 3줄 | 채팅이 상자 왼쪽 아래(초상화·본문 1–2열)를 덮음. 채팅 배경이 반투명이라 글은 읽힘 | `07_with_chat.png` |
| 핫바·경험치 | 상자 아래 끝(H−39)과 경험치 숫자 사이 4px. 겹침 없음 | 모든 화면 |
| HP·MP 막대 | 대화 중에는 안 보임(액션바 줄을 대화창이 씀). 대화는 전투 밖에서만 열림(§9) | `02` 대 `01_hud_before.png` |
| 상단 HUD | `HudService.suppress` 로 나침반·지역 이름판·추적기 숨김, 닫으면 돌아옴(실제 보스 바가 있으면 순서 문제, §2.7) | `01`, `18_in_key1_twice_picked.png` |
| 1틱마다 다시 보내기(깜박임) | 0.25초 간격 3장 모두 상자가 그려져 있고 상자 왼쪽 260px 는 픽셀 단위로 같음(오른쪽 차이는 손 흔들림·물 반사) | `12_resend_a.png`–`14_resend_c.png` |
| 다른 배율·크기 | §2.6 | `1280x720_g3/`, `1920x1080_g2/`, `1920x1080_g3/`, `1920x1080_g4/` |
| 알림·보스 바 | §2.7 | `1280x720_g2_inputs/` |

다른 수단을 고르지 않은 이유:
- 보스 바 제목 줄: 위에서부터 쌓이고(화면 위 1/3), 실제 보스 바·HUD 보스 바와 자리를 다툰다. 아래에 둘 수 없다.
- 제목·부제: 4배·2배로 커지고, 나타남·사라짐 시간이 있고, 화면 한가운데(NPC 얼굴 위)에 그려진다.
- 액션바는 이미 HUD 가 쓰는 줄이라 좌표계(`hud.md` §2)·폭 계산(`FontMetrics`)·숨김(`suppress`)을 그대로 쓴다.

### 2.2 커서 없는 입력

서버 로그 `[dlgproto] in=...` 로 확인(`1280x720_g2/server.log`, `1280x720_g2_inputs/server.log`).

| 입력 | 서버가 받는 것 | 결과 |
|---|---|---|
| 숫자 1–4 | `PlayerItemHeldEvent` 6→0..3 (취소하면 핫바 강조는 7번 칸에 그대로) | 선택 이동. 같은 번호 두 번 = 확인 ✔ (`15_in_key3.png`, `18_…picked.png`) |
| 휠 아래 / 위 | 6→7 / 6→5 | 선택 +1 / −1 ✔ (`16_in_wheel_down.png`, `17_in_wheel_up2.png`) |
| F | `PlayerSwapHandItemsEvent` (손이 비어 있어도 옴) | 타자 중 = 끝까지 보이기, 기다림 = 다음 쪽/끝, 선택 = 확인 ✔ (`19`–`21`) |
| 우클릭(NPC 를 볼 때) | `PlayerInteractEntityEvent` HAND | 확인 ✔. 단 `NpcListener.onInteract`(LOW) 가 취소 여부를 보지 않아 상자 대화를 **또** 연다 → RUNTIME 훅(§15.2) |
| 우클릭(허공, 빈손) | **안 옴**(빈손 사용 패킷이 없음) | 키로 안내하지 않는다 |
| 좌클릭(허공) | `PlayerInteractEvent LEFT_CLICK_AIR` | F 와 같음 ✔ (`1280x720_g2_inputs/server.log`) |
| 좌클릭(NPC) | `PrePlayerAttackEntityEvent`(취소) | F 와 같음 ✔ (`1280x720_g2_inputs/03_b_left_npc.png`) |
| Shift | `PlayerToggleSneakEvent down=true` | 떠나기 ✔ (`1280x720_g2_inputs/01_b_shift_none.png`, 잠금 상태 `02_b_shift_attr.png`). 0.08초만 누른 첫 실행에서는 이벤트가 오지 않았다(인벤토리를 Esc 로 닫은 직후, 소프트웨어 렌더 30fps). 0.4초는 두 번 모두 옴 |
| Q | 빈손: **안 옴**. 물건을 들면 `PlayerDropItemEvent`(취소됨) | 키로 쓰지 않는다 |
| E | 서버 이벤트 없음. 클라이언트가 인벤토리를 상자 위에 연다 | 대화는 그대로 이어지고 상자가 인벤토리 뒤에 어둡게 보임(`22_in_inventory_key.png`). 인벤토리 클릭은 취소한다(클릭 시험은 안 함) |
| 상자 화면이 열림 | `InventoryOpenEvent`(로그 `in=inventory_open CHEST`) | 대화 `PAUSED` 또는 끝(§6) |

첫 실행에서 좌클릭·허공 우클릭 시험은 무효였다: NPC 우클릭이 상자 대화를 열어(위 `NpcListener` 문제) 그 뒤의
클릭이 상자 화면으로 갔다. 두 번째 실행(`1280x720_g2_inputs/`)에서 순서를 바꿔 다시 했다.

### 2.3 이동 잠금

| 방식 | 이동(W 1.2초 + 점프) | 화면 확대(FOV, `fovEffectScale` 1.0) | 화면 |
|---|---|---|---|
| 없음 | 5.34블록 이동 | 그대로 | `1280x720_g2_inputs/04_b_fov_none.png` |
| 속성 `MOVEMENT_SPEED` ×0 + `JUMP_STRENGTH` ×0 (일시 수정자) | 0 (`pos` 같음) | **크게 확대**(NPC 얼굴이 화면 위를 채움) | `05_b_fov_attr.png` |
| `setWalkSpeed(0)` + 점프 수정자 | 0 | **그대로**(`04` 와 같은 화면) | `06_b_fov_walk.png` |

- 첫 실행의 QA 클라이언트는 `fovEffectScale:0.0`(launch.py 기본값)이라 세 방식이 같아 보였다(`1280x720_g2/24`–`26`).
  두 번째 실행은 스크립트 `client.options.fovEffectScale: "1.0"`(실제 플레이어 기본값)으로 찍었다.
- 원인: 클라이언트 FOV 배율 = (속성 이동 속도 / 능력치 걸음 속도 + 1) / 2, 걸음 속도가 0 이면 이 항을 건너뛴다.
  속성만 0 이면 0.5 배(확대), 걸음 속도도 0 이면 1 배.
- Paper 의 `setWalkSpeed(v)` 는 능력치 `walkingSpeed` 와 **속성 `MOVEMENT_SPEED` 의 기본값**을 함께 바꾼다
  (`pos` 로그 `speed=0.0000 walk=0.000`). 기본값은 플레이어 데이터에 저장된다.
- 닫기·피해·순간이동·킥에서 잠금이 풀림: `pos` 로그 `speed=0.1000 walk=0.200 slot=0`(원래 칸 복귀).
  걸음 속도 잠금을 건 채 킥된 다음 접속에서도 `speed=0.1000 walk=0.200 slot=0`(`1280x720_g2_inputs/server.log` 첫 줄).
- 다른 이동 속도 수정자(`StatService`, `StatusEffectEngine`, `SkillEngine`)는 모두 `MULTIPLY_SCALAR_1` 이라 기본값이
  0 이면 결과도 0 이다. `ADD_VALUE` 수정자를 새로 만들면 잠금이 샌다(§8).

### 2.4 타자 효과

- 1틱마다 `cps` 글자씩 늘려 다시 보낸다. 20자/초(`08_type_t03.png`–`11_type_done.png`), 40자/초 모두 끊김 없이
  보였다. 글자가 늘어날 때 줄 바꿈 위치는 미리 정해 두므로(아래) 글자가 다음 줄로 튀지 않는다.
- 줄 나누기: `screen_fonts.json` 의 Galmuri9 전진폭(한글 10, 공백 4, `.`·`,` 4, `?` 5)으로 `TextLayout.wrap` 이
  쪽 전체를 먼저 나누고, 그다음 보이는 글자 수만 자른다. 브리타의 긴 대사(2쪽)가 258px 안에서 나뉘었다
  (`20_in_f_skip_typing.png`, `21_in_f_page2.png`).
- F 를 누르면 그 쪽 글자가 한 번에 다 나온다(`20`), 한 번 더 누르면 다음 쪽(`21`).

### 2.5 초상화

- 기존 초상화 텍스처(`screen.portrait.<id>`, 48×48)를 같은 그림으로 다른 폰트에 다시 선언해(시험 팩
  `portrait.brita/mira/garon`, ascent 36) 액션바에 그렸다(`02`). 최종은 `portraits.yml` 의 파일 단위 변형
  `variants: {dlg: {ascent: 36}}` → `screen.portrait.<id>@dlg` (§5).
- 초상화가 없는 NPC 는 틀을 빼고 본문을 왼쪽으로 넓힌다(§4.2). 시제품 `06` 의 빈 틀은 쓰지 않는다.

### 2.6 배율·화면 크기

| 화면 | GUI | 결과 | 화면 |
|---|---|---|---|
| 1280×720 배율 2 | 640×360 | 기준. 위 모든 확인 | `1280x720_g2/` |
| 1280×720 배율 3 | 426×240 | 들어감. 4줄 선택지 상자 윗변 y≈60. 선택지 상자가 NPC 얼굴 오른쪽 반을 가림. 채팅 3줄이 안내 줄 왼쪽(`[휠]고르기`)까지 덮음 | `1280x720_g3/02_choose_full.png`, `03`, `07_with_chat.png` |
| 1920×1080 배율 2 | 960×540 | 상자가 작게 보이지만 글은 읽힘. 채팅은 상자 왼쪽 끝만 덮음 | `1920x1080_g2/02_choose_full.png`, `07` |
| 1920×1080 배율 3 | 640×360 | 1280×720 배율 2 와 같은 배치 | `1920x1080_g3/` |
| 1920×1080 배율 4 | 480×270 | 들어감. 선택지 상자가 NPC 얼굴 오른쪽을 가림 | `1920x1080_g4/02_choose_full.png` |

다섯 경우 모두 조각 위치가 어긋나지 않았다(중앙 기준 x, 아래 기준 ascent 라 배율과 무관). 잘리거나 겹친 글자 없음.

### 2.7 알림·보스 바

| 확인 | 결과 | 화면 |
|---|---|---|
| 대화 중 `/rpghud toast` | 그려지지 않음(숨김 중) | `1280x720_g2_inputs/07_b_toast_during.png` |
| 0.4초 뒤 대화 닫기 | 알림이 바로 나옴(HUD 상단 알림 줄) | `08_b_toast_after_close.png` |
| 실제 보스 바(`/bossbar`, 빨강) | 대화 중 맨 위(줄 0)에 보임, 상자와 안 겹침 | `07` |
| 대화를 닫은 뒤 | **실제 보스 바가 나침반 위로 올라감**. HUD 보스 바를 지웠다 다시 붙여 순서가 뒤집힘 | `08` |

마지막 줄 때문에 대화는 HUD 보스 바를 지우지 않고 **제목만 비운다**(§10).

### 2.8 실행 기록

| 실행 | 스크립트 | 내용 |
|---|---|---|
| A | `proto_1280x720_g2.yml` | 캐릭터 만들기, 배치 7장, 타자·재전송, 입력, 잠금 3종(FOV 효과 0), 중단(피해·순간이동·킥) |
| B | `proto_1280x720_g2_inputs.yml` | Shift, 좌클릭(허공·NPC), 허공 우클릭, FOV 효과 1.0 잠금 3종, 알림·보스 바, 접속 때 잠금 잔여 확인 |
| C–F | `proto_1280x720_g3.yml`, `proto_1920x1080_g2/g3/g4.yml` | 배치 7장씩 |

스크립트는 `tools/client/scripts/dialogue_proto/gen_scripts.py` 가 만든다. 서버 로그 줄 `[dlgproto] in=… / open / close
reason=… / pos …` 가 판정 근거다.

---

## 3. 좌표계

`hud.md` §2 그대로: 액션바 줄은 폭 0 컴포넌트, 펜 x = **화면 중앙 기준 GUI px**, 줄 윗변 y = H − 72.
이 문서는 세로 위치를 **화면 아래에서의 거리 b**(그 행의 y = H − b)로 쓴다.

| 대상 | 식 |
|---|---|
| 비트맵 글리프, 윗변 행이 H − b | `ascent = b − 65` |
| Galmuri9 본문 줄 폰트, 한글 윗변이 H − b | `fonts.yml` top `t = 78 − b` (`shift = t − 4 = 74 − b`) |
| Galmuri11 제목 줄 폰트, 한글 윗변이 H − b | top `t = 78 − b` (`shift = t − 2 = 76 − b`) |

- 글리프 한 장은 높이 ≤ 256, `ascent ≤ height` 가 클라이언트 규칙이다. ascent 가 높이보다 크면 팩 빌드가 투명 행으로
  채운다(`hud.md` §2). 이 문서의 가장 높은 조각은 선택지 윗 뚜껑(ascent 115 → 텍스처 116행) 이다.
- 최소 화면: GUI 426×240 (1280×720 배율 3). 모든 조각이 이 안에 들어간다(§4.4).

---

## 4. 배치 (GUI px)

### 4.1 본 상자

```
 x: -170                     -104      6                                              169
                                       ┌──────── 선택지 상자 (164 × 14n + 10) ────────┐  b 124+14n … 119
                              ┌ 이름 탭 ┐ 역할 · 장소                                    b 120 … 105
 ┌──────────────────────────────────────────────────────────────────────────────────┐  b 112
 │ ┌ 초상화 틀 56 ┐  본문 1줄  (x -100, 258px)                                        │  b 101
 │ │  초상화 48   │  본문 2줄                                                         │  b 88
 │ │              │  본문 3줄                                                         │  b 75
 │ └──────────────┘                                                      ▼ (x 151)   │  b 64
 │ ─────────────────────────── 안내 줄 구분선 ──────────────────────────────────────── │  b 52/53
 │                                  [휠]고르기 [1-4] [F]확인 [SHIFT]떠나기 (끝 x 160) │  b 54
 └──────────────────────────────────────────────────────────────────────────────────┘  b 39
```

| 조각 | 크기 | x(왼쪽) | 윗변 b | ascent | 비고 |
|---|---|---|---|---|---|
| 상자 왼쪽 반 `hud.dialogue.box.l` | 170 × 74 | −170 | 112 | 47 | 340px 상자를 반으로(글리프 폭 ≤ 256) |
| 상자 오른쪽 반 `hud.dialogue.box.r` | 170 × 74 | 0 | 112 | 47 | |
| 초상화 틀 `hud.dialogue.portrait_frame` | 56 × 56 | −164 | 105 | 40 | |
| 초상화 `screen.portrait.<id>@dlg` | 48 × 48 | −160 | 101 | 36 | 틀 안쪽 4px |
| 이름 탭 왼쪽 `hud.dialogue.tab.left` | 8 × 16 | −104 | 120 | 55 | |
| 이름 탭 가운데 `hud.dialogue.tab.mid_<1,2,4,8,16,32,64>` | n × 16 | −96 … | 120 | 55 | 이름 폭 + 4 를 런 합으로 |
| 이름 탭 오른쪽 `hud.dialogue.tab.right` | 14 × 16 | 가운데 끝 | 120 | 55 | 비스듬한 끝(시제품 탭 오른쪽 끝 모양) |
| 이름 | Galmuri11 | −96 | 118 | 제목 t −40 | `Palette.PRIMARY` |
| 역할 · 장소 | Galmuri9 | 탭 끝 + 6 | 116 | 본문 t −38 | `MUTED`. `npc.dialogue.place` 문구 |
| 본문 1–3줄 | Galmuri9 | −100 | 101 / 88 / 75 | t −23 / −10 / 3 | 폭 258(한글 25자). 줄 간격 13 |
| 다음 화살표 `hud.dialogue.next_0` / `next_1` | 9 × 7 | 151 | 64 / 63 | −1 / −2 | 8틱마다 번갈아 |
| 끝 표시 `hud.dialogue.end` | 9 × 7 | 151 | 64 | −1 | 마지막 쪽, 선택지 없음 |
| 안내 줄 키 칩 `hud.dialogue.key.*` | 높이 11 | 오른쪽 정렬, 끝 x 160 | 55 | −10 | |
| 안내 줄 문구 | Galmuri9 | 칩 오른쪽 + 3 | 54 | t 24 | `MUTED` |
| 선택 설명(강조된 선택지의 잠김 이유·의뢰 팁) | Galmuri9 | −100 | 54 | t 24 | 안내 줄 왼쪽. 폭 = 칩 시작 − 6 까지, 넘치면 `…` |

### 4.2 초상화가 없을 때

`NpcPortraits.resolve` 가 `screen.portrait.<id>@dlg` 를 찾지 못하면(초상화 없음, 해설) 틀·초상화를 빼고 본문을
x −160, 폭 318(한글 31자)로 그린다. 이름 탭은 x −164 에서 시작한다. 쪽 나누기도 이 폭으로 다시 한다.

### 4.3 선택지 상자

| 조각 | 크기 | x | 윗변 b | ascent |
|---|---|---|---|---|
| 아래 뚜껑 `hud.dialogue.choices.bottom` | 164 × 5 | 6 | 119 | 54 |
| 줄 k (k = 0 이 맨 아래) `hud.dialogue.choices.row_<k>` / `.selected` / `.locked` | 164 × 14 | 6 | 133 + 14k | 68 + 14k (68/82/96/110) |
| 윗 뚜껑, n 줄일 때 `hud.dialogue.choices.top_<n>` | 164 × 5 | 6 | 124 + 14n | 59 + 14n (73/87/101/115) |
| 번호 | Galmuri9 | 중심 x 17 | 131 + 14k | t −53 − 14k (−53/−67/−81/−95) |
| 선택지 문구 | Galmuri9 | 26 | 131 + 14k | 같은 줄 폰트 | 폭 ≤ 134. 강조 = `PRIMARY`, 보통 = `TEXT`, 잠김 = `DIM` + " (잠김)" |

- 첫 선택지가 맨 위다: 선택지 i(0부터)는 줄 k = n − 1 − i.
- 번호 칩은 그림에 빈 칩만 있고 숫자는 글자로 그린다(줄 위치와 번호가 따로 움직이므로).
- 지금 콘텐츠의 선택지 문구 183개 중 가장 긴 것이 120px(≤ 134). 넘치면 `…` 로 자른다.
- n 줄 상자 윗변 = H − (124 + 14n) − 5. 4줄이면 H − 185 (GUI 240 높이에서 y 55).

### 4.4 화면 크기별 여유

| 화면(GUI px) | 예 | 상자 폭 340 | 선택지 4줄 윗변 | 비고 |
|---|---|---|---|---|
| 426 × 240 | 1280×720 배율 3 | 좌우 43 | y 55 | 실제 보스 바 3개(y 3–60)와 닿음. 대화는 전투 밖이라 드묾 |
| 640 × 360 | 1280×720 배율 2, 1920×1080 배율 3 | 좌우 150 | y 175 | |
| 480 × 270 | 1920×1080 배율 4 | 좌우 70 | y 85 | |
| 960 × 540 | 1920×1080 배율 2 | 좌우 310 | y 355 | |

---

## 5. 폰트·변형 선언 (ART)

### 5.1 줄 폰트 추가 (`resourcepack/fonts/screen/fonts.yml`)

| face | 추가 tops | 쓰는 곳 |
|---|---|---|
| body | −95, −81, −67, −53 | 선택지 줄 3·2·1·0 |
| body | −38 | 역할 · 장소 |
| body | −23, −10, 3 | 본문 1–3줄 |
| body | 24 | 안내 줄·선택 설명 |
| heading | −40 | 이름 |

- 폰트 이름은 기존 규칙 `resona:screen/body_<t>` / `heading_<t>` (`body_-23` 처럼 음수 그대로).
- `hud.md` §8 의 알림 줄 tops(−15, −32, −49)와 겹치지 않는다. 이 목록을 `fonts.yml` 주석에 "hud_dialogue.md §5" 로 적는다.
- 줄 폰트 하나 = TTF 공급자 하나 = 클라이언트 메모리에 글꼴 파일 한 벌(Galmuri9 ≈ 4.6 MB, Galmuri11 ≈ 5.4 MB).
  이 문서가 10개(≈ 47 MB)를 더한다. 더 줄이려면 선택지 줄과 본문 줄 위치를 맞추는 수밖에 없는데 선택지 상자가 본
  상자 위에 있어 공유할 줄이 없다.
- `screen_fonts.json` 은 빌드가 다시 만든다(`ScreenFonts` 가 읽는다). 코드가 줄 폰트를 찾지 못하면 HUD 대화창을 끄고
  상자 화면으로 돌아간다(§12.2).

### 5.2 글리프 파일 (`resourcepack/glyphs/hud_dialogue.yml`)

- 폰트 `resona:hud_dialogue`, 이름 앞머리 `hud.dialogue.`, 텍스처 `assets/resona/textures/font/hud_dialogue/…`.
- 생성기 `tools/pack/gen/hud_dialogue.py` 가 그림과 이 파일을 함께 쓴다(`--write-decl`).
- ascent 는 §4 표 그대로. 조각마다 `ascent` 를 적는다(파일 기본값 없음).

### 5.3 초상화 변형 (`resourcepack/glyphs/portraits.yml`)

- 파일 단위 `variants: {dlg: {ascent: 36}}` 추가 → 모든 초상화에 `screen.portrait.<id>@dlg`(폰트 `resona:screen_dlg`).
- `portraits.yml` 은 PORTRAITS 트랙(`tools/pack/gen/portraits.py --write-decl`) 이 쓴다. ART 트랙은 생성기의
  선언 쓰기에 이 변형 한 줄을 넣는다(그 생성기 파일을 고치는 것은 ART 트랙, 초상화 그림은 건드리지 않는다).
- 초상화는 48×48 그대로. 대화창에서 흐리게·작게 하지 않는다.

### 5.4 의뢰 카드 표식 (선택, §6.6)

| 글리프 | 크기 | ascent | 용도 |
|---|---|---|---|
| `hud.dialogue.card.<main\|side\|daily\|bounty>` | 9 × 9 | 36 | 의뢰 쪽 1줄 앞 종류 표식 |
| `hud.dialogue.card.objective` | 9 × 9 | 23 | 목표 줄 앞 |
| `hud.dialogue.card.reward` | 9 × 9 | 10 | 보상 줄 앞 |
| `icon.currency.<id>@dlg3` | 기존 재화 아이콘 | 본문 3줄에 맞춘 변형 | 보상 금액 앞(없으면 글자만) |

---

## 6. 상태 기계

```
            open()
              │  (전투 중·사망·관전·이미 대화 중이면 거절)
              ▼
 ┌──────────► TYPING ── 글자 끝 ──► WAITING ── F(다음 쪽) ──► TYPING
 │              │  F = 끝까지                 │ F(마지막 쪽, 선택지 없음) ──► 다음 마디 / CLOSING
 │              ▼                             │
 │          (마지막 쪽이고 선택지 있음) ──► CHOOSING ── 확인 ──► 행동 실행
 │                                            │                 ├─ 다음 마디 ─────────────┘(TYPING)
 │                                            │                 ├─ Open(기능 화면) ──► PAUSED
 │                                            │                 └─ 끝 ──► CLOSING
 └── PAUSED ◄── 기능 화면이 열림(back 있음) ── 화면 닫힘 ──► 같은 마디 다시 그림(TYPING 없이 CHOOSING/WAITING)
                    └─ back 없음 ──► CLOSING
 어느 상태든: Shift·피해·몹 표적·거리 초과·월드 변경·순간이동·사망·접속 종료·킥·리로드·시간 초과 ──► CLOSING
```

### 6.1 상태

| 상태 | 화면 | 받는 입력 | 시간 |
|---|---|---|---|
| `TYPING` | 글자가 늘어남. 안내 `[F]넘기기 [SHIFT]떠나기` | F·우클릭 = 끝까지, Shift | 쪽 글자 수 / cps |
| `WAITING` | 다음 화살표(쪽 남음) 또는 끝 표시. 안내 `[F]다음` | F·우클릭 = 다음, Shift | 180초 → 끝 |
| `CHOOSING` | 선택지 상자. 안내 `[휠]고르기 [1-4] [F]확인 [SHIFT]떠나기` | 1–4, 휠, F·우클릭, Shift | 180초 → 끝 |
| `PAUSED` | 그리지 않음(상자 화면이 열려 있음). HUD 숨김 유지 | 없음(화면이 받음) | 화면을 닫으면 돌아옴 |
| `CLOSING` | 1틱: 빈 액션바, 잠금 풀기, 칸 복귀, HUD 숨김 해제 | 없음 | 즉시 |

### 6.2 쪽 나누기

- 본문은 `TextLayout.wrap(폭 258 또는 318)` 후 3줄씩 쪽. 지금 NPC 마디 235개 중 232개가 1쪽, 의뢰 장면은 1–3쪽.
- 플레이스홀더(`<player>` 등)·색은 나누기 전에 채운다. 쪽 수가 정해진 뒤에는 바꾸지 않는다.

### 6.3 타자 효과

- 기본 35자/초(1틱에 1.75자: 누적 소수로 계산). 계정 설정 `dialogue.text-speed`: `slow`(20)·`normal`(35)·`fast`(60)·
  `instant`. 공백은 세지 않는다.
- 글자가 늘어날 때마다 다시 보낸다(최대 20회/초). 글자 4개마다 아주 작은 소리(`ui.dialogue.tick`, 볼륨 0.15,
  설정으로 끔). 쉼표·마침표 뒤 4틱 쉼.

### 6.4 선택지 5개 이상

선택지 상자는 4줄까지. 5개 이상이면 3줄 + 4번째 줄 "다른 용건 · n개"(`npc.dialogue.more`) → 고르면 같은 상자에
다음 3개 + "이전"을 보여 준다. 번호 1–4 는 화면에 보이는 줄 기준.

### 6.5 예/아니요 (확인)

본문 = 질문(비용·잔액 포함), 선택지 2줄: 1 = 확인 문구(위험이면 `ERROR` 색), 2 = 취소. 첫 강조는 **취소**.
돈이 모자라면 1번이 잠김.

### 6.6 의뢰 카드 쪽 (`QuestScenes.offer`·`complete`)

대사 쪽들 다음에 카드 쪽 1장: 1줄 = 종류 표식 + 의뢰 이름(`PRIMARY`), 2줄 = 목표 표식 + 첫 목표(나머지는 `+n`),
3줄 = 보상 표식 + 경험치·재화 합(아이템 보상은 "물건 n개"). 선택지 = 수락/거절(또는 받기). 보상 아이템을 하나하나
보여 줘야 하면 "보상 보기"를 고르게 해 상자 화면(`chooseReward`)으로 넘긴다.

### 6.7 시간 초과·끝 이유

`timeout`(180초), `sneak`, `damage`, `target`, `distance`(> `interaction.max-distance` 8블록, 1초마다 검사), `world`,
`teleport`(0.1블록 넘게), `death`, `quit`, `kick`, `reload`, `picked`, `end`, `node_changed`(콘텐츠 리로드로 마디가
바뀜 → `npc.dialogue.changed`). 끝 이유는 디버그 로그에 남긴다.

---

## 7. 입력 매핑

| 키 | TYPING | WAITING | CHOOSING | 이벤트 / 처리 |
|---|---|---|---|---|
| F | 끝까지 | 다음 쪽 / 끝 | 확인 | `PlayerSwapHandItemsEvent` LOWEST 취소 |
| 우클릭(NPC) | 끝까지 | 다음 | 확인 | `PlayerInteractEntityEvent` LOWEST 취소 + `NpcListener` 가 대화 중이면 무시 |
| 1–4 | — | — | 그 줄 강조, 이미 강조면 확인 | `PlayerItemHeldEvent` 취소. 새 칸 0–3 |
| 휠 아래 / 위 | — | — | 아래 / 위 (끝에서 돌아감) | 새 칸 = 대기 칸 ±1 (5, 7) |
| 좌클릭(허공·블록·NPC) | 끝까지 | 다음 | 확인 | `PlayerInteractEvent LEFT_CLICK_*`(사용 거부) / `PrePlayerAttackEntityEvent` 취소 |
| Shift(누르는 순간) | 떠나기 | 떠나기 | 떠나기 | `PlayerToggleSneakEvent` `isSneaking()` |
| 우클릭(허공, 빈손) | — | — | — | 서버가 받지 못함. 안내하지 않는다 |
| Q, E, Esc | 무시 | | | 서버가 못 받거나(빈손 Q·E·Esc) 취소(물건 Q) |

- 안내 줄 문구: `TYPING` `[F]넘기기 [SHIFT]떠나기`, `WAITING` `[F]다음 [SHIFT]떠나기`(마지막 쪽 `[F]닫기`),
  `CHOOSING` `[휠]고르기 [1-4] [F]확인 [SHIFT]떠나기`. 마우스 칩(`key.lmb`/`key.rmb`)은 계정 설정
  `dialogue.mouse-hints: true` 일 때 F 칩 옆에 더한다(기본 끔, 폭이 모자람).
- 연타 보호: 선택지 상자가 나타난 뒤 **6틱** 동안 확인을 받지 않는다. 대사를 좌클릭·F 로 넘기던 손이 첫 선택지를
  잘못 고르지 않게 한다. 번호 키로 고르는 것은 바로 된다.

- **대기 칸**: 열 때 들고 있는 칸이 0–4 또는 8 이면 6번 칸(index 6, 일곱째)으로 옮긴다(`setHeldItemSlot`, 이벤트
  없음). 그래야 숫자 1–4 와 휠이 모두 "칸이 바뀜"으로 온다. 원래 칸은 PDC `resona:dialogue_held_slot` 에 적고
  닫을 때·접속할 때 돌려놓는다. 이미 5–7 이면 그대로.
- 대기 칸에 물건이 있으면 손에 그 물건이 보인다(시제품은 빈칸). 그대로 둔다: 물건을 옮기지 않는다(복제 방지 §14).
- 입력 간격 4틱(같은 입력 두 번이 겹치지 않게). 마디 번호를 같이 확인해 다음 마디에 늦게 온 입력을 버린다.
- 대화 밖의 F(전투 태세)·숫자(스킬)는 손대지 않는다: 모든 처리기가 "대화 중인가"를 먼저 본다. 대화를 열 때 전투
  태세면 `StanceController.exit(session, false)` 로 먼저 푼다. `StanceController` 의 처리기는
  `ignoreCancelled = true` 라 대화 중에는 이벤트를 보지 못한다.

---

## 8. 이동 잠금

결론: **걸음 속도 0 + 점프 수정자**(`modules/hud.yml` `dialogue.lock: walk`, 기본). 속성 수정자만 쓰면(`attr`) 실제
플레이어 기본 설정에서 화면이 크게 확대된다(§2.3). `none` 은 잠그지 않는다(멀어지면 거리 초과로 끝남).

- 잠글 때: 지금 걸음 속도를 PDC `resona:dialogue_walk_speed`(FLOAT)에 적고 `setWalkSpeed(0)`. 점프는 일시 수정자
  `resona:dialogue_lock_jump`(JUMP_STRENGTH, `MULTIPLY_SCALAR_1` −1, `addTransientModifier`, 저장 안 됨).
- `setWalkSpeed` 는 능력치와 속성 기본값을 함께 바꾸고 **둘 다 플레이어 데이터에 저장된다**. 그래서 PDC 백업이 있으면
  접속 때 반드시 되돌리고(값이 0 이하이면 0.2), 백업을 지운다. 서버가 멈춰 닫기가 안 돈 경우도 이것으로 풀린다.
- 이동 속도 수정자를 새로 만드는 코드는 `MULTIPLY_SCALAR_1`/`ADD_MULTIPLIED_*` 만 쓴다. `ADD_VALUE` 는 기본값 0 위에
  더해져 대화 중 움직이게 한다(지금 코드에는 없음).
- 같은 확대 문제가 튜토리얼 인트로 정지(`tutorial/runtime/Cinematic.freeze`, 속성 −1)에도 있다. 이 문서 범위 밖이라
  따로 고친다.
- 풀기: 닫기(모든 끝 이유), `PlayerQuitEvent`, `PlayerKickEvent`, `PlayerDeathEvent`, 순간이동, `PlayerJoinEvent`
  (남은 것 정리), 모듈 끄기(`onDisable` 에서 온라인 전원).
- 창작·관전 모드는 잠그지 않는다(관전은 대화를 열지 않는다).
- 카메라: 열 때 한 번 NPC 몸통(발 + 0.9)을 보게 돌린다(`Player.lookAt`, 시제품에서 확인: 얼굴이 십자선 위에 온다,
  `1280x720_g2/02`). 이미 25° 안이면 돌리지 않는다. 대화 중 고개는 자유(잠금은 이동만).
- GUI 높이 240–270 에서는 선택지 상자가 NPC 얼굴 오른쪽을 가린다(§2.6). 보는 점을 NPC 의 오른쪽(플레이어 기준)으로
  0.6블록 옮겨 NPC 가 화면 왼쪽에 오게 하는 안(`face-offset`)은 **확인하지 않았다**. RUNTIME 이 설정으로 넣고 실제
  클라이언트에서 찍어 본 뒤 기본값을 정한다(기본 0).

---

## 9. 전투 규칙

- 열기 거절: `CombatService` 전투 상태, 사망, 관전, 탈것 위, 물속(머리), 이미 대화 중. 거절 메시지 `npc.dialogue.in_combat`.
- 끝: 받은 피해(취소되지 않은 `EntityDamageEvent`, 0 피해 포함), 몹이 표적으로 삼음
  (`EntityTargetLivingEntityEvent` 대상 = 플레이어, 적대 몹), 파티원 피해는 끝내지 않는다.
- 대화 중 HP·MP 막대는 안 보인다(액션바를 대화창이 쓴다). 끝나는 순간 HUD 가 다음 프레임에 다시 그린다.
- 끝난 뒤 1초 동안 같은 NPC 우클릭 무시(`interaction.cooldown-ms` 와 별도) — 전투 중 실수로 다시 여는 것 방지.

---

## 10. 알림·보스 바

- 대화 중 액션바 HUD(HP·MP·스킬·상태·액션바 알림)를 멈추고 추적기를 숨긴다. 시제품은
  `HudService.suppress(p, reason, true)` 를 썼는데 이것은 HUD 보스 바를 **지운다** → 닫은 뒤 다시 붙일 때 실제 보스 바
  아래로 들어가 순서가 뒤집혔다(§2.7, `08_b_toast_after_close.png`).
- 그래서 대화는 새 메서드 `HudService.blank(Player, String reason, boolean on)` 을 쓴다(`hud/runtime/HudRuntime` 작은
  훅, `suppress` 와 같은 이유 집합 방식): HUD 보스 바 3개는 그대로 두고 제목만 빈 글자로 보낸다. 순서가 안 바뀌고 실제 보스 바는 계속 4번째 줄(y 60)부터 그려진다.
  액션바·추적기는 기존 숨김과 같다.
- 알림(토스트): 대기열에 쌓고 **나이를 멈춘다**(같은 훅: 숨김 중에는 `toast-ms` 시계가 가지 않음). 대화가 끝나면
  쌓인 알림을 보통 순서로 보여 준다(닫힌 직후 바로 나오는 것 확인, §2.7). 대화 중 들어온 보상 알림은 합쳐진다.
- 실제 보스 바(바닐라·다른 플러그인): 위에 그대로 보인다. 4줄 선택지 상자 윗변은 GUI 높이 240 에서 y 55 라 보스
  바 3개(y 3–60)와 닿을 수 있다. 대화는 전투 밖이라 드물다. 겹치면 액션바(대화창)가 보스 바 위에 그려진다
  (그리기 순서: 핫바 < 보스 바 < 사이드바 < 액션바 < 제목 < 채팅).
- 제목·부제(지역 진입 등): 화면 가운데에 그려져 상자와 겹치지 않는다. 그대로 둔다.

---

## 11. 여러 사람

- 대화창은 그 플레이어에게만 보낸다(액션바). 다른 사람은 NPC 가 그 플레이어를 보는 것만 본다.
- 같은 NPC 와 여러 사람이 동시에 대화할 수 있다(세션은 플레이어마다).
- 파티 공유 대화(의뢰 수락 공유 등)는 하지 않는다. 의뢰 공유는 퀘스트 모듈 규칙 그대로.
- NPC 가 말하는 사람을 보는 것(`npc.look`)은 대화 중인 사람을 우선한다.

---

## 12. 팩이 없는 플레이어와 끄기

### 12.1 채팅 대체

팩 상태가 `ACCEPTED`/`LOADED` 가 아니거나(`PackService`), 계정 설정 `dialogue.mode: chat` 이면:

```
── 브리타 · 길섶 신전 앞 ──
북쪽 길이 막힌 지 두 달이여. 밀가루 한 포대에 3골드 20. 항구에선 그 두 배를 받는다더구먼.
 [1] 마을은 어디 있어?   [2] 그 매듭 끈은 뭐야?   [3] 곳간 들쥐   [4] 또 올게.
```

- 선택지는 `ClickEvent.callback`(일회용, 120초, 그 플레이어만). 잠긴 선택지는 회색 + 마우스를 올리면 이유.
- 숫자 키·F 도 똑같이 받는다(대기 칸·이동 잠금은 같음). 채팅 줄 대신 상자 화면을 원하면 `dialogue.mode: screen`.

### 12.2 HUD 를 못 쓸 때

`screen_fonts.json` 에 §5.1 tops 가 없거나 `hud_dialogue` 글리프가 `glyphs.json` 에 없으면 시작 로그에
`hud dialogue disabled: <이유>` 를 남기고 모든 HUD 지점을 상자 화면으로 연다.

---

## 13. 성능

- 액션바 한 번 = 조각 약 60개(공백 이동 포함). 시제품 컴포넌트를 JSON 으로 계산하면 약 3 KB(추정, 실측 아님).
- 타자 중 20회/초 → 쪽 하나(약 2초) 동안 약 60 KB/초, 한 사람 기준. 그 밖에는 바뀔 때 + 다음 화살표 8틱 + 유지
  1.5초마다(`hud.timing.keepalive-ms` 와 같음).
- 렌더는 상태가 바뀔 때만 다시 만든다(`HudLine` 재사용). 쪽 나누기는 마디를 열 때 한 번.
- 클라이언트: 줄 폰트 10개 ≈ 47 MB(§5.1). 글리프 텍스처는 합쳐 0.1 MB 미만.

---

## 14. 악용 방지

- 대화창은 아이템을 만들지 않는다(가짜 아이템 없음) → 복제 경로 없음. 대기 칸 이동은 `setHeldItemSlot` 만.
- 선택 확인 때 다시 검사: 세션의 마디 = 지금 마디, NPC 거리, 캐릭터 같음, 조건(`DialogueRunner.valid`), 잠김 여부.
- 입력 간격 4틱, 같은 틱 두 번 확인 무시. 행동(`give`·`teleport`·`command`)은 세션당 한 번(이미 있는 규칙).
- 대화 중 상자 화면을 열거나 인벤토리를 클릭해도 대화 행동이 실행되지 않는다(클릭 취소).
- 이동 잠금이 남아 "못 움직이는" 상태가 되지 않게 접속 때 항상 정리(§8). 걸음 속도 방식이면 PDC 백업에서 복원.
- 대화 중에는 다른 플러그인 명령을 막지 않는다. `/spawn` 등으로 순간이동하면 대화가 끝난다.

---

## 15. 구현 트랙 (파일 소유가 겹치지 않음)

### 15.1 ART 트랙

| 파일 | 내용 |
|---|---|
| `tools/pack/gen/hud_dialogue.py` (새로) | §4·§5.2 조각 전부, `--write-decl` 로 `hud_dialogue.yml` 작성, 미리 보기 |
| `resourcepack/glyphs/hud_dialogue.yml` (새로, 생성) | §16 이름 그대로 |
| `resourcepack/fonts/screen/fonts.yml` | §5.1 tops 추가(주석 포함) |
| `tools/pack/gen/portraits.py` 의 선언 쓰기 | `variants: {dlg: {ascent: 36}}` 한 줄 (초상화 그림은 PORTRAITS 트랙) |
| `resourcepack/build/previews/hud_dialogue.png` | 640×360 게임 화면 위 합성 ×2: 선택 4줄 / 잠김 / 기다림 / 초상화 없음 / 확인 / 의뢰 카드 |
| (선택) 아이콘 변형 `icon.currency.<id>@dlg3` | 재화 아이콘 선언 파일에 변형 한 줄 |

그림 규칙: `DESIGN_GUIDE.md` 금테 어두운 판. 시제품 조각(`tools/client/scripts/dialogue_proto/gen_proto_pack.py`,
`proto_pieces_x4.png`)이 출발점이고 최종 품질로 다시 그린다: 바닥 `ink.2` 알파 232, 바깥선 `ink.1`, 금선 `gold.3/1/2`
새김, 안쪽 테 `ink.0`, 모서리 청록 장식(`frame_corners`, 팔 14), 본문 받침 선, 안내 줄 구분선(`ink.1`/`ink.3`).
`gen.screens` 의 `mk`·`paint_rings`·`plate_mask`·`portrait_frame`·`frame_corners` 를 쓴다. 키 칩 글자는 3×5 픽셀
글꼴(`parch.5`), 잠김은 `ink.5/4` 테.

### 15.2 RUNTIME 트랙

| 파일 | 내용 |
|---|---|
| `gg/resona/hud/dialogue/` (새 패키지) | `HudDialogueService`(열기·닫기·상태), `DialogueSession`, `DialogueRenderer`(§4, `HudLine`·`TextLayout`·`FontMetrics`), `DialogueInput`(§7 처리기), `MovementLock`(§8), `ChatDialogue`(§12.1), `DialogueGlyphs`(§16 이름 → `Glyphs.Glyph`) |
| `npc/runtime/DialogueRunner` | `render`·`openMore` 가 HUD 서비스를 부른다(최소 변경). `talking()` 이 HUD 세션도 센다. `Action.Open` 전 `pause`, 화면 닫힘 → `resume` |
| `npc/runtime/NpcListener` | `onInteract` 첫 줄: HUD 대화 중이면 반환(입력은 `DialogueInput` 이 받음) |
| `npc/runtime/BuiltinActions` | `skill_reset` 확인만 HUD 확인으로 |
| `quest/menu/QuestScenes` | `screen()` 빌더 대신 HUD 장면(§6.6). `chooseReward` 그대로 |
| `tutorial/menu/TutorialScreens` | `offer`·`skipConfirm`·`guideTalk` 만 |
| `hud/HudService`, `hud/runtime/HudRuntime` | `blank(...)`(보스 바 제목만 비우기) + 숨김 중 알림 나이 멈춤(§10) |
| `hud/HudModule` | 서비스 등록, 시제품 3줄 제거 |
| `modules/hud.yml` 의 `dialogue:` 절 | `enabled`, `text-cps` 35, `idle-timeout-s` 180, `park-slot` 6, `lock`(`walk` 기본 · `attr` · `none`), `face-offset` 0, `face-npc` true, `face-threshold-deg` 25, `input-gap-ticks` 4, `tick-sound` |
| `lang/ko_kr/hud.yml` `hud.dialogue.*` | 안내 문구(`고르기`·`확인`·`다음`·`넘기기`·`떠나기`·`잠김`·`다른 용건`·`이전`), 채팅 대체 줄, `in_combat` |
| 계정 설정 `dialogue.text-speed`, `dialogue.mode` | `hud.settings` 와 같은 저장소 |
| 테스트 `src/test/java/gg/resona/hud/dialogue` | 배치(§4 좌표가 글리프 ascent 와 맞음), 쪽 나누기, 상태 전이, 입력 매핑, 잠금 정리 |
| `ScreenPreview` 옆 `/rpgdialogue preview <scene>` | 관리자용 HUD 미리 보기 |

RUNTIME 은 팩 파일(`resourcepack/**`, `tools/pack/**`)을 건드리지 않는다. ART 는 Java 를 건드리지 않는다.
둘 사이의 약속은 §16 이름과 §4 ascent·tops 뿐이다.

### 15.3 시제품 정리 (RUNTIME 첫 커밋)

- `plugin/src/main/java/gg/resona/hud/dialogue/DialogueProbe.java` 삭제.
- `HudModule` 의 `dialogueProbe` 필드와 등록·해제 3줄 삭제.
- `tools/client/scripts/dialogue_proto/` 는 ART 가 최종 조각을 넣은 뒤 지운다(검증 화면은 `resourcepack/build` 에 남음).

---

## 16. 글리프 이름 계약

폰트 `resona:hud_dialogue`. 이름·크기·ascent 를 바꾸려면 이 표를 먼저 고친다.

| 이름 | 크기 | ascent |
|---|---|---|
| `hud.dialogue.box.l`, `hud.dialogue.box.r` | 170 × 74 | 47 |
| `hud.dialogue.portrait_frame` | 56 × 56 | 40 |
| `hud.dialogue.tab.left` | 8 × 16 | 55 |
| `hud.dialogue.tab.mid_1`, `_2`, `_4`, `_8`, `_16`, `_32`, `_64` | n × 16 | 55 |
| `hud.dialogue.tab.right` | 14 × 16 | 55 |
| `hud.dialogue.next_0` / `hud.dialogue.next_1` | 9 × 7 | −1 / −2 |
| `hud.dialogue.end` | 9 × 7 | −1 |
| `hud.dialogue.key.f`, `key.shift`, `key.wheel`, `key.lmb`, `key.rmb`, `key.1_4` | 높이 11 (폭: f 11, shift 26, wheel 9, lmb 9, rmb 9, 1_4 18) | −10 |
| `hud.dialogue.choices.bottom` | 164 × 5 | 54 |
| `hud.dialogue.choices.top_1` … `top_4` | 164 × 5 | 73 / 87 / 101 / 115 |
| `hud.dialogue.choices.row_<k>`, `row_<k>.selected`, `row_<k>.locked` (k = 0–3) | 164 × 14 | 68 + 14k |
| `hud.dialogue.card.main`, `card.side`, `card.daily`, `card.bounty` | 9 × 9 | 36 |
| `hud.dialogue.card.objective` / `card.reward` | 9 × 9 | 23 / 10 |
| `screen.portrait.<id>@dlg` (폰트 `resona:screen_dlg`) | 48 × 48 | 36 |

줄 폰트: `resona:screen/body_-95`, `_-81`, `_-67`, `_-53`, `_-38`, `_-23`, `_-10`, `_3`, `_24`, `resona:screen/heading_-40`.

---

## 17. 확인하지 못한 것

- 최종 아트: 화면은 모두 시제품 조각이다. 이름 탭 가변 폭(`tab.left/mid/right`), `end` 표시, 마우스 칩, 의뢰 카드
  표식, 역할·장소 줄, 선택 설명 줄은 그려 보지 않았다(배치 숫자는 §4 대로 계산만).
- 줄 폰트 tops 10개를 실제 `fonts.yml` 에 넣은 빌드: 시제품은 같은 Galmuri 파일을 가리키는 별도 TTF 폰트 9개
  (`resona:dlgproto/t*`, `h118`)로 시험했다. 클라이언트 메모리 증가는 재지 않았다(§5.1 은 파일 크기로 계산).
- 액션바 컴포넌트 크기(§13)는 계산값이다. 실제 패킷 크기·서버 부하는 재지 않았다.
- `HudService.blank` 로 보스 바 순서가 유지되는지, 알림 나이 멈춤: 설계만. 지금 `suppress` 의 문제는 확인함(§2.7).
- 사망·접속 종료·리로드 때 풀림: 코드 경로는 닫기와 같고 킥·피해·순간이동만 실제로 돌렸다. 서버가 멈춘 경우의
  접속 때 복원은 킥 뒤 재접속으로만 확인(PDC 경로 같음).
- 몹 표적으로 끝나기, 거리 초과, 시간 초과, 선택지 5개 이상 넘김, 예/아니요, 채팅 대체: 시제품에 없다.
- 실제 마우스 클릭 소리·손 흔들기: 좌클릭 확인 때 손을 휘두르는 동작이 보인다(클라이언트가 그림, 막을 수 없음).
- 소프트웨어 렌더 30fps QA 클라이언트에서 0.08초 Shift 가 한 번 빠졌다(§2.2). 실제 클라이언트에서 짧게 누르는
  경우는 확인하지 않았다.
