import { notFound } from "next/navigation";
import { Suspense } from "react";
import BoardRepository from "@/lib/board/repository/BoardRepository";
import { getPostEditorUser } from "@/lib/user/service/UserService";
import WritePostForm from "./WritePostForm";

export const metadata = { title: "글 작성 | Blog" };

export default function WritePage({ params }: PageProps<"/[board]/write">) {
    return <Suspense fallback={null}><WritePageContent params={params} /></Suspense>;
}

async function WritePageContent({ params }: Pick<PageProps<"/[board]/write">, "params">) {
    const [{ board: boardId }, user, boards] = await Promise.all([
        params, getPostEditorUser(), new BoardRepository().findVisible(),
    ]);
    const board = boards.find(({ id }) => String(id) === boardId);
    if (!user || !board?.url) notFound();

    return <WritePostForm boardId={boardId} boardName={board.name ?? board.url} boardUrl={board.url} />;
}
