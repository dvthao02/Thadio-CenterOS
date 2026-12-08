import Link from "next/link";

import { buttonClass } from "./ui/button";
import { Card } from "./ui/card";

export function PortalNotFound({ homeHref }: { homeHref: string }) {
  return (
    <Card className="mx-auto max-w-xl p-8 text-center">
      <p className="text-sm font-semibold uppercase tracking-widest text-primary">404</p>
      <h1 className="mt-2 text-2xl font-semibold">Không tìm thấy trang</h1>
      <p className="mt-2 text-muted">Đường dẫn có thể đã thay đổi hoặc bạn không có quyền xem nội dung này.</p>
      <Link href={homeHref} className={buttonClass("primary", "md", "mt-4")}>
        Về trang chủ
      </Link>
    </Card>
  );
}
