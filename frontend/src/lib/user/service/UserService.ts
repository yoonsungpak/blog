import "server-only";
import { cache } from "react";
import { getCurrentSession, getSessionBySid } from "@/lib/auth/getCurrentSession";
import UserRepository from "../repository/UserRepository";

export const getPostEditorUser = cache(async () => {
    const session = await getCurrentSession();
    if (!session?.userId) return undefined;

    const user = await new UserRepository().findById(session.userId);
    return user?.role === "ADMIN" || user?.role === "WRITER" ? user : undefined;
});

export default class UserService {
    private readonly userRepository = new UserRepository();

    public async isAdmin(sessionId: string): Promise<boolean> {
        const session = await getSessionBySid(sessionId);
        if (!session?.userId) {
            return false;
        }

        const user = await this.userRepository.findById(session.userId);
        return user?.role === "ADMIN";
    }
}
