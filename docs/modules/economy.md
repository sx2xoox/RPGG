# 경제 모듈 (`gg.resona.economy`)

상점(NPC 판매·매입·되사기), 보관함(캐릭터·계정 공유·계정 금고), 우편, 거래소. 지갑(`core.economy.WalletService`)과
화폐 정의는 코어에 있고, 이 모듈은 그 위에서 아이템·화폐가 오가는 모든 창구를 맡는다. 일일 접속 보상은 이 모듈에 없다.

## 1. 공개 서비스

| 서비스 | 주요 API |
|---|---|
| `ShopService` | `open(Player, shopId)`, `shop(id)`, `shops()`, `check/buy(...)`, `sell(...)`, `sellJunk(...)`, `buyBack(...)`, `setReputationHook(ReputationHook)` |
| `BankService` | `open(Player, shared)`, `load(...)`, `deposit/withdraw/sort/buyPage(...)`, `vaultDeposit/vaultWithdraw/vaultHistory(...)` |
| `MailService` | `send(account, Kind, sender, subject, body, items, currency, amount)` → `CompletableFuture<Long>`, `open(Player)`, `claim/claimMail/delete(...)`, `sendPlayerMail(...)`, `ItemOverflowHandler` 구현 |
| `MarketService` | `open(Player)`, `browse(MarketFilter)`, `mine(charId)`, `list/buy/cancel(...)`, `purge(...)`, `median(key)` |

- **NPC 행동** (`core.action.ActionRegistry`, 대화 선택지의 `action`): `shop:<상점 id>`, `shop:<상점 id>/<분류 id>`(그 탭부터 열기,
  예: 방어구상 에미 `{open: shop, id: outfitter/armor}`), `bank`, `bank:shared`, `mail`, `market`.
  인자 검증기가 등록되어 있어 NPC 모듈이 콘텐츠 검증 때 잘못된 상점·분류 id 를 오류로 잡는다.
- **평판 훅**: 진척 모듈이 `ShopService.setReputationHook(hook)` 으로 `meets(session, faction, rank)` 와 세력 이름을 제공한다.
  훅이 없으면 평판 조건이 있는 상품은 "평판 정보를 확인할 수 없음"으로 잠긴다(구매 불가, 툴팁 표시).
- **인벤토리 초과**: `ItemService.give` 로 들어오지 못한 아이템은 `MailService.deliver` 가 계정 우편함(`OVERFLOW`)으로 보낸다.
  DB 쓰기가 실패하면 SEVERE 로그(아이템 base64)와 함께 플레이어 발밑에 떨어뜨린다.
- **활동 이벤트** (`RpgActivityEvent`): `SHOP_BUY`(key 아이템 id, amount 개수, context shop/currency/price),
  `SHOP_SELL`(key 아이템 id, context shop/gold), `MARKET_BUY`(key 아이템 id, amount 묶음 수, context price).

## 2. 안전 설계 (복제·유실 방지)

- 한 플레이어당 진행 중인 비동기 작업은 하나(`OpGuard`, 15초 시간 제한). 연타·더블클릭은 무시된다.
- **캐릭터 → DB** (보관, 우편 발송, 거래소 등록·구매 대금): 인벤토리·지갑에서 먼저 빼고 `ProfileService.saveNow` 가 끝난 뒤
  DB 트랜잭션을 연다. 실패하면 되돌려 주고 다시 저장한다. 그 사이 서버가 죽으면 옮기던 것만 잃을 수 있고, 복제는 불가능하다.
- **DB → 캐릭터** (꺼내기, 우편 수령): DB 에서 조건부 갱신(버전·`claimed = 0`)으로 먼저 가져온 뒤 지급하고 저장한다.
  그 사이 플레이어가 나가면 계정 우편으로 돌려보낸다.
- 거래소 상태 변경은 `UPDATE ... WHERE state = 'ACTIVE' [AND price = ?]` 한 번으로 결정되어 구매·취소·만료 중 하나만 성공한다.
  구매자는 본 가격과 다른 가격으로 살 수 없다.
