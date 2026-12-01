"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { isPostImageSource } from "@/lib/post/imageSource";
import { formatPostExcerpt, separatePostBlocks } from "@/lib/post/postExcerpt";
import type { getHomePostPage } from "@/lib/post/postFeedData";
import PostCard from "../PostCard/PostCard";
import styles from "./PostFeed.module.css";

type PostPage = Awaited<ReturnType<typeof getHomePostPage>>;
type PostSummary = {
    id: number;
    title: string;
    content: string;
    boardUrl: string;
    boardName: string | null;
    coverImageId?: string | null;
};

export default function InfinitePostList({ initial }: { initial: PostPage }) {
    const [pages, setPages] = useState<PostPage[]>([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState(false);
    const inFlight = useRef(false);
    const sentinel = useRef<HTMLDivElement>(null);
    const lastPage = pages.at(-1) ?? initial;
    const hasNext = lastPage.hasNext;
    const lastPostId = lastPage.cards.at(-1)?.id;

    const load = useCallback(async () => {
        if (!hasNext || lastPostId === undefined || inFlight.current) return;

        inFlight.current = true;
        setLoading(true);
        setError(false);
        try {
            const query = new URLSearchParams({ last_id: String(lastPostId) });
            const response = await fetch(`/api/posts?${query}`, { cache: "no-store" });
            if (!response.ok) throw new Error("글 목록 요청에 실패했습니다.");

            const { data } = await response.json() as { data?: { posts: PostSummary[]; hasNext: boolean } };
            if (!data || !Array.isArray(data.posts) || typeof data.hasNext !== "boolean") {
                throw new Error("글 목록 응답 형식이 올바르지 않습니다.");
            }
            if ((data.hasNext && !data.posts.length) || data.posts.some(({ id }, index) =>
                !Number.isSafeInteger(id) || id <= (index === 0 ? lastPostId : data.posts[index - 1].id),
            )) {
                throw new Error("다음 글 목록 위치가 올바르지 않습니다.");
            }
            const template = document.createElement("template");
            const cards = data.posts.map(({ id, title, content, boardUrl, boardName, coverImageId }) => {
                template.innerHTML = separatePostBlocks(content);
                const imageUrl = coverImageId ? `/api/attachments/${coverImageId}`
                    : Array.from(template.content.querySelectorAll("img[src]"), (image) => image.getAttribute("src") ?? "")
                        .find((source) => source && isPostImageSource(source));
                return {
                    id,
                    title,
                    href: `/${encodeURIComponent(boardUrl)}/${id}`,
                    boardName: boardName ?? boardUrl,
                    isBoardPublic: true,
                    excerpt: formatPostExcerpt(template.content.textContent ?? ""),
                    imageUrl,
                };
            });
            setPages((current) => [...current, { cards, hasNext: data.hasNext }]);
        } catch {
            setError(true);
        } finally {
            inFlight.current = false;
            setLoading(false);
        }
    }, [hasNext, lastPostId]);

    useEffect(() => {
        const target = sentinel.current;
        if (!target || !hasNext || error || typeof IntersectionObserver === "undefined") return;

        const observer = new IntersectionObserver(([entry]) => {
            if (entry.isIntersecting) void load();
        }, { rootMargin: "0px 0px 240px" });
        observer.observe(target);
        return () => observer.disconnect();
    }, [error, hasNext, load]);

    return (
        <>
            <div className={styles.postList}>
                {[initial, ...pages].flatMap(({ cards }) =>
                    cards.map(({ id, ...card }) => <PostCard key={id} {...card} coverAbove />))}
            </div>
            {hasNext && (
                <div className="text-center mt-3" ref={sentinel}>
                    {error && <p role="alert" className="small text-danger">글을 더 불러오지 못했습니다.</p>}
                    <button type="button" className="btn btn-sm btn-outline-secondary rounded-3"
                        disabled={loading} onClick={() => void load()}>
                        {loading ? "불러오는 중…" : error ? "다시 시도" : "더 보기"}
                    </button>
                </div>
            )}
        </>
    );
}
