export function separatePostBlocks(content: string) {
    return content.replace(/<\/(?:p|h2|h3|li|blockquote|pre)>|<br\s*\/?>/gi, "$& ");
}

export function formatPostExcerpt(text: string) {
    const characters = Array.from(text.replace(/\s+/g, " ").trim());
    return characters.length > 160 ? `${characters.slice(0, 160).join("")}…` : characters.join("");
}
