import { cookies } from "next/headers";
import Link from "next/link";
import LogoutButton from "@/components/auth/LogoutButton";
import { getSessionBySid } from "@/lib/auth/getCurrentSession";
import { getSiteSettings } from "@/lib/site-settings/siteSettings";
import UserService from "@/lib/user/service/UserService";
import styles from "./SiteShell.module.css";

export default async function Navbar() {
    const sid = (await cookies()).get("sid")?.value;
    const [session, isAdmin, { siteTitle }] = await Promise.all([
        getSessionBySid(sid),
        sid ? new UserService().isAdmin(sid).catch(() => false) : false,
        getSiteSettings(),
    ]);

    return (
        <nav className={styles.navbar} aria-label="주 메뉴">
            <Link className={styles.wordmark} href="/">{siteTitle}</Link>
            <div className={styles.actions}>
                <div className={styles.account}>
                    {session
                        ? <>
                            <Link className={styles.username} href="/mypage" aria-label="마이페이지"
                                title="마이페이지">
                                {session.username ? `${session.username}님` : "마이페이지"}
                            </Link>
                            {isAdmin && <Link className={styles.authAction} href="/admin">관리자</Link>}
                            <LogoutButton className={styles.authAction} />
                        </>
                        : <Link className={styles.authAction} href="/login">로그인</Link>}
                </div>
                <div className={styles.search}>
                    <label className="visually-hidden" htmlFor="post-search">글 검색</label>
                    <input className="form-control" id="post-search" type="search" placeholder="글 검색" />
                </div>
            </div>
        </nav>
    );
}
