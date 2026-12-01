import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import PostCard from "@/components/posts/PostCard/PostCard";
import { toPostCard } from "@/lib/post/postFeedData";
import { searchVisiblePosts } from "@/lib/post/repository/PostRepository";

export const metadata: Metadata = { title: "글 검색", robots: { index: false } };

type SearchParams = Promise<{ q?: string | string[]; page?: string | string[] }>;
const pageSize = 12;

async function SearchResults({ searchParams }: { searchParams: SearchParams }) {
    const params = await searchParams;
    const query = typeof params.q === "string" ? params.q.trim().replace(/\s+/g, " ") : "";
    const requestedPage = typeof params.page === "string" && /^[1-9]\d*$/.test(params.page) ? Number(params.page) : 1;
    const page = Number.isSafeInteger(requestedPage * pageSize) ? requestedPage : 1;
    const validQuery = query.length > 0 && query.length <= 100;
    const results = validQuery ? await searchVisiblePosts(query, page, pageSize) : null;

    return (
        <>
            <form className="d-flex gap-2 mb-4" action="/search" method="get">
                <label className="visually-hidden" htmlFor="search-results-query">제목 또는 본문 검색</label>
                <input className="form-control" id="search-results-query" type="search" name="q"
                    defaultValue={query.slice(0, 100)} maxLength={100} placeholder="제목 또는 본문 검색" required />
                <button className="btn btn-dark text-nowrap" type="submit">검색</button>
            </form>
            {!validQuery && <p className="text-body-secondary">
                {query ? "검색어는 100자까지 입력할 수 있습니다." : "검색어를 입력해 주세요."}
            </p>}
            {results && (
                <>
                    <h2 className="h5 mb-3">‘{query}’ 검색 결과</h2>
                    {results.rows.length === 0 && <p className="text-body-secondary">검색 결과가 없습니다.</p>}
                    {results.rows.map(toPostCard).map(({ id, ...card }) => <PostCard key={id} {...card} />)}
                    {(page > 1 || results.hasNext) && (
                        <nav className="mt-4 d-flex justify-content-center align-items-center gap-3" aria-label="검색 결과 페이지">
                            {page > 1 && <Link className="btn btn-sm btn-outline-secondary"
                                href={{ pathname: "/search", query: { q: query, page: page - 1 } }}>이전</Link>}
                            <span className="small">{page}페이지</span>
                            {results.hasNext && <Link className="btn btn-sm btn-outline-secondary"
                                href={{ pathname: "/search", query: { q: query, page: page + 1 } }}>다음</Link>}
                        </nav>
                    )}
                </>
            )}
        </>
    );
}

export default function SearchPage({ searchParams }: { searchParams: SearchParams }) {
    return (
        <section className="py-5 mx-auto" style={{ maxWidth: "45rem" }} aria-labelledby="search-title">
            <h1 className="h3 mb-3" id="search-title">글 검색</h1>
            <Suspense fallback={<p role="status">검색 결과를 불러오는 중…</p>}>
                <SearchResults searchParams={searchParams} />
            </Suspense>
        </section>
    );
}
