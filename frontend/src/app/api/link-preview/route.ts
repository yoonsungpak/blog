import { getPostEditorUser } from "@/lib/user/service/UserService";
import { fetchLinkPreview } from "@/lib/post/fetchLinkPreview";

export async function POST(request: Request) {
    if (!await getPostEditorUser()) return Response.json({}, { status: 403 });

    const body: unknown = await request.json().catch(() => null);
    if (!body || typeof body !== "object" || !("url" in body) || typeof body.url !== "string") {
        return Response.json({}, { status: 400 });
    }

    const preview = await fetchLinkPreview(body.url).catch(() => null);
    return Response.json({ preview });
}
