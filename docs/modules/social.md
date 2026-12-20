# 소셜 모듈 (`gg.resona.social`)

파티, 길드, 1:1 거래, 채팅 채널, 친구·차단 목록, 귓속말을 맡는다. 설정은 `modules/social.yml`, 문구는
`lang/ko_kr/social.yml`, 콘텐츠는 `content/guild_goals/`, `content/guild_perks/` 에 있다. 모듈 id 는 `social`
(Modules.java 에서 profession 다음, dungeon 앞)이다.

## 1. 공개 서비스

모두 `plugin.services().find(X.class)` 로 얻는다. 특별히 적지 않으면 메인 스레드에서만 호출한다.

| 서비스 | 주요 API |
|---|---|
| `PartyService` | `party(Player)`, `party(UUID)`, `byId(long)`, `sameParty(UUID, UUID)`, `onlineMembers(Player)`, `maxSize()`, `board()`, `invite(from, to)`, `accept(to, from)`, `decline(to, from)`, `requestJoin(p, partyId)`, `approve(leader, requester)`, `deny(leader, requester)`, `leave(p)`, `kick(leader, UUID)`, `promote(leader, UUID)`, `disband(leader)`, `listOnBoard(leader, goal)`, `refresh(Party)`, `listen(Events)` (`changed`, `removed`, `disbanded`) |
| `GuildService` | `guild(Player)`, `member(Player)`, `ofCharacter(long)`, `byName(String)`, `byId(long)`, `all()`, `sameGuild(UUID, UUID)` (스레드 안전), `onlineMembers(Guild)`, `onlineCount(Guild)`, `memberSlots(Guild)`, `bankTabs(Guild)`, `perks()`, `unlockedPerks(Guild)`, `levels()`, `create(p, name, tag, after)`, `invite(from, to)`, `accept(to, from)`, `decline(to, from)`, `leave(p)`, `kick(p, charId)`, `promote` / `demote(p, charId)`, `transfer(p, charId)`, `setMotd(p, text)`, `treasuryDeposit` / `treasuryWithdraw(p, amount, after)`, `bankDeposit(p, tab, invSlot, expected, after)`, `bankWithdraw(p, tab, slot, one, after)`, `disband(p, after)`, `listen(Events)` (`changed`, `left`) |
| `TradeService` | `request(from, to)`, `accept(to, from)`, `decline(to, from)`, `trading(Player)`, `trade(Player)`, `cancel(Player)`, `interrupt(Player, langKey)` (다른 모듈이 순간이동 · 사망 등으로 거래를 끊을 때) |
| `ChatService` | `channel(Player)`, `setChannel(p, ChatChannel)` (null = 기본 채널), `sendAs(p, channel, text)`, `whisper(from, name, text)`, `reply(from, text)`, `whisperPrompt(p, name)`, `mute(account, name, ms, reason, by)`, `unmute(account)`, `mute(UUID)` (스레드 안전), `setTitleSource(Function<Player, Component>)` (칭호 모듈이 채팅 칭호를 꽂는 자리), `profile(UUID)` (스레드 안전 스냅숏) |
| `FriendService` | `isFriend(UUID, UUID)`, `blocks(UUID viewer, UUID other)` (스레드 안전), `friends(Player)`, `blocked(Player)`, `request(from, to)`, `accept(to, from)`, `decline(to, from)`, `remove(p, name)`, `block(p, name)`, `unblock(p, name)` |

다른 모듈과의 연결(`PartyRules`, 해당 모듈이 있을 때만 켜지며 켜진 목록을 시작 로그에 남긴다):

* mob `RewardPolicy`: 처치 경험치 분배(§2.2). 전리품 굴림과 처치 골드는 개인 몫이며 직접 기여한 사람만 받는다
  (곁에서 경험치만 나눠 받는 파티원은 `loot = false`).
* quest `PartyHook`: 처치 목표를 파티원과 함께 채운다(거리 판정은 quest 모듈).
* item `LootOwnershipHook`: 다른 파티원 몫의 땅 전리품은 주인이 접속을 끊거나, 쓰러지거나, 다른 월드로 가거나,
  `party.loot.release-distance` 밖으로 떠난 뒤에만 주울 수 있다.
