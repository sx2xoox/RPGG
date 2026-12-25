# 몬스터 모델 재제작 (mob_remake) — 99종 판정과 재제작 규칙

2026-12-20 판정. 사용자 지시: "진짜 제대로 만든 애들만 추려서 빼고, 나머지는 이름을 그대로 두고 그 이름에 맞게 다시 만든다."
근거 자료는 게임과 같은 방식으로 조립한 합성 미리보기(§5)다. 기존 `resourcepack/build/previews/mob_bodies/` 시트는 리그 모델만
따로 그려(목 부품·망토·화살통 없음) 판정에 쓰지 않았다.

## 1. 머리가 없어진 원인 (결론)

버그가 아니다. 사람형·짐승형 리그 대부분은 처음에 **바닐라 몸 위에 덧씌우는 껍질·부품**으로 설계됐다(§6.1–6.8 of
`mob_bodies.md`: 장비 껍질 층, 머리 슬롯 3D 모자, 바닐라 몸 위 뿔·갈기·등짐). §6.9–6.11에서 바닐라 몸을 숨기면서 몸통·다리만
리그로 다시 그리고, 머리는 원래 "바닐라 머리에 씌우던 모자/두건/투구"를 `neck` 부품으로 옮겨 붙였다. 그래서:

- 머리 부품이 실제 머리가 아니라 **모자·두건·가면**이다. 얼굴 아래·뒤통수가 비어 있거나(바닐라 머리가 채우던 자리), 몸과
  같은 색 천으로 덮여 몸통과 구분되지 않는다(`dune_ghoul`, `dune_sniper`, `rare_salt_widow` 등은 어깨 위 덩어리로만 보인다).
- 머리가 리그와 다른 파일·다른 디스플레이 엔티티라, 팩 선언·스프라이트 텍스처·크기 중 하나만 어긋나도 머리만 빠진다
  (`BodyRigs.attach`는 팩에 없는 부품을 조용히 건너뛴다). 8개 머리 모델은 PNG가 아니라 팔레트 스프라이트(`sprite:`) 텍스처라
  `build.py` 를 거치지 않은 도구에서는 머리가 통째로 안 보였다(합성 렌더러는 스프라이트도 읽도록 처리).
- 짐승형(늑대·염소·곰·개구리·멧돼지·엔더맨·거미·철골렘·팬텀·슬라임)은 바닐라 몸 비례를 그대로 본떠 "바닐라 몹 재도색"으로 읽힌다.

따라서 판정 원칙: **덧씌우기로 설계된 리그(목 부품 머리, 바닐라 머리·팔다리를 전제로 한 부품, 바닐라 실루엣 재도색)는 자동으로
REMAKE.** KEEP은 처음부터 머리까지 포함한 하나의 원본 몸으로 만들어졌고, 이름·지역에 맞는 고유 실루엣이며, 바닐라 모티브가 없는
것만 남겼다.

## 2. 집계

| 지역 | 전체 | KEEP | REMAKE |
|---|---|---|---|
| 속삭이는 들판 (fields) | 14 | 2 | 12 |
| 녹슨 숲 (rustwood) | 14 | 0 | 14 |
| 유리 사구 (dunes) | 14 | 4 | 10 |
| 침묵의 설원 (tundra) | 14 | 0 | 14 |
| 잿빛 늪 (mire) | 14 | 0 | 14 |
| 공허 심연 (deep) | 14 | 0 | 14 |
| 무너진 종탑 (belfry) + 월드 보스 | 15 | 2 | 13 |
| **합계** | **99** | **8** | **91** |

KEEP 8종: `echo_rat`, `echo_rat_white`, `prism_scorpion`, `prism_scorpion_dusk`, `prism_matriarch`, `sand_burrower`,
`bell_ember`, `bell_ember_cold`.
신규: 최종 보스 `velkar`(벨카르, `velkar_spire` 랜드마크, 콘텐츠 미작성)도 처음부터 이 규칙(§4)으로 모델을 만든다.

## 3. 판정표

열: id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향(이름·지역·공격/능력 기준). 기반 엔티티(AI·히트박스)는 그대로 두고 모델만 바꾼다.

### 3.1 속삭이는 들판 (fields)
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| echo_rat | 메아리 들쥐 | fields | normal | KEEP | 머리 포함 원본 쥐 몸, 귀 공명판으로 이름이 읽힘 | — (공격 프레임 입 벌림만 조금 키우면 좋음) |
| echo_rat_white | 흰털 메아리 들쥐 | fields | elite | KEEP | echo_rat 색 변종, 같은 원본 몸 | — |
| field_bandit | 들판 도적 | fields | normal | REMAKE | 몸통·다리 리그 + 목 부품 두건(덧씌우기), 바닐라 사람 비례 | 밀짚·삼베 누더기 망토를 두른 마른 노상강도, 얼굴 반을 가린 스카프와 낫칼을 몸에 일체로; `lunge` 돌진은 몸을 낮춘 찌르기 프레임 |
| field_bandit_archer | 들판 도적 석궁수 | fields | normal | REMAKE | 약탈자 자세를 본뜬 리그 + 따로 붙인 모자·화살통 | 등에 볏단 같은 화살통을 진 쪼그려 쏘기 석궁수, 챙 넓은 밀짚모자가 머리 상자에 붙어 있음; 공격 프레임은 한쪽 무릎 꿇고 조준 |
| breeze_hawk | 바람결 매 | fields | normal | REMAKE | 두께 0.3블록의 판 날개, 16블록에서 몸·머리가 안 읽힘 | 날개깃 끝에 구멍 뚫린 피리깃이 달린 큰 들매, 몸통·머리를 두껍게, 급강하 프레임은 날개 접고 발톱 앞으로 |
| song_boar | 노래하는 멧돼지 | fields | normal | REMAKE | 호글린 상자 몸 비례 그대로 | 목에 울림주머니가 부푼 갈대밭 멧돼지, 등에 갈대 갈기, 짧은 다리·긴 주둥이; `gore_rush` 돌진은 머리 숙이고 엄니 앞으로 |
| reed_wisp | 갈대피리 도깨비불 | fields | normal | REMAKE | 두께 0.1블록 판, 옆에서 보면 선 하나 | 갈대 줄기를 엮은 새장 안에 번개빛 씨앗이 떠 있는 입체 도깨비불, 피리 구멍 뚫린 갈대 팔 2개; 시전 프레임은 갈대가 펼쳐짐 |
| scarecrow_sentinel | 허수아비 파수꾼 | fields | normal | REMAKE | 몸통 리그 + 목 부품 모자머리(덧씌우기) | 십자 말뚝에 묶인 채 걷는 허수아비, 자루 머리에 바늘땀 얼굴·까마귀 깃, 팔 대신 갈퀴; `straw_burst`는 몸에서 짚이 터지는 프레임 |
| bandit_captain | 들판 도적 두목 | fields | elite | REMAKE | 목 부품 머리 + 바닐라 사람 비례 | 덩치 큰 도적 두목, 훔친 기사 흉갑을 거꾸로 입고 호루라기를 목에 건 모습; `whistle` 소환은 호루라기 부는 프레임 |
| old_ram | 금간뿔 숫양 | fields | elite | REMAKE | 염소 실루엣 + 따로 붙인 뿔·양털(목 부품) | 한쪽 뿔에 금이 간 거대한 들판 숫양, 뿔을 몸 모델에 포함, 어깨 혹·굵은 목; `horn_charge`·`stomp` 프레임 |
| bandit_king_bran | 도적왕 브란 | fields | boss | REMAKE | 목 부품 머리 + 덧씌운 깃발 | 수레바퀴 방패와 깃발창을 든 도적왕, 털망토·금관 대신 녹슨 투구; 보스답게 실루엣 키 3블록+ |
| bandit_duelist | 외팔 결투꾼 | fields | elite | REMAKE | 이름은 외팔인데 팔 둘, 목 부품 머리 | 오른팔만 있는 결투꾼(왼소매 묶음), 긴 레이피어와 결투 망토; `lunge` 찌르기 프레임 |
| rare_reed_king | 갈대숲 영감 | fields | champion | REMAKE | 호글린 몸 + 떨어진 흰 머리 | 갈대로 몸이 짜인 늙은 숲 정령, 이끼 수염·피리 갈대 왕관, 네 발 대신 뿌리 다리; `reed_stomp` 내려찍기 |
| song_boar_gilded | 금빛 갈기 멧돼지 | fields | elite | REMAKE | song_boar 와 같은 호글린 몸 | 새 song_boar 몸의 금빛 갈기 변종 |

### 3.2 녹슨 숲 (rustwood)
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| rust_golem | 녹슨 골렘 | rustwood | normal | REMAKE | 철골렘 비례, 머리 구분 없음 | 쓰러진 제재소 기계가 일어선 몸: 보일러 몸통, 톱날 한쪽 팔, 피스톤 다리, 굴뚝 머리에 용광 눈 |
| cog_spider | 톱니 거미 | rustwood | normal | REMAKE | 바닐라 거미 몸 + 등 톱니 | 다리 6개가 크랭크 축으로 이어진 태엽 거미, 몸통이 톱니 원판, 앞다리가 집게; `pounce` 도약 프레임 |
| rust_ooze | 녹물 점액 | rustwood | normal | REMAKE | 바닐라 슬라임 정육면체 | 정육면체가 아닌 흘러내리는 물방울 형태의 녹물 덩어리, 속에 못·나사·톱니가 떠 있음, 바닥에 녹물 웅덩이 |
| rusted_logger | 녹슨 벌목꾼 | rustwood | normal | REMAKE | 몸통 리그 + 목 부품 머리 | 녹이 피부에 번진 벌목꾼, 방독 가면과 등에 멘 녹슨 톱, 한쪽 팔이 쇠로 변함 |
| clockwork_beetle | 태엽 딱정벌레 | rustwood | normal | REMAKE | 납작한 상자, 다리·머리가 거의 안 보임 | 돔형 구리 등딱지가 열리는 태엽 풍뎅이, 큰 태엽 열쇠·더듬이·뚜렷한 머리; 공격(박치기) 프레임 추가 |
| cog_hound | 벌목장 들개 | rustwood | normal | REMAKE | 늑대 실루엣 | 늑대가 아닌 태엽 사냥개: 갈비뼈 자리에 톱니가 보이는 골격, 피스톤 다리, 덫 턱; `bite_rush` |
| rust_sentry | 망루지기 | rustwood | normal | REMAKE | 스켈레톤 궁수 자세 + 목 부품 투구 | 망루 지붕을 투구처럼 쓴 녹슨 감시병, 등에 깃대, 장궁 사수 |
| scrap_colossus | 고철 거인 | rustwood | elite | REMAKE | 철골렘 비례 | 고철 더미가 엉겨 붙은 비대칭 거인, 한쪽 팔이 수레바퀴 망치; `ground_smash`·`scrap_quake` |
| logger_foreman | 벌목 조장 | rustwood | elite | REMAKE | 목 부품 머리 | 안전모 등을 단 덩치 큰 조장, 양손 벌목 도끼; `felling_swing` 회전베기, `timber_rush` |
| cog_queen_clocara | 톱니 여왕 클로카라 | rustwood | boss | REMAKE | 거미 몸 + 등의 새장 | 시계탑 문자판이 몸통인 거대 태엽 여왕, 낫 다리 8개, 머리 대신 진자 달린 왕관 |
| cog_hound_soot | 검댕 들개 | rustwood | elite | REMAKE | 늑대 실루엣 | 새 cog_hound 몸의 검댕 변종 |
| rust_ooze_verdigris | 푸른녹 점액 | rustwood | elite | REMAKE | 슬라임 정육면체 | 새 rust_ooze 몸의 청록 변종 |
| logger_veteran | 스무 해 벌목꾼 | rustwood | elite | REMAKE | 목 부품 머리 | 새 rusted_logger 몸 기반, 쇠팔이 더 많이 번지고 흉터 |
| rare_saw_mother | 톱날 어미 | rustwood | champion | REMAKE | 거미 몸 | 등에 새끼 톱니벌레를 업은 원형 톱날 어미, 톱날 다리; `call_brood`·`saw_leap` |

