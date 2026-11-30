import "server-only";
import { decodeHTML } from "entities";
import sanitizeHtml from "sanitize-html";
import { isPostImageSource } from "./imageSource";
import { postTextStyles } from "./textStyles";

export function sanitizePostContent(content: string) {
    return sanitizeHtml(content, {
        allowedTags: ["p", "br", "h2", "h3", "strong", "em", "b", "i", "ul", "ol", "li",
            "blockquote", "pre", "code", "a", "img", "span"],
        allowedAttributes: { a: ["href"], img: ["src", "alt"], span: ["style"] },
        allowedStyles: { span: Object.fromEntries(Object.entries(postTextStyles).map(([key, pattern]) => [key, [pattern]])) },
        allowedSchemes: ["http", "https"],
        allowedSchemesByTag: { img: ["https"] },
        allowProtocolRelative: false,
        transformTags: {
            img: (tagName, attribs) => {
                const src = attribs.src ?? "";
                const allowed = isPostImageSource(src);
                return { tagName, attribs: allowed ? attribs : {} };
            },
        },
        exclusiveFilter: ({ tag, attribs }) => tag === "img" && !attribs.src,
    });
}

export function getPostExcerpt(content: string) {
    const separated = content.replace(/<\/(?:p|h2|h3|li|blockquote|pre)>|<br\s*\/?>/gi, "$& ");
    const text = decodeHTML(sanitizeHtml(separated, { allowedTags: [], allowedAttributes: {} }))
        .replace(/\s+/g, " ")
        .trim();
    const characters = Array.from(text);
    return characters.length > 160 ? `${characters.slice(0, 160).join("")}…` : text;
}
