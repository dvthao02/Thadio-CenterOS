"use client";

import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { formatDate, formatDateTime, formatVndAmount } from "@/lib/utils";
import { getSaasPayment } from "@/services/payment-service";
import { PLATFORM_BILLING_READ } from "@/types/auth";
import type { SaasPayment } from "@/types/payment";

import { PAYMENT_METHOD_LABELS } from "./payment-list";
import { usePlatformPermission } from "./platform-access";

/** Chênh lệch dương giữa giá niêm yết và số thực nhận. Chỉ để trình bày; hai số gốc đều do máy chủ lưu. */
function discountOf(payment: SaasPayment): string | undefined {
  if (payment.listAmount === null) return undefined;
  const discount = BigInt(payment.listAmount) - BigInt(payment.amount);
  return discount > BigInt(0) ? discount.toString() : undefined;
}

export function PaymentReceipt({ id }: { id: string }) {
  const canView = usePlatformPermission(PLATFORM_BILLING_READ);
  const [payment, setPayment] = useState<SaasPayment>();
  const [error, setError] = useState<unknown>();

  useEffect(() => {
    if (!canView) return;
    let active = true;
    getSaasPayment(id)
      .then((value) => { if (active) setPayment(value); })
      .catch((failure) => { if (active) setError(failure); });
    return () => { active = false; };
  }, [canView, id]);

  if (!canView) return <Alert>Tài khoản không có quyền xem thanh toán.</Alert>;

  const discount = payment ? discountOf(payment) : undefined;
  const rows: [string, string][] = payment ? [
    ["Đơn vị nộp", payment.tenantName],
    ["Nội dung", `Phí thuê bao ClassOS, gói ${payment.planName}, ${payment.months} tháng`],
    ["Gói dùng đến hết ngày", payment.endsOn ? formatDate(payment.endsOn) : "—"],
    ...(discount && payment.listAmount !== null ? [["Giá niêm yết", formatVndAmount(payment.listAmount)], ["Giảm giá", formatVndAmount(discount)]] as [string, string][] : []),
    ["Số tiền đã nhận", formatVndAmount(payment.amount)],
    ["Hình thức", PAYMENT_METHOD_LABELS[payment.method]],
    ["Ngày nhận", formatDate(payment.receivedOn)],
    ["Người ghi", `${payment.recordedByName ?? "—"} · ${formatDateTime(payment.recordedAt)}`],
    ...(payment.note ? [["Ghi chú", payment.note]] as [string, string][] : []),
  ] : [];

  return (
    <div>
      <PageHeader
        title="Phiếu thu"
        back={{ href: "/platform/payments", label: "Thanh toán" }}
        actions={payment ? <Button size="sm" icon="print" onClick={() => window.print()}>In phiếu</Button> : null}
      />
      {error ? <ErrorNotice error={error} /> : null}
      {!payment && !error ? <Spinner label="Đang tải phiếu thu" /> : null}
      {payment ? (
        <Card className="print-area max-w-2xl p-6">
          <p className="text-sm font-semibold">ClassOS</p>
          <h2 className="mt-2">Phiếu thu phí thuê bao</h2>
          <p className="text-sm text-muted">Mã {payment.code}</p>
          {payment.status === "VOIDED" ? <Alert className="mt-3" tone="danger">PHIẾU ĐÃ HỦY — không có giá trị xác nhận đã nhận tiền.</Alert> : null}
          <dl className="mt-4">
            {rows.map(([label, value]) => (
              <div key={label} className="flex flex-wrap justify-between gap-3 border-t border-line py-2">
                <dt className="text-muted">{label}</dt>
                <dd className="text-right font-semibold">{value}</dd>
              </div>
            ))}
          </dl>
          <p className="mt-4 border-t border-line pt-3 text-xs text-muted">Đây là phiếu thu nội bộ, không phải hóa đơn điện tử theo quy định thuế.</p>
        </Card>
      ) : null}
    </div>
  );
}
