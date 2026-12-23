RESONA 서버 (맥용)

켜기    "서버 켜기.command" 더블클릭
끄기    열린 창에 stop 입력 후 엔터

처음 켤 때 Java와 Paper를 이 폴더에 내려받음. 맥에는 따로 설치되지 않음.

[윈도우 서버를 옮겨 올 때]
1. 윈도우 서버를 stop 으로 완전히 끄기
2. 윈도우 서버 폴더에서 아래 항목을 이 폴더로 복사 (같은 이름은 덮어쓰기)
   - world 폴더 (이름이 world 로 시작하는 폴더가 더 있으면 함께)
   - plugins 폴더 안의 Resona 폴더 (플레이어 데이터)
   - server.properties, ops.json, whitelist.json, banned-players.json, banned-ips.json
3. "서버 켜기.command" 실행
같은 서버를 윈도우와 맥에서 동시에 켜지 않기. 데이터가 서로 달라짐.

[밖에서 친구가 접속하려면]
공유기에서 TCP 25565 포트를 이 맥으로 연결(포트포워딩).
맥이 "java 연결 허용" 을 물으면 허용.

[메모리 바꾸기]
기본은 맥 메모리의 절반(2~8GB). 터미널에서 직접 지정:
RESONA_MEMORY=6 "./서버 켜기.command"