### 3.3 유리 사구 (dunes)
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| prism_scorpion | 프리즘 전갈 | dunes | normal | KEEP | 원본 전갈 실루엣, 등 수정, 꼬리·집게 완결 | — |
| glass_wraith | 유리 망령 | dunes | normal | REMAKE | 깊이 0.6블록 판 몸, 머리가 평면 액자 | 깨진 유리병 몸에 모래가 소용돌이치는 입체 망령, 거울 조각 얼굴, 유리 손톱 |
| dune_ghoul | 모래 망자 | dunes | normal | REMAKE | 몸통 리그 + 두건(목 부품), 머리가 어깨와 같은 천 덩어리 | 붕대 미라가 아닌 모래에 반쯤 굳은 순례자 시신, 앞으로 꺾인 목, 유리화된 갈비뼈 |
| sand_breeze | 웃는 회오리 | dunes | normal | REMAKE | 바닐라 브리즈 모티브 | 모래 회오리 위에 웃는 도자기 가면이 떠 있는 정령, 고리 3개 대신 비대칭 모래띠 |
| glass_jackal | 가시털 자칼 | dunes | normal | REMAKE | 늑대 실루엣 | 긴 귀·마른 다리의 사막 자칼, 등에 유리 가시 갈기, 길게 늘어진 꼬리 |
| dune_sniper | 사구 매복꾼 | dunes | normal | REMAKE | 스켈레톤 궁수 자세 + 목 부품 두건 | 모래색 천을 덮어쓴 엎드려 쏘는 매복꾼, 고글, 긴 유리 장궁; `triple_shot` |
| sand_burrower | 모래벌레 | dunes | normal | KEEP | 원본 체절 벌레, 원형 이빨 입 | — |
| prism_matriarch | 프리즘 전갈 여왕 | dunes | elite | KEEP | 원본 전갈, 큰 수정 왕관 | — |
| wraith_lord | 유리 망령 군주 | dunes | elite | REMAKE | glass_wraith 판 몸 + 떠 있는 파편 | 새 glass_wraith 몸을 크게, 스테인드글라스 망토와 파편 왕관; `shard_beam` |
| mirror_queen_isera | 거울 여왕 이세라 | dunes | boss | REMAKE | 목 부품 머리 + 사람형 리그 | 몸이 거울 조각 드레스로 된 여왕, 얼굴은 금 가면 하나로 리그에 포함, 등 뒤 거울 후광 |
| glass_jackal_spotted | 점박이 자칼 | dunes | elite | REMAKE | 늑대 실루엣 | 새 glass_jackal 몸의 점박이 변종 |
| prism_scorpion_dusk | 노을 전갈 | dunes | elite | KEEP | prism_scorpion 색 변종 | — |
| dune_ghoul_waterbearer | 물지게 망자 | dunes | elite | REMAKE | 목 부품 두건 + 덧붙인 물지게 | 새 dune_ghoul 몸에 물지게를 일체로 |
| rare_salt_widow | 소금 과부 | dunes | champion | REMAKE | 몸통 리그 + 베일(목 부품) | 소금 결정으로 굳어가는 상복 차림 과부, 결정 베일, 바닥까지 끌리는 소금 치마; `salt_spray`·`widow_rush` |

### 3.4 침묵의 설원 (tundra)
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| frost_wolf | 서리 늑대 | tundra | normal | REMAKE | 바닐라 늑대 비례 | 늑대라도 바닐라와 다른 비례: 어깨가 높고 등에 고드름 갈기, 숨이 얼어붙은 주둥이; `frost_bite` |
| hushed_knight | 무음 기사 | tundra | normal | REMAKE | 목 부품 투구 | 입을 꿰맨 투구가 몸과 이어진 기사, 서리 낀 갑주와 긴 검 |
| snow_stalker | 뒷걸음 곰 | tundra | normal | REMAKE | 북극곰 실루엣 + 덧붙인 부품 | 뒷걸음질하는 거대한 설원 짐승: 길쭉한 앞팔, 등에 눈더미, 두개골 가면 같은 얼굴; `maul` |
| frozen_chorister | 얼어붙은 오라클원 | tundra | normal | REMAKE | 목 부품 머리 | 노래하다 언 성가대원, 입에서 얼음 고드름이 자라고 악보가 몸에 얼어붙음 |
| frosthorn_goat | 고드름뿔 산양 | tundra | normal | REMAKE | 염소 실루엣 + 따로 붙인 뿔 | 고드름 뿔이 몸 모델에 포함된 산양, 긴 털 치마; `horn_slam` |
| rime_wing | 눈보라 망령 | tundra | normal | REMAKE | 판 날개, 몸이 안 읽힘 | 서리 깃털 망토를 펼친 새 형태 망령, 입체 몸통·두개골 부리 |
| frostbitten_pilgrim | 동상 입은 순례자 | tundra | normal | REMAKE | 목 부품 두건 | 지팡이에 기댄 굽은 순례자, 얼어붙은 두건이 머리와 일체 |
| hushed_captain | 무음 기사 단장 | tundra | elite | REMAKE | 목 부품 투구 | 새 hushed_knight 몸을 키우고 망토·깃 장식 |
| pack_alpha | 서리 늑대 우두머리 | tundra | elite | REMAKE | 늑대 실루엣 + 목 부품 | 새 frost_wolf 몸을 크게, 얼음 목걸이·상처; `call_pack`·`frost_pounce` |
| silent_king_orvin | 무음 기사왕 오르빈 | tundra | boss | REMAKE | 목 부품 투구·왕관 | 얼음 왕좌 조각을 등에 진 기사왕, 투구·왕관이 몸에 포함, 키 4블록+ |
| frost_wolf_black | 검은 서리 늑대 | tundra | elite | REMAKE | 늑대 실루엣 | 새 frost_wolf 몸의 검은 변종 |
| frosthorn_goat_screamer | 비명 산양 | tundra | elite | REMAKE | 염소 실루엣 | 새 frosthorn_goat 몸, 크게 벌린 입 |
| snow_stalker_elder | 늙은 뒷걸음 곰 | tundra | elite | REMAKE | 북극곰 실루엣 | 새 snow_stalker 몸의 늙은 변종 |
| rare_old_horn | 외뿔 노인 | tundra | champion | REMAKE | 염소 몸 + 덧붙인 깃발 | 외뿔 산양을 탄 노인이 아닌 하나의 몸: 외뿔 달린 늙은 산양 정령, 깃발을 뿔에 묶음; `avalanche_butt` |

### 3.5 잿빛 늪 (mire)
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| ash_bogkeeper | 재 늪지기 | mire | normal | REMAKE | 드라운드 비례 + 목 부품 | 재가 엉긴 늪지기, 갈고리 장대와 진흙 장화, 불씨가 새는 가면 |
| plague_toad | 역병 두꺼비 | mire | normal | REMAKE | 바닐라 개구리 비례 | 등에 고름 주머니가 부푼 납작한 두꺼비, 굵은 앞발; `bile_pool` 프레임 |
| ember_ooze | 기름 점액 | mire | normal | REMAKE | 마그마큐브 정육면체 | 끓는 타르 웅덩이에서 솟는 덩어리, 불붙은 거품 |
| mire_witch | 오두막 마녀 | mire | normal | REMAKE | 목 부품 머리 | 등에 오두막 지붕을 진 꼽추 마녀, 국자, 바구니 |
| ash_bellringer | 재투성이 종지기 | mire | normal | REMAKE | 목 부품 머리 | 머리 위에 작은 종을 매단 굽은 종지기, 망치; `toll_slam` |
| ash_crow | 검댕 까마귀 | mire | normal | REMAKE | 앵무새 비례 | 날개가 재로 부스러지는 큰 까마귀, 긴 부리·붉은 눈 |
| bog_leech | 말거머리 | mire | normal | REMAKE | 납작한 띠 | 체절이 부푼 입체 거머리, 빨판 입, 몸 위로 솟는 꿈틀 프레임 |
| toad_mother | 역병 두꺼비 어미 | mire | elite | REMAKE | 개구리 비례 | 등에 알 주머니를 업은 거대 두꺼비; `spawn_brood`·`belly_flop` |
| mire_hunter | 늪지기 사냥꾼 | mire | elite | REMAKE | 목 부품 머리 | 작살과 그물을 든 늪 사냥꾼, 갈대 위장; `ambush`·`harpoon_volley` |
| bog_matron_hessa | 늪지기 대모 헤사 | mire | boss | REMAKE | 목 부품 머리 + 덧붙인 등짐 | 오두막을 통째로 업은 거대한 대모, 머리 위 굴뚝 모자가 몸에 포함 |
| plague_toad_pale | 흰배 두꺼비 | mire | elite | REMAKE | 개구리 비례 | 새 plague_toad 몸의 흰배 변종 |
| ash_crow_scarlet | 홍관 까마귀 | mire | elite | REMAKE | 앵무새 비례 | 새 ash_crow 몸에 붉은 관 |
| ember_ooze_swollen | 부푼 기름 점액 | mire | elite | REMAKE | 마그마큐브 정육면체 | 새 ember_ooze 몸을 크게 부풀린 변종 |
| rare_toad_king | 늪 두꺼비 영감 | mire | champion | REMAKE | 개구리 비례 | 수련 왕관을 쓰고 이끼 수염이 난 늙은 두꺼비 왕; `great_bile` |

### 3.6 공허 심연 (deep)
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| hollow_tendril | 공허 촉수 | deep | normal | REMAKE | 엔더맨 실루엣 | 바닥 균열에서 솟는 촉수 다발, 끝에 눈 하나; 이동은 기어감; `lash` |
| abyss_priest | 심연 사제 | deep | normal | REMAKE | 목 부품 머리 | 얼굴 대신 빈 구멍 원판을 쓴 사제, 띄워 든 등불 |
| hollow_crawler | 벽거미 | deep | normal | REMAKE | 거미 실루엣 | 납작하게 벽에 붙는 지네형 생물, 다리 여러 쌍·긴 촉각 |
| null_ooze | 돌 삼키는 점액 | deep | normal | REMAKE | 슬라임 정육면체 | 삼킨 돌덩이가 비치는 불규칙한 검은 점액, 표면 균열 |
| entranced_miner | 홀린 광부 | deep | normal | REMAKE | 목 부품 머리 | 머리에서 자수정이 자라는 광부, 축 늘어진 팔과 곡괭이 |
| hollow_boar | 벼랑 멧돼지 | deep | normal | REMAKE | 조글린 상자 비례 | 등에 자수정이 자라는 장님 동굴 멧돼지, 긴 엄니; `abyss_gore` |
| abyss_archer | 갱도 궁수 | deep | normal | REMAKE | 스켈레톤 자세 + 목 부품 | 갱도 지지목을 엮은 활을 든 해골 광부 궁수, 헬멧 등 |
| abyss_hierarch | 심연 대사제 | deep | elite | REMAKE | 목 부품 머리 | 키 큰 원통 관을 쓴 대사제, 공허 원판 2개; `void_lance` |
| tendril_mass | 공허 촉수 군체 | deep | elite | REMAKE | 엔더맨 여럿 붙인 모양 | 촉수가 엉긴 둥근 군체, 눈 여러 개 |
| devourer_amur | 구덩이 주인 아무르 | deep | boss | REMAKE | 납작한 상자 입 | 땅에서 반쯤 솟은 거대 구덩이 입 생물, 이빨 고리 여러 겹, 등의 수정 |
| null_ooze_clear | 맑은 점액 | deep | elite | REMAKE | 슬라임 정육면체 | 새 null_ooze 몸의 투명 변종 |
| hollow_boar_pale | 흰 벼랑 멧돼지 | deep | elite | REMAKE | 조글린 비례 | 새 hollow_boar 몸의 흰 변종 |
| miner_foreman_lost | 길 잃은 십장 | deep | elite | REMAKE | 목 부품 머리 | 새 entranced_miner 몸, 십장 완장과 끊긴 밧줄 |
| rare_lamp_eater | 등불 먹는 것 | deep | champion | REMAKE | 엔더맨 실루엣 | 배가 등불로 빛나는 긴 목 생물, 입이 몸통 전체; `snuff` |

