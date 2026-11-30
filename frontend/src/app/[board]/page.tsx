import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import PostFeed from "@/components/posts/PostFeed/PostFeed";
import BoardRepository from "@/lib/board/repository/BoardRepository";

export async function generateMetadata({ params }: PageProps<"/[board]">): Promise<Metadata> {
    const [{ board }, boards] = await Promise.all([params, new BoardRepository().findVisible()]);
    return boards.some(({ url }) => url === board) ? {} : { title: "404 | Blog" };
}

export default function BoardPage({ params, searchParams }: PageProps<"/[board]">) {
    return (
        <Suspense fallback={null}>
            <BoardFeed params={params} searchParams={searchParams} />
        </Suspense>
    );
}

async function BoardFeed({ params, searchParams }: PageProps<"/[board]">) {
    const [{ board: slug }, { page }, boards] = await Promise.all([params, searchParams, new BoardRepository().findVisible()]);
    const board = boards.find(({ url }) => url === slug);

    if (!board) {
        notFound();
    }

    const requestedPage = typeof page === "string" && /^[1-9][0-9]*$/.test(page) ? Number(page) : 1;
    return <PostFeed board={board} page={Number.isSafeInteger(requestedPage) ? requestedPage : 1} />;
}
