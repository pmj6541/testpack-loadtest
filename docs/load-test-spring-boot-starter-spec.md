# 부하 테스트 스타터(Spring Boot) — 구현 스펙

다른 프로젝트/에이전트가 본 문서만으로 개발을 수행할 수 있도록, 논의에서 확정·합의된 요구사항과 권장 설계를 정리한다.

---

## 1. 문서 목적·대상 독자

- **목적**: 여러 스프링 부트 백엔드에 **의존성 추가 + 어노테이션**만으로 부하 테스트 UI·실행·결과 표시를 제공하는 **재사용 라이브러리(스타터)** 구현.
- **독자**: 구현 담당 에이전트/개발자 (본 저장소 `ros2_builder`와 무관한 별도 레포에서 구현해도 됨).

---

## 2. 배경 및 제품 방향 (요약)

- **진단 서비스와 비즈니스 서비스 분리**가 가능하고 권장된다. 진단 도구는 대상 URL/빈을 **외부 관찰자**처럼 다룬다.
- **화이트박스**: 애플리케이션 컨텍스트 내 **메서드 직접 호출**로 동시성·처리량 등을 측정.
- **블랙박스**: **HTTP**로 엔드포인트를 호출해 네트워크·서블릿 스택·직렬화까지 포함한 측정.
- 두 모드는 **동일한 입력 파라미터(반복 횟수, 동시성, 지속 시간 등)**와 **동일한 결과 모델**(지표 DTO)을 공유하고, UI에서 **모드 선택으로 분기**한다.
- **동일 시나리오라도 화이트박스 수치가 더 유리한 것이 정상**이므로 리포트·UI에 **항상 모드(white/black)를 명시**한다.

---

## 3. 핵심 요구사항 (Must)

### 3.1 사용 방식

- 소비 애플리케이션은 가능한 한 **`어노테이션만`**으로 시나리오를 등록한다.
- 스프링 부트 **메인 애플리케이션 기동 시**, 스타터가 자동으로:
  - 어노테이션이 붙은 대상을 스캔·등록하고,
  - **기본 URI** (예: `/loadtest`)로 **정적 페이지(HTML/JS/CSS)** 를 제공하며,
  - 해당 UI에서 부하 옵션 입력 → 실행 → 결과(표·그래프, 필요 시 PDF)를 제공한다.
- **JSP 필수 아님**. 정적 리소스 + REST API로 구현해도 요구를 만족한다.

### 3.2 URI·정적 리소스

- 기본 경로: **`/loadtest`** (변경 가능하도록 **설정 프로퍼티**로 노출, 예: `loadtest.base-path=/loadtest`).
- `/loadtest` 접속 시 **단일 진입 정적 페이지**(또는 SPA) 제공.
- API는 동일 origin 하위 권장, 예: `/loadtest/api/...` (충돌 방지를 위해 `/loadtest` prefix 고정 권장).

### 3.3 어노테이션 — 두 종류 (의미 분리)

의미는 아래 두 축으로 **반드시 구분**한다. 이름은 구현 시 팀 규칙에 맞게 정하되, **역할은 동일**해야 한다.

| 역할 | 의미 | UI·정책에서의 활용 |
|------|------|-------------------|
| **테스트 가능(Load-testable)** | 이 메서드(또는 시나리오)는 부하 도구가 **호출해도 되는 후보**다. | 목록에 표시, 사용자가 선택해 실행 가능. |
| **테스트 필수(Load-test required)** | 릴리즈/회귀 관점에서 **반드시 검증해야 하는** 시나리오다. | 필수 배지, 누락 경고, (선택) CI 게이트 연동 등. |

**제안 식별자(예시, 구현 시 확정):**

- `@LoadTestable` — 테스트 가능
- `@LoadTestRequired` — 테스트 해야 함

**동시 부착**: 둘 다 붙이면 “필수이면서 노출된 시나리오”로 해석.

**부착 위치**: 기본은 **메서드 레벨**. 필요 시 클래스 레벨 기본값 + 메서드 오버라이드 패턴은 선택.

**블랙박스 URL**: 같은 시나리오에 HTTP 정보를 묶어야 하면, `@LoadTestable` (또는 별도 메타 어노테이션)에 **`httpMethod`, `path` 또는 `absoluteUrl`** 등 속성을 두거나, **설정 파일(YAML)로 시나리오 ID → URL 매핑**을 허용한다 (에이전트가 한 가지 방식으로 통일). **구현**: `path`/`httpMethod`가 비어 있으면 **동일 메서드의 Spring MVC 매핑**(`@GetMapping`, `@PostMapping`, `@RequestMapping` 등)과 **클래스 수준 `@RequestMapping` 접두**에서 자동 추론할 수 있다.

**화이트박스 인자(구현)**: 메서드에 파라미터가 있으면 **`invokeArgsJson`** 에 **JSON 배열** 문자열을 넣어 고정 인자를 넘긴다 (부하 시 동일 인자 반복). 비어 있으면 **무인자 메서드만** 등록된다. 복잡한 도메인 객체는 JSON 역직렬화 가능한 형태로 맞추거나, 별도 팩토리 빈·설정 매핑으로 확장할 수 있다.

