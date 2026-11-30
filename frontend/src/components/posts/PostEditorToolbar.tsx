"use client";

import { type Editor, useEditorState } from "@tiptap/react";
import { postFontSizes } from "@/lib/post/textStyles";
import { PostTextStyle } from "./PostTextStyle";

export default function PostEditorToolbar({ editor }: { editor: Editor | null }) {
    const state = useEditorState({
        editor,
        selector: ({ editor }) => ({
            style: editor?.getAttributes(PostTextStyle.name) ?? {},
            bold: editor?.isActive("bold"),
            italic: editor?.isActive("italic"),
            heading: editor?.isActive("heading", { level: 2 }),
            bulletList: editor?.isActive("bulletList"),
            orderedList: editor?.isActive("orderedList"),
            blockquote: editor?.isActive("blockquote"),
            codeBlock: editor?.isActive("codeBlock"),
            undo: editor?.can().undo(),
            redo: editor?.can().redo(),
        }),
    });
    const options = [
        { label: "굵게", active: state?.bold, apply: () => editor?.chain().focus().toggleBold().run() },
        { label: "기울임", active: state?.italic, apply: () => editor?.chain().focus().toggleItalic().run() },
        { label: "소제목", active: state?.heading, apply: () => editor?.chain().focus().toggleHeading({ level: 2 }).run() },
        { label: "글머리 목록", active: state?.bulletList, apply: () => editor?.chain().focus().toggleBulletList().run() },
        { label: "번호 목록", active: state?.orderedList, apply: () => editor?.chain().focus().toggleOrderedList().run() },
        { label: "인용", active: state?.blockquote, apply: () => editor?.chain().focus().toggleBlockquote().run() },
        { label: "코드", active: state?.codeBlock, apply: () => editor?.chain().focus().toggleCodeBlock().run() },
    ];

    return (
        <div role="group" aria-label="본문 서식" className="d-grid gap-2 p-2 border-bottom">
            <div className="d-flex flex-wrap align-items-center gap-2">
                <label className="d-flex align-items-center gap-1 small">
                    크기
                    <select className="form-select form-select-sm w-auto" disabled={!editor}
                        value={state?.style["font-size"] ?? ""} onChange={(event) =>
                            editor?.chain().focus().setMark(PostTextStyle.name, { "font-size": event.target.value || null }).run()
                        }>
                        <option value="">기본</option>
                        {postFontSizes.map((size) => <option key={size} value={`${size}px`}>{size}px</option>)}
                    </select>
                </label>
                <label className="d-flex align-items-center gap-1 small">
                    글자색
                    <input type="color" className="form-control form-control-color form-control-sm"
                        disabled={!editor} value={state?.style.color ?? "#20251e"}
                        onChange={(event) => editor?.chain().setMark(PostTextStyle.name, { color: event.target.value }).run()} />
                </label>
                <label className="d-flex align-items-center gap-1 small">
                    배경색
                    <input type="color" className="form-control form-control-color form-control-sm"
                        disabled={!editor} value={state?.style["background-color"] ?? "#ffff99"}
                        onChange={(event) => editor?.chain().setMark(PostTextStyle.name, { "background-color": event.target.value }).run()} />
                </label>
                <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!editor}
                    onClick={() => editor?.chain().focus().unsetMark(PostTextStyle.name).run()}>크기·색 초기화</button>
            </div>
            <div className="d-flex flex-wrap gap-1">
                {options.map(({ label, active, apply }) => (
                    <button key={label} type="button" disabled={!editor} aria-pressed={Boolean(active)}
                        className={`btn btn-sm btn-outline-secondary${active ? " active" : ""}`} onClick={apply}>{label}</button>
                ))}
                <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!state?.undo}
                    onClick={() => editor?.chain().focus().undo().run()}>실행 취소</button>
                <button type="button" className="btn btn-sm btn-outline-secondary" disabled={!state?.redo}
                    onClick={() => editor?.chain().focus().redo().run()}>다시 실행</button>
            </div>
        </div>
    );
}
