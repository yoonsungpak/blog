export function isPostImageSource(source: string) {
    if (/\s|\\/.test(source)) return false;
    if (source.startsWith("/")) return !source.startsWith("//");

    return /^https:\/\//i.test(source) && URL.canParse(source);
}