### 3.4 실행 모드

- UI에서 **화이트박스 / 블랙박스** 선택.
- 백엔드는 **서로 다른 Executor**로 분기하되, **결과는 공통 지표 모델**로 집계한다.

### 3.5 보안 (화이트박스 특히)

- 화이트박스는 **임의 빈 메서드 호출**로 이어질 수 있으므로:
  - **프로덕션 기본 비활성** 또는 **전용 프로필/플래그** (`loadtest.enabled=false` 기본 등).
  - **어노테이션이 붙은 메서드만** 호출 허용(화이트리스트).
  - (선택) 인증·내부망만 허용, Rate limit.
- **JSP/정적 UI 노출도** 동일한 게이트 적용.

### 3.6 접근 제한 (관리자 전용, 구현)

웹 배포 후 **누구나 부하 테스트 UI/API에 접속하지 못하도록** 하려면 `loadtest.security` 로 **`loadtest.base-path` 이하만** 별도 인증을 건다.

| 프로퍼티 | 설명 |
|----------|------|
| `loadtest.security.enabled` | `true` 일 때만 인증 적용. 기본은 `false`(미적용). |
| `loadtest.security.mode` | `BASIC` — HTTP Basic(브라우저 로그인 창). `TOKEN` — Bearer / 헤더 토큰(스크립트·CI). |
| `loadtest.security.username` | BASIC 전용. 기본 `admin`. |
| `loadtest.security.password` | **BASIC 전용. 비어 있으면 기동 실패.** 운영에서는 반드시 강한 값으로 설정. |
| `loadtest.security.token` | **TOKEN 전용. 비어 있으면 기동 실패.** 긴 무작위 문자열 권장. |

**비밀번호(BASIC) 세팅 예시** — `application.properties`:

```properties
loadtest.security.enabled=true
loadtest.security.mode=BASIC
loadtest.security.username=admin
loadtest.security.password=여기에-강한-비밀번호
```

**비밀번호(BASIC) 세팅 예시** — `application.yml`:

```yaml
loadtest:
  security:
    enabled: true
    mode: BASIC
    username: admin
    password: "여기에-강한-비밀번호"
```

YAML에서는 `:`·`@` 등이 들어가면 **반드시 따옴표**로 감싼다.

**환경 변수로 넣기** (저장소에 평문을 넣지 않을 때 권장):

- Spring Boot 완화 바인딩: `LOADTEST_SECURITY_PASSWORD` 또는 `LOADTEST_SECURITY_USERNAME` 처럼 **대문자 + 밑줄**로 설정 가능하다.
- 또는 실행 시: `-Dloadtest.security.password=...` (CI 시크릿 변수에만 두기).

**토큰(TOKEN) 세팅 예시**:

```properties
loadtest.security.enabled=true
loadtest.security.mode=TOKEN
loadtest.security.token=긴-무작위-문자열
```

호출 시 `Authorization: Bearer <토큰>` 또는 `X-LoadTest-Token: <토큰>` 헤더를 붙인다.

**주의**: 비밀번호·토큰은 Git에 커밋하지 말고, 운영은 **환경 변수·시크릿 스토어**로 주입한다. 역프록시(Nginx 등)에서만 Basic을 처리하는 방식과 병행할 수 있다.

### 3.7 블랙박스 REST 전략·데이터 안전

블랙박스는 **실제로 기동 중인 애플리케이션의 HTTP 엔드포인트**를 호출한다. **모의(mock) 서버가 아니면** DB·외부 시스템에 **그대로 반영**될 수 있다.

**지원 HTTP 메서드(블랙박스)**: **GET, POST, PATCH** 만 지원한다. **DELETE·PUT** 은 데이터 삭제·전면 갱신 위험이 있어 **이 패키지의 블랙박스 부하에서는 지원하지 않는다.** 동일 메서드는 **화이트박스**에서 메서드 직접 호출로 부하는 것은 가능하다.

| 구분 | 전략 |
|------|------|
| **GET** | 본문 없음. 쿼리는 `path`에 `?key=value` 형태로 포함. (읽기 전용이라도 **부하로 캐시·로그·과금**에 영향 가능) |
| **POST / PATCH** | `@LoadTestable`의 **`bodyJson`** 으로 UTF-8 본문 전달. 기본 `Content-Type` 은 `application/json`이며 **`bodyContentType`** 으로 변경 가능. 본문이 비어 있으면 빈 본문으로 전송. |
| **PUT / DELETE (블랙박스)** | **미지원** — 목록에도 블랙박스 시나리오로 나오지 않는다. |
| **화이트박스 인자** | HTTP와 별개. **`invokeArgsJson`** 으로 메서드 인자만 고정. |

**일반 안전**: 운영에서는 `loadtest.enabled=false` 등으로 비활성, 스테이징·전용 DB, 접근 제한을 조합한다.

---

## 4. 권장 아키텍처

### 4.1 모듈·패키징

