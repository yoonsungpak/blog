import Link from "next/link";
import { Suspense } from "react";
import PostBody from "@/components/posts/PostBody";
import BoardNavigation from "@/components/posts/PostFeed/BoardNavigation";
import { getAboutContent } from "@/lib/about/getAboutContent";
import { getCurrentUser } from "@/lib/user/service/UserService";
import styles from "../[board]/[post]/page.module.css";

export const metadata = { title: "소개" };

async function AboutContent() {
    const [content, user] = await Promise.all([getAboutContent(), getCurrentUser()]);

    return (
        <div className={styles.layout}>
            <article className={styles.article}>
                <header className="d-flex align-items-center justify-content-between gap-3 mb-4">
                    <h1>소개</h1>
                    {user?.role === "ADMIN" && (
                        <Link className="btn btn-sm btn-outline-dark rounded-3" href="/about/edit">수정</Link>
                    )}
                </header>
                {content
                    ? <PostBody className={styles.content} html={content} />
                    : <p className="text-muted mb-0">등록된 소개가 없어요.</p>}
            </article>
            <BoardNavigation drawer isAboutPage />
        </div>
    );
}

export default function AboutPage() {
    return <Suspense fallback={null}><AboutContent /></Suspense>;
}
