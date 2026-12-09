"use client";

import { useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button, IconButton } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { DrawerLink, rowOpen } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { Tabs } from "@/components/ui/tabs";
import { useToast } from "@/components/ui/toast";
import { formatDate, formatDateTime, formatPhone, formatVndAmount } from "@/lib/utils";
import { getRenewals, markFeeReminderSent } from "@/services/billing-service";
import { PLATFORM_BILLING_READ, PLATFORM_BILLING_RECORD } from "@/types/auth";
import type { RenewalItem, Renewals } from "@/types/billing";

import { BillingDialog } from "./billing-dialogs";
import { FeeReminderPanel } from "./fee-reminder-panel";
import { usePlatformPermission } from "./platform-access";
import { TenantDrawer } from "./tenant-drawer";

type Filter = "PENDING" | "REMINDED" | "ALL";

const deadline = (days: number) => (days < 0 ? `quá hạn ${-days} ngày` : days === 0 ? "hết hạn hôm nay" : `còn ${days} ngày`);

/** Làm một đợt thu gia hạn: nhắc lần lượt, đánh dấu đã nhắc, tiền về thì ghi thu. Số tiền do máy chủ tính. */
export function RenewalList() {
  const canView = usePlatformPermission(PLATFORM_BILLING_READ);
  const canRecord = usePlatformPermission(PLATFORM_BILLING_RECORD);
  const notify = useToast();
  const [months, setMonths] = useState(1);
  const [filter, setFilter] = useState<Filter>("PENDING");
  const [result, setResult] = useState<Renewals>();
  const [error, setError] = useState<unknown>();
  const [reminding, setReminding] = useState<RenewalItem>();
  const [paying, setPaying] = useState<RenewalItem>();
  const [viewing, setViewing] = useState<{ id: string; name: string }>();
  const [markError, setMarkError] = useState<unknown>();
  const [isMarking, setIsMarking] = useState(false);

  const load = useCallback(async () => {
    try {
      setResult(await getRenewals(months));
      setError(undefined);
    } catch (reason) {
      setError(reason);
    }
  }, [months]);

  useEffect(() => {
    if (!canView) return;
    // Hoãn một tick: load() đặt state nên không gọi đồng bộ trong effect.
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem thanh toán.</Alert>;

  const all = result?.items ?? [];
  const pending = all.filter((item) => !item.lastRemindedAt);
  const shown = filter === "ALL" ? all : filter === "PENDING" ? pending : all.filter((item) => item.lastRemindedAt);

  function openReminder(item: RenewalItem | undefined) {
    setMarkError(undefined);
    setReminding(item);
  }

  async function markSent(item: RenewalItem) {
    setIsMarking(true);
    setMarkError(undefined);
    try {
      await markFeeReminderSent(item.tenantId);
      // Sang trung tâm chưa nhắc kế tiếp, hết thì đóng.
      const next = pending.find((other) => other.tenantId !== item.tenantId);
      notify(next ? `Đã đánh dấu ${item.tenantName}. Còn ${pending.filter((other) => other.tenantId !== item.tenantId).length} trung tâm chưa nhắc.` : "Đã nhắc hết các trung tâm trong danh sách.");
      openReminder(next);
      await load();
    } catch (reason) {
      setMarkError(reason);
    } finally {
      setIsMarking(false);
    }
  }

  return (
    <div>
      <PageHeader
        title="Thu gia hạn"
        meta={result ? `${all.length} trung tâm sắp hoặc đã hết hạn · dự kiến thu ${formatVndAmount(result.totalAmount)}` : undefined}
      />

      <label htmlFor="renewal-months" className="block text-sm font-semibold">Tính phí gia hạn theo</label>
      <select id="renewal-months" className="mt-1 mb-4 w-40" value={months} onChange={(event) => setMonths(Number(event.target.value))}>
        {[1, 3, 6, 12].map((value) => <option key={value} value={value}>{value} tháng</option>)}
      </select>

      <Tabs
        label="Đã nhắc hay chưa"
        active={filter}
        onChange={setFilter}
        items={[
          { id: "PENDING" as const, label: result ? `Chưa nhắc · ${pending.length}` : "Chưa nhắc" },
          { id: "REMINDED" as const, label: result ? `Đã nhắc · ${all.length - pending.length}` : "Đã nhắc" },
          { id: "ALL" as const, label: "Tất cả" },
        ]}
      />

      <div className="mt-5" aria-live="polite">
        {!result && !error ? <Spinner label="Đang tải đợt thu" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {result?.isTruncated ? <Alert>Chỉ hiện {all.length} trung tâm hết hạn sớm nhất.</Alert> : null}
        {result && shown.length === 0 ? <Alert>Không có trung tâm nào trong nhóm này.</Alert> : null}
      </div>

      {shown.length ? (
        <div className="ui-table-wrap mt-3">
          <table className="ui-table">
            <thead>
              <tr><th>Trung tâm</th><th>Gói</th><th>Hết hạn</th><th>Dự kiến thu</th><th>Liên hệ</th><th>Đã nhắc</th><th>Thao tác</th></tr>
            </thead>
            <tbody>
              {shown.map((item) => (
                <tr key={item.tenantId} className="ui-row-open" onClick={rowOpen(() => setViewing({ id: item.tenantId, name: item.tenantName }))}>
                  <td>
                    <DrawerLink className="ui-link font-semibold" href={`/platform/tenants/${item.tenantId}?tab=billing`} onOpen={() => setViewing({ id: item.tenantId, name: item.tenantName })}>{item.tenantName}</DrawerLink>
                    <span className="block text-muted">{item.slug}</span>
                  </td>
                  <td>{item.planName}{item.state === "TRIAL" ? <span className="block text-muted">đang dùng thử</span> : null}</td>
                  <td>
                    {formatDate(item.endsOn)}
                    <span className="block"><Badge tone={item.daysLeft < 0 ? "danger" : "warning"}>{deadline(item.daysLeft)}</Badge></span>
                  </td>
                  <td>{item.amount === null ? "—" : formatVndAmount(item.amount)}</td>
                  <td>
                    {item.contactName ? <span className="block">{item.contactName}</span> : null}
                    {item.contactPhone ? <a className="ui-link" href={`tel:${item.contactPhone.replace(/[^+0-9]/g, "")}`}>{formatPhone(item.contactPhone)}</a> : <span className="text-muted">Chưa có số</span>}
                  </td>
                  <td>
                    {item.lastRemindedAt ? (
                      <>{formatDateTime(item.lastRemindedAt)}{item.lastRemindedByName ? <span className="block text-muted">{item.lastRemindedByName}</span> : null}</>
                    ) : <span className="text-muted">Chưa</span>}
                  </td>
                  <td>
                    <div className="flex justify-end gap-1">
                      <IconButton icon="bell" label={`Nhắc phí: ${item.tenantName}`} onClick={() => openReminder(item)} />
                      {canRecord ? <IconButton icon="wallet" label={`Ghi thu: ${item.tenantName}`} onClick={() => setPaying(item)} /> : null}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      {reminding ? (
        <Dialog title={`Nhắc phí: ${reminding.tenantName}`} onClose={() => openReminder(undefined)}>
          <FeeReminderPanel key={reminding.tenantId} tenantId={reminding.tenantId} initialMonths={months} />
          {canRecord ? (
            <div className="mt-5 border-t border-line pt-4">
              {markError ? <div className="mb-3"><ErrorNotice error={markError} /></div> : null}
              <p className="mb-2 text-sm text-muted">ClassOS không tự gửi tin. Gửi xong rồi hãy đánh dấu.</p>
              <Button icon="done" disabled={isMarking} onClick={() => void markSent(reminding)}>Đã gửi, sang trung tâm kế</Button>
            </div>
          ) : null}
        </Dialog>
      ) : null}
      {viewing ? <TenantDrawer tenant={viewing} tab="billing" onClose={() => { setViewing(undefined); void load(); }} /> : null}
      {paying ? <BillingDialog task="pay" tenantId={paying.tenantId} tenantName={paying.tenantName} onClose={() => setPaying(undefined)} onPaid={() => void load()} /> : null}
    </div>
  );
}