- 보관함 행은 `(owner, page, slot)` 유일 인덱스와 `version` 으로 보호되어 같은 칸 이중 기록·오래된 화면의 덮어쓰기가 없다.
- 환불·금고 출금·반송 우편(`RETURNED`) 골드는 `Funds.restore` 로 넣어 `CURRENCY_EARN` 과 누적 획득량에 잡히지 않고, 금고 입금은
  `Funds.take` 로 빼 `CURRENCY_SPEND` 에 잡히지 않는다(입출금 반복으로 획득·지출 업적 농사 불가).
- 모든 금고 변동은 `resona_eco_vault_audit` 에 기록되고, 큰 거래는 `[audit]` 로그로 남는다.

## 3. 상점 콘텐츠 (`content/shops/*.yml`)

```yaml
<상점 id>:
  name: 항구 시장 무구점          # 창 제목
  greeting: ...               # 선택. NPC 대화에서 쓸 인사말
  buys: true                  # 플레이어 물품 매입 여부 (기본 true)
  sell_rate: 1.0              # 매입가 배율 0..5 (아이템 판매가 × 배율)
  categories:                 # 최대 3개 (탭 46·47·51)
    <분류 id>:
      name: 무기
      icon: weapon/greatsword_fields   # 탭 아이콘 모델 (없으면 상자)
      entries:
        <상품 id>:                     # 상점 안에서 유일 (구매 한도 키)
          item: greatsword_fields
          amount: 1                    # 묶음 개수 1..99 (장비는 1)
          gear: {level: player, rarity: common}   # 장비: 구매자 레벨(또는 숫자) 아이템 레벨로 새로 생성
          price: 60                    # 골드, 또는 {gold: 1500, bounty_token: 12}
          price_per_level: 8           # 장비: 아이템 레벨당 추가 가격
          limit: {amount: 5, per: daily}          # daily | weekly | lifetime (캐릭터별)
          requires: {level: 12, class: [vanguard], reputation: {faction: bellwardens, rank: 3}}
```

- 검증: 알 수 없는 아이템·직업, 장비/비장비 표기 불일치, 묶음 > 최대 중첩, 퀘스트 아이템 판매는 오류. 고정 등급 장비에 등급 지정,
  아이템 레벨 범위 밖 레벨은 경고. 장비는 아이템의 레벨 범위로 보정된다.
- 초기화 시각: `reset.timezone`/`daily-hour`/`weekly-day` (기본 서울 06:00, 월요일). 구매 기록은 캐릭터 데이터 `economy.purchases`.
- 매입: 판매가 = 아이템 판매가(장비는 기본값 × (1 + 0.06·아이템 레벨) × (1 + 0.5·등급)) × 수량 × `sell_rate`.
  잠긴 장비, 착용 중인 방어구, 손에 든 장비, 퀘스트·판매가 0 물품은 팔 수 없다. 귀하거나 강화·보석·귀속 장비, 일정 금액 이상은 확인 창.
- 되사기: 캐릭터별 최근 판매 12개(`economy.buyback`)를 판 가격 그대로 되산다. 되사기는 판매를 되돌리는 것이라 지출(`CURRENCY_SPEND`)로
  치지 않고 누적 획득량에서 그 판매액을 뺀다. 되산 물건을 하루 안에 다시 팔면 골드는 주지만 `CURRENCY_EARN`·`SHOP_SELL` 은
  다시 알리지 않는다(팔기·되사기 반복으로 퀘스트·업적 진행을 쌓을 수 없음).
- 잡동사니 일괄 판매: 일반·고급 장비 토글(계정 설정 `economy.prefs`). 잠금·귀속·강화·보석·제작·세트 장비와 손에 든 장비는 제외.

