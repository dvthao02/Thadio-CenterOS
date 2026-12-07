"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate } from "@/lib/utils";
import { listStudents } from "@/services/student-service";
import type { PageResponse } from "@/types/api";
import type { RecordStatus, Student } from "@/types/student";

const STATUS_LABELS: Record<RecordStatus, string> = { ACTIVE: "Đang hoạt động", ARCHIVED: "Đã lưu trữ" };

export function StudentList() {
  const [queryInput, setQueryInput] = useState("");
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<RecordStatus | "">("ACTIVE");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<Student>>();
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);

  const load = useCallback(async () => {
    const tenantId = getSelectedTenantId();
    setIsLoading(true); setError(undefined);
    if (!tenantId) {
      setError(new ApiError({ message: "Chưa chọn tổ chức.", code: "TENANT_REQUIRED" }));
      setIsLoading(false);
      return;
    }
    try { setResult(await listStudents(tenantId, { q: query, status, page, size: 20 })); }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [page, query, status]);

  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setPage(0); setQuery(queryInput.trim());
  }

  return (
    <div className="mx-auto max-w-6xl">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div><p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Quản lý</p><h1 className="mt-2 text-3xl font-black tracking-tight">Học viên</h1><p className="mt-2 text-slate-600">Tìm kiếm, cập nhật hồ sơ và quản lý người giám hộ.</p></div>
        <div className="flex flex-wrap gap-2"><Link className="inline-flex min-h-11 items-center rounded-xl border border-slate-300 bg-white px-4 text-sm font-bold hover:bg-slate-50" href="/manage/students/import">Nhập từ CSV</Link><Link className="inline-flex min-h-11 items-center rounded-xl bg-cyan-800 px-4 text-sm font-bold text-white hover:bg-cyan-900" href="/manage/students/new">Thêm học viên</Link></div>
      </div>

      <Card className="mt-6 p-4">
        <form className="grid gap-3 sm:grid-cols-[1fr_14rem_auto] sm:items-end" onSubmit={submitSearch}>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor="student-query">Tìm theo họ tên</label><Input id="student-query" type="search" placeholder="Ví dụ: Nguyễn Minh An" value={queryInput} onChange={(event) => setQueryInput(event.target.value)} /></div>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor="student-status">Trạng thái</label><select id="student-status" className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3" value={status} onChange={(event) => { setStatus(event.target.value as RecordStatus | ""); setPage(0); }}><option value="">Tất cả</option><option value="ACTIVE">Đang hoạt động</option><option value="ARCHIVED">Đã lưu trữ</option></select></div>
          <Button type="submit">Tìm kiếm</Button>
        </form>
      </Card>

      <div className="mt-5" aria-live="polite">{isLoading ? <Spinner label="Đang tải học viên" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && result?.items.length === 0 ? <Alert>Không có học viên phù hợp.</Alert> : null}</div>
      {!isLoading && !error && result?.items.length ? (
        <>
          <div className="mt-4 hidden overflow-hidden rounded-2xl border border-slate-200 bg-white md:block"><table className="w-full text-left text-sm"><thead className="bg-slate-50 text-slate-600"><tr><th className="p-4">Họ và tên</th><th className="p-4">Ngày sinh</th><th className="p-4">Liên hệ</th><th className="p-4">Trạng thái</th><th className="p-4"><span className="sr-only">Thao tác</span></th></tr></thead><tbody className="divide-y divide-slate-200">{result.items.map((student) => <tr key={student.id}><td className="p-4 font-bold">{student.fullName}</td><td className="p-4 text-slate-600">{student.birthDate ? formatDate(student.birthDate) : "—"}</td><td className="p-4 text-slate-600">{student.phone || student.email || "—"}</td><td className="p-4"><span className={`rounded-full px-2 py-1 text-xs font-bold ${student.status === "ACTIVE" ? "bg-emerald-50 text-emerald-800" : "bg-slate-100 text-slate-700"}`}>{STATUS_LABELS[student.status]}</span></td><td className="p-4 text-right"><Link className="font-bold text-cyan-800 hover:underline" href={`/manage/students/${student.id}`}>Xem chi tiết</Link></td></tr>)}</tbody></table></div>
          <div className="mt-4 grid gap-3 md:hidden">{result.items.map((student) => <Link key={student.id} href={`/manage/students/${student.id}`}><Card className="p-4 hover:border-cyan-400"><div className="flex justify-between gap-3"><p className="font-bold">{student.fullName}</p><span className={`shrink-0 rounded-full px-2 py-1 text-xs font-bold ${student.status === "ACTIVE" ? "bg-emerald-50 text-emerald-800" : "bg-slate-100 text-slate-700"}`}>{STATUS_LABELS[student.status]}</span></div><p className="mt-2 text-sm text-slate-500">{student.birthDate ? formatDate(student.birthDate) : "Chưa có ngày sinh"}</p></Card></Link>)}</div>
          <div className="mt-5 flex items-center justify-between gap-3"><Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button><span className="text-center text-sm text-slate-600">Trang {result.page + 1} · {result.totalItems} học viên</span><Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button></div>
        </>
      ) : null}
    </div>
  );
}
