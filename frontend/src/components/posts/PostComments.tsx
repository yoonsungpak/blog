"use client";

import { type SubmitEvent, useEffect, useId, useRef, useState } from "react";
import { CaptchaError, getSubmissionCaptchaHeaders } from "@/components/auth/submissionCaptcha";
import { formatExactPostTime, formatRelativePostTime } from "@/lib/post/postTime";
import styles from "./PostComments.module.css";

type CommentMessageData = {
    id: number;
    nickname: string;
    content: string;
    authorId?: string | null;
    isGuest: boolean;
    isPostAuthor: boolean;
    ipPrefix?: string;
    createdAt: string;
};

type RootComment = CommentMessageData & {
    parentId: null;
    replies: (CommentMessageData & { parentId: number })[];
};

function isCommentMessage(value: unknown): value is CommentMessageData {
    if (!value || typeof value !== "object") return false;
    const comment = value as Partial<CommentMessageData>;
    return Number.isSafeInteger(comment.id)
        && typeof comment.nickname === "string"
        && typeof comment.content === "string"
        && (comment.authorId == null || typeof comment.authorId === "string")
        && typeof comment.isGuest === "boolean"
        && typeof comment.isPostAuthor === "boolean"
        && typeof comment.createdAt === "string"
        && (comment.ipPrefix === undefined || typeof comment.ipPrefix === "string");
}

function isRootComment(value: unknown): value is RootComment {
    if (!isCommentMessage(value)) return false;
    const root = value as Partial<RootComment>;
    return root.parentId === null && Array.isArray(root.replies)
        && root.replies.every((reply) => isCommentMessage(reply) && reply.parentId === root.id);
}

function guestIpPrefix(comment: CommentMessageData) {
    if (!comment.isGuest || !comment.ipPrefix) return null;
    const prefix = comment.ipPrefix.replace(/\/16$/, "");
    if (/^\d{1,3}\.\d{1,3}$/.test(prefix) && prefix.split(".").every((part) => Number(part) <= 255)) {
        return prefix;
    }
    if (/^[\da-f]{1,4}(?:::)?$/i.test(prefix)) return prefix;
    return null;
}

function CommentMessage({ comment, now }: { comment: CommentMessageData; now: number }) {
    const prefix = guestIpPrefix(comment);
    const date = new Date(comment.createdAt);
    const exact = Number.isNaN(date.getTime()) ? null : formatExactPostTime(date);
    return (
        <>
            <div className="d-flex flex-wrap align-items-baseline gap-2">
                <strong className="text-break">{comment.nickname}</strong>
                {!comment.isGuest && comment.isPostAuthor === true && <span className={styles.authorBadge}>작성자</span>}
                {prefix && <span className="small text-body-secondary">({prefix})</span>}
                {exact !== null && (
                    <time className="small text-body-secondary" dateTime={date.toISOString()} title={exact}>
                        {formatRelativePostTime(date, exact, now)}
                    </time>
                )}
            </div>
            <p className={styles.message}>{comment.content}</p>
        </>
    );
}

type CommentAction = "edit" | "delete";

