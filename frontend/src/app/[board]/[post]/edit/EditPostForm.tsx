"use client";

import { useEditor, useEditorState } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { type SubmitEvent, useRef, useState } from "react";
import PostBoardSelect, { type PostBoardOption } from "@/components/posts/PostBoardSelect";
import PostEditorField from "@/components/posts/PostEditorField";
import PostImageInput, { getLocalPostImages, PostResizableImage } from "@/components/posts/PostImageInput";
import { PostTextStyle } from "@/components/posts/PostTextStyle";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    PostResizableImage,
    PostTextStyle,
];

export default function EditPostForm({ postId, boards, boardId, initialTitle, initialContent, postHref }: {
    postId: number;
    boards: PostBoardOption[];
    boardId: number;
    initialTitle: string;
    initialContent: string;
    postHref: string;
}) {
    const router = useRouter();
    const fileInput = useRef<HTMLInputElement>(null);
    const [fileCount, setFileCount] = useState(0);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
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
        if (!editor || saving || fileCount > 0 || getLocalPostImages(editor).length > 0 || editor.view.composing) return;

        const fields = new FormData(event.currentTarget);
        const board = boards.find(({ id }) => String(id) === fields.get("board_id"));
        if (!board) {
            setError("게시판을 선택해 주세요.");
            return;
        }
        const title = String(fields.get("title") ?? "").trim();
        const content = editor.getHTML();
        if (!title || (!editor.getText().trim() && !content.includes("<img "))) {
            setError("제목과 본문을 입력해 주세요.");
            return;
        }

        setSaving(true);
        setError("");
        try {
            const response = await fetch(`/api/posts/${postId}`, {
                method: "PATCH",
                redirect: "error",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ title, content, ...(board.id !== boardId && { board_id: String(board.id) }) }),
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
                <PostImageInput id="edit-image" editor={editor} />
                <div>
                    <label htmlFor="edit-files" className="form-label">첨부파일</label>
                    <input id="edit-files" type="file" multiple ref={fileInput} className="form-control"
                        aria-describedby="edit-file-help" onChange={(event) => setFileCount(event.target.files?.length ?? 0)} />
                    <p id="edit-file-help" className="form-text">현재 파일 업로드는 사용할 수 없습니다. 글을 저장하려면 선택한 파일을 해제해 주세요.</p>
                    {!!fileCount && (
                        <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => {
                            if (fileInput.current) fileInput.current.value = "";
                            setFileCount(0);
                        }}>파일 선택 해제 ({fileCount})</button>
                    )}
                </div>
                {error && <p className="text-danger mb-0" role="alert">{error}</p>}
                <div className="d-flex justify-content-end gap-2">
                    <Link href={postHref} className="btn btn-outline-secondary">취소</Link>
                    <button type="submit" className="btn btn-dark" disabled={!editor || saving || hasLocalImage || fileCount > 0}>
                        {saving ? "저장 중…" : "변경 저장"}
                    </button>
                </div>
            </form>
        </section>
    );
}
