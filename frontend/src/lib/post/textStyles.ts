export const postFontSizes = [12, 14, 16, 18, 20, 24, 28, 32] as const;

export const postTextStyles = {
    "font-size": /^(?:12|14|16|18|20|24|28|32)px$/,
    color: /^#[a-f0-9]{6}$/i,
    "background-color": /^#[a-f0-9]{6}$/i,
};
