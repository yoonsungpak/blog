import Image from "next/image";
import Link from "next/link";
import styles from "./PostCard.module.css";

type PostCardProps = {
    href: string;
    boardName: string;
    isBoardPublic: boolean;
    title: string;
    excerpt: string;
    imageUrl?: string;
    coverAbove?: boolean;
};

export default function PostCard({ href, boardName, isBoardPublic, title, excerpt, imageUrl, coverAbove }: PostCardProps) {
    return (
        <article className={`${styles.postRow} ${coverAbove ? "" : styles.sideBySide} position-relative`}>
            {imageUrl && coverAbove && (
                <div className={styles.cover}>
                    <Image src={imageUrl} alt="" fill unoptimized />
                </div>
            )}
            <div className={styles.postBody}>
                <p className={styles.boardLabel}>
                    {!isBoardPublic && <span role="img" aria-label="비공개">🔒</span>}
                    {boardName}
                </p>
                <h2><Link className="stretched-link" href={href}>{title}</Link></h2>
                {excerpt && <p className={styles.excerpt}>{excerpt}</p>}
            </div>
            {imageUrl && !coverAbove && <Image className={styles.thumbnail} src={imageUrl} alt=""
                width={128} height={96} unoptimized />}
        </article>
    );
}