* combat `PvpRule`: 같은 파티(`party.friendly-fire`) · 같은 길드(`guild.friendly-fire`)끼리 피해 없음. 둘 중 하나라도
  보호하면 막힌다.
* clazz `AllyRule`: 파티원과(`guild.skill-allies` 면) 길드원이 아군 대상 스킬의 대상이 된다.
* stat `StatProvider`: 해금한 길드 특전의 능력치를 길드원에게 더한다.
* NPC 행동(`ActionRegistry`): `guild` (길드 창, 길드가 없으면 창설 안내), `party_finder`, `friends`.

## 2. 파티

### 2.1 규칙
* 최대 `party.max-size`(5)명. 초대한 사람이 파티가 없으면 상대가 수락할 때 파티가 만들어진다. 초대 · 가입 신청은
  채팅의 [수락] [거절] 버튼이나 명령으로 답한다.
* 파티장 위임, 추방, 탈퇴, 해산. 파티장이 탈퇴하면 접속 중인 다음 파티원이 파티장이 된다.
* 접속이 끊긴 파티원은 `party.offline-grace-seconds`(300초) 동안 자리를 지킨다. 그 안에 돌아오지 않으면 빠지고,
  파티장이면 파티가 해산된다. 혼자 남은 파티도 해산된다.
* 파티는 서버 재시작 후 이어지지 않는다(런타임 전용).
* 파티 HUD: 다른 파티원마다 화면 오른쪽 사이드바 한 줄(직업 문장, 이름, 레벨, 생명력 셀 막대와 %,
  생명력에 따라 색), 접속이 끊긴 파티원은 남은 유예 시간. 퀘스트 추적기 아래 파티 섹션으로 붙고
  (`HudService.setPartyLines`), 추적기가 없으면 사이드바 제목이 "파티"가 된다. 보스바는 상단 가운데에
  쌓여(나침반·이름판·알림 줄 아래) 화면 한가운데를 차지하므로 쓰지 않는다. 사이드바는 GUI 배율·해상도와
  무관하게 클라이언트가 오른쪽 가장자리에 붙이는 유일한 표면이다. 나침반에 파티원 표식
  (`MarkerKind.PARTY`). 플레이어 설정 "파티원 표시"로 끈다(추적기 숨김 설정과는 독립).
* 파티 찾기 게시판: 파티장이 모집 목적(`party.finder.goals`)을 골라 올리고, 다른 플레이어가 클릭하면 파티장에게 가입
  신청이 간다. 인원이 차면 자동으로 내려간다. 파티가 없는 플레이어가 모집을 올리면 혼자인 파티가 만들어지고, 혼자인
  채로 모집을 내리면 그 파티는 사라진다. 혼자인 파티의 주인은 다른 파티의 초대 · 가입 승인을 그대로 받을 수 있다
  (혼자인 파티는 그때 해산된다).

### 2.2 경험치 분배 (`PartyXp`)
몬스터 처치에 기여한(피해 기준, mob 모듈 판정) 파티원 c 명과, 기여한 파티원에게서 `party.xp.radius`(40블록, 같은 월드)
안에 있는 살아 있는 파티원을 합쳐 n 명이 받는다.

```
각자 배율 = (1 + bonus · (n − 1)) · c / n          bonus = party.xp.bonus-per-member (0.10)
```

* 다섯 명 모두 싸우면 각자 140%, 한 명만 싸우고 넷이 곁에 있으면 140%를 다섯이 28%씩.
* 받는 사람 중 최고 레벨보다 `party.xp.max-level-gap`(10) 넘게 낮은 파티원은 직접 기여하지 않았으면 빠진다
  (부캐 키우기 방지).
* 파티가 없는 기여자는 지금처럼 100%.

## 3. 길드

### 3.1 창설과 이름
* 조건: 레벨 `guild.create-min-level`(10), 비용 `guild.create-cost`(10,000 골드). 비용은 먼저 빠지고, DB 기록이 실패하면
  되돌려 준다(접속 중이 아니면 우편).
* 이름 2–12자(한글·영문·숫자·띄어쓰기 한 칸), 약칭 2–4자(한글·영문·숫자). 대소문자·띄어쓰기를 무시하고 서버 전체에서
  하나뿐이다(DB 고유 키 `name_key`, `tag_key`).
