"use client"

import styles from "@/components/auth/AuthForm.module.css";
import { type SubmitEvent, useRef, useState } from "react";
import { getSafeRedirect } from "./getSafeRedirect";
import { CaptchaError, getSubmissionCaptchaHeaders } from "./submissionCaptcha";

export default function LoginForm() {
    const captchaContainer = useRef<HTMLDivElement>(null);
    const [pending, setPending] = useState(false);

    async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending) return;

        const formData = new FormData(event.currentTarget);
        const username = String(formData.get("username") ?? "").trim().toLowerCase();
        const password = String(formData.get("password") ?? "").trim();


        if (!username || !password) {
            return alert("아이디 또는 비밀번호를 입력해주세요.");
        }

        setPending(true);
        try {
            const res = await fetch("/api/auth/login", {
                method: "POST",
                redirect: "error",
                headers: {
                    "Content-Type": "application/json",
                    ...await getSubmissionCaptchaHeaders(captchaContainer.current, "turnstile", "login"),
                },
                body: JSON.stringify({
                    username: username,
                    password: password,
                })
            });

            if (!res.ok) {
                const data = await res.json();
                return alert(data.message);
            }
        } catch (error) {
            return alert(error instanceof CaptchaError ? error.message : "인터넷 연결 상태를 확인해주세요.");
        } finally {
            setPending(false);
        }

        window.location.replace(getSafeRedirect(window.location.search) ?? "/");
    }

    return (
        <form className="d-grid gap-3" aria-labelledby="login-title" method="post" onSubmit={handleSubmit}>
            <div>
                <label className="form-label" htmlFor="login-username">아이디</label>
                <input className="form-control" id="login-username" name="username" autoComplete="username"/>
            </div>
            <div>
                <label className="form-label" htmlFor="login-password">비밀번호</label>
                <input className="form-control" id="login-password" name="password" type="password" autoComplete="current-password"/>
            </div>
            <div ref={captchaContainer} />
            <button className={`btn ${styles.submit}`} type="submit" disabled={pending}>
                {pending ? "확인 중…" : "로그인"}
            </button>
        </form>
    )
}
