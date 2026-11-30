import { notFound } from "next/navigation";
import { Suspense } from "react";
import BoardRepository from "@/lib/board/repository/BoardRepository";
import { getPostEditorUser } from "@/lib/user/service/UserService";
import WritePostForm from "./WritePostForm";

export const metadata = { title: "글 작성 | Blog" };

export default function WritePage({ searchParams }: PageProps<"/write">) {
    return <Suspense fallback={null}><WritePageContent searchParams={searchParams} /></Suspense>;
}

async function WritePageContent({ searchParams }: Pick<PageProps<"/write">, "searchParams">) {
    const [{ board: boardUrl }, user, boards] = await Promise.all([
        searchParams, getPostEditorUser(), new BoardRepository().findVisible(),
    ]);
    if (!user) notFound();

    const options = boards.flatMap(({ id, name, url }) => url ? [{ id, name: name ?? url, url }] : []);
    const initialBoard = options.find(({ url }) => url === boardUrl);
    return <WritePostForm key={initialBoard?.id ?? "none"} boards={options} initialBoard={initialBoard} />;
}
