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
| 상자 크기 | 본 상자 **316 × 74**(시제품 340 에서 줄임). 바닐라 최소 GUI 폭 320 에 들어간다 | §2.6·§4.4. 서버는 클라이언트 GUI 크기를 모른다 |
| 상자 위치 | 화면 아래 중앙, 핫바·경험치 숫자 바로 위. 선택지 상자는 그 위 오른쪽(이름 탭보다 위) | 핫바·경험치와 겹치지 않음, 채팅과는 왼쪽 아래가 겹침(채팅이 위, §10.1) |
| 입력 | F·좌클릭·우클릭(NPC) = 넘기기·다음·확인, 1–4 = 선택지(같은 번호 한 번 더 = 확인), 휠 = 위·아래, Shift = 떠나기 | §2.2·§7 |
| 이동 잠금 | `setWalkSpeed(0)` + 점프 수정자. 속성 수정자만 쓰면 화면이 확대된다. `PAUSED` 에서는 푼다 | §2.3·§8 |
| 다른 입력 처리기 | 취소 여부를 보지 않는 처리기(전투 태세 좌·우클릭, 순간이동석, 채집, 제작대, 균열)에 "대화 중이면 무시" 한 줄 | §7.3 |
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
| `quest/menu/JournalMenu`(의뢰 포기 확인·보상 받기 → `chooseReward`), `ui/settings/SettingsMenu`, `ui/MainMenuService`, `ui/character/CharacterMenu`, `social/guild/menu/GuildUi` 의 `ConfirmScreen` | `ConfirmScreen` | 상자 | 메뉴 안의 확인 |
| `MarketFilterScreen`, `PartyMenu`·`GuildMenu`·`FriendsMenu` `ChoiceScreen` | `ChoiceScreen` | 상자 | 메뉴 |
| `clazz/select/CharacterScreens` 확인 | `ConfirmScreen` | 상자 | 캐릭터 선택 화면 안 |
| `ui/screen/ScreenPreview` | 미리 보기 | 상자 + HUD | `/rpgscreen preview dialogue` 는 그대로, HUD 미리 보기 `/rpgdialogue preview <scene>` 추가(§15.2) |

규칙: **NPC 가 말하는 장면은 HUD**, 메뉴 안에서 여는 글·확인과 물건을 보여 주는 화면은 상자. `DialogueScreen`
클래스 자체는 지우지 않는다: 도감·미리 보기가 쓰고, 계정 설정 `dialogue.mode: screen` 과 HUD 를 못 쓸 때(§12)의
대체 수단이다.

화면이 섞이는 흐름:
- 상자 화면에서 HUD 장면을 여는 경로가 있다(`TutorialScreens.stepDetail` 의 "시작" → `offer`, 튜토리얼 메뉴 →
  `skipConfirm`). HUD 를 열 때 열린 RESONA 화면이 있으면 먼저 `ScreenService.close` 로 닫고 다음 틱에 연다. 상자 화면
  아래에 대화창이 깔리지 않게 한다.
- HUD 에서 상자 화면을 열면 `PAUSED`(back 있음) 또는 끝(§6). 레지스트리 대상(상점·은행·우편·시장)은 지금도 back 이
  없어 대화가 끝난다(`DialogueRunner.leave`): 화면을 열기 **전에** CLOSING 을 돌려 잠금·칸을 먼저 돌려놓는다.
- **기준점(앵커)**: 거리·카메라는 NPC 엔티티 기준. `DialogueRunner.start` 에 엔티티가 있으면 그것, 코드가 연
  대화(`QuestPresenter.openDialogue`, 엔티티 null)는 `NpcService.location(npc)`, NPC 가 없는 장면(튜토리얼
  `offer`·`skipConfirm`, `/tutorial` 명령)은 열 때 플레이어 위치를 기준점으로 쓰고 카메라를 돌리지 않는다. 의뢰
  장면(`QuestScenes.*`)은 그 장면을 연 NPC 대화의 기준점을 이어받는다.
- `DialogueRunner.talking()` 은 지금 "열린 인벤토리 화면이 있을 때만" 참이다(`getOpenInventory().getType() !=
  CRAFTING`). HUD 세션은 화면이 없으므로 이 조건 없이 센다. 튜토리얼 제안(`TutorialRuntime` 의 `dialogues.talking`)·
  의뢰 장면 자동 열기(`QuestPresenter`)가 이 값으로 겹침을 막는다.

---

## 2. 시제품 검증 (26.4 클라이언트, 2026-12-18)

환경: Paper 26.4(build 71), `tools/client/session.py`, 비공개 서버 사본(포트 25613), 시험 팩 =
`resona-pack.zip` + `resona:dlgproto` 폰트. NPC = 루멘 항구 미라 앞 3블록. 대사 = 브리타의 기존 대사
(`content/dialogues`), 이름 "브리타", 초상화 `brita`.

### 2.1 그리는 곳 (액션바 줄)

| 확인 | 결과 | 화면 |
|---|---|---|
| 상자·초상화 틀·이름 탭·본문 3줄·키 안내·선택지 상자 4줄 | 설계 좌표 그대로 그려짐. 픽셀 1:1, 번짐 없음. (시제품은 상자 340 폭·선택지 상자 164 폭·이름 탭 110 고정 폭. 최종 좌표는 §4) | `1280x720_g2/02_choose_full.png` |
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

찍지 않은 크기(검토 때 계산):
- **1280×720 배율 4 는 고를 수 없다.** 바닐라는 `폭/(n+1) ≥ 320` 이고 `높이/(n+1) ≥ 240` 일 때만 배율을 올린다
  (`Window.calculateScale`). 720/4 = 180 < 240 이라 1280×720 의 최대(자동 포함)는 배율 3(426×240)이다.
- 바닐라가 허용하는 가장 좁은 GUI 는 **폭 320**(높이 240–256)이다: 1280×960·1280×1024 배율 4, 960×720·1024×768
  배율 3, 1600×1200 배율 5. 4:3·5:4 화면에서 배율 "자동"이면 이 크기가 된다. 시제품 상자(340)는 여기서 좌우 10px 씩
  화면 밖으로 잘린다. 서버는 클라이언트의 GUI 크기를 알 수 없으므로(클라이언트 정보 패킷에 없음) 배치 하나가 모든
  크기에 맞아야 한다 → 최종 상자는 316 폭(§4). **320×240 화면은 RUNTIME·ART 가 최종 조각으로 찍어 확인한다**
  (`1280x960` 창, GUI 4).
- 1920×1080 배율 4(480×270)와 1280×720 배율 3(426×240)에서 선택지 상자가 NPC 얼굴을 가리는 문제는 §8 `face-offset`.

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
  채운다(`tools/pack/rpack/fonts.py`: 높이 = ascent 행으로 패딩). 이 문서의 가장 높은 조각은 선택지 윗 뚜껑 4줄용
  (ascent 122 → 텍스처 122행) 이다.
- 최소 화면: GUI **320×240** (바닐라가 고를 수 있는 가장 작은 GUI, §2.6). 모든 조각이 x −158 … 157, 윗변 b ≤ 187
  안에 있어 이 안에 들어간다(§4.4).

---

## 4. 배치 (GUI px)

### 4.1 본 상자

```
 x: -158         -92                 0                                                  157
                                     ┌──────── 선택지 상자 (158 × 14n + 10) ────────────┐  b 131+14n … 122
                  ┌ 이름 탭: 이름 · 역할 · 장소 ┐                                            b 120 … 105
 ┌────────────────────────────────────────────────────────────────────────────────────┐  b 112
 │ ┌ 초상화 틀 56 ┐  본문 1줄  (x -88, 232px)                                           │  b 101
 │ │  초상화 48   │  본문 2줄                                                            │  b 88
 │ │              │  본문 3줄                                                            │  b 75
 │ └──────────────┘                                                        ▼ (x 140)    │  b 64
 │                  ──────────────────── 안내 줄 구분선 ──────────────────────────────── │  b 60/59 (상자 행 52/53)
 │                  (선택 설명)       [휠]고르기 [1-4] [F]확인 [SHIFT]떠나기 (끝 x 149)  │  b 55 … 45
 └────────────────────────────────────────────────────────────────────────────────────┘  b 39
```

| 조각 | 크기 | x(왼쪽) | 윗변 b | ascent | 비고 |
|---|---|---|---|---|---|
| 상자 왼쪽 반 `hud.dialogue.box.l` | 158 × 74 | −158 | 112 | 47 | 316px 상자를 반으로(글리프 폭 ≤ 256) |
| 상자 오른쪽 반 `hud.dialogue.box.r` | 158 × 74 | 0 | 112 | 47 | 본문 받침 선(상자 행 6)·안내 줄 구분선(행 52/53)은 상자 x −92 … 151 |
| 초상화 틀 `hud.dialogue.portrait_frame` | 56 × 56 | −152 | 105 | 40 | 상자 안쪽 6px |
| 초상화 `screen.portrait.<id>@dlg` | 48 × 48 | −148 | 101 | 36 | 틀 안쪽 4px |
| 이름 탭 왼쪽 `hud.dialogue.tab.left` | 8 × 16 | −92 | 120 | 55 | |
| 이름 탭 가운데 `hud.dialogue.tab.mid_<1,2,4,8,16,32,64,128>` | n × 16 | −84 … | 120 | 55 | 폭 = 이름 폭 + (역할이 있으면 5 + 역할·장소 폭) + 4, 런 합(최대 255). 탭 오른쪽 끝 ≤ x 151 |
| 이름 탭 오른쪽 `hud.dialogue.tab.right` | 14 × 16 | 가운데 끝 | 120 | 55 | 비스듬한 끝(시제품 탭 오른쪽 끝 모양) |
| 이름 | Galmuri11 | −84 | 118 | 제목 t −40 | `Palette.PRIMARY` |
| 역할 · 장소 | Galmuri9 | 이름 끝 + 5 | 116 | 본문 t −38 | **탭 안**, 이름과 기준선이 같다(11px 글꼴 윗변 118 = 9px 글꼴 윗변 116 + 2). `MUTED`. `npc.dialogue.place` 문구. 탭이 x 151 을 넘으면 장소 → 역할 순으로 `…` |
| 본문 1–3줄 | Galmuri9 | −88 | 101 / 88 / 75 | t −23 / −10 / 3 | 폭 232(한글 23자, 전진 끝 x 144 — 가득 찬 3번째 줄이 오른쪽 테에 닿지 않게 안내 줄 전진 끝 x 150 보다 6px 안쪽). 줄 간격 13 |
| 다음 화살표 `hud.dialogue.next_0` / `next_1` | 9 × 7 | 140 | 64 / 63 | −1 / −2 | 8틱마다 번갈아 |
| 끝 표시 `hud.dialogue.end` | 9 × 7 | 140 | 64 | −1 | 마지막 쪽, 선택지 없음 |
| 안내 줄 키 칩 `hud.dialogue.key.*` | 높이 11 | 오른쪽 정렬, 끝 x 149 | 55 | −10 | 칩 행 b 55 … 45: 구분선(b 60/59) 아래, 상자 바닥(b 39) 위 |
| 안내 줄 문구 | Galmuri9 | 칩 오른쪽 + 3 | 54 | t 24 | `MUTED`. 칩·문구 묶음 사이 6 |
| 선택 설명(강조된 선택지의 잠김 이유·의뢰 팁) | Galmuri9 | −88 | 54 | t 24 | 아래 규칙 |

