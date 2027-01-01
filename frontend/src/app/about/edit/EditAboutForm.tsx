"use client";

import { useEditor } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { type SubmitEvent, useState } from "react";
import { PostResizableImage } from "@/components/posts/PostAttachmentInputs";
import PostEditorField from "@/components/posts/PostEditorField";
import { PostLinkPreview } from "@/components/posts/PostLinkPreview";
import { PostTextStyle } from "@/components/posts/PostTextStyle";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    PostResizableImage,
    PostTextStyle,
    PostLinkPreview,
];

export default function EditAboutForm({ initialContent }: { initialContent: string }) {
    const router = useRouter();
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const editor = useEditor({
        extensions,
        content: initialContent,
        immediatelyRender: false,
        editorProps: {
            attributes: { class: "post-editor", role: "textbox", "aria-label": "소개 본문", "aria-multiline": "true" },
        },
    });

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!editor || saving || editor.view.composing) return;

        setSaving(true);
        setError("");
        try {
            const response = await fetch("/api/about", {
                method: "PATCH",
                redirect: "error",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ content: editor.isEmpty ? null : editor.getHTML() }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "소개를 저장하지 못했습니다.");
                return;
            }

            router.replace("/about");
            router.refresh();
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className="post-composer py-4" aria-labelledby="edit-about-title">
            <h1 id="edit-about-title" className="h3 mb-4">소개 수정</h1>
            <form method="post" onSubmit={submit} className="d-grid gap-3">
                <PostEditorField editor={editor} />
                {error && <p className="text-danger mb-0" role="alert">{error}</p>}
                <div className="d-flex justify-content-end gap-2">
                    <Link className="btn btn-outline-secondary" href="/about">취소</Link>
                    <button className="btn btn-dark" type="submit" disabled={!editor || saving}>
                        {saving ? "저장 중…" : "변경 저장"}
                    </button>
                </div>
            </form>
        </section>
    );
}
