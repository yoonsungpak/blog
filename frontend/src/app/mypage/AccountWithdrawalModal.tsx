"use client";

import { type SubmitEvent, useRef, useState } from "react";
import styles from "@/components/admin/ChangePasswordModal.module.css";

export default function AccountWithdrawalModal() {
    const dialog = useRef<HTMLDialogElement>(null);
    const confirmation = useRef<HTMLDialogElement>(null);
    const form = useRef<HTMLFormElement>(null);
    const [pending, setPending] = useState(false);
    const [error, setError] = useState("");
    const close = () => dialog.current?.close();

    function confirmWithdrawal(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        setError("");
        confirmation.current?.showModal();
    }

    async function withdraw(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending || !form.current) return;

        const password = new FormData(form.current).get("password");
        setPending(true);
        setError("");
        try {
            const response = await fetch("/api/users/me", {
                method: "DELETE",
                redirect: "error",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ password }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "회원 탈퇴를 완료하지 못했습니다.");
                return;
            }
            window.location.replace("/");
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setPending(false);
        }
    }

    return (
        <>
            <button className="btn btn-sm btn-outline-danger rounded-3" type="button" aria-haspopup="dialog"
                onClick={() => dialog.current?.showModal()}>
                회원 탈퇴
            </button>
            <dialog ref={dialog} className={styles.dialog} aria-labelledby="withdrawal-title"
                aria-describedby="withdrawal-description"
                onCancel={(event) => { if (pending) event.preventDefault(); }}
                onClose={() => {
                    form.current?.reset();
                    setError("");
                }}>
                <header className={styles.header}>
                    <h2 id="withdrawal-title">회원 탈퇴</h2>
                    <button className="btn-close" type="button" aria-label="닫기" onClick={close} disabled={pending} />
                </header>
                <form ref={form} method="post" onSubmit={confirmWithdrawal}>
                    <p id="withdrawal-description">탈퇴하면 작성한 게시글과 댓글을 수정하거나 삭제할 수 없습니다.</p>
                    <label className="form-label" htmlFor="withdrawal-password">현재 비밀번호</label>
                    <input className="form-control" id="withdrawal-password" name="password" type="password"
                        autoComplete="current-password" disabled={pending} autoFocus required />
                    <div className={styles.actions}>
                        <button className={`btn ${styles.cancel}`} type="button" onClick={close} disabled={pending}>
                            취소
                        </button>
                        <button className="btn btn-danger" type="submit" disabled={pending}>
                            다음
                        </button>
                    </div>
                </form>
            </dialog>
            <dialog ref={confirmation} className={styles.dialog} aria-labelledby="withdrawal-confirmation-title"
                onCancel={(event) => { if (pending) event.preventDefault(); }}>
                <header className={styles.header}>
                    <h2 id="withdrawal-confirmation-title">정말 탈퇴하시겠습니까?</h2>
                    <button className="btn-close" type="button" aria-label="닫기"
                        onClick={() => confirmation.current?.close()} disabled={pending} />
                </header>
                <form method="post" onSubmit={withdraw}>
                    {error && <p className={styles.error} role="alert">{error}</p>}
                    <div className={styles.actions}>
                        <button className={`btn ${styles.cancel}`} type="button" disabled={pending} autoFocus
                            onClick={() => confirmation.current?.close()}>돌아가기</button>
                        <button className="btn btn-danger" type="submit" disabled={pending}>
                            {pending ? "처리 중…" : "회원 탈퇴"}
                        </button>
                    </div>
                </form>
            </dialog>
        </>
    );
}
