import "server-only";
import { and, count, desc, eq, isNull, ne } from "drizzle-orm";
import { cache } from "react";
import { boards } from "@/lib/board/domain/Boards";
import { canViewPrivateBoards } from "@/lib/board/repository/BoardRepository";
import { getDb } from "@/lib/db/getDb";
import { users } from "@/lib/user/domain/Users";
import { posts } from "../domain/Posts";

const fields = {
    id: posts.id,
    authorId: posts.authorId,
    boardId: posts.boardId,
    title: posts.title,
    content: posts.content,
    createdAt: posts.createdAt,
    boardName: boards.name,
    boardUrl: boards.url,
    isBoardPublic: boards.isPublic,
};

function visiblePostFilter(includePrivate: boolean) {
    return and(
        includePrivate ? undefined : eq(boards.isPublic, true),
        ne(boards.url, ""),
        isNull(posts.deletedAt),
    );
}

export async function findVisiblePostBatch(limit: number) {
    const includePrivate = await canViewPrivateBoards();

    return getDb().select(fields).from(posts)
        .innerJoin(boards, eq(posts.boardId, boards.id))
        .where(visiblePostFilter(includePrivate))
        .orderBy(desc(posts.createdAt), desc(posts.id))
        .limit(limit)
        .all();
}

export async function findVisibleBoardPostPage(boardId: number, page: number, pageSize: number) {
    const includePrivate = await canViewPrivateBoards();
    const db = getDb();
    const filter = and(visiblePostFilter(includePrivate), eq(posts.boardId, boardId));
    const { total = 0 } = db.select({ total: count() }).from(posts)
        .innerJoin(boards, eq(posts.boardId, boards.id))
        .where(filter)
        .get() ?? {};
    const pageCount = Math.max(1, Math.ceil(total / pageSize));
    const currentPage = Math.min(page, pageCount);
    const rows = db.select(fields).from(posts)
        .innerJoin(boards, eq(posts.boardId, boards.id))
        .where(filter)
        .orderBy(desc(posts.createdAt), desc(posts.id))
        .limit(pageSize)
        .offset((currentPage - 1) * pageSize)
        .all();

    return { rows, currentPage, pageCount };
}

export const findVisiblePost = cache(async (boardUrl: string, slug: string) => {
    if (!/^[1-9][0-9]*$/.test(slug)) return undefined;
    const id = Number(slug);
    if (!Number.isSafeInteger(id)) return undefined;

    const includePrivate = await canViewPrivateBoards();
    return getDb().select({ ...fields, authorName: users.username }).from(posts)
        .innerJoin(boards, eq(posts.boardId, boards.id))
        .leftJoin(users, and(eq(posts.authorId, users.id), isNull(users.deletedAt)))
        .where(and(
            eq(posts.id, id),
            eq(boards.url, boardUrl),
            includePrivate ? undefined : eq(boards.isPublic, true),
            isNull(posts.deletedAt),
        ))
        .get();
});
