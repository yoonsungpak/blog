import { spawn } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { parseEnv } from "node:util";

function readFrontendPort(envFile) {
    return existsSync(envFile)
        ? parseEnv(readFileSync(envFile, "utf8")).FRONTEND_PORT
        : undefined;
}

const port = process.env.FRONTEND_PORT
    ?? process.env.PORT
    ?? readFrontendPort(new URL("../.env", import.meta.url))
    ?? readFrontendPort(new URL("../../.env", import.meta.url));

// Next.js reads PORT before it loads the application's .env files.
const nextCli = fileURLToPath(import.meta.resolve("next/dist/bin/next"));
const child = spawn(process.execPath, [nextCli, ...process.argv.slice(2)], {
    env: port === undefined ? process.env : { ...process.env, PORT: port },
    stdio: "inherit",
});

child.on("error", (error) => {
    console.error(error.message);
    process.exitCode = 1;
});
child.on("exit", (code) => {
    process.exitCode = code ?? 1;
});
