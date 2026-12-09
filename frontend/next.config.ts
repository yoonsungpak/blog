import type { NextConfig } from "next";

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
        return [
            {
                source: "/sitemap.xml",
                destination: "http://localhost:3001/sitemap.xml",
            },
            {
                source: "/api/:path*",
                destination: "http://localhost:3001/api/:path*",
            },
        ];
    },
};

export default nextConfig;
