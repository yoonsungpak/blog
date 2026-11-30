"use client";

import { useEffect, useRef } from "react";

export default function PostReadingProgress({ articleId, className }: { articleId: string; className: string }) {
    const progress = useRef<HTMLProgressElement>(null);

    useEffect(() => {
        const article = document.getElementById(articleId);
        const bar = progress.current;
        if (!article || !bar) return;

        let frame = 0;
        const update = () => {
            frame = 0;
            const { top, bottom, height } = article.getBoundingClientRect();
            const viewport = window.innerHeight;
            const distance = height - viewport;
            bar.value = distance > 0
                ? Math.min(100, Math.max(0, -top / distance * 100))
                : (bottom <= viewport ? 100 : 0);
        };
        const schedule = () => {
            if (!frame) frame = window.requestAnimationFrame(update);
        };

        const observer = new ResizeObserver(schedule);
        observer.observe(article);
        window.addEventListener("scroll", schedule, { passive: true });
        window.addEventListener("resize", schedule);
        schedule();

        return () => {
            observer.disconnect();
            window.removeEventListener("scroll", schedule);
            window.removeEventListener("resize", schedule);
            window.cancelAnimationFrame(frame);
        };
    }, [articleId]);

    return <progress ref={progress} className={className} max={100} value={0} aria-label="글 읽기 진행률" />;
}
