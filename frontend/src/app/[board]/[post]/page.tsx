import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { sanitizePostContent } from "@/lib/post/postContent";
import { findVisiblePost } from "@/lib/post/repository/PostRepository";
import { getPostEditorUser } from "@/lib/user/service/UserService";
import styles from "./page.module.css";

const dateFormatter = new Intl.DateTimeFormat("ko-KR", {
    timeZone: "Asia/Seoul",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
});

export default function PostPage({ params }: PageProps<"/[board]/[post]">) {
    return (
        <Suspense fallback={null}>
            <PostContent params={params} />
        </Suspense>
    );
}

export async function generateMetadata({ params }: PageProps<"/[board]/[post]">): Promise<Metadata> {
    const { board, post: id } = await params;
    const post = await findVisiblePost(board, id);
    return { title: post?.title ?? "404 | Blog" };
}

async function PostContent({ params }: Pick<PageProps<"/[board]/[post]">, "params">) {
    const { board, post: id } = await params;
    const [post, editorUser] = await Promise.all([findVisiblePost(board, id), getPostEditorUser()]);
    if (!post) notFound();

    return (
        <article className={styles.article}>
            {post.createdAt && (
                <time dateTime={post.createdAt.toISOString()}>{dateFormatter.format(post.createdAt)}</time>
            )}
            <div className={`${styles.articleHeading} d-flex flex-wrap align-items-baseline justify-content-between`}>
                <h1>{post.title}</h1>
                <div className="d-flex gap-3">
                    {editorUser && (editorUser.role === "ADMIN" || editorUser.id === post.authorId) && (
                        <Link href={`/${encodeURIComponent(board)}/${post.id}/edit`}>글 수정</Link>
                    )}
                    <Link href={`/${encodeURIComponent(board)}`}>글 목록</Link>
                </div>
            </div>
            <div className={styles.content} dangerouslySetInnerHTML={{ __html: sanitizePostContent(post.content) }} />
        </article>
    );
}
