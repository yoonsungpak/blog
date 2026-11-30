import Link from "next/link";
import Profile from "@/components/profile/Profile";
import type { Board } from "@/lib/board/domain/Boards";
import { groupBoards } from "@/lib/board/groupBoards";
import BoardRepository from "@/lib/board/repository/BoardRepository";
import { getPostExcerpt } from "@/lib/post/postContent";
import { findVisiblePosts } from "@/lib/post/repository/PostRepository";
import { getPostEditorUser } from "@/lib/user/service/UserService";
import PostCard from "../PostCard/PostCard";
import BoardSidebar from "./BoardSidebar";
import styles from "./PostFeed.module.css";

export default async function PostFeed({ board }: { board?: Board }) {
    const repository = new BoardRepository();
    const [boards, categories, visiblePosts, editorUser] = await Promise.all([
        repository.findVisible(), repository.findCategories(), findVisiblePosts(board?.id),
        getPostEditorUser(),
    ]);
    const boardLinks = (
        <>
            <Link href="/" aria-current={board ? undefined : "page"}>전체 글</Link>
            {groupBoards(boards.filter(({ url }) => url), categories).map(({ category, boards }) => {
                if (!boards.length) return null;

                const links = boards.map(({ id, url, name, isPublic }) => (
                    <Link key={id} href={`/${encodeURIComponent(url ?? "")}`} aria-current={board?.id === id ? "page" : undefined}>
                        {!isPublic && <span role="img" aria-label="비공개">🔒</span>}
                        {name ?? url}
                    </Link>
                ));
                return category ? (
                    <details key={category.id} className={styles.boardCategory} open={category.id === board?.categoryId}>
                        <summary>{category.name}</summary>
                        <div className={styles.categoryLinks}>{links}</div>
                    </details>
                ) : links;
            })}
        </>
    );
    const posts = (
        <section aria-labelledby="feed-heading">
            <div className="d-flex flex-wrap justify-content-between align-items-baseline gap-2">
                <h1 id="feed-heading" className={styles.feedTitle}>{board?.name ?? "전체 글"}</h1>
                {editorUser && boards.some(({ url }) => url) && (
                    <Link className="btn btn-sm btn-outline-dark"
                        href={board?.url ? { pathname: "/write", query: { board: board.url } } : "/write"}>
                        글 작성
                    </Link>
                )}
            </div>
            {visiblePosts.length ? (
                <div className={board ? styles.boardGrid : styles.postList}>
                    {visiblePosts.map(({ id, boardName, boardUrl, isBoardPublic, title, content }) => (
                        <PostCard
                            key={id}
                            href={`/${encodeURIComponent(boardUrl ?? "")}/${id}`}
                            boardName={boardName ?? boardUrl ?? ""}
                            isBoardPublic={isBoardPublic}
                            title={title}
                            excerpt={getPostExcerpt(content)}
                        />
                    ))}
                </div>
            ) : <p>아직 작성된 글이 없습니다.</p>}
        </section>
    );

    return (
        <div className={styles.feed}>
            {!board && <Profile />}
            <div className={styles.feedLayout}>
                <BoardSidebar>{boardLinks}</BoardSidebar>
                {posts}
            </div>
        </div>
    );
}
