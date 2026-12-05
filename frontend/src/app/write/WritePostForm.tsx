"use client";

import { useEditor, useEditorState } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { type SubmitEvent, useLayoutEffect, useRef, useState } from "react";
import { CaptchaError, getSubmissionCaptchaHeaders } from "@/components/auth/submissionCaptcha";
import PostBoardSelect, { type PostBoardOption } from "@/components/posts/PostBoardSelect";
import PostEditorField from "@/components/posts/PostEditorField";
import PostAttachmentInputs, {
    getLocalPostImages, PostResizableImage, usePostAttachments,
} from "@/components/posts/PostAttachmentInputs";
import { getPostContentForSave, PostLinkPreview } from "@/components/posts/PostLinkPreview";
import { PostTextStyle } from "@/components/posts/PostTextStyle";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    PostResizableImage,
    PostTextStyle,
    PostLinkPreview,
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
    const captchaContainer = useRef<HTMLDivElement>(null);
    const cancelHref = initialBoard ? `/${encodeURIComponent(initialBoard.url)}` : "/";
    const [uploading, setUploading] = useState(false);
    const [error, setError] = useState("");
    const [saving, setSaving] = useState(false);
    const attachments = usePostAttachments();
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
        if (!editor || saving || getLocalPostImages(editor).length > 0 || uploading || editor.view.composing) return;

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

        setError("");
        setSaving(true);
        try {
            const attachmentPayload = attachments.getPayload(editor);
            const content = await getPostContentForSave(editor);
            const captchaHeaders = await getSubmissionCaptchaHeaders(captchaContainer.current, "turnstile", "post_create");
            const response = await fetch("/api/posts", {
                method: "POST",
                headers: { "Content-Type": "application/json", ...captchaHeaders },
                body: JSON.stringify({
                    title,
                    content,
                    board_id: String(board.id),
                    ...attachmentPayload,
                }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "게시글을 저장하지 못했습니다.");
                return;
            }
            router.replace(`/${encodeURIComponent(board.url)}`);
            router.refresh();
        } catch (error) {
            setError(error instanceof CaptchaError ? error.message : "서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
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
                <PostAttachmentInputs
                    id="write-attachments"
                    editor={editor}
                    disabled={saving}
                    onUploadingChange={setUploading}
                    {...attachments.inputProps}
                />
                <div ref={captchaContainer} />
                {error && <p role="alert" className="text-danger mb-0">{error}</p>}
                <div className="d-flex justify-content-end gap-2">
                    <Link href={cancelHref} className="btn btn-outline-secondary">취소</Link>
                    <button type="submit" className="btn btn-dark" disabled={!editor || saving || hasImage || uploading || !boards.length}>
                        {saving ? "등록 중…" : "글 등록"}
                    </button>
                </div>
            </form>
        </section>
    );
}