### 3.7 무너진 종탑 (belfry) + 월드 보스
| id | 이름 | 지역 | 등급 | 판정 | 이유 | 재제작 방향 |
|---|---|---|---|---|---|---|
| hush_zealot | 침묵교단 광신도 | belfry | normal | REMAKE | 목 부품 머리 | 입을 꿰맨 가면과 긴 로브가 한 몸인 광신도, 도끼; `zeal` |
| hush_cantor | 교단 독창자 | belfry | normal | REMAKE | 목 부품 머리 | 종 모양 두건, 입 대신 금속 울림판; `hymn_of_hush` |
| bell_ember | 식지 않은 종 조각 | belfry | normal | KEEP | 원본 종 생물, 얼굴·떠 있는 손 완결 | — |
| hush_executioner | 망나니 | belfry | normal | REMAKE | 목 부품 두건 | 뾰족 두건이 몸과 이어진 망나니, 큰 칼; `verdict` 내려찍기 |
| belfry_gargoyle | 종탑 가고일 | belfry | normal | REMAKE | 팬텀 판 날개 | 석상 가고일: 웅크린 돌 몸·뿔·박쥐 날개, 입체 몸통 |
| hush_crossbowman | 종탑 석궁병 | belfry | normal | REMAKE | 약탈자 자세 + 붙인 모자 | 종루 들보 위에서 쏘는 교단 석궁병, 종 문양 투구 일체; `bolt_rain` |
| hush_echo | 떠도는 유언 | belfry | normal | REMAKE | 두께 0.2 판 | 입체 유령: 종 추가 심장처럼 매달린 흐릿한 인형 |
| hush_vanguard | 변절 기사 | belfry | elite | REMAKE | 목 부품 투구 | 종 투구 기사, 깨진 맹세 방패; `vanguard_charge` |
| grand_cantor | 오라클장 | belfry | elite | REMAKE | 목 부품 머리 | 파이프오르간 등짐을 진 성가장; `silent_aria` |
| archbishop_serban | 대주교 세르반 | belfry | boss | REMAKE | 목 부품 머리 + 덧붙인 장미창 | 주교관과 긴 망토가 몸에 포함된 대주교, 키 4블록+ |
| bell_ember_cold | 식은 종 조각 | belfry | elite | KEEP | bell_ember 색 변종 | — |
| belfry_gargoyle_moss | 이끼 가고일 | belfry | elite | REMAKE | 팬텀 판 날개 | 새 belfry_gargoyle 몸의 이끼 변종 |
| zealot_flagellant | 채찍 고행자 | belfry | elite | REMAKE | 목 부품 머리 | 웃통 벗은 등에 상처, 가시 채찍 |
| rare_bell_thief | 종 도둑 무쉬 | belfry | champion | REMAKE | 목 부품 머리 | 훔친 종을 등에 매달고 다니는 날쌘 도둑, 종 추를 던짐; `clapper_throw` |
| herald_of_silence | 적막의 전령 | world_boss | world_boss | REMAKE | 철골렘 비례의 거구 | 종탑 하나가 걸어다니는 형태: 종루 머리 안 공허의 눈, 성벽 팔, 키 8블록 |

## 4. 재제작 기술 규칙

### 4.1 원칙 (필수)
- **재제작 몹은 하나의 완결된 독립 모델이다: 머리·몸·팔다리·무기 전부. 어떤 바닐라 부분(바닐라 몸, 바닐라 머리, 바닐라 손 장비,
  바닐라 비례)에도 기대지 않는다.** 바닐라 몹을 본뜬 실루엣·비례도 금지.
- **머리는 리그 모델 안에 그린다.** 머리를 `neck` 부품·별도 모델로 붙이지 않는다(덧씌우기 구조가 머리 누락의 원인, §1).
  얼굴은 앞(−Z) 면에서 16블록 거리에도 눈·입이 읽혀야 한다.
- 무기·등짐·망토도 리그 프레임에 베이킹한다(`mob_bodies_weapons.py` 의 `place` 방식). 별도 부품은 회전 장식(`spin` 고리·파편)이나
  보스의 떠 있는 위성처럼 몸과 따로 움직여야 하는 것만.
- 기반 엔티티(`entity:`)는 AI·히트박스용으로 그대로 둔다(`hide_base: true`). 모델 크기는 히트박스와 크게 어긋나지 않게
  (발 y=0, 키 ≈ 히트박스 키 ±25%).

### 4.2 모델 형식
- 모델 공간: 발 y=0, 앞 = −Z, x 중심 8, 16단위 = 1블록, 좌표 −16..32(3블록 정육면체). 더 큰 몹은 부품 `scale` 또는 `scale:` 속성으로 키운다.
- 요소 회전: 요소당 한 축(x/y/z), 각도는 −45, −22.5, 0, 22.5, 45 만. 더 큰 각도(팔 90°·135°)는 상자 좌표를 직접 돌려 만든 뒤 남은 각만
  회전으로 준다(`mob_bodies_custom.py` 의 포즈 처리). `rescale` 쓰지 않음.
- 요소 수: 프레임당 120개 이하 권장(현재 최대 154). 모든 면에 `tintindex: 0`(피격 붉은 틴트), 아이템 선언에 `custom_model_data` 틴트.
- 텍스처: 몸 하나에 아틀라스 하나(프레임 공유). 반투명은 점액류 껍질처럼 필요한 곳만(알파 <255는 반투명 렌더).

### 4.3 프레임 · 스키마
- 이름: `mob_body/<id>_rig`(정지), `_rig_a`/`_rig_b`(걷기 교대), `_rig_atk`(공격·시전 겸용). 비행형은 `_up`/`_down`, 시전 전용 자세가
  필요하면 `_atk` 를 시전 자세로(능력 시전 내내 보임). 큰 몸은 걷기 3장(a/정지/b)까지.
- 피격: 리그 공통 10틱 붉은 틴트(`hurt: tint`, 별도 프레임 불필요). 사망: `death: topple`(기본) 또는 `fade`(유령·점액).
- `body:` 예:
  ```yaml
  body:
    hide_base: true
    shadow: 0.5
    parts:
      - {model: mob_body/<id>_rig, at: [0, 0.5, 0], scale: 1, walk: [mob_body/<id>_rig_a, mob_body/<id>_rig_b], attack: mob_body/<id>_rig_atk}
  ```
  `at` 높이는 모델 중심 높이 = 0.5 × scale(발이 땅에), 값은 몹 `scale:` 1 기준(런타임에 곱해짐). `neck:` 은 새 모델에서 쓰지 않는다.
- 변종(색·강화)은 기본 몹의 새 생성기에서 팔레트만 바꿔 같은 형태로 뽑는다.
- 원거리 바닐라 기반 4종(`rust_sentry`·`dune_sniper`·`field_bandit_archer`·`hush_crossbowman`)은 `main_hand: {material: bow|crossbow}` 를
  유지한다(보이지 않는 `mob/hidden` 모델, AI용). 활·석궁은 리그에 그린다.

### 4.4 생성기 · 검사
- 새 생성기 파일(배치별 예: `tools/pack/art/mob_remake_<region>.py`), `mob_bodies_common.Body` + `write_bodies` 사용, 선언은
  `resourcepack/items/mob_remake_<region>.yml`. 기존 모델 id를 덮어쓸 때는 예전 생성기·선언에서 해당 id를 제거해 중복 선언이 없게.
- 합성 미리보기: `python3 tools/pack/preview_mobs.py` (지역별 시트) / `python3 tools/pack/preview_mobs.py --cell 420 <id> ...`
  (확대). 출력 `resourcepack/build/previews/mob_triage/`. 게임과 같은 배치 수식(`BodyMath.transform`)으로 모든 부품을 그리고,
  팩에 선언이 없는 부품은 빨간 글씨(게임에서 빠짐)로 표시한다. 회색 실루엣이 2블록 플레이어.
- 팩: `python3 tools/pack/build.py --strict` 경고 0.
- 감사: `python3 tools/pack/audit_mob_bodies.py` (99종 기반 숨김·모델 존재·걷기/공격 프레임·숨긴 기반 장비 0).
- 테스트: `MobBodyContentTest`(`plugin/src/test/java/gg/resona/mob/MobBodyContentTest.java`) — `bodyModelsAndShellsAreInThePack`,
  `everyMobIsAFullyCustomRig`, `hiddenBasesShowNoVanillaItem`. 새 모델에 공격 프레임이 생기면 `noAttackPose` 예외 목록(점액·딱정벌레·유언)
  과 감사 도구의 `NO_ATTACK_OK` 에서 빼서 강제한다.
- 판정 기준(완료 조건): 합성 시트에서 3/4·옆·정면 모두 머리가 몸과 구분되어 보이고, 공격 프레임이 동작을 읽히게 하며, 플레이어 옆에서
  크기가 등급(normal < elite < champion < boss)에 맞을 것. 이후 실제 클라이언트 촬영으로 확인.

## 5. 배치 (지역별 4개)

| 배치 | 범위 | 수 | 비고 |
|---|---|---|---|
| 1 | 들판 12 + 녹슨 숲 14 | 26 | 사람형 도적·벌목꾼 공통 골격을 먼저 만들어 이후 배치가 재사용(머리 포함 사람 몸 템플릿) |
| 2 | 유리 사구 10 + 침묵의 설원 14 | 24 | 네발 짐승(자칼·늑대·산양·곰) 공통 비바닐라 비례 템플릿 |
| 3 | 잿빛 늪 14 + 공허 심연 14 | 28 | 점액 3계열 형태 통일(정육면체 금지), 두꺼비·촉수 |
| 4 | 무너진 종탑 13(월드 보스 포함) + 최종 보스 `velkar` | 14 | 보스급 대형 모델 비중이 커서 수는 적게 |

배치마다 사람형 공통 템플릿을 공유하되, 같은 지역 안에서 실루엣이 겹치지 않게(`mob_bodies.md` §3.3 등급 구분) 한다.

## 6. 진행 — 배치 1 (들판 + 녹슨 숲, 26종 완료)

생성기: `tools/pack/art/mob_remake_fields.py`, `tools/pack/art/mob_remake_rustwood.py` (공통 도구 `mob_remake_kit_fr.py`:
변환 스택·관절 다리/팔·원판·거미 다리·재질 칠하기·자동 축소). 단독 실행 후 결과를 커밋한다(빌드에 연결되지 않음).
`python3 tools/pack/art/mob_remake_fields.py [--only id] [--no-content]` 는 모델·텍스처·선언(`resourcepack/items/mob_remake_*.yml`)을
쓰고 콘텐츠 YAML 의 `body:` 블록을 새 부품 하나(`mob_body/<id>_body`, 프레임 `_a`/`_b`/`_atk`)로 바꾼다.

- 이름: 옛 `mob_body/<id>_rig`·머리·망토 모델과 겹치지 않게 `<id>_body*` 를 썼다. 옛 모델(`mob_bodies_custom.yml` 등)은 더 이상
  참조되지 않지만 다른 배치와의 충돌을 피하려고 이번에는 지우지 않았다(정리 대상).
- 감사 `NO_ATTACK_OK`·테스트 `noAttackPose` 예외 목록은 다른 지역과 공유되어 손대지 않았다(새 모델은 모두 공격 프레임이 있어 예외가 필요 없다).
- 미리보기(최종): `resourcepack/build/previews/mob_remake/fields_{1,2,3}.png`, `fields_zoom.png`, `rustwood_{1,2,3}.png`,
  `rustwood_zoom.png` (합성 시트 = 게임 배치 그대로, zoom = 프레임별 확대).

