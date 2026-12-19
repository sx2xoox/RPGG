# UI 모듈 (`ui`) — 메인 메뉴 · 캐릭터 정보 · 설정 · 탭 목록 · 접속 안내

패키지 `gg.resona.ui` (하위 `hub`, `character`, `settings`, `tab`, `join`, `input`, `common`, `data`).
`gg.resona.ui.menu`(코어 메뉴 프레임워크), `gg.resona.ui.screen`(자체 제작 화면), `gg.resona.ui.world`(월드 표시)는
다른 소유자의 패키지다. 이 모듈은 `MainMenuService`를 공개한다.

## 1. 여는 방법과 키 배치

| 입력 | 동작 |
|---|---|
| `/메뉴` (`/menu`) | 메인 메뉴 |
| `/메뉴 캐릭터` (`/menu character`) | 캐릭터 정보 |
| `/메뉴 설정` (`/menu settings`) | 설정 |
| **웅크리고 F** (Shift + 손 바꾸기) | 메인 메뉴. 직업 무기를 들고 있거나 자세(stance) 중이면 clazz 모듈의 자세 전환이 우선한다. 컷신·NPC 대화 중에는 무시한다. |
| F (웅크리지 않음) | 바닐라 손 바꾸기 / 직업 무기 자세 전환 (변경 없음) |

메뉴 아이템은 따로 없다(인벤토리 슬롯을 차지하지 않음). 웅크리고 F는 플레이어마다 설정에서 끌 수 있고,
서버 전체는 `modules/ui.yml`의 `menu-key.sneak-swap`으로 끈다. 손 바꾸기 이벤트 처리 순서:
SelectController(LOWEST, 캐릭터 선택 화면) → DialogueProbe(LOWEST) → StanceController(LOW, 취소함) →
**MenuKeyListener(NORMAL, ignoreCancelled)** → EquipmentManager(MONITOR).

## 2. 메인 메뉴 (`menu.bg.main`, 6줄)

네 기둥(1·3·5·7열)에 타일 4개씩, 기둥 꼭대기 메달(1·3·5·7번 칸, 툴팁 전용), 아래 막대:
45 캐릭터 선택(확인 화면 → `ClassService.returnToCharacterSelect`, 전투 중 불가), 49 플레이어 요약(머리, 클래스 ·
레벨/공명 막대 · 골드 · 플레이 시간 → 캐릭터 정보), 53 설정.

| 기둥 | 타일 (칸) |
|---|---|
| 성장 | 캐릭터(10) · 장비(19) · 스킬(28) · 특성(37) |
| 명성 | 성좌(12) · 시즌(21) · 업적(30) · 평판(39) |
| 모험 | 퀘스트 일지(14) · 도감(23) · 공명 신전(32) · 거래소(41) |
| 동료 | 파티(16) · 길드(25) · 우편(34) · 은행(43) |

- 타일은 데이터(`content/main_menu/*.yml`)로 정의한다. 모듈이 꺼져 있으면 타일을 숨기고, 상황상 못 쓰면
  (마을 밖 은행·거래소, 원격 이동 꺼짐, 직업 없음, 전투 중) 흐리게 표시하고 이유를 툴팁과 채팅으로 알린다.
- **배지**: 미분배 능력치 · 스킬 · 특성 · 성좌 포인트, 받을 수 있는 평판 보상, 읽지 않은 우편이 있으면 타일이
  빛나고 개수 줄이 붙는다. 우편 수는 비동기로 조회해 `hub.mail-cache-seconds` 동안 캐시하고, 메뉴가 열려 있으면
  결과가 오는 대로 다시 그린다.
