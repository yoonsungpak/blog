"use client";

import { EditorContent, type Editor } from "@tiptap/react";
import { useEffect, useState } from "react";
import PostEditorToolbar from "./PostEditorToolbar";

type EditorMode = "edit" | "preview" | "html";

export default function PostEditorField({ editor }: { editor: Editor | null }) {
    const [mode, setMode] = useState<EditorMode>("edit");
    const [html, setHtml] = useState("");

    useEffect(() => {
        if (!editor || mode !== "html") return;

        const updateHtml = () => setHtml(editor.getHTML());
        editor.on("update", updateHtml);
        return () => {
            editor.off("update", updateHtml);
        };
    }, [editor, mode]);

    function changeMode(next: EditorMode) {
        if (!editor) return;

        if (next === "html") {
            setHtml(editor.getHTML());
        }
        editor.setEditable(next === "edit", false);
        setMode(next);
    }

    return (
        <div className="border rounded overflow-hidden">
            {mode === "edit" && <PostEditorToolbar editor={editor} />}
            <div hidden={mode === "html"} className={mode === "preview" ? "post-editor-preview" : undefined}>
                <EditorContent editor={editor} className="post-editor-area" />
            </div>
            {mode === "html" && (
                <textarea className="form-control font-monospace border-0 rounded-0 post-editor-area"
                    aria-label="HTML 소스" value={html} readOnly spellCheck={false} />
            )}
            <div className="d-flex justify-content-end gap-2 border-top p-2" role="group" aria-label="본문 보기 방식">
                {([{ value: "edit", label: "편집" }, { value: "preview", label: "Preview" },
                    { value: "html", label: "HTML" }] as const).map(({ value, label }) => (
                    <button key={value} type="button" disabled={!editor} aria-pressed={mode === value}
                        className={`btn btn-sm btn-outline-secondary${mode === value ? " active" : ""}`}
                        onClick={() => changeMode(value)}>{label}</button>
                ))}
            </div>
        </div>
    );
}
