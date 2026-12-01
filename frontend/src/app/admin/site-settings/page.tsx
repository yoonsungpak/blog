import Link from "next/link";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { DEFAULT_THEME_COLOR, getSiteSettings } from "@/lib/site-settings/siteSettings";
import { getCurrentUser } from "@/lib/user/service/UserService";
import SiteSettingsForm from "./SiteSettingsForm";

export const metadata = { title: "사이트 설정" };

async function SiteSettingsPageContent() {
    const user = await getCurrentUser();
    if (user?.role !== "ADMIN") notFound();

    const settings = await getSiteSettings();
    return (
        <section className="py-5" aria-labelledby="site-settings-title">
            <header className="d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
                <h1 id="site-settings-title" className="h3 mb-0">사이트 설정</h1>
                <Link className="btn btn-sm btn-outline-secondary rounded-3" href="/admin">
                    관리자 메뉴
                </Link>
            </header>
            <SiteSettingsForm settings={settings} defaultThemeColor={DEFAULT_THEME_COLOR} />
        </section>
    );
}

export default function SiteSettingsPage() {
    return <Suspense fallback={null}><SiteSettingsPageContent /></Suspense>;
}
