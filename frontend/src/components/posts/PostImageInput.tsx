"use client";

import Image from "@tiptap/extension-image";
import { type Editor, useEditorState } from "@tiptap/react";
import { useEffect, useRef, useState } from "react";

export const PostResizableImage = Image.configure({
    resize: {
        enabled: true,
        directions: ["top-left", "top-right", "bottom-left", "bottom-right"],
        minWidth: 48,
        minHeight: 32,
        alwaysPreserveAspectRatio: true,
    },
});

export function getLocalPostImages(editor: Editor | null) {
    const images: { url: string; name: string; position: number; nodeSize: number }[] = [];
    editor?.state.doc.descendants((node, position) => {
        if (node.type.name === "image" && typeof node.attrs.src === "string" && node.attrs.src.startsWith("blob:")) {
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

export default function PostImageInput({ id, editor }: { id: string; editor: Editor | null }) {
    const [coverUrl, setCoverUrl] = useState<string>();
    const previewUrls = useRef(new Set<string>());
    const images = useEditorState({ editor, selector: ({ editor }) => getLocalPostImages(editor) }) ?? [];
    const previews = [...new Map(images.map(({ url, name }) => [url, name])).entries()];

    useEffect(() => {
        const urls = previewUrls.current;
        return () => {
            urls.forEach((url) => URL.revokeObjectURL(url));
            urls.clear();
        };
    }, []);

    function removeImage(url: string) {
        if (!editor) return;

        const ranges = getLocalPostImages(editor).filter((image) => image.url === url).reverse();
        const transaction = editor.state.tr;
        for (const { position, nodeSize } of ranges) {
            transaction.delete(position, position + nodeSize);
        }
        editor.view.dispatch(transaction);
        setCoverUrl((current) => current === url ? undefined : current);
    }

    return (
        <div>
            <label htmlFor={id} className="form-label">이미지 파일</label>
            <input id={id} type="file" multiple accept="image/png,image/jpeg,image/webp,image/gif"
                className="form-control" aria-describedby={`${id}-help`} disabled={!editor} onChange={(event) => {
                    const input = event.currentTarget;
                    const files = Array.from(input.files ?? []);
                    input.value = "";
                    if (!editor || !files.length) return;

                    const nodes = files.map((file) => ({
                        type: "image",
                        attrs: { src: URL.createObjectURL(file), alt: file.name },
                    }));
                    const inserted = editor.chain().focus().insertContent(nodes).run();
                    for (const { attrs: { src } } of nodes) {
                        // Keep inserted URLs available for editor undo and redo.
                        if (inserted) previewUrls.current.add(src);
                        else URL.revokeObjectURL(src);
                    }
                }} />
            <p id={`${id}-help`} className="form-text">
                본문 이미지의 모서리를 드래그해 크기를 조절하세요. 선택한 파일은 미리보기용이며, 글을 저장하려면 본문에서 제거해야 합니다.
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
        </div>
    );
}
