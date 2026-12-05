import "server-only";
import { Resolver } from "node:dns/promises";
import { get as httpGet, type IncomingMessage } from "node:http";
import { get as httpsGet } from "node:https";
import { BlockList, isIP } from "node:net";
import { decodeHTML } from "entities";
import sanitizeHtml from "sanitize-html";
import { getFallbackPreview, parsePreviewUrl, type LinkPreview } from "./linkPreview";

const blocked = new BlockList();
for (const [address, prefix] of [
    ["0.0.0.0", 8], ["10.0.0.0", 8], ["100.64.0.0", 10], ["127.0.0.0", 8],
    ["169.254.0.0", 16], ["172.16.0.0", 12], ["192.0.0.0", 24], ["192.0.2.0", 24],
    ["192.88.99.0", 24], ["192.168.0.0", 16], ["198.18.0.0", 15], ["198.51.100.0", 24],
    ["203.0.113.0", 24], ["224.0.0.0", 4], ["240.0.0.0", 4],
] as const) blocked.addSubnet(address, prefix);

const redirectStatuses = new Set([301, 302, 303, 307, 308]);
const maxBytes = 256 * 1024;

function publicHttpUrl(input: string) {
    const url = parsePreviewUrl(input);
    if (!url || url.port || isIP(url.hostname) || !/^[a-z0-9.-]+\.[a-z][a-z0-9-]*$/i.test(url.hostname)) {
        return null;
    }
    return url;
}

async function fetchPage(url: URL, signal: AbortSignal) {
    const resolver = new Resolver({ timeout: 1000, tries: 2 });
    const cancelLookup = () => resolver.cancel();
    signal.throwIfAborted();
    signal.addEventListener("abort", cancelLookup, { once: true });
    const addresses = await resolver.resolve4(url.hostname)
        .finally(() => signal.removeEventListener("abort", cancelLookup));
    signal.throwIfAborted();
    if (!addresses.length || addresses.some((address) => blocked.check(address))) throw new Error("Blocked address");

    // Connect to the validated address directly, retaining the original hostname for HTTP and TLS.
    const get = url.protocol === "https:" ? httpsGet : httpGet;
    return new Promise<IncomingMessage>((resolve, reject) => {
        get({
            hostname: addresses[0],
            servername: url.hostname,
            path: url.pathname + url.search,
            headers: { Host: url.host, Accept: "text/html", "Accept-Language": "ko,en;q=0.8",
                "User-Agent": "Mozilla/5.0 (compatible; BlogLinkPreview/1.0)" },
            agent: false,
            signal,
        }, resolve).on("error", reject);
    });
}

function readMetadata(html: string, url: URL): LinkPreview | null {
    const metadata = new Map<string, string>();
    let inTitle = false;
    let pageTitle = "";
    sanitizeHtml(html, {
        allowedTags: [],
        onOpenTag(tag, attributes) {
            if (tag === "title") inTitle = true;
            if (tag !== "meta") return;
            const key = (attributes.property ?? attributes.name)?.toLowerCase();
            if (key && attributes.content && !metadata.has(key)) metadata.set(key, attributes.content);
        },
        onCloseTag(tag) {
            if (tag === "title") inTitle = false;
        },
        textFilter(text) {
            if (inTitle) pageTitle += decodeHTML(text);
            return text;
        },
    });

    const clean = (value: string, max: number) => value.replace(/\s+/g, " ").trim().slice(0, max);
    const title = clean(metadata.get("og:title") ?? metadata.get("twitter:title") ?? pageTitle, 200);
    const description = clean(metadata.get("og:description") ?? metadata.get("twitter:description")
        ?? metadata.get("description") ?? "", 350);
    const imageSource = metadata.get("og:image:secure_url") ?? metadata.get("og:image") ?? metadata.get("twitter:image");
    const image = imageSource && URL.canParse(imageSource, url) ? publicHttpUrl(new URL(imageSource, url).href) : null;
    if (!title && !description) return null;
    return { url: url.href, title: title || url.hostname, description, image: image?.protocol === "https:" ? image.href : undefined };
}

export async function fetchLinkPreview(input: string) {
    const signal = AbortSignal.timeout(5000);
    let url = publicHttpUrl(input);
    for (let redirects = 0; url && redirects <= 3; redirects++) {
        const response = await fetchPage(url, signal).catch(() => null);
        if (!response) return getFallbackPreview(url);
        const status = response.statusCode ?? 0;
        if (redirectStatuses.has(status)) {
            const location = response.headers.location;
            response.destroy();
            url = location && URL.canParse(location, url) ? publicHttpUrl(new URL(location, url).href) : null;
            continue;
        }

        if (status !== 200 || !/^text\/html\b/i.test(response.headers["content-type"] ?? "")) {
            response.destroy();
            return getFallbackPreview(url);
        }

        const chunks: Buffer[] = [];
        let size = 0;
        for await (const chunk of response) {
            const limited = (chunk as Buffer).subarray(0, maxBytes - size);
            chunks.push(limited);
            size += limited.length;
            if (size === maxBytes) break;
        }
        return readMetadata(Buffer.concat(chunks).toString("utf8"), url) ?? getFallbackPreview(url);
    }
    return null;
}
