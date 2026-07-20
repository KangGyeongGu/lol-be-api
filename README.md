# lol-be-api Backup

알고리즘 대전 게임 League of AlgoLogic Spring Boot WAS Apllication

Origin Organization: [SSAFY-13th-2nd-semester-common](https://github.com/SSAFY-13th-2nd-semester-common)

## 기술 스택

- Java 21, Spring Boot 3.5.16, Gradle
- PostgreSQL, Spring Data JPA, Flyway
- WebSocket(STOMP), Redis, ShedLock
- Prometheus, Grafana, Loki, k6, nginx, Docker Compose

## 구현 범위

### 대기실
- 방 생성, 입장, 퇴장, ready, 호스트 위임, 강퇴
- 방 목록 커서 페이지네이션 조회, 방 목록 실시간 브로드캐스트

### 게임
- 스테이지 전이 (LOBBY, BAN, PICK, SHOP, PLAY, FINISHED)
- 알고리즘 밴픽 투표 및 마감 집계
- 상점 구매 검증, 코인과 인벤토리 회계
- 아이템, 스펠 이펙트 엔진 (서버 사이드 검증)
- 게임 종료 정산 (가중 점수, 순위, Elo, 코인 보상)

### 실시간 통신
- 명령: HTTP REST, 알림: STOMP 브로드캐스트
- 유저당 WebSocket 세션 1개 제한
- 연결 유실, 종료, 재접속 처리

### 다중 인스턴스 확장
- Redis 기반 상태 저장소 확장
- Lua Script, 분산 락, ShedLock 스케줄러 기반 인게임 상태 관리
- Redis Pub/Sub 브리지 기반 인스턴스 간 브로드캐스트

### 관측과 부하 테스트
- Actuator, Micrometer 기반 메트릭과 Prometheus, Grafana 대시보드
- Loki 로그 파이프라인
- k6 부하 테스트
