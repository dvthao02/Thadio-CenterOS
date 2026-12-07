import Link from "next/link";

import { Brand } from "@/components/brand";

export default function HomePage() {
  return (
    <main className="mx-auto flex min-h-screen max-w-6xl flex-col px-5 py-6 sm:px-8">
      <header className="flex items-center justify-between">
        <Brand />
        <Link href="/login" className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold hover:bg-slate-50">
          Đăng nhập
        </Link>
      </header>
      <section className="grid flex-1 items-center gap-12 py-16 lg:grid-cols-[1.1fr_.9fr]">
        <div>
          <p className="text-sm font-bold uppercase tracking-[.2em] text-cyan-800">Vận hành giáo dục ngoài nhà trường</p>
          <h1 className="mt-5 max-w-3xl text-4xl font-black tracking-tight text-slate-950 sm:text-6xl">
            Điểm danh, học phí và thanh toán trong một luồng rõ ràng.
          </h1>
          <p className="mt-6 max-w-2xl text-lg leading-8 text-slate-600">
            ClassOS giúp giáo viên và trung tâm nhỏ giảm nhập liệu lặp lại, theo dõi lớp học và công nợ có hệ thống.
          </p>
          <Link href="/login" className="mt-8 inline-flex min-h-12 items-center rounded-xl bg-cyan-800 px-5 py-3 font-bold text-white hover:bg-cyan-900">
            Vào ClassOS
          </Link>
        </div>
        <div className="rounded-3xl border border-white bg-white/80 p-6 shadow-xl shadow-cyan-950/10 backdrop-blur sm:p-8">
          <ol className="space-y-5" aria-label="Luồng giá trị ClassOS">
            {["Điểm danh", "Tính học phí", "Gửi thông báo", "Ghi nhận thanh toán"].map((step, index) => (
              <li key={step} className="flex items-center gap-4">
                <span className="grid size-10 shrink-0 place-items-center rounded-full bg-cyan-100 font-black text-cyan-900">{index + 1}</span>
                <span className="text-lg font-bold text-slate-800">{step}</span>
              </li>
            ))}
          </ol>
        </div>
      </section>
    </main>
  );
}
