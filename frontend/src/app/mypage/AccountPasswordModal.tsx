"use client";

import { useRef } from "react";
import styles from "@/components/admin/ChangePasswordModal.module.css";

export default function AccountPasswordModal() {
    const dialog = useRef<HTMLDialogElement>(null);
    const form = useRef<HTMLFormElement>(null);
    const close = () => dialog.current?.close();

    return (
        <>
            <button className="btn btn-sm btn-outline-dark rounded-3" type="button" aria-haspopup="dialog"
                onClick={() => dialog.current?.showModal()}>
                비밀번호 변경
            </button>
            <dialog ref={dialog} className={styles.dialog} aria-labelledby="mypage-password-title"
                onClose={() => form.current?.reset()}>
                <header className={styles.header}>
                    <h2 id="mypage-password-title">비밀번호 변경</h2>
                    <button className="btn-close" type="button" aria-label="닫기" onClick={close} />
                </header>
                <form ref={form} method="dialog">
                    <div className="d-grid gap-3">
                        <div>
                            <label className="form-label" htmlFor="mypage-current-password">현재 비밀번호</label>
                            <input id="mypage-current-password" name="currentPassword" type="password"
                                className="form-control" autoComplete="current-password" autoFocus />
                        </div>
                        <div>
                            <label className="form-label" htmlFor="mypage-new-password">새 비밀번호</label>
                            <input id="mypage-new-password" name="newPassword" type="password"
                                className="form-control" autoComplete="new-password" />
                        </div>
                        <div>
                            <label className="form-label" htmlFor="mypage-password-confirmation">새 비밀번호 확인</label>
                            <input id="mypage-password-confirmation" name="passwordConfirmation" type="password"
                                className="form-control" autoComplete="new-password" />
                        </div>
                    </div>
                    <p id="mypage-password-help" className="form-text mt-3 mb-0">비밀번호 저장 기능은 아직 연결되지 않았습니다.</p>
                    <div className={styles.actions}>
                        <button className={`btn ${styles.cancel}`} type="button" onClick={close}>취소</button>
                        <button className={`btn ${styles.primary}`} type="submit"
                            aria-describedby="mypage-password-help" disabled>저장</button>
                    </div>
                </form>
            </dialog>
        </>
    );
}
