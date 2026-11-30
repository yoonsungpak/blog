"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";

export default function DeletePostButton({ postId, boardHref }: { postId: number; boardHref: string }) {
    const router = useRouter();
    const [deleting, setDeleting] = useState(false);
    const [error, setError] = useState("");

    async function deletePost() {
        if (deleting || !window.confirm("이 글을 삭제할까요?")) return;

        setDeleting(true);
        setError("");
        try {
            const response = await fetch(`/api/posts/${postId}`, { method: "DELETE" });
            if (response.ok) {
                router.replace(boardHref);
                router.refresh();
                return;
            }

            const body = await response.json().catch(() => null);
            setError(typeof body?.message === "string" ? body.message : "글을 삭제하지 못했습니다.");
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
        setDeleting(false);
    }

    return (
        <div className="d-flex flex-wrap align-items-center gap-2">
            <button className="btn btn-sm btn-outline-danger rounded-3" type="button"
                disabled={deleting} onClick={deletePost}>
                {deleting ? "삭제 중…" : "글 삭제"}
            </button>
            {error && <span className="small text-danger" role="alert">{error}</span>}
        </div>
    );
}
