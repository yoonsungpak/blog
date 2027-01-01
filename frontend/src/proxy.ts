import { type NextRequest, NextResponse } from "next/server";
import UserService from "@/lib/user/service/UserService";

export async function proxy(request: NextRequest) {
    const sid = request.cookies.get("sid")?.value;
    if (sid && await new UserService().isAdmin(sid)) return NextResponse.next();

    return NextResponse.rewrite(request.nextUrl, { status: 404 });
}

export const config = { matcher: "/about/edit" };
