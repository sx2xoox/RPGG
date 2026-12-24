# 리소스팩 배포 모듈 (`gg.resona.pack`)

리소스팩을 빌드 결과물에서 플레이어 화면까지 옮기는 경로 전체를 맡는다. 팩 그림·모델·폰트 자체는 아트 작업(`resourcepack/`,
`tools/pack/`)의 몫이고, 이 모듈은 빌드 연동, 호스팅, 전송, 응답 처리, 팩 내용 검사를 한다. 모듈 순서상 가장 먼저 켜진다.

## 1. 빌드 연동 (Gradle)

`tools/pack/build.py` 가 진입점이다. 한 번 실행으로 다음을 쓴다.

| 출력 | 용도 |
|---|---|
| `resourcepack/build/resona-pack.zip`, `.sha1`, `manifest.json` | 배포용 팩(고정 타임스탬프·정렬된 항목으로 결정적), 해시, 아트 쪽 목록 |
| `plugin/src/main/resources/pack/resona-pack.zip` | jar 에 내장되는 사본. 서버는 별도 파일 없이 이 사본을 호스팅한다 |
| `plugin/src/main/resources/glyphs.json`, `*_fonts.json` | `Glyphs`·화면 폰트가 읽는 런타임 표 |

Gradle 작업 (`cd plugin`):

| 명령 | 동작 |
|---|---|
| `./gradlew buildPack` | 팩 빌드. 입력(`resourcepack/**` 단 `build/` 제외, `tools/pack/**`)이 바뀌지 않았으면 건너뛴다 |
| `./gradlew checkPack` | 같은 파이프라인 + 검증만, 아무것도 쓰지 않음. 오류 시 실패 |
| `./gradlew build -Presona.pack=build` | 팩을 다시 빌드한 뒤 플러그인 패키징(릴리스 빌드용) |
| `-Presona.python=/경로/python3` | 인터프리터 지정 (기본 `python3`) |

- 기본 `build` 는 커밋된 출력물을 그대로 묶는다(`-Presona.pack=embedded`). Java 작업에 Python 이 필요 없고, 아트 작업 중인 팩이
  자바 빌드를 깨뜨리지 않는다.
- `processResources` 는 `pack/resona-pack.zip` 또는 `glyphs.json` 이 없으면 원인과 해결 명령을 적은 오류로 멈춘다.
- Python 이 없거나 3.10 미만이면, 또는 Pillow·PyYAML·NumPy 가 빠지면 설치 명령까지 적힌 오류로 멈춘다
  (`python3 -m pip install pillow pyyaml numpy`). 스크립트가 없으면 기대하는 진입점과 출력 경로를 알려 준다.
- 단위 테스트 `EmbeddedPackTest` 가 내장 팩이 올바른 리소스팩(`pack.mcmeta`, 포맷, 아이템 모델)인지, `glyphs.json` 의 모든 글리프
  폰트가 팩 안에 있는지(같은 빌드에서 나온 쌍인지) 검사한다.

## 2. 공개 서비스 `PackService`

