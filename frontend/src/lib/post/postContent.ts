import "server-only";
import { decodeHTML } from "entities";
import sanitizeHtml from "sanitize-html";
import { isPostImageSource } from "./imageSource";
import { getYouTubeId, parsePreviewUrl, youtubeIdPattern } from "./linkPreview";
import { formatPostExcerpt, separatePostBlocks } from "./postExcerpt";
import { postTextStyles } from "./textStyles";

export function sanitizePostContent(content: string, files: { url: string }[] = []) {
    const sanitized = sanitizeHtml(content, {
        allowedTags: ["p", "br", "h2", "h3", "strong", "em", "b", "i", "ul", "ol", "li",
            "blockquote", "pre", "code", "a", "img", "span", "figure", "figcaption", "small"],
        allowedAttributes: {
            a: ["href"], img: ["src", "alt", "referrerpolicy", "width", "height"],
            span: ["style"], figure: ["data-link-preview", "data-youtube-id"],
        },
        allowedStyles: { span: Object.fromEntries(Object.entries(postTextStyles).map(([key, pattern]) => [key, [pattern]])) },
        allowedSchemes: ["http", "https"],
        allowedSchemesByTag: { img: ["https"] },
        allowProtocolRelative: false,
        transformTags: {
            figure: (tagName, attributes) => {
                if (!youtubeIdPattern.test(attributes["data-youtube-id"] ?? "")) delete attributes["data-youtube-id"];
                return { tagName, attribs: attributes };
            },
            img: (tagName, attribs) => {
                const src = attribs.src ?? "";
                if (!isPostImageSource(src)) return { tagName, attribs: {} };
                for (const dimension of ["width", "height"]) {
                    if (!/^[1-9][0-9]{0,4}$/.test(attribs[dimension] ?? "")) delete attribs[dimension];
                }
                return { tagName, attribs: { ...attribs, referrerpolicy: "no-referrer" } };
            },
        },
        exclusiveFilter: ({ tag, attribs }) => tag === "img" && !attribs.src,
    });
    const html = sanitized.replace(
        /(<img\b[^>]*>\s*)?(<a href="([^"]+)"><strong>[^<]+<\/strong><\/a>)([^<]+)/g,
        (match, image: string | undefined, link: string, href: string, tail: string) => {
            const url = parsePreviewUrl(decodeHTML(href));
            const text = tail.trimEnd();
            if (!url || !text.endsWith(url.hostname)) return match;

            // Older versions stripped the figure and left its description and hostname as text.
            const description = text.slice(0, -url.hostname.length);
            const youtubeId = getYouTubeId(url);
            const video = youtubeId ? ` data-youtube-id="${youtubeId}"` : "";
            return `<figure data-link-preview="true"${video}>${image ?? ""}<figcaption>${link}`
                + `${description ? `<span>${description}</span>` : ""}<small>${url.hostname}</small></figcaption></figure>`
                + tail.slice(text.length);
        },
    );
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
    let figureDepth = 0;
    sanitizeHtml(content, {
        allowedTags: [],
        onOpenTag(tag, attributes) {
            if (tag === "figure") figureDepth++;
            if (!source && !figureDepth && tag === "img" && attributes.src && isPostImageSource(attributes.src)) {
                source = attributes.src;
            }
        },
        onCloseTag(tag) {
            if (tag === "figure") figureDepth--;
        },
    });
    return source;
}