* `guild.banned-words` · `guild.reserved-words` 는 NFKC 정규화, 소문자, 숫자 닮은 글자(0→o, 1→i, 3→e, 4/@→a, 5/$→s,
  7→t, 8→b) 치환, 글자가 아닌 문자 제거 뒤 포함 여부로 막는다. 공지(MOTD)에도 금칙어 검사를 한다.

### 3.2 직급과 권한
직급은 길드장 > 간부 > 길드원 > 수습. 권한은 비트 마스크(`GuildPermission`, 순서 고정)로 직급마다 저장한다.

| 권한 | 기본 간부 | 기본 길드원 | 기본 수습 |
|---|---|---|---|
| invite | ○ | ○ | |
| kick, promote, demote, edit_motd | ○ | | |
| bank_view, bank_deposit | ○ | ○ | ○ |
| bank_withdraw | ○ (하루 64개) | ○ (하루 16개) | |
| treasury_deposit | ○ | ○ | ○ |
| treasury_withdraw | ○ (하루 50,000 골드) | | |
| view_logs | ○ | ○ | |
| guild_chat | ○ | ○ | ○ |
| manage_ranks, disband, transfer | 길드장 전용(부여 불가) | | |

* 추방·강등은 자기보다 낮은 직급에게만, 승급은 결과 직급이 자기보다 낮을 때만(간부는 수습→길드원까지).
* 길드장은 위임 후 간부가 된다. 길드장 캐릭터가 삭제되면 시작 시와 매시 점검에서 가장 높은 직급 · 가장 오래된
  길드원에게 자동으로 넘어간다(기록 "자동").
* 해산은 길드장 혼자 남고 창고가 비었을 때만. 금고 잔액은 길드장에게 돌아간다.

### 3.3 레벨, 경험치, 특전
* 레벨 1–`guild.max-level`(30). 다음 레벨까지 `base · L^exponent + linear · L` (900 · L^1.5 + 600 · L): Lv.1→2 1,500,
  Lv.10→11 34,460, Lv.29→30 157,952, 1→30 합계 1,962,259.
* 길드원의 `RpgActivityEvent` 가 길드 경험치와 개인 기여도를 같은 양만큼 올린다. 몬스터 등급별 처치(일반 1 · 정예 4 ·
  투사 10 · 우두머리 40), 의뢰 40, 기타 퀘스트 15, 균열 50 + 단계 × 10, 월드 보스 80. 길드원마다 범주별 하루 상한
  (`guild.daily-cap`, 처치 300 · 의뢰 200 · 퀘스트 150 · 균열 400 · 월드 보스 240)이 있어 한 사람이 끌어올릴 수 있는
  양은 하루 약 1,300이다. 하루 사용량은 캐릭터 데이터에 저장되어 재접속으로 초기화되지 않는다.
* 특전(`content/guild_perks`)은 레벨에 닿으면 해금된다. 능력치(경험치 · 골드 보너스, 아이템 발견), 창고 탭
  (기본 `guild.base-bank-tabs` 1, 최대 `guild.max-bank-tabs` 6), 인원(기본 `guild.base-members` 20)을 더한다.
  기본 콘텐츠 합계: 경험치 +6%, 골드 +8%, 아이템 발견 +4%, 탭 6, 인원 50.

### 3.4 주간 목표
매주(`reset.weekly-day` `reset.daily-hour`, 기본 월요일 06시 KST) 길드마다 `guild.weekly-goals`(3)개를 `weight`
비율로 뽑는다(`min-level` 이하 길드만). 길드원 모두의 활동이 쌓이며 달성 시 길드 경험치와 금고 골드(금고 최대치까지)를
한 번 준다. 진행도는 DB 에 저장된다.

### 3.5 금고와 창고
* 금고: 입금은 권한만, 출금은 권한 + 직급별 하루 한도. DB 에서 조건부 갱신(`treasury >= 금액`, `treasury + 금액 <= 최대`)
  으로 처리하고 결과에 맞춰 메모리를 바꾼다. 소지금이 먼저 빠지고, DB 실패 시 되돌린다.
