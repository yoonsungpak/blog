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

export type UploadedPostAttachment = { id: string; url: string };

export type PostAttachmentDraft = {
    images: UploadedPostAttachment[];
    files: UploadedPostAttachment[];
    coverUrl: string | null;
};

const emptyDraft: PostAttachmentDraft = { images: [], files: [], coverUrl: null };

export function usePostAttachments(initial: PostAttachmentDraft = emptyDraft) {
    const [uploadedImages, setUploadedImages] = useState(initial.images);
    const [uploadedFiles, setUploadedFiles] = useState(initial.files);
    const [coverUrl, setCoverUrl] = useState(initial.coverUrl);

    function onAttachmentsInserted(attachments: UploadedPostAttachment[], isImage: boolean) {
        const setUploaded = isImage ? setUploadedImages : setUploadedFiles;
        setUploaded((current) => [...current, ...attachments]);
    }

    function getPayload(editor: Editor) {
        const imagesByUrl = new Map(uploadedImages.map(({ id, url }) => [url, id]));
        const imageIds = new Set<string>();
        for (const { url } of getEditorImages(editor)) {
            const id = imagesByUrl.get(url);
            if (id) imageIds.add(id);
        }
        const coverImageId = coverUrl ? imagesByUrl.get(coverUrl) : undefined;
        const links = new Set<string>();
        editor.state.doc.descendants((node) => {
            for (const mark of node.marks) {
                if (mark.type.name === "link" && typeof mark.attrs.href === "string") {
                    links.add(mark.attrs.href);
                }
            }
        });
        const fileIds = [...new Set(uploadedFiles.filter(({ url }) => links.has(url)).map(({ id }) => id))];
        return {
            image_ids: [...imageIds],
            file_ids: fileIds,
            cover_image_id: coverImageId && imageIds.has(coverImageId) ? coverImageId : null,
        };
    }

    return {
        getPayload,
        inputProps: { uploadedImages, coverUrl, onAttachmentsInserted, onCoverChange: setCoverUrl },
    };
}

async function uploadAttachment(file: File, isImage: boolean): Promise<UploadedPostAttachment> {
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
    const id = body?.data?.attachment?.id;
    if (typeof id !== "string" || !id.trim()) {
        throw new Error("업로드 응답에 첨부파일 ID가 없습니다.");
    }
    return { id, url };
}

export default function PostAttachmentInputs({
    id, editor, disabled, onUploadingChange, uploadedImages, coverUrl, onAttachmentsInserted, onCoverChange,
}: {
    id: string;
    editor: Editor | null;
    disabled: boolean;
    onUploadingChange: (uploading: boolean) => void;
    uploadedImages: UploadedPostAttachment[];
    coverUrl: string | null;
    onAttachmentsInserted: (attachments: UploadedPostAttachment[], isImage: boolean) => void;
    onCoverChange: (url: string | null) => void;
}) {
    const [uploading, setUploading] = useState(false);
    const [errors, setErrors] = useState<string[]>([]);
    const inFlight = useRef(false);
    const images = useEditorState({ editor, selector: ({ editor }) => getEditorImages(editor) }) ?? [];
    const previews = [...new Map(images.filter(({ url }) => uploadedImages.some((image) => image.url === url))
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
            const uploaded: (UploadedPostAttachment & { name: string })[] = [];
            for (const file of files) {
                try {
                    uploaded.push({ ...await uploadAttachment(file, isImage), name: file.name });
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
                } else {
                    onAttachmentsInserted(uploaded, isImage);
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
        if (coverUrl === url) onCoverChange(null);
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
                                    onClick={() => onCoverChange(coverUrl === url ? null : url)}>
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
