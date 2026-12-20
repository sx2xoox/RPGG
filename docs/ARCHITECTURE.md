# 아키텍처 및 개발 규약

## 빌드·테스트
- 빌드: `cd plugin && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew build -q` (Gradle 9.9.4가 Java 21에서 실행되고 툴체인 JDK 25(`/opt/jdk25`)로 컴파일).
- 단위 테스트: `./gradlew test`. Bukkit 서버가 필요 없는 순수 로직(공식, 생성기, 상태기계, 직렬화)은 반드시 테스트한다.
- 서버 부팅 테스트: `tools/test-server.sh [--fresh] [--wait N] "명령1" "명령2"` — 빌드·배포·부팅·콘솔 명령 실행·종료 후 Resona 로그와 경고/예외를 출력한다. 한 번에 하나만 실행된다(락).
- 테스트 서버: `/home/user/server` (Paper 26.4 build 71, offline-mode, ViaVersion/ViaBackwards 설치 — 26.1 봇 클라이언트 접속 가능).
- 바닐라 26.4 클라이언트 에셋 참고용: `/home/user/mcclient/assets/assets/minecraft` (형식 확인용. 텍스처를 복사해 배포하지 않는다).

## 패키지
`gg.resona.<module>` 하나가 모듈 하나. 모듈 간 호출은 상대 모듈이 `plugin.services().register(...)` 로 공개한 서비스 클래스만 사용한다. 다른 모듈의 내부 클래스(리스너, 메뉴 구현 등)를 직접 참조하지 않는다.

| 모듈 | 공개 서비스(예정) |
|---|---|
| core (`core`, `data`, `profile`, `stat`, `ui.menu`) | `Database`, `ContentManager`, `SessionRegistry`, `ProfileService`, `StatService`, `LevelService`, `AttributeService`, `MenuService`, `CommandRegistry`, `WalletService`(화폐, `core.economy`) |
| pack | `PackService` |
| hud | `HudService` |
| item | `ItemService` |
| combat | `CombatService` (피해 엔진, 상태이상, Combatant SPI) |
| mob | `MobService` |
| zone | `ZoneService`, `WaystoneService` |
| clazz | `ClassService`, `SkillService` |
| economy | `ShopService`, `BankService`, `MailService`, `MarketService` |
| npc | `NpcService`, `DialogueService` |
| quest | `QuestService` |
| profession | `ProfessionService` |
| social | `PartyService`, `GuildService`, `TradeService` |
| dungeon | `RiftService` |
| progression | `ParagonService`, `CodexService`, `AchievementService`, `TitleService`, `ReputationService`, `SeasonService` |
| tutorial | `TutorialService` |
| ui | `MainMenuService` |
| admin | — |

각 모듈은 `docs/modules/<id>.md` 에 공개 API, 콘텐츠 YAML 형식, 명령어, 권한을 기록한다.

## 핵심 규약
1. **스레드**: Bukkit API·세션·프로필은 메인 스레드 전용. DB는 `Database.async/transaction` 만 사용하고 결과는 `plugin.sync()` 로 적용.
2. **영속 데이터**: 플레이어 데이터는 `DataKey<T>` (모듈 접두사 id, Gson POJO)로 캐릭터/계정 문서에 저장. 별도 테이블이 필요한 공유 데이터(거래소, 길드, 우편, 순위표)는 `Database.migrate("<module>", steps)` 로 모듈 소유 테이블을 만든다. 마이그레이션 단계는 추가만 한다.
3. **콘텐츠**: `plugin.content().register("<dir>", parser)` → `src/main/resources/content/<dir>/*.yml`. 다른 타입을 참조하는 id는 `content().validator(...)` 에서 검증. 콘텐츠 오류는 예외 대신 `ContentContext` 로 기록.
4. **문자열**: 플레이어에게 보이는 모든 문자열은 `src/main/resources/lang/ko_kr/<module>.yml` (키 접두사 = 모듈 id) + `Messages`. 색상은 `<c:팔레트명>` 태그(`Palette`)만 사용. 하드코딩 색상 금지.
5. **모듈 설정**: `src/main/resources/modules/<id>.yml` + `plugin.moduleConfig(id)`. 공용 `config.yml` 은 수정하지 않는다.
6. **이벤트 허브**: 퀘스트·업적·도감·의뢰·시즌·평판이 추적하는 행동은 반드시 `RpgActivityEvent.fire(...)` 로 알린다(`Activity` enum 참고). 소비자는 이 이벤트만 구독한다.
7. **스탯**: 스탯에 기여하는 모듈은 `StatProvider` 를 등록하고 변경 시 `StatService.markDirty`.
8. **HP/MP**: 진짜 체력은 `PlayerSession.health()`. 바닐라 체력은 표시용(`ResourceTicker`). 바닐라 피해를 그대로 적용하지 않는다.
9. **GUI**: `ui.menu.Menu` 상속. 실제 아이템을 메뉴 인벤토리에 넣지 않는다. 배경은 `Menu.title(glyph, text)`. **Paper Dialog API(`showDialog`, `io.papermc.paper.dialog`)는 플레이어용 UI에 사용 금지** — 바닐라 대화창 틀과 서버 경고 아이콘이 그대로 노출된다. 여러 줄 본문·초상화·선택지가 필요한 화면(NPC 대화, 확인창, 캐릭터 생성 등)은 자체 화면 프레임워크 `gg.resona.ui.screen`(문서: `docs/modules/screen.md`), 텍스트 입력은 같은 프레임워크의 모루 기반 입력 화면을 쓴다.
10. **명령어**: Brigadier + `CommandRegistry.register`. 플레이어 명령은 한국어 리터럴 + 영어 별칭. 관리자 명령은 `resona.admin` 권한.
11. **악용 방지**: 화폐/아이템 변경은 서버 검증 후 적용, 재사용 대기·속도 제한, 모든 GUI 클릭 차단 후 화이트리스트.
12. **성능**: 틱마다 도는 작업은 플레이어 수에 선형 이하. 엔티티 스캔 대신 인덱스/캐시. 표시 엔티티는 수명 관리(`Keys.TRANSIENT` 태그, 시작 시 정리).

