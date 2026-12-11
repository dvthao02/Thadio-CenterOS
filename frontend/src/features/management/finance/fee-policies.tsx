"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Button, IconButton } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { ActionLayer } from "@/components/ui/layers";
import { PageHeader } from "@/components/ui/page-header";
import { Badge } from "@/components/ui/badge";
import { Spinner } from "@/components/ui/spinner";
import { useSelectedMembership } from "@/hooks/use-selected-membership";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { formatVndAmount, isIntegerVndAmount } from "@/lib/utils";
import { changeFeePolicyStatus, createFeePolicy, listFeePolicies, updateFeePolicy } from "@/services/finance-service";
import type { FeePolicy, FeePolicyType } from "@/types/management";

import { feePolicyTypeDescription, FEE_POLICY_TYPE_LABELS } from "./finance-presenter";

const POLICY_TYPES = Object.entries(FEE_POLICY_TYPE_LABELS) as Array<[FeePolicyType, string]>;

function EditPolicyDialog({ tenantId, policy, onClose, onSaved }: { tenantId: string; policy: FeePolicy; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(policy.name);
  const [note, setNote] = useState(policy.note ?? "");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function save(event: FormEvent) {
    event.preventDefault();
    setIsSubmitting(true);
    setError(undefined);
    try {
      await updateFeePolicy(tenantId, policy.id, { name: name.trim(), note: note.trim() || undefined, version: policy.version });
      onSaved();
    } catch (reason) {
      setError(reason);
      setIsSubmitting(false);
    }
  }

  return (
    <Dialog title="Sửa chính sách" onClose={onClose}>
      <form className="grid gap-3" onSubmit={save}>
        <label className="grid gap-1 text-sm font-semibold">Tên chính sách<Input required maxLength={150} value={name} onChange={(event) => setName(event.target.value)} /></label>
        <label className="grid gap-1 text-sm font-semibold">Ghi chú<Input maxLength={500} value={note} onChange={(event) => setNote(event.target.value)} /></label>
        <p className="text-sm text-muted">{feePolicyTypeDescription(policy)} · {formatVndAmount(policy.amount)}. Loại và mức giá không sửa được: muốn đổi giá, tạo chính sách mới rồi gán lại cho học viên từ ngày áp dụng.</p>
        {error ? <ErrorNotice error={error} /> : null}
        <div><Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu chính sách"}</Button></div>
      </form>
    </Dialog>
  );
}

export function FeePolicies() {
  const { membership } = useSelectedMembership();
  const canManage = membership?.permissions.includes("tuition.manage") ?? false;
  const [editing, setEditing] = useState<FeePolicy>();
  const [archiving, setArchiving] = useState<FeePolicy>();
  const [tenantId, setTenantId] = useState("");
  const [items, setItems] = useState<FeePolicy[]>([]);
  const [name, setName] = useState("");
  const [type, setType] = useState<FeePolicyType>("PER_SESSION");
  const [amount, setAmount] = useState("");
  const [sessionsCount, setSessionsCount] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState<unknown>();
  const [formError, setFormError] = useState<unknown>();
  const [validation, setValidation] = useState("");
  const [message, setMessage] = useState("");
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const load = useCallback(async (selected?: string) => {
    const active = selected || tenantId;
    if (!active) return;
    setError(undefined);
    try {
      setItems((await listFeePolicies(active)).items);
    } catch (reason) {
      setError(reason);
    } finally {
      setIsLoading(false);
    }
  }, [tenantId]);

  useEffect(() => {
    const timer = setTimeout(() => {
      const selected = getSelectedTenantId();
      if (!selected) {
        setIsLoading(false);
        return;
      }
      setTenantId(selected);
      void load(selected);
    }, 0);
    return () => clearTimeout(timer);
  }, [load]);

  async function create(event: FormEvent<HTMLFormElement>, close: () => void) {
    event.preventDefault();
    setValidation("");
    setMessage("");
    setFormError(undefined);
    if (!isIntegerVndAmount(amount) || amount === "0") {
      setValidation("Mức học phí phải là chuỗi số nguyên VND lớn hơn 0, không có dấu phân cách.");
      return;
    }
    if (type === "PACKAGE" && (!/^\d+$/.test(sessionsCount) || Number(sessionsCount) < 1 || Number(sessionsCount) > 500)) {
      setValidation("Gói/combo phải có số buổi là số nguyên từ 1 đến 500.");
      return;
    }

    setIsSubmitting(true);
    try {
      await createFeePolicy(tenantId, {
        name: name.trim(),
        type,
        amount: amount.trim(),
        note: note.trim() || undefined,
        ...(type === "PACKAGE" ? { sessionsCount: Number(sessionsCount) } : {}),
      });
      setName("");
      setAmount("");
      setSessionsCount("");
      setNote("");
      setMessage("Đã tạo chính sách học phí.");
      close();
      await load();
    } catch (reason) {
      setFormError(reason);
    } finally {
      setIsSubmitting(false);
    }
  }

  async function changeStatus(policy: FeePolicy, action: "archive" | "restore") {
    setError(undefined);
    await changeFeePolicyStatus(tenantId, policy.id, action);
    setMessage(action === "archive" ? "Đã lưu trữ chính sách." : "Đã khôi phục chính sách.");
    await load();
  }

  return (
    <div>
      <PageHeader
        title="Chính sách học phí"
        meta={isLoading ? undefined : `${items.length} chính sách`}
        actions={(
          <ActionLayer label="Thêm chính sách" icon="plus" variant="primary" title="Tạo chính sách">{(close) => (
            <form className="grid gap-3" onSubmit={(event) => void create(event, close)}>
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="fee-policy-name">Tên chính sách</label><Input id="fee-policy-name" required placeholder="Ví dụ: Combo 20 buổi" value={name} onChange={(event) => setName(event.target.value)} disabled={isSubmitting} /></div>
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="fee-policy-type">Loại chính sách</label><select id="fee-policy-type" className="w-full" value={type} onChange={(event) => { const value = event.target.value as FeePolicyType; setType(value); if (value !== "PACKAGE") setSessionsCount(""); }} disabled={isSubmitting}>{POLICY_TYPES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></div>
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="fee-policy-amount">Số tiền VND</label><Input id="fee-policy-amount" required inputMode="numeric" pattern="[0-9]+" placeholder="150000" value={amount} onChange={(event) => setAmount(event.target.value)} disabled={isSubmitting} /></div>
              {type === "PACKAGE" ? <div><label className="mb-1 block text-sm font-semibold" htmlFor="fee-policy-sessions">Số buổi trong gói</label><Input id="fee-policy-sessions" required type="number" inputMode="numeric" min={1} max={500} step={1} value={sessionsCount} onChange={(event) => setSessionsCount(event.target.value)} disabled={isSubmitting} /><p className="mt-1 text-xs text-muted">Từ 1 đến 500 buổi.</p></div> : null}
              <div><label className="mb-1 block text-sm font-semibold" htmlFor="fee-policy-note">Ghi chú</label><Input id="fee-policy-note" placeholder="Không bắt buộc" value={note} onChange={(event) => setNote(event.target.value)} disabled={isSubmitting} /></div>
              <div><Button type="submit" icon="done" disabled={isSubmitting}>{isSubmitting ? "Đang tạo…" : "Tạo chính sách"}</Button></div>
              {validation ? <Alert tone="danger">{validation}</Alert> : null}
              {formError ? <ErrorNotice error={formError} /> : null}
            </form>
          )}</ActionLayer>
        )}
      />
      {message ? <Alert tone="success">{message}</Alert> : null}
      <div className="mt-3" aria-live="polite">
        {isLoading ? <Spinner label="Đang tải chính sách" /> : null}
        {error ? <ErrorNotice error={error} /> : null}
        {editing ? <EditPolicyDialog tenantId={tenantId} policy={editing} onClose={() => setEditing(undefined)} onSaved={() => { setEditing(undefined); setMessage("Đã lưu chính sách."); void load(); }} /> : null}
        {archiving ? (
          <ConfirmDialog title={`Lưu trữ ${archiving.name}`} confirmLabel="Lưu trữ" tone="danger" onCancel={() => setArchiving(undefined)} onConfirm={async () => { await changeStatus(archiving, "archive"); setArchiving(undefined); }}>
            <p>Không gán chính sách này cho ghi danh mới được nữa. Học viên đã gán vẫn được tính theo chính sách này cho đến khi bạn gán chính sách khác.</p>
          </ConfirmDialog>
        ) : null}
        {!isLoading && !error && items.length === 0 ? <Alert>Chưa có chính sách học phí.</Alert> : null}
        {!isLoading && !error && items.length > 0 ? <div className="grid gap-3 sm:grid-cols-2">{items.map((item) => <Card key={item.id} className="p-5"><div className="flex justify-between gap-3"><div><h2 className="font-semibold">{item.name}</h2><p className="mt-1 text-sm text-muted">{feePolicyTypeDescription(item)}</p></div><strong className="text-primary-strong">{formatVndAmount(item.amount)}</strong></div>{item.note ? <p className="mt-3 text-sm text-muted">{item.note}</p> : null}<div className="mt-3 flex items-center justify-between gap-2"><Badge tone={item.status === "ACTIVE" ? "success" : "neutral"}>{item.status === "ACTIVE" ? "Đang áp dụng" : "Đã lưu trữ"}</Badge>{canManage ? <span className="flex gap-1">{item.status === "ACTIVE" ? <><IconButton icon="edit" label={`Sửa chính sách ${item.name}`} onClick={() => { setMessage(""); setEditing(item); }} /><IconButton icon="archive" label={`Lưu trữ chính sách ${item.name}`} variant="danger" onClick={() => { setMessage(""); setArchiving(item); }} /></> : <IconButton icon="refresh" label={`Khôi phục chính sách ${item.name}`} onClick={() => void changeStatus(item, "restore").catch(setError)} />}</span> : null}</div></Card>)}</div> : null}
      </div>
    </div>
  );
}