function CommentActions({ endpoint, content, requiresPassword, hasReplies, onChanged }: {
    endpoint: string;
    content: string;
    requiresPassword: boolean;
    hasReplies: boolean;
    onChanged: (action: CommentAction) => void;
}) {
    const fieldId = useId();
    const [action, setAction] = useState<CommentAction | null>(null);
    const [pending, setPending] = useState(false);
    const [error, setError] = useState("");
    const editing = action === "edit";
    const actionLabel = editing ? "수정" : "삭제";

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!action || pending) return;
        const fields = new FormData(event.currentTarget);
        const editedContent = String(fields.get("content") ?? "").trim();
        if (editing && !editedContent) {
            setError("댓글 내용을 입력해 주세요.");
            return;
        }
        const password = fields.get("password");
        setPending(true);
        setError("");
        try {
            const response = await fetch(endpoint, {
                method: editing ? "PATCH" : "DELETE",
                redirect: "error",
                ...((editing || requiresPassword) && {
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        ...(editing && { content: editedContent }),
                        ...(requiresPassword && { password }),
                    }),
                }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : `댓글을 ${actionLabel}하지 못했습니다.`);
                return;
            }
            setAction(null);
            onChanged(action);
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setPending(false);
        }
    }

    if (!action) {
        return (
            <>
                <button className="btn btn-sm btn-outline-secondary mt-2 me-2" type="button"
                    onClick={() => setAction("edit")}>수정</button>
                <button className="btn btn-sm btn-outline-danger mt-2" type="button"
                    onClick={() => setAction("delete")}>삭제</button>
            </>
        );
    }

    return (
        <form className="d-grid gap-2 mt-2" method="post" onSubmit={submit}>
            {editing ? (
                <div>
                    <label className="form-label small" htmlFor={`${fieldId}-content`}>수정할 댓글 내용</label>
                    <textarea id={`${fieldId}-content`} className="form-control" name="content" rows={3}
                        defaultValue={content} required maxLength={255} disabled={pending} />
                </div>
            ) : (
                <p className="small mb-0">{hasReplies ? "댓글을 삭제하면 답글도 숨겨집니다." : "이 댓글을 삭제할까요?"}</p>
            )}
            {requiresPassword && (
                <div>
                    <label className="form-label small" htmlFor={`${fieldId}-password`}>댓글 비밀번호</label>
                    <input id={`${fieldId}-password`} className="form-control form-control-sm" name="password" type="password"
                        required maxLength={255} autoComplete="off" disabled={pending} />
                </div>
            )}
            {error && <p className="small text-danger mb-0" role="alert">{error}</p>}
            <div className="d-flex gap-2">
                <button className="btn btn-sm btn-outline-secondary" type="button" disabled={pending}
                    onClick={() => { setAction(null); setError(""); }}>취소</button>
                <button className={`btn btn-sm ${editing ? "btn-dark" : "btn-danger"}`} type="submit" disabled={pending}>
                    {pending ? `${actionLabel} 중…` : editing ? "수정 저장" : "삭제 확인"}
                </button>
            </div>
        </form>
    );
}

function CommentComposer({ endpoint, signedIn, parentId, onPosted, onCancel }: {
    endpoint: string;
    signedIn: boolean;
    parentId?: number;
    onPosted: () => void;
    onCancel?: () => void;
}) {
    const fieldId = useId();
    const captchaContainer = useRef<HTMLDivElement>(null);
    const [pending, setPending] = useState(false);
    const [error, setError] = useState("");
    const label = parentId === undefined ? "댓글" : "대댓글";

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending) return;
        const form = event.currentTarget;
        const fields = new FormData(form);
        const content = String(fields.get("content") ?? "").trim();
        const nickname = String(fields.get("nickname") ?? "").trim();
        const password = String(fields.get("password") ?? "");
        if (!content || (!signedIn && (!nickname || !password.trim()))) {
            setError(signedIn ? "내용을 입력해 주세요." : "닉네임과 비밀번호, 내용을 입력해 주세요.");
            return;
        }

        setPending(true);
        setError("");
        try {
            const response = await fetch(endpoint, {
                method: "POST",
                redirect: "error",
                headers: { "Content-Type": "application/json", ...(!signedIn && await getSubmissionCaptchaHeaders(captchaContainer.current, "turnstile", "guest_comment")) },
                body: JSON.stringify({
                    content,
                    ...(parentId !== undefined && { parent_id: String(parentId) }),
                    ...(!signedIn && { nickname, password }),
                }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : `${label}을 등록하지 못했습니다.`);
                return;
            }
            form.reset();
            onPosted();
        } catch (error) {
            setError(error instanceof CaptchaError ? error.message : "서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setPending(false);
        }
    }

    return (
        <form className="d-grid gap-2" method="post" onSubmit={submit}>
            <fieldset className="d-grid gap-2" disabled={pending}>
                {!signedIn && (
                    <div className="row g-2">
                        <div className="col-sm-6">
                            <label className="form-label small mb-1" htmlFor={`${fieldId}-nickname`}>닉네임</label>
                            <input className="form-control" id={`${fieldId}-nickname`} name="nickname" maxLength={255} required />
                        </div>
                        <div className="col-sm-6">
                            <label className="form-label small mb-1" htmlFor={`${fieldId}-password`}>비밀번호</label>
                            <input className="form-control" id={`${fieldId}-password`} name="password" type="password"
                                autoComplete="new-password" maxLength={255} required />
                        </div>
                    </div>
                )}
                <div>
                    <label className="form-label small mb-1" htmlFor={`${fieldId}-content`}>{label} 내용</label>
                    <textarea className="form-control" id={`${fieldId}-content`} name="content" rows={3} maxLength={255} required />
                </div>
            </fieldset>
            {!signedIn && <div ref={captchaContainer} />}
            {error && <p className="small text-danger mb-0" role="alert">{error}</p>}
            <div className="d-flex justify-content-end gap-2">
                {onCancel && <button className="btn btn-sm btn-outline-secondary" type="button"
                    disabled={pending} onClick={onCancel}>취소</button>}
                <button className="btn btn-sm btn-dark" type="submit" disabled={pending}>
                    {pending ? "등록 중…" : `${label} 등록`}
                </button>
            </div>
        </form>
    );
}

