# Blog

게시판을 주제별로 구성하고, 글을 발행하고, 댓글로 소통할 수 있는 개인 블로그입니다. 현재 개발 중입니다.

## 빌드 방법

JDK 17, Node.js 22, npm이 필요합니다. 각 명령 블록은 저장소 루트에서 시작합니다.

### 백엔드

```sh
cd backend
./gradlew bootJar
```

실행 가능한 JAR는 `backend/build/libs/`에 생성됩니다.

### 프론트

```sh
cd frontend
npm ci
npm run build
```

빌드 결과는 `frontend/.next/`에 생성됩니다.

## 기술 스택

![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Next.js](https://img.shields.io/badge/Next.js-000000?style=for-the-badge&logo=nextdotjs&logoColor=white)
![React](https://img.shields.io/badge/React-20232A?style=for-the-badge&logo=react&logoColor=61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?style=for-the-badge&logo=redis&logoColor=white)

- 백엔드 — Java 17, Spring Boot, Spring Security, Spring Data JPA, Gradle
- 프론트 — TypeScript, Next.js, React, Bootstrap, Tiptap
- 데이터베이스 및 세션 — SQLite, Drizzle ORM, Redis
- 스키마 마이그레이션 — Python, Alembic, SQLAlchemy
- CAPTCHA — hCaptcha, Cloudflare Turnstile
