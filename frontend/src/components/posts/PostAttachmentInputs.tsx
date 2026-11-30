"use client";

import Image from "@tiptap/extension-image";
import { type Editor, useEditorState } from "@tiptap/react";
import { useRef, useState } from "react";
import { isPostImageSource } from "@/lib/post/imageSource";

export const PostResizableImage = Image.configure({
    resize: {
        enabled: true,
        directions: ["top-left", "top-right", "bottom-left", "bottom-right"],
        minWidth: 48,
        minHeight: 32,
        alwaysPreserveAspectRatio: true,
    },
});

function getEditorImages(editor: Editor | null) {
    const images: { url: string; name: string; position: number; nodeSize: number }[] = [];
    editor?.state.doc.descendants((node, position) => {
        if (node.type.name === "image" && typeof node.attrs.src === "string") {
            images.push({
                url: node.attrs.src,
                name: typeof node.attrs.alt === "string" ? node.attrs.alt : "이미지",
                position,
                nodeSize: node.nodeSize,
            });
        }
    });
    return images;
}

export function getLocalPostImages(editor: Editor | null) {
    return getEditorImages(editor).filter(({ url }) => url.startsWith("blob:"));
}

async function uploadAttachment(file: File, isImage: boolean) {
    const fields = new FormData();
    fields.append("file", file);
    fields.append("isImage", String(isImage));

    const response = await fetch("/api/attachments", { method: "POST", body: fields, redirect: "error" });
    const body = await response.json().catch(() => null);
    if (!response.ok) {
        throw new Error(typeof body?.message === "string" ? body.message : "업로드에 실패했습니다.");
    }
    const url = body?.data?.url;
    if (typeof url !== "string" || !isPostImageSource(url)) {
        throw new Error("업로드 응답에 사용할 수 있는 주소가 없습니다.");
    }
    return url;
}

export default function PostAttachmentInputs({ id, editor, disabled, onUploadingChange }: {
    id: string;
    editor: Editor | null;
    disabled: boolean;
    onUploadingChange: (uploading: boolean) => void;
}) {
    const [coverUrl, setCoverUrl] = useState<string>();
    const [uploadedUrls, setUploadedUrls] = useState<string[]>([]);
    const [uploading, setUploading] = useState(false);
    const [errors, setErrors] = useState<string[]>([]);
    const inFlight = useRef(false);
    const images = useEditorState({ editor, selector: ({ editor }) => getEditorImages(editor) }) ?? [];
    const previews = [...new Map(images.filter(({ url }) => uploadedUrls.includes(url))
        .map(({ url, name }) => [url, name])).entries()];

    async function uploadFiles(input: HTMLInputElement, isImage: boolean) {
        const files = Array.from(input.files ?? []);
        input.value = "";
        if (disabled || !editor || !files.length || inFlight.current) return;

        inFlight.current = true;
        setUploading(true);
        setErrors([]);
        onUploadingChange(true);
        try {
            const failures: string[] = [];
            const uploaded: { url: string; name: string }[] = [];
            for (const file of files) {
                try {
                    uploaded.push({ url: await uploadAttachment(file, isImage), name: file.name });
                } catch (error) {
                    failures.push(`${file.name}: ${error instanceof Error ? error.message : "업로드에 실패했습니다."}`);
                }
            }
            if (uploaded.length && !editor.isDestroyed) {
                const nodes = uploaded.map(({ url, name }) => isImage
                    ? { type: "image", attrs: { src: url, alt: name } }
                    : {
                        type: "paragraph",
                        content: [{ type: "text", text: name, marks: [{ type: "link", attrs: { href: url } }] }],
                    });
                const { $to, to } = editor.state.selection;
                const insertionPosition = $to.depth > 0 ? $to.after(1) : to;
                if (!editor.chain().insertContentAt(insertionPosition, nodes).focus().run()) {
                    failures.push("업로드한 파일을 본문에 추가하지 못했습니다.");
                } else if (isImage) {
                    setUploadedUrls((current) => [...current, ...uploaded.map(({ url }) => url)]);
                }
            }
            setErrors(failures);
        } catch {
            setErrors(["업로드한 파일을 본문에 추가하지 못했습니다."]);
        } finally {
            inFlight.current = false;
            setUploading(false);
            onUploadingChange(false);
        }
    }

    function removeImage(url: string) {
        if (!editor) return;

        const ranges = getEditorImages(editor).filter((image) => image.url === url).reverse();
        const transaction = editor.state.tr;
        for (const { position, nodeSize } of ranges) {
            transaction.delete(position, position + nodeSize);
        }
        editor.view.dispatch(transaction);
        setCoverUrl((current) => current === url ? undefined : current);
    }

    return (
        <div>
            <label htmlFor={`${id}-images`} className="form-label">이미지 파일</label>
            <input id={`${id}-images`} type="file" multiple accept="image/png,image/jpeg,image/webp,image/gif"
                className="form-control" aria-describedby={`${id}-help`} disabled={disabled || uploading || !editor}
                onChange={(event) => void uploadFiles(event.currentTarget, true)} />
            <p id={`${id}-help`} className="form-text">
                업로드한 이미지는 본문에 추가됩니다. 이미지의 모서리를 드래그해 크기를 조절하세요.
            </p>
            {previews.length > 0 && (
                <ul className="list-unstyled row row-cols-2 row-cols-md-3 g-2 mb-0">
                    {previews.map(([url, name]) => (
                        <li key={url} className="col d-flex flex-column align-items-start gap-2">
                            {/* eslint-disable-next-line @next/next/no-img-element -- local object URL preview */}
                            <img src={url} alt={name} className="img-fluid rounded border"
                                style={{ maxHeight: "12rem", width: "auto" }} />
                            <div className="d-flex flex-wrap gap-2">
                                <button type="button" className="btn btn-sm btn-outline-secondary"
                                    aria-label={`${name} 대표 이미지`} aria-pressed={coverUrl === url}
                                    onClick={() => setCoverUrl((current) => current === url ? undefined : url)}>
                                    {coverUrl === url ? "대표 이미지 지정됨" : "대표 이미지"}
                                </button>
                                <button type="button" className="btn btn-sm btn-outline-secondary"
                                    aria-label={`${name} 본문에서 제거`} onClick={() => removeImage(url)}>
                                    본문에서 제거
                                </button>
                            </div>
                        </li>
                    ))}
                </ul>
            )}
            <div className="mt-3">
                <label htmlFor={`${id}-files`} className="form-label">첨부파일</label>
                <input id={`${id}-files`} type="file" multiple className="form-control"
                    disabled={disabled || uploading || !editor}
                    onChange={(event) => void uploadFiles(event.currentTarget, false)} />
            </div>
            {uploading && <p className="form-text mb-0" role="status">파일 업로드 중…</p>}
            {errors.length > 0 && (
                <ul className="small text-danger mt-2 mb-0" role="alert">
                    {errors.map((error, index) => <li key={index}>{error}</li>)}
                </ul>
            )}
        </div>
    );
}