- **원격 은행 · 거래소**: economy 모듈의 `access.town-only`(기본 true)를 따른다 — 안전 마을(`SAFE_TOWN`) 안에서만.
- **뒤로 가기**: 캐릭터 정보, 설정, 스킬, 특성, 퀘스트 일지, 공명 신전, 전문 기술, 장비, 거래소, 우편, 은행(개인·공용),
  파티, 길드, 그리고 진척 `action:` 타일(성좌, 시즌, 업적, 평판, 도감)은 45번 뒤로 버튼이 메인 메뉴로 돌아온다. 다른 곳(NPC,
  명령)에서 열면 같은 자리가 닫기 버튼이다. 창 안에서 다시 그리거나 다른 창을 거쳐 돌아와도(은행 탭, 거래소 필터·판매,
  우편 쓰기) 뒤로 대상은 유지된다. `action:` 타일은 `ActionRegistry.run(player, action, back)` 으로 뒤로 콜백을 넘기고,
  `ActionRegistry.BackHandler` 로 등록한 처리기만 받는다(진척 6종, `guild`, `party`, `party_finder`, `friends`). 파티 타일은
  `command:파티` 대신 `action:party` 를 쓴다.

### 타일 형식 `content/main_menu/*.yml`

```yaml
codex:                       # id (lang ui.hub.entry.<id>.name / .lore)
  slot: 23                   # 0~44, 예약 칸(45·49·53, hub.columns의 메달 칸) 불가
  model: gui/feature/codex   # resona: 아이템 모델. 팩에 없으면 fallback 아이템
  fallback: book             # 바닐라 아이템 (기본 paper)
  open: action:codex         # 내장 id | action:<접두사>[:<인자>] | command:<명령어>
  badge: mail_unread         # 선택: attribute_points, skill_points, talent_points,
                             #       constellation_points, reputation_rewards, mail_unread
  requires: social           # 선택: 이 모듈이 꺼져 있으면 숨김
  name: "<c:primary>도감</c:primary>"  # 선택: lang 대신 직접 지정 (MiniMessage)
  lore: "<c:muted>설명</c:muted>"      # 선택
  order: 23                  # 선택: 목록 정렬 (기본 slot)
```

내장 id: `character, equipment, skills, talents, journal, waystones, market, mail, bank, bank_shared, professions,
tutorial, settings, character_select`. `action:` 접두사는 `ActionRegistry`에 등록된 것(guild, party_finder, friends,
journal, profession, shop, bank, mail, market, tutorial, rift, reputation_shop, codex, constellation, achievements,
titles, reputation, season …).

검증(`ContentContext` + 교차 검증): 예약 칸 · 같은 칸 중복 · 잘못된 `open`/`badge`/`model`/`requires`는 오류,
등록되지 않은 action 접두사(모듈 꺼짐) · lang 없음 · 팩에 없는 모델은 경고.

## 3. 캐릭터 정보 (`menu.bg.character`, 6줄)

| 칸 | 내용 |
|---|---|
| 10 | 초상(머리): 클래스 · 전문화, 레벨, 공명 레벨, 생명력/공명력, 플레이 시간, 생성일 |
| 28 | 직업 버튼(`gui/class/<id>`): 주 능력치, 전문화 상태 → 클릭 시 특성 · 전문화 (뒤로 → 캐릭터 정보) |
| 37 | 성장 현황: 레벨 → 다음, 20칸 경험치 막대와 %, 경험치 수치, 최대 레벨이면 공명 레벨 막대; 미분배 능력치 · 스킬 · 특성 · 성좌 포인트 |
| 4·13·22·31·40 | 힘 · 민첩 · 지능 · 체력 · 정신: 합계, 레벨 기본(5 + 레벨) · 분배 · 장비/특성/효과 분해, 현재 수치의 효과 |
| 5·14·23·32·41 | 분배 버튼: 1포인트당 효과, **좌클릭 +1 · 우클릭 +5 · Shift+클릭 전부** (`AttributeService.allocate`가 다시 검증). 숫자 키 · Q · F · 가운데 클릭과 더블클릭의 추가 이벤트는 무시 |
| 7·16·25·34·43 | 공격 · 방어 · 생명력/공명력 · 원소 · 유틸리티: 모든 2차 능력치와 공식 설명 |
| 45 / 49 / 53 | 뒤로 / 능력치 초기화 / 도움말 |

툴팁 설명은 `SheetLines`(순수 로직)가 만들며 공식은 `StatFormulas`가 `Balance`와 같은 식으로 재현한다(테스트로 고정):

