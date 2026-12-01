"use client";

import { type SubmitEvent, useRef, useState } from "react";
import styles from "./AuthForm.module.css";
import { useRouter } from "next/navigation";
import { getSafeRedirect } from "./getSafeRedirect";
import { CaptchaError, getSubmissionCaptchaHeaders } from "./submissionCaptcha";

export default function RegisterForm() {
    const router = useRouter();
    const captchaContainer = useRef<HTMLDivElement>(null);
    const [pending, setPending] = useState(false);

    async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending) return;

        const data = new FormData(event.currentTarget);
        const username = String(data.get("username") ?? "").trim().toLowerCase();
        const nickname = String(data.get("nickname") ?? "").trim();
        const password = data.get("password");
        const passwordConfirmation = data.get("passwordConfirmation");

        if (!username) {
            return alert("아이디를 입력해주세요.");
        }

        if (!nickname) {
            return alert("닉네임을 입력해 주세요.");
        }

        if (!password) {
            return alert("비밀번호를 입력해주세요.");
        }

        if (password != passwordConfirmation) {
            return alert("비밀번호 재확인이 일치하지 않습니다.");
        }

        setPending(true);
        try {
            const res = await fetch("/api/auth/register", {
                method: "POST",
                redirect: "error",
                headers: {
                    "Content-Type": "application/json",
                    ...await getSubmissionCaptchaHeaders(captchaContainer.current, "hcaptcha"),
                },
                body: JSON.stringify({
                    username: username,
                    nickname: nickname,
                    password: password,
                })
            });

            if (!res.ok) {
                const data = await res.json();
                return alert(data.message);
            }
        } catch (error) {
            return alert(error instanceof CaptchaError ? error.message : "회원가입 요청을 완료하지 못했습니다.");
        } finally {
            setPending(false);
        }

        alert("회원가입이 완료되었습니다.");
        const target = getSafeRedirect(window.location.search);
        const query = target ? new URLSearchParams({ redirect: target }) : null;
        router.replace(query ? `/login?${query}` : "/login");
    }

    return (
        <form className="d-grid gap-3" aria-labelledby="register-title" method="post" onSubmit={handleSubmit}>
            <div>
                <label className="form-label" htmlFor="register-username">아이디</label>
                <input className="form-control" id="register-username" name="username" type="text" autoComplete="username" />
            </div>
            <div>
                <label className="form-label" htmlFor="register-nickname">닉네임</label>
                <input className="form-control" id="register-nickname" name="nickname" type="text"
                    autoComplete="nickname" maxLength={255} required />
            </div>
            <div>
                <label className="form-label" htmlFor="register-password">비밀번호</label>
                <input className="form-control" id="register-password" name="password" type="password" autoComplete="new-password" />
            </div>
            <div>
                <label className="form-label" htmlFor="register-password-confirmation">비밀번호 재확인</label>
                <input className="form-control" id="register-password-confirmation" name="passwordConfirmation" type="password" autoComplete="new-password" />
            </div>
            <div ref={captchaContainer} />
            {process.env.NEXT_PUBLIC_HCAPTCHA_SITE_KEY && (
                <p className="small text-body-secondary mb-0">
                    회원가입에는 hCaptcha의 <a href="https://www.hcaptcha.com/privacy">개인정보 처리방침</a>과{" "}
                    <a href="https://www.hcaptcha.com/terms">이용약관</a>이 적용됩니다.
                </p>
            )}
            <button className={`btn ${styles.submit}`} type="submit" disabled={pending}>
                {pending ? "확인 중…" : "회원가입"}
            </button>
        </form>
    );
}
