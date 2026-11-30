"use client";

import { type SubmitEvent, useRef, useState } from "react";
import styles from "@/components/admin/ChangePasswordModal.module.css";

export default function AccountPasswordModal() {
    const dialog = useRef<HTMLDialogElement>(null);
    const form = useRef<HTMLFormElement>(null);
    const confirmation = useRef<HTMLInputElement>(null);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const close = () => dialog.current?.close();

    async function savePassword(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (saving) return;

        const fields = new FormData(event.currentTarget);
        const password = fields.get("newPassword");
        if (password !== fields.get("passwordConfirmation")) {
            setError("새 비밀번호와 확인 입력이 일치하지 않습니다.");
            confirmation.current?.focus();
            return;
        }

        setError("");
        setSaving(true);
        try {
            const response = await fetch("/api/users/me", {
                method: "PATCH",
                redirect: "error",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ oldPassword: fields.get("currentPassword"), password }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "비밀번호를 변경하지 못했습니다.");
                return;
            }

            close();
            window.alert("비밀번호를 변경했습니다.");
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <>
            <button className="btn btn-sm btn-outline-dark rounded-3" type="button" aria-haspopup="dialog"
                onClick={() => dialog.current?.showModal()}>
                비밀번호 변경
            </button>
            <dialog ref={dialog} className={styles.dialog} aria-labelledby="mypage-password-title"
                onCancel={(event) => {
                    if (saving) event.preventDefault();
                }}
                onClose={() => {
                    form.current?.reset();
                    setError("");
                }}>
                <header className={styles.header}>
                    <h2 id="mypage-password-title">비밀번호 변경</h2>
                    <button className="btn-close" type="button" aria-label="닫기" onClick={close} disabled={saving} />
                </header>
                <form ref={form} method="post" onSubmit={savePassword}>
                    <fieldset className="d-grid gap-3" disabled={saving}>
                        <div>
                            <label className="form-label" htmlFor="mypage-current-password">현재 비밀번호</label>
                            <input id="mypage-current-password" name="currentPassword" type="password"
                                className="form-control" autoComplete="current-password" autoFocus required />
                        </div>
                        <div>
                            <label className="form-label" htmlFor="mypage-new-password">새 비밀번호</label>
                            <input id="mypage-new-password" name="newPassword" type="password"
                                className="form-control" autoComplete="new-password" required />
                        </div>
                        <div>
                            <label className="form-label" htmlFor="mypage-password-confirmation">새 비밀번호 확인</label>
                            <input ref={confirmation} id="mypage-password-confirmation" name="passwordConfirmation"
                                type="password" className="form-control" autoComplete="new-password" required />
                        </div>
                    </fieldset>
                    {error && <p className={styles.error} role="alert">{error}</p>}
                    <div className={styles.actions}>
                        <button className={`btn ${styles.cancel}`} type="button" onClick={close} disabled={saving}>취소</button>
                        <button className={`btn ${styles.primary} text-nowrap`} type="submit" disabled={saving}>
                            {saving ? "저장 중…" : "저장"}
                        </button>
                    </div>
                </form>
            </dialog>
        </>
    );
}