| API | 설명 |
|---|---|
| `state(Player)` → `PackState` | `NONE`, `PENDING`, `ACCEPTED`, `DOWNLOADED`, `LOADED`, `DECLINED`, `FAILED` |
| `isLoaded(Player)` | RESONA 팩이 적용된 상태인지(새 버전을 받는 동안에도 true) |
| `LOADED_FLAG` | 세션 첨부 `pack.loaded`(Boolean). 상태가 바뀔 때·입장·캐릭터 전환 시 갱신(전환 때 첨부가 지워지므로 다시 넣는다) |
| `whenSettled(Player, Consumer<PackState>)` | 팩 결과가 정해지면 메인 스레드에서 실행. 이미 정해졌거나 배포가 꺼져 있으면 즉시. 플레이어가 나가면 버림. 팩이 있어야 하는 화면은 이걸로 미룬다 |
| `available()`, `problem()` | 지금 팩을 보낼 수 있는지, 없다면 이유 |
| `sha1()`, `artifact()`, `url(Player)` | 사용 중인 팩 해시·원본·그 플레이어가 받을 주소 |
| `manifest()`, `hasItemModel(id)` | 플레이어가 받는 팩의 실제 내용(아이템 모델·장비 외형·폰트·툴팁 테두리) |
| `send(Player)` | 지금 팩을 다시 보냄(기존 서버 팩 대체) |
| `reload()` → `CompletableFuture<ReloadResult>` | 설정·팩 다시 읽기. 팩 읽기·해시·목록 작성은 비동기, 교체는 메인 스레드(완료도 메인). 해시가 바뀌면 접속자 전원, 같으면 아직 팩을 못 받은 접속자에게만 순서대로 전송. 진행 중에 다시 부르면 같은 작업에 합류 |
| `addReferenceSource(id, Supplier<Collection<PackReference>>)` | `/rpgpack check` 에 참조 목록 제공(다른 모듈용 SPI) |
| `check()` → `ManifestReport` | 등록된 모든 참조를 팩·글리프 표와 비교 |

### 다른 모듈과의 연결
- **HUD**: HUD 는 `PlayerResourcePackStatusEvent` 로 그래픽/텍스트 HUD 를 고른다. 설정 단계에서 받은 응답은 Bukkit 이벤트가 생기지
  않으므로, 이 모듈이 입장 1틱 뒤 같은 결과를 `PlayerResourcePackStatusEvent` 로 다시 알린다(팩 id = 실제 전송 id). 그래서 HUD 는 어느
  단계에서 팩이 왔든 같은 신호를 받는다. 입장 후 전송(join 단계·재전송·갱신)은 원래 이벤트 그대로다.
- **화면 지연**: 설정 단계 전송(기본)에서는 팩 적용이 끝나야 월드에 들어가므로 HUD·메뉴가 팩 없이 그려질 일이 없다. join 단계로 바꾼
  서버에서 팩이 필요한 화면을 여는 모듈은 `whenSettled` 로 미루면 된다.
- **아이템·아이콘 모듈**: `ItemModels`, 각 모듈의 `Icons.hasModel` 은 내장 팩을 직접 읽는다. 외부 URL 팩을 쓰는 서버까지 맞추려면
  `PackService.hasItemModel` 로 옮기면 된다(같은 결과, 한 번만 읽음).

## 3. 호스팅

`source.mode`:

| 값 | 원본 | 전송 |
|---|---|---|
| `embedded` (기본) | jar 안의 `pack/resona-pack.zip` | 내장 HTTP 서버 |
| `file` | `source.file` (데이터 폴더 기준 상대 또는 절대 경로) | 내장 HTTP 서버 |
| `url` | `source.url` + `source.sha1`(필수) | 외부(CDN). 내장 서버를 켜지 않는다 |

- SHA-1 은 실제로 내보낼 바이트로 계산한다(`PackDigest`). 클라이언트가 이 해시로 검증하고 캐시하므로 같은 버전은 다시 받지 않는다.
- `pack.mcmeta` 가 없는 파일, 250 MB 초과 파일은 거부한다. 다시 읽기에 실패하면 기존 팩을 계속 쓴다.
- 내장 HTTP 서버(`com.sun.net.httpserver`): 경로는 `/<host.path>/<sha1>.zip` **하나만** 존재한다(정확히 일치, 그 밖은 404). GET·HEAD 만
  허용(그 밖은 405 + `Allow`). 응답은 `Content-Type: application/zip`, 정확한 `Content-Length`, ETag(=SHA-1), `Cache-Control: immutable`.
  HEAD 는 본문 없이 길이만, `If-None-Match` 일치 시 304. 200 이외 응답은 본문이 없다.