### 6.1 속삭이는 들판

| id | 설계 한 줄 | 미리보기 |
|---|---|---|
| field_bandit | 삼베 두건·붉은 복면, 짚 도롱이 망토, 낫 한 자루, 공격은 낮은 찌르기 돌진 | fields_1 |
| field_bandit_archer | 챙 넓은 밀짚모자, 짚단 화살통, 석궁을 든 채 걷고 공격은 한쪽 무릎 꿇고 조준 | fields_1 |
| breeze_hawk | 피리관 깃이 꽂힌 넓은 날개, 날갯짓 위/아래 프레임, 공격은 급강하 | fields_1 |
| song_boar | 갈대 갈기, 피리 엄니, 부풀어 오르는 목주머니, 공격은 머리 숙여 들이받기 | fields_1 |
| reed_wisp | 휘어진 갈대 새장 안의 빛나는 번개 씨앗 얼굴, 피리 팔, 떠다니며 흔들림 | fields_1 |
| scarecrow_sentinel | 말뚝 몸통·가로대 팔·갈퀴 손, 단추 눈 자루 머리, 어깨에 까마귀, 공격은 가로대 비틀기와 짚 터짐 | fields_2 |
| bandit_captain | 뒤집어 입은 흉갑, 털 망토, 안대, 깃털 삼각모, 팔치온, 공격은 호루라기 지휘+베기 | fields_2 |
| old_ram | 곱슬 양털, 나선 뿔(왼쪽은 금 간 뿔에 금방울), 공격은 머리 박치기 | fields_2 |
| bandit_king_bran (보스) | 짐꾼 체구에 교차 멜빵·금 버클, 등에 깃발 창, 녹슨 투구의 빛나는 눈, 수레바퀴 방패·식칼 | fields_2 |
| bandit_duelist | 한 팔(묶은 소매), 반쪽 망토, 흉터, 납작 모자, 레이피어 자세→깊은 찌르기 | fields_3 |
| song_boar_gilded | song_boar 형태에 금빛 털·금 장식 | fields_2 |
| rare_reed_king | 나무 주둥이, 이끼 수염, 피리 갈대 왕관, 청록 눈, 보라 매듭 엄니 | fields_3 |

### 6.2 녹슨 숲

| id | 설계 한 줄 | 미리보기 |
|---|---|---|
| rust_golem | 녹슨 판금 덩어리 몸, 리벳·구리 띠, 무거운 주먹 내려찍기 | rustwood_1 |
| cog_spider | 톱니 원판 몸통, 수평 대퇴·수직 경골 다리 8개, 집게 공격 | rustwood_1 |
| rust_ooze | 반투명 녹물 방울 껍질 속 떠다니는 못·톱니, 너트 눈, 찌그러짐+사라짐 죽음 | rustwood_1 |
| rusted_logger | 방독면(호박색 렌즈 발광), 체크 셔츠, 등에 톱 멍에, 쇠 의수, 손도끼 내려찍기 | rustwood_1 |
| clockwork_beetle | 놋쇠 딱정벌레, 공격 시 날개집 열림, 등의 태엽 열쇠가 따로 회전 | rustwood_1 |
| cog_hound | 해골 골격에 덫 턱, 갈비 고리, 빛나는 톱니 심장, 쇠사슬 꼬리 | rustwood_1 |
| rust_sentry | 망루 지붕 투구와 깃대·깃발, 장궁을 당기는 공격 자세 | rustwood_2 |
| scrap_colossus | 외눈 고철 거인, 바퀴 망치와 집게손, 굴뚝, 금 제조판 | rustwood_2 |
| logger_foreman | 등불 안전모, 수염, 앞치마와 장부, 벌목 도끼 머리 위 내려찍기 | rustwood_2 |
| cog_queen_clocara (보스) | 시계판 얼굴(등불 눈·빛나는 바늘), 첨탑 왕관, 진자, 낫 앞다리, 등 톱니 회전 | rustwood_2 |
| cog_hound_soot | cog_hound 형태에 검댕 색과 주황 불씨 | rustwood_2 |
| rust_ooze_verdigris | rust_ooze 형태에 푸른 녹 색 | rustwood_2 |
| logger_veteran | rusted_logger 형태에 양팔 쇠 의수·다리 쇠붙이, 흉터, 금 배지 | rustwood_3 |
| rare_saw_mother | 톱날 원판 몸통, 세 눈 머리, 요람에 매달린 새끼들(보라 탯줄), 톱판 다리 | rustwood_3 |

남은 다듬기: 갈대 왕의 뿌리 다리(지금은 나무색 발굽), 수레바퀴·바퀴 망치 바퀴살 일부 회전이 근사치로 맞춰짐(생성기가 목록 출력),
실제 클라이언트 촬영 확인.

## 6. 진행 — 배치 2 (유리 사구 · 침묵의 설원) 완료

- 생성기: `tools/pack/art/mob_remake_dunes.py`, `tools/pack/art/mob_remake_tundra.py`, 공용 도구 `tools/pack/art/mob_remake_kit_dt.py`
  (`Rig` 자세 리그 · 페인터 · `biped` 사람형 템플릿 · `chain` 다리 · `apply_content` 로 콘텐츠 `body:` 블록 재작성).
  선언 `resourcepack/items/mob_remake_dunes.yml` / `mob_remake_tundra.yml`. 모델 id `mob_body/<id>_rm`(+`_a`·`_b`·`_atk`, 비행은 `_down`).
- 재생성: `python3 tools/pack/art/mob_remake_<dunes|tundra>.py [--no-preview] [--content]` — 모델·텍스처·선언과 프레임 시트를 쓰고,
  `--content` 를 주면 `03_dunes.yml`·`04_tundra.yml`·`09_variants.yml`·`10_rares.yml` 의 해당 몹 `body:` 만 바꾼다(목/머리 부품 제거, 머리는 리그에 포함).
- 예전 `*_rig`·목 부품 모델은 다른 생성기 소유라 지우지 않고 사용만 중단했다(이후 정리 대상).
- 미리보기: 합성 시트 `resourcepack/build/previews/mob_remake/dunes_sheet.png`, `tundra_sheet.png`(플레이어 실루엣 옆 3/4·옆·정면·공격),
  프레임 시트 `dunes_frames.png`, `tundra_frames.png`(모든 프레임).

### 6.1 유리 사구
| 몹 | 설계 요지 | 프레임 |
|---|---|---|
| glass_jackal | 마른 사막 자칼, 큰 귀·긴 주둥이, 등줄기 프리즘 유리 가시 능선, 모래색 털에 검은 등 | 4박 걷기 a/main/b/main, 덮치기 |
| glass_jackal_spotted | 같은 형태, 점박이 털 · 금빛 가시 | 동일 |
| dune_ghoul | 모래에 반쯤 굳은 굶주린 망자, 해진 아마포 수의·소금 껍질, 앞으로 숙인 목과 뻗은 손 | 걷기 a/b, 할퀴기 |
| dune_ghoul_waterbearer | 같은 망자가 어깨 멍에에 물통 두 개를 진 모습(팔을 멍에에 걸침) | 걷기 a/b, 멍에 휘두르기 |
| dune_sniper | 터번·가리개의 사막 저격수, 등에 화살통, 유리 활 | 걷기, 시위 당기기 |
| sand_breeze | 사기(도자기) 웃는 가면 얼굴의 모래 회오리 정령, 아래로 좁아지는 모래 띠 몸통, 주위를 도는 모래 띠 | 부유 흔들림, 팔 벌린 시전 |
| glass_wraith | 유리 몸 속에 폭풍이 갇힌 망령, 서리 낀 반투명 껍질, 꼬리처럼 흩어지는 하반신 | 부유, 손 뻗기, 사라지는 죽음 |
| wraith_lord | 망령의 큰 판, 프리즘 왕관·망토판, 주위를 도는 유리병 궤도(회전 부품) | 부유, 시전, 사라지는 죽음 |
| rare_salt_widow | 검은 상복이 소금으로 굳어 가는 과부, 결정 레이스 베일·창백한 얼굴, 소금 껍질 오른 긴 치마, 보랏빛 상장 브로치, 시든 소금 꽃다발 | 미끄러지는 걷기, 할퀴며 돌진 |
| mirror_queen_isera | 거울 조각 후광을 진 사구의 여왕(보스), 계단식 유리 드레스, 거울 홀(지팡이) | 4박 걷기, 홀 치켜든 시전 |

### 6.2 침묵의 설원
| 몹 | 설계 요지 | 프레임 |
|---|---|---|
| frost_wolf | 서리 늑대, 등에 고드름 능선, 서리 낀 주둥이·꼬리 | 4박 걷기, 도약 물기 |
| frost_wolf_black | 같은 형태의 검은 털 · 금빛 눈 | 동일 |
| pack_alpha | 더 크고 굵은 우두머리, 얼굴 흉터·왼귀 결손, 금구슬 목걸이 | 동일 |
| snow_stalker | 뒷걸음 곰 — 발이 뒤로 붙은 하얀 곰, 해골 같은 얼굴 가면, 서리 갈기 | 4박 걷기, 일어서 내려찍기 |
| snow_stalker_elder | 같은 형태, 누렇게 바랜 늙은 털 · 가면의 금빛 균열 | 동일 |
| frosthorn_goat | 털 긴 산양, 고드름 나선 뿔, 털 치맛자락 | 걷기, 머리 들이받기 |
| frosthorn_goat_screamer | 같은 형태, 짙은 잿빛 털 · 비명 지르듯 크게 벌린 입 | 동일 |
| rare_old_horn | 늙은 산양, 왼뿔 부러짐, 등에 눈 덮인 전나무와 순례 깃발 | 동일 |
| hushed_knight | 종 모양 투구의 무음 기사, 긁힌 남색 겉옷, 장검 | 걷기, 찌르기 |
| hushed_captain | 깃장식 투구·금테 견갑·망토의 단장(엘리트) | 걷기, 머리 위 내려베기 |
| silent_king_orvin | 얼음 왕좌를 등에 진 무음 기사왕(보스), 왕관·모피 망토·빙하 대검·빛나는 가슴 핵 | 걷기, 대검 치켜들기 |
| frozen_chorister | 성가대 로브 위 서리 흰 중백의, 노래하다 얼어붙은 벌린 입의 고드름, 얼어붙은 찬송가집 | 흔들기, 두 팔 벌린 시전(얼음 파편) |
| frostbitten_pilgrim | 등짐에 눈 쌓인 순례자, 털 두른 두건·고드름 수염, 종 달린 지팡이 | 지팡이 짚고 걷기, 지팡이 내려치기 |
| rime_wing | 눈보라 맹금, 서리 깃 끝의 긴 날개, 하얀 맹금 얼굴(부유·피치) | 날갯짓 up/down, 급강하 공격, 사라지는 죽음 |

## 6. 진행 — 배치 3 (잿빛 늪 + 공허 심연, 28종 완료)

- 생성기: `tools/pack/art/mob_remake_mire.py`, `tools/pack/art/mob_remake_deep.py`, 공용 도우미 `tools/pack/art/mob_remake_kit_md.py`
  (좌표 −16..32 자동 클램프·발 아래 금지, 키 큰 몹은 `k` 축척으로 그려서 맞춤). 실행: `python3 tools/pack/art/mob_remake_mire.py [--no-yaml] [id...]`
  — 모델·텍스처·`resourcepack/items/mob_remake_{mire,deep}.yml`을 쓰고, 해당 몹의 `body:` 블록을 키(`height`/`ps`)로부터 다시 계산해 교체한다.
