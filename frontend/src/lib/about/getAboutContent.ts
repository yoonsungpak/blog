import "server-only";
import { notFound } from "next/navigation";
import { getBackendOrigin } from "@/lib/backend/backendOrigin";
import { sanitizePostContent } from "@/lib/post/postContent";

export async function getAboutContent() {
    const response = await fetch(`${getBackendOrigin()}/api/about`, { cache: "no-store" });
    if (response.status === 404) notFound();
    if (!response.ok) throw new Error(`소개를 불러오지 못했습니다. (HTTP ${response.status})`);

    const { data } = await response.json() as { data: { content: string | null } };
    return data.content === null ? "" : sanitizePostContent(data.content);
}
