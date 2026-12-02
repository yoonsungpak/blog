import Link from "next/link";
import { connection } from "next/server";
import Profile from "@/components/profile/Profile";
import type { Board } from "@/lib/board/domain/Boards";
import BoardRepository from "@/lib/board/repository/BoardRepository";
import { getHomePostPage, toPostCard } from "@/lib/post/postFeedData";
import { findVisibleBoardPostPage } from "@/lib/post/repository/PostRepository";
import { getPostEditorUser } from "@/lib/user/service/UserService";
import PostCard from "../PostCard/PostCard";
import BoardNavigation from "./BoardNavigation";
import BoardPagination from "./BoardPagination";
import InfinitePostList from "./InfinitePostList";
import styles from "./PostFeed.module.css";

export default async function PostFeed({ board, page = 1 }: { board?: Board; page?: number }) {
    await connection();
    const repository = new BoardRepository();
    const [boards, boardPage, homePage, editorUser] = await Promise.all([
        repository.findVisible(),
        board ? findVisibleBoardPostPage(board.id, page, 12) : null,
        board ? null : getHomePostPage(),
        getPostEditorUser(),
    ]);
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
            {board?.url && boardPage && boardPage.rows.length > 0 && (
                <>
                    <div className={styles.boardGrid}>
                        {boardPage.rows.map(toPostCard).map(({ id, ...card }) => <PostCard key={id} {...card} />)}
                    </div>
                    <BoardPagination boardUrl={board.url} currentPage={boardPage.currentPage} pageCount={boardPage.pageCount} />
                </>
            )}
            {homePage && homePage.cards.length > 0 && (
                <InfinitePostList key={homePage.cards.map(({ id }) => id).join(",")} initial={homePage} />
            )}
            {!boardPage?.rows.length && !homePage?.cards.length && <p>아직 작성된 글이 없습니다.</p>}
        </section>
    );

    return (
        <div className={styles.feed}>
            {!board && <Profile />}
            <div className={styles.feedLayout}>
                <BoardNavigation boardId={board?.id} />
                {posts}
            </div>
        </div>
    );
}