- 이름 탭이 선택지 상자와 겹치지 않는 이유: 선택지 상자 아래 끝(b 122)이 탭 윗변(b 120)보다 위다(§4.3). 그래서 탭
  길이(역할·장소 포함)는 선택지 상자와 무관하게 상자 오른쪽 끝까지 쓸 수 있다. 시제품은 선택지 상자 아래 끝이
  b 115 였고, 탭 오른쪽으로 역할 줄을 그리면(시제품에는 없음) 선택지 상자 아래 뚜껑과 2행 겹치고 상자 윗 테두리
  (b 112–110) 위에 글자가 얹혔다. 역할·장소를 탭 안으로 옮긴 이유다.
- 안내 줄 폭: `CHOOSING` 묶음(휠 9 + 3 + "고르기" 30, 칩 1–4 18, F 11 + 3 + "확인" 20, SHIFT 26 + 3 + "떠나기" 30,
  사이 6 × 3) = 171 → x −22 … 149. 왼쪽에 남는 칸(x −88 … −28)은 60px 라 설명을 넣기에 모자란다.
- **선택 설명 규칙**: 강조된 선택지에 설명(잠김 이유·의뢰 팁)이 있으면 안내 줄을 `[F]확인` 하나로 줄이고(x 115 … 149)
  설명을 x −88 부터 폭 ≤ 195(한글 19자)로 그린다. 넘치면 `…`. 강조를 옮겨 설명 없는 선택지로 가면 안내 줄이 돌아온다.
  잠김 이유는 `DIM`, 팁은 `MUTED`.

### 4.2 초상화가 없을 때

- 초상화 찾기는 `NpcPortraits.resolve(npc, mood, id -> Glyphs.has(Art.portrait(id) + "@dlg"))` (이미 있는 시험용
  오버로드. `NpcPortraits.java` 는 PORTRAITS 트랙 파일이라 고치지 않는다). 이 함수는 항상 id 를 돌려준다(`<portrait>.<mood>`
  → `<portrait>` → `generic_<kind>` → 해설은 `narrator`). 돌려준 id 의 `@dlg` 글리프가 없을 때만 "초상화 없음" 이다
  (변형이 아직 팩에 없을 때, 해설 초상화가 없을 때).
- 초상화 없음: 틀·초상화를 빼고 본문을 x −148, 폭 292(한글 29자, 전진 끝 x 144)로 그린다. 이름 탭 왼쪽은 x −152, 이름은 x −144.
  쪽 나누기도 이 폭으로 다시 한다. 시제품 `06_noportrait.png` 의 빈 틀은 쓰지 않는다.

### 4.3 선택지 상자

| 조각 | 크기 | x | 윗변 b | ascent |
|---|---|---|---|---|
| 아래 뚜껑 `hud.dialogue.choices.bottom` | 158 × 5 | 0 | 126 | 61 |
| 줄 k (k = 0 이 맨 아래) `hud.dialogue.choices.row_<k>` / `.selected` / `.locked` | 158 × 14 | 0 | 140 + 14k | 75 + 14k (75/89/103/117) |
| 윗 뚜껑, n 줄일 때 `hud.dialogue.choices.top_<n>` | 158 × 5 | 0 | 131 + 14n | 66 + 14n (80/94/108/122) |
| 번호 | Galmuri9 | 중심 x 11 | 138 + 14k | t −60 − 14k (−60/−74/−88/−102) |
| 선택지 문구 | Galmuri9 | 20 | 138 + 14k | 같은 줄 폰트. 폭 ≤ 128. 강조 = `PRIMARY`, 보통 = `TEXT`, 잠김 = `DIM` + " (잠김)" |

- 선택지 상자 오른쪽 끝(x 157)은 본 상자 오른쪽 끝과 같다. 아래 뚜껑 아래 행(b 122)과 이름 탭 윗변(b 120) 사이 1행,
  본 상자 윗변(b 112)까지 10행이 빈다.
- 첫 선택지가 맨 위다: 선택지 i(0부터)는 줄 k = n − 1 − i.
- 번호 칩은 그림에 빈 칩만 있고 숫자는 글자로 그린다(줄 위치와 번호가 따로 움직이므로).
- 지금 콘텐츠의 선택지 문구 183개 중 가장 긴 것이 120px(≤ 128). 넘치면 `…` 로 자른다.
- n 줄 상자 윗변 = H − (131 + 14n). 4줄이면 H − 187 (GUI 240 높이에서 y 53).

### 4.4 화면 크기별 여유

| 화면(GUI px) | 예 | 상자 폭 316 좌우 여유 | 선택지 4줄 윗변 | 비고 |
|---|---|---|---|---|
| 320 × 240 | 1280×960 배율 4, 960×720 배율 3, 1600×1200 배율 5 | 2 | y 53 | 가장 좁은 경우. 채팅(기본 폭 320)이 상자 왼쪽 절반 전체를 덮을 수 있다(§10.1) |
| 341 × 256 | 1024×768 배율 3 | 12 | y 69 | |
| 426 × 240 | 1280×720 배율 3 | 55 | y 53 | 실제 보스 바 4번째 줄(제목 y 60, 막대 y 69)과 겹침. 대화는 전투 밖이라 드묾 |
| 480 × 270 | 1920×1080 배율 4 | 82 | y 83 | |
| 640 × 360 | 1280×720 배율 2, 1920×1080 배율 3 | 162 | y 173 | |
| 960 × 540 | 1920×1080 배율 2 | 322 | y 353 | |

---

## 5. 폰트·변형 선언 (ART)

### 5.1 줄 폰트 추가 (`resourcepack/fonts/screen/fonts.yml`)

| face | 추가 tops | 쓰는 곳 |
|---|---|---|
| body | −102, −88, −74, −60 | 선택지 줄 3·2·1·0 |
| body | −38 | 역할 · 장소(이름 탭 안) |
| body | −23, −10, 3 | 본문 1–3줄 |
| body | 24 | 안내 줄·선택 설명 |
| heading | −40 | 이름 |

- 폰트 이름은 기존 규칙 `resona:screen/body_<t>` / `heading_<t>` (`body_-23` 처럼 음수 그대로).
- `hud.md` §8 의 알림 줄 tops(−15, −32, −49, 아직 `fonts.yml` 에 없음)와 겹치지 않는다. 이 목록을 `fonts.yml` 주석에
  "hud_dialogue.md §5" 로 적는다. 기존 body tops 는 모두 양수(6 … 202)라 겹치는 것은 `24` 하나도 없다(새로 추가).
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

- 파일 단위 `variants: {dlg: {ascent: 36}}` 추가 → 모든 초상화(표정 포함)에 `screen.portrait.<id>@dlg`(폰트
  `resona:screen_dlg`). 빌드는 변형마다 같은 텍스처를 다시 가리키므로 그림 파일은 늘지 않는다.
- `portraits.yml` 과 그 생성기 `tools/pack/gen/portraits.py` 는 **PORTRAITS 트랙 소유**다(지금 초상화를 그리는 중).
  이 변형 한 줄은 PORTRAITS 트랙이 `--write-decl` 출력에 넣는다. ART·RUNTIME 트랙은 그 파일을 고치지 않고 요청만
  한다. 변형이 들어오기 전에는 RUNTIME 이 `@dlg` 를 찾지 못해 초상화 없는 배치(§4.2)로 그린다(깨지지 않음).
- 초상화는 48×48 그대로. 대화창에서 흐리게·작게 하지 않는다.

### 5.4 의뢰 카드 표식 (선택, §6.6)

| 글리프 | 크기 | ascent | 용도 |
|---|---|---|---|
| `hud.dialogue.card.<main\|side\|daily\|bounty>` | 9 × 9 | 36 | 의뢰 쪽 1줄 앞 종류 표식 |
| `hud.dialogue.card.objective` | 9 × 9 | 23 | 목표 줄 앞 |
| `hud.dialogue.card.reward` | 9 × 9 | 10 | 보상 줄 앞 |
| `icon.currency.<id>@dlg3` | 기존 재화 아이콘 8 × 8 | 9 (윗변 b 74: 본문 3줄 한글 b 75 … 67 의 가운데) | 보상 금액 앞(없으면 글자만). `icons.yml`·`icons_ui.yml` 의 `icon.currency.*` 에 글리프별 `variants: {dlg3: {ascent: 9}}` |

---

## 6. 상태 기계

