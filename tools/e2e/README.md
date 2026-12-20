# E2E 통합 검증 (HANDOFF §7-1)

세 갈래로 나눠 검증한다. 서버는 한 번에 하나만 띄운다 — 공용 락
`/tmp/resona-test-server.lock` 을 잡은 쪽이 서버 주인이다. 락이 잡혀 있으면
새 서버를 띄우지 말고 코드/테스트 준비까지만 한다.

## 1. 저장 유지 (자동 테스트, 서버 불필요)

```bash
cd plugin && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew test \
  --tests 'gg.resona.profile.ProfilePersistenceTest' \
  --tests 'gg.resona.admin.SaveAllFuturesTest'
```

- `ProfilePersistenceTest`: 실제 SQLite 파일에 계정/캐릭터를 쓰고 연결을 닫았다가
  다시 열어(재시작) 직업·전직·특성·장비·화폐·퀘스트·인벤토리 스냅샷·계정 설정이
  복원되는지, 낡은 버전 저장이 거부되는지 확인한다.
- `SaveAllFuturesTest`: `save-all` 이 캐릭터 문서만이 아니라 계정 문서 쓰기까지
  기다린 뒤에야 완료로 보고하는지(b41fb4a) 확인한다.

## 2. 튜토리얼 → 들판 첫 메인 퀘스트

- 콘텐츠 연결(가이드 NPC = 의뢰인, 선행 조건 없음, 도달 지역 = depart 지역,
  마커 신전 = 브리타 위치, 다음 퀘스트 연결)은 `FirstMainQuestFlowTest` 가 고정한다.
- 실제 클라이언트 확인은 캐릭터를 먼저 만들어 둔 계정으로:

```bash
python3 tools/client/session.py --script tools/client/scripts/e2e_first_quest.yml --deploy-plugin
```

  실행마다 사용자명과 출력 이름을 새로 쓴다(session.py가 출력 폴더를 지운다).
  같은 사용자명으로 한 번 더 실행하면 재시작 후 퀘스트 상태 유지도 눈으로 비교할 수 있다.

## 3. 여러 명 접속 (봇)

서버가 이미 떠 있을 때만 붙는다. 봇 이름은 화이트리스트에 넣어야 한다.

```bash
cd tools/e2e && npm install mineflayer   # 최초 1회, 네트워크 필요
node tools/e2e/bots.mjs --count 5 --hold 20
```

봇은 프로토콜 클라이언트라 접속·세션 생성·이동·채팅·정상 종료만 검증한다.
캐릭터 생성과 튜토리얼 플레이는 실제 클라이언트 하네스(2번)가 맡는다.
