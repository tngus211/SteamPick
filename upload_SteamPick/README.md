# SteamPick

예산(원화)을 입력하면 그 안에서 살 수 있는 스팀 할인 게임을 추천하고, 찜하고, 리뷰를 남기는 사이트.

- JSP / Servlet (Jakarta EE 10) + MySQL 8.0 + 외부 REST API 2종 (CheapShark, Steam Store `appdetails`, 둘 다 API 키 불필요)
- Java 17 이상, Tomcat 10.1 / 11 에서 동작

## 스팀과 다른 점 (차별 기능)

1. **예산 묶음 추천** (`/bundle`, `GET /api/games/bundle?budget=&count=`)
   - "이 예산으로 최대 N개(2~5) 산다면 평점 합이 가장 높은 조합"을 0/1 배낭 문제(Knapsack) 동적 계획법으로 계산 (`BundleService`)
   - 후보: 예산 안의 스팀 할인 게임 중 메타크리틱 높은 순 60개, 점수 70점 이상만 (메타크리틱이 없으면 평가 500개 이상인 스팀 긍정 비율)
   - 점수 높은 순으로 담는 단순 방법(그리디)보다 좋은 조합이면 화면에 비교 문구 표시
   - "조합 전체 찜하기" → 찜 목록에서 총액 vs 예산 확인으로 이어짐
2. **역대 최저가 + "지금 사도 될까?" 판단** (게임 상세)
   - CheapShark 의 역대 최저가와 날짜를 저장하고 지금 가격과 비교
   - 역대 최저가 이하 → "역대 최저가", 15% 또는 0.5달러 이내 → "최저가 근처", 그 외 → "기다려 보기"
3. **찜 목록 총액 vs 예산 비교**: 다 사면 얼마이고 예산보다 얼마 남는지/넘는지 표시
4. **추천순(Deal Rating)·메타크리틱 정렬**: 스팀 검색에는 없는 정렬

## 실행 방법

1. MySQL Workbench 에서 `db/steam_pick_db.sql` 전체 실행 (DB·테이블·샘플 데이터 생성)
   - 주의: 맨 위 `DROP DATABASE IF EXISTS steam_pick_db;` 때문에 기존 같은 이름 DB 는 지워지고 새로 만들어진다
2. `src/main/resources/config.properties` 의 `db.password` 를 본인 MySQL 비밀번호로 수정
   - 개발자 PC 에서는 `config.properties` 를 `1234` 로 두고, 사용자 폴더(`C:\Users\내계정\`)의
     `steampick-local.properties` 에 `db.password=진짜비밀번호` 를 적어 둔다.
     이 파일 값이 우선 적용되며, 프로젝트 밖에 있어서 제출 압축파일에 들어가지 않는다.
3. Eclipse: `File > Import > Maven > Existing Maven Projects` 로 이 폴더 가져오기
   → 프로젝트 우클릭 `Maven > Update Project`
4. Servers 탭의 Tomcat 에 SteamPick 추가 후 실행
5. http://localhost:8080/SteamPick/main 접속
6. 테스트 계정: `test1` / `test1234!` (또는 `test2` / `test1234!`)

> 이클립스 밖(메모장, 다른 도구)에서 파일을 고쳤다면 프로젝트 선택 후 **F5(새로고침)** → Tomcat **Restart** 해야 반영된다.

## 제출 압축파일 만들 때

- `target/` 폴더는 빌드 결과물이므로 빼고 압축한다 (압축을 풀었을 때 맨 위에 `pom.xml` 이 바로 보이도록)
- `src/main/resources/config.properties` 의 `db.password` 가 `1234` 인지 확인

## 구조

```text
controller  PageServlet(화면), MemberServlet(/member/*), GameApiServlet(/api/games/*),
            FavoriteApiServlet(/api/favorites/*), ReviewApiServlet(/api/reviews/*), BaseApiServlet(공통 오류 처리)
service     GameService(CheapShark+Steam 조합, 원화 재필터링, 60분 캐시), MemberService, FavoriteService, ReviewService
dao         MemberDAO, GameDAO, FavoriteDAO, ReviewDAO (전부 PreparedStatement)
dto         MemberDTO, GameDTO, ReviewDTO, FavoriteDTO
filter      EncodingFilter -> CsrfFilter -> LoginFilter (순서는 web.xml)
util        AppConfig, DBUtil, HttpApiUtil, JsonResponse, PasswordUtil, WebUtil, AppInitListener
```

## 명세서와 달라진 점

- `games.screenshots_json` 컬럼 추가: 캐시(60분 이내)에서 읽을 때도 스크린샷을 보여주기 위함
- `games.cheapest_price_usd`, `games.cheapest_price_date` 컬럼 추가: 역대 최저가 판단용
- 화면 `/bundle`, API `GET /api/games/bundle` 추가: 예산 묶음 추천
- 아이디는 영문 대소문자를 구분하지 않음 (가입·로그인 시 소문자로 바꿔 저장·조회), 비밀번호는 4자 이상
- 로그인 실패 시 "가입되지 않은 아이디"와 "비밀번호 틀림"을 구분해 안내 (가입 안 된 아이디면 회원가입 버튼 표시)
- `config.properties` 에 `http.user-agent` 추가: CheapShark 는 User-Agent 가 없거나 Java 기본값이면 요청을 거부함
- CSRF 토큰, SameSite=Lax 쿠키(선택 항목) 구현
- 의존성 버전: mysql-connector-j 9.3.0, gson 2.13.2 (MySQL 8.0 과 호환, 중간 프로젝트와 같은 버전)
- 목록은 최대 10페이지(240개)까지만 보여 준다 (CheapShark 는 수백 페이지를 돌려줌)
- 예산 환산은 달러 올림으로 요청한 뒤 원화 환산가가 예산을 넘는 게임을 서버에서 제거 (내림으로 요청하면 경계 가격 게임이 빠짐)
- 상세 조회 시 CheapShark·Steam 을 동시에 호출하고, 둘 다 성공했을 때만 `last_synced_at` 갱신
- 샘플 게임 3종은 가격·장르·설명을 SQL 에 미리 넣어 인터넷 없이도 시연 가능