- 방어: 같은 레벨 적의 물리 피해 감소 %, 5레벨 높은 적 기준 %, 최대 감소율(75%)에 필요한 방어.
- 피해 감소 · 회피 · 치명타 · 재사용 대기시간: 상한(60% · 50% · 75% · 40%)과 상한 도달 표시.
- 원소: 원소 피해%와 전체·마법 피해의 합, 저항의 같은 레벨 적 기준 감소 %.
- 생명력 = 기본(200 + 18·레벨) + 체력(12/점) + 장비 등, 공명력 = 기본(100 + 2·레벨) + 지능(2/점) + 정신(1/점) + 장비 등.
- 요약: 기대 피해 배율(주 능력치 × 피해% × 치명타 기대값, 물리/마법), 기본 공격 평균 피해, 유효 생명력.

초기화: 분배한 포인트가 없으면 거절, 전투 중 거절, 확인 화면(`ConfirmScreen`)에서 비용 표시(첫 회 무료, 이후
500 × 레벨 × min(10, 초기화 횟수) 골드). 확인 시점에 비용이 바뀌었거나 그사이 캐릭터가 바뀌었으면 취소한다(다른 캐릭터를 초기화하거나 과금하지 않음).

## 4. 설정 (`menu.bg.settings`, 5줄)

쪽마다 8개(1·5열 아이콘, 3·7열 값 버튼 — 둘 다 클릭 가능, 마우스 좌·우클릭만 반응해 더블클릭이 세 번 바뀌지 않음), 36 뒤로 · 39/41 쪽 넘김 · 40 기본값으로(확인 화면) · 44 도움말.
각 설정은 소유 모듈의 공개 API/데이터를 그대로 바꾸므로 해당 모듈 명령으로 바꾼 것과 같다. 모듈이 꺼지면 숨긴다.

| 설정 | 저장 위치 |
|---|---|
| 피해 숫자, 위험 경고 | `combat.settings` (`CombatService.saveSettings`) |
| 간소한 HUD, 퀘스트 추적기, HUD 숫자 크기, 텍스트 HUD | `hud.settings` (`HudService.saveSettings`) |
| 도움말 팁, 튜토리얼 안내 | `tutorial.settings` (`TutorialService.SETTINGS`) |
| 기본 채팅 채널 (전체 → 지역 → 거래 → 파티/길드 가입 시) | `ChatService.setChannel` |
| 파티 초대 받기, 거래 요청 받기 | `social.prefs` (`SocialContext.PREFS`) |
| 소셜 세부 설정 | `/socialsettings` 열기 (귓속말 · 길드 초대 · 친구 알림 · 채널 숨기기) |
| UI 효과음 크기 (0~100%, 25% 단위; 좌클릭 올림 · 우클릭 내림) | `ui.settings` |
| 접속 환영 안내, 웅크리고 F로 메뉴, 접속 · 퇴장 알림 | `ui.settings` |

UI 효과음 크기는 코어 `MenuService.clickVolume` 훅으로 모든 메뉴의 클릭음에도 적용된다.

## 5. 탭 목록

- 머리말: `tab.logo-glyph` 글리프(팩에 있으면) 또는 `ui.tab.header_text`, 아래 한 줄 소개.
- 꼬리말: 접속자/최대, 핑(100ms 미만 녹색 · 200 미만 주황 · 그 이상 빨강), 현재 지역 이름.
- 이름: `<직업 아이콘> 이름 Lv.N` (+ 공명 레벨), 캐릭터 선택 중이면 흐린 이름. 레벨 → 공명 레벨 순 정렬
  (`setPlayerListOrder`).
- `tab.interval-ticks`마다 갱신하되 바뀐 경우에만 전송. 입장 · 퇴장 · 캐릭터 입장/전환 · 레벨 업 시 즉시 갱신.
  작업 시간은 `TaskTimings`(`ui/tab_list`, 예산 2ms)로 측정되어 관리 모듈 감시 대상이다.

## 6. 접속 경험과 MOTD