- 모델 id: `mob_body/remake/<id>` (+ `_a` `_b` `_c` 걷기, `_atk` 공격/시전, 까마귀는 `_up` `_down`). 예전 `mob_body/<id>_rig`·`neck` 모델은 선언만 남고 더 이상 쓰이지 않음(분리 삭제는 별도 정리).
- 점액(`ember_ooze*`, `null_ooze*`)은 squash 몹이지만 `_atk` 프레임도 있다. `audit_mob_bodies.py` NO_ATTACK_OK / `MobBodyContentTest` noAttackPose 목록은 공유 목록이라 손대지 않음 — 리드가 정리.

### 6.1 잿빛 늪 (mire)

| id | 설계 요지 |
|---|---|
| ash_bogkeeper | 구부정한 늪지기. 녹청 종 모양 투구 + 녹청 조각 가면 사이로 잉걸불 눈, 갈고리 장대. 공격: 장대 찌르기 돌진. |
| mire_witch | 곱사등 위에 초가 오두막 지붕과 굴뚝을 짊어진 노파. 국자·바구니. 시전: 국자를 치켜들고 보라 저주 손. |
| ash_bellringer | 어깨 멍에에 매단 교수대 틀과 종, 헝겊으로 귀를 동여맨 종지기. 망치는 어깨에, 공격 시 머리 뒤로 크게 감아올림. |
| mire_hunter | 갈대·깃털 망토, 뿌리 가면, 금귀걸이, 그물을 찬 정예 사냥꾼. 공격: 작살을 뒤로 젖혀 투척 자세. |
| bog_matron_hessa | 거대한 늪의 대모. 등에 불 켜진 창문이 있는 오두막, 연통 모자 끝 잉걸불, 큰 국자. 3걸음 보행 + 내려치기. |
| plague_toad / _pale | 사람만 한 두꺼비, 금빛 눈·사마귀 등·목주머니. 웅크림/도약 걷기, 공격 시 입 벌리고 목주머니 팽창. 창백 변종은 탈색 피부. |
| toad_mother | 등에 반투명 알 덩어리를 업은 더 큰 두꺼비(같은 골격). |
| rare_toad_king | 수련 왕관·보라 띠·이끼 수염의 왕 두꺼비(같은 골격, 최대 크기). |
| ember_ooze / _swollen | 주저앉은 타르 덩어리, 표면의 빛나는 기포와 갈라진 잉걸불 균열, 바닥 웅덩이·방울. 부푼 변종은 더 크고 밝음. |
| ash_crow / _scarlet | 재빛 큰 까마귀. 앉음/날개 위·아래/급강하 공격. 진홍 변종은 볏과 깃끝이 붉다. |
| bog_leech | 7마디 거머리, 이빨 고리 흡반. 자벌레식 보행, 공격 시 앞몸을 들어 흡반을 벌림. |

### 6.2 공허 심연 (deep)

| id | 설계 요지 |
|---|---|
| hollow_tendril | 바닥 균열에서 솟은 촉수 기둥 끝에 커다란 보라 외눈 구근. 공격: 줄기를 꺾어 눈으로 들이받음. |
| abyss_priest | 검은 두건 안에 가운데가 빈 은빛 원반 가면(보라 빛), 은 펜던트, 손 위에 뜬 새장 등불. 시전: 등불을 치켜들고 다른 손 치유광. |
| abyss_hierarch | 사제의 정예형: 더 크고 원통 관·금 걸쇠 망토, 어깨 곁을 도는 공허 원반 둘(시전 시 양손 앞으로). |
| hollow_crawler | 자수정이 돋은 낮은 기는 짐승(비거미형 다리 배치). |
| null_ooze / _clear | 반투명 검은 점액 덩어리 안에 삼킨 돌과 보라 심장이 비친다. 맑은 변종은 연회색 유리 점액 속 녹는 청록 광석. |
| entranced_miner / miner_foreman_lost | 투구를 뚫고 자수정이 자란 넋 나간 광부, 금 간 곡괭이 끌기 → 공격 시 머리 위로 들어올림. 감독 변종은 놋쇠 완장·밧줄·호루라기·청록 등. |
| hollow_boar / _pale | 등에 자수정 군락이 돋은 둥근 몸통 멧돼지, 엄니. 창백 변종은 탈색. |
| abyss_archer | 갱목 판자·사슬 갑옷을 묶은 해골 광부, 꺼진 램프 투구, 눈구멍의 보라 빛, 보라 현의 갱목 활. 공격: 완전 당김. |
| tendril_mass | 여러 촉수가 뭉친 덩어리 정예(외눈 여럿). |
| devourer_amur | 보스: 이빨 고리가 겹친 거대한 원형 아가리, 입술 고리, 등의 자수정 군락, 앞다리. |
| rare_lamp_eater | 구부정한 긴 팔 추적자. 앞으로 튀어나온 큰 턱, 이마에서 늘어진 미끼 줄기 끝에 훔친 광부 등불(청록, 시선 초점), 반투명 배 속 삼킨 등불 둘. 공격: 턱이 크게 벌어지고 미끼가 치솟음. |

미리보기: `resourcepack/build/previews/mob_remake/mire_{1,2,3}.png`, `deep_{1,2,3}.png` (빌드 산출물, 커밋 안 함).

## 6. 진행 — 배치 4 (무너진 종탑 · 월드 보스 · 최종 보스 벨카르) 완료

- 생성기: `tools/pack/art/mob_remake_belfry.py`(종탑 12종 + 월드 보스), `tools/pack/art/mob_remake_velkar.py`(벨카르), 공용 도구
  `tools/pack/art/mob_remake_kit_bv.py`(`mob_remake_kit_dt` 위에 튼튼한 사람형 골격 `skel`, `figure` = 손을 목·가슴·양손 손잡이로
  가져가는 자유 팔, `held` 무기 좌표계, 층진 로브 `robe`, 종 `bell`·파편 `shard`, 두꺼운 박쥐 날개 `wing`). 선언
  `resourcepack/items/mob_remake_belfry.yml` / `mob_remake_velkar.yml`, 모델 id `mob_body/<id>_rm`(+`_a`·`_b`·`_atk`, 비행 `_up`/`_down`).
- 재생성: `python3 tools/pack/art/mob_remake_belfry.py [--no-preview] [--content]`, `python3 tools/pack/art/mob_remake_velkar.py [--content]`
  (`--content` = 해당 몹 `body:` 만 다시 씀). 수동 실행 후 결과 커밋.
- 공통 언어: 교단 검정 천(불규칙한 주름 명암), 새김 금, 교단 보라, 종 청동 + 녹청. 교단원의 기도 손짓 = 손을 목에 대기(벨카르 흉내) —
  광신도·대주교·벨카르가 공유. 사람형은 플레이어보다 크고 굵다(키 ≈ 2.2블록, 몸통 폭 10.5).
- 예전 `*_rig`·목 부품(`zealot_hood`·`cantor_mask`·`serban_mitre`·`herald*` 등)은 다른 생성기 소유라 지우지 않고 사용만 중단했다(정리 대상).
- 미리보기: 합성 시트 `resourcepack/build/previews/mob_remake/belfry_{1,2,3}.png`, `velkar_sheet.png`, 프레임 시트 `belfry_frames.png`,
  `velkar_frames.png`, 확대 `velkar_zoom.png`.

### 6.1 무너진 종탑 + 월드 보스
| 몹 | 설계 요지 | 프레임 |
|---|---|---|
| hush_zealot | 두건·뼈빛 가면(입을 금실로 꿰맴)이 어깨 망토와 한 몸, 앞으로 숙인 광신도, 왼손은 목을 움켜쥠, 수염도끼 | 걷기 a/b, 도끼 두 손 치켜들기(돌진) |
| zealot_flagellant | 같은 가면 두건 + 금 가시관, 웃통 벗은 상처투성이 몸, 금 밧줄 띠, 세 갈래 가시 채찍 | 걷기, 채찍 머리 위 휘두르기 |
| hush_cantor | 머리·어깨를 덮는 종 모양 두건, 입 대신 청동 울림판(시전 때 보라로 빛남), 보라 영대·금 종 단추, 손종 | 미끄러지는 걷기, 두 팔 벌린 시전 |
| grand_cantor | 독창자 계열 + 금테 두건·금 볏, 등에 8관 파이프오르간(녹청 청동 관·금 마개), 보라 망토, 종 달린 지휘봉 | 걷기, 지휘봉 치켜든 시전 |
| hush_executioner | 어깨까지 덮는 검은 원뿔 두건(끝이 뒤로 처지고 금 종), 붉은 눈구멍, 가죽 조끼·피 묻은 앞치마, 붕대 감은 굵은 팔, 끝이 네모난 처형검 | 정지 = 검을 땅에 꽂고 두 손 얹기, 걷기 = 검 어깨에, 공격 = 머리 위로 치켜들기 |
| hush_crossbowman | 종 모양 케틀 투구(넓은 챙·금 띠·종 꼭지), 검은 재갈 천, 누빈 튜닉, 종이쪽 감긴 볼트 화살통, 청동 활대 석궁 | 걷기, 개머리판을 어깨에 댄 조준 |
| hush_echo | 반투명 유령 인형: 수의 두건 속 어두운 얼굴 구멍(희미한 청록 눈, 길게 벌어진 입), 가슴에 심장처럼 매달린 청동 종추(빛나는 심), 흘러내리는 빈 두루마리 | 흔들림 2장, 팔 뻗은 돌진 |
| belfry_gargoyle | 웅크린 흑암 석상: 두꺼운 가슴·어깨, 등뼈 가시, 늘어진 삽날 꼬리, 뿔 끝 금, 보라 눈, 엄니 턱, 금맥, 굵은 돌뼈 박쥐 날개 | 활공 · 날갯짓 up/down · 발톱 내민 급강하 |
| belfry_gargoyle_moss | 같은 형태 + 이끼 반점·이끼 수염·이끼 갈기, 금 사슬 목걸이와 작은 종(정예 표식) | 동일 |
| hush_vanguard | 뒤집힌 종 모양 대투구 + 보라로 빛나는 십자 면갑·금 종 볏, 금 맹세 문양 검은 판금, 종 입술 견갑, 보라 망토, 기사단 종 문장을 긁어내고 금 간 연 방패, 장검 | 행진, 방패 앞세운 돌진(검은 뒤로) |
| rare_bell_thief | 웅크린 날쌘 도둑: 보라 단 회색 망토·두건, 보라 넝마 복면에 금빛 눈, 등에 훔친 큰 청동 종(밧줄 멍에), 허리에 종추 셋 | 종종걸음, 종추 던지기 와인드업 |
| archbishop_serban (보스) | §8 로 다시 만듦 (2026-12-21, 개념화 `docs/concepts/serban_concept.png`) | §8 참고 |
| herald_of_silence (월드 보스) | 걸어다니는 종탑: 계단식 버팀벽 다리, 뾰족 아치 종루 몸통 안에 매달린 큰 청동 종, 네 아치 등롱 머리 속 공허의 눈(밝기 15), 슬레이트 첨탑과 부러진 금 십자, 총안 성벽 팔 + 쇠띠 석조 주먹, 주위를 도는 종 파편(회전 부품 `herald_of_silence_shards_rm`). ≈ 8블록 | 3박 걷기, 두 성벽 팔 치켜든 내려찍기(toll_fall) |

### 6.2 최종 보스 벨카르
§8 로 다시 만들었다(2026-12-21). 이 배치의 첫 설계(종 두건·잿빛 얼굴)는 대체됐다.

## 7. 다듬기 — 최종 품질 통일 (2026-12-20)

약한 리메이크를 같은 기준으로 끌어올렸다. id·이름·수치·능력은 그대로 두고, 콘텐츠는 `body:` 블록만 생성기가 다시 쓴다.
머리는 리그 안에 있고 목 부품은 없다. 모든 몹이 `_a`/`_b`/`_atk`(있으면 `cast`)를 유지하고, 공격 프레임은 정지와 확실히 다르다.
전후 시트: `resourcepack/build/previews/mob_polish/before_*.png` / `after_*.png` (가고일 날개 위에서 본 모습: `*_belfry_gargoyle_top.png`).

