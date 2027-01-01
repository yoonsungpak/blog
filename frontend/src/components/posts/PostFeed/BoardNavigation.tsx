import Link from "next/link";
import { groupBoards } from "@/lib/board/groupBoards";
import BoardRepository from "@/lib/board/repository/BoardRepository";
import { getSiteSettings } from "@/lib/site-settings/siteSettings";
import BoardSidebar from "./BoardSidebar";
import styles from "./PostFeed.module.css";

export default async function BoardNavigation({ boardId, drawer = false, isAboutPage = false }: {
    boardId?: number;
    drawer?: boolean;
    isAboutPage?: boolean;
}) {
    const repository = new BoardRepository();
    const [boards, categories, { aboutEnabled }] = await Promise.all([
        repository.findVisible(),
        repository.findCategories(),
        getSiteSettings(),
    ]);
    const board = boards.find(({ id }) => id === boardId);
    return (
        <BoardSidebar drawer={drawer}>
            {aboutEnabled && <Link href="/about" aria-current={isAboutPage ? "page" : undefined}>소개</Link>}
            <Link href="/" aria-current={!board && !isAboutPage ? "page" : undefined}>전체 글</Link>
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
        </BoardSidebar>
    );
}
