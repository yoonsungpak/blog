"use client";

import { useEditor, useEditorState } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { type SubmitEvent, useLayoutEffect, useRef, useState } from "react";
import PostBoardSelect, { type PostBoardOption } from "@/components/posts/PostBoardSelect";
import PostEditorField from "@/components/posts/PostEditorField";
import PostImageInput, { getLocalPostImages, PostResizableImage } from "@/components/posts/PostImageInput";
import { PostTextStyle } from "@/components/posts/PostTextStyle";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    PostResizableImage,
    PostTextStyle,
];

type WritePostFormProps = {
    boards: PostBoardOption[];
    initialBoard?: PostBoardOption;
};

export default function WritePostForm(props: WritePostFormProps) {
    const [visit, setVisit] = useState(0);
    const returning = useRef(false);

    useLayoutEffect(() => {
        const resetDraft = () => setVisit((value) => value + 1);
        if (returning.current) {
            // Next's Activity can reactivate the previous form. Reset it before paint.
            resetDraft();
        }

        const onPageShow = (event: PageTransitionEvent) => {
            if (event.persisted) resetDraft();
        };
        window.addEventListener("pageshow", onPageShow);
        return () => {
            returning.current = true;
            window.removeEventListener("pageshow", onPageShow);
        };
    }, []);

    return <WritePostDraft key={visit} {...props} />;
}

function WritePostDraft({ boards, initialBoard }: WritePostFormProps) {
    const router = useRouter();
    const cancelHref = initialBoard ? `/${encodeURIComponent(initialBoard.url)}` : "/";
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
    const hasImage = useEditorState({ editor, selector: ({ editor }) => getLocalPostImages(editor).length > 0 });

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!editor || saving || getLocalPostImages(editor).length > 0 || fileCount > 0 || editor.view.composing) return;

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

        setError("");
        setSaving(true);
        try {
            const response = await fetch("/api/posts", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ title, content, board_id: String(board.id) }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "게시글을 저장하지 못했습니다.");
                return;
            }
            router.replace(`/${encodeURIComponent(board.url)}`);
            router.refresh();
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className="post-composer py-4">
            <h1 className="h3 mb-4">글 작성</h1>
            <form onSubmit={submit} className="d-grid gap-3">
                <PostBoardSelect id="write-board" boards={boards} selectedId={initialBoard?.id} />
                <div>
                    <label htmlFor="write-title" className="form-label">제목</label>
                    <input id="write-title" name="title" className="form-control" autoComplete="off" required />
                </div>
                <div>
                    <p className="form-label">본문</p>
                    <PostEditorField editor={editor} />
                </div>
                <PostImageInput id="write-image" editor={editor} />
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
                    <Link href={cancelHref} className="btn btn-outline-secondary">취소</Link>
                    <button type="submit" className="btn btn-dark" disabled={!editor || saving || hasImage || fileCount > 0 || !boards.length}>
                        {saving ? "등록 중…" : "글 등록"}
                    </button>
                </div>
            </form>
        </section>
    );
}
