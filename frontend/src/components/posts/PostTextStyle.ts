import { Mark } from "@tiptap/react";
import { postTextStyles } from "@/lib/post/textStyles";

function normalizeColor(value: string) {
    const rgb = /^rgb\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\)$/.exec(value);
    if (!rgb) return value;

    const channels = rgb.slice(1).map(Number);
    return channels.every((channel) => channel <= 255)
        ? `#${channels.map((channel) => channel.toString(16).padStart(2, "0")).join("")}`
        : value;
}

export const PostTextStyle = Mark.create({
    name: "postTextStyle",

    addAttributes() {
        return Object.fromEntries(Object.entries(postTextStyles).map(([property, pattern]) => [
            property,
            {
                default: null,
                parseHTML: (element: HTMLElement) => {
                    const declaration = element.getAttribute("style")?.split(";").findLast((entry) =>
                        entry.split(":", 1)[0].trim().toLowerCase() === property,
                    );
                    if (!declaration) return null;

                    const value = declaration.slice(declaration.indexOf(":") + 1).trim();
                    const normalized = property === "font-size" ? value : normalizeColor(value);
                    return pattern.test(normalized) ? normalized : null;
                },
                renderHTML: () => ({}),
            },
        ]));
    },

    parseHTML() {
        return [{ tag: "span[style]" }];
    },

    renderHTML({ mark }) {
        const style = Object.entries(postTextStyles).flatMap(([property, pattern]) => {
            const value = mark.attrs[property];
            return typeof value === "string" && pattern.test(value) ? [`${property}: ${value}`] : [];
        }).join("; ");
        return ["span", style ? { style } : {}, 0];
    },
});
