import Link from "next/link";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { getCurrentUser } from "@/lib/user/service/UserService";
import CleanupPanel from "./CleanupPanel";

export const metadata = { title: "정리" };

async function CleanupPageContent() {
    const user = await getCurrentUser();
    if (user?.role !== "ADMIN") notFound();

    return (
        <section className="py-5" aria-labelledby="cleanup-title">
            <header className="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-4">
                <h1 className="h3 mb-0" id="cleanup-title">정리</h1>
                <Link className="btn btn-sm btn-outline-secondary rounded-3" href="/admin">관리자 메뉴</Link>
            </header>
            <CleanupPanel />
        </section>
    );
}

export default function CleanupPage() {
    return <Suspense fallback={null}><CleanupPageContent /></Suspense>;
}