* 창고: 탭당 45칸. 물품은 `ItemCodec` 바이트로 `(guild, tab, slot)` 행에 저장하고 행마다 버전을 둔다. 넣기는
  인벤토리에서 빼고 → 캐릭터 저장 → 행 기록 순서이며, 실패하면 물품을 돌려준다. 꺼내기는 한도를 확인하고 조건부
  삭제·갱신(버전 일치)에 성공한 뒤에만 지급한다(자리가 없으면 우편). 칸마다 처리 중 잠금이 있어 두 사람이 같은 칸을
  동시에 꺼낼 수 없다. 귀속 · 퀘스트 물품과 메뉴 아이템은 넣을 수 없다.
* 창고 창: 좌클릭은 묶음 전체, 우클릭은 1개를 넣거나 꺼낸다. 하루 꺼내기 한도는 **물품 개수**로 센다(묶음 수가 아님).
  남은 한도보다 큰 묶음을 꺼내면 남은 개수만큼만 나오고 나머지는 창고에 남는다.
* 하루 사용량은 `resona_social_guild_withdrawals` 에 날짜별로 남는다(재시작에도 유지).

### 3.6 기록
가입, 탈퇴, 추방, 승급·강등, 위임, 공지, 창고 넣기·꺼내기, 금고 입출금, 목표 달성, 레벨, 직급 설정 변경을
`resona_social_guild_logs` 에 남기고 `guild.log-days`(30일) 뒤 지운다. 길드 창의 기록 메뉴에서 본다.

## 4. 거래

* 요청: `/거래 <이름>` 또는 웅크린 채 상대를 우클릭. 같은 월드 `trade.max-distance`(10블록) 안, 둘 다 캐릭터 선택 ·
  생존 · 비전투 상태, 차단 관계가 아니어야 한다.
* 거래 창(`menu.bg.trade`): 인벤토리 물품을 클릭해 올리고(최대 16칸), 골드는 입력 창(`TextInputScreen`)으로 올린다. 입력 창을
  `trade.input-timeout-seconds`(60초) 넘게 띄워 두면 거래 창으로 돌아간다.
  물품은 교환 순간까지 각자 인벤토리에 남아 있고 창에는 사본이 보인다.
* 양쪽이 확인하면 `trade.countdown-ms`(3초) 뒤 교환. 그 사이 어느 쪽이든 내용을 바꾸면 두 확인이 모두 풀린다. 상대가
  제안을 바꾼 직후 `trade.change-lock-ms`(1초) 동안은 확인할 수 없다(바꿔치기 방지).
* 교환은 메인 스레드에서 한 번에 한다. 직전에 모든 제안 칸을 다시 확인한다: 같은 칸에 같은 물품 · 같은 수량 · 같은
  고유 id, 여전히 거래 가능, 골드 잔액, 받는 쪽 소지금 한도, 받을 물품이 들어갈 자리(교환 후 인벤토리를 흉내 내어
  계산). 하나라도 어긋나면 아무것도 옮기지 않고 확인을 푼다. 통과하면 양쪽에서 물품을 빼고 골드를 옮긴 뒤 물품을
  주고, 두 캐릭터를 바로 저장하며 `[trade]` 감사 로그를 남긴다.
* 취소: 창 닫기(2초 유예), 접속 종료, 캐릭터 전환, 사망, 전투, 4블록 넘는 순간이동 · 월드 이동, 거리 이탈,
  `trade.idle-timeout-seconds` 무조작, 서버 종료. 거래 중에는 땅의 물품을 줍지 않는다. 교환 전 취소는 아무것도
  옮기지 않으므로 접속을 끊어도 복제나 유실이 없다.

## 5. 채팅

* 채널: 전체(global), 지역(local, 같은 월드 `chat.local-radius` 100블록), 파티, 길드, 거래. 기본 채널은
  `chat.default-channel`. `/채널 <채널> [메시지]` 로 바꾸거나 한 번만 보내고, 메시지 앞 기호(`!` 전체, `@` 파티,
  `#` 길드, `$` 거래)로 한 번만 다른 채널로 보낸다. 전체 · 거래 채널은 설정에서 숨길 수 있다.
* 줄 형식: `[채널] <직업 문장>Lv.30 <칭호> [약칭] 이름: 메시지`. 길드 채널은 약칭 대신 직급. 이름에 마우스를 올리면
  캐릭터 카드(레벨 · 직업 · 길드 · 파티), 클릭하면 귓속말 명령이 채워진다. 칭호는 `ChatService.setTitleSource` 로 받는다.
