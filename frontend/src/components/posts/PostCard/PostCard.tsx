import Link from "next/link";
import styles from "./PostCard.module.css";

type PostCardProps = {
    href: string;
    boardName: string;
    isBoardPublic: boolean;
    title: string;
    excerpt: string;
};

export default function PostCard({ href, boardName, isBoardPublic, title, excerpt }: PostCardProps) {
    return (
        <article className={`${styles.postRow} position-relative`}>
            <div className={styles.postBody}>
                <p className={styles.boardLabel}>
                    {!isBoardPublic && <span role="img" aria-label="비공개">🔒</span>}
                    {boardName}
                </p>
                <h2><Link className="stretched-link" href={href}>{title}</Link></h2>
                {excerpt && <p className={styles.excerpt}>{excerpt}</p>}
            </div>
        </article>
    );
}
