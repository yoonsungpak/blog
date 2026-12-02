# Blog

Spring Boot와 Next.js로 구성한 개인 블로그입니다. Spring Data JPA는 회원, 게시판, 게시글, 첨부파일 정보를 SQLite에 저장합니다. Next.js는 Drizzle로 같은 DB를 읽기 전용으로 조회하고, 로그인 세션은 Redis에 저장합니다.

## 구현 현황

- 홈에서 공개 게시글을 볼 수 있고, 게시판별 목록과 글 상세 화면에서 저장된 게시글을 조회할 수 있습니다.
- 작성자와 관리자는 `/write`에서 글을 작성할 수 있습니다. 글 수정 화면에서는 제목과 본문을 수정하고 게시판을 옮길 수 있습니다. 수정·삭제 권한은 서버에서 확인합니다.
- 작성·수정 화면에서 이미지와 일반 첨부파일을 여러 개 추가할 수 있습니다. 이미지는 본문에 표시되고, 일반 파일은 다운로드 링크로 삽입됩니다.
- 회원가입, 로그인, 로그아웃을 지원하며 마이페이지(`/mypage`)에서 닉네임과 비밀번호를 변경할 수 있습니다.
- 관리자 화면(`/admin`)에서 사용자 역할과 비밀번호를 변경할 수 있습니다. 게시판과 카테고리를 생성·수정·삭제하고 표시 순서를 바꿀 수 있습니다.

## 로컬 실행

JDK 17, Node.js 22 이상, npm, Redis, Python 3.10 이상이 필요합니다. 아래 명령은 각각 저장소 루트에서 시작하는 별도 터미널에서 실행합니다.

**DB 마이그레이션**

처음 실행하거나 새 리비전을 배포할 때 서버를 시작하기 전에 저장소 루트에서 실행합니다.
기존 DB를 갱신할 때는 먼저 SQLite 백업을 만듭니다. Alembic은 기본적으로 저장소 루트의 `database.db`를 사용합니다.

```sh
python -m pip install -r requirements.txt
python -m alembic upgrade head
python -m alembic check
```

다른 DB 파일은 `BLOG_MIGRATION_DATABASE_URL`에 `sqlite:///...` URL로 지정합니다. 백엔드의 JDBC URL과 프런트엔드의 `SQLITE_DB_PATH`도 같은 파일을 가리켜야 합니다.
초기 리비전은 빈 DB에 테이블을 만듭니다. 이미 테이블이나 이전 리비전 이력이 있는 DB에는 초기 리비전을 바로 적용할 수 없으므로, 기존 데이터 이관 절차를 먼저 정해야 합니다.
스키마 변경 시 `alembic/models/`와 JPA 매핑을 함께 갱신하고, 이전 리비전까지 적용된 테스트 DB에서 `python -m alembic revision --autogenerate -m "변경 내용"`으로 후보 리비전을 생성합니다. 생성된 리비전의 제약과 데이터 변환을 검토한 뒤 적용합니다.

**Redis**

이미 로컬 Redis가 실행 중이면 이 단계는 생략합니다.

```sh
redis-server --bind 127.0.0.1 --port 6379
```

**백엔드**

백엔드는 시작할 때 Hibernate로 스키마를 검증합니다. 아래 JDBC URL을 사용하면 `backend`에서 실행해도 저장소 루트의 `database.db`를 사용합니다.

```sh
cd backend
SPRING_PROFILES_ACTIVE=dev SPRING_DATASOURCE_URL=jdbc:sqlite:../database.db bash gradlew bootRun
```