- 주소(IP)별 토큰 버킷(`host.rate-limit`, 기본 60초에 30회; 넘으면 429 + `Retry-After`). 동시 전송 상한은 전체(`host.max-concurrent`)와
  주소별(`host.max-per-address`) 두 가지다. 상한을 넘은 다운로드는 곧바로 거절하지 않고 최대 45초 줄을 서서 기다린 뒤에야 503 +
  `Retry-After` 를 받는다. 클라이언트는 실패한 다운로드를 다시 시도하지 않아, 즉시 503 을 주면 접속 몰림 때 strict 모드에서 그대로
  쫓겨나기 때문이다. 주소별 상한은 느리게 읽는 클라이언트 하나가 자리를 모두 차지하는 것을 막는다. 요청은 가상 스레드에서 처리해
  대기 중인 요청이 다른 요청의 처리 스레드를 빼앗지 않는다. PC방처럼 한 IP 뒤에 여러 명이 있는 환경을 고려해 제한을 넉넉하게 잡았다.
- 팩 교체 후 이전 버전은 `host.previous-grace-seconds`(기본 600초) 동안 계속 내려준다. 교체 직전에 다운로드를 시작한 클라이언트가
  실패해 쫓겨나지 않게 하기 위해서다.
- 다운로드 주소: `host.public-url`(리버스 프록시·TLS·다른 호스트명) → 비어 있으면 **플레이어가 접속에 쓴 주소**(핸드셰이크 호스트명,
  Forge `\0` 접미사 제거·DNS 이름/IP 형식만 허용) + `host.port` → 그것도 없으면 `server-ip`. 프록시(Velocity 등) 뒤라면 `public-url`
  을 지정한다.
- 포트를 열 수 없으면(이미 사용 중 등) SEVERE 로그와 함께 배포를 끄며 아무도 쫓아내지 않는다. 방화벽에서 이 포트를 열어야 한다.

## 4. 전송과 응답

`delivery.phase`:
- `configuration` (기본): `AsyncPlayerConnectionConfigureEvent` 에서 팩을 보내고 최종 응답이 올 때까지(최대 `timeout-seconds`) 연결을
  설정 단계에 붙잡아 둔다. 플레이어는 팩이 적용된 상태로 월드에 들어온다. 그 사이 연결이 끊기면 즉시 정리한다.
- `join`: 입장 `join-delay-ticks` 뒤 전송. 설정 단계에서 보내지 못한 경우(팩 준비 전 접속 등)의 대체 경로이기도 하다.

요청: `ResourcePackRequest`(팩 id = SHA-1 에서 만든 UUID, `replace=true`, `required` = 필수 여부, 한국어 안내문 + 크기).
id 가 버전마다 달라서 지난 버전에 대한 늦은 응답은 무시된다.

| 응답 | `strict` (기본) | `soft` |
|---|---|---|
| `ACCEPTED`, `DOWNLOADED` | 진행 상태만 기록 | 같음 |
| `SUCCESSFULLY_LOADED` | `LOADED`, `pack.loaded` = true | 같음 |
| `DECLINED` | 안내문과 함께 연결 종료 (서버 목록 설정 방법 안내) | 입장, 텍스트 HUD, `/리소스팩` 안내 |
| `FAILED_DOWNLOAD` | 연결 종료 (재접속·방화벽 안내) | 입장 + 안내 |
| `INVALID_URL` | 연결 종료 (관리자 문의 안내) | 입장 + 안내 |
| 응답 없음(`timeout-seconds`) | 연결 종료 | 입장 + 안내 |
| `FAILED_RELOAD` | **끊지 않음**: 팩 자체 결함이므로 모두를 막지 않는다. 안내만 | 같음 |
| `DISCARDED` | 무시(새 전송이 대체함) | 같음 |

- `delivery.exempt` 의 이름/UUID 는 strict 에서도 끊지 않는다(팩 제안은 `required=false` 로 받는다). 응답하지 않는 테스트 봇용.
  설정 단계에 붙잡아 두지도 않고 입장 후에 제안하므로, 응답하지 않는 봇도 바로 들어온다.
  mineflayer 봇은 설정 단계 팩 요청에 스스로 답하지 않으므로, 봇 스크립트에서 `bot.acceptResourcePack()` 를 부르거나 exempt 에 넣는다.
