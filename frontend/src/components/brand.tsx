import Link from "next/link";

export function Brand({ compact = false }: { compact?: boolean }) {
  return (
    <Link href="/" className="inline-flex items-center gap-3 rounded-lg" aria-label="ClassOS - Trang chủ">
      <span className="grid size-10 place-items-center rounded-xl bg-cyan-800 text-lg font-black text-white shadow-sm" aria-hidden="true">
        C
      </span>
      {!compact ? (
        <span>
          <span className="block text-lg font-black tracking-tight text-slate-950">ClassOS</span>
          <span className="block text-xs text-slate-500">Vận hành lớp học gọn hơn</span>
        </span>
      ) : null}
    </Link>
  );
}