번들(루멘 항구): `outfitter` 항구 시장 무구점(무기상 가론·방어구상 에미, 무기·방어구·장신구, 구매자 레벨), `apothecary` 항구 시장
물약(물약상 피오·식료품상 마사, 물약 16종), `forge_supplier` 벤의 잡화점(주문서·재련석·드릴·원석, 일/주 한도), `quartermaster`
의뢰 보급관 세라인(의뢰 증표, 일부 기사단 평판 조건, 매입 안 함), `rift_trader` 균열 상인 노아(균열 결정, 주간 한도 희귀 장신구), `consortium_exchange` 유리 상회 거래처 창구(라힘, 상회 평판), `pilgrim_stall` 순례단 길목 좌판(오나, 순례단 평판). 평판 상점 셋은 고유 효과 장신구·세트를 캐릭터당 평생 1개씩 판다(`diversity_builds.md` §3.1).
지역 마을(`town_shops.yml`, 15곳): 무구점 6(`cogvale_arms`·`caravan_arms`·`bellward_arms`·`ember_arms`·`hollow_arms`·`landing_arms`),
물약·끼니·재료점 9(`reedpipe_store`·`reedpipe_hearth`·`cogvale_yard`·`caravan_gems`·`caravan_remedies`·`bellward_aid`·`ember_remedies`·
`hollow_remedies`·`landing_aid`). 장비는 그 지역 레벨부터 구매자 레벨의 일반 등급이고, 사구부터는 품목마다 하루 3개다.
물약 값은 항구와 같다.
여러 NPC 가 함께 쓰는 상점은 인사말을 두지 않는다(인사는 NPC 대화가 맡는다).
- 차익 검증: 골드로만 사는 상품의 가격은 어느 상점이 사 주는 값(판매가 × 가장 높은 `sell_rate`)보다 높아야 한다. 장비는 생성될 수 있는
  아이템 레벨 범위 양 끝에서 검사하며, 어기면 콘텐츠 오류다.

## 4. 보관함

- 캐릭터 보관함 `c:<캐릭터 id>`, 계정 공유 보관함 `a:<계정 uuid>`. 페이지 45칸, 기본 1쪽, 골드로 추가(`bank.character/shared.page-prices`).
- 인벤토리 물품 클릭 = 현재 쪽에 보관(같은 물품 묶음에 다 들어가면 합침), 보관 물품 좌클릭 = 꺼내기, 우클릭 = 1개.
  퀘스트 물품·착용 방어구는 보관 불가, 귀속 장비는 공유 보관함 불가.
- 정리(51): 같은 물품을 합쳐 분류·등급·아이템·레벨 순으로 첫 쪽부터 채운다. 한 트랜잭션에서 모든 행의 버전을 확인한 뒤 다시 쓴다.
- 계정 금고(49): 좌클릭 입금, 우클릭 출금, 쉬프트 클릭 최근 기록 10건. 한도 `bank.vault-max`, 기록 보관 `vault-audit-days`.

## 5. 우편

- 계정 단위 우편함(어느 캐릭터든 수령). 보관 30일, 만료 시 개인 우편은 보낸 사람에게 `RETURNED` 로 반송, 나머지는 삭제.
- 첨부 최대 5칸(화폐도 1칸). 시스템 우편은 초과분을 여러 통으로 나눈다.
- 수령은 빈 인벤토리 칸 수만큼만 가져가고 나머지는 남긴다. 모두 받기(47)는 우편함 전체 대상.
- 개인 우편(53 편지 쓰기): 받는 사람·골드·내용(최대 50자)·첨부. 요금 = `postage` + `postage-per-attachment` × 첨부 수.
  자신에게 보낼 수 없고, 거래 불가(귀속·잠금·퀘스트) 물품은 첨부 불가. `player-delay-minutes` 로 도착 지연 가능.
- 접속(캐릭터 로드) 3초 뒤 읽지 않은 편지 수를 채팅·토스트로 알리고, 새 편지가 오면 접속 중인 수신자에게 즉시 알린다.

## 6. 거래소

