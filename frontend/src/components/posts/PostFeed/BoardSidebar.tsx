"use client";

import { useEffect, useId, useRef, useState, type ReactNode } from "react";
import styles from "./PostFeed.module.css";

export default function BoardSidebar({ children, drawer = false }: { children: ReactNode; drawer?: boolean }) {
    const menuId = useId();
    const [expanded, setExpanded] = useState(false);
    const panel = useRef<HTMLDialogElement>(null);
    const sidebar = useRef<HTMLElement>(null);
    const desktopMenu = useRef<HTMLElement>(null);

    useEffect(() => {
        if (!drawer) return;

        const desktop = window.matchMedia("(min-width: 992px)");
        const closeOnDesktop = (event: MediaQueryListEvent) => {
            if (event.matches) panel.current?.close();
        };
        desktop.addEventListener("change", closeOnDesktop);
        return () => desktop.removeEventListener("change", closeOnDesktop);
    }, [drawer]);

    useEffect(() => {
        const container = sidebar.current;
        const menu = desktopMenu.current;
        const layout = container?.parentElement;
        if (!drawer || !container || !menu || !layout) return;

        const motion = window.matchMedia("(min-width: 992px) and (prefers-reduced-motion: no-preference)");
        let previousScroll = window.scrollY;
        let previousTop = container.getBoundingClientRect().top;
        let offset = 0;
        let frame = 0;
        let lastScrollTime = 0;

        const reset = () => {
            window.cancelAnimationFrame(frame);
            frame = 0;
            offset = 0;
            lastScrollTime = 0;
            previousScroll = window.scrollY;
            previousTop = container.getBoundingClientRect().top;
            menu.style.removeProperty("transform");
        };

        const updateRestingTop = () => {
            const initialTop = layout.getBoundingClientRect().top + window.scrollY;
            container.style.setProperty("--board-resting-top", `${Math.max(0, initialTop)}px`);
            reset();
        };

        const animate = (time: number) => {
            frame = 0;
            const scroll = window.scrollY;
            const top = container.getBoundingClientRect().top;
            // A nonzero difference means sticky positioning absorbed part of the scroll.
            const stickyMovement = scroll - previousScroll + top - previousTop;
            previousScroll = scroll;
            previousTop = top;
            const hiddenOffset = -Math.max(0, top + menu.offsetHeight);
            offset = Math.max(hiddenOffset, Math.min(0, offset - stickyMovement));
            if (time - lastScrollTime >= 100) offset *= .84;

            if (Math.abs(offset) < .25) {
                offset = 0;
                menu.style.removeProperty("transform");
                return;
            }

            menu.style.transform = `translateY(${offset}px)`;
            frame = window.requestAnimationFrame(animate);
        };

        function onScroll() {
            if (!motion.matches) return;
            lastScrollTime = performance.now();
            if (!frame) frame = window.requestAnimationFrame(animate);
        }

        window.addEventListener("scroll", onScroll, { passive: true });
        window.addEventListener("resize", updateRestingTop);
        motion.addEventListener("change", updateRestingTop);
        updateRestingTop();
        return () => {
            window.removeEventListener("scroll", onScroll);
            window.removeEventListener("resize", updateRestingTop);
            motion.removeEventListener("change", updateRestingTop);
            container.style.removeProperty("--board-resting-top");
            reset();
        };
    }, [drawer]);

    if (drawer) {
        return (
            <aside ref={sidebar} className={`${styles.boardSidebar} ${styles.drawerSidebar}`}>
                <button className={styles.drawerToggle} type="button" aria-haspopup="dialog" aria-controls={menuId}
                    aria-expanded={expanded} onClick={() => {
                        panel.current?.showModal();
                        setExpanded(true);
                    }}>
                    <span className={styles.menuIcon} aria-hidden="true" />
                    게시판
                </button>
                <nav ref={desktopMenu} className={styles.boardMenu} aria-label="게시판">{children}</nav>
                <dialog ref={panel} id={menuId} className={styles.drawer} aria-labelledby={`${menuId}-title`}
                    onClose={() => setExpanded(false)} onClick={(event) => {
                        if (event.target === event.currentTarget) panel.current?.close();
                    }}>
                    <div className={styles.drawerContent}>
                        <header className="d-flex align-items-center justify-content-between gap-2">
                            <h2 id={`${menuId}-title`} className="h6 mb-0">게시판</h2>
                            <button className="btn-close" type="button" aria-label="닫기" autoFocus
                                onClick={() => panel.current?.close()} />
                        </header>
                        <nav className={styles.boardMenu} data-expanded="true" aria-label="게시판"
                            onClick={(event) => {
                                if (event.target instanceof Element && event.target.closest("a")) panel.current?.close();
                            }}>
                            {children}
                        </nav>
                    </div>
                </dialog>
            </aside>
        );
    }

    return (
        <div className={styles.boardSidebar}>
            <button
                className={styles.boardToggle}
                type="button"
                aria-controls={menuId}
                aria-expanded={expanded}
                onClick={() => setExpanded(!expanded)}
            >
                <span className={styles.menuIcon} aria-hidden="true" />
                게시판
            </button>
            <nav className={styles.boardMenu} id={menuId} data-expanded={expanded} aria-label="게시판">
                {children}
            </nav>
        </div>
    );
}
