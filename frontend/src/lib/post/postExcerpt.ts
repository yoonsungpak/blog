export function separatePostBlocks(content: string) {
    return content.replace(/<figure\b[^>]*\bdata-link-preview="true"[^>]*>[\s\S]*?<\/figure>|<\/(?:p|h2|h3|li|blockquote|pre)>|<br\s*\/?>/gi,
        (block) => block.startsWith("<figure") ? block.replace(/<\/(?:strong|span|small)>/gi, "$& ") : block + " ");
}

export function formatPostExcerpt(text: string) {
    const characters = Array.from(text.replace(/\s+/g, " ").trim());
    return characters.length > 160 ? `${characters.slice(0, 160).join("")}…` : characters.join("");
}
