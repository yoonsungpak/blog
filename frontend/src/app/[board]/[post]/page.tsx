import PostBody from "@/components/posts/PostBody";
import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { connection } from "next/server";
import { Suspense } from "react";
import DeletePostButton from "@/components/posts/DeletePostButton";
import BoardNavigation from "@/components/posts/PostFeed/BoardNavigation";
import PostComments from "@/components/posts/PostComments";
import PostReadingProgress from "@/components/posts/PostReadingProgress";
import { sanitizePostContent } from "@/lib/post/postContent";
import { formatExactPostTime, formatRelativePostTime } from "@/lib/post/postTime";
import { findPostAttachments, findVisiblePost } from "@/lib/post/repository/PostRepository";
import { getCurrentUser } from "@/lib/user/service/UserService";
import styles from "./page.module.css";

async function RelativePostTime({ date, exact }: { date: Date; exact: string }) {
    await connection();
    return <time dateTime={date.toISOString()} title={exact}>{formatRelativePostTime(date, exact)}</time>;
}

function PostTime({ date }: { date: Date }) {
    const exact = formatExactPostTime(date);
    return (
        <Suspense fallback={<time dateTime={date.toISOString()}>{exact}</time>}>
            <RelativePostTime date={date} exact={exact} />
        </Suspense>
    );
}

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
    return { title: post?.title ?? "404" };
}

async function PostContent({ params }: Pick<PageProps<"/[board]/[post]">, "params">) {
    const { board, post: id } = await params;
    const [post, viewer] = await Promise.all([findVisiblePost(board, id), getCurrentUser()]);
    if (!post) notFound();
    const files = findPostAttachments(post.id).filter(({ isImage }) => !isImage);
    const boardHref = `/${encodeURIComponent(board)}`;
    const isAuthor = viewer !== undefined && viewer.id === post.authorId;
    const isAdmin = viewer?.role === "ADMIN";

    return (
        <div className={styles.layout}>
            <PostReadingProgress articleId="post-article" className={styles.readingProgress} />
            <article id="post-article" className={styles.article}>
                <header className={styles.articleHeading}>
                    <h1>{post.title}</h1>
                    <div className="d-flex flex-wrap align-items-center justify-content-between gap-2">
                        <div className={`${styles.metadata} d-flex flex-wrap align-items-center gap-2`}>
                            <span>작성자 <strong>{post.author ? post.author.nickname?.trim() || "닉네임 미설정" : "탈퇴한 유저"}</strong></span>
                            {post.createdAt && <PostTime date={post.createdAt} />}
                        </div>
                        <div className="d-flex flex-wrap gap-2">
                            {(isAdmin || (isAuthor && viewer?.role === "WRITER")) && (
                                <Link className="btn btn-sm btn-outline-dark rounded-3"
                                    href={`/${encodeURIComponent(board)}/${post.id}/edit`}>글 수정</Link>
                            )}
                            {(isAdmin || isAuthor) && <DeletePostButton postId={post.id} boardHref={boardHref} />}
                            <Link className="btn btn-sm btn-outline-secondary rounded-3"
                                href={boardHref}>글 목록</Link>
                        </div>
                    </div>
                </header>
                <PostBody className={styles.content} html={sanitizePostContent(post.content, files)} />
                {files.length > 0 && (
                    <section className="mt-4 pt-3 border-top" aria-labelledby="post-attachments">
                        <h2 id="post-attachments" className="h6">첨부파일</h2>
                        <ul className="mb-0">
                            {files.map(({ id, url, name }) => (
                                <li key={id} className="text-break"><a href={url} download>{name}</a></li>
                            ))}
                        </ul>
                    </section>
                )}
                <PostComments key={post.id} boardSlug={board} postId={post.id} viewerId={viewer?.id} isAdmin={isAdmin} />
            </article>
            <BoardNavigation boardId={post.boardId} drawer />
        </div>
    );
}
