"use client";

import Image from "@tiptap/extension-image";
import { EditorContent, useEditor } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import Link from "next/link";
import { useRef, useState } from "react";
import { isPostImageSource } from "@/lib/post/imageSource";

const extensions = [
    StarterKit.configure({ heading: { levels: [2, 3] }, horizontalRule: false, strike: false, underline: false }),
    Image,
];

export default function EditPostForm({ initialTitle, initialContent, postHref }: {
    initialTitle: string;
    initialContent: string;
    postHref: string;
}) {
    const [imageUrl, setImageUrl] = useState("");
    const [imageError, setImageError] = useState("");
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

    return (
        <section className="post-composer py-4">
            <h1 className="h3 mb-4">글 수정</h1>
            <form onSubmit={(event) => event.preventDefault()} className="d-grid gap-3">
                <div>
                    <label htmlFor="edit-title" className="form-label">제목</label>
                    <input id="edit-title" name="title" className="form-control" defaultValue={initialTitle} />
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
                    <label htmlFor="edit-image" className="form-label">이미지 주소</label>
                    <div className="input-group">
                        <input id="edit-image" className="form-control" placeholder="/images/photo.png"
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