### 7.1 몹별 변경
| 몹 | 문제 | 변경 |
|---|---|---|
| old_ram | 바닐라 양처럼 보임 | 앞이 무거운 아르갈리·들소 실루엣: 양털 망토·혹·술 장식, 털 빠진 갈색 허리, 낮게 숙인 머리·수염·콧등, 금 간 왼뿔에 방울. 공격 = 머리 45° 숙여 들이받기, 다리 버팀 |
| song_boar / _gilded / rare_reed_king | 호글린 상자 | 쐐기형 몸통, 강모 갈기, 팬파이프 갈대 볏(끈), 길게 좁아지는 주둥이, 뒤로 누운 귀, 둥근 울음주머니(공격 때 부풂). 공격 = 22.5° 앞으로 숙여 돌진, 앞다리 버팀·뒷다리 차기. 금빛 = 금 강모, 왕 = 뿌리 발·이끼 갈기·수염·갈대 관 |
| rust_ooze / _verdigris | 이상한 모양 | 늘어진 팔각 돔(원판 층), 육각 너트 눈의 머리 덩이, 바닥 덩이·물방울, 못·나사·톱니 잔해, 줄무늬 없는 반투명 껍질(알파 185–215). 공격 = 앞으로 밀려드는 물결 + 못 이빨 입 |
| breeze_hawk | 납작함 | 깊은 용골 몸통·어깨깃, 다섯 깃 부채 꼬리, 갈매기형 날개(덮깃·어깨깃 층, 계단식 칼깃). 급강하 공격 = 꼬리 접고 날개 뒤로 |
| frost_wolf / _black | 바닐라 늑대 | 긴 다리의 마른 몸, 얼음 조각 갈기 부채, 등뼈 얼음판, 길고 좁은 쐐기 머리·눈썹 얼음, 뒤로 젖힌 귀, 큰 설피 발, 끝이 얼음인 긴 채찍 꼬리. 공격 = 머리 숙여 물기 |
| frosthorn_goat / _screamer | 상자형 | 둥근 통 몸통(안쪽 상자 겹침)·가슴·기갑·혹, 엇갈려 퍼지는 털 다발(옆 다발 ±22.5° 기울임)로 치마판 대체 |
| rime_wing | 앞에서 얇음 | 넓힌 몸통·망토, 서리 목털과 고드름, 두꺼운 날개(안쪽 2.5, 덮깃 마디, 바깥 1.75), 어깨 ±5.5 |
| null_ooze / _clear | 납작함 | 팔각 자루 층, 튀어나온 돌·광석, 옆 덩이, 보라 테 둥근 목구멍, 눈 반짝임. 공격 = 앞으로 접히며 목구멍 벌림·실. 투명 변종 = 슬레이트·서리 반투명 껍질 |
| ember_ooze / _swollen | 납작함 | 높인 층, 처짐(정지 −0.35 / 공격 −2.0, 공격 때 1.2배 부풂), 분화구(입술+빛), 눈 틈, 옮긴 입 |
| devourer_amur | 공격 = 정지와 거의 같음 | 공격 때 몸을 2 들어 올리고 입 3.25 벌림·앞으로 2.5, 혀 마디 + 빛나는 끝, 앞다리를 앞·위로 내뻗고 발톱 |
| abyss_archer | 스켈레톤 모티프 | 원작: 천으로 감싼 광부 — 빈 구멍 두건 얼굴, 판자 흉갑·사슬·외투 자락, 보라 화살 깡통 화살통, 꺼진 램프 헬멧, 나무 활(완전히 당기는 공격) |
| belfry_gargoyle / _moss | 날개막 위에서 줄무늬 | 막이 손가락뼈와 ±0.5 겹침, 손가락뼈 가늘게(폭 1.0), 막 칠 = 위·아래 면 단색 + 어두운 뒷가장자리 + 드문 대각선 핏줄(`x%4` 줄 없앰) |

### 7.2 인간형 체격
작고 가늘던 인간형은 `mob_bodies_common.MASS[<body id>] = (sx, sz[, 키 배율])` 로 x·z 를 x=8·z=8 기준으로 늘려 어깨·몸통·무기에
질량을 주고(좌표는 −16..32 로 자름), 콘텐츠 `scale`/`height` 를 같이 올렸다. kit_md 는 `RBody.S` 가 같은 배율을 쓴다.
- 들판: field_bandit·_archer·bandit_captain·bandit_duelist·bandit_king_bran / 녹슨 숲: rusted_logger·rust_sentry·logger_foreman·logger_veteran
- 사구: dune_ghoul·_waterbearer·dune_sniper·rare_salt_widow / 설원: hushed_knight·hushed_captain·frozen_chorister·frostbitten_pilgrim
- 늪: ash_bogkeeper·mire_witch·ash_bellringer·mire_hunter / 심연: abyss_priest·abyss_hierarch·entranced_miner·miner_foreman_lost·abyss_archer
- 종탑 인간형은 이미 충분히 무거워 그대로 둠.

### 7.3 정리
- 옛 생성기 `mob_bodies_1*`·`_2*`·`_3*`·`_4*`·`custom`·`swap`·`weapons` 와 그 출력(`items/mob_bodies_1–4,custom.yml`,
  `equipment/mob_bodies_*.yml`, `sprites/equipment/mob_*`, `sprites/item/mob_body/*` 손 모델·머리, 콘텐츠가 안 쓰는 `*_rig`·목 부품
  (zealot_hood·cantor_mask·herald* 등) 모델 427개와 아틀라스 172개)를 지웠다.
- 아직 쓰는 옛 리그 5가족(echo_rat(+white), prism_scorpion(+dusk)·prism_matriarch, sand_burrower, bell_ember(+cold)·bell_ember_shard(+cold))은
  `tools/pack/art/mob_bodies_legacy.py` → `items/mob_bodies_legacy.yml` 로 옮겼다(모델·아틀라스 바이트 동일).
- 점액 6종·태엽 딱정벌레·속삭임 메아리 모두 공격 프레임이 있으므로 `audit_mob_bodies.py` 의 `NO_ATTACK_OK` 와
  `MobBodyContentTest` 의 `noAttackPose` 예외를 없앴다(점액은 걷기 대신 squash 예외 `NO_WALK_OK` 만 남음).

남은 약점: 서리뿔 염소 옆 실루엣이 아직 조금 단순함, 갱도 궁수 천 무늬가 얼룩져 보임, 공허 점액 공격 차이는 보통 수준,
서리날개 날개는 여전히 얇은 편. 실제 클라이언트 촬영 확인은 아직.

## 8. 엔딩 뒤 보스 — 월드 보스 넷 · 균열 수호자 여덟 (2026-12-20)

생성기 둘을 새로 만들었다(기존 생성기는 그대로). 둘 다 `--content` 로 해당 몹의 `body:` 만 쓰고, 미리보기는
`resourcepack/build/previews/bosses/` 에 나온다(`*_frames.png` = 프레임별, `*_sheet.png` = 게임 배치 그대로).

> **2026-12-24:** 이 절의 모델 열둘과 생성기 둘은 §10.9~§10.21 의 새 모델로 바뀌어 지워졌다. 아래는 옛 설계 기록이다.

- `tools/pack/art/mob_remake_worldboss.py` → `items/mob_remake_worldboss.yml`. 프레임 main, a, b, atk, cast + 마지막 단계용
  p3, p3_a, p3_b, p3_atk(`boss.phases[].frames`, mob.md §3.3). p3 에서 모양이 달라지는 상자는 이름을 바꿔 아틀라스 칸을 따로 쓴다.
- `tools/pack/art/mob_remake_riftboss.py` → `items/mob_remake_riftboss.yml`. 프레임 main, a, b, atk, cast.

| 몹 | 설계 요지 | 프레임 |
|---|---|---|
| sawmill_ox (녹슨 숲) | 통나무 끄는 증기 원동기: 팔각 보일러, 뿔처럼 휜 굴뚝 둘, 호박색 등불 눈과 배장기 턱, 네 다리 피스톤, 머리 위로 접힌 톱 붐, 옆구리 명찰판 | 피스톤 걷기, 톱 붐을 옆으로 눕혀 돌리기, cast = 양 끝에 톱날 단 가로대, p3 = 이음매·굴뚝·화실이 달아오름 |
| dune_whale (유리 사구) | 모래를 가르며 나오는 고래: 넓고 낮은 머리와 유리 수염판, 등줄기 유리 가시, 넓은 지느러미, 모래 물결 위로 휜 꼬리 | 헤엄 흔들림, 입 벌린 돌진, cast = 가시를 곧추세움, p3 = 가시가 하얗게 달아오름 |
| ferry_crane (잿빛 늪) | 사람 키 세 배 잿빛 두루미: 뒤로 꺾인 장대 다리, 창 같은 부리, 붉은 정수리, 끝이 검은 날개, 목에 건 훔친 나룻배 등불 | 걷기, 목을 뻗은 찌르기, cast = 날개 편 자세 |
| pit_catcher (공허 심연) | 이백 년 동안 받은 돌무더기: 밧줄과 놋쇠 명찰로 묶인 굽은 몸, 우물 테두리 머리 속 광부 등불 눈, 오목한 큰 돌 손바닥 | 주먹 짚고 걷기, 두 손 치켜들기, cast = 가슴 앞에 빛나는 돌 받쳐 들기, p3 = 청록 금 |
| rift_millstone (들녘 폐허) | 세워 놓은 맷돌이 가슴, 곡식 깔때기가 머리, 멍에에 걸린 돌팔, 등에서 비스듬히 뻗은 연자방아 장대 | 걷기, 몸 숙여 밀기, cast = 허리께에 도는 왕겨 |
| rift_winch (녹슨 제재소) | 세 다리 철골 위 녹슨 권양 드럼(사슬 감김), 앞으로 뻗은 지브 끝 등불이 눈, 양옆 크랭크 | 걷기, 사슬 한 줄 앞으로, cast = 사슬 넷이 십자로 |
| rift_mirror_tailor (유리 회랑) | 긴 다리 위 재봉용 몸틀, 핀 꽂힌 바늘겨레 머리와 외알 안경, 오른손 가위, 목에 줄자 | 걷기, 가위 닫으며 찌르기, cast = 금테 거울 들어 올리기. `tailor_reflection` 이 같은 모형을 작게 쓴다 |
| rift_crypt_warden (얼음 묘실) | 동상 입은 늙은 병사: 케틀 투구, 고드름 수염, 왼팔에 관 뚜껑 방패, 삽 | 걷기, 삽 내려치기, cast = 관 뚜껑을 땅에 세우고 웅크림 |
| rift_sluice_root (가라앉은 수문) | 뿌리가 뚫고 자란 나무 수문: 수문 바퀴 얼굴, 판자에 붙은 거머리, 밑으로 새는 늪물, 뿌리 다리와 뿌리 채찍 | 걷기, 채찍 내려치기, cast = 수문이 들리고 뿌리가 땅에 박힘 |
| rift_choir_conductor (공허 성당) | 키 큰 성가대 지휘자: 흰 주름 깃, 노래하는 가면, 머리 뒤 보라 빈 고리, 지휘봉, 떠다니는 악보 | 미끄러지는 걷기, 지휘봉 치켜들기, cast = 두 팔 벌리고 악보가 둘레에 |
| rift_tongueless_bell (종루 지하) | 멍에에서 뻗은 쇠 다리 넷으로 걷는 금 간 큰 종, 추 없이 끊어진 밧줄만 | 걷기, 앞으로 기울여 덮치기, cast = 높이 들고 밑에 침묵 고리 |
| rift_veil_fold (모든 테마) | 허공의 커튼봉에 걸린 무대 막, 뒤에서 얼굴과 두 손이 천을 밀어냄 | 주름 흔들림, 손 내밀며 쓸기, cast = 막이 갈라져 뒤의 어둠 |

