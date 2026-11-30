import Link from "next/link";

export default function BoardPagination({ boardUrl, currentPage, pageCount }: {
    boardUrl: string;
    currentPage: number;
    pageCount: number;
}) {
    if (pageCount < 2) return null;

    const pathname = `/${encodeURIComponent(boardUrl)}`;
    const href = (page: number) => page === 1 ? pathname : { pathname, query: { page } };
    const firstPage = Math.max(1, Math.min(currentPage - 2, pageCount - 4));
    const pages = Array.from({ length: Math.min(5, pageCount) }, (_, index) => firstPage + index);

    return (
        <nav className="d-flex flex-wrap justify-content-center gap-2 mt-4" aria-label="게시판 페이지">
            {currentPage > 1 && <Link className="btn btn-sm btn-outline-secondary rounded-3" href={href(currentPage - 1)}>이전</Link>}
            {pages.map((page) => page === currentPage ? (
                <span key={page} className="btn btn-sm btn-dark rounded-3" aria-current="page">{page}</span>
            ) : (
                <Link key={page} className="btn btn-sm btn-outline-secondary rounded-3"
                    href={href(page)} aria-label={`${page}페이지`}>{page}</Link>
            ))}
            {currentPage < pageCount && <Link className="btn btn-sm btn-outline-secondary rounded-3" href={href(currentPage + 1)}>다음</Link>}
        </nav>
    );
}