- 접속/퇴장 메시지를 RESONA 형식으로 바꾼다(첫 방문은 별도 문구). 설정에서 끈 플레이어에게는 보내지 않는다.
- **돌아온 플레이어 환영 안내**(로그인 후 첫 캐릭터 입장, 새 캐릭터 제외): 마지막 접속(…분/시간/일 전),
  마지막 접속 이후 일일 의뢰 초기화가 있었으면 "새 일일 의뢰 게시", 다음 초기화까지 남은 시간(quest 모듈의
  `reset.zone`/`reset.time`), 진행 중인 시즌, 메뉴 여는 방법. `join.show-mail: true`면 읽지 않은 우편 수도 붙인다
  (economy 모듈이 접속 3초 뒤 따로 알리므로 기본 꺼짐).
- 마지막 접속 시각은 계정 데이터 `ui.presence`에 접속 · 퇴장 시 기록한다(`Account.lastLogin`은 로드 시 덮어써짐).
- **MOTD**: `PaperServerListPingEvent`에서 lang `ui.motd.line1` + `line2`(시즌 진행 중이면 `line2_season`).
  메인 스레드에서 5초마다 만들어 두고 핑 이벤트는 캐시만 읽는다. 리소스팩은 pack 모듈 담당.

## 7. 공개 API — `MainMenuService`

```java
MainMenuService menu = plugin.services().get(MainMenuService.class);
menu.openHub(player);                               // false: 캐릭터 없음 (메시지 전송)
menu.openCharacter(player, () -> menu.openHub(player)); // back = null이면 닫기 버튼
menu.openSettings(player, null);
UiSettings s = menu.settings(player); s.joinNotices = false; menu.saveSettings(player, s);
double v = menu.volume(player);                     // UI 효과음 0..1
int n = menu.badge(player, HubEntry.Badge.SKILL_POINTS);
boolean town = menu.inTown(player);                 // 원격 은행·거래소 허용 여부
menu.open(player, HubTarget.parse("action:codex"), back);
```

데이터 키: `MainMenuService.SETTINGS` (`ui.settings`, 계정), `MainMenuService.PRESENCE` (`ui.presence`, 계정).

## 8. 설정 `modules/ui.yml`

| 키 | 기본 | 설명 |
|---|---|---|
| `menu-key.sneak-swap` | true | 웅크리고 F로 메뉴 |
| `hub.columns.<칸>` | 1 growth, 3 renown, 5 adventure, 7 company | 기둥 메달 (lang `ui.hub.column.<id>`) |
| `hub.mail-cache-seconds` | 30 | 우편 배지 캐시 (5~600) |
| `tab.enabled` / `interval-ticks` / `logo-glyph` / `sort` / `names` | true / 40 / tab.logo / true / true | 탭 목록 |
| `join.broadcast` / `welcome` / `welcome-delay-ticks` / `show-mail` | true / true / 40 / false | 접속 안내 |
| `motd.enabled` / `hide-players` | true / false | 서버 목록 |

잘못된 값은 기본값으로 대체하고 경고를 남긴다. `/rpgadmin reload`로 다시 읽는다.

## 9. 아트 요구 사항 (Art requirements)

이미 팩에 있는 것:

| 이름 | 종류 | 크기 | 용도 |
|---|---|---|---|
| `menu.bg.main` | 글리프 (resona:menu) | 177×221 | 메인 메뉴 배경 (6줄, 기둥 4개·메달·아래 막대) |
| `menu.bg.character` | 글리프 | 177×221 | 캐릭터 정보 배경 |
| `menu.bg.settings` | 글리프 | 177×203 | 설정 배경 (5줄) |
| `menu.bg.generic_5`, `menu.bg.generic_6` | 글리프 | 177×203 / 177×221 | 전용 배경이 없을 때 대체 |
| `icon.stat.<stat id>` (43종, `weapon_damage` 포함) | 글리프 (resona:icons) | 10×9 | 능력치 줄 아이콘 |
| `icon.class.<class id>` (6종) | 글리프 | 10×9 | 직업 아이콘 (요약, 탭 이름) |
| `icon.currency.gold` | 글리프 | 9×8 | 골드 표시 |
| `gui/feature/{character, equipment, skills, talents, constellation, season, achievements, reputation, journal, codex, waystones, market, party, guild, mail, bank, settings, character_select}` | 아이템 모델 | 16×16 | 메인 메뉴 타일, 설정 아이콘 |
| `gui/class/<class id>` | 아이템 모델 | 16×16 | 캐릭터 정보 직업 버튼 |
| `gui/back`, `gui/cancel`, `gui/info`, `gui/arrow_up`, `gui/arrow_prev`, `gui/arrow_next` | 아이템 모델 | 16×16 | 뒤로 · 초기화 · 도움말 · 분배 · 쪽 넘김 · 값 순환 |
| `gui/toggle_on`, `gui/toggle_off` | 아이템 모델 | 16×16 | 설정 켜짐/꺼짐 |
| `screen/blank` | 아이템 모델 | 투명 | 기둥 메달 툴팁(보이지 않는 아이템) |

