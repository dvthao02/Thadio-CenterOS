import Link from "next/link";

import { Card } from "@/components/ui/card";

export default function PlatformHomePage() {
  return (
    <div className="mx-auto max-w-6xl">
      <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Admin Portal</p>
      <h1 className="mt-2 text-3xl font-black tracking-tight">Vận hành ClassOS</h1>
      <p className="mt-2 text-slate-600">Quản lý vòng đời tổ chức và theo dõi trạng thái provisioning.</p>
      <Link href="/platform/tenants" className="mt-8 block max-w-lg">
        <Card className="p-6 transition hover:border-cyan-400 hover:shadow-md">
          <h2 className="text-xl font-bold">Tổ chức</h2>
          <p className="mt-2 text-slate-600">Xem danh sách, trạng thái và chi tiết tạo schema.</p>
        </Card>
      </Link>
    </div>
  );
}
