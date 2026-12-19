# 작업 중단 시점 인계 (2026-12-19 06:3x UTC)

사용자 요청으로 모든 작업을 멈춘 시점의 상태. 이 시점 기준 `./gradlew build`와 테스트(211개 결과 파일, 실패 0), `tools/pack/build.py --strict`(경고 0, 7601 files)가 통과한다.

## 끝난 것
- 기반 모듈 전체(전투, 직업 6종, 아이템, 몹, 던전, 퀘스트, NPC, 경제, 생활, 소셜, 성장, 튜토리얼, 지역, HUD/UI, 관리자)
- 파공자·선무사 기본 직업, Paper Dialog → 자체 화면 교체, 리소스팩 HUD
- 월드: 허브, 들판, 녹슨숲, 사막, 툰드라 건축
- 다양성: 치장품 구현, 월드 깜짝 요소 구현
- 검 들기 r12(대검 앞으로 낮게, 한손검 앞으로 기울임), 자세 자동해제 버그 수정
- 몹 외형 1~3묶음 구현(클라이언트 확인은 일부)

## 진행 중이던 것 (워크플로, 같은 run ID로 resume 가능)
스크립트: `~/.claude/projects/-home-user-RPGG/<session>/workflows/scripts/`

| 워크플로 | run ID | 멈춘 단계 |
|---|---|---|
| HUD 대화창 | wf_17ea46e0-a10 | integrate → critic(최대 2) → QA |
| 직업 후속 | wf_5714e0a4-928 | qa:class-followup |
| NPC 외형 | wf_fe486c83-083 | plates/skins critic 2 끝, QA 전 |
| 월드 | wf_25994a73-579 | critic:hub, 늪·심연·종탑 검토, integrate:world |
| 디자인 가이드 | wf_3a8919bb-d56 | critic:uiux |
| 다양성 | wf_9d989d6a-1eb | fix:cosmetics(아이템을 들기만 해도 외형 해금되는 구멍), review:world, 활동, 빌드 다양성, QA |
| 마감 손질 | wf_8ca7e637-f30 | review:mobs1/3, fix:mobs2, 4묶음, ui, art, QA |
| 석상 | wf_5f374338-0f1 | 사용자 지시로 맨 마지막. 재개 전 사용자 확인 |

## 검토에서 통과 못 했고 아직 안 고친 것
- `docs/feedback/open_lasher_dancer_critic2.md` — 사슬낫 궁극기 화면 가림, 파공자 FX 약함, 채찍 쥐는 법, 시야 가리는 이펙트, Lv30-60 생존력 (수정 에이전트가 일부 진행하다 중단)
- `docs/feedback/open_vanguard_critic2.md` — 방패를 왼팔로(오프핸드 표시용 모델 `*_offhand`/`*_blade` 분리까지 진행), 초반 난이도, 삭풍 툴팁, 대검 양손 느낌, 단검 1인칭
- `docs/feedback/open_npc_skins_critic2.md` — 상인 소품 가독성, 에사 낚싯줄, 이반 옷, 후드 3명 구분, 어두운 얼굴 가독성

## 아직 시작 안 한 것
- E2E 통합 검증(새 캐릭터 튜토리얼부터, 재시작 후 저장 유지, 봇 테스트)
- 바닐라 잔여 화면(작업대류, 크리에이티브 탭, 레시피북, 발전과제), 언어 덮어쓰기
- 알려진 버그: 도발 vs 커스텀 몹 AI, `save-all`이 계정 저장을 기다리지 않음

## 운영 메모
- 이 머신(4코어, 15GB)은 클라이언트 3개를 동시에 띄우면 CPU가 포화돼 화면 확인이 몇 시간씩 실패한다. 메모리가 바닥나면 컨테이너가 재시작된다(2회 발생). 재개할 때는 동시 워크플로 수를 줄일 것.