새로 필요한 것 (없으면 바닐라 아이템/텍스트로 대체되어 동작에는 지장 없음):

| 이름 | 종류 | 크기 | 설명 |
|---|---|---|---|
| `tab.logo` | 글리프 (팩에 있음, 폰트 `resona:tab`) | 96×14, ascent 13 | 탭 목록 머리말 RESONA 로고(금색 공명 문양 + 글자, 양옆 청록 울림 선). `tools/pack/gen/menus_extra.py` (`tab_logo`). 없으면 텍스트 로고 |
| `gui/stat/strength` | 아이템 모델 | 16×16 | 힘: 쥔 주먹/대검 손잡이, 붉은 금속 |
| `gui/stat/dexterity` | 아이템 모델 | 16×16 | 민첩: 깃털과 화살촉, 녹색 |
| `gui/stat/intelligence` | 아이템 모델 | 16×16 | 지능: 빛나는 수정 눈, 보라 |
| `gui/stat/vitality` | 아이템 모델 | 16×16 | 체력: 심장과 잎, 진홍 |
| `gui/stat/spirit` | 아이템 모델 | 16×16 | 정신: 울리는 종/파동, 청록 |
| `gui/stat/offense` · `defense` · `resources` · `elements` · `utility` | 아이템 모델 | 16×16 | 2차 능력치 분류 (검 문장 · 방패 · 하트 · 불꽃 · 장화, 배경 각인과 같은 모티프) |
| `gui/stat/progress` | 아이템 모델 | 16×16 | 성장 현황: 경험치 병/별 게이지 |

`gui/stat/*` 11종은 모두 팩에 있다(`resourcepack/items/polish_icons.yml`, 스프라이트 `sprites/item/polish/stat/`, `tools/pack/art/polish_icons_stat.py`).

## 10. 한계

- 활동(`activities`) `action:` 타일은 아직 뒤로 콜백을 받지 않아(처리기가 `ActionRegistry.Handler`, 화면이 `back` 을
  받지 않는다) 닫기 버튼으로 열린다. 처리기를 `BackHandler` 로 바꾸고 `ActivityMenu` 에 45번 뒤로 칸을 더하면 된다.
  꾸밈(`wardrobe`, `collection`, `dyes`, `pets`, `mounts`, `exchange`) 타일은 `BackHandler` 로 등록되어 45번이 뒤로다.
- 귓속말 · 길드 초대 · 친구 알림 설정은 social 모듈의 `/socialsettings` 화면으로 연결한다.
- 공명 신전 타일은 zone 모듈의 `remote-travel`이 꺼져 있으면(기본) 흐리게 표시되고 신전에서 직접 이용하라고 안내한다.

## 11. 테스트 (`src/test/java/gg/resona/ui`)

`StatFormulasTest`(Balance와 공식 일치, 방어도 상한, 유효 생명력, 생명력 분해), `SheetLinesTest`(분류별 줄, 상한
표시, 분해, 주 능력치 효과, 형식), `AllocationTest`, `ResetClockTest`(초기화 시각, DST), `AgoTest`, `TabFormatTest`,
`UiSettingsTest`(음량 순환, 설정 칸 배치), `HubContentTest`(번들 타일 16개가 배경 자리와 일치, 파서 오류, 검증기),
`UiLangKeysTest`(사용하는 모든 lang 키 존재, 팔레트 색만, 말투).
