const dateFormatter = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Seoul",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
});

export function formatExactPostTime(date: Date) {
    const { year, month, day, hour, minute } = Object.fromEntries(
        dateFormatter.formatToParts(date).map(({ type, value }) => [type, value]),
    );
    return `${year}-${month}-${day} ${hour}:${minute}`;
}

export function formatRelativePostTime(date: Date, exact: string, now = Date.now()) {
    const elapsed = Math.max(0, now - date.getTime());
    const seconds = Math.floor(elapsed / 1_000);
    const minutes = Math.floor(seconds / 60);
    const hours = Math.floor(minutes / 60);
    const days = Math.floor(hours / 24);
    if (elapsed > 365 * 24 * 60 * 60 * 1_000) return exact;
    if (days > 0) return days === 1 ? "하루 전" : `${days}일 전`;
    if (hours > 0) return `${hours}시간 전`;
    if (minutes > 0) return `${minutes}분 전`;
    return seconds > 0 ? `${seconds}초 전` : "방금 전";
}
