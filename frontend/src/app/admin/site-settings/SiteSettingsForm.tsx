"use client";

import Image from "next/image";
import { useRouter } from "next/navigation";
import { type SubmitEvent, useState } from "react";

type Settings = {
    aboutEnabled: boolean;
    siteTitle: string;
    siteDescription: string;
    profileName: string;
    profileBio: string;
    themeColor: string;
    githubUrl: string;
    faviconImage: string | null;
    profileImage: string | null;
};

async function readImage(form: FormData, name: string, label: string, maxBytes: number) {
    const file = form.get(name);
    if (!(file instanceof File) || !file.name) {
        return form.has(`${name}Remove`) ? "" : undefined;
    }
    if (file.size > maxBytes) {
        throw new Error(`${label} 파일은 ${maxBytes / 1024} KiB까지 업로드할 수 있습니다.`);
    }

    const favicon = name === "faviconImage";
    const types = favicon
        ? ["image/png", "image/x-icon", "image/vnd.microsoft.icon"]
        : ["image/png", "image/jpeg", "image/webp"];
    const type = favicon && /\.ico$/i.test(file.name) ? "image/x-icon" : file.type;
    if (!types.includes(type)) {
        throw new Error(favicon ? "파비콘은 PNG 또는 ICO 형식이어야 합니다." : "프로필 사진은 PNG, JPEG 또는 WebP 형식이어야 합니다.");
    }

    const dataUrl = await new Promise<string>((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(String(reader.result));
        reader.onerror = () => reject(new Error(`${label} 파일을 읽지 못했습니다.`));
        reader.readAsDataURL(new Blob([file], { type }));
    });
    const image = new window.Image();
    image.src = dataUrl;
    try {
        await image.decode();
    } catch {
        throw new Error(`${label} 파일을 이미지로 열 수 없습니다.`);
    }
    return dataUrl;
}

function ImageField({ name, label, accept, current, help, size }: {
    name: string;
    label: string;
    accept: string;
    current: string | null;
    help: string;
    size: number;
}) {
    return (
        <div>
            <label className="form-label" htmlFor={name}>{label}</label>
            {current && (
                <div className="d-flex align-items-center gap-2 mb-2">
                    <Image src={current} alt={`현재 ${label}`} width={size} height={size}
                        className="object-fit-cover" unoptimized />
                    <label className="d-flex align-items-center gap-2">
                        <input className="form-check-input mt-0" type="checkbox" name={`${name}Remove`} />
                        저장 시 {label} 삭제
                    </label>
                </div>
            )}
            <input className="form-control" id={name} name={name} type="file" accept={accept}
                aria-describedby={`${name}-help`} />
            <div className="form-text" id={`${name}-help`}>{help}</div>
        </div>
    );
}

