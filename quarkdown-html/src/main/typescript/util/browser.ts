/**
 * @returns whether the current browser is Safari (excludes Chrome-based and Android browsers).
 */
export function isSafari(): boolean {
    return /^((?!chrome|android).)*safari/i.test(navigator.userAgent);
}

/**
 * @returns whether the user's operating system is macOS.
 */
export function isMac(): boolean {
    return (navigator as any).userAgentData?.platform === "macOS" || /Mac/.test(navigator.userAgent);
}
