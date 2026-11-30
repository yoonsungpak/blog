"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import type { getHomePostPage } from "@/lib/post/postFeedData";
import PostCard from "../PostCard/PostCard";
import styles from "./PostFeed.module.css";

type PostPage = Awaited<ReturnType<typeof getHomePostPage>>;

export default function InfinitePostList({ initial }: { initial: PostPage }) {
    const [pages, setPages] = useState<PostPage[]>([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState(false);
    const inFlight = useRef(false);
    const sentinel = useRef<HTMLDivElement>(null);
    const hasNext = (pages.at(-1) ?? initial).hasNext;
    const nextPage = pages.length + 2;

    const load = useCallback(async () => {
        if (!hasNext || inFlight.current) return;

        inFlight.current = true;
        setLoading(true);
        setError(false);
        try {
            const query = new URLSearchParams({ page: String(nextPage), limit: "5" });
            const response = await fetch(`/api/posts?${query}`, { cache: "no-store" });
            if (!response.ok) throw new Error("글 목록 요청에 실패했습니다.");

            const { data } = await response.json() as { data?: PostPage };
            if (!data || !Array.isArray(data.cards) || typeof data.hasNext !== "boolean") {
                throw new Error("글 목록 응답 형식이 올바르지 않습니다.");
            }
            setPages((current) => [...current, data]);
        } catch {
            setError(true);
        } finally {
            inFlight.current = false;
            setLoading(false);
        }
    }, [hasNext, nextPage]);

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
                {[initial, ...pages].flatMap(({ cards }) => cards.map(({ id, ...card }) => <PostCard key={id} {...card} />))}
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
