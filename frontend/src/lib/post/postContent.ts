import "server-only";
import { decodeHTML } from "entities";
import sanitizeHtml from "sanitize-html";
import { isPostImageSource } from "./imageSource";
import { formatPostExcerpt, separatePostBlocks } from "./postExcerpt";
import { postTextStyles } from "./textStyles";

export function sanitizePostContent(content: string, files: { url: string }[] = []) {
    const html = sanitizeHtml(content, {
        allowedTags: ["p", "br", "h2", "h3", "strong", "em", "b", "i", "ul", "ol", "li",
            "blockquote", "pre", "code", "a", "img", "span"],
        allowedAttributes: { a: ["href"], img: ["src", "alt", "width", "height"], span: ["style"] },
        allowedStyles: { span: Object.fromEntries(Object.entries(postTextStyles).map(([key, pattern]) => [key, [pattern]])) },
        allowedSchemes: ["http", "https"],
        allowedSchemesByTag: { img: ["https"] },
        allowProtocolRelative: false,
        transformTags: {
            img: (tagName, attribs) => {
                const src = attribs.src ?? "";
                if (!isPostImageSource(src)) return { tagName, attribs: {} };
                for (const dimension of ["width", "height"]) {
                    if (!/^[1-9][0-9]{0,4}$/.test(attribs[dimension] ?? "")) delete attribs[dimension];
                }
                return { tagName, attribs };
            },
        },
        exclusiveFilter: ({ tag, attribs }) => tag === "img" && !attribs.src,
    });
    if (!files.length) return html;

    const fileUrls = new Set(files.map(({ url }) => url));
    // Earlier uploads inserted a standalone download link into the post body.
    return html.replace(/<p>\s*<a href="([^"]+)">[^<]*<\/a>\s*<\/p>/g, (paragraph, href: string) =>
        fileUrls.has(decodeHTML(href)) ? "" : paragraph);
}

export function getPostExcerpt(content: string) {
    const text = decodeHTML(sanitizeHtml(separatePostBlocks(content), { allowedTags: [], allowedAttributes: {} }));
    return formatPostExcerpt(text);
}

export function getFirstPostImage(content: string) {
    let source: string | undefined;
    sanitizeHtml(content, {
        allowedTags: [],
        onOpenTag(tag, attributes) {
            if (!source && tag === "img" && attributes.src && isPostImageSource(attributes.src)) {
                source = attributes.src;
            }
        },
    });
    return source;
}
