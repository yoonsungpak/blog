import type { NextConfig } from "next";
import { getBackendOrigin } from "./src/lib/backend/backendOrigin";

const nextConfig: NextConfig = {
    output: process.env.BUILD_RELEASE === "true" ? "standalone" : undefined,
    /* config options here */
    cacheComponents: true,
    partialPrefetching: true,
    reactCompiler: true,
    experimental: {
        // Leave room for the multipart envelope around a 50 MB file.
        proxyClientMaxBodySize: 51 * 1024 * 1024,
    },
    async rewrites() {
        const backendOrigin = getBackendOrigin();
        return [
            {
                source: "/sitemap.xml",
                destination: `${backendOrigin}/sitemap.xml`,
            },
            {
                source: "/api/:path*",
                destination: `${backendOrigin}/api/:path*`,
            },
        ];
    },
};

export default nextConfig;
