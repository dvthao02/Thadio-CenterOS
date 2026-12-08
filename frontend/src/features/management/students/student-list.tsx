"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, buttonClass } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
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
    <div>
      <PageHeader
        title="Học viên"
        meta={result ? `${result.totalItems} hồ sơ` : undefined}
        actions={<><Link className={buttonClass("secondary")} href="/manage/students/import">Nhập từ CSV</Link><Link className={buttonClass()} href="/manage/students/new">Thêm học viên</Link></>}
      />

      <Card className="p-3">
        <form className="grid gap-3 sm:grid-cols-[1fr_14rem_auto] sm:items-end" onSubmit={submitSearch}>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor="student-query">Tìm theo họ tên</label><Input id="student-query" type="search" placeholder="Ví dụ: Nguyễn Minh An" value={queryInput} onChange={(event) => setQueryInput(event.target.value)} /></div>
          <div><label className="mb-1 block text-sm font-semibold" htmlFor="student-status">Trạng thái</label><select id="student-status" className="w-full" value={status} onChange={(event) => { setStatus(event.target.value as RecordStatus | ""); setPage(0); }}><option value="">Tất cả</option><option value="ACTIVE">Đang hoạt động</option><option value="ARCHIVED">Đã lưu trữ</option></select></div>
          <Button type="submit">Tìm kiếm</Button>
        </form>
      </Card>

      <div className="mt-5" aria-live="polite">{isLoading ? <Spinner label="Đang tải học viên" /> : null}{error ? <ErrorNotice error={error} /> : null}{!isLoading && !error && result?.items.length === 0 ? <Alert>Không có học viên phù hợp.</Alert> : null}</div>
      {!isLoading && !error && result?.items.length ? (
        <>
          <div className="ui-table-wrap mt-3 hidden md:block"><table className="ui-table"><thead><tr><th>Họ và tên</th><th>Ngày sinh</th><th>Liên hệ</th><th>Trạng thái</th><th><span className="sr-only">Thao tác</span></th></tr></thead><tbody>{result.items.map((student) => <tr key={student.id}><td className="font-semibold">{student.fullName}</td><td>{student.birthDate ? formatDate(student.birthDate) : "—"}</td><td>{student.phone || student.email || "—"}</td><td><Badge tone={student.status === "ACTIVE" ? "success" : "neutral"}>{STATUS_LABELS[student.status]}</Badge></td><td className="ui-num"><Link className="ui-link" href={`/manage/students/${student.id}`}>Xem chi tiết</Link></td></tr>)}</tbody></table></div>
          <div className="mt-4 grid gap-3 md:hidden">{result.items.map((student) => <Link key={student.id} href={`/manage/students/${student.id}`}><Card className="p-4 hover:border-primary"><div className="flex justify-between gap-3"><p className="font-semibold">{student.fullName}</p><Badge tone={student.status === "ACTIVE" ? "success" : "neutral"}>{STATUS_LABELS[student.status]}</Badge></div><p className="mt-2 text-sm text-muted">{student.birthDate ? formatDate(student.birthDate) : "Chưa có ngày sinh"}</p></Card></Link>)}</div>
          <div className="mt-5 flex items-center justify-between gap-3"><Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button><span className="text-center text-sm text-muted">Trang {result.page + 1} · {result.totalItems} học viên</span><Button variant="secondary" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button></div>
        </>
      ) : null}
    </div>
  );
}
