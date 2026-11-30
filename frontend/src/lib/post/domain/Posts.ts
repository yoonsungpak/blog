import "server-only";
import { integer, sqliteTable, text } from "drizzle-orm/sqlite-core";
import { boards } from "@/lib/board/domain/Boards";

export const posts = sqliteTable("posts", {
    id: integer("id").primaryKey(),
    authorId: text("author_id"),
    boardId: integer("board_id").notNull().references(() => boards.id),
    title: text("title").notNull(),
    content: text("content").notNull(),
    createdAt: integer("created_at", { mode: "timestamp_ms" }),
    deletedAt: integer("deleted_at", { mode: "timestamp_ms" }),
});
