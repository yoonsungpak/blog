import type { Metadata } from "next";
import { Suspense } from "react";
import SiteShell from "@/components/layout/SiteShell";
import { getSiteSettings } from "@/lib/site-settings/siteSettings";
import "bootstrap/dist/css/bootstrap.min.css";
import "./globals.css";

export async function generateMetadata(): Promise<Metadata> {
    const { siteTitle, siteDescription, faviconImage } = await getSiteSettings();
    return {
        title: { default: siteTitle, template: `%s | ${siteTitle}` },
        description: siteDescription || undefined,
        icons: faviconImage ? { icon: faviconImage } : undefined,
    };
}

async function SiteTheme() {
    const { themeColor } = await getSiteSettings();
    const channels = [1, 3, 5].map((offset) => {
        const channel = Number.parseInt(themeColor.slice(offset, offset + 2), 16) / 255;
        return channel <= 0.04045 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4;
    });
    const luminance = 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
    const lightAccent = luminance > 0.179;
    const foreground = lightAccent ? "#000" : "#fff";
    const hoverTarget = lightAccent ? "#fff" : "#000";
    const accentText = luminance > 0.15 ? "var(--ink)" : themeColor;
    return <style>{`html:root{--accent:${themeColor};--accent-on:${foreground};--accent-hover-target:${hoverTarget};--accent-text:${accentText}}`}</style>;
}

export default function RootLayout({ children }: LayoutProps<"/">) {
    return (
        <html lang="ko">
            <body>
                <Suspense fallback={null}>
                    <SiteTheme />
                </Suspense>
                <SiteShell>{children}</SiteShell>
            </body>
        </html>
    );
}