- 입장 후 전송은 1초마다 시간 초과를 확인한다(대기 중인 플레이어만 해당).
- `/rpgpack reload` 로 해시가 바뀌면 접속자를 대기열에 넣고 초당 `reload-push-per-second` 명씩 보낸다(갱신 안내 메시지 포함).
- `server.properties` 에도 `resource-pack` 이 있으면 클라이언트가 두 팩을 받으므로 시작 시 경고한다.

## 5. 팩 검사 (`/rpgpack check`)

플레이어가 받는 팩의 실제 항목(`PackManifest`: `assets/<ns>/items/**`, `equipment/**`, `font/**`, 툴팁 `<style>_background`·`_frame`)과
코드·콘텐츠가 참조하는 것을 비교한다. 기본 참조 공급원(`BuiltinReferences`):

| 공급원 | 참조 |
|---|---|
| `items` | 아이템 `model`(기본값 `<분류>/<id>` 포함), `equipment_asset`, 희귀도별 툴팁 테두리 `resona:<rarity>`·`resona:set` |
| `skills` | 스킬 아이콘 모델(기본 `skill/<id>`) |
| `npcs` | NPC 가 쓰는 모델 장비(`{model: …}`), 역할 글리프(`icon`) |
| `mobs` | 몬스터 장비 모델(`model`), 원거리 공격·스킬 투사체 모델, 이름표 글리프(`icon`) |
| `glyph_fonts` | `glyphs.json` 의 모든 글리프가 가리키는 폰트 |
| `runtime_glyphs` | 실행 중 코드가 요청했지만 글리프 표에 없던 이름(`Glyphs.missing()`) |

다른 모듈은 `addReferenceSource` 로 공급원을 더할 수 있다. 외부 URL 팩은 내용을 읽을 수 없으므로 jar 의 사본으로 검사하고 그 사실을
표시한다. 서버 시작 직후(`check.on-startup`) 요약 한 줄을 INFO 로그에 남긴다. 누락 모델은 각 모듈이 바닐라 외형으로 대신 그리므로
오류가 아니라 아트 진행 목록이다.

## 6. 명령어

| 명령 | 권한 | 설명 |
|---|---|---|
| `/리소스팩` (`/resourcepack`) | 모두 | 팩 다시 받기(soft 에서 거절했다가 마음을 바꾼 경우, 다운로드 실패). `resend-cooldown-seconds` 제한 |
| `/rpgpack` (`/rpack`) | `resona.admin` | 원본·크기·SHA-1(클릭 복사)·배포 상태·HTTP 통계·상태별 접속자 수 |
| `/rpgpack reload` | `resona.admin` | `modules/pack.yml` 과 팩 다시 읽기(비동기, 끝나면 결과 메시지), 새 해시면 접속자 전원에게, 같은 해시면 아직 못 받은 접속자에게 전송 |
| `/rpgpack send <플레이어>` | `resona.admin` | 선택자 지원(`@a`) |
| `/rpgpack check` | `resona.admin` | 누락 참조를 종류별로. 채팅은 종류당 8개, 전체 목록은 콘솔 |
| `/rpgpack url` | `resona.admin` | 실행한 플레이어가 받을 다운로드 주소(클릭 복사) |

전체 다시 읽기(`ResonaPlugin.reloadAll`)도 이 모듈의 `reload` 를 부른다.

## 7. 설정 (`modules/pack.yml`)

