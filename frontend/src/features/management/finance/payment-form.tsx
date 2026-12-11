"use client";

import { type FormEvent, useEffect, useRef, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { formatVndAmount, isIntegerVndAmount } from "@/lib/utils";
import { listInvoices, recordPayment } from "@/services/finance-service";
import { getStudent, listStudents } from "@/services/student-service";
import type { InvoiceSummary } from "@/types/management";
import type { Student } from "@/types/student";

/** Phiếu thu mới. `presetStudentId` chọn sẵn học viên khi mở từ một dòng công nợ. */
export function PaymentForm({ tenantId, presetStudentId, onRecorded }: { tenantId: string; presetStudentId?: string; onRecorded?: () => void }) {
  const [students, setStudents] = useState<Student[]>([]); const [query, setQuery] = useState(""); const [student, setStudent] = useState<Student>(); const [hasSearched, setHasSearched] = useState(false);
  const [invoices, setInvoices] = useState<InvoiceSummary[]>([]); const [studentId, setStudentId] = useState(""); const [amount, setAmount] = useState(""); const [method, setMethod] = useState<"CASH" | "BANK_TRANSFER">("BANK_TRANSFER");
  const [receivedOn, setReceivedOn] = useState(""); const [note, setNote] = useState(""); const [allocationMode, setAllocationMode] = useState<"AUTO" | "SELECT">("AUTO"); const [invoiceId, setInvoiceId] = useState("");
  const [error, setError] = useState<unknown>(); const [validation, setValidation] = useState(""); const [message, setMessage] = useState(""); const [isSubmitting, setIsSubmitting] = useState(false);
  const keyRef = useRef("");

  useEffect(() => {
    if (!presetStudentId) return;
    let isCurrent = true;
    Promise.all([getStudent(tenantId, presetStudentId), listInvoices(tenantId, { studentId: presetStudentId, status: "ISSUED" })])
      .then(([found, page]) => {
        if (!isCurrent) return;
        setStudent(found); setStudentId(found.id); setInvoices(page.items.filter((invoice) => invoice.paymentStatus !== "PAID"));
      })
      .catch((reason: unknown) => { if (isCurrent) setError(reason); });
    return () => { isCurrent = false; };
  }, [presetStudentId, tenantId]);

  function changed() { keyRef.current = ""; setMessage(""); }
  async function search() { if (!query.trim()) return; setError(undefined); try { setStudents((await listStudents(tenantId, { q: query.trim(), size: 20 })).items); setHasSearched(true); } catch (reason) { setError(reason); } }
  async function pick(next?: Student) { setStudent(next); setStudents([]); setHasSearched(false); setQuery(""); await chooseStudent(next?.id ?? ""); }
  async function chooseStudent(value: string) { setStudentId(value); setInvoiceId(""); changed(); if (!value) { setInvoices([]); return; } try { setInvoices((await listInvoices(tenantId, { studentId: value, status: "ISSUED" })).items.filter((invoice) => invoice.paymentStatus !== "PAID")); } catch (reason) { setError(reason); } }
  async function submit(event: FormEvent) {
    event.preventDefault(); setValidation("");
    if (!studentId) { setValidation("Hãy tìm và chọn học viên."); return; }
    if (!isIntegerVndAmount(amount) || amount === "0") { setValidation("Số tiền phải là chuỗi số nguyên VND lớn hơn 0."); return; }
    if (allocationMode === "SELECT" && !invoiceId) { setValidation("Hãy chọn hóa đơn cần phân bổ."); return; }
    if (!keyRef.current) keyRef.current = crypto.randomUUID();
    setIsSubmitting(true); setError(undefined);
    try {
      await recordPayment(tenantId, keyRef.current, { studentId, amount: amount.trim(), method, receivedOn: receivedOn || undefined, note: note.trim() || undefined, allocations: allocationMode === "SELECT" ? [{ invoiceId, amount: amount.trim() }] : undefined });
      keyRef.current = ""; setAmount(""); setNote(""); setInvoiceId(""); setMessage("Đã ghi nhận phiếu thu.");
      onRecorded?.();
    } catch (reason) { setError(reason); } finally { setIsSubmitting(false); }
  }

  return (
    <div>
      <form className="grid gap-3" onSubmit={submit}>
        {student ? (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-control border border-line p-3">
            <span className="font-semibold">{student.fullName}{student.status === "ARCHIVED" ? " (đã nghỉ)" : ""}</span>
            <IconButton icon="refresh" label="Đổi học viên" onClick={() => void pick()} />
          </div>
        ) : (
          <div>
            <div className="flex gap-2">
              <Input aria-label="Tìm học viên để thu tiền" placeholder="Nhập tên học viên" value={query} onChange={(event) => { setQuery(event.target.value); setHasSearched(false); }} onKeyDown={(event) => { if (event.key === "Enter") { event.preventDefault(); void search(); } }} />
              <IconButton icon="search" label="Tìm" variant="secondary" size="md" disabled={!query.trim()} onClick={() => void search()} />
            </div>
            {students.length
              ? <div className="mt-2 divide-y divide-line rounded-control border border-line">{students.map((item) => <button key={item.id} type="button" className="block w-full px-3 py-2 text-left hover:bg-hover" onClick={() => void pick(item)}>{item.fullName}{item.status === "ARCHIVED" ? " (đã nghỉ)" : ""}</button>)}</div>
              : hasSearched ? <p className="mt-2 text-sm text-muted">Không tìm thấy học viên.</p> : null}
          </div>
        )}
        <Input required aria-label="Số tiền thu" inputMode="numeric" pattern="[0-9]+" placeholder="Số tiền VND" value={amount} onChange={(event) => { setAmount(event.target.value); changed(); }} />
        <select aria-label="Phương thức thu" value={method} onChange={(event) => { setMethod(event.target.value as "CASH" | "BANK_TRANSFER"); changed(); }}><option value="BANK_TRANSFER">Chuyển khoản</option><option value="CASH">Tiền mặt</option></select>
        <label className="grid gap-1 text-sm font-semibold">Ngày nhận tiền (để trống là hôm nay)<Input type="date" value={receivedOn} onChange={(event) => { setReceivedOn(event.target.value); changed(); }} /></label>
        <select aria-label="Cách phân bổ" value={allocationMode} onChange={(event) => { setAllocationMode(event.target.value as "AUTO" | "SELECT"); changed(); }}><option value="AUTO">Tự phân bổ hóa đơn cũ nhất</option><option value="SELECT">Chọn một hóa đơn</option></select>
        {allocationMode === "SELECT" ? <select aria-label="Hóa đơn phân bổ" value={invoiceId} onChange={(event) => { setInvoiceId(event.target.value); changed(); }}><option value="">Chọn hóa đơn còn nợ</option>{invoices.map((invoice) => <option key={invoice.id} value={invoice.id}>{invoice.invoiceNumber} · còn {formatVndAmount(invoice.outstandingTotal ?? invoice.total)}</option>)}</select> : null}
        <Input aria-label="Ghi chú phiếu thu" placeholder="Ghi chú nội bộ" value={note} onChange={(event) => { setNote(event.target.value); changed(); }} />
        <div><Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang ghi nhận…" : "Ghi nhận phiếu thu"}</Button></div>
      </form>
      <p className="mt-3 text-sm text-muted">Nếu mạng lỗi, bấm lại ngay trong ngăn này sẽ dùng cùng khóa chống ghi trùng cho đến khi bạn sửa nội dung.</p>
      {validation ? <div className="mt-3"><Alert tone="danger">{validation}</Alert></div> : null}
      {message ? <div className="mt-3"><Alert tone="success">{message}</Alert></div> : null}
      {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
    </div>
  );
}

/** Thu tiền ngay trên danh sách đang xem; đóng ngăn là về đúng chỗ cũ. */
export function PaymentDrawer({ tenantId, studentId, onRecorded, onClose }: { tenantId: string; studentId?: string; onRecorded?: () => void; onClose: () => void }) {
  return (
    <Dialog title="Ghi nhận thu tiền" onClose={onClose}>
      <PaymentForm tenantId={tenantId} presetStudentId={studentId} onRecorded={onRecorded} />
    </Dialog>
  );
}
