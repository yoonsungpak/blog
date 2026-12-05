"use client";

import { type MouseEvent } from "react";
import { youtubeIdPattern } from "@/lib/post/linkPreview";

export default function PostBody({ html, className }: { html: string; className: string }) {
    function playVideo(event: MouseEvent<HTMLDivElement>) {
        if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || !(event.target instanceof Element)) return;
        const link = event.target.closest("figcaption > a");
        const figure = link?.closest<HTMLElement>('figure[data-link-preview="true"][data-youtube-id]');
        const id = figure?.dataset.youtubeId;
        if (!link || !figure || !id || !youtubeIdPattern.test(id) || figure.querySelector("iframe")) return;

        event.preventDefault();
        const player = document.createElement("iframe");
        player.src = `https://www.youtube-nocookie.com/embed/${id}?autoplay=1&playsinline=1`;
        player.title = "YouTube 영상";
        player.allow = "autoplay; encrypted-media; picture-in-picture; fullscreen";
        player.allowFullscreen = true;
        player.referrerPolicy = "strict-origin-when-cross-origin";
        figure.prepend(player);
        player.focus();
        link.textContent = "YouTube에서 열기";
    }

    return <div className={className} onClick={playVideo} dangerouslySetInnerHTML={{ __html: html }} />;
}
