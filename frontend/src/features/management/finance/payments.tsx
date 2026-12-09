"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatDate, formatVndAmount } from "@/lib/utils";
import { listPayments, voidPayment } from "@/services/finance-service";
import type { PaymentSummary } from "@/types/management";

import { PaymentDrawer } from "./payment-form";

export function Payments() {
  const [tenantId, setTenantId] = useState("");
  const [items, setItems] = useState<PaymentSummary[]>([]);
  const [recording, setRecording] = useState<{ studentId?: string }>();
  const [cancelling, setCancelling] = useState<PaymentSummary>();
  const [reason, setReason] = useState("");
  const [error, setError] = useState<unknown>();
  const [isLoading, setIsLoading] = useState(true);
  const load = useCallback(async (selected?: string) => { const active = selected || tenantId; if (!active) return; try { setItems((await listPayments(active)).items); } catch (failure) { setError(failure); } finally { setIsLoading(false); } }, [tenantId]);
  useEffect(() => { const timer = setTimeout(() => { const selected = getSelectedTenantId(); if (!selected) { setIsLoading(false); return; } setTenantId(selected); void load(selected); }, 0); return () => clearTimeout(timer); }, [load]);
  // Đường dẫn có ?studentId= thì mở sẵn ngăn thu tiền cho học viên đó.
  useEffect(() => { const timer = setTimeout(() => { const preset = new URLSearchParams(window.location.search).get("studentId"); if (preset) setRecording({ studentId: preset }); }, 0); return () => clearTimeout(timer); }, []);

  return (
    <div>
      <PageHeader title="Phiếu thu" meta={isLoading ? undefined : `${items.length} phiếu gần nhất`} actions={<Button icon="wallet" onClick={() => setRecording({})}>Ghi nhận thu tiền</Button>} />
      {isLoading ? <Spinner label="Đang tải phiếu thu" /> : null}
      {error ? <div className="mb-3"><ErrorNotice error={error} /></div> : null}
      {!isLoading && items.length === 0 ? <Alert>Chưa có phiếu thu.</Alert> : null}
      {items.length ? (
        <div className="ui-table-wrap">
          <table className="ui-table ui-table--stack">
            <thead><tr><th>Học viên</th><th>Ngày thu</th><th>Phương thức</th><th>Trạng thái</th><th className="ui-num">Số tiền</th><th><span className="sr-only">Thao tác</span></th></tr></thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id}>
                  <td className="font-semibold" data-label="Học viên">{item.studentName}</td>
                  <td data-label="Ngày thu">{formatDate(item.receivedOn)}</td>
                  <td data-label="Phương thức">{item.method === "CASH" ? "Tiền mặt" : "Chuyển khoản"}</td>
                  <td data-label="Trạng thái"><Badge tone={item.status === "RECORDED" ? "success" : "danger"}>{item.status === "RECORDED" ? "Đã ghi nhận" : "Đã hủy"}</Badge></td>
                  <td className="ui-num font-semibold" data-label="Số tiền">{formatVndAmount(item.amount)}</td>
                  <td className="ui-num">{item.status === "RECORDED" ? <IconButton icon="ban" label="Hủy phiếu" variant="danger" onClick={() => { setReason(""); setCancelling(item); }} /> : null}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
      {recording && tenantId ? <PaymentDrawer tenantId={tenantId} studentId={recording.studentId} onRecorded={() => void load()} onClose={() => setRecording(undefined)} /> : null}
      {cancelling ? (
        <ConfirmDialog title={`Hủy phiếu thu của ${cancelling.studentName}`} confirmLabel="Hủy phiếu thu" tone="danger" isBlocked={!reason.trim()} onCancel={() => setCancelling(undefined)} onConfirm={async () => { await voidPayment(tenantId, cancelling.id, reason.trim()); setCancelling(undefined); await load(); }}>
          <p>Phiếu {formatVndAmount(cancelling.amount)} ngày {formatDate(cancelling.receivedOn)} sẽ không còn được tính vào công nợ. Phiếu vẫn lưu trong lịch sử.</p>
          <label className="mt-3 grid gap-1 font-semibold">Lý do hủy (bắt buộc)<Input value={reason} onChange={(event) => setReason(event.target.value)} /></label>
        </ConfirmDialog>
      ) : null}
    </div>
  );
}
