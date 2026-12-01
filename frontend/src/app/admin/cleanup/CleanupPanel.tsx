"use client";

import { useEffect, useState } from "react";

type CleanupTargets = {
    deletedPosts: { id: number; title: string; boardName: string; deletedAt: string }[];
    orphanFiles: { id: string; name: string; sizeBytes: number; createdAt: string; storageOnly: boolean }[];
    uploadGraceHours: number;
};

const endpoint = "/api/admin/cleanup";
const dateFormat = new Intl.DateTimeFormat("ko-KR", {
    dateStyle: "medium",
    timeStyle: "short",
    timeZone: "Asia/Seoul",
});
const formatSize = new Intl.NumberFormat("ko-KR", { maximumFractionDigits: 2 });

async function readTargets(signal?: AbortSignal): Promise<CleanupTargets> {
    const response = await fetch(endpoint, { cache: "no-store", signal });
    if (!response.ok) throw new Error("정리 대상을 불러오지 못했습니다.");
    return (await response.json()).data;
}

export default function CleanupPanel() {
    const [targets, setTargets] = useState<CleanupTargets>();
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [status, setStatus] = useState("");

    useEffect(() => {
        const controller = new AbortController();
        readTargets(controller.signal).then(setTargets, () => {
            if (!controller.signal.aborted) setError("정리 대상을 불러오지 못했습니다.");
        });
        return () => controller.abort();
    }, []);

    async function purge(kind: "posts" | "files" | "storage-files", id: number | string, name: string) {
        if (busy || !window.confirm(`‘${name}’을 영구 삭제할까요? 삭제한 항목은 복구할 수 없습니다.`)) return;

        setBusy(true);
        setError("");
        setStatus("");
        try {
            const response = await fetch(`${endpoint}/${kind}/${encodeURIComponent(id)}`, { method: "DELETE" });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "항목을 삭제하지 못했습니다.");
                return;
            }
            setTargets((current) => current && ({
                ...current,
                deletedPosts: kind === "posts" ? current.deletedPosts.filter((post) => post.id !== id) : current.deletedPosts,
                orphanFiles: kind !== "posts" ? current.orphanFiles.filter((file) => file.id !== id) : current.orphanFiles,
            }));
            setStatus("영구 삭제했습니다.");
            setTargets(await readTargets());
        } catch {
            setError("요청 결과를 확인하지 못했습니다. 목록을 새로고침해 주세요.");
        } finally {
            setBusy(false);
        }
    }

    return (
        <>
            {error && <p className="text-danger" role="alert">{error}</p>}
            {status && <p role="status">{status}</p>}
            {!targets && !error && <p role="status">정리 대상을 불러오는 중…</p>}
            {targets && (
                <>
                    <section className="mb-5" aria-labelledby="deleted-posts">
                        <h2 className="h5" id="deleted-posts">삭제된 게시글</h2>
                        <p className="text-body-secondary">글을 영구 삭제하면 연결된 첨부파일은 고아 파일로 분류됩니다.</p>
                        {targets.deletedPosts.length ? (
                            <div className="table-responsive">
                                <table className="table align-middle">
                                    <thead><tr><th scope="col">제목</th><th scope="col">게시판</th>
                                        <th scope="col">삭제 일시</th><th scope="col">작업</th></tr></thead>
                                    <tbody>
                                        {targets.deletedPosts.map((post) => (
                                            <tr key={post.id}>
                                                <td className="text-break">{post.title}</td>
                                                <td>{post.boardName}</td>
                                                <td>{dateFormat.format(new Date(post.deletedAt))}</td>
                                                <td><button type="button" className="btn btn-sm btn-outline-danger text-nowrap"
                                                    disabled={busy} onClick={() => void purge("posts", post.id, post.title)}>
                                                    영구 삭제
                                                </button></td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        ) : <p>삭제된 게시글이 없습니다.</p>}
                    </section>
                    <section aria-labelledby="orphan-files">
                        <h2 className="h5" id="orphan-files">고아 파일</h2>
                        <p className="text-body-secondary">
                            게시글에 연결되지 않았거나 저장소에만 남은 파일입니다. 업로드 또는 마지막 수정 후
                            {" "}{targets.uploadGraceHours}시간부터 정리할 수 있습니다.
                        </p>
                        {targets.orphanFiles.length ? (
                            <div className="table-responsive">
                                <table className="table align-middle">
                                    <thead><tr><th scope="col">파일명</th><th scope="col">용량</th>
                                        <th scope="col">업로드·수정 일시</th><th scope="col">작업</th></tr></thead>
                                    <tbody>
                                        {targets.orphanFiles.map((file) => (
                                            <tr key={file.id}>
                                                <td className="text-break">
                                                    {file.name.normalize("NFC")}
                                                    {file.storageOnly && <small className="d-block text-body-secondary">저장소에만 남음</small>}
                                                </td>
                                                <td className="text-nowrap">{file.sizeBytes < 1024 * 1024
                                                    ? `${formatSize.format(file.sizeBytes / 1024)} KB`
                                                    : `${formatSize.format(file.sizeBytes / (1024 * 1024))} MB`}</td>
                                                <td>{dateFormat.format(new Date(file.createdAt))}</td>
                                                <td><button type="button" className="btn btn-sm btn-outline-danger text-nowrap"
                                                    disabled={busy}
                                                    onClick={() => void purge(file.storageOnly ? "storage-files" : "files", file.id, file.name)}>
                                                    영구 삭제
                                                </button></td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        ) : <p>정리할 고아 파일이 없습니다.</p>}
                    </section>
                </>
            )}
        </>
    );
}
