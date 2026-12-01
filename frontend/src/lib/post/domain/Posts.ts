import "server-only";
import { integer, sqliteTable, text } from "drizzle-orm/sqlite-core";
import { boards } from "@/lib/board/domain/Boards";

export const posts = sqliteTable("posts", {
    id: integer("id").primaryKey(),
    authorId: text("author_id"),
    boardId: integer("board_id").notNull().references(() => boards.id),
    title: text("title").notNull(),
    content: text("content").notNull(),
    coverImageId: text("cover_image_id"),
    createdAt: integer("created_at", { mode: "timestamp_ms" }),
    deletedAt: integer("deleted_at", { mode: "timestamp_ms" }),
});

export const postAttachments = sqliteTable("attachments", {
    id: text("id").primaryKey(),
    postId: integer("post_id").references(() => posts.id),
    isImage: integer("is_image", { mode: "boolean" }).notNull(),
    name: text("original_filename").notNull(),
    sizeBytes: integer("size_bytes").notNull(),
    createdAt: integer("created_at"),
});