| 키 | 기본 | 설명 |
|---|---|---|
| `source.mode` / `file` / `url` / `sha1` | `embedded` / `pack/resona-pack.zip` / "" / "" | §3 |
| `host.enabled` / `bind` / `port` | `true` / `0.0.0.0` / `auto` | 내장 HTTP 서버. `auto` = 게임 포트 + 1000(25565 → 26565, 한 호스트의 여러 서버가 겹치지 않음), 숫자로 고정 가능 |
| `host.public-url` | "" | 클라이언트용 기본 주소. 비우면 접속 주소 |
| `host.path` | `resona-pack` | 경로 한 단계 `[a-z0-9_-]` |
| `host.max-concurrent` / `max-per-address` | 64 / 8 | 전체·주소별 동시 전송(넘으면 최대 45초 대기 후 503) |
| `host.rate-limit.requests` / `per-seconds` | 30 / 60 | IP별 요청 제한 |
| `host.previous-grace-seconds` | 600 | 이전 버전 유지 |
| `delivery.enabled` / `phase` / `enforce` | `true` / `configuration` / `strict` | §4 |
| `delivery.timeout-seconds` | 120 | 응답 대기 |
| `delivery.join-delay-ticks` | 10 | 입장 후 전송 지연 |
| `delivery.exempt` | `[]` | 끊지 않을 이름/UUID |
| `delivery.resend-cooldown-seconds` | 30 | `/리소스팩` 간격 |
| `delivery.reload-push-per-second` | 20 | 갱신 전송 속도 |
| `check.on-startup` | `true` | 시작 시 검사 요약 |

잘못된 값은 경고 후 기본값. `url` 모드인데 URL·SHA-1 이 잘못되었거나 `host.enabled: false` 인데 내장/파일 원본이면 배포를 끄고 이유를
`/rpgpack` 에 표시한다(깨진 제안을 보내 모두를 쫓아내지 않는다).

## 8. 악용·장애 고려

- HTTP 서버는 팩 경로 외에는 어떤 파일도 노출하지 않는다(경로 정확 일치, 디렉터리 개념 없음, 인코딩·`..` 우회 불가).
- 클라이언트가 보낸 호스트명은 그 클라이언트 자신의 다운로드 주소에만 쓰이며 형식 검사를 거친다.
- 플레이어 `/리소스팩` 은 쿨다운과 대기 중 중복 요청 차단으로 스팸 불가.
- 설정 단계 대기 스레드는 연결이 끊기면 0.25초 안에 풀린다. 입장하지 못한 연결의 상태는 연결 종료 시 지운다.
- 포트를 열 수 없으면 SEVERE 로그와 함께 배포를 끄고 아무도 쫓아내지 않는다.
- 갱신 전송은 나눠 보내 동시 다운로드 상한을 넘지 않게 한다.

## 9. 테스트

`PackDigestTest`(알려진 SHA-1 벡터, 스트림=메모리), `PackRouterTest`(경로 필터링, 메서드, 이전 버전 유예), `PackHttpServerTest`(실제
HTTP: GET 바이트·헤더, HEAD, 404/405, 304, 429), `RateLimiterTest`, `TransferSlotsTest`(전체·주소별 상한, 대기 후 배정, 대기 시간 초과), `PackManifestTest`(항목 해석, 포맷, 비교 보고서), `DeliveryPolicyTest`,
`UrlResolverTest`(우선순위, 호스트명 정리), `PackConfigTest`, `PackSourcesTest`, `PackLangKeysTest`, `EmbeddedPackTest`.

## 10. Art requirements

이 모듈은 글리프·아이템 모델을 직접 참조하지 않는다(안내문·추방 문구는 텍스트만 쓴다). 필요한 그림은 없다.
팩 설명(`resourcepack/pack.yml`)과 `pack.png` 는 아트 작업이 관리한다.

## 미러(Cloudflare)

- 서버는 켜질 때 미러에 자기 팩(같은 sha1·크기)이 있는지 묻고, 있으면 그 주소를 준다. 답이 없거나 팩이 없으면 내장 서버
  주소를 주면서 15초부터 최대 5분 간격으로 다시 물어, 미러가 돌아오면 그때부터 미러 주소를 준다.
- `tools/pack/publish_mirror.py` 는 최근 팩 4개를 함께 열어 둔다(목록 `tools/pack/mirror.json`). 아직 교체하지 않은 서버의
  팩이 새 팩을 올리는 순간 사라지지 않게 하기 위해서다. 내려간 예전 팩은 `--older --zip <파일>` 로 다시 올린다.
