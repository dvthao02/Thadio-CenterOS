"use client";

import Link from "next/link";
import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { buttonClass, IconButton, IconLink } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Icon } from "@/components/ui/icon";
import { Input } from "@/components/ui/input";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Pager } from "@/components/ui/pager";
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

import { CreateStudentForm } from "./create-student-form";
import { PaymentDrawer } from "../finance/payment-form";
import { StudentDetail } from "./student-detail";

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
  const [viewing, setViewing] = useState<{ id: string; fullName: string }>();
  const [isCreating, setIsCreating] = useState(false);
  const [paying, setPaying] = useState<string>();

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
  const showGuardian = can("guardian.read");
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
        actions={can("student.create") ? <><IconLink icon="upload" label="Nhập từ CSV" variant="secondary" size="md" href="/manage/students/import" /><DrawerLink className={buttonClass()} href="/manage/students/new" onOpen={() => setIsCreating(true)}><Icon name="plus" />Thêm học viên</DrawerLink></> : null}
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
        <IconButton type="submit" icon="search" label="Tìm" variant="secondary" size="md" />
      </form>

      {paying ? <PaymentDrawer tenantId={getSelectedTenantId() ?? ""} studentId={paying} onRecorded={() => void load()} onClose={() => setPaying(undefined)} /> : null}
      {isCreating ? (
        <Dialog title="Thêm học viên" onClose={() => setIsCreating(false)}>
          <CreateStudentForm onCancel={() => setIsCreating(false)} onCreated={(student) => { setIsCreating(false); setViewing(student); void load(); }} />
        </Dialog>
      ) : null}
      {viewing ? (
        <Dialog size="wide" key={viewing.id} title={viewing.fullName} fullHref={`/manage/students/${viewing.id}`} onClose={() => { setViewing(undefined); void load(); }}>
          <StudentDetail studentId={viewing.id} />
        </Dialog>
      ) : null}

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
                    <tr key={student.id} className="ui-row-open" onClick={rowOpen(() => setViewing(student))}>
                      <td data-label="Học viên">
                        <span>
                          <DrawerLink className="ui-link" href={`/manage/students/${student.id}`} onOpen={() => setViewing(student)}>{student.fullName}</DrawerLink>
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
                        {owes && can("payment.record") ? <DrawerLink className={buttonClass("secondary", "sm", "ui-button--icon")} aria-label="Thu tiền" title="Thu tiền" href={`/manage/payments?studentId=${student.id}`} onOpen={() => setPaying(student.id)}><Icon name="wallet" /></DrawerLink> : null}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Pager page={page} size={result.size} total={result.totalItems} unit="học viên" onPage={setPage} />
        </>
      ) : null}
    </div>
  );
}