* `AsyncChatEvent` 는 채팅 스레드에서 처리한다. 플레이어별 `ChatProfile` 스냅숏(1초마다와 상태 변화 때 메인 스레드에서
  갱신, `ConcurrentHashMap`)만 읽어 받는 사람을 거르고 `ChatRenderer.viewerUnaware` 로 한 번 그린다.
* 도배 방지(`ChatGuard`): 토큰 버킷(`chat.rate`), 채널별 최소 간격(`chat.cooldown-ms`), 반복 필터(대소문자 · 공백 ·
  문장부호 · 반복 글자 무시, 최근 3개 · 30초), 막힌 횟수가 30초 안에 6번이면 `chat.strikes.mute-seconds` 자동 금지.
  색 코드 · 제어 문자는 지우고 `chat.max-length` 로 자른다.
* 금지: `/rpgsocial mute <이름> <분> [사유]`, `unmute`. 계정 단위이며 `resona_social_mutes` 에 저장된다.
* 귓속말 `/귓 <이름> <메시지>`(`/w`), 답장 `/답 <메시지>`(`/r`). 받는 쪽 설정(모두 · 친구만 · 받지 않음)과 차단을 따른다.
  운영자(`resona.admin`)는 설정을 무시한다.

## 6. 친구 · 차단

* 계정 데이터(`DataKey.account("social.friends")`)라 계정의 모든 캐릭터가 같은 목록을 쓴다. 친구 최대
  `friends.max`(100), 차단 200.
* 요청 · 수락은 양쪽이 접속해 있을 때. 삭제는 양쪽에서 지우며, 상대가 접속 중이 아니면 `resona_social_friend_ops` 에
  쌓았다가 상대가 접속할 때 적용한다. 접속 · 종료 알림은 설정으로 끈다. 이름이 바뀐 친구는 접속할 때 갱신된다.
* 차단은 접속하지 않은 플레이어도 할 수 있고(서버가 아는 이름), 친구 관계를 끊는다. 차단 관계에서는 채팅 · 귓속말 ·
  초대 · 요청 · 거래가 오가지 않는다.

## 7. 명령어 · 권한

| 명령 (별칭) | 하위 명령 |
|---|---|
| `/파티` (`/party`, `/p`) | 인자 없음: 파티 창. `초대 <이름>`, `수락 [이름]`, `거절 [이름]`, `승인 <이름>`, `반려 <이름>`, `탈퇴`, `추방 <이름>`, `위임 <이름>`, `해산`, `모집 <목적\|off>`, `찾기`, `채팅 [메시지]` (영문 invite, accept, decline, approve, deny, leave, kick, promote, disband, list, finder, chat) |
| `/길드` (`/guild`, `/g`) | 인자 없음: 길드 창 또는 창설 안내. `창설`, `초대 <이름>`, `수락 [이름]`, `거절 [이름]`, `탈퇴`, `추방 <이름>`, `승급 <이름>`, `강등 <이름>`, `위임 <이름>`, `공지 [내용]`, `창고`, `해산`, `정보 [길드]`, `채팅 [메시지]` |
| `/거래` (`/trade`) | `<이름>`, `수락 [이름]`, `거절 [이름]`, `취소` |
| `/채널` (`/channel`, `/ch`) | 인자 없음: 채널 목록(클릭 전환). `<채널> [메시지]` |
| `/귓` (`/w`, `/whisper`) | `<이름> <메시지>` |
| `/답` (`/r`, `/reply`) | `<메시지>` |
| `/친구` (`/friend`, `/f`) | 인자 없음: 친구 창. `추가`, `수락`, `거절`, `삭제`, `차단`, `차단해제 <이름>`, `알림` |
| `/소셜설정` (`/socialsettings`) | 초대 · 요청 · 알림 · 채널 · 귓속말 설정 창 |
| `/rpgsocial` (`/rsocial`), 권한 `resona.admin` | `mute <이름> <분> [사유]`, `unmute <이름>`, `guilds`, `guild <이름>`, `parties`, `trade cancel <이름>` |

