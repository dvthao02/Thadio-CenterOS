"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, buttonClass } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { ApiError } from "@/lib/api-error";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate, formatVndAmount } from "@/lib/utils";
import { listClasses } from "@/services/class-service";
import { listStudentOverview } from "@/services/student-service";
import type { PageResponse } from "@/types/api";
import type { Classroom } from "@/types/management";
import type { StudentCard } from "@/types/student";

type Filter = "ACTIVE" | "DEBT" | "ARCHIVED";

const PAGE_SIZE = 20;

export function StudentList() {
  const { membership } = useSelectedMembership();
  const [queryInput, setQueryInput] = useState("");
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<Filter>("ACTIVE");
  const [classId, setClassId] = useState("");
  const [classes, setClasses] = useState<Classroom[]>([]);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<StudentCard>>();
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
    try {
      // "Còn nợ" gồm cả học viên đã nghỉ: nợ không mất đi khi hồ sơ được lưu trữ.
      setResult(await listStudentOverview(tenantId, { q: query, status: filter === "DEBT" ? "" : filter, hasDebt: filter === "DEBT", classId, page, size: PAGE_SIZE }));
    }
    catch (reason) { setError(reason); }
    finally { setIsLoading(false); }
  }, [classId, filter, page, query]);

  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);
  useEffect(() => {
    const timer = setTimeout(() => {
      const tenantId = getSelectedTenantId();
      // Không đọc được danh sách lớp thì chỉ mất ô lọc theo lớp.
      if (tenantId) listClasses(tenantId, { size: 100 }).then((value) => setClasses(value.items)).catch(() => undefined);
    }, 0);
    return () => clearTimeout(timer);
  }, []);

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setPage(0); setQuery(queryInput.trim());
  }

  const can = (permission: string) => membership?.permissions.includes(permission) ?? false;
  const showDebt = can("tuition.read");
  const showGuardian = can("guardian.manage");
  const tabs: Array<{ id: Filter; label: string }> = [
    { id: "ACTIVE", label: "Đang học" },
    ...(showDebt ? [{ id: "DEBT" as const, label: "Còn nợ học phí" }] : []),
    { id: "ARCHIVED", label: "Đã lưu trữ" },
  ];

  return (
    <div>
      <PageHeader
        title="Học viên"
        meta={result ? `${result.totalItems} hồ sơ` : undefined}
        actions={can("student.create") ? <><Link className={buttonClass("secondary")} href="/manage/students/import">Nhập từ CSV</Link><Link className={buttonClass()} href="/manage/students/new">Thêm học viên</Link></> : null}
      />
      <Tabs label="Nhóm học viên" items={tabs} active={filter} onChange={(next) => { setFilter(next); setPage(0); }} />
      <form className="mt-3 flex flex-col gap-2 sm:flex-row" onSubmit={submitSearch} role="search">
        <Input className="sm:max-w-sm" type="search" aria-label="Tìm học viên" placeholder={showGuardian ? "Tên, số điện thoại học viên hoặc phụ huynh" : "Tên hoặc số điện thoại"} value={queryInput} onChange={(event) => setQueryInput(event.target.value)} />
        {classes.length ? (
          <select aria-label="Lọc theo lớp" value={classId} onChange={(event) => { setClassId(event.target.value); setPage(0); }}>
            <option value="">Mọi lớp</option>
            {classes.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select>
        ) : null}
        <Button type="submit" variant="secondary">Tìm</Button>
      </form>

      <div className="mt-3" aria-live="polite">
        {isLoading && !result ? <Spinner label="Đang tải học viên" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {!isLoading && !error && result?.items.length === 0 ? <Alert>{filter === "DEBT" ? "Không còn học viên nào nợ học phí." : "Không có học viên phù hợp."}</Alert> : null}
      </div>

      {!error && result?.items.length ? (
        <>
          <div className="ui-table-wrap">
            <table className="ui-table ui-table--stack">
              <thead>
                <tr><th>Học viên</th><th>Lớp đang học</th>{showGuardian ? <th>Phụ huynh</th> : null}{showDebt ? <th className="ui-num">Còn nợ</th> : null}<th><span className="sr-only">Thao tác</span></th></tr>
              </thead>
              <tbody>
                {result.items.map((student) => {
                  const owes = student.outstandingAmount !== null && student.outstandingAmount !== "0";
                  return (
                    <tr key={student.id}>
                      <td data-label="Học viên">
                        <span>
                          <Link className="ui-link" href={`/manage/students/${student.id}`}>{student.fullName}</Link>
                          {student.status === "ARCHIVED" ? <span className="ml-2"><Badge>Đã lưu trữ</Badge></span> : null}
                          {student.birthDate || student.phone ? <span className="block text-xs text-muted">{[student.birthDate ? formatDate(student.birthDate) : null, student.phone].filter(Boolean).join(" · ")}</span> : null}
                        </span>
                      </td>
                      <td data-label="Lớp đang học">
                        {student.classes.length
                          ? <span>{student.classes.map((item, index) => <span key={item.id}>{index ? ", " : ""}<Link className="hover:underline" href={`/manage/classes/${item.id}`}>{item.name}</Link></span>)}</span>
                          : <span className="text-muted">Chưa ghi danh</span>}
                      </td>
                      {showGuardian ? (
                        <td data-label="Phụ huynh">
                          {student.guardian
                            ? <span>{student.guardian.fullName}{student.guardian.phone ? <a className="block text-xs text-muted hover:underline" href={`tel:${student.guardian.phone}`}>{student.guardian.phone}</a> : null}</span>
                            : <span className="text-muted">Chưa liên kết</span>}
                        </td>
                      ) : null}
                      {showDebt ? <td className={`ui-num ${owes ? "font-semibold text-danger" : "text-muted"}`} data-label="Còn nợ">{owes ? formatVndAmount(student.outstandingAmount!) : "Không nợ"}</td> : null}
                      <td className="ui-num">
                        {owes && can("payment.record")
                          ? <Link className={buttonClass("secondary", "sm")} href={`/manage/payments?studentId=${student.id}`}>Thu tiền</Link>
                          : <Link className="ui-link" href={`/manage/students/${student.id}`}>Mở hồ sơ</Link>}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <div className="mt-3 flex items-center justify-between gap-3">
            <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Trang trước</Button>
            <span className="text-center text-sm text-muted">Trang {result.page + 1} · {result.totalItems} học viên</span>
            <Button variant="secondary" size="sm" disabled={(page + 1) * result.size >= result.totalItems} onClick={() => setPage((value) => value + 1)}>Trang sau</Button>
          </div>
        </>
      ) : null}
    </div>
  );
}
