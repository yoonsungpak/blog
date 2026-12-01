import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { Suspense } from "react";
import authStyles from "@/components/auth/AuthForm.module.css";
import LogoutButton from "@/components/auth/LogoutButton";
import { getCurrentUser } from "@/lib/user/service/UserService";
import AccountNicknameForm from "./AccountNicknameForm";
import AccountPasswordModal from "./AccountPasswordModal";
import AccountWithdrawalModal from "./AccountWithdrawalModal";

export const metadata: Metadata = { title: "마이페이지" };

const roleLabels = { VISITOR: "방문자", WRITER: "작성자", ADMIN: "관리자" };
const joinedDate = new Intl.DateTimeFormat("ko-KR", { dateStyle: "medium", timeZone: "Asia/Seoul" });

async function AccountProfile() {
    const user = await getCurrentUser();
    if (!user) redirect("/login?redirect=%2Fmypage");

    return (
        <section className={authStyles.panel} aria-labelledby="mypage-title">
            <h1 id="mypage-title">마이페이지</h1>
            <div className="border rounded-4 p-3">
                <h2 className="h5 mb-3">계정 정보</h2>
                <dl className="row gy-2 mb-0 small">
                    <dt className="col-4 text-body-secondary">아이디</dt>
                    <dd className="col-8 mb-0 text-break">{user.username}</dd>
                    <dt className="col-4 text-body-secondary">역할</dt>
                    <dd className="col-8 mb-0">{roleLabels[user.role]}</dd>
                    <dt className="col-4 text-body-secondary">가입일</dt>
                    <dd className="col-8 mb-0">
                        <time dateTime={user.createdAt.toISOString()}>{joinedDate.format(user.createdAt)}</time>
                    </dd>
                </dl>
                <AccountNicknameForm nickname={user.nickname} />
            </div>
            <div className="mt-3 d-flex flex-wrap justify-content-end gap-2">
                <AccountPasswordModal />
                <LogoutButton className="btn btn-sm btn-outline-secondary rounded-3" />
                <AccountWithdrawalModal />
            </div>
        </section>
    );
}

export default function MyPage() {
    return (
        <Suspense fallback={null}>
            <AccountProfile />
        </Suspense>
    );
}