- 등록: 판매 모드(47)에서 인벤토리 물품 클릭 → 가격 입력(최근 시세 제안) → 확인(수수료·수령액). 수수료 1%(최소 1) 환불 없음,
  기간 48시간, 캐릭터당 20건, 가격 1..1000억. RESONA 아이템만, 귀속·잠금·퀘스트 물품·착용 방어구 제외.
- 구매: 목록 클릭 → 확인. 구매자 골드 차감 후 한 트랜잭션에서 판매 완료 처리, 판매자에게 대금 93% 우편, 구매자에게 물품 우편,
  거래 기록 추가. 구매자 우편은 즉시 자동 수령(공간이 없으면 우편함에 남음). 같은 계정의 다른 캐릭터 물품은 살 수 없다.
- 취소(내 판매 목록 46): 물품은 우편으로 반환 후 자동 수령. 만료는 30초마다 검사해 우편으로 반환.
- 검색: 분류 탭 5개(전체·무기·방어구·장신구/유물·기타), 49 검색 화면(직업·부위·최소 등급·아이템 레벨 범위 `10-40`·이름 일부),
  51 정렬(낮은 가격·높은 가격·최근 등록·아이템 레벨, 계정에 저장). 가격 정렬은 개당 가격 기준, 동률이면 먼저 등록한 순.
- 시세: 아이템(장비는 등급별)마다 최근 20건 개당 가격의 중앙값. 시작 시 최근 60일 거래에서 다시 만든다.
- 정리: 종료된 등록은 30일, 거래 기록은 60일 뒤 삭제.

## 7. 데이터베이스 (`EconomySchema`, 마이그레이션 `economy` 1단계)

`resona_eco_mail`, `resona_eco_mail_items`, `resona_eco_bank_items`, `resona_eco_bank_pages`, `resona_eco_vault`,
`resona_eco_vault_audit`, `resona_eco_listings`, `resona_eco_sales`. 아이템은 `ItemStack.serializeAsBytes()` BLOB.
캐릭터 데이터 키: `economy.purchases`, `economy.buyback`(캐릭터), `economy.prefs`(계정).

## 8. 명령어 · 권한

| 명령 | 권한 | 설명 |
|---|---|---|
| `/rpgeco give\|take\|set <플레이어> <화폐> <양>` (`/reco`) | `resona.admin` | 지갑 조정. take 는 잔액까지만 |
| `/rpgeco mail send <이름>` | `resona.admin` | 손에 든 아이템을 운영진 우편으로 발송(오프라인 가능) |
| `/rpgeco market purge` · `market info` | `resona.admin` | 모든 등록을 취소하고 우편 반환 · 등록 수 |
| `/rpgeco shop <상점> [플레이어]` | `resona.admin` | 상점 창 열기(테스트용) |
| `/은행` (`/bank`), `/우편` (`/mail`), `/거래소` (`/market`) | 없음 | `access.*-command` 로 끔. 은행·거래소는 `town-only` 일 때 안전 마을에서만 |

## 9. 설정 (`modules/economy.yml`)

`access`, `reset`, `shop`(확인 기준, 되사기 수, 최대 수량), `bank`(쪽 가격, 금고 한도, 기록 기간), `mail`(보관 일수, 요금, 첨부 수,
지연, 목록 수, 정리 주기), `market`(수수료, 세금, 기간, 한도, 가격 범위, 시세 표본, 검사 주기, 보관 기간). 플러그인 전체 다시 읽기(`ResonaPlugin.reloadAll`) 때 다시 읽으며, 진행 중인 창·등록은 유지된다.

## 10. Art requirements (아트 요구 사항)

모델이 팩에 없으면 괄호 속 바닐라 아이템으로 대체되어 깨진 상자가 나오지 않으며, 추가되면 자동으로 쓰인다.

### 10.1 메뉴 배경 레이아웃 변경 (`menus.py` `@layout`, 177×221)
| 글리프 | 변경 |
|---|---|
| `menu.bg.shop` | 46·47·51 에 분류 탭 받침(현재 탭 활성 상태 포함), 52 에 되사기 탭 받침 추가. 현재 NAV6 만 있어 이 칸은 무늬 없이 아이템만 뜬다 |
| `menu.bg.bank` | 47 받침 문양을 "길드"에서 "계정 공유"(겹친 두 상자 또는 열쇠 고리)로 변경. 52 잠긴 탭은 "쪽 구매" 의미로 그대로 사용 |

