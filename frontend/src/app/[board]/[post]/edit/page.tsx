import { notFound } from "next/navigation";
import { Suspense } from "react";
import BoardRepository from "@/lib/board/repository/BoardRepository";
import { sanitizePostContent } from "@/lib/post/postContent";
import { findPostAttachmentDraft, findVisiblePost } from "@/lib/post/repository/PostRepository";
import { getPostEditorUser } from "@/lib/user/service/UserService";
import EditPostForm from "./EditPostForm";

export const metadata = { title: "글 수정" };

export default function EditPage({ params }: PageProps<"/[board]/[post]/edit">) {
    return <Suspense fallback={null}><EditPageContent params={params} /></Suspense>;
}

async function EditPageContent({ params }: Pick<PageProps<"/[board]/[post]/edit">, "params">) {
    const [{ board: boardUrl, post: postId }, user, boards] = await Promise.all([
        params, getPostEditorUser(), new BoardRepository().findVisible(),
    ]);
    const board = boards.find(({ url }) => url === boardUrl);
    if (!user || !board?.url) notFound();

    const post = await findVisiblePost(board.url, postId);
    if (!post || (user.role !== "ADMIN" && post.authorId !== user.id)) notFound();
    const attachments = findPostAttachmentDraft(post.id);

    return (
        <EditPostForm
            key={post.id}
            postId={post.id}
            boards={boards.flatMap(({ id, name, url }) => url ? [{ id, name: name ?? url, url }] : [])}
            boardId={board.id}
            initialTitle={post.title}
            initialContent={sanitizePostContent(post.content, attachments.files)}
            initialAttachments={attachments}
            postHref={`/${encodeURIComponent(board.url)}/${post.id}`}
        />
    );
}