검수는 모형마다 2회 이내(맷돌지기·장막 자락은 2회, 나머지 1회). 실제 클라이언트 촬영 확인은 아직.

## 8. 7장 보스 재설계 — 세르반 · 벨카르 (2026-12-21)

> 모양은 §9.4 에서 다시 만들었다. 부품 구성·프레임 이름·파티클은 이 절 그대로다.

해석: "침묵이 가져간 자리는 공허가 된다". 세르반은 얼굴과 손만 공허, 벨카르는 온몸이 공허다. 개념화: `docs/concepts/serban_concept.png`,
`docs/concepts/velkar_concept.png`. 생성기: `tools/pack/art/mob_remake_belfry.py`(세르반), `tools/pack/art/mob_remake_velkar.py`(벨카르).
시트: `python3 tools/pack/preview_boss_remake.py` → `resourcepack/build/previews/boss_remake/<mob>_frames.png`(모든 프레임·단계 합성),
`_views.png`, `_concept.png`(개념화와 나란히). 수치·능력은 그대로이고 `body:` 와 단계 `frames`/`bob` 만 바꿨다.

### 8.1 대주교 세르반 (`archbishop_serban`, 부품 scale 1.15 × 몹 1.6 ≈ 5.5블록)
기준 개념화는 전신 시안 `docs/concepts/serban_concept_full.png`(2026-12-21)다.
- 최종 보스 비율: 작은 머리(6.5)와 머리 높이 남짓한 주교관, 긴 다리, 높고 좁은 몸통, 몸통보다 조금 넓은 어깨. 전체 키는 어깨폭의 약 2.2배라 서 있는 것만으로 위압감이 나야 한다. 큰 머리·큰 모자, 옆으로 퍼진 상자 실루엣은 피한다.
- 주교관: 짙은 보라 몸판, 얇은 금 테두리·가운데 금 세로줄, 앞에 금 종 문양, 꼭대기 금 십자, 얇은 금 띠. 별빛 공허 얼굴(거의 검은 남색 + 드문 별)에 안쪽 끝이 내려간 가는 사선 눈(흰 심 + 청록 테, 밝기 15)과 어두운 눈썹 그림자 — 노려보는 눈.
- 제의: 앞자락 두 장이 어깨에서 바로 내려와 몸에 얇게 붙고(두께 1), 가운데로 좁게 열린 틈으로 회색 흉갑이 보인다. 안쪽 가장자리와 밑단은 금, 밑단 위에 금 자수 띠. 등·옆은 발목까지 곧게 떨어진다.
- 흉갑: 중간 회색 강철에 옅게 음각된 기사단 종 윤곽과 얕은 칼자국 둘, 그 위로 어깨에서 V자로 늘어진 금 사슬과 금 펜던트. 아래는 짙은 회색 속옷자락.
- 견갑: 판금 위를 덮은 보라 천 세 겹과 둥근 윗머리(맨 아래 겹에만 금 밑테). 팔은 어두운 회색 판금이고 손목에 금 테를 두른 보라 소매 끝동.
- 공허 왼손: 위팔은 내리고 아래팔을 앞위로 세워, 자기 쪽 가슴 앞에서 두 손가락 축복. 공허 오른손은 몸 옆에서 지팡이를 쥔다.
- 지팡이: 긴 어두운 자루(금 띠, 금 물미), 손 위로 큰 청동 등롱 장식(금 고리 사이, 어두운 창 — 시전 때 보라로 빛남), 가는 목과 말린 쇠 뿔, 금 마디, 꼭대기 청동 종.
- 견갑 아래에서 바닥까지 떨어지는 긴 보라 망토(세로 주름, 금 밑단).
- 장미창은 개념화의 성당 배경이라 몸에 붙이지 않는다(2026-12-21 사용자 수정 요청으로 제거).
- 프레임: `_rm`(정지), `_a`/`_b`(4박 걷기), `_atk`(지팡이를 든 팔을 앞으로 내지르고 축복 손을 내뻗음), `_cast`(지팡이를 치켜들고 종 입이 보라로 빛나며 손바닥 위에 빛, 고개 젖힘 — 1단계 `frames: [{cast: …}]` 로 연결). 프레임당 요소는 98–103개다.
- 파티클: 몸 둘레에 `reverse_portal` 보라 반짝임(8틱마다 6개), 공격 = 지팡이 종 둘레에 `end_rod` 울림 고리, 시전 = 몸 앞의 `reverse_portal` 고리.

### 8.2 적막왕 벨카르 (옛 모습. 지금은 §9.6)
- 머리 위 금 간 온전한 청동 큰 종: 계단식으로 퍼지는 입술, 곧게 살짝 좁아지는 허리, 둥근 어깨와 정수리, 작은 고리. 층마다 따로가 아니라 종 전체 기준으로 음영을 넣어 한 덩어리로 읽힌다(왼쪽 위 은은한 하이라이트, 어두운 가장자리). 정수리에서 앞면으로 내려오는 또렷한 검은 균열 하나, 녹청은 드물게만 넣었다.
- 종 입 안을 채우는 어두운 공허 얼굴(희미하게 자체 발광): 앞으로 당겨 정면과 3/4 에서 보인다. 세로로 긴 청록 눈(흰 심), 턱까지 흐르는 빛의 눈물 자국, 처진 입.
- 길고 가는 팔다리, 좁은 허리, 얇은 슬레이트 갈비 가슴, 맨발(발가락 넷). 존재감은 굵기가 아니라 키·큰 종·넓은 망토로 낸다.
- 별빛 공허 질감: 거의 고른 남보라 바탕, 면마다 어두운 가장자리, 희미한 보라 성운 한두 곳, 드문 1텍셀 별(흰색·연청록·연보라). 큰 얼룩은 없다.
- 넓게 퍼지는 찢긴 검은 망토(뒤 여섯 단이 반폭 6.75 → 17 로 넓어지고, 옆판은 22.5° 기울었으며, 끝단만 구멍·너덜 가닥, 안감은 짙은 보라).
- **왼손**이 목의 공명 파편을 움켜쥔다. 파편은 채도 높은 청록 결정(밝기 15, 흰색은 가운데 한 점뿐)이다. 검지는 끝 한 마디가 없다(보라 그루터기). 오른손에는 키 큰 쇠 종추 철퇴.
- 별 부품: `velkar_orbit_rm`(종 정수리 높이에서 바깥을 도는 청동 파편, 30°/s, 2단계에는 빛나는 조각 추가), `velkar_rings_rm`(목 파편 둘레의 청록 동심 호, 가장 바깥 한 줄만 희미한 보라, 밝기 15, `pulse: 0.12` 로 숨쉬기; 시전·2단계 때는 더 크게).
- 프레임: `_rm`, `_a`/`_b`, `_atk`(철퇴를 앞위로 휘두름), `_cast`(왼손을 목에서 떼어 펼치고 파편 섬광). 2단계 `_p2`/`_p2_a`/`_p2_b`/`_p2_atk`: 1.25–1.75칸 떠오름(단계 `bob: 0.12`), 망토는 찢긴 띠, 목·가슴에서 터진 청록 결정, 빛 균열 선, 종 어깨 한 조각이 떨어져 나가고 입술이 깨짐(균열로 새는 빛), 정면을 향한 소리 없는 비명. 2단계 `cast` 는 `_p2_atk` 를 쓴다(시전 때 땅으로 내려앉지 않게).
- 파티클: 몸 둘레에 희미한 청록 `glow`(8틱마다), 공격 = 철퇴 끝 `scrape` 고리, 시전 = 목 파편의 `glow` 고리.

### 8.3 공용 Java 추가분 (`docs/modules/mob_bodies.md` §4.1)
부품 `glow`(디스플레이 밝기 고정)·`pulse`(크기 숨쉬기), 몸 `ambient`·`fx.attack`/`fx.cast`(데이터 없는 파티클, 32블록 안 플레이어에게만, 몹마다 시차·최소 간격 10틱), 보스 단계 `bob`(`docs/modules/mob.md` §3.3).

### 8.4 개념화와 다른 점 (블록 매체 한계)
- 별빛은 1텍셀 = 1단위라 굵은 점이고 멈춰 있다(텍셀 단위 발광이 없다). 빛 균열은 칠한 선이고, 빛나는 부분은 요소 단위로만 밝다.
- 소리 고리는 완전한 원 대신 좌우 호 묶음이고, 회전 대신 크기 숨쉬기와 시전 때 커지는 것으로 움직인다.
- 세르반의 손 방향은 승인된 수정안대로 개념화와 좌우가 바뀌었다.
- 걷는 동안 별 부품과 몸이 최대 1단위쯤 어긋날 수 있다. 세르반 프레임은 요소 98–103개다.
- 개념화의 매끈한 곡면(종, 제의의 A자)은 블록 층으로 나눠 만들었다. 한 단 정도의 계단은 보인다.

## 9. 마무리 공정과 새 조각 (2026-12-24, 사용자 지시 "몬스터나 보스 생김새 개선")

### 9.1 순서
1. 조각: `mob_remake_*.py`(기존 생성기), `mob_round.py`(둥근 몸), `mob_boss.py`(세르반·벨카르) → `resourcepack/mob_src/`
2. 마무리: `python3 tools/pack/art/mob_finish.py [이름…]` → `models/mob_body`, `textures/item/mob_body`, `items/mob_frames.yml`
3. 확인: `preview_mobs.py --frames out.png <id…>`, `audit_mob_shape.py`, `audit_mob_bodies.py`
4. `build.py --strict` → `gradlew shadowJar`(jar 가 팩을 품는다)

`models/mob_body` 를 손으로 고치면 다음 마무리 때 지워진다.

### 9.2 마무리가 하는 일
바깥 모서리 45° 깎기, 2배 텍스처와 구운 그늘, 발광 부품에서 번지는 빛, 묻힌 면 제거, 중간 프레임(`<프레임>_in`, `<공격>_wind`)
만들기. 중간 프레임은 부품마다 두 자세 사이의 나선 운동을 따르므로 팔다리가 관절에서 돈다(`BodyFrames`).

### 9.3 둥근 몸 (`mob_round.py`)
쥐·점액·두꺼비·모래굴 벌레·거머리·멧돼지·딱정벌레·고래와 변종. 자유 각도 상자를 겹쳐 곡면을 만든다.

### 9.4 7장 보스 다시 조각 (`mob_boss.py`, §8 의 모양 설명을 대신한다)
- **세르반:** 뾰족한 주교관(금 틀, 종 문양, 보석 띠), 얼굴 둘레 높은 옷깃, 겹겹이 퍼지는 제의와 앞에 늘어진 영대, 가슴의 지우다 만
  기사단 종, 어깨 갑옷 세 겹, 등롱과 종이 달린 지팡이.
- **벨카르:** §9.6. §8.2 의 사람 크기 모습은 쓰지 않는다.

### 9.5 좌우·동작 점검 (`audit_mob_shape.py`)
짝 없는 부품, 좌우 색 차이, 프레임에서 떨어지는 부품, 땅에 박히거나 뜨는 프레임, 한쪽만 큰 걸음을 적어 준다. 무기·장식·흉터처럼 한쪽에만
다는 것은 괜찮다. 113종을 확인해 고친 것: 처형인(쉬는 자세가 칼을 땅에 짚고 있어 걸을 때마다 칼이 땅과 어깨를 오갔다 → 늘 어깨에 멘다),
모래 구울(한 걸음에서 두 발이 모두 뒤에 있었다).
걷기 순환은 항상 쉬는 자세를 지나가므로, 쉬는 자세와 걷는 자세에서 무기 위치가 같아야 한다.

