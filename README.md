# testpack — Spring Boot 부하 테스트 스타터

**저장소:** [github.com/pmj6541/testpack-loadtest](https://github.com/pmj6541/testpack-loadtest)

Spring Boot 애플리케이션에 **의존성 하나**와 **`@LoadTestable` 어노테이션**을 더하면, 브라우저에서 부하 테스트를 실행하고 지연·처리량 등을 확인할 수 있는 **재사용 라이브러리**입니다.

---

## 이 라이브러리로 할 수 있는 것

- **웹 UI**에서 시나리오 선택 → 반복 횟수·동시성 입력 → 실행 → 결과(JSON·차트·체감 등급)
- **화이트박스**: 스프링 빈 메서드를 **직접 호출**해 JVM 안쪽 비용 측정
- **블랙박스**: 같은 앱에 **HTTP 요청**을 보내 서블릿·직렬화까지 포함한 경로 측정
- **운영 안전**: 기본은 비활성, 경로·인증·블랙박스 메서드 정책 등을 설정으로 제어

자세한 설계·비목표는 [`docs/load-test-spring-boot-starter-spec.md`](docs/load-test-spring-boot-starter-spec.md)를 참고하세요.

---

## 모듈 구조

| 모듈 | 설명 |
|------|------|
| **loadtest-core** | `@LoadTestable`, `@LoadTestRequired`, 공통 모델(요청/응답 등) |
| **loadtest-spring-boot-starter** | 자동구성, REST API, UI, 실행기 — **앱에 넣을 것은 이 모듈** |
| **testpack-demo** | 스타터 사용 예시 실행용 샘플 앱 |

**Maven `groupId`:** `io.testpack`. **Java 패키지:** 부하 테스트 API는 `io.testpack.loadtest.*`, 데모 앱은 `io.testpack.demo.*` — 이후 단위·통합 테스트 모듈도 같은 `io.testpack` 아래에 `unittest`, `integration` 등으로 확장할 수 있습니다.

**로고:** 저장소 기준 [`docs/assets/TestPack_logo.png`](docs/assets/TestPack_logo.png) 가 TestPack 공식 마크입니다. `loadtest.enabled=true` 일 때 UI 상단·브라우저 탭(파비콘)은 `{base-path}/testpack-logo.png` 로 같은 이미지를 제공합니다.

---

## 요구 사항

- **Java 17** 이상 (부모 POM 기준은 17)
- **Spring Boot 3.x** (`spring-boot-starter-web`과 함께 사용; 부모 POM은 3.4.x 계열)

---

## 빠른 시작

### 1. 의존성

```xml
<dependency>
  <groupId>io.testpack</groupId>
  <artifactId>loadtest-spring-boot-starter</artifactId>
  <version>1.0.0</version>
</dependency>
```

로컬에서 먼저 빌드한 경우, 저장소 루트에서:

```bash
mvn install
```

### 2. 설정

```properties
# 부하 테스트 기능 켜기 (기본 false — 프로덕션에서는 끄는 것을 권장)
loadtest.enabled=true

# UI·API 기본 경로 (기본값 /loadtest)
loadtest.base-path=/loadtest
```

### 3. 시나리오 등록

대표적인 두 가지 패턴입니다.

**블랙박스(HTTP)** — 컨트롤러에 Spring MVC 매핑과 함께:

```java
@LoadTestable(name = "헬스")
@GetMapping("/api/health")
public String health() {
  return "ok";
}
```

`path` / `httpMethod`는 **비워도** 됩니다. 같은 메서드의 `@GetMapping` / `@PostMapping` 등에서 **자동 추론**합니다.

**화이트박스(직접 호출)** — `@Service` 빈의 **무인자** 메서드, 또는 `invokeArgsJson`으로 인자 고정:

```java
@Service
public class OrderService {

  @LoadTestable(name = "주문 조회 샘플")
  public OrderDto find(String id) { ... }  // 인자 있으면 invokeArgsJson 필요

  @LoadTestable(invokeArgsJson = "[\"demo-id\"]")
  public OrderDto find(String id) { ... }
}
```

화이트박스 **목록**에는 `@Service`에 붙은 시나리오만 나옵니다.

### 4. 브라우저에서 열기

앱 기동 후:

```text
http://localhost:{포트}{loadtest.base-path}/
```

예: `http://localhost:8080/loadtest/`

---

## 화이트박스 vs 블랙박스

| | 화이트박스 | 블랙박스 |
|---|------------|----------|
| **무엇을 측정** | 빈 메서드 `invoke` 한 번의 시간 | HTTP 왕복 시간 |
| **특징** | 웹 스택을 타지 않아 수치가 유리한 편이 **정상** | 실제 URL 호출에 가깝다 |
| **목록 조건** | `@Service` + `@LoadTestable` | URL이 있고, 아래 HTTP 정책을 만족 |

UI에서 모드를 바꾸면 같은 시나리오 ID라도 **실행 경로만** 달라집니다.

---

## 블랙박스 HTTP 메서드 정책

이 패키지의 **블랙박스 부하는 `GET`, `POST`, `PATCH`만** 지원합니다.

- **DELETE·PUT**은 실데이터 삭제·전면 갱신 위험이 있어 **블랙박스에서는 지원하지 않습니다.**
- 동일 메서드의 **화이트박스**(메서드 직접 호출)는 **DELETE/PUT이어도** 가능합니다.

요청 본문이 필요하면 `@LoadTestable`의 **`bodyJson`**, `bodyContentType`(기본 `application/json`)을 사용합니다. GET은 본문을 붙이지 않습니다(쿼리는 `path`에 `?a=1` 형태).

---

## 보안 (선택)

기본은 인증 없음입니다. 배포 환경에서 **관리자만** 쓰려면 `loadtest.security.*` 로 `loadtest.base-path` 이하에만 별도 인증을 걸 수 있습니다. 상세 동작은 [스펙 문서 §3.6](docs/load-test-spring-boot-starter-spec.md)을 참고하세요.

### 설정 예시 (비밀번호는 파일에 두지 않기)

`application.properties`에는 **플래그와 모드만** 두고, **비밀번호·토큰 값은 커밋하지 않습니다.** Spring Boot는 같은 속성을 **환경 변수**로도 바인딩합니다.

```properties
loadtest.security.enabled=true
loadtest.security.mode=BASIC
loadtest.security.username=admin
# 비밀번호는 아래 환경 변수로만 주입 (properties에 평문 금지 권장)
```

| properties 키 | 환경 변수 (일반적인 relaxed binding) |
|----------------|--------------------------------------|
| `loadtest.security.password` | `LOADTEST_SECURITY_PASSWORD` |
| `loadtest.security.token` | `LOADTEST_SECURITY_TOKEN` |
| `loadtest.security.username` | `LOADTEST_SECURITY_USERNAME` |

TOKEN 모드(`loadtest.security.mode=TOKEN`)를 쓰면 CI·스크립트에 적합합니다. **`.env` 파일은 Spring Boot가 기본으로 읽지 않습니다.** Docker Compose의 `env_file`, IDE 실행 설정, 호스트 OS 환경 변수, Kubernetes Secret 등으로 **실행 환경에만** 넣는 방식이 보편적입니다.

개발 전용으로 인증이 필요 없으면 `loadtest.security.enabled` 를 켜지 않아도 됩니다.

---

## 빌드·데모 실행

```bash
mvn verify
```

샘플 앱만 실행:

```bash
cd testpack-demo
mvn spring-boot:run
```

---

## Maven 배포 (라이브러리)

### 저장소에 이미 들어 있는 것

- 부모 POM: **`distributionManagement`**(Sonatype Central Portal URL), **`LICENSE`**(Apache 2.0), **라이선스·SCM·개발자** 메타데이터(저장소: [testpack-loadtest](https://github.com/pmj6541/testpack-loadtest))
- **`maven-source-plugin` / `maven-javadoc-plugin`**: `verify` 시 sources·javadoc JAR 생성(Central 관례)
- **`testpack-demo`**: `maven-deploy-plugin` **skip** — 샘플 앱은 `deploy` 대상에서 제외
- **프로파일 `sign`**: GPG 서명(`maven-gpg-plugin`)
- **프로파일 `central-publish`**: [Central Publishing Maven Plugin](https://central.sonatype.org/publish/publish-portal-maven/)
- **CI**: `.github/workflows/ci.yml` — JDK 17로 `mvn clean verify`

### 배포되는 아티팩트

| 모듈 | `mvn deploy` |
|------|----------------|
| `loadtest-core` | 배포됨 |
| `loadtest-spring-boot-starter` | 배포됨 |
| `testpack-demo` | **스킵** (사내 전용으로 데모까지 올리려면 `testpack-demo/pom.xml` 의 `maven-deploy-plugin` skip 제거) |

### 로컬만 쓸 때

```bash
mvn clean install
```

### Maven Central에 올릴 때 (요약 명령)

1. **릴리스 버전**으로 올리려면 루트 `pom.xml` 및 각 모듈의 `<version>` 을 `1.0.0` 같은 **비-SNAPSHOT**으로 바꾼 뒤 태그를 권장합니다.
2. **GPG 키** 생성·공개키 업로드(keyserver)는 [Central 가이드](https://central.sonatype.org/publish/publish-guide/) 참고.
3. **`~/.m2/settings.xml`** 에 Sonatype(또는 Central Portal)에서 발급한 **토큰**으로 서버 `central` 정의(공식 문서의 `server id` 와 부모 POM의 `distributionManagement` / 플러그인 `publishingServerId` 가 **일치**해야 함).
4. 배포 예시:

```bash
mvn clean deploy -Pcentral-publish,sign
```

(첫 배포·토큰·GPG는 아래 **당신이 해야 할 일** 참고.)

### 사내 Nexus / Artifactory만 쓸 때

- `distributionManagement` 의 `<url>` 을 **사내 저장소 주소**로 바꾸고, `<id>` 를 `settings.xml` 의 `<server><id>` 와 맞춥니다.
- Central 전용 플러그인은 쓰지 않아도 되므로 **`central-publish` 프로파일 없이** `mvn deploy` 만으로도 됩니다(인증·URL만 맞으면 됨).

---

## 배포 전에 당신이 해야 할 일

아래는 **저장소에 커밋할 수 없거나**, **계정이 필요**한 작업입니다.

| 항목 | 설명 |
|------|------|
| **POM의 SCM** | 루트 `pom.xml` 의 `<url>`, `<scm>` 은 [저장소](https://github.com/pmj6541/testpack-loadtest) 기준으로 맞춰 두었습니다. 포크·이전 시 동일 항목만 수정하면 됩니다. |
| **그룹 ID `io.testpack`** | Maven Central에 처음이면 [Sonatype Central](https://central.sonatype.com/)에서 **namespace(좌표) 소유 확인** 절차를 밟습니다. 다른 그룹 ID로 바꿀 경우 POM 전체 `groupId` 도 함께 수정합니다. |
| **`settings.xml` 자격 증명** | Sonatype에서 발급한 **사용자 토큰**을 `~/.m2/settings.xml` 의 `<servers><server><id>central</id>…` 에 넣습니다. **이 파일은 Git에 올리지 마세요.** |
| **GPG 키** | Central 릴리스는 보통 **아티팩트 GPG 서명**이 필요합니다. 키 생성·공개키 등록은 [가이드](https://central.sonatype.org/publish/publish-guide/)를 따릅니다. CI에서 배포할 경우 **시크릿**으로 키를 넣고 `gpg import` 등 별도 파이프라인이 필요합니다. |
| **릴리스 버전·태그** | 예: `1.0.0`처럼 **의미 있는 버전 번호**와 Git **tag** 정책은 팀 규칙에 맞게 정합니다. |
| **GitHub Actions** | 저장소를 GitHub에 두면 push 시 CI가 돕니다. **다른 호스트**만 쓰면 같은 JDK 17 + `mvn verify` 를 해당 CI에 복제하면 됩니다. |

---

## 설정 요약

| 프로퍼티 | 기본 | 설명 |
|----------|------|------|
| `loadtest.enabled` | `false` | `true`일 때만 UI·API 활성 |
| `loadtest.base-path` | `/loadtest` | UI·REST 접두 경로 |
| `loadtest.security.*` | 비활성 | BASIC / TOKEN 등 (선택) |

---

## 주의 사항

- 부하 테스트는 **실제로 동작 중인 애플리케이션**에 부하를 겁니다. **스테이징·개발** 용도를 권장합니다.
- 블랙박스는 **로컬 루프백 HTTP**로 동작합니다. 외부 클라이언트·CDN 부하는 재현하지 않습니다.
- `id` / `name`은 **필수 아님**. 비우면 `클래스명.메서드명` 등으로 자동 채웁니다.
