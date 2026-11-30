import "server-only";
import { getPostExcerpt } from "./postContent";
import { findVisiblePostBatch } from "./repository/PostRepository";

const homePageSize = 5;

export function toPostCard({ id, boardName, boardUrl, isBoardPublic, title, content }:
    Awaited<ReturnType<typeof findVisiblePostBatch>>[number]) {
    return {
        id,
        href: `/${encodeURIComponent(boardUrl ?? "")}/${id}`,
        boardName: boardName ?? boardUrl ?? "",
        isBoardPublic,
        title,
        excerpt: getPostExcerpt(content),
    };
}

export async function getHomePostPage() {
    const rows = await findVisiblePostBatch(homePageSize + 1);
    return {
        cards: rows.slice(0, homePageSize).map(toPostCard),
        hasNext: rows.length > homePageSize,
    };
}