## 8. 콘텐츠

### 8.1 길드 목표 (`content/guild_goals/*.yml`)
```yaml
hunt_elite:                     # id
  name: 정예 사냥                # 필수, 일반 텍스트
  description: 정예 몬스터 처치   # 선택
  icon: gui/rarity/rare          # 아이템 모델(기본 gui/feature/guild), 팩에 없으면 경고
  activity: kill                 # kill, gather, craft, quest_complete, dungeon_clear, world_boss, enhance,
                                 # salvage, market_sell, collect, reach, achievement
  keys: [field_wolf]             # 선택: 활동 key(몬스터 · 채집 노드 · 레시피 id 등) 중 하나일 때만, "*" = 모두
  context: {rank: elite}         # 선택: 활동 문맥 값이 모두 같을 때만
  use-amount: false              # true = 활동 수량만큼 센다
  target: 150                    # 1–10,000,000
  reward: {xp: 4000, treasury: 12000}
  weight: 10                     # 뽑힐 비율(양수)
  min-level: 1                   # 이 길드 레벨부터 후보
```
검사: 활동이 허용 목록에 없거나 `target` 이 범위 밖이면 오류, 보상이 없거나 `min-level` 이 최대 레벨보다 높거나 1레벨
길드 후보가 `guild.weekly-goals` 보다 적으면 경고. 기본 콘텐츠 16종.

### 8.2 길드 특전 (`content/guild_perks/*.yml`)
```yaml
bond_1:
  name: 결속 I
  description: 길드원 경험치 보너스 +1%
  icon: gui/talent_utility
  level: 2                       # 1–100, guild.max-level 보다 높으면 경고
  stats: {xp_bonus: 0.01}        # Stat id → 값 (비율 능력치는 0.01 = 1%), 모르는 id 는 오류
  bank-tabs: 0                   # 창고 탭 추가
  member-slots: 0                # 인원 추가
```
기본 콘텐츠 19종(Lv.2–30).

## 9. 데이터베이스 (마이그레이션 `social` 1단계)

| 테이블 | 내용 |
|---|---|
| `resona_social_guilds` | id, 이름 · 약칭(+정규화 고유 키), 창설 시각, 레벨 · 경험치, 공지, 금고 |
| `resona_social_guild_members` | 캐릭터 id(기본 키, 한 캐릭터 한 길드), 길드, 계정, 이름, 직업, 레벨, 직급, 가입 시각, 기여도, 주간 기여도, 마지막 접속 |
| `resona_social_guild_ranks` | 길드 · 직급별 권한 마스크와 하루 한도 |
| `resona_social_guild_bank` | (길드, 탭, 칸) → 물품 바이트, 버전 |
| `resona_social_guild_withdrawals` | (길드, 캐릭터, 날짜) → 창고 개수 · 금고 골드 |
| `resona_social_guild_logs` | 길드 기록 |
| `resona_social_guild_goals` | (길드, 주차, 목표) → 진행도, 달성 여부 |
| `resona_social_mutes` | 계정별 채팅 금지 |
| `resona_social_friend_ops` | 접속하지 않은 상대에게 적용할 친구 삭제 |

기여도 · 경험치 · 목표 진행은 메모리에서 모아 `guild.flush-seconds`(30초)마다 한 트랜잭션으로 기록하고, 실패하면 다음
주기에 다시 쓴다. 종료 시에도 기록한다. 시작 시 삭제된 캐릭터의 길드원 행을 정리한다(매시 반복).

## 10. 설정 (`modules/social.yml`)
모든 키와 기본값, 설명은 파일 주석에 있다. `/resona reload` 로 다시 읽으며 범위를 벗어난 값은 경고 후 기본값을 쓴다.
`party.finder.goals` 에 새 목적을 넣으면 `social.party.goal.<id>` 와 `goal_desc.<id>` 문구도 넣어야 한다(없으면 경고).
메뉴의 공지 입력 창은 50자까지만 받으므로 `guild.motd-max` 를 그보다 크게 하면 긴 공지는 `/길드 공지` 로 쓴다.

## 11. Art requirements (아트 요구 사항)

모든 메뉴는 있는 에셋으로 완성되어 있다. 아래 전용 배경 · 아이콘은 있으면 자동으로 쓰이고, 없으면 괄호 속 대체를 쓴다.

