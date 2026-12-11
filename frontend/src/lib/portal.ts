export type Portal = "platform" | "management" | "learning";

/**
 * Mỗi cổng có một tên miền con riêng (admin., center., parent.) nhưng cùng một ứng dụng Next.js.
 * Host không có tiền tố này (ví dụ localhost, classos.vn) không thuộc cổng nào và cho phép mọi đường dẫn.
 * Đây chỉ là điều hướng/UX; quyền thật nằm ở backend.
 */
const SUBDOMAIN_TO_PORTAL: Record<string, Portal> = {
  admin: "platform",
  center: "management",
  parent: "learning",
};

export const PORTAL_HOME: Record<Portal, string> = {
  platform: "/platform",
  management: "/manage",
  learning: "/learning",
};

export const PORTAL_LABEL: Record<Portal, string> = {
  platform: "Quản trị ClassOS",
  management: "Quản lý trung tâm",
  learning: "Phụ huynh",
};

export function portalForHost(host: string | null | undefined): Portal | null {
  if (!host) return null;
  const labels = host.split(":")[0].toLowerCase().split(".");
  if (labels.length < 2) return null;
  return SUBDOMAIN_TO_PORTAL[labels[0]] ?? null;
}

export function portalForPath(pathname: string): Portal | null {
  for (const portal of Object.keys(PORTAL_HOME) as Portal[]) {
    const home = PORTAL_HOME[portal];
    if (pathname === home || pathname.startsWith(`${home}/`)) return portal;
  }
  return null;
}

/** Link đặt mật khẩu trỏ về tên miền cổng của người nhận: người cấp có thể đang đứng ở cổng khác. */
export function passwordLinkUrl(origin: string, token: string, recipient: "management" | "learning" = "management"): string {
  const url = new URL("/activate", origin);
  const current = portalForHost(url.host);
  if (current && current !== recipient) url.hostname = url.hostname.replace(/^[^.]+\./, recipient === "learning" ? "parent." : "center.");
  url.hash = `token=${token}`;
  return url.toString();
}
