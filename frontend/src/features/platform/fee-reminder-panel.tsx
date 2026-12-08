"use client";

import Link from "next/link";
import { useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Spinner } from "@/components/ui/spinner";
import { getFeeReminder } from "@/services/billing-service";
import type { FeeReminder } from "@/types/billing";

/** Soạn sẵn tin nhắc phí để chép gửi qua Zalo. Không gửi và không ghi nhận gì. */
export function FeeReminderPanel({ tenantId, onClose }: { tenantId: string; onClose: () => void }) {
  const [months, setMonths] = useState(1);
  const [reminder, setReminder] = useState<FeeReminder>();
  const [error, setError] = useState<unknown>();
  const [message, setMessage] = useState("");

  useEffect(() => {
    let isCurrent = true;
    getFeeReminder(tenantId, months)
      .then((value) => { if (isCurrent) { setReminder(value); setError(undefined); setMessage(""); } })
      .catch((failure: unknown) => { if (isCurrent) setError(failure); });
    return () => { isCurrent = false; };
  }, [tenantId, months]);

  async function copy(text: string) {
    try {
      await navigator.clipboard.writeText(text);
      setMessage("Đã chép tin nhắn.");
    } catch {
      setMessage("Không chép tự động được. Hãy bôi đen và chép tay.");
    }
  }

  return (
    <Card className="mt-3 p-4">
      <section aria-label="Tin nhắc phí">
        <div className="flex items-start justify-between gap-3">
          <h2>Nhắc phí{reminder ? `: ${reminder.tenantName}` : ""}</h2>
          <Button variant="ghost" size="sm" onClick={onClose}>Đóng</Button>
        </div>
        <label htmlFor="reminder-months" className="mt-2 block text-sm font-semibold">Số tháng</label>
        <select id="reminder-months" className="mt-1 w-40" value={months} onChange={(event) => setMonths(Number(event.target.value))}>
          {[1, 3, 6, 12].map((value) => <option key={value} value={value}>{value} tháng</option>)}
        </select>
        {error ? <div className="mt-3"><ErrorNotice error={error} /></div> : null}
        {!reminder && !error ? <Spinner label="Đang soạn tin nhắc" /> : null}
        {reminder ? (
          <div className="mt-3 flex flex-wrap items-start gap-4">
            <div className="min-w-64 flex-1">
              <label htmlFor="reminder-message" className="mb-1 block text-sm font-semibold">Tin nhắn</label>
              <textarea id="reminder-message" readOnly className="h-44 w-full text-sm" value={reminder.message} onFocus={(event) => event.target.select()} />
              <div className="mt-2 flex flex-wrap items-center gap-3">
                <Button size="sm" onClick={() => void copy(reminder.message)}>Chép tin nhắn</Button>
                {reminder.contactPhone ? <a className="ui-link text-sm" href={`tel:${reminder.contactPhone.replace(/[^+0-9]/g, "")}`}>{reminder.contactPhone}</a> : <span className="text-sm text-muted">Chưa có số liên hệ</span>}
                {message ? <span className="text-sm" role="status">{message}</span> : null}
              </div>
            </div>
            {reminder.qrSvg ? (
              // eslint-disable-next-line @next/next/no-img-element -- ảnh SVG sinh tại chỗ, không qua bộ tối ưu ảnh
              <img className="h-48 w-48 border border-line bg-white p-1" alt="Mã VietQR chuyển phí thuê bao" src={`data:image/svg+xml;charset=utf-8,${encodeURIComponent(reminder.qrSvg)}`} />
            ) : <p className="max-w-48 text-sm text-muted">Chưa có mã QR: khai tài khoản nhận tiền ở <Link className="ui-link" href="/platform/settings">Cài đặt</Link>.</p>}
          </div>
        ) : null}
      </section>
    </Card>
  );
}
