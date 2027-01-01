import { notFound } from "next/navigation";
import { connection } from "next/server";
import { Suspense } from "react";
import { getAboutContent } from "@/lib/about/getAboutContent";
import { getCurrentUser } from "@/lib/user/service/UserService";
import EditAboutForm from "./EditAboutForm";

export const metadata = { title: "소개 수정" };

async function EditAboutContent() {
    await connection();
    const user = await getCurrentUser();
    if (user?.role !== "ADMIN") notFound();

    return <EditAboutForm initialContent={await getAboutContent()} />;
}

export default function EditAboutPage() {
    return <Suspense fallback={null}><EditAboutContent /></Suspense>;
}
