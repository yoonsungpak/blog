"use client";

import { useEditor, useEditorState } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { type SubmitEvent, useState } from "react";
import PostBoardSelect, { type PostBoardOption } from "@/components/posts/PostBoardSelect";
import PostEditorField from "@/components/posts/PostEditorField";
import PostAttachmentInputs, { getLocalPostImages, PostResizableImage, usePostAttachments, type PostAttachmentDraft } from "@/components/posts/PostAttachmentInputs";
import { getPostContentForSave, PostLinkPreview } from "@/components/posts/PostLinkPreview";
import { PostTextStyle } from "@/components/posts/PostTextStyle";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    PostResizableImage,
    PostTextStyle,
    PostLinkPreview,
];

export default function EditPostForm({ postId, boards, boardId, initialTitle, initialContent, initialAttachments, postHref }: {
    postId: number;
    boards: PostBoardOption[];
    boardId: number;
    initialTitle: string;
    initialContent: string;
    initialAttachments: PostAttachmentDraft;
    postHref: string;
}) {
    const router = useRouter();
    const [uploading, setUploading] = useState(false);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const attachments = usePostAttachments(initialAttachments);
    const editor = useEditor({
        extensions,
        content: initialContent,
        immediatelyRender: false,
        editorProps: {
            attributes: { class: "post-editor", role: "textbox", "aria-label": "본문", "aria-multiline": "true" },
        },
    });
    const hasLocalImage = useEditorState({ editor, selector: ({ editor }) => getLocalPostImages(editor).length > 0 });

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!editor || saving || uploading || getLocalPostImages(editor).length > 0 || editor.view.composing) return;

        const fields = new FormData(event.currentTarget);
        const board = boards.find(({ id }) => String(id) === fields.get("board_id"));
        if (!board) {
            setError("게시판을 선택해 주세요.");
            return;
        }
        const title = String(fields.get("title") ?? "").trim();
        if (!title || (!editor.getText().trim() && !editor.getHTML().includes("<img "))) {
            setError("제목과 본문을 입력해 주세요.");
            return;
        }

        setSaving(true);
        setError("");
        try {
            const attachmentPayload = attachments.getPayload(editor);
            const content = await getPostContentForSave(editor);
            const response = await fetch(`/api/posts/${postId}`, {
                method: "PATCH",
                redirect: "error",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    title,
                    content,
                    ...(board.id !== boardId && { board_id: String(board.id) }),
                    ...attachmentPayload,
                }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "게시글을 수정하지 못했습니다.");
                return;
            }

            router.replace(`/${encodeURIComponent(board.url)}/${postId}`);
            router.refresh();
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className="post-composer py-4">
            <h1 className="h3 mb-4">글 수정</h1>
            <form method="post" onSubmit={submit} className="d-grid gap-3">
                <PostBoardSelect id="edit-board" boards={boards} selectedId={boardId} disabled={saving} />
                <div>
                    <label htmlFor="edit-title" className="form-label">제목</label>
                    <input id="edit-title" name="title" className="form-control" defaultValue={initialTitle} required />
                </div>
                <div>
                    <p className="form-label">본문</p>
                    <PostEditorField editor={editor} />
                </div>
                <PostAttachmentInputs
                    id="edit-attachments"
                    editor={editor}
                    disabled={saving}
                    onUploadingChange={setUploading}
                    {...attachments.inputProps}
                />
                {error && <p className="text-danger mb-0" role="alert">{error}</p>}
                <div className="d-flex justify-content-end gap-2">
                    <Link href={postHref} className="btn btn-outline-secondary">취소</Link>
                    <button type="submit" className="btn btn-dark" disabled={!editor || saving || hasLocalImage || uploading}>
                        {saving ? "저장 중…" : "변경 저장"}
                    </button>
                </div>
            </form>
        </section>
    );
}