Windows PowerShell에서는 아래 명령을 사용합니다.

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:SPRING_DATASOURCE_URL = "jdbc:sqlite:../database.db"
.\gradlew.bat bootRun
```

**프런트엔드**

```sh
cd frontend
npm ci
npm run dev
```

브라우저에서 [localhost:3000](http://localhost:3000)을 엽니다. Next.js는 `/api/*` 요청을 `localhost:3001`로 전달합니다. [`/api/health`](http://localhost:3000/api/health)에서 백엔드 연결을 확인할 수 있습니다.

프런트엔드 포트를 바꾸려면 저장소 루트의 `.env` 또는 `frontend/.env`에 `FRONTEND_PORT=3100`처럼 지정하세요. `npm run dev`와 `npm run start`에 모두 적용됩니다. 우선순위는 명령줄의 `--port`, 실행 환경의 `FRONTEND_PORT`와 `PORT`, `frontend/.env`, 루트 `.env`, 기본값 `3000` 순입니다.

프런트의 기본 SQLite 경로는 `frontend` 기준 `../database.db`입니다. 다른 파일을 쓰려면 프런트에 `SQLITE_DB_PATH`를 지정하고 백엔드의 JDBC URL도 같은 파일로 맞춥니다. 프런트의 기본 Redis 주소는 `redis://127.0.0.1:6379`이며 `REDIS_URL`로 변경할 수 있습니다. 두 서버는 같은 Redis와 세션 네임스페이스 `blog:session`을 사용해야 합니다.

운영에서는 브라우저가 접속하는 프런트엔드 주소에 HTTPS를 사용합니다. 세션 쿠키 `sid`에는 `Secure`, `HttpOnly`, `SameSite=Lax`, `Path=/`가 적용됩니다. 로컬 HTTP 개발용 `dev` 프로필에서는 `Secure`를 해제합니다.

## 자동화 방지 확인

회원가입에는 hCaptcha를, 로그인·글 등록·비회원 댓글 등록에는 Cloudflare Turnstile을 사용합니다. 제출할 때 검증을 실행하고 백엔드에서 발급처에 토큰을 확인합니다.

- 프론트 빌드 환경에는 `NEXT_PUBLIC_HCAPTCHA_SITE_KEY`와 `NEXT_PUBLIC_TURNSTILE_SITE_KEY`를 설정합니다.
- 백엔드 환경에는 `HCAPTCHA_SITE_KEY`, `HCAPTCHA_SECRET`, `TURNSTILE_SECRET`을 설정합니다. hCaptcha 사이트 키는 프론트와 같은 값을 사용합니다.
- 운영 환경에서는 `CAPTCHA_REQUIRED=true`를 설정해 백엔드 비밀 키가 빠졌을 때 제출을 거절하도록 합니다. 로컬에서 키 없이 개발할 때는 기본 설정으로 실행할 수 있습니다.
- Cloudflare에서 Turnstile 위젯 유형을 Managed로 설정하면 필요한 경우에만 방문자에게 상호작용을 요청합니다.
- 로컬에서 검증 흐름을 시험하려면 `.env.example`의 공개 테스트 키를 사용하세요. 서버를 각각의 폴더에서 실행하는 경우 `NEXT_PUBLIC_*`는 `frontend/.env`에, 나머지는 `backend/.env`에 넣습니다. 운영 모드에서는 이 테스트 비밀 키가 거절됩니다.

## 첨부파일

- `POST /api/attachments`는 파일 하나를 `multipart/form-data`로 받습니다. `file`에 파일을 담고 `isImage`로 이미지와 일반 파일을 구분합니다. 일반 첨부파일은 글당 최대 5개, 합계 50 MB입니다. 본문 이미지는 이 한도에서 제외되며 파일당 최대 10 MB입니다. 용량은 1 MB를 1,048,576바이트로 계산합니다.
- 업로드한 파일은 `GET /api/attachments/{id}`로 조회합니다. 게시글에 첨부한 파일의 접근 권한은 게시판 공개 여부와 사용자 권한에 따라 결정됩니다.
- 파일은 백엔드 실행 디렉터리의 `uploads/`에 저장됩니다. 위 실행 예시에서는 `backend/uploads/`이며, Spring 설정의 `blog.attachments.storage-directory` 속성으로 변경할 수 있습니다.

## 로컬 관리자 계정

회원가입한 계정의 기본 역할은 `VISITOR`입니다. 첫 관리자 계정은 로컬 개발 DB에서 역할을 바꿔 설정합니다. 저장소 루트에서 `your_username`을 실제 아이디로 바꿔 실행하세요.

```sh
sqlite3 database.db "UPDATE users SET role = 'ADMIN' WHERE username = 'your_username' AND deleted_at IS NULL;"
```

## 검증

저장소 루트에서 실행합니다.

```sh
(cd backend && bash gradlew test)
(cd frontend && npm run lint && npm run build)
```

## 릴리스 패키지

GitHub Release에는 공통 백엔드 JAR와 Windows, macOS, Linux용 프런트엔드 아카이브가 첨부됩니다. 파일 이름의 OS와 CPU 아키텍처가 실행 환경과 일치하는 아카이브를 풀고, Node.js 22에서 `node --env-file-if-exists=.env server.js`를 실행합니다. 패키지의 `.env`에서는 `PORT`로 실행 포트를, `SQLITE_DB_PATH`와 `REDIS_URL`로 운영 데이터 연결을 설정할 수 있습니다.

프런트엔드 CAPTCHA 공개 키는 빌드에 포함됩니다. 릴리스 빌드에 적용할 키는 GitHub Actions 저장소 변수 `NEXT_PUBLIC_HCAPTCHA_SITE_KEY`, `NEXT_PUBLIC_TURNSTILE_SITE_KEY`에 지정합니다.

## 라이선스

[GNU Affero General Public License v3.0](LICENSE)
