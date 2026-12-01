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
import { findPostAttachments, findVisiblePost } from "@/lib/post/repository/PostRepository";
import { getCurrentUser } from "@/lib/user/service/UserService";
import styles from "./page.module.css";

const dateFormatter = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Seoul",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
});

function formatExactPostTime(date: Date) {
    const { year, month, day, hour, minute } = Object.fromEntries(
        dateFormatter.formatToParts(date).map(({ type, value }) => [type, value]),
    );
    return `${year}-${month}-${day} ${hour}:${minute}`;
}

function formatRelativePostTime(date: Date, exact: string) {
    const elapsed = Math.max(0, Date.now() - date.getTime());
    const seconds = Math.floor(elapsed / 1_000);
    const minutes = Math.floor(seconds / 60);
    const hours = Math.floor(minutes / 60);
    const days = Math.floor(hours / 24);
    if (elapsed > 365 * 24 * 60 * 60 * 1_000) return exact;
    if (days > 0) return days === 1 ? "하루 전" : `${days}일 전`;
    if (hours > 0) return `${hours}시간 전`;
    if (minutes > 0) return `${minutes}분 전`;
    return seconds > 0 ? `${seconds}초 전` : "방금 전";
}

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
                            <span>작성자 <strong>{post.authorName ?? "탈퇴한 유저"}</strong></span>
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
                <div className={styles.content} dangerouslySetInnerHTML={{ __html: sanitizePostContent(post.content, files) }} />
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
                <PostComments key={post.id} boardSlug={board} postId={post.id} signedIn={Boolean(viewer)} />
            </article>
            <BoardNavigation boardId={post.boardId} drawer />
        </div>
    );
}
