"use client";

import { type SubmitEvent, useState } from "react";

export default function AccountNicknameForm({ nickname }: { nickname: string | null }) {
    const [saving, setSaving] = useState(false);

    async function handleSubmit(e: SubmitEvent<HTMLFormElement>) {
        e.preventDefault();
        if (saving) return;

        const formData = new FormData(e.currentTarget);
        const newNickname = String(formData.get("nickname") ?? "").trim();
        if (!newNickname) return alert("닉네임을 입력해 주세요.");
        if (nickname === newNickname) {
            return alert("닉네임이 변경되지 않았습니다.");
        }
        if (!confirm("닉네임을 변경하시겠습니까?")) return;

        try {
            setSaving(true);
            const res = await fetch("/api/users/me", {
                method: "PATCH",
                redirect: "error",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    nickname: newNickname,
                })
            });

            if (!res.ok) {
                const data = await res.json().catch(() => null);
                return alert(typeof data?.message === "string" ? data.message : "닉네임을 변경하지 못했습니다.");
            }
        } catch {
            return alert("닉네임을 변경하지 못하였습니다.");
        } finally {
            setSaving(false);
        }

        alert("닉네임을 변경했습니다.");
        return location.reload();
    }

    return (
        <form className="border-top mt-3 pt-3" method="post" onSubmit={handleSubmit}>
            <label className="form-label small fw-semibold mb-1" htmlFor="mypage-nickname">닉네임 변경</label>
            <div className="input-group input-group-sm">
                <input id="mypage-nickname" name="nickname" className="form-control"
                    autoComplete="nickname" defaultValue={nickname ?? ""} required />
                <button className="btn btn-outline-secondary text-nowrap" type="submit" disabled={saving}>
                    {saving ? "저장 중…" : "저장"}
                </button>
            </div>
        </form>
    );
}
