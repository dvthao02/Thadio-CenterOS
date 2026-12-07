import { Brand } from "@/components/brand";

export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <main className="grid min-h-screen lg:grid-cols-[1fr_1.1fr]">
      <section className="flex items-center justify-center p-5 sm:p-10">
        <div className="w-full max-w-md">
          <Brand />
          <div className="mt-10">{children}</div>
        </div>
      </section>
      <aside className="hidden overflow-hidden bg-cyan-950 p-12 text-white lg:flex lg:flex-col lg:justify-between">
        <p className="text-sm font-bold uppercase tracking-[.2em] text-cyan-200">ClassOS</p>
        <blockquote className="max-w-xl text-4xl font-black leading-tight">
          Một nơi để biến điểm danh thành học phí và công nợ có thể theo dõi.
        </blockquote>
        <p className="text-sm text-cyan-100">Dữ liệu minh họa — không sử dụng thông tin cá nhân thật.</p>
      </aside>
    </main>
  );
}