export default function SiteSettingsForm({ settings, defaultThemeColor }: {
    settings: Settings;
    defaultThemeColor: string;
}) {
    const router = useRouter();
    const [saving, setSaving] = useState(false);
    const [saved, setSaved] = useState(false);
    const [error, setError] = useState("");
    const [themeColor, setThemeColor] = useState(settings.themeColor);

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (saving) return;

        const formElement = event.currentTarget;
        const form = new FormData(formElement);
        const payload = {
            aboutEnabled: form.has("aboutEnabled"),
            siteTitle: String(form.get("siteTitle") ?? "").trim(),
            siteDescription: String(form.get("siteDescription") ?? "").trim(),
            profileName: String(form.get("profileName") ?? "").trim(),
            profileBio: String(form.get("profileBio") ?? "").trim(),
            themeColor,
            githubUrl: String(form.get("githubUrl") ?? "").trim(),
        };

        setSaved(false);
        setError("");
        if (!payload.siteTitle) {
            setError("사이트 제목을 입력해 주세요.");
            return;
        }

        setSaving(true);
        try {
            const images = await Promise.all([
                readImage(form, "faviconImage", "파비콘", 256 * 1024),
                readImage(form, "profileImage", "프로필 사진", 1024 * 1024),
            ]).catch((cause: unknown) => {
                setError(cause instanceof Error ? cause.message : "이미지 파일을 읽지 못했습니다.");
                return null;
            });
            if (!images) return;
            const [faviconImage, profileImage] = images;

            const response = await fetch("/api/admin/site-settings", {
                method: "PUT",
                redirect: "error",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ ...payload, faviconImage, profileImage }),
            });
            if (!response.ok) {
                const body = await response.json().catch(() => null);
                setError(typeof body?.message === "string" ? body.message : "사이트 설정을 저장하지 못했습니다.");
                return;
            }
            for (const name of ["faviconImage", "profileImage"]) {
                const file = formElement.elements.namedItem(name);
                const remove = formElement.elements.namedItem(`${name}Remove`);
                if (file instanceof HTMLInputElement) file.value = "";
                if (remove instanceof HTMLInputElement) remove.checked = false;
            }
            setSaved(true);
            router.refresh();
        } catch {
            setError("서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } finally {
            setSaving(false);
        }
    }

    return (
        <form method="post" className="d-grid gap-4 col-12 col-lg-8" onSubmit={submit}
            onChange={() => { setSaved(false); setError(""); }}>
            <fieldset className="d-grid gap-3" disabled={saving}>
                <legend className="h5 mb-0">사이트 기본 정보</legend>
                <div>
                    <label className="form-label" htmlFor="site-title">사이트 제목</label>
                    <input className="form-control" id="site-title" name="siteTitle" required
                        maxLength={80} defaultValue={settings.siteTitle} />
                </div>
                <div>
                    <label className="form-label" htmlFor="site-description">사이트 소개</label>
                    <textarea className="form-control" id="site-description" name="siteDescription"
                        rows={2} maxLength={200} defaultValue={settings.siteDescription} />
                </div>
                <div className="form-check form-switch">
                    <input className="form-check-input" id="about-enabled" name="aboutEnabled" type="checkbox"
                        role="switch" defaultChecked={settings.aboutEnabled} />
                    <label className="form-check-label" htmlFor="about-enabled">소개 페이지 사용</label>
                </div>
                <ImageField name="faviconImage" label="파비콘" accept=".png,.ico" current={settings.faviconImage}
                    help="PNG 또는 ICO · 최대 256 KiB" size={24} />
                <div>
                    <label className="form-label" htmlFor="theme-color">테마 색상</label>
                    <div className="d-flex flex-wrap align-items-center gap-2">
                        <input className="form-control form-control-color" id="theme-color" name="themeColor"
                            type="color" value={themeColor} onChange={(event) => setThemeColor(event.currentTarget.value)} />
                        <output htmlFor="theme-color" className="font-monospace">{themeColor}</output>
                        <button className="btn btn-sm btn-outline-secondary" type="button"
                            disabled={themeColor === defaultThemeColor}
                            onClick={() => {
                                setThemeColor(defaultThemeColor);
                                setSaved(false);
                                setError("");
                            }}>
                            기본 색상으로 되돌리기
                        </button>
                    </div>
                </div>
                <div>
                    <label className="form-label" htmlFor="github-url">푸터 GitHub 주소</label>
                    <input className="form-control" id="github-url" name="githubUrl" type="url"
                        maxLength={500} placeholder="https://github.com/username" defaultValue={settings.githubUrl} />
                </div>
            </fieldset>
            <fieldset className="d-grid gap-3" disabled={saving}>
                <legend className="h5 mb-0">공개 프로필</legend>
                <ImageField name="profileImage" label="프로필 사진" accept=".png,.jpg,.jpeg,.webp"
                    current={settings.profileImage} help="PNG, JPEG 또는 WebP · 최대 1 MiB" size={48} />
                <div>
                    <label className="form-label" htmlFor="profile-name">표시 이름</label>
                    <input className="form-control" id="profile-name" name="profileName"
                        maxLength={80} defaultValue={settings.profileName} />
                </div>
                <div>
                    <label className="form-label" htmlFor="profile-bio">프로필 소개</label>
                    <textarea className="form-control" id="profile-bio" name="profileBio"
                        rows={4} maxLength={1000} defaultValue={settings.profileBio} />
                </div>
            </fieldset>
            <div>
                <button className="btn btn-dark" type="submit" disabled={saving}>
                    {saving ? "저장 중…" : "저장"}
                </button>
                {error && <p className="text-danger mt-2 mb-0" role="alert">{error}</p>}
                {saved && <p className="mt-2 mb-0" role="status">설정을 저장했습니다.</p>}
            </div>
        </form>
    );
}
