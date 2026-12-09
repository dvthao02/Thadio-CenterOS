"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { ApiError } from "@/lib/api-error";
import { formatVndAmount } from "@/lib/utils";
import { getReceivables, listInvoices } from "@/services/finance-service";
import { listStudentGuardians } from "@/services/student-service";
import type { InvoiceSummary } from "@/types/management";
import type { StudentGuardian } from "@/types/student";

/** Nội dung nhắc phí dựng từ số máy chủ trả về; màn hình không tự cộng tiền. */
export function reminderMessage(studentName: string, invoices: InvoiceSummary[], total: string): string {
  const lines = invoices.map((invoice) => `- Kỳ ${invoice.period}${invoice.invoiceNumber ? ` (${invoice.invoiceNumber})` : ""}: ${formatVndAmount(invoice.outstandingTotal ?? invoice.total)}`);
  return [`Kính gửi phụ huynh em ${studentName},`, "Trung tâm xin nhắc học phí còn lại:", ...lines, `Tổng còn lại: ${formatVndAmount(total)}.`, "Anh/chị vui lòng thanh toán giúp trung tâm. Xin cảm ơn."].join("\n");
}

/** Xem hóa đơn còn nợ, số điện thoại phụ huynh và tin nhắn soạn sẵn. ClassOS không tự gửi tin; người dùng sao chép rồi gửi. */
export function ReminderDialog({ tenantId, studentId, studentName, canSeeGuardians, onClose }: {
  tenantId: string;
  studentId: string;
  studentName: string;
  canSeeGuardians: boolean;
  onClose: () => void;
}) {
  const toast = useToast();
  const [invoices, setInvoices] = useState<InvoiceSummary[]>();
  const [guardians, setGuardians] = useState<StudentGuardian[]>([]);
  const [message, setMessage] = useState("");
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    let isCurrent = true;
    Promise.all([listInvoices(tenantId, { studentId, status: "ISSUED" }), getReceivables(tenantId, { studentId })])
      .then(([page, report]) => {
        if (!isCurrent) return;
        const unpaid = page.items.filter((invoice) => invoice.paymentStatus !== "PAID");
        setInvoices(unpaid);
        setMessage(reminderMessage(studentName, unpaid, report.totals.outstandingTotal));
      })
      .catch((reason: unknown) => { if (isCurrent) setError(reason); });
    if (canSeeGuardians) {
      listStudentGuardians(tenantId, studentId)
        .then((value) => { if (isCurrent) setGuardians(value.filter((item) => item.linkStatus !== "REVOKED")); })
        .catch((reason: unknown) => { if (isCurrent) setError(reason); });
    }
    return () => { isCurrent = false; };
  }, [canSeeGuardians, studentId, studentName, tenantId]);

  async function copy() {
    try {
      await navigator.clipboard.writeText(message);
      toast("Đã sao chép tin nhắn.");
    }
    catch { setError(new ApiError({ message: "Trình duyệt không cho sao chép. Hãy bôi đen nội dung rồi sao chép tay.", code: "COPY_BLOCKED" })); }
  }

  return (
    <Dialog title={`Nhắc phí: ${studentName}`} onClose={onClose}>
      <div className="grid gap-4">
        {error ? <ErrorNotice error={error} /> : null}
        {!invoices && !error ? <Spinner label="Đang tải hóa đơn còn nợ" /> : null}
        {canSeeGuardians ? (
          <section>
            <h3 className="text-sm font-semibold">Phụ huynh</h3>
            {guardians.length ? guardians.map((guardian) => (
              <p key={guardian.guardianId ?? guardian.id} className="mt-1 text-sm">
                {guardian.fullName}{guardian.phone ? <> · <a className="ui-link" href={`tel:${guardian.phone}`}>{guardian.phone}</a></> : " · chưa có số điện thoại"}
              </p>
            )) : <p className="mt-1 text-sm text-muted">Chưa liên kết phụ huynh. <Link className="ui-link" href={`/manage/students/${studentId}`}>Thêm ở hồ sơ học viên</Link></p>}
          </section>
        ) : null}
        {invoices?.length ? (
          <section>
            <h3 className="text-sm font-semibold">Hóa đơn còn nợ</h3>
            <ul className="mt-1 divide-y divide-line">
              {invoices.map((invoice) => (
                <li key={invoice.id} className="flex items-center justify-between gap-3 py-2 text-sm">
                  <Link className="ui-link" href={`/manage/invoices/${invoice.id}`}>{invoice.invoiceNumber ?? `Kỳ ${invoice.period}`} (mã QR chuyển khoản)</Link>
                  <span className="font-semibold">{formatVndAmount(invoice.outstandingTotal ?? invoice.total)}</span>
                </li>
              ))}
            </ul>
          </section>
        ) : null}
        {message ? (
          <section className="grid gap-2">
            <label className="grid gap-1 text-sm font-semibold">Tin nhắn soạn sẵn
              <textarea rows={8} className="w-full font-normal" value={message} onChange={(event) => setMessage(event.target.value)} />
            </label>
            <div><Button icon="copy" onClick={() => void copy()}>Sao chép tin nhắn</Button></div>
          </section>
        ) : null}
      </div>
    </Dialog>
  );
}
