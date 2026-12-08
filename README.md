# spring-devdoc

Swagger를 붙일 수 없는 환경(폐쇄망, 오래된 Spring MVC, 넥사크로)에서 쓰려고 만든 **로컬 전용 API 문서 화면**이다.
파일 몇 개만 프로젝트에 넣으면 `/devdoc/api.do`에서 엔드포인트 목록과 입력 필드를 보고, 그 자리에서 요청까지 보내 볼 수 있다.

![screenshot](docs/screenshot.png)

## 만든 이유

- 폐쇄망이라 Swagger UI 리소스(CDN, 외부 jar)를 받을 수 없었다.
- 넥사크로 프로젝트는 요청이 JSON이 아니라 `@ParamDataSet` XML 데이터셋이라, Swagger가 있어도 입력 형식을 제대로 못 보여 준다.
- 엔드포인트마다 "필수값이 뭐지?"를 확인하려고 화면 스크립트, 서비스, 매퍼를 매번 뒤지는 게 너무 귀찮았다.

## 기능

| 기능 | 설명 |
|---|---|
| 엔드포인트 자동 수집 | 실행 중인 스프링의 `RequestMappingHandlerMapping`을 읽어서 URL, HTTP 메서드, 컨트롤러 메서드를 나열 |
| 입력 형식 자동 인식 | 넥사크로 `@ParamDataSet` / `@ParamVariable`, 스프링 `@RequestBody`(JSON) / `@RequestParam` |
| VO 필드 표 | 부모 클래스 필드까지 포함해서 표시. `List<Vo>`는 "여러 건"으로 표시 |
| 필수값 표시 | `@RequestParam(required)`는 자동, VO 필드는 `DevDocSpec`에 등록한 값으로 표시 |
| 직접 보내 보기 | 형식에 맞는 샘플 요청(넥사크로 XML / JSON / 쿼리)을 채워 두고, 브라우저 로그인 쿠키 그대로 전송 |
| 검색 | 패키지, 클래스 이름, URL 일부, 폴더 경로(`com/example/board`) 아무거나 |
| 외부 의존성 없음 | HTML/CSS/JS를 한 장으로 직접 만든다. 넥사크로 jar 없이도 빌드된다 (어노테이션은 이름으로 감지) |
| 로컬 전용 | 접속지가 `127.0.0.1` / `::1`일 때만 열리고, 나머지는 404 |

## 사용법

### 1. 소스 넣기

`src/main/java/io/github/betadecay0/devdoc/` 아래 파일 5개를 프로젝트에 복사한다.
컴포넌트 스캔 범위 밖이면 패키지 이름을 프로젝트에 맞게 바꾸거나 `DevDocController`를 빈으로 등록하면 된다.

```java
@Bean
public DevDocController devDocController() {
    return new DevDocController();
}
```

요구 사항: Java 8 이상, Spring MVC 5.x, Servlet API (javax)

### 2. 열기

서버를 띄우고, 애플리케이션에 로그인한 **같은 브라우저**에서 연다.

```
http://localhost:8080/devdoc/api.do
http://localhost:8080/devdoc/api.do?q=board        # 검색
```

### 3. 필수값 등록 (선택)

VO 필드 중 뭐가 필수인지는 서비스 코드의 `if` 문 안에 있어서 실행 중에는 알 수가 없다.
그래서 한 번 확인한 건 `DevDocSpec`에 등록해 둔다. 등록하면 표에 빨간 줄로 표시되고, 샘플 요청에도 그 필드만 들어간다.

```java
@PostConstruct
public void devDocSpec() {
    DevDocSpec.add("/board/save.do", "게시글 저장",
            DevDocSpec.cols("title", "content"),   // 필수
            DevDocSpec.cols("fileId"),             // 선택
            "없음 (ErrorCode 0 이면 성공)",           // 응답
            "writerId 는 서버가 로그인 정보로 채움");  // 주의
}
```

등록 안 한 엔드포인트는 VO 필드 전체가 `?`로 나오고, 샘플 요청에 모든 필드가 들어간다.

## 동작 원리

```
GET /devdoc/api.do
  └ DevDocController
      ├ localhost 인지 확인 (아니면 404)
      ├ EndpointScanner
      │   ├ RequestMappingHandlerMapping.getHandlerMethods()
      │   ├ 파라미터 어노테이션 확인 (ParamDataSet / ParamVariable 은 이름으로, RequestBody / RequestParam)
      │   └ VO 필드를 리플렉션으로 수집 (부모 클래스 → 자식 순)
      └ DevDocPage : HTML 한 장 생성 (+ DevDocSpec 의 필수/선택 정보)
```

## 주의

- **운영 배포**: localhost에서만 열리긴 하는데, 운영 서버 앞에 프록시가 있으면 `getRemoteAddr()`가 127.0.0.1로 보일 수 있다. 운영에는 넣지 않거나 프로파일로 빈 등록을 막는 걸 추천.
- **CSRF**: Spring Security CSRF가 켜져 있으면 "보내기"의 POST 요청이 403이 난다. 로컬에서만 해당 경로를 빼거나 토큰을 헤더에 넣어야 한다.
- **필수값**: 자동으로 알 수 있는 건 `@RequestParam(required)`뿐이다. VO 필드는 `DevDocSpec`에 등록한 만큼만 정확하다.

## 테스트

```bash
mvn test
```

`src/test`에 예시 컨트롤러(`BoardController`)랑 테스트용 `@ParamDataSet` 어노테이션이 있다.
테스트를 돌리면 `target/devdoc-sample.html`에 화면이 저장된다.

## License

MIT