## 리소스팩·글리프·모델 명명 규약
리소스팩 네임스페이스는 `resona`. 코드는 이름으로만 참조하고 코드 포인트·픽셀 폭은 런타임에 `glyphs.json` 에서 읽는다(`Glyphs.get(name).width()`).

| 접두사 | 용도 | 예 |
|---|---|---|
| `hud.` | HUD 요소 | `hud.hp.frame`, `hud.hp.fill`, `hud.mp.fill`, `hud.skill.slot`, `hud.skill.cooldown_<0-8>` |
| `menu.bg.` | GUI 배경(전체 크기) | `menu.bg.generic_6`, `menu.bg.character`, `menu.bg.skills` |
| `icon.stat.` | 스탯 아이콘(8px) | `icon.stat.strength` |
| `icon.element.` | 원소 아이콘 | `icon.element.fire` |
| `icon.currency.` | 화폐 | `icon.currency.gold` |
| `icon.class.` | 클래스 문장 | `icon.class.vanguard` |
| `icon.status.` | 상태이상 | `icon.status.burn` |
| `icon.ui.` | 기타 UI 아이콘 | `icon.ui.quest_available` |
| `font.digits.` | HUD용 픽셀 숫자 폰트 | 문자열 렌더러 `HudText` 사용 |

- 아이템 모델: 콘텐츠의 `model: <id>` → `assets/resona/items/<id>.json`. 스킬 아이콘 아이템은 `skill/<skill_id>`, GUI 아이콘은 `gui/<name>`.
- 툴팁 프레임: `tooltip_style` = 희귀도 id (`common`…`mythic`, `set`).
- 코드가 참조한 글리프/모델이 팩에 없으면 `/rpgadmin validate` 가 목록을 출력한다.
- **몹 목소리(Mob voices)**: 몹은 소리를 끈 바닐라 개체 위에서 `content/mobs/*.yml` 의 `sounds` 로만 말한다. 바닐라 몹 소리(`minecraft:entity.*`)는 금지 —
  검증기가 오류로 막고 `MobContentTest.mobVoicesAreCustomPackSounds` 가 지킨다. 쓸 수 있는 것은 `resona:mob.<family>.<ambient|hurt|death>` 뿐이며,
  `tools/pack/gen/mob_voices.py`(음색 설계)·`gen/sfx.py`(numpy 합성)가 만들고 `gen/mob_sounds.py` 가 ffmpeg 로 Ogg Vorbis 로 굳혀
  `resourcepack/sounds/mob/`(추적, `.stamp` = 생성기 해시)에 캐시한다. 새 음색은 `FAMILIES` 에 추가, 몹별 차이는 yml 의 `pitch` 로 준다.
  들어 보기: `cd tools/pack && python3 -m gen.mob_sounds --wav /tmp/voices --only hound,ghoul`.

## 디자인 기준
건축·월드, 갑옷·장비, 무기, UI/UX 작업은 사용자 디자인 가이드 `docs/DESIGN_GUIDE.md` 와 `docs/ART.md` 를 따른다. UI 화면은 아이콘만으로 기능이 불분명하면 툴팁·명칭을 붙이고, 선택·비활성·마우스 오버 상태를 구분하며, 기능마다 알맞은 레이아웃을 쓴다.

## 문체 규약 (게임 내 텍스트)
- **UI·시스템 메시지**(툴팁, 메뉴, 알림, 오류): 간결한 명사형·평서형. 예: "강화 성공", "골드가 부족합니다".
- **NPC 대사·퀘스트 서술**: 캐릭터에 맞는 자연스러운 말투를 쓴다. 해요체, 하십시오체, 반말, 사투리, 고어체 모두 허용한다. 캐릭터마다 말투를 다르게 해 개성을 살린다. 예: 등대지기 미라는 다정한 해요체, 기사단장은 격식 있는 하십시오체, 떠돌이 상인은 능청스러운 반말.
- 대사·퀘스트·전승 문장은 반드시 `docs/WRITING.md`(AI 문체 금지, 캐릭터 음성 카드, 말투 스펙트럼)를 따른다.
- 이 절은 모듈 명세에 적힌 "~해요 금지" 문구보다 우선한다. 그 문구는 UI·시스템 메시지에만 적용된다.
