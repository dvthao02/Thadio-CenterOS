"use client";

/* eslint-disable @next/next/no-img-element -- VietQR là SVG xác thực cùng origin, cần tải trực tiếp bằng cookie. */

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { ApiError } from "@/lib/api-error";
import { formatVndAmount } from "@/lib/utils";
import { recordInvoiceNotice } from "@/services/finance-service";
import { getInvoicePaymentQr, invoicePaymentQrImageUrl } from "@/services/settings-service";
import { listStudentGuardians } from "@/services/student-service";
import type { CollectionItem, PaymentQr } from "@/types/management";
import type { StudentGuardian } from "@/types/student";

import { copyImageAsPng } from "./copy-image";
import { monthLabel } from "./finance-presenter";

/** Tin báo học phí dựng từ số máy chủ trả về; màn hình không tự cộng tiền. */
export function noticeMessage(item: CollectionItem, period: string, qr?: PaymentQr): string {
  return [
    `Kính gửi phụ huynh em ${item.studentName},`,
    `Học phí tháng ${monthLabel(period)} còn phải đóng: ${formatVndAmount(item.outstandingTotal)}${item.invoiceNumber ? ` (hóa đơn ${item.invoiceNumber})` : ""}.`,
    ...(qr ? [`Chuyển khoản: ${qr.bankName}, số ${qr.accountNumber}, ${qr.accountName}`, `Nội dung chuyển khoản: ${qr.transferNote}`] : []),
    "Anh/chị vui lòng thanh toán giúp trung tâm. Xin cảm ơn.",
  ].join("\n");
}

/**
 * Một phụ huynh trong lượt báo phí: số điện thoại, tin soạn sẵn, mã QR. ClassOS không tự gửi; người dùng sao chép, gửi qua Zalo rồi đánh dấu.
 * Cha đặt `key` theo hóa đơn để sang người tiếp theo không còn dữ liệu của người trước.
 */
export function NoticeDialog({ tenantId, period, item, position, canSeeGuardians, canUseQr, canRecord, onRecorded, onNext, onClose }: {
  tenantId: string;
  period: string;
  item: CollectionItem;
  position?: string;
  canSeeGuardians: boolean;
  canUseQr: boolean;
  canRecord: boolean;
  onRecorded: (invoiceId: string, notifiedAt: string) => void;
  onNext?: () => void;
  onClose: () => void;
}) {
  const toast = useToast();
  const [guardians, setGuardians] = useState<StudentGuardian[]>();
  const [qr, setQr] = useState<PaymentQr>();
  const [qrProblem, setQrProblem] = useState("");
  const [isQrLoading, setIsQrLoading] = useState(canUseQr);
  const [edited, setEdited] = useState<string>();
  const [error, setError] = useState<unknown>();
  const [isSaving, setIsSaving] = useState(false);
  const message = edited ?? noticeMessage(item, period, qr);

  useEffect(() => {
    let isCurrent = true;
    if (canSeeGuardians) {
      listStudentGuardians(tenantId, item.studentId)
        .then((value) => { if (isCurrent) setGuardians(value.filter((guardian) => guardian.linkStatus !== "REVOKED")); })
        .catch((reason: unknown) => { if (isCurrent) setError(reason); });
    }
    if (canUseQr) {
      getInvoicePaymentQr(tenantId, item.id)
        .then((value) => { if (isCurrent) setQr(value); })
        .catch((reason: unknown) => {
          if (!isCurrent) return;
          // 409: trung tâm chưa có tài khoản nhận tiền; vẫn báo phí được, chỉ thiếu mã QR.
          if (reason instanceof ApiError && reason.status === 409) setQrProblem(reason.message);
          else setError(reason);
        })
        .finally(() => { if (isCurrent) setIsQrLoading(false); });
    }
    return () => { isCurrent = false; };
  }, [canSeeGuardians, canUseQr, item.id, item.studentId, tenantId]);

  async function copyMessage() {
    try {
      await navigator.clipboard.writeText(message);
      toast("Đã sao chép tin nhắn.");
    }
    catch { setError(new ApiError({ message: "Trình duyệt không cho sao chép. Hãy bôi đen nội dung rồi sao chép tay.", code: "COPY_BLOCKED" })); }
  }

  async function copyQr() {
    try {
      await copyImageAsPng(invoicePaymentQrImageUrl(tenantId, item.id));
      toast("Đã sao chép ảnh QR.");
    }
    catch { setError(new ApiError({ message: "Trình duyệt không cho sao chép ảnh. Hãy bấm giữ hoặc chuột phải vào mã QR để lưu.", code: "COPY_BLOCKED" })); }
  }

  async function markSent() {
    setIsSaving(true);
    setError(undefined);
    try {
      const result = await recordInvoiceNotice(tenantId, item.id);
      onRecorded(item.id, result.notifiedAt);
      toast(`Đã đánh dấu báo phí cho ${item.studentName}.`);
      (onNext ?? onClose)();
    }
    catch (reason) { setError(reason); setIsSaving(false); }
  }

  return (
    <Dialog title={`Báo phí: ${item.studentName}`} onClose={onClose}>
      <div className="grid gap-4">
        {position ? <p className="text-sm text-muted">{position}</p> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {canSeeGuardians ? (
          <section>
            <h3 className="text-sm font-semibold">Phụ huynh</h3>
            {!guardians ? <Spinner label="Đang tải phụ huynh" /> : null}
            {guardians?.map((guardian) => (
              <p key={guardian.guardianId ?? guardian.id} className="mt-1 text-sm">
                {guardian.fullName}{guardian.phone ? <> · <a className="ui-link" href={`tel:${guardian.phone}`}>{guardian.phone}</a></> : " · chưa có số điện thoại"}
              </p>
            ))}
            {guardians && !guardians.length ? <p className="mt-1 text-sm text-muted">Chưa liên kết phụ huynh. <Link className="ui-link" href={`/manage/students/${item.studentId}`}>Thêm ở hồ sơ học viên</Link></p> : null}
          </section>
        ) : null}
        <section className="grid gap-2">
          <label className="grid gap-1 text-sm font-semibold">Tin nhắn soạn sẵn
            <textarea rows={7} className="w-full font-normal" value={message} onChange={(event) => setEdited(event.target.value)} />
          </label>
          <div><Button variant="secondary" size="sm" icon="copy" disabled={isQrLoading} onClick={() => void copyMessage()}>Sao chép tin nhắn</Button></div>
        </section>
        {qr ? (
          <section className="grid justify-items-start gap-2">
            <img className="aspect-square w-48 rounded-control border border-line bg-surface p-2" src={invoicePaymentQrImageUrl(tenantId, item.id)} alt={`Mã QR chuyển khoản của ${item.studentName}`} />
            <IconButton icon="copy" label="Sao chép ảnh QR" variant="secondary" onClick={() => void copyQr()} />
          </section>
        ) : null}
        {qrProblem ? <Alert>{qrProblem} <Link className="ui-link" href="/manage/settings/bank-account">Mở cài đặt</Link></Alert> : null}
        <div className="flex flex-wrap gap-2">
          {canRecord ? <Button icon="done" disabled={isSaving} onClick={() => void markSent()}>{isSaving ? "Đang lưu…" : onNext ? "Đã gửi, người tiếp theo" : "Đã gửi"}</Button> : null}
          {onNext ? <Button variant="ghost" disabled={isSaving} onClick={onNext}>Bỏ qua</Button> : null}
        </div>
      </div>
    </Dialog>
  );
}
