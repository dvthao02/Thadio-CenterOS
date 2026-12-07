import { NextResponse, type NextRequest } from "next/server";

import { PORTAL_HOME, portalForHost, portalForPath } from "@/lib/portal";

/**
 * Điều hướng theo tên miền con: admin.* chỉ vào /platform, center.* chỉ vào /manage, parent.* chỉ vào /learning.
 * Đường dẫn của cổng khác hoặc trang chủ được chuyển về trang chính của cổng hiện tại. Không thay thế kiểm quyền ở backend.
 */
export function proxy(request: NextRequest) {
  const portal = portalForHost(request.headers.get("x-forwarded-host") ?? request.headers.get("host"));
  if (!portal) return NextResponse.next();

  const { pathname } = request.nextUrl;
  const pathPortal = portalForPath(pathname);
  const misplaced =
    pathname === "/" ||
    (pathPortal !== null && pathPortal !== portal) ||
    (pathname.startsWith("/select-organization") && portal !== "management");
  if (!misplaced) return NextResponse.next();

  const url = request.nextUrl.clone();
  url.pathname = PORTAL_HOME[portal];
  url.search = "";
  return NextResponse.redirect(url);
}

export const config = {
  matcher: ["/((?!api|_next|favicon.ico).*)"],
};