### 10.2 메뉴 버튼 모델 (`resona:gui/<name>`, 16×16)
| 모델 | 설명 (대체) |
|---|---|
| `gui/shop/buyback` | 되사기 탭. 거꾸로 도는 화살표가 감싼 동전 주머니 (호퍼) |
| `gui/shop/sell_junk` | 잡동사니 일괄 판매. 금화 위 부서진 칼날 더미 (금 조각) |
| `gui/mail/seal` | 읽지 않은 편지 밀랍 봉인. 붉은 밀랍, 종 문양 각인 (붉은 양초) |
| `gui/mail/seal_open` | 읽은 편지. 갈라진 회갈색 밀랍 (양초) |
| `gui/mail/letter` | 접힌 새 편지. 양피지 + 금 테두리 (글 쓸 수 있는 책) |
| `gui/mail/letter_open` | 펼친 편지 (책) |
| `gui/mail/claim` | 줄 끝 받기 버튼. 편지 위 아래 화살표 (호퍼) |
| `gui/mail/claim_all` | 우편함 전체 받기. 우편 가방 + 아래 화살표 (상자) |
| `gui/mail/discard` | 빈 편지 삭제. 반으로 접혀 타는 편지 (부싯돌과 부시) |
| `gui/mail/compose` | 편지 쓰기. 깃펜 + 양피지 (깃털) |
| `gui/bank/shared` | 계정 공유 보관함 탭. 금속 띠 두른 두 상자 (엔더 상자) |
| `gui/market/tab_all`, `tab_weapon`, `tab_armor`, `tab_accessory`, `tab_other` | 거래소 분류 탭. 저울 / 교차한 검 / 흉갑 / 반지 / 꾸러미 (상자·철 검·철 흉갑·금 조각·종이) |
| `gui/market/my_listings` | 내 판매 목록. 이름표 달린 장부 (책장) |
| `gui/market/sell` | 판매 모드. 가격표 + 위쪽 화살표 (글 쓸 수 있는 책) |
| `gui/market/filter` | 검색·필터. 돋보기 + 깔때기 (망원경) |

### 10.3 기존 에셋 사용
글리프 `menu.bg.shop/bank/mail/market`, `icon.currency.<id>`, `icon.ui.npc_banker`(우편 토스트), 화면 `screen.*`(작성·검색·잡동사니 화면),
모델 `gui/close`, `gui/arrow_prev/next`, `gui/info`, `gui/sort`, `gui/slot_locked`, `gui/feature/bank/mail`, `gui/rarity/<등급>`,
`gui/slot_<부위>`, `gui/class/<직업>`, `currency/<id>_large`, 상점 탭 아이콘으로 아이템 모델(`weapon/…`, `armor/…`, `consumable/…`, `scroll/…`, `gem/…`).

## 11. 한계

- 평판 조건은 진척 모듈의 `ReputationHook` 가 등록되기 전까지 항상 미충족으로 표시된다.
- 거래소 목록은 서버 메모리에 있으며 서버 한 대 기준이다(여러 서버가 같은 DB 를 쓰면 다른 서버의 등록은 재시작 전까지 보이지 않는다.
  상태 변경 자체는 DB 조건부 갱신이라 안전하다).
- 우편 도착 지연(`player-delay-minutes`)을 쓰면 도착 시점 알림은 없고, 다음 접속·우편함 열기 때 보인다.
- 서버가 "아이템을 뺀 뒤 저장 완료, DB 기록 전" 순간에 죽으면 그 한 건의 아이템이나 골드는 사라질 수 있다(복제 대신 유실을 택한 설계).
  이 경우 `[audit]` 로그와 SEVERE 로그의 base64 로 복구한다.
