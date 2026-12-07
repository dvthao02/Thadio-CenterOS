import Link from "next/link";

import { Card } from "./ui/card";

export function PortalNotFound({ homeHref }: { homeHref: string }) {
  return (
    <Card className="mx-auto max-w-xl p-8 text-center">
      <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">404</p>
      <h1 className="mt-2 text-2xl font-black">Không tìm thấy trang</h1>
      <p className="mt-2 text-slate-600">Đường dẫn có thể đã thay đổi hoặc bạn không có quyền xem nội dung này.</p>
      <Link href={homeHref} className="mt-6 inline-flex min-h-11 items-center rounded-xl bg-cyan-800 px-4 py-2 font-semibold text-white hover:bg-cyan-900">
        Về trang chủ
      </Link>
    </Card>
  );
}
