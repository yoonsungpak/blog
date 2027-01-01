import "server-only";
import { eq } from "drizzle-orm";
import { integer, sqliteTable, text } from "drizzle-orm/sqlite-core";
import { connection } from "next/server";
import { cache } from "react";
import { getDb } from "@/lib/db/getDb";

const siteSettings = sqliteTable("site_settings", {
    id: integer("id").primaryKey(),
    aboutEnabled: integer("about_enabled", { mode: "boolean" }).notNull(),
    siteTitle: text("site_title").notNull(),
    siteDescription: text("site_description").notNull(),
    profileName: text("profile_name").notNull(),
    profileBio: text("profile_bio").notNull(),
    themeColor: text("theme_color").notNull(),
    githubUrl: text("github_url").notNull(),
    faviconImage: text("favicon_image"),
    profileImage: text("profile_image"),
});

export const DEFAULT_THEME_COLOR = "#28533c";

const defaults = {
    aboutEnabled: false,
    siteTitle: "Blog",
    siteDescription: "블로그를 만들면서 결정한 것과 배운 것을 기록합니다.",
    profileName: "",
    profileBio: "",
    themeColor: DEFAULT_THEME_COLOR,
    githubUrl: "",
    faviconImage: null,
    profileImage: null,
};

export const getSiteSettings = cache(async () => {
    await connection();

    const settings = getDb().select({
        aboutEnabled: siteSettings.aboutEnabled,
        siteTitle: siteSettings.siteTitle,
        siteDescription: siteSettings.siteDescription,
        profileName: siteSettings.profileName,
        profileBio: siteSettings.profileBio,
        themeColor: siteSettings.themeColor,
        githubUrl: siteSettings.githubUrl,
        faviconImage: siteSettings.faviconImage,
        profileImage: siteSettings.profileImage,
    }).from(siteSettings).where(eq(siteSettings.id, 1)).get();
    if (!settings) return defaults;
    return {
        ...settings,
        themeColor: /^#[0-9a-f]{6}$/i.test(settings.themeColor) ? settings.themeColor : defaults.themeColor,
    };
});