```
            open()
              │  (거절 조건은 §9: 전투 중·사망·관전·이미 대화 중·상자 화면 열림·활공·연출 중 …)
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
| `PAUSED` | 그리지 않음(들어갈 때 빈 액션바를 한 번 보낸다. 안 보내면 상자 화면 뒤에 대화창이 3초 남는다). HUD 숨김 유지. **이동 잠금은 풀고 칸은 원래대로**(상자 화면이 열려 있으면 어차피 못 움직인다) | 없음(화면이 받음) | 화면을 닫으면 돌아옴(다시 잠그고 대기 칸으로) |
| `CLOSING` | 1틱: 빈 액션바, 잠금 풀기, 칸 복귀, HUD 숨김 해제 | 없음 | 즉시 |

- `PAUSED` 감시: 1초마다, 세션이 `PAUSED` 인데 열린 상자 화면이 없고(`getOpenInventory().getType() == CRAFTING`) 그
  상태가 10틱 넘게 이어지면 `back` 이 불리지 않은 것이다(화면 사이 전환 중 닫힘, 다른 플러그인이 닫음). 마디가 아직
  유효하면 다시 그리고, 아니면 CLOSING. 상자 화면끼리 넘어갈 때(상점 → 확인 → 상점) 닫힘 이벤트가 사이에 오므로
  닫힘 즉시가 아니라 다음 틱에 판단한다.
- 처리 중 예외: 틱 처리·렌더·입력 처리기는 예외를 잡아 끝 이유 `error` 로 CLOSING 을 돌린다(잠금이 남지 않게).

### 6.2 쪽 나누기

- 본문은 `TextLayout.wrap(폭 232 또는 292)` 후 3줄씩 쪽. `TextLayout` 은 어절(공백)에서 줄을 바꾸고 한 줄보다 긴
  어절만 글자 사이에서 자른다. 검토 때 대충 센 값(한글 10·공백 4·문장부호 4–5px): NPC 대사 237개 중 폭 238 에서
  234개가 1쪽, 3개가 2쪽(폭 258 은 전부 1쪽). 3줄을 다 쓰는 마디가 약 절반이라 본문 3줄 자리는 비지 않는다.
  RUNTIME 테스트가 실제 `FontMetrics` 로 다시 센다.
- 플레이스홀더(`<player>` 등)·색은 나누기 전에 채운다. 쪽 수가 정해진 뒤에는 바꾸지 않는다.

### 6.3 타자 효과

- 기본 35자/초(1틱에 1.75자: 누적 소수로 계산). 계정 설정 `dialogue.text-speed`: `slow`(20)·`normal`(35)·`fast`(60)·
  `instant`. 공백은 세지 않는다.
- 글자가 늘어날 때마다 다시 보낸다(최대 20회/초). 글자 4개마다 아주 작은 소리(`ui.dialogue.tick`, 볼륨 0.15,
  설정으로 끔). 쉼표·마침표 뒤 4틱 쉼. 이 소리는 `sounds.json` 에 `subtitle` 을 두지 않는다(자막을 켠 플레이어의
  오른쪽 아래 자막 칸이 GUI 폭 426 이하에서 상자 오른쪽과 겹친다).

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
바뀜 → `npc.dialogue.changed`), `unload`(`CharacterUnloadEvent`: 캐릭터 바꾸기·나가기·서버 종료), `gamemode`
(`PlayerGameModeChangeEvent`), `vehicle`(탈것에 탐), `glide`(활공 시작), `disabled`(설정 리로드로 `dialogue.enabled:
false`), `error`(§6.1). 끝 이유는 디버그 로그에 남긴다.

- `unload` 는 반드시 `CharacterUnloadEvent` 처리기 안에서 **같은 틱에** 칸·잠금을 돌려놓는다. `ProfileService.detach`
  가 이 이벤트를 부른 직후 `captureVanilla` 로 들고 있는 칸(`VanillaState.heldSlot`)을 캐릭터에 저장하기 때문이다.
  늦으면 대기 칸(6)이 그 캐릭터의 칸으로 저장된다. (`saveNow` 같은 중간 저장은 대화 중에도 6을 적을 수 있는데, 다음
  접속에서 칸이 하나 다를 뿐이라 그대로 둔다.)

---

## 7. 입력 매핑

### 7.1 키

| 키 | TYPING | WAITING | CHOOSING | 이벤트 / 처리 |
|---|---|---|---|---|
| F | 끝까지 | 다음 쪽 / 끝 | 확인 | `PlayerSwapHandItemsEvent` LOWEST 취소 |
| 우클릭(대화 중인 NPC) | 끝까지 | 다음 | 확인 | `PlayerInteractEntityEvent` LOWEST 취소, `HAND` 만(같은 클릭의 `OFF_HAND` 는 버림) + `NpcListener` 가 대화 중이면 무시 |
| 우클릭(다른 엔티티: 다른 NPC·플레이어·탈것·액자) | — | — | — | 같은 처리기에서 취소만 한다(다음으로 넘기지 않음). `SocialListener`(플레이어 우클릭 메뉴)·탈것 타기를 막는다 |
| 우클릭(블록·허공, 손에 물건) | — | — | — | `PlayerInteractEvent RIGHT_CLICK_*` LOWEST: `setUseItemInHand(DENY)` + `setUseInteractedBlock(DENY)`. 물약·음식·활·진주·블록 놓기·문·상자 열기를 막는다. 취소 여부를 보지 않는 처리기는 §7.3 |
| 1–4 | — | — | 그 줄 강조, 이미 강조면 확인 | `PlayerItemHeldEvent` 취소. 새 칸 0–3(§7.2 의 휠 판정을 먼저) |
| 휠 아래 / 위 | — | — | 아래 / 위 (끝에서 돌아감) | 새 칸 = 대기 칸 ±1(§7.2) |
| 좌클릭(허공·블록·모든 엔티티) | 끝까지 | 다음 | 확인 | `PlayerInteractEvent LEFT_CLICK_*`(사용 거부) / `PrePlayerAttackEntityEvent` 취소(NPC 뿐 아니라 몹·플레이어도: 대화 중 공격 없음) |
| Shift(누르는 순간) | 떠나기 | 떠나기 | 떠나기 | `PlayerToggleSneakEvent` LOWEST, `isSneaking()` 일 때. 이벤트를 **취소**한다(§7.3) |
| 우클릭(허공, 빈손) | — | — | — | 서버가 받지 못함. 안내하지 않는다 |
| Q, E, Esc | 무시 | | | 서버가 못 받거나(빈손 Q·E·Esc) 취소(물건 Q). E 로 연 인벤토리의 클릭(숫자 키 바꾸기·F 바꾸기 포함)은 취소 |
| F1(HUD 숨기기) | | | | 클라이언트만. 액션바가 안 보여 대화창도 사라진다. 대화는 이어지고 F1 을 다시 누르면 보인다(막을 수 없음) |

- 안내 줄 문구: `TYPING` `[F]넘기기 [SHIFT]떠나기`, `WAITING` `[F]다음 [SHIFT]떠나기`(마지막 쪽 `[F]닫기`),
  `CHOOSING` `[휠]고르기 [1-4] [F]확인 [SHIFT]떠나기`, 강조된 선택지에 설명이 있으면 `[F]확인` 만(§4.1). 마우스 칩
  (`key.lmb`/`key.rmb`)은 계정 설정 `dialogue.mouse-hints: true` 일 때 F 칩 옆에 더한다(기본 끔, 폭이 모자람).
- 연타 보호: 선택지 상자가 나타난 뒤 **6틱** 동안 확인을 받지 않는다. 대사를 좌클릭·F 로 넘기던 손이 첫 선택지를
  잘못 고르지 않게 한다. 번호 키로 강조를 옮기는 것은 바로 된다.
- 좌클릭을 누르고 있으면 블록 캐기 시작이 반복해서 온다. 좌클릭 넘기기는 앞 좌클릭에서 **8틱** 안이면 버린다(F 는 4틱).
- Shift 는 열고 나서 **10틱** 동안 버린다(Shift 를 누른 채 다가와 말을 건 경우, 다른 서버에서 Shift 로 대사를
  넘기던 습관). 떠나기는 잃는 것이 없다: 다시 말을 걸면 첫 마디부터, 의뢰 제안은 받지 않은 채 다시 나온다.
- 입력 간격 4틱(같은 입력 두 번이 겹치지 않게). 마디 번호를 같이 확인해 다음 마디에 늦게 온 입력을 버린다.

### 7.2 대기 칸과 휠·숫자 판정

- **대기 칸**: 숫자 1–4(칸 0–3)와 휠(대기 칸 ±1)이 겹치지 않으려면 대기 칸은 **5·6·7** 중 하나여야 한다(8 이면 휠
  아래가 0 = 숫자 1 이 된다). 열 때 들고 있는 칸이 5–7 이고 비어 있으면 그대로, 아니면 5–7 중 **빈 칸**(6 → 5 → 7
  순), 빈 칸이 없으면 6 으로 옮긴다(`setHeldItemSlot`, 이벤트 없음). 빈 칸을 고르는 이유: 손에 물건이 보이지 않고,
  숫자 키를 누를 때 클라이언트가 잠깐 바뀐 칸의 이름을 핫바 위(H − 59, 상자 안쪽)에 띄우는 것이 빈 칸으로 돌아오면
  바로 사라진다. 물건이 있는 칸으로 돌아오면 그 이름이 2초 동안 상자 뒤에 희미하게(상자 알파 232) 보인다.
- 대기 칸에 물건이 있어도 옮기지 않는다(복제 방지 §14). 그 물건의 사용은 §7.1 우클릭 행이 막는다.
- 원래 칸은 세션과 PDC `resona:dialogue_held_slot` 에 적고 닫을 때 돌려놓는다. 접속 때 PDC 가 남아 있으면 지우기만
  한다: 캐릭터를 붙일 때 `ProfileService.attach` 가 캐릭터에 저장된 칸으로 다시 맞추므로 PDC 값으로 덮지 않는다.
- **휠 판정**: 클라이언트는 서버가 되돌리기(취소 → 칸 다시 보냄) 전에 휠을 여러 칸 굴릴 수 있다. 대기 칸 6 에서 빠르게
  세 번 내리면 7, 8, 0 이 오는데 0 을 숫자 1 로 읽으면 1번 선택지가 강조되고, 이미 강조돼 있으면 **확인**된다.
  그래서 새 칸을 대기 칸 기준 원형 차이 d(−4 … 4)로 본다:
  - 앞 휠 입력에서 3틱 안에 온 칸 바뀜은 모두 휠이다(방향 = d 의 부호, 한 번에 한 칸만 움직임).
  - 그 밖에는 새 칸 0–3 = 숫자 1–4, 새 칸이 대기 칸 ±1·±2 = 휠(한 칸), 숫자 5–9 중 남는 칸은 버린다.
  - "같은 번호 한 번 더 = 확인"은 앞 번호 입력에서 4틱 이상 지나고 그 사이 휠 입력이 없을 때만.
- 숫자 6·8 키(칸 5·7)는 휠과 구별할 수 없어 휠처럼 강조를 옮긴다. 해가 없어 그대로 둔다.

### 7.3 다른 입력 처리기와의 관계

대화 밖의 F(전투 태세)·숫자(스킬)는 그대로 둔다. 대화를 열 때 전투 태세면 `StanceController.exit(session, false)`
로 먼저 푼다(무기는 태세 칸 8에 남고, 닫을 때 원래 칸 8로 돌아온다. 태세는 다시 F 로 켠다).

취소된 이벤트를 보지 않는 처리기(`ignoreCancelled = true`)는 대화가 LOWEST 에서 취소하면 저절로 빠진다:
`StanceController.onSwap`·`onHeld`·`onAttack`, `SwingController`·`BowAmmo`·`EquipmentManager` 의 `onHeld`,
`MenuKeyListener.onSwap`, `VanillaCombatListener.onPreAttack`, `SocialListener.onInteract`, `MobListener`,
`TutorialListener.onSneak`(Shift 를 취소하므로 튜토리얼 INTRO 단계가 대화의 Shift 로 끝나지 않는다).
아이템 사용 처리기 `ConsumableListener`·`BuffController`·`EquipmentManager.onInteract` 는 `useItemInHand() == DENY`
를 보므로 §7.1 의 DENY 로 빠진다.

**취소 여부를 보지 않는 처리기**(`PlayerInteractEvent` 는 허공 클릭이 처음부터 취소 상태라 이 처리기들이
`ignoreCancelled` 를 쓰지 않는다)에는 첫 줄에 "HUD 대화 중이면 반환"을 넣는다(`HudDialogueService.talking(p)`,
`MenuKeyListener` 의 `inCinematic` 검사와 같은 방식). 넣지 않으면 대화 중에 실제로 일어나는 일:

| 처리기 | 대화 중 일어나는 일 |
|---|---|
| `clazz/stance/StanceController.onInteract` | 손(대기 칸)에 직업 무기가 있으면 좌클릭 = 기본 공격(지팡이 탄·채찍), 우클릭 = 빠른 시전 |
| `zone/WaystoneService.onInteract` | NPC 옆 순간이동석 우클릭 → 이동 메뉴가 대화 위에 열림 |
| `profession/gather/GatherController.onInteract` | 채집 지점 우클릭 → 채집 시작 |
| `profession/craft/StationListener.onInteract` | 제작대 우클릭 → 제작 화면 |
| `dungeon/run/RiftListener.onInteract` | 균열 안 장치 우클릭 |

`zone/runtime/WorldRules.onInteract`(문·밟기 규칙)·`item/guard/VanillaGuard`·`BowAmmo.onDraw` 는 거부만 하거나 화살
상태만 맞추므로 손대지 않는다. 새 `PlayerInteractEvent` 처리기를 만드는 모듈은 같은 검사를 넣는다(`hud.md` 에도
한 줄 적는다).

---

## 8. 이동 잠금

결론: **걸음 속도 0 + 점프 수정자**(`modules/hud.yml` `dialogue.lock: walk`, 기본). 속성 수정자만 쓰면(`attr`) 실제
플레이어 기본 설정에서 화면이 크게 확대된다(§2.3). `none` 은 잠그지 않는다(멀어지면 거리 초과로 끝남).

- 잠글 때: 지금 걸음 속도와 `MOVEMENT_SPEED` 기본값을 PDC `resona:dialogue_walk_speed`·`resona:dialogue_move_base`
  (FLOAT·DOUBLE)에 **먼저** 적고 그다음 `setWalkSpeed(0)`. 점프는 일시 수정자 `resona:dialogue_lock_jump`
  (JUMP_STRENGTH, `MULTIPLY_SCALAR_1` −1, `addTransientModifier`, 저장 안 됨).
- 풀 때: `setWalkSpeed(백업)` 다음 `MOVEMENT_SPEED` 기본값을 백업 값으로 다시 맞춘다(`setWalkSpeed(v)` 는 기본값을
  v/2 로 덮어쓰므로, 누가 기본값을 따로 바꿔 둔 경우 그 값을 지킨다). 백업이 0 이하·NaN 이면 걸음 0.2·기본값 0.1.
  닫기·접속 정리 모두 같은 함수를 쓴다. 이 값들을 쓰는 다른 코드는 튜토리얼 인트로 컷신뿐이다(`Cinematic.freeze` 가
  `MovementLock.lock/unlock` 을 그대로 부른다, docs/modules/tutorial.md). 둘이 겹치면 먼저 건 쪽의 백업 하나만 남고, 먼저 푸는
  쪽이 둘 다 푼다.
- `setWalkSpeed` 는 능력치와 속성 기본값을 함께 바꾸고 **둘 다 플레이어 데이터에 저장된다**. 그래서 PDC 백업이 있으면
  접속 때 반드시 되돌리고 백업을 지운다. 서버가 멈춰 닫기가 안 돈 경우도 이것으로 풀린다. 이 접속 정리 처리기는
  `dialogue.enabled: false` 여도, HUD 모듈이 꺼져 있어도 등록한다(예전에 걸린 잠금을 풀어야 하므로).
- 관리자 명령 `/rpgdialogue unlock <플레이어>`: 세션을 끝내고 위 풀기를 강제로 돈다(백업이 없으면 0.2·0.1).
- 잠금이 새는 곳(알고 둔다, 거리 초과 8블록이 마지막 방어선):
  - 공중에서는 걸음 속도와 무관하게 비행 가속(0.02/틱)으로 옆으로 움직인다. 점프 중에 말을 걸면 내려올 때까지 조금
    밀린다.
  - 점프 강화 물약은 `JUMP_STRENGTH` 바깥에서 더해지므로 제자리 점프가 된다(+ 공중 이동).
  - 영혼 가속 같은 `ADD_VALUE` 이동 속도 효과(바닐라 마법 부여)는 기본값 0 위에 더해진다. RESONA 장비에는 없다.
  - 넉백·물살·피스톤은 막지 않는다(넉백은 피해라 어차피 끝).
- 이동 속도 수정자를 새로 만드는 코드는 `MULTIPLY_SCALAR_1`/`ADD_MULTIPLIED_*` 만 쓴다. `ADD_VALUE` 는 기본값 0 위에
  더해져 대화 중 움직이게 한다(지금 코드에는 없음).
- 같은 확대 문제가 튜토리얼 인트로 정지(`tutorial/runtime/Cinematic.freeze`, 속성 −1)에도 있다. 이 문서 범위 밖이라
  따로 고친다.
- 풀기: 닫기(모든 끝 이유), `PAUSED` 로 들어갈 때(§6.1), `CharacterUnloadEvent`(같은 틱, §6.7), `PlayerQuitEvent`,
  `PlayerKickEvent`, `PlayerDeathEvent`, 순간이동, `PlayerGameModeChangeEvent`, `PlayerJoinEvent`(남은 것 정리), 모듈
  끄기(`onDisable` 에서 온라인 전원).
- 창작·관전 모드는 잠그지 않는다(관전은 대화를 열지 않는다). 대화 중 모드가 바뀌면 끝낸다(창작에서 걸음 0 이 남지 않게).
- 카메라: 열 때 한 번 NPC 몸통(발 + 0.9)을 보게 돌린다(`Player.lookAt`, 시제품에서 확인: 얼굴이 십자선 위에 온다,
  `1280x720_g2/02`). 이미 25° 안이면 돌리지 않는다. 대화 중 고개는 자유(잠금은 이동만). 기준점이 NPC 가 아닌 장면
  (§1 앵커)은 돌리지 않는다.
- GUI 높이 240–270 에서는 선택지 상자가 NPC 얼굴 오른쪽을 가린다(§2.6). 보는 점을 NPC 의 오른쪽(플레이어 기준)으로
  0.6블록 옮겨 NPC 가 화면 왼쪽에 오게 하는 안(`face-offset`)은 **확인하지 않았다**. RUNTIME 이 설정으로 넣고 실제
  클라이언트에서 찍어 본 뒤 기본값을 정한다(기본 0). 선택지 상자는 x 0 … 157 이라 시제품(x 6 …)보다 얼굴 쪽으로 6px
  더 온다. 1280×720 배율 3 에서 얼굴 전체가 가려지면 기본값을 0 으로 두지 않는다(대화 중 NPC 얼굴이 보여야 한다).

---

## 9. 전투 규칙

- 열기 거절: `CombatService` 전투 상태, 사망, 관전, 탈것 위, 물속(머리), 활공 중(`isGliding`)·비행 중(창작 아님),
  이미 대화 중, 열린 상자 화면이 있음(RESONA 화면은 §1 대로 먼저 닫고 연다. 다른 상자·거래 화면이면 거절), 튜토리얼
  연출 중(`TutorialService.inCinematic`), 순간이동 대기 중(`WaystoneService.isTraveling`), 캐릭터 불러오는 중
  (`PlayerSession.isLoading`). 전투 거절 메시지는 새 키 `hud.dialogue.in_combat`(나머지는 말없이 거절).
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
  액션바·추적기는 기존 숨김과 같다. 프레임은 대화 중인데 blank 이유가 사라져 있으면(상자가 HUD 생성 전에 열림 등) 스스로 다시 걸어, 하단 줄·토스트가 상자 위에 그려지지 않게 한다.
- 알림(토스트): 대기열에 쌓고 **나이를 멈춘다**(같은 훅: 숨김 중에는 `toast-ms` 시계가 가지 않음). 대화가 끝나면
  쌓인 알림을 보통 순서로 보여 준다(닫힌 직후 바로 나오는 것 확인, §2.7). 대화 중 들어온 보상 알림은 합쳐진다.
- 실제 보스 바(바닐라·다른 플러그인): 위에 그대로 보인다. HUD 보스 바 3줄 다음인 4번째 줄(제목 y 60, 막대 y 69)에
  그려지고, 4줄 선택지 상자 윗변은 GUI 높이 240 에서 y 53 이라 겹친다. 대화는 전투 밖이라 드물다. 겹치면
  액션바(대화창)가 보스 바 위에 그려진다(그리기 순서: 핫바 < 보스 바 < 사이드바 < 액션바 < 제목 < 채팅).
- 제목·부제(지역 진입 등): 화면 가운데에 그려져 상자와 겹치지 않는다. 그대로 둔다.
- **다른 코드의 액션바**: 액션바는 한 줄이라 다른 코드가 `sendActionBar` 를 보내면 대화창이 그 문구로 바뀐다. 지금
  HUD 밖에서 직접 보내는 곳: `zone/runtime/ZoneTracker`(지역 진입·장소·경계), `zone/runtime/WorldRules`,
  `zone/WaystoneService`, `item/drop/GroundDrops`, `item/guard/ConsumableListener`, `clazz/engine/SkillEngine`·
  `StanceController`(HUD 가 없을 때만), `quest/runtime/QuestPresenter`, `dungeon/run/RiftRun`·`RiftManager`,
  `tutorial/runtime/Cinematic`, `zone/terrain/Pregen`. 대화 중에는 이동·사용이 막혀 대부분 오지 않지만 줍기·지역
  알림은 올 수 있다. 그래서 대화 중 유지 재전송은 **5틱**(0.25초)이다: 다른 문구가 끼어도 0.25초 뒤 상자가 돌아온다.
  그 문구 자체는 잃는다(채팅·알림으로 다시 보내지 않음).

### 10.1 채팅

- 바닐라 채팅은 화면 왼쪽 아래(x 0 … 약 324, 채팅 폭 기본 320, 아래 끝 H − 40 부근)에 그려지고 액션바 **위**에
  그려진다. GUI 640 폭에서 상자 왼쪽 절반(초상화·본문 앞부분)을 덮고, GUI 320–426 폭에서는 상자 거의 전체를 덮을 수
  있다(`1280x720_g3/07_with_chat.png`: 3줄이 안내 줄까지 덮음). 채팅 배경이 반투명이라 아래 글이 비치지만 두 글이
  겹쳐 읽기 어렵다. 서버는 채팅 위치·폭을 바꿀 수 없다.
- 그래서 대화 중에는 그 플레이어에게 가는 **플레이어 채팅을 잠시 모아 둔다**(본인이 친 줄도 포함 — 본인 줄만 빼면 그 줄이 상자 왼쪽을 덮는다)(계정 설정 `dialogue.hold-chat`, 기본
  켬): `AsyncChatEvent` HIGHEST 에서 대화 중인 받는 사람을 `viewers()` 에서 빼고, 그 사람 몫으로
  `renderer().render(...)` 한 줄을 세션 대기열에 넣는다(최대 50줄, 넘치면 오래된 것부터 버리고 "채팅 n줄 생략" 한
  줄). 닫을 때(모든 끝 이유) 순서대로 보낸다. 귓속말·파티·길드 채널도 같은 이벤트를 지나면 똑같이 모인다.
  `hud/dialogue` 패키지 안의 처리기라 채팅 모듈 파일은 고치지 않는다.
- RESONA 의 시스템 문구(`Messages.send`)와 다른 플러그인의 `sendMessage` 는 모으지 않는다(대화 중 일어난 일의
  결과라 바로 보여야 한다). 열기 전에 이미 떠 있던 채팅 줄은 바닐라대로 10초 뒤 사라진다.
- 끈 경우(`hold-chat: false`): 지금 시제품처럼 채팅이 상자 위에 그려진다.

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

`screen_fonts.json` 에 §5.1 tops 가 없거나 §16 의 `hud.dialogue.*` 글리프가 하나라도 `glyphs.json` 에 없으면 시작
로그에 `hud dialogue disabled: <이유>` 를 남기고 모든 HUD 지점을 상자 화면으로 연다. `@dlg` 초상화·`@dlg3` 재화
아이콘·의뢰 카드 표식이 없는 것은 끄는 이유가 아니다(초상화 없는 배치·글자만으로 그림). 줄 폰트 이름은 `ScreenFonts`
에서 찾고, 글리프 폭은 `glyphs.json` 의 `width`(= 클라이언트 전진폭)를 그대로 쓴다.

---

## 13. 성능

- 액션바 한 번 = 조각 약 60개(공백 이동 포함). 시제품 컴포넌트를 JSON 으로 계산하면 약 3 KB(추정, 실측 아님).
- 타자 중 20회/초 → 쪽 하나(약 2초) 동안 약 60 KB/초, 한 사람 기준. 그 밖에는 바뀔 때 + 다음 화살표 8틱 + 유지
  5틱마다(§10: 다른 액션바가 끼었을 때 0.25초 안에 돌아오게. 약 12 KB/초). 바닐라 액션바는 60틱 뒤 사라지므로
  5틱이면 늘 보인다. 동시에 타자 중인 사람이 많을 때의 서버 부하는 RUNTIME 이 재고(§17), 넘치면 타자 재전송을
  2틱마다로 내린다(설정 `dialogue.type-interval-ticks`, 기본 1).
- 렌더는 상태가 바뀔 때만 다시 만든다(`HudLine` 재사용). 쪽 나누기는 마디를 열 때 한 번.
- 클라이언트: 줄 폰트 10개 ≈ 47 MB(§5.1). 글리프 텍스처는 합쳐 0.1 MB 미만.

---

## 14. 악용 방지

- 대화창은 아이템을 만들지 않는다(가짜 아이템 없음) → 복제 경로 없음. 대기 칸 이동은 `setHeldItemSlot` 만.
- 선택 확인 때 다시 검사: 세션의 마디 = 지금 마디, NPC 거리, 캐릭터 같음, 조건(`DialogueRunner.valid`), 잠김 여부.
- 입력 간격 4틱, 같은 틱 두 번 확인 무시. 행동(`give`·`teleport`·`command`)은 세션당 한 번(이미 있는 규칙).
- 대화 중 상자 화면을 열거나 인벤토리를 클릭해도 대화 행동이 실행되지 않는다(클릭 취소).
- 이동 잠금이 남아 "못 움직이는" 상태가 되지 않게 접속 때 항상 정리(§8). 걸음 속도 방식이면 PDC 백업에서 복원.
  `PAUSED`·예외·모드 변경·캐릭터 내리기에서도 푼다(§6.1·§6.7). 관리자 `/rpgdialogue unlock`.
- 대화 중에는 다른 플러그인 명령을 막지 않는다. `/spawn` 등으로 순간이동하면 대화가 끝난다.
- 대화 중 손의 물건(대기 칸)은 쓸 수 없다: 블록·허공 우클릭은 사용 거부, Q 는 취소, F 는 취소, 인벤토리 클릭은 취소.
  물약을 마시거나 진주를 던지거나 블록을 놓을 수 없다(§7.1).
- 대화 중 주변 기능(순간이동석·채집·제작대·균열 장치·다른 NPC·플레이어 메뉴·탈것)은 열리지 않는다(§7.1·§7.3).
- 대화 중 공격 없음: 모든 엔티티 좌클릭이 `PrePlayerAttackEntityEvent` 에서 취소된다. 그래서 "대화로 멈춘 채 때리기"
  가 없다. 몹이 표적으로 삼거나 피해를 받으면 끝나므로 대화로 몸을 숨길 수도 없다.
- 조작한 클라이언트가 칸 바꾸기 패킷을 한 틱에 여러 번 보내도 입력 간격(4틱)·마디 번호·같은 틱 무시로 행동은 한 번.
  열기·닫기를 빠르게 되풀이하는 것은 닫힌 뒤 1초 다시 열기 금지(§9)로 막는다.
- 채팅 대체의 `ClickEvent.callback` 은 그 세션의 마디 번호를 담아, 지난 줄을 눌러도 지금 마디가 아니면 버린다.

---

## 15. 구현 트랙 (파일 소유가 겹치지 않음)

### 15.1 ART 트랙

| 파일 | 내용 |
|---|---|
| `tools/pack/gen/hud_dialogue.py` (새로) | §4·§5.2 조각 전부, `--write-decl` 로 `hud_dialogue.yml` 작성, 미리 보기 |
| `resourcepack/glyphs/hud_dialogue.yml` (새로, 생성) | §16 이름 그대로 |
| `resourcepack/fonts/screen/fonts.yml` | §5.1 tops 추가(주석 포함) |
| `resourcepack/build/previews/hud_dialogue.png` | 게임 화면 위 합성 ×2, **320×240 과 640×360 두 크기**: 선택 4줄 / 잠김(설명 줄) / 기다림 / 초상화 없음 / 긴 역할·장소 탭 / 확인 / 의뢰 카드 |
| (선택) 아이콘 변형 `icon.currency.<id>@dlg3` | `resourcepack/glyphs/icons.yml`·`icons_ui.yml` 의 재화 아이콘에 글리프별 변형 한 줄(§5.4). 그 파일을 다른 트랙이 고치는 중이면 더하기만 한다 |

ART 트랙이 고치지 않는 것: `tools/pack/gen/portraits.py`·`resourcepack/glyphs/portraits.yml`(PORTRAITS 트랙 소유,
`@dlg` 변형 한 줄은 PORTRAITS 트랙에 요청, §5.3).

그림 규칙: `DESIGN_GUIDE.md` 금테 어두운 판. 시제품 조각(`tools/client/scripts/dialogue_proto/gen_proto_pack.py`,
`proto_pieces_x4.png`)이 출발점이고 최종 품질로 다시 그린다: 바닥 `ink.2` 알파 232, 바깥선 `ink.1`, 금선 `gold.3/1/2`
새김, 안쪽 테 `ink.0`, 모서리 청록 장식(`frame_corners`, 팔 14), 본문 받침 선, 안내 줄 구분선(`ink.1`/`ink.3`).
`gen.screens` 의 `mk`·`paint_rings`·`plate_mask`·`portrait_frame`·`frame_corners` 를 쓴다. 키 칩 글자는 3×5 픽셀
글꼴(`parch.5`), 잠김은 `ink.5/4` 테.

### 15.2 RUNTIME 트랙

| 파일 | 내용 |
|---|---|
| `gg/resona/hud/dialogue/` (새 패키지) | `HudDialogueService`(열기·닫기·상태·`talking(Player)`), `DialogueSession`, `DialogueRenderer`(§4, `HudLine`·`TextLayout`·`FontMetrics`), `DialogueInput`(§7 처리기), `MovementLock`(§8, 접속 정리 포함), `ChatHold`(§10.1), `ChatDialogue`(§12.1), `DialogueGlyphs`(§16 이름 → `Glyphs.Glyph`, 초상화는 `NpcPortraits.resolve(npc, mood, 술어)` 로) |
| `npc/runtime/DialogueRunner` | `render`·`openMore` 가 HUD 서비스를 부른다(최소 변경). `talking()` 이 HUD 세션은 화면 조건 없이 센다(§1). `Action.Open` 전 `pause`(레지스트리 대상은 끝), 화면 닫힘 → `resume`. 기준점 엔티티를 HUD 세션에 넘긴다 |
| `npc/runtime/NpcListener` | `onInteract` 첫 줄: HUD 대화 중이면 반환(입력은 `DialogueInput` 이 받음) |
| §7.3 의 처리기 5개: `clazz/stance/StanceController.onInteract`, `zone/WaystoneService.onInteract`, `profession/gather/GatherController.onInteract`, `profession/craft/StationListener.onInteract`, `dungeon/run/RiftListener.onInteract` | 첫 줄 "HUD 대화 중이면 반환" 한 줄씩만. 다른 트랙 파일이다(직업 후속·월드·전문 기술·던전): 고치기 직전에 다시 읽고 `git diff` 로 남이 고치는 중이면 그 줄만 더한다. `WaystoneService` 는 지금 다른 작업이 고치는 중이다 |
| `ui/settings/SettingsMenu` | 대화 설정 줄(글 속도·표시 방식·채팅 모으기·마우스 안내·글자 소리). 같은 방식으로 한 묶음만 더한다(UI 감사 트랙과 공유) |
| `npc/runtime/BuiltinActions` | `skill_reset` 확인만 HUD 확인으로 |
| `quest/menu/QuestScenes` | `screen()` 빌더 대신 HUD 장면(§6.6). `chooseReward` 그대로 |
| `tutorial/menu/TutorialScreens` | `offer`·`skipConfirm`·`guideTalk` 만 |
| `hud/HudService`, `hud/runtime/HudRuntime` | `blank(...)`(보스 바 제목만 비우기) + 숨김 중 알림 나이 멈춤(§10) |
| `hud/HudModule` | 서비스 등록, 시제품 3줄 제거 |
| `modules/hud.yml` 의 `dialogue:` 절 | `enabled`, `text-cps` 35, `type-interval-ticks` 1, `idle-timeout-s` 180, `park-slots` [6, 5, 7](§7.2), `lock`(`walk` 기본 · `attr` · `none`), `face-offset` 0, `face-npc` true, `face-threshold-deg` 25, `input-gap-ticks` 4, `click-gap-ticks` 8, `sneak-grace-ticks` 10, `keepalive-ticks` 5, `chat-hold-max` 50, `tick-sound` |
| `lang/ko_kr/hud.yml` `hud.dialogue.*` | 안내 문구(`고르기`·`확인`·`다음`·`넘기기`·`닫기`·`떠나기`·`잠김`·`이전`), 채팅 대체 줄, `in_combat`, `chat_skipped`(채팅 n줄 생략), 설정 화면 문구. 이미 있는 `npc.dialogue.place`·`more`·`more_intro`·`changed`·`next` 는 `npc.yml` 그대로 쓴다 |
| 계정 설정 `dialogue.text-speed`, `dialogue.mode`, `dialogue.hold-chat`, `dialogue.mouse-hints`, `dialogue.tick-sound` | `hud.settings` 와 같은 저장소 |
| 테스트 `src/test/java/gg/resona/hud/dialogue` | 배치(§4 좌표가 글리프 ascent 와 맞음, 모든 조각이 x −158 … 157 안, 탭 오른쪽 끝 ≤ 151), 쪽 나누기, 상태 전이, 입력 매핑(휠 빠르게 굴리기 7·8·0 이 숫자 1 이 되지 않음), 잠금 정리(백업 0 이하, `CharacterUnloadEvent` 순서) |
| `ScreenPreview` 옆 `/rpgdialogue preview <scene>`, `/rpgdialogue unlock <player>` | 관리자용 HUD 미리 보기·잠금 강제 해제 |

RUNTIME 이 고치지 않는 것: `npc/runtime/NpcPortraits.java`(PORTRAITS 트랙, 이미 있는 술어 오버로드만 부른다),
`profile/ProfileService`(칸 저장은 §6.7 순서로 맞춘다), 채팅 모듈(§10.1 은 이벤트 처리기만).

RUNTIME 은 팩 파일(`resourcepack/**`, `tools/pack/**`)을 건드리지 않는다. ART 는 Java 를 건드리지 않는다.
둘 사이의 약속은 §16 이름과 §4 ascent·tops 뿐이다. 팩과 jar 는 짝으로 빌드한다(팩 빌드가 플러그인이 읽는
`glyphs.json`·`screen_fonts.json` 을 다시 만든다).

### 15.3 시제품 정리 (RUNTIME 첫 커밋)

- `plugin/src/main/java/gg/resona/hud/dialogue/DialogueProbe.java` 삭제.
- `HudModule` 의 `dialogueProbe` 필드와 등록·해제 3줄 삭제.
- `tools/client/scripts/dialogue_proto/` 는 ART 가 최종 조각을 넣은 뒤 지운다(검증 화면은 `resourcepack/build` 에 남음).

---

## 16. 글리프 이름 계약

폰트 `resona:hud_dialogue`. 이름·크기·ascent 를 바꾸려면 이 표를 먼저 고친다.

| 이름 | 크기 | ascent |
|---|---|---|
| `hud.dialogue.box.l`, `hud.dialogue.box.r` | 158 × 74 | 47 |
| `hud.dialogue.portrait_frame` | 56 × 56 | 40 |
| `hud.dialogue.tab.left` | 8 × 16 | 55 |
| `hud.dialogue.tab.mid_1`, `_2`, `_4`, `_8`, `_16`, `_32`, `_64`, `_128` | n × 16 | 55 |
| `hud.dialogue.tab.right` | 14 × 16 | 55 |
| `hud.dialogue.next_0` / `hud.dialogue.next_1` | 9 × 7 | −1 / −2 |
| `hud.dialogue.end` | 9 × 7 | −1 |
| `hud.dialogue.key.f`, `key.shift`, `key.wheel`, `key.lmb`, `key.rmb`, `key.1_4` | 높이 11 (폭: f 11, shift 26, wheel 9, lmb 9, rmb 9, 1_4 18) | −10 |
| `hud.dialogue.choices.bottom` | 158 × 5 | 61 |
| `hud.dialogue.choices.top_1` … `top_4` | 158 × 5 | 80 / 94 / 108 / 122 |
| `hud.dialogue.choices.row_<k>`, `row_<k>.selected`, `row_<k>.locked` (k = 0–3) | 158 × 14 | 75 + 14k (75 / 89 / 103 / 117) |
| `hud.dialogue.card.main`, `card.side`, `card.daily`, `card.bounty` | 9 × 9 | 36 |
| `hud.dialogue.card.objective` / `card.reward` | 9 × 9 | 23 / 10 |
| `screen.portrait.<id>@dlg` (폰트 `resona:screen_dlg`, PORTRAITS 트랙이 선언) | 48 × 48 | 36 |
| `icon.currency.<id>@dlg3` (폰트 `resona:icons_dlg3`, 선택) | 8 × 8 | 9 |

- 선택지 줄·상자 그림에 들어 있는 것(따로 글리프 없음): 줄의 빈 번호 칩, 강조 줄의 `>` 표시와 밑줄, 잠김 줄의 자물쇠·회색
  칩, 상자의 본문 받침 선(상자 행 6)·안내 줄 구분선(행 52/53, x −92 … 151).
- 폭: 모든 조각은 그림 오른쪽 끝 열까지 불투명해야 한다(전진폭 = 마지막 불투명 열 + 1, `fonts.py`). 오른쪽에 투명
  열을 남기면 그다음 펜 위치가 어긋난다. RUNTIME 은 `glyphs.json` 의 `width` 만 믿는다.
- 키 칩 폭은 그림이 정한다. 위 폭과 다르면 ART 가 이 표를 먼저 고치고 RUNTIME 에 알린다(안내 줄 폭 171 계산, §4.1).

줄 폰트: `resona:screen/body_-102`, `_-88`, `_-74`, `_-60`, `_-38`, `_-23`, `_-10`, `_3`, `_24`, `resona:screen/heading_-40`.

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
- (검토 때 더함) **GUI 320×240(1280×960 배율 4)** 화면: 계산만. 최종 316 폭 상자·158 폭 선택지 상자·탭 안 역할
  줄·선택 설명 줄은 한 번도 그려 보지 않았다. 시제품 화면은 모두 340 폭이다.
- 휠을 빠르게 굴릴 때 7·8·0 이 오는지(§7.2)는 이론이다. 시제품 로그에는 한 칸씩만 있다. RUNTIME 이 실제 클라이언트에서
  빠르게 세 칸 굴려 로그로 확인한다.
- 다른 처리기 가드(§7.3): 대화 중 순간이동석·채집 지점·제작대 우클릭, 직업 무기를 대기 칸에 둔 채 좌클릭을 시험하지
  않았다.
- 채팅 모으기(§10.1), 대화 중 다른 액션바가 끼어드는 경우(§10), `PAUSED` 감시, `CharacterUnloadEvent` 순서: 설계만.
- E 인벤토리 안 클릭 취소: 시험하지 않았다(§2.2).
- 자막을 켠 클라이언트, F1, 채팅 폭·크기를 바꾼 클라이언트: 보지 않았다.

---

## 18. 검토 반영 (2026-12-18)

시제품 화면(`resourcepack/build/screens/dialogue/proto/` 전부)과 코드를 대조한 검토에서 고친 것. 시제품 화면이
보여 준 것(액션바 한 줄 그리기, 재전송 깜박임 없음, 배율 무관 배치, 커서 없는 입력, 걸음 속도 잠금의 화면 확대 없음)은
그대로 인정한다. 아래는 화면·코드로 보아 틀렸거나 빠진 것이다.

1. **상자 폭 340 → 316, 선택지 상자 164 → 158**(§0·§3·§4·§16). 1280×720 배율 4 는 바닐라에서 고를 수 없고(최대 3),
   바닐라가 허용하는 가장 좁은 GUI 는 320 폭(4:3·5:4 화면의 "자동")이다. 340 은 거기서 잘린다. 서버는 GUI 크기를 모르므로
   배치 하나가 320 에 맞아야 한다. 세로 좌표(본 상자)는 그대로, x 좌표만 다시 냈다. 본문 폭 258 → 238(초상화 없음
   318 → 298).
2. **선택지 상자를 7px 올림**(§4.3·§5.1·§16): 시제품 배치대로 탭 오른쪽에 역할·장소를 그리면 선택지 아래 뚜껑과 겹치고
   상자 윗 테두리 위에 글자가 얹힌다. 선택지 상자 아래 끝을 이름 탭 위(b 122)로 올리고, 역할·장소를 **이름 탭 안**으로
   옮겼다. 탭 런에 `mid_128` 추가. 줄 폰트 tops −95/−81/−67/−53 → −102/−88/−74/−60.
3. 숫자 오류: 4줄 선택지 상자 윗변 "H − 185 / y 55" 는 뚜껑 높이를 두 번 뺀 값이었다(시제품 실제 y 60). 안내 줄 구분선
   "b 52/53" 은 상자 안 행 번호였다(화면 b 60/59). 패딩 행 수(ascent 와 같음). 실제 보스 바는 4번째 줄(y 60·69).
4. **선택 설명 줄**: 안내 줄 왼쪽에 남는 칸이 60px 라 잠김 이유·팁이 들어가지 않는다. 설명이 있는 선택지를 강조하면
   안내 줄을 `[F]확인` 만 남기고 195px 를 설명에 준다(§4.1).
5. **휠·숫자 판정**(§7.2): 대기 칸 6 에서 휠을 빠르게 굴리면 7·8·0 이 와서 0 이 숫자 1 = 확인이 될 수 있다. 휠 직후
   3틱 규칙과 원형 차이 판정을 넣었다. 대기 칸은 5·6·7 중 **빈 칸 우선**(손의 물건·칸 이름 깜박임·직업 무기 공격 방지).
   대기 칸 PDC 를 접속 때 덮지 않는다(`ProfileService.attach` 가 캐릭터 칸으로 맞춤).
6. **취소를 보지 않는 처리기**(§7.3, 새 절): 문서는 "모든 처리기가 대화 중인지 본다"고 했지만 `StanceController.onInteract`
   (좌클릭 기본 공격·우클릭 빠른 시전), `WaystoneService`·`GatherController`·`StationListener`·`RiftListener` 의
   `onInteract` 는 취소 여부를 보지 않는다. 대화 중 순간이동석·채집·제작대가 열리고 직업 무기면 공격이 나간다. 한 줄
   가드를 넣고 트랙 파일 목록에 더했다(§15.2). 블록·허공 우클릭의 아이템 사용(물약·진주·블록 놓기·상자 열기)과 다른
   엔티티 우클릭(플레이어 메뉴·탈것)도 막는다(§7.1).
7. Shift 는 이벤트를 취소한다(튜토리얼 INTRO 단계가 대화의 Shift 로 함께 끝나지 않게), 열고 10틱은 버린다. 좌클릭
   넘기기는 8틱 간격(누르고 있으면 반복해서 옴). 공격 취소는 NPC 뿐 아니라 모든 엔티티.
8. **이동 잠금이 남는 경우**(§6.1·§6.7·§8): `PAUSED` 에서는 잠금을 풀고 1초 감시를 둔다(back 이 안 불리면 영원히 잠김).
   `CharacterUnloadEvent` 같은 틱에 칸·잠금 복귀(바로 뒤에 칸이 캐릭터에 저장됨). 모드 변경·예외·`dialogue.enabled`
   끄기에서도 끝낸다. 속성 기본값도 백업·복원, 백업 0 이하면 기본값. 접속 정리는 모듈이 꺼져 있어도 돈다. 관리자
   `/rpgdialogue unlock`. 새는 경우(공중 이동, 점프 강화, `ADD_VALUE`)를 적었다.
9. **열기 거절 조건 보강**(§9): 활공·비행, 다른 상자·거래 화면, 튜토리얼 연출, 순간이동 대기, 캐릭터 불러오는 중.
10. **채팅**(§10.1, 새 절): 채팅이 상자 위에 그려지고 GUI 320–426 에서는 상자 거의 전체를 덮는다. 대화 중 플레이어
    채팅을 모았다가 닫을 때 보낸다(설정으로 끔).
11. **다른 코드의 액션바**(§10): HUD 밖에서 `sendActionBar` 를 직접 보내는 곳이 12곳 있어 대화창을 덮어쓴다. 유지
    재전송 1.5초 → 5틱.
12. **호출 지점**(§1): 빠진 상자 확인 화면(`JournalMenu`·`SettingsMenu`·`MainMenuService`·`CharacterMenu`·`GuildUi`)
    추가. 상자 → HUD 전환(`stepDetail` → `offer`), 레지스트리 대상(상점 등)은 화면을 열기 전에 닫기, NPC 없는 장면의
    기준점, `DialogueRunner.talking()` 의 화면 조건을 적었다.
13. **트랙 소유**(§5.3·§15): `portraits.py`·`portraits.yml` 은 PORTRAITS 트랙 소유라 ART 가 고치지 않는다(요청만).
    `NpcPortraits.java` 는 고치지 않고 이미 있는 술어 오버로드를 쓴다(§4.2: `resolve` 는 늘 id 를 돌려주므로 `@dlg`
    유무로 "초상화 없음"을 정한다). 공유 파일(가드 5개, `SettingsMenu`)은 "다시 읽고 더하기만". 거절 메시지 키를
    `hud.dialogue.in_combat` 하나로 맞췄다(`npc.dialogue.in_combat` 는 없음).
14. 글리프 계약(§16): 재화 아이콘 `@dlg3` 의 ascent(9)·폰트, 그림에 들어 있는 것(번호 칩·`>`·자물쇠·구분선), 오른쪽 끝
    열 불투명 규칙, 키 칩 폭이 바뀔 때의 순서를 더했다. 줄 폰트 이름 갱신.
15. 그 밖: 타자 소리 자막 없음(자막 칸과 겹침), F1 은 막을 수 없음, 쪽 수를 새 폭으로 다시 셈(대략), 설정 키·명령·테스트
    항목 보강, §17 에 확인하지 못한 것 추가(320×240 화면, 빠른 휠, 가드, 채팅 모으기 등). **이 검토는 문서만 고쳤고
    실제 클라이언트에서 새 배치를 찍지 않았다.**

---

## 19. RUNTIME 확인 기록 (2026-12-18)

실제 클라이언트(`tools/client/session.py`, 대본 생성기 `tools/client/scripts/gen_hud_dialogue_runtime.py`)로 jar·팩을
짝으로 올려 찍은 것. 화면은 `resourcepack/build/screens/dialogue/runtime/` 아래.

**클라이언트에서 확인함** (`flow_1280x720_g2`):

- 오르반 대화: 이름 탭·역할·타자·선택지·안내 줄, 설명이 있는 선택지를 강조하면 안내 줄이 `[F]확인` 만 남고 설명
  줄이 나온다(§4.1).
- `PAUSED`(대장간 화면): 상자가 사라지고 걸음 속도 0.1·대기 칸이 풀린다. Esc 로 닫으면 `CHOOSING` 으로 돌아오고 다시
  잠긴다(속도 0, 대기 칸 6).
- E 인벤토리: 상자 위에 어둡게 뜨고, 안의 클릭은 취소된다(검이 그대로).
- 알림: 대화 중 온 알림은 묻어 두었다가 Shift 로 닫은 뒤 나온다. HUD·들고 있던 칸 복귀.
- 레지스트리 대상(가론 상점): `paused` 뒤 `close reason=end`, 상점에서 속도 0.1.
- 몹 표적 → `close reason=target`, NPC 가 12블록 멀어짐 → `close reason=distance` + "너무 멀어져 대화가 끊김".

**클라이언트에서 확인함** (`flow2_1920x1080_g2`, GUI 960×540):

- 우클릭을 누른 채 13초(반복 4–5틱, 고르지 않음): `CHOOSING` 에서 한 번도 고르지 않았다. 인사 쪽(`WAITING`)은 늦게 온
  반복 하나로 다음 장면(선택지)으로 넘어갔다. 되돌릴 수 없는 동작은 선택지뿐이라 그대로 둔다.
- 휠 한 칸씩: 서버 로그 `slot 7 WHEEL 1`·`slot 7 WHEEL 1`·`slot 5 WHEEL -1`, 강조가 한 줄씩 움직인다. 서버가 1.5초
  멈춘 틱(`core/resource_ticker`)이 있어 두 장은 다시 그리기 전 화면이 찍혔다(손 칸이 아직 7·0).
- 실제 보스 바(`/bossbar`): 대화 중 HUD 줄(나침반·지역·알림)은 제목만 비고, 진짜 보스 바는 같은 높이에 그대로 남는다.
  닫은 뒤 HUD·알림·손 칸이 돌아오고 보스 바 위치가 바뀌지 않는다(`blank` 순서 유지).

**클라이언트에서 확인함** (`settings_1920x1080_g2`): 설정 화면 3쪽에 대화 묶음(대사 속도·표시 방식·채팅 모으기·마우스
안내·글자 소리)이 나오고, 대사 속도를 좌클릭하면 보통 → 빠름으로 바뀌어 설명 줄에 바로 보인다. 다음 쪽 화살표는 마지막
쪽에서 꺼진다.

**코드·테스트로만 확인함**: `CharacterUnloadEvent`·퇴장 처리기가 `LOWEST` 에서 같은 틱에 닫음(반사 테스트), 접속
정리가 모듈과 상관없이 `LOWEST` 로 먼저 돎, 시간 초과, 쪽 나누기·배치·상태 전이·대기 칸 판정.

**찾은 것과 고친 것**:

- 우클릭을 누르고 있으면(또는 QA 클라이언트에서 버튼이 눌린 채 남으면) 4–5틱마다 반복이 오는데 간격이 고르지 않아
  클릭 간격(8틱) 규칙을 넘는 반복이 선택지를 골랐다(가론 상점이 키를 누르기 전에 열림). `CHOOSING` 에서 마우스 확인은
  16틱 간격을 둔다(`DialogueFlow.pickGap`, 테스트 `unevenHeldRepeatsNeverPick`).
- **휠 여러 칸이 한 프레임에 합쳐지는 경우**: XTest 로 세 칸을 0.01초 간격으로 굴리면 클라이언트가 한 번에 6 → 0 으로
  칸을 바꾼다. 서버가 받는 것은 "칸 0" 하나뿐이라 숫자 1 과 구별할 수 없다(§7.2 의 7·8·0 규칙은 칸이 하나씩 올 때만
  막는다). 이때 1번 줄이 강조되고, 곧이어 숫자 1 을 누르면 바로 확인된다(확인되는 것은 화면에 강조된 줄이라 엉뚱한 줄이 골라지지는 않는다). 사람 손으로 굴리는 휠은 한 칸씩 온다(한 칸씩
  굴린 경우는 확인). 논리는 바꾸지 않았다.

**확인하지 못한 것**:

- GUI 높이 360(1280×720 배율 2)에서 알림이 위에 있으면 HUD 가 보스 바 여러 줄을 써서 진짜 보스 바가 화면 밖으로 밀린다
  (바닐라는 화면 높이의 1/3 까지만 그린다). HUD 모듈 쪽 문제로, 대화창과 상관없다. GUI 540 에서는 보인다(위).
- 다른 액션바가 끼어드는 순간(0.05초 뒤 화면에서 잡지 못함, 0.5초 뒤에는 상자가 돌아와 있음).
- 채팅 모으기(두 사람 필요), 순간이동석·채집·제작대 가드, 시간 초과(단위 테스트만).
- 타자 소리는 팩에 `ui.dialogue.tick` 이 없어 `minecraft:ui.button.click` 을 임시로 쓴다.
- 초상화 배치: 20:25 팩(`@dlg` 초상화가 들어온 뒤)으로 1280×720 배율 3 에서 오르반 초상화·이름 탭·4줄 선택지가 제자리에
  그려지는 것, 잠긴 줄(회색·자물쇠)과 선택지 6개의 "다른 용건 · 3개" 넘김 줄을 봤다(`face_1280x720_g3`). 그 앞의 화면은
  모두 "초상화 없음" 배치다.
- **`face-offset` 기본값은 정하지 못했다(0 그대로).** 1280×720 배율 3 에서는 본 상자 윗변이 화면 가운데에 오고 선택지
  상자가 가운데 바로 오른쪽 위를 차지한다. 몸통(발 + 0.9)을 화면 가운데에 두면 얼굴(약 0.7 위)이 선택지 상자 왼쪽 끝에
  걸린다는 계산이고, 0.6 이면 얼굴이 상자 왼쪽으로 빠진다. 그러나 시험 대본의 자리 잡기(NPC 3블록 앞으로 순간이동 →
  모험 모드)가 블록 위로 밀려 올라가거나 물에 떠서 조준이 틀어져, 세 번 찍은 화면 어디에도 NPC 얼굴이 제대로 잡히지
  않았다. 실제 화면으로 확인하기 전에는 기본값을 바꾸지 않는다. 다음에 볼 때는 평평한 바닥에 플레이어를 세우고
  (`/tp` 뒤 `wait_world`, 발밑 블록 확인) 서버 `face()` 경로로 연 화면을 찍는다.

## 20. 통합 확인 기록 (2026-12-19)

jar 와 팩을 짝으로(`Resona-0.1.0.jar` + 그 jar 에 든 `resona-pack.zip`) 서버 복사본(포트 25597, `accepts-transfers=true`)에
올리고 실제 클라이언트로 찍었다. 대본 생성기 `tools/client/scripts/gen_hud_dialogue_int.py --fin`, 화면은
`resourcepack/build/screens/dialogue/int/` 아래. 단위 테스트(`gg.resona.hud.*`·`npc.*`·`quest.*`·`tutorial.*`·
`ui.screen.*`) 41묶음 300개 통과. 서버 자체 점검 "HUD dialogue: ready (lock=walk, 35 cps)", 대화 글리프 빠짐 없음.

**클라이언트에서 확인함**:

- 초상화 있는 허브 NPC(오르반): 첫 만남 타자·대기 화살표·선택지·강조·두 쪽 대사, F 로 쪽 완성·넘김(`fin1_1280x720_g2`
  11–19). 배율 3(1920×1080)에서 같은 화면(`fsize_1920x1080_g3` 11–15)과 연락선 도착 장면(갑판장 초상화, 01).
- 초상화 없는 대체 배치: 튜토리얼 건너뛰기 확인(`fin1` 06–08, `fin4` 06–08).
- 퀘스트 제안: 미라 편지 제안 세 쪽 → 카드(목표·보상 아이콘, 수락·거절), 거절하면 인사로 돌아가고, 다시 열어 수락 →
  "퀘스트 수락" 알림. 튜토리얼 퀘스트 제안 수락, 오르반 퀘스트 대화 두 쪽 뒤 "목표 완료" 알림(`fin2` 21–36).
- 여러 쪽 대사의 타자·F 넘기기(`fin3a_1280x720_g2` 02–04, 앞선 `main2_pgq_1280x720_g2` p1–p7).
- 대화 중: E 인벤토리(상자 위, 클릭 취소), W 누름·점프(위치 그대로, 속도 0·walkSpeed 0·대기 칸 6), 휠, Q·7(대기 칸이라
  변화 없음), Esc 일시정지 메뉴 위에 상자 유지 → 돌아오면 그대로, Shift 로 닫기(`fin1`·`fin2` 01–09).
  맞으면 `close reason=damage`, 짧은/14블록 순간이동 `close reason=teleport`(`fin2` 10–15). 닫을 때마다 속도 0.1·
  walkSpeed 0.1·원래 칸으로 돌아옴(탐침).
- 접속 끊기 → 다시 접속(transfer): `close reason=quit`, 다시 들어오면 상자 없음·HUD 정상·속도 0.1·walkSpeed 0.1·칸 0,
  F 자세·스킬 1·걷기 정상(`fin4_1280x720_g2` 10–15).
- 전투 키: 자세에서 말 걸기 → 닫은 뒤 F 자세·스킬 1·자세 끄기 정상(`fin3a` 09–15).
- 밝은 방(흰 콘크리트, 정오)에서 상자(`fin3a` 16). 밤 장면은 `fsize_1920x1080_g3` 30 이 대장간 화면에 가려 쓸 수 없었다.
- 퀘스트 추적기 제목 "? 진행 중인 퀘스트"(아래 고친 것, `fin3a` 01·09).

**찾은 것과 고친 것**:

- 튜토리얼 건너뛰기 확인: 세 번째 본문 줄(주의)이 질문을 선택지가 없는 쪽으로 밀어냈다. 주의를 "건너뛴다" 선택지의
  설명으로 옮겼다(`tutorial/menu/TutorialScreens.skipConfirm`).
- 퀘스트 추적기 제목이 "?□": 아이콘 뒤 공백이 아이콘 글꼴을 물려받아 두부 상자로 그려졌다. 아이콘과 공백을 형제로
  묶었다(`hud/runtime/HudRuntime.trackerTitle`). 클라이언트에서 확인.
- QA 도구: 여러 세션이 같은 탐침 PNG 하나를 써서 서로 망가뜨렸다. 프로세스마다 다른 파일(`session.py _grab_tmp`).

**확인하지 못한 것**:

- 배율 2·4 와 1280×720 배율 3, 1920×1080 배율 2·4, 1280×960 배율 4 크기 실행: 클라이언트가 메모리 부족(cgroup OOM)으로
  계속 죽어 끝나지 않았다. 확인한 크기는 1280×720 배율 2 와 1920×1080 배율 3 뿐이다.
- 어두운 방·자정 장면(조명 실행이 밝은 방 다음에 클라이언트가 죽음).
- 같은 이름으로 다시 시도하면 이미 만든 캐릭터로 들어가 연락선 장면이 바로 열리고, 대본의 캐릭터 만들기 클릭이
  좌클릭(= F)으로 들어가 튜토리얼이 시작된다(대본 문제, 제품 문제 아님). 그 뒤 "직업 소개"는 §1 대로 상자 화면.
- 채팅 줄이 상자 왼쪽 끝과 겹친다(1280×720 배율 2, 1920×1080 배율 3 의 접속 인사 `fsize_1920x1080_g3` 01). 채팅을 모으지 않는 설정.
