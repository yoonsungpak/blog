import { spawn } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { parseEnv } from "node:util";

function readEnvFile(envFile) {
    return existsSync(envFile)
        ? parseEnv(readFileSync(envFile, "utf8"))
        : {};
}

const frontendEnv = readEnvFile(new URL("../.env", import.meta.url));
const rootEnv = readEnvFile(new URL("../../.env", import.meta.url));

const port = process.env.FRONTEND_PORT
    ?? process.env.PORT
    ?? frontendEnv.FRONTEND_PORT
    ?? rootEnv.FRONTEND_PORT;

const backendPort = process.env.BACKEND_PORT ?? frontendEnv.BACKEND_PORT ?? rootEnv.BACKEND_PORT;
const env = { ...process.env };
if (port !== undefined) env.PORT = port;
if (backendPort !== undefined) env.BACKEND_PORT = backendPort;

// Next.js reads PORT before it loads the application's .env files.
const nextCli = fileURLToPath(import.meta.resolve("next/dist/bin/next"));
const child = spawn(process.execPath, [nextCli, ...process.argv.slice(2)], {
    env,
    stdio: "inherit",
});

child.on("error", (error) => {
    console.error(error.message);
    process.exitCode = 1;
});
child.on("exit", (code) => {
    process.exitCode = code ?? 1;
});