### 9.6 적막왕 벨카르 거인판 (`mob_velkar.py`, 2026-12-24)
세르반과 닮아 보인다는 의견으로 처음부터 다시 만들었다. 시안: `docs/concepts/velkar_concept_king.png`, `velkar_concept_king_p2.png`.
- **몸:** 키 10블록(플레이어의 5.5배). 다리 없이 떠 있는 해골 왕. 등 뒤의 금 간 큰 종, 왕관을 겸한 종 조각 투구, 갈비뼈 속의 빛,
  종 청동 허리띠와 찢긴 검은 치마. 왼손은 목에 박힌 파편을 쥐고 검지 끝 한 마디가 없다. 오른팔에 사슬을 감고 무쇠 종추를 늘어뜨린다.
  종 청동 손 둘이 양옆에 떠 있다.
- **2단계:** 종이 깨져 날개처럼 펼쳐지고, 떠 있던 손이 두 팔에 붙는다. 왼손 검지는 여기서도 한 마디가 없다.
- **색:** 뼈, 검은 무쇠, 그을린 청동, 청백색 빛 하나. 보라 천·금테·지팡이는 없다. 투사체도 같은 빛(`mob/orb_hush`)이다.
- **부품 10개:** 한 번에 하나만 나오므로 `body.solo: true` 로 예산을 늘렸다. `at`·`scale`·프레임은 생성기가 `11_velkar.yml` 의
  표시 줄(`#<parts>`, `#<frames1>`, `#<frames2>`) 사이에 쓴다.
- **손으로 잡은 중간 자세:** 풀리는 사슬은 이어 붙일 수 없어서 오른팔의 `_atk_wind`, `_atk_in`, `_p2_atk_wind`, `_p2_atk_in` 은 직접 그린다.
  `mob_finish.py` 는 이미 그려진 중간 프레임을 덮지 않는다.
- **움직임:** `glide`(`mob.md`). 서 있을 때도 치마와 사슬이 흔들린다.

## 10. 보스 다시 만들기 (2026-12-24 ~)

벨카르(§9.6) 다음부터 보스를 한 명씩 새 시안으로 다시 만든다. 의뢰서(보스 20종의 실루엣·색·무기·2단계): `docs/concepts/BOSS_BRIEFS.md`.

공용 도구 `tools/pack/art/boss_kit.py`: 모든 부품을 게임 크기 그대로의 한 공간(1 = 1/16블록)에서 그리면 `make()` 가 부품마다 모델 상자에 맞추고,
아이템 선언(`resourcepack/items/mob_boss_<id>.yml`)과 콘텐츠의 `#<id:parts>`·`#<id:frames1>`·`#<id:frames2>` 표시 줄 사이를 쓴다.
순서: `mob_<이름>.py` → `mob_finish.py` → `build.py`. 새 부품 이름은 `mob_bodies_common.ROUND` 에 넣는다.

### 10.1 도적왕 브란 (`mob_bran.py`, 시안 `docs/concepts/bran_concept.png`)
- 항구 짐꾼 출신. 훔친 짐(궤짝, 돛천 두루마리, 부서진 마차 바퀴, 자루, 술통)을 지게째 지고 앞으로 굽었다. 키 4.6블록, 몹 scale 2.0.
- 맨살에 붉은 밧줄과 가죽 멜빵이 X자로 지나가고, 팔에는 밧줄에 쓸린 자국이 있다. 오른손에 녹슨 도끼칼, 왼손에 하역 갈고리, 허리에 던지는 칼 넷.
- 60%에서 짐을 벗어 던지고 허리를 편다. 멜빵과 밧줄은 끊어진 채 남는다.
- 부품 넷: 몸, 오른팔+도끼칼, 왼팔+갈고리, 짐. 내려찍기의 중간 자세도 네 부품 모두 손으로 잡았다.

### 10.2 태엽 거미 클로카라 (`mob_clocara.py`, 시안 `docs/concepts/bosses/`)
- 등에 자기만 한 녹슨 태엽통을 진 강철 거미. 무쇠 가면에 호박빛 눈 여섯, 흰 송곳니. 다리 여덟은 마디마다 놋쇠 이음.
- 60%에서 태엽통이 꽃잎처럼 벌어지고 안의 달아오른 태엽이 드러난다. 부품 넷: 몸, 오른다리, 왼다리, 태엽통.

### 10.3 거울의 여왕 이세라 (`mob_isera.py`)
- 장밋빛 도자기 인형. 꽃잎 머리, 금 간 거울 얼굴, 거울 꽃잎을 겹친 치마, 등 뒤에 뜬 거울 조각, 햇빛이 맺힌 손끝. 땅에서 조금 떠 있다.
- 2단계에서 치마가 활짝 핀 꽃이 되고, 한가운데에 수수한 원피스를 입은 아이가 웅크려 있다. 부품 다섯: 몸, 두 팔, 치마, 거울 고리.

### 10.4 침묵의 왕 오르빈 (`mob_orvin.py`)
- 말과 한 몸으로 얼어붙은 귀 없는 기사왕. 얼음 왕관, 긴 창, 큰 방패, 얼어 굳은 깃발. 2단계에서 얼음 옆구리에 갇힌 기사들이 드러난다.
- 부품 다섯: 말, 왕, 창, 방패, 깃발.

### 10.5 늪의 어머니 헤사 (`mob_hessa.py`)
- 그루터기 하반신, 나무껍질 얼굴, 머리에 인 오두막, 요람을 매단 멜대, 큰 팔 둘과 여윈 팔 둘. 2단계에서 가슴 아궁이에 불이 붙는다.
- 부품 여섯: 그루터기, 몸, 오두막, 큰 팔, 여윈 팔, 멜대.

### 10.6 무대 물건 (`mob_props.py`)
- 궤짝, 마차 바퀴, 톱니, 톱니 알, 전신 거울, 기사가 갇힌 얼음 기둥, 요람, 불씨 아기. 반 크기로 뽑아 플러그인이 2배로 세운다(바닥 = 물건의 위치).

### 10.7 구덩이 주인 아무르 (`mob_amur.py`)
- 네 갈래 턱을 가진 낮고 긴 몸, 등에 삼킨 광산(갱목, 선로, 살아 있는 등불). 2단계에는 돌틈에서 촉수가 나온다.
- **네 짐승:** `amur_biter`, `amur_digger`, `amur_spitter`, `amur_hider`. 몸통, 다리, 꼬리, 광산은 아무르의 파트를 그대로 쓰고(`make(..., share=)`) 머리만 새로 조각했다. 크기는 절반(1.7).
- 갈라진 동안 아무르 자신은 숨는 턱의 몸을 입는다(`BodyRigs.wear`). 체력 막대와 전리품은 하나다.

### 10.8 대주교 세르반 (`mob_serban.py`)
- 텅 빈 사제복을 여섯 쌍의 손이 붙들고 있다. 머리 없는 손 사제들(`serban_ear` `serban_hush` `serban_bless` `serban_snuff`)과 손이 떠난 빈 옷(`serban_hollow`)은 따로 싸우는 몸이다.
- 쓰러진 뒤 옷 속에 귀를 막은 작은 노인(`prop_old_man`)이 남는다.

### 10.9 적막의 전령 (`mob_herald.py`)
- 걸어 다니는 종탑. 검은 뾰족지붕, 빈 창의 창백한 빛 하나, 가슴 아치 안의 청동 종, 이끼 낀 돌팔. 도감 그림도 새 모습으로 다시 그렸다.

### 10.10 제재소 황소 (`mob_ox.py`) · 10.11 모래고래 큰등 (`mob_whale.py`) · 10.12 나루 두루미 (`mob_crane.py`)
- 황소: 보일러 몸통과 톱날 뿔, 등의 압력 밸브. 큰등: 모래 위로 나온 등(`dune_whale_ridge`)과 뭍에 오른 온몸, 등에는 보이지 않는 발판(`dune_whale_back`)이 깔린다. 두루미: 장대 다리와 창 부리, 훔친 등불.

### 10.13 받는 놈 (`mob_catcher.py`)
- 이백 년 동안 떨어진 돌을 받아 온 두 손. 짐을 든 손에 따라 몸을 바꿔 입고(`_left` `_right`), 2단계에는 손 둘(`_palm` `_fist`)과 몸통(`_stump`)이 따로 움직인다.

### 10.14 맷돌지기 (`mob_millstone.py`) · 10.15 사슬 감개 (`mob_winch.py`) · 10.16 유리 재단사 (`mob_tailor.py`)
- 맷돌지기는 짚과 자루로 된 농부가 맷돌을 굴린다. 멈춰 서면 가루 몸(`rift_millstone_dust`)만 남고 맷돌이 혼자 달린다.
- 사슬 감개는 녹슨 감개와 운전석, 재단사는 유리 마네킹 몸에 가위 팔. 거울상(`tailor_reflection`)은 재단사 모형의 .62배.

### 10.17 묘실 노병 (`mob_warden.py`) · 10.18 뿌리 수문지기 (`mob_sluice.py`) · 10.19 성당 지휘자 (`mob_conductor.py`)
- 노병은 관 뚜껑을 방패로 든 서리 낀 병사, 수문지기는 뿌리 위에 얹힌 수문 집과 가슴의 물레 손잡이, 지휘자는 입이 달린 두건 셋을 거느린다(두건은 무대 물건이라 다음 박자를 미리 보여 준다).

### 10.20 추 없는 종 (`mob_bell.py`)
- 다리 여덟 달린 금 간 종. 입 안의 어둠에서 보랏빛 눈 둘이 내다본다. 사람을 덮으면 다리를 접은 몸(`rift_tongueless_bell_shut`)을 입는다.

### 10.21 장막 자락 (`mob_veil.py`)
- 안에 아무도 없는 납작한 옷. 앞뒤로 찢어진 틈에 밤바다가 보인다. 2단계에는 틈이 벌어져 가라앉은 배의 돛대가 뚫고 나온다. 두 조각(`_half` `_other`)으로 찢어진다.

### 10.22 벨카르의 손과 조각 (`mob_velkar.py`, `mob_props.py`)
- 1단계에 손이 떠나 있는 동안 왕은 손 없는 몸(`velkar_handless`, 같은 부품에서 손만 뺌)을 입는다. 손은 물건 `prop_king_hand_r/l`, 박힌 손을 때리는 자리는 보이지 않는 몸 `velkar_hand` 이다. 2단계의 박힌 종 조각은 `prop_bell_shard`.

## 11. 지역 보스와 결투가의 몸 (2026-12-25)
순서와 마무리는 §9–10 과 같다. 시안은 `docs/concepts/REGION_BOSS_BRIEFS.md`, 싸움과 자리는 `docs/modules/region_bosses.md`.

- 밭갈이(`mob_plowbadger.py`): 쟁기날을 문 오소리. 못등(`mob_nailback.py`): 고철 네 묶음이 따로 떨어지는 부품이고 다 떨어지면 맨몸
  `nailback_bare`, 구를 때는 `nailback_ball`. 빈 그림자(`mob_emptyshadow.py`): 유리 짐승, 숨을 때 몸을 감추고 그림자만 남긴다.
- 소리 줍는 부엉이(`mob_soundowl.py`): 눈 없는 올빼미, 훔친 방울은 물건 `prop_lure_bell`. 식은 숯(`mob_coldember.py`): 젖은 몸과 마른 몸은 같은 조각에 빛만 다르다.
- 여분의 다리(`mob_spareleg.py`): 머리와 마디. 마디는 저마다 몬스터지만 피는 하나다. 밑구름(`mob_undercloud.py`): 등에 박힌 첨탑이 따로 빠진다.
- 결투가 여섯(`mob_<이름>.py`): 사람 크기. 손에 든 것은 부품이라 초상(`duelist_portraits.py`)에서는 뺀다.

### 사람 몸을 한 덩어리로 (`duel_kit.swell`, `soft="<이름>"`)

맨살과 소매는 상자를 겹쳐도 한 면으로 보여야 한다. 상자에 `soft="<이름>"`을 주면 모서리를 깎지 않고, 같은 이름끼리는 서로 그림자를
드리우지 않는다. 배와 옷깃처럼 둥근 곳은 상자를 계단으로 쌓지 말고 `swell`로 모서리가 맞닿는 납작한 면을 두른다.
