import { connection } from "next/server";
import { Suspense } from "react";

async function WaitForRequest() {
    await connection();
    return null;
}

// The root metadata reads live settings even when a page's content can prerender.
export default function RequestTimeMetadata() {
    return <Suspense fallback={null}><WaitForRequest /></Suspense>;
}