export default function PostComments({ boardSlug, postId, viewerId, isAdmin }: {
    boardSlug: string;
    postId: number;
    viewerId?: string;
    isAdmin: boolean;
}) {
    const signedIn = viewerId !== undefined;
    const endpoint = `/api/boards/${encodeURIComponent(boardSlug)}/posts/${postId}/comments`;
    const [loaded, setLoaded] = useState<{ comments: RootComment[]; now: number }>();
    const [loadFailed, setLoadFailed] = useState(false);
    const [revision, setRevision] = useState(0);
    const [replyTo, setReplyTo] = useState<number | null>(null);

    useEffect(() => {
        const controller = new AbortController();
        async function load() {
            try {
                const response = await fetch(endpoint, { cache: "no-store", signal: controller.signal });
                if (!response.ok) throw new Error("Comment list request failed");
                const { data } = await response.json();
                const list: unknown = data?.comments;
                if (!Array.isArray(list) || !list.every(isRootComment)) throw new Error("Invalid comment list");
                if (!controller.signal.aborted) {
                    setLoaded({ comments: list, now: Date.now() });
                    setLoadFailed(false);
                }
            } catch {
                if (!controller.signal.aborted) setLoadFailed(true);
            }
        }
        void load();
        return () => controller.abort();
    }, [endpoint, revision]);

    function reload() {
        setLoadFailed(false);
        setRevision((current) => current + 1);
    }

    function commentActions(comment: CommentMessageData, hasReplies = false) {
        if (!isAdmin && !comment.isGuest && (!viewerId || viewerId !== comment.authorId)) return null;
        return <CommentActions endpoint={`${endpoint}/${comment.id}`} content={comment.content}
            requiresPassword={comment.isGuest && !isAdmin} hasReplies={hasReplies}
            onChanged={(action) => {
                if (action === "delete") {
                    setReplyTo((current) => current === comment.id ? null : current);
                }
                reload();
            }} />;
    }

    return (
        <section className="mt-5 pt-4 border-top" aria-labelledby="post-comments">
            <h2 className="h5 mb-3" id="post-comments">댓글</h2>
            {loadFailed ? (
                <div className="d-flex flex-wrap align-items-center gap-2 mb-3">
                    <p className="small text-body-secondary mb-0" role="status">댓글을 불러오지 못했습니다.</p>
                    <button type="button" className="btn btn-sm btn-outline-secondary" onClick={reload}>다시 시도</button>
                </div>
            ) : !loaded ? <p className="small text-body-secondary" role="status">댓글을 불러오는 중…</p>
                : loaded.comments.length === 0 && <p className="small text-body-secondary">아직 댓글이 없습니다.</p>}
            {loaded && loaded.comments.length > 0 && (
                <ol className="list-unstyled mb-4">
                    {loaded.comments.map((comment) => (
                        <li key={comment.id} className="border-bottom py-3">
                            <CommentMessage comment={comment} now={loaded.now} />
                            <button className="btn btn-sm btn-outline-secondary mt-2 me-2" type="button"
                                aria-expanded={replyTo === comment.id}
                                onClick={() => setReplyTo(replyTo === comment.id ? null : comment.id)}>답글</button>
                            {commentActions(comment, comment.replies.length > 0)}
                            {comment.replies.length > 0 && (
                                <ol className={`list-unstyled ${styles.replies}`} aria-label="대댓글">
                                    {comment.replies.map((reply) => (
                                        <li key={reply.id} className="mb-3">
                                            <CommentMessage comment={reply} now={loaded.now} />
                                            {commentActions(reply)}
                                        </li>
                                    ))}
                                </ol>
                            )}
                            {replyTo === comment.id && (
                                <div className={styles.replies}>
                                    <CommentComposer key={comment.id} endpoint={endpoint} signedIn={signedIn}
                                        parentId={comment.id} onCancel={() => setReplyTo(null)}
                                        onPosted={() => { setReplyTo(null); reload(); }} />
                                </div>
                            )}
                        </li>
                    ))}
                </ol>
            )}
            <CommentComposer endpoint={endpoint} signedIn={signedIn} onPosted={reload} />
        </section>
    );
}
