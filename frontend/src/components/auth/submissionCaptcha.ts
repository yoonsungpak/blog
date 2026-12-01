"use client";

type Provider = "hcaptcha" | "turnstile";
type Widget = {
    render(container: HTMLElement, options: Record<string, unknown>): string | undefined;
    execute(id: string): void;
    remove(id: string): void;
};
type CaptchaWindow = Window & {
    hcaptcha?: Widget;
    turnstile?: Widget;
    blogHcaptchaReady?: () => void;
    blogTurnstileReady?: () => void;
};

const providers = {
    hcaptcha: {
        siteKey: process.env.NEXT_PUBLIC_HCAPTCHA_SITE_KEY,
        callback: "blogHcaptchaReady",
        source: "https://js.hcaptcha.com/1/api.js",
    },
    turnstile: {
        siteKey: process.env.NEXT_PUBLIC_TURNSTILE_SITE_KEY,
        callback: "blogTurnstileReady",
        source: "https://challenges.cloudflare.com/turnstile/v0/api.js",
    },
} as const;

const loaded: Partial<Record<Provider, Promise<Widget>>> = {};

export class CaptchaError extends Error {}

function loadWidget(provider: Provider) {
    const browser = window as CaptchaWindow;
    const { source, callback } = providers[provider];
    return loaded[provider] ??= new Promise<Widget>((resolve, reject) => {
        const script = document.createElement("script");
        const fail = () => {
            window.clearTimeout(timer);
            delete browser[callback];
            delete loaded[provider];
            script.remove();
            reject(new CaptchaError("자동화 방지 확인을 불러오지 못했습니다. 다시 시도해 주세요."));
        };
        const timer = window.setTimeout(fail, 15_000);
        browser[callback] = () => {
            const api = browser[provider];
            if (!api) {
                fail();
                return;
            }
            window.clearTimeout(timer);
            delete browser[callback];
            resolve(api);
        };
        script.src = `${source}?render=explicit&onload=${callback}`;
        script.async = true;
        script.onerror = fail;
        document.head.append(script);
    });
}

export async function getSubmissionCaptchaHeaders(root: HTMLDivElement | null, provider: Provider, action?: string)
    : Promise<Record<string, string>> {
    const siteKey = providers[provider].siteKey;
    if (!siteKey) return {};
    if (!root) throw new CaptchaError("자동화 방지 확인을 시작하지 못했습니다.");

    const api = await loadWidget(provider);
    if (!root.isConnected) throw new CaptchaError("자동화 방지 확인이 취소됐습니다.");

    let id: string | undefined;
    let timer: number | undefined;
    try {
        const token = await new Promise<string>((resolve, reject) => {
            const retry = () => {
                reject(new CaptchaError("자동화 방지 확인을 다시 진행해 주세요."));
                return true;
            };
            timer = window.setTimeout(retry, 120_000);
            const options = provider === "hcaptcha"
                ? { size: "invisible", "close-callback": retry, "chalexpired-callback": retry }
                : { action, size: "compact", appearance: "interaction-only", execution: "execute", retry: "never",
                    "response-field": false, "timeout-callback": retry };
            id = api.render(root, {
                ...options,
                sitekey: siteKey,
                callback: (response: string) => response ? resolve(response) : retry(),
                "error-callback": retry,
                "expired-callback": retry,
            });
            if (!id) {
                retry();
                return;
            }
            api.execute(id);
        });
        return { "X-Captcha-Token": token };
    } catch (error) {
        if (error instanceof CaptchaError) throw error;
        throw new CaptchaError("자동화 방지 확인을 시작하지 못했습니다. 다시 시도해 주세요.");
    } finally {
        window.clearTimeout(timer);
        if (id) api.remove(id);
    }
}
