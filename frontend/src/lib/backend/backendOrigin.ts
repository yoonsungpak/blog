export function getBackendOrigin() {
    return `http://localhost:${process.env.BACKEND_PORT ?? "3001"}`;
}
