"use client";

import { useEditor } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRef, useState } from "react";
import PostBoardSelect, { type PostBoardOption } from "@/components/posts/PostBoardSelect";
import PostEditorField from "@/components/posts/PostEditorField";
import PostImageInput, { PostResizableImage } from "@/components/posts/PostImageInput";
import { PostTextStyle } from "@/components/posts/PostTextStyle";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    PostResizableImage,
    PostTextStyle,
];

export default function EditPostForm({ boards, boardId, initialTitle, initialContent, postHref }: {
    boards: PostBoardOption[];
    boardId: number;
    initialTitle: string;
    initialContent: string;
    postHref: string;
}) {
    const fileInput = useRef<HTMLInputElement>(null);
    const [fileCount, setFileCount] = useState(0);
    const editor = useEditor({
        extensions,
        content: initialContent,
        immediatelyRender: false,
        editorProps: {
            attributes: { class: "post-editor", role: "textbox", "aria-label": "본문", "aria-multiline": "true" },
        },
    });

    return (
        <section className="post-composer py-4">
            <h1 className="h3 mb-4">글 수정</h1>
            <form onSubmit={(event) => event.preventDefault()} className="d-grid gap-3">
                <PostBoardSelect id="edit-board" boards={boards} selectedId={boardId} />
                <div>
                    <label htmlFor="edit-title" className="form-label">제목</label>
                    <input id="edit-title" name="title" className="form-control" defaultValue={initialTitle} />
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
                    <p id="edit-file-help" className="form-text">현재 파일 업로드를 사용할 수 없습니다.</p>
                    {!!fileCount && (
                        <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => {
                            if (fileInput.current) fileInput.current.value = "";
                            setFileCount(0);
                        }}>파일 선택 해제 ({fileCount})</button>
                    )}
                </div>
                <p id="edit-save-help" className="form-text mb-0">게시글 수정 API가 연결되면 변경 내용을 저장할 수 있습니다.</p>
                <div className="d-flex justify-content-end gap-2">
                    <Link href={postHref} className="btn btn-outline-secondary">취소</Link>
                    <button type="submit" className="btn btn-dark" aria-describedby="edit-save-help" disabled>변경 저장</button>
                </div>
            </form>
        </section>
    );
}
