"use client";

import Image from "@tiptap/extension-image";
import { EditorContent, useEditor } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { type FormEvent, useRef, useState } from "react";
import { isPostImageSource } from "@/lib/post/imageSource";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    Image,
];

export default function WritePostForm({ boardId, boardName, boardUrl }: {
    boardId: string;
    boardName: string;
    boardUrl: string;
}) {
    const router = useRouter();
    const boardHref = `/${encodeURIComponent(boardUrl)}`;
    const [imageUrl, setImageUrl] = useState("");
    const [imageError, setImageError] = useState("");
    const fileInput = useRef<HTMLInputElement>(null);
    const [fileCount, setFileCount] = useState(0);
    const [error, setError] = useState("");
    const [saving, setSaving] = useState(false);
    const editor = useEditor({
        extensions,
        immediatelyRender: false,
        editorProps: {
            attributes: { class: "post-editor", role: "textbox", "aria-label": "본문", "aria-multiline": "true" },
        },
    });

    function insertImage() {
        const src = imageUrl.trim();
        if (!isPostImageSource(src)) {
            setImageError("/로 시작하는 사이트 경로나 HTTPS 주소를 입력해 주세요.");
            return;
        }
        editor?.chain().focus().setImage({ src }).run();
        setImageUrl("");
        setImageError("");
    }

    async function submit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!editor || saving || fileCount > 0 || editor.view.composing) return;

        const title = String(new FormData(event.currentTarget).get("title") ?? "").trim();
        const content = editor.getHTML();
        if (!title || (!editor.getText().trim() && !content.includes("<img "))) {
            setError("제목과 본문을 입력해 주세요.");
            return;
        }

        setError("");
        setSaving(true);
        try {
            const response = await fetch("/api/posts", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ title, content, board_id: boardId }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "게시글을 저장하지 못했습니다.");
                return;
            }
            router.push(boardHref);
            router.refresh();
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className="post-composer py-4">
            <p className="text-body-secondary mb-1">{boardName}</p>
            <h1 className="h3 mb-4">글 작성</h1>
            <form onSubmit={submit} className="d-grid gap-3">
                <div>
                    <label htmlFor="write-title" className="form-label">제목</label>
                    <input id="write-title" name="title" className="form-control" required />
                </div>
                <div>
                    <p className="form-label">본문</p>
                    <div className="border rounded overflow-hidden">
                        <div role="group" aria-label="본문 서식" className="d-flex flex-wrap gap-1 p-2 border-bottom">
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleBold().run()}>굵게</button>
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleItalic().run()}>기울임</button>
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleHeading({ level: 2 }).run()}>소제목</button>
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleBulletList().run()}>글머리 목록</button>
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleOrderedList().run()}>번호 목록</button>
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleBlockquote().run()}>인용</button>
                            <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor} onClick={() => editor?.chain().focus().toggleCodeBlock().run()}>코드</button>
                        </div>
                        <EditorContent editor={editor} className="post-editor-area" />
                    </div>
                </div>
                <div>
                    <label htmlFor="write-image" className="form-label">이미지 주소</label>
                    <div className="input-group">
                        <input id="write-image" className="form-control" placeholder="/images/photo.png"
                            value={imageUrl} onChange={(event) => setImageUrl(event.target.value)}
                            onKeyDown={(event) => {
                                if (event.key === "Enter" && !event.nativeEvent.isComposing) {
                                    event.preventDefault();
                                    if (editor) insertImage();
                                }
                            }} />
                        <button type="button" className="btn btn-outline-secondary" disabled={!editor} onClick={insertImage}>이미지 삽입</button>
                    </div>
                    {imageError && <p role="alert" className="text-danger mt-1 mb-0">{imageError}</p>}
                </div>
                <div>
                    <label htmlFor="write-files" className="form-label">첨부파일</label>
                    <input id="write-files" type="file" multiple ref={fileInput} className="form-control"
                        aria-describedby="write-file-help" onChange={(event) => setFileCount(event.target.files?.length ?? 0)} />
                    <p id="write-file-help" className="form-text">현재 파일 업로드를 사용할 수 없습니다. 글을 등록하려면 선택한 파일을 해제해 주세요.</p>
                    {!!fileCount && (
                        <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => {
                            if (fileInput.current) fileInput.current.value = "";
                            setFileCount(0);
                        }}>파일 선택 해제 ({fileCount})</button>
                    )}
                </div>
                {error && <p role="alert" className="text-danger mb-0">{error}</p>}
                <div className="d-flex justify-content-end gap-2">
                    <Link href={boardHref} className="btn btn-outline-secondary">취소</Link>
                    <button type="submit" className="btn btn-dark" disabled={!editor || saving || fileCount > 0}>
                        {saving ? "등록 중…" : "글 등록"}
                    </button>
                </div>
            </form>
        </section>
    );
}