| 모듈 | 역할 |
|------|------|
| `loadtest-core` | 어노테이션 정의, 스캐너, 실행기(화이트/블랙), **결과 DTO·JSON 스키마**, (선택) PDF 빌더 인터페이스 |
| `loadtest-spring-boot-starter` | Auto-configuration, `WebMvc` 정적 리소스 매핑, REST 컨트롤러, 프로퍼티 바인딩, `classpath` 내 UI 정적 파일 |

소비 앱은 **`loadtest-spring-boot-starter` 단일 의존성**을 권장.

### 4.2 스프링 부트 자동구성

- `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 에 자동 구성 클래스 등록.
- `@ConditionalOnProperty` / `@ConditionalOnWebApplication` 등으로 **웹 앱에서만** 활성화.
- 기동 완료 후(`ApplicationReadyEvent` 등) 또는 `BeanFactory` 단계에서 **후보 빈 스캔**: `@LoadTestable` / `@LoadTestRequired` 가 붙은 메서드 수집 → **등록 레지스트리**에 보관.

### 4.3 정적 UI 배치 (JAR 내)

- `META-INF/resources/...` 또는 `classpath:/static/loadtest-ui/` 등 **부트가 서빙하기 쉬운 경로**에 HTML/JS/CSS 배치.
- `ResourceHandlerRegistry` 또는 부트 기본 정적 규칙과 **`/loadtest` prefix** 정합성 유지.

### 4.4 JSP 관련 (비권장 사유만 기록)

- **실행 가능 fat jar** 환경에서 JSP는 공식적으로 제약·비권장인 경우가 많고, 중첩 JAR에서 Jasper 경로 이슈가 잦음.
- **WAR + Tomcat** 일관 배포라면 JSP도 가능하나, **범용 스타터** 목표에는 **정적+REST** 또는 **Thymeleaf**가 유지보수에 유리.

---

## 5. 기능 상세 (Should)

### 5.1 UI 입력

- 시나리오 선택(등록된 메서드/시나리오 ID).
- 모드: white / black.
- 파라미터: **총 요청 수 또는 지속 시간**, **동시성(스레드/가상 스레드)**, 타임아웃 등.
- (선택) HTTP 헤더·바디 템플릿 — 블랙박스 확장.

### 5.2 결과

- **그래프**: 브라우저 차트 라이브러리(예: Chart.js) + 서버는 JSON만 제공해도 됨.
- **PDF**: 서버에서 요약 리포트 생성(OpenHTMLtoPDF, Flying Saucer 등) 또는 클라이언트 인쇄. **동일 결과 DTO**를 입력으로 사용.

### 5.3 지표 (공통 모델 예시 — 구현 시 구체화)

- 성공/실패 건수, 오류율
- 지연: min/max/mean, **p50, p95, p99** (가능하면)
- 처리량 (RPS 등)
- 샘플 에러 메시지(민감 정보 마스킹)
- 실행 메타: 시각, 모드, 버전, 시나리오 ID

---

## 6. 명시적 비목표 (이번 스펙에서 생략 가능)

- 대상 사이트 **링크만으로 LLM이 기능 추론** (LLM은 별도 파이프라인; URL만으로는 불충분).
- Cursor API를 **범용 LLM 대체**로 사용 (진단 앱 백엔드 LLM은 OpenAI/Anthropic 등 직접 연동이 일반적).
- 프로덕션 무인증 공개 노출.

---

## 7. 소비 앱 통합 체크리스트 (에이전트 검증용)

1. `pom.xml` / `build.gradle` 에 스타터 의존성 추가.
2. `application.properties` 에 `loadtest.enabled=true` (또는 합의된 프로퍼티) 및 **개발/스테이징 프로필**에서만 켜기.
3. 테스트 대상 서비스 메서드에 `@LoadTestable`, 필요 시 `@LoadTestRequired` 부착.
4. 블랙박스 시나리오: URL 매핑이 어노테이션 속성인지 YAML인지 **스펙대로** 설정.
5. 앱 기동 후 `http://localhost:{port}/loadtest` 접속 → 목록·실행·결과 확인.
6. 프로덕션 프로필에서 **UI/API 비활성** 확인.
7. 운영에서 부하 테스트를 켤 경우 **`loadtest.security.enabled=true`** 및 **BASIC 비밀번호 또는 TOKEN** 설정·비밀 **미커밋** 확인.

---

## 8. 구현 우선순위 제안

1. 어노테이션 2종 + 스캐너 + 인메모리 레지스트리  
2. `/loadtest` 정적 페이지 + 시나리오 목록/실행 REST  
3. 화이트박스 Executor (스레드 풀, 공통 지표 수집)  
4. 블랙박스 Executor (`HttpClient`/`WebClient`)  
5. 간단 차트 JSON + UI  
6. PDF (선택)  
7. 보안 게이트·문서화  

---

## 9. 용어

- **화이트박스**: 메서드 직접 호출 부하.  
- **블랙박스**: HTTP 부하.  
- **스타터**: Spring Boot Auto-configuration 을 포함한 재사용 JAR.  

---

본 문서는 대화 기준으로 정리되었으며, 구현 세부(정확한 프로퍼티 키, 패키지명, 어노테이션 최종 명칭)는 레포지토리 컨벤션에 맞게 확정하면 된다.