### 11.1 메뉴 배경 (선택, `menus.py` `@layout`, 177×221)
| 글리프 | 레이아웃 (대체) |
|---|---|
| `menu.bg.party_finder` | 6행. 10–16, 19–25, 28–34 모집 글 21칸 받침, 22 빈 목록 안내, NAV6 (45 · 48 · 49 · 50 · 53) (`menu.bg.generic_6`) |
| `menu.bg.guild_bank` | 6행. 0–44 보관 칸, 45 뒤로, 48 · 50 탭 화살표, 49 탭 번호, 51 하루 한도, 52 잠긴 탭, 53 도움말. 길드 문장이 새겨진 상자 무늬 (`menu.bg.bank`) |
| `menu.bg.guild_progress` | 6행. 4 길드 문장, 10–16 주간 목표 7칸(진행 막대 느낌의 가로 띠), 28–34 · 37–43 특전 14칸, NAV6 (`menu.bg.generic_6`) |
| `menu.bg.guild_log` | 6행. 0–44 기록 칸(장부 줄무늬), NAV6 (`menu.bg.generic_6`) |
| `menu.bg.friends` | 6행. 4 요약, 10–16 · 19–25 · 28–34 · 37–43 친구 28칸, 45 뒤로, 46 추가, 47 차단 목록, 48–50 쪽, 51 설정, 53 도움말 (`menu.bg.generic_6`) |

이미 있는 배경: `menu.bg.party`, `menu.bg.guild`, `menu.bg.trade`, `menu.bg.settings` (직급 권한 · 소셜 설정),
`menu.bg.generic_5`, `menu.bg.generic_6`, `menu.bg.bank`. 각 메뉴는 ART.md 의 해당 레이아웃을 그대로 따른다.

### 11.2 글리프 (선택)
| 글리프 | 설명 (대체) |
|---|---|
| `icon.ui.party_leader` | 9×9 파티장 왕관, 금색. 파티 HUD 사이드바 줄 이름 앞 (`★` 글자) |

이미 있는 글리프: `icon.class.<id>` (채팅 줄 · 파티 HUD 직업 문장), `hud.compass.party` (나침반 파티원 표식).

### 11.3 사용하는 아이템 모델 (모두 팩에 있음)
`gui/arrow_down`, `gui/arrow_up`, `gui/arrow_prev`, `gui/arrow_next`, `gui/back`, `gui/close`, `gui/cancel`, `gui/confirm`,
`gui/info`, `gui/sort`, `gui/slot_locked`, `gui/toggle_on`, `gui/toggle_off`, `gui/class/<id>`, `gui/feature/party`,
`gui/feature/guild`, `gui/feature/bank`, `gui/feature/market`, `gui/feature/mail`, `gui/feature/journal`,
`gui/feature/character`, `gui/feature/settings`, `gui/feature/achievements`. 콘텐츠 아이콘: `gui/quest/daily`,
`gui/quest/weekly`, `gui/quest/side`, `gui/rarity/rare`, `gui/rarity/epic`, `gui/rarity/legendary`,
`gui/feature/constellation`, `gui/feature/forge_enhance`, `gui/feature/forge_reforge`, `gui/feature/forge_salvage`,
`gui/zone/rustwood`, `gui/zone/whispering_fields`, `gui/zone/lumen_harbor`, `gui/talent_utility`, `gui/talent_mastery`,
`gui/talent_keystone`. 파티원 · 길드원 · 친구 칸은 플레이어 머리(접속 중이면 스킨)를 쓴다.

## 12. 한계
* 파티는 재시작 후 이어지지 않는다.
* 거래 완료 뒤 두 캐릭터를 차례로 저장하므로, 그 사이(수 ms) 서버가 강제 종료되면 한쪽만 저장될 수 있다(경제 모듈의
  직거래가 없는 구조상 같은 한계).
* 길드장 캐릭터가 삭제된 길드의 자동 위임은 시작 시와 매시 점검 때 일어난다.
* `/p`, `/g`, `/f`, `/w`, `/r` 별칭은 다른 플러그인 명령과 겹칠 수 있다. 겹치면 한글 명령이나 영문 전체 이름을 쓴다.
