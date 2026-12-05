"use client";

import { getHTMLFromFragment, Node, type Editor } from "@tiptap/react";
import { Fragment, type Node as ProseMirrorNode } from "@tiptap/pm/model";
import { Plugin } from "@tiptap/pm/state";
import { getFallbackPreview, parsePreviewUrl, youtubeIdPattern, type LinkPreview } from "@/lib/post/linkPreview";

let nextPreviewId = 0;

export const PostLinkPreview = Node.create({
    name: "linkPreview",
    group: "block",
    atom: true,

    addAttributes() {
        return {
            url: { default: "", rendered: false },
            title: { default: "", rendered: false },
            description: { default: "", rendered: false },
            image: { default: "", rendered: false },
            youtubeId: { default: null, rendered: false },
            pendingId: { default: null, rendered: false },
        };
    },

    addProseMirrorPlugins() {
        const editor = this.editor;
        return [new Plugin({
            props: {
                handlePaste(view, event) {
                    const source = event.clipboardData?.getData("text/plain").trim() ?? "";
                    const url = /\s/.test(source) ? null : parsePreviewUrl(source);
                    const { selection } = view.state;
                    const { $from, $to } = selection;
                    if (!url || $from.depth !== 1 || $from.parent.type.name !== "paragraph"
                        || !$from.sameParent($to) || $from.parentOffset !== 0
                        || $to.parentOffset !== $to.parent.content.size) return false;

                    const fallback = getFallbackPreview(url);
                    const pendingId = fallback.youtubeId ? null : ++nextPreviewId;
                    const inserted = editor.commands.insertContentAt({ from: $from.before(), to: $from.after() }, {
                        type: "linkPreview", attrs: { ...fallback, pendingId },
                    });
                    if (inserted && pendingId) void updatePreview(editor, pendingId, url.href);
                    return inserted;
                },
            },
        })];
    },

    parseHTML() {
        return [{
            tag: 'figure[data-link-preview="true"]',
            getAttrs: (element) => {
                const url = element.querySelector("a")?.getAttribute("href") ?? "";
                if (!parsePreviewUrl(url)) return false;
                return {
                    url,
                    title: element.querySelector("strong")?.textContent ?? url,
                    description: element.querySelector("figcaption > span")?.textContent ?? "",
                    image: element.querySelector("img")?.getAttribute("src") ?? "",
                    youtubeId: element.getAttribute("data-youtube-id"),
                };
            },
        }];
    },

    renderHTML({ node }) {
        const { url, title, description, image, youtubeId } = node.attrs as LinkPreview;
        const link = parsePreviewUrl(url);
        const previewImage = typeof image === "string" ? parsePreviewUrl(image) : null;
        return ["figure", {
            "data-link-preview": "true",
            "data-youtube-id": youtubeId && youtubeIdPattern.test(youtubeId) ? youtubeId : undefined,
        },
            ...(previewImage?.protocol === "https:"
                ? [["img", { src: previewImage.href, alt: "", referrerpolicy: "no-referrer" }]] : []),
            ["figcaption", ["a", { href: link?.href }, ["strong", youtubeId ? "▶ YouTube 영상 재생" : title || link?.hostname || ""]],
                ...(description ? [["span", description]] : []),
                ["small", link?.hostname ?? ""],
            ],
        ];
    },

    renderText({ node }) {
        return node.attrs.url;
    },
});

async function requestPreview(url: string, signal: AbortSignal): Promise<LinkPreview | null> {
    try {
        const response = await fetch("/api/link-preview", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ url }),
            signal,
        });
        return response.ok ? (await response.json()).preview : null;
    } catch {
        return null;
    }
}

export async function getPostContentForSave(editor: Editor) {
    const { doc, schema } = editor.state;
    const blocks: (ProseMirrorNode | URL)[] = [];
    const previews = new Map<string, LinkPreview>();
    doc.forEach((node) => {
        const text = node.type.name === "paragraph" ? node.textBetween(0, node.content.size, "", " ").trim() : "";
        const url = /\s/.test(text) ? null : parsePreviewUrl(text);
        blocks.push(url ?? node);
        if (url && !previews.has(url.href)) previews.set(url.href, getFallbackPreview(url));
    });
    if (!previews.size) return editor.getHTML();

    const links = [...previews.values()].filter(({ youtubeId }) => !youtubeId).values();
    const signal = AbortSignal.timeout(7000);
    await Promise.all(Array.from({ length: Math.min(4, previews.size) }, async () => {
        for (const { url } of links) {
            if (signal.aborted) break;
            const preview = await requestPreview(url, signal);
            if (preview) previews.set(url, { ...preview, url });
        }
    }));

    const content = Fragment.fromArray(blocks.map((block) => block instanceof URL
        ? schema.nodes.linkPreview.create(previews.get(block.href))
        : block));
    return getHTMLFromFragment(content, schema);
}

async function updatePreview(editor: Editor, pendingId: number, url: string) {
    const preview = await requestPreview(url, AbortSignal.timeout(7000));
    if (!preview || editor.isDestroyed) return;

    const { tr } = editor.state;
    editor.state.doc.descendants((node, position) => {
        if (node.type.name === "linkPreview" && node.attrs.pendingId === pendingId) {
            tr.setNodeMarkup(position, undefined, { ...node.attrs, ...preview, url, pendingId: null });
            return false;
        }
    });
    if (tr.docChanged) editor.view.dispatch(tr.setMeta("addToHistory", false));
}
