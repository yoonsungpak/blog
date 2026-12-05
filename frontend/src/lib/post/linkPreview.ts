export type LinkPreview = {
    url: string;
    title: string;
    description?: string;
    image?: string;
    youtubeId?: string;
};

export function parsePreviewUrl(input: string) {
    if (input.length > 2048 || !URL.canParse(input)) return null;
    const url = new URL(input);
    return ["http:", "https:"].includes(url.protocol) && !url.username && !url.password ? url : null;
}

export const youtubeIdPattern = /^[A-Za-z0-9_-]{11}$/;

export function getYouTubeId(url: URL) {
    const host = url.hostname;
    const [, path, videoId] = url.pathname.split("/");
    const id = host === "youtu.be" ? path
        : ["youtube.com", "www.youtube.com", "m.youtube.com"].includes(host)
            ? path === "watch" ? url.searchParams.get("v")
                : ["shorts", "live", "embed"].includes(path) ? videoId : null
            : null;
    return id && youtubeIdPattern.test(id) ? id : undefined;
}

export function getFallbackPreview(url: URL): LinkPreview {
    const youtubeId = getYouTubeId(url);
    const isNaverMap = ["map.naver.com", "m.map.naver.com", "place.naver.com", "m.place.naver.com"].includes(url.hostname);
    const searchPath = url.pathname.match(/\/search\/([^/]+)/)?.[1];
    const search = isNaverMap ? url.searchParams.get("query")
        ?? (searchPath ? new URLSearchParams(`query=${searchPath}`).get("query") : null) : null;
    return {
        url: url.href,
        title: youtubeId ? "YouTube 영상" : isNaverMap ? search?.slice(0, 200) || "네이버 지도"
            : url.hostname === "naver.me" ? "네이버 공유 링크" : url.hostname,
        description: isNaverMap ? "네이버 지도에서 장소 보기" : undefined,
        youtubeId,
    };
}
