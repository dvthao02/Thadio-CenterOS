import Link from "next/link";

import { Brand } from "@/components/brand";
import { buttonClass } from "@/components/ui/button";

export default function HomePage() {
  return (
    <main className="mx-auto flex min-h-screen max-w-6xl flex-col px-5 py-6 sm:px-8">
      <header className="flex items-center justify-between">
        <Brand />
        <Link href="/login" className={buttonClass("secondary")}>
          Đăng nhập
        </Link>
      </header>
      <section className="grid flex-1 items-center gap-12 py-16 lg:grid-cols-[1.1fr_.9fr]">
        <div>
          <p className="text-sm font-semibold uppercase tracking-[.2em] text-primary">Vận hành giáo dục ngoài nhà trường</p>
          <h1 className="mt-5 max-w-3xl text-3xl leading-tight sm:text-5xl">
            Điểm danh, học phí và thanh toán trong một luồng rõ ràng.
          </h1>
          <p className="mt-6 max-w-2xl text-lg leading-8 text-muted">
            ClassOS giúp giáo viên và trung tâm nhỏ giảm nhập liệu lặp lại, theo dõi lớp học và công nợ có hệ thống.
          </p>
          <Link href="/login" className={buttonClass("primary", "md", "mt-8")}>
            Vào ClassOS
          </Link>
        </div>
        <div className="ui-card p-6 sm:p-8">
          <ol className="space-y-5" aria-label="Luồng giá trị ClassOS">
            {["Điểm danh", "Tính học phí", "Gửi thông báo", "Ghi nhận thanh toán"].map((step, index) => (
              <li key={step} className="flex items-center gap-4">
                <span className="grid size-10 shrink-0 place-items-center rounded-full bg-primary-soft font-semibold text-primary-strong">{index + 1}</span>
                <span className="text-lg font-semibold text-ink">{step}</span>
              </li>
            ))}
          </ol>
        </div>
      </section>
    </main>
  );
}
