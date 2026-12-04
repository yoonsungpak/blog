import "server-only";
import { and, count, desc, eq, isNull, like, ne, notLike } from "drizzle-orm";
import { cache } from "react";
import { boards } from "@/lib/board/domain/Boards";
import { canViewPrivateBoards } from "@/lib/board/repository/BoardRepository";
import { getDb } from "@/lib/db/getDb";
import { users } from "@/lib/user/domain/Users";
import { postAttachments, posts } from "../domain/Posts";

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

const feedFields = { ...fields, coverImageId: posts.coverImageId };

function visiblePostFilter(includePrivate: boolean) {
    return and(
        includePrivate ? undefined : eq(boards.isPublic, true),
        ne(boards.url, ""),
        isNull(posts.deletedAt),
    );
}

export async function findPublicPostBatch(limit: number) {
    return getDb().select(feedFields).from(posts)
        .innerJoin(boards, eq(posts.boardId, boards.id))
        .where(visiblePostFilter(false))
        .orderBy(desc(posts.createdAt), desc(posts.id))
        .limit(limit)
        .all();
}

export async function searchVisiblePosts(query: string, page: number, pageSize: number) {
    const includePrivate = await canViewPrivateBoards();
    const db = getDb();
    const visible = visiblePostFilter(includePrivate);
    const offset = (page - 1) * pageSize;
    const limit = pageSize + 1;
    const order = [desc(posts.createdAt), desc(posts.id)];
    const selectPosts = () => db.select(feedFields).from(posts)
        .innerJoin(boards, eq(posts.boardId, boards.id));

    // Match literal percent and underscore characters without exposing LIKE wildcards.
    if (/[%_]/.test(query)) {
        const term = query.toLowerCase();
        const titles = [];
        const bodies = [];
        for (const row of selectPosts().where(visible).orderBy(...order).all()) {
            if (row.title.toLowerCase().includes(term)) titles.push(row);
            else if (row.content.toLowerCase().includes(term)) bodies.push(row);
        }
        const matches = [...titles, ...bodies];
        return { rows: matches.slice(offset, offset + pageSize), hasNext: matches.length > offset + pageSize };
    }

    const pattern = `%${query}%`;
    const titles = and(visible, like(posts.title, pattern));
    const rows = selectPosts().where(titles).orderBy(...order).limit(limit).offset(offset).all();
    if (rows.length < limit) {
        const { total = 0 } = db.select({ total: count() }).from(posts)
            .innerJoin(boards, eq(posts.boardId, boards.id)).where(titles).get() ?? {};
        rows.push(...selectPosts()
            .where(and(visible, notLike(posts.title, pattern), like(posts.content, pattern)))
            .orderBy(...order).limit(limit - rows.length).offset(Math.max(0, offset - total)).all());
    }
    return { rows: rows.slice(0, pageSize), hasNext: rows.length > pageSize };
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
    const rows = db.select(feedFields).from(posts)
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
    return getDb().select({ ...fields, author: { id: users.id, nickname: users.nickname } }).from(posts)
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

export function findPostAttachmentDraft(postId: number) {
    const db = getDb();
    const cover = db.select({ id: posts.coverImageId }).from(posts).where(eq(posts.id, postId)).get();
    const rows = findPostAttachments(postId);
    const images: ReturnType<typeof findPostAttachments> = [];
    const files: ReturnType<typeof findPostAttachments> = [];
    for (const attachment of rows) {
        (attachment.isImage ? images : files).push(attachment);
    }
    return { images, files, coverUrl: images.find(({ id }) => id === cover?.id)?.url ?? null };
}

export function findPostAttachments(postId: number) {
    const rows = getDb().select({
        id: postAttachments.id,
        isImage: postAttachments.isImage,
        name: postAttachments.name,
        sizeBytes: postAttachments.sizeBytes,
    })
        .from(postAttachments).where(eq(postAttachments.postId, postId))
        .orderBy(postAttachments.createdAt, postAttachments.id).all();
    return rows.map((attachment) => ({
        ...attachment,
        name: attachment.name.normalize("NFC"),
        url: `/api/attachments/${attachment.id}`,
    }));
}
