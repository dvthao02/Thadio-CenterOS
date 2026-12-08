"use client";

import { type FormEvent, useCallback, useEffect, useState } from "react";

import { ErrorNotice } from "@/components/error-notice";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { PageHeader } from "@/components/ui/page-header";
import { Spinner } from "@/components/ui/spinner";
import { useToast } from "@/components/ui/toast";
import { formatVndAmount, isIntegerVndAmount } from "@/lib/utils";
import { createSubscriptionPlan, listSubscriptionPlans, updateSubscriptionPlan } from "@/services/tenant-service";
import { PLATFORM_SETTINGS_MANAGE, PLATFORM_TENANT_READ } from "@/types/auth";
import type { SubscriptionPlan } from "@/types/tenant";

import { usePlatformPermission } from "./platform-access";
import { studentLimitLabel } from "./subscription-presenter";

export function PlanList() {
  const canView = usePlatformPermission(PLATFORM_TENANT_READ);
  const canManage = usePlatformPermission(PLATFORM_SETTINGS_MANAGE);
  const notify = useToast();
  const [plans, setPlans] = useState<SubscriptionPlan[]>();
  const [error, setError] = useState<unknown>();
  const [editing, setEditing] = useState<SubscriptionPlan | "new">();
  const [toggling, setToggling] = useState<SubscriptionPlan>();

  const load = useCallback(async () => {
    setError(undefined);
    try {
      setPlans(await listSubscriptionPlans());
    } catch (failure) {
      setError(failure);
    }
  }, []);

  useEffect(() => {
    if (!canView) return;
    const timer = setTimeout(() => void load(), 0);
    return () => clearTimeout(timer);
  }, [canView, load]);

  if (!canView) return <Alert>Tài khoản không có quyền xem gói dịch vụ.</Alert>;

  async function saved(message: string) {
    setEditing(undefined);
    setToggling(undefined);
    notify(message);
    await load();
  }

  return (
    <div>
      <PageHeader
        title="Gói dịch vụ"
        meta={plans ? `${plans.length} gói` : undefined}
        actions={canManage ? <Button size="sm" onClick={() => setEditing("new")}>Thêm gói</Button> : null}
      />
      <Alert className="mb-3">
        Tiền thuê bao đang thu thủ công, ghi ở mục Thanh toán. Ngừng bán chỉ chặn chọn mới: trung tâm đang dùng gói đó vẫn gia hạn được. Hết hạn hoặc ngừng thuê bao thì trung tâm về gói Miễn phí, dữ liệu giữ nguyên.
      </Alert>
      {error ? <ErrorNotice error={error} /> : null}
      {!plans && !error ? <Spinner label="Đang tải gói dịch vụ" /> : null}
      {plans?.length ? (
        <div className="ui-table-wrap">
          <table className="ui-table">
            <thead>
              <tr><th>Gói</th><th>Giá mỗi tháng</th><th>Giới hạn học viên</th><th>Tình trạng</th><th><span className="sr-only">Thao tác</span></th></tr>
            </thead>
            <tbody>
              {plans.map((plan) => (
                <tr key={plan.code}>
                  <td><span className="block font-semibold">{plan.name}</span><span className="text-muted">{plan.code}</span></td>
                  <td>{formatVndAmount(plan.monthlyPrice)}</td>
                  <td>{studentLimitLabel(plan.studentLimit)}</td>
                  <td><Badge tone={plan.isActive ? "success" : "neutral"}>{plan.isActive ? "Đang bán" : "Ngừng bán"}</Badge></td>
                  <td className="ui-num">
                    {canManage ? (
                      <div className="flex flex-wrap items-center justify-end gap-2">
                        <Button variant="secondary" size="sm" aria-label={`Sửa gói ${plan.name}`} onClick={() => setEditing(plan)}>Sửa</Button>
                        {plan.code !== "FREE" ? (
                          <Button variant="ghost" size="sm" aria-label={`${plan.isActive ? "Ngừng bán" : "Bán lại"} gói ${plan.name}`} onClick={() => setToggling(plan)}>{plan.isActive ? "Ngừng bán" : "Bán lại"}</Button>
                        ) : null}
                      </div>
                    ) : null}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      {editing ? (
        <Dialog title={editing === "new" ? "Thêm gói" : `Sửa gói ${editing.name}`} onClose={() => setEditing(undefined)}>
          <PlanForm plan={editing === "new" ? undefined : editing} onSaved={(plan) => void saved(`Đã lưu gói ${plan.name}.`)} />
        </Dialog>
      ) : null}

      {toggling ? (
        <ConfirmDialog
          title={`${toggling.isActive ? "Ngừng bán" : "Bán lại"} gói ${toggling.name}`}
          confirmLabel={toggling.isActive ? "Ngừng bán" : "Bán lại"}
          tone={toggling.isActive ? "danger" : "primary"}
          onCancel={() => setToggling(undefined)}
          onConfirm={async () => {
            await updateSubscriptionPlan(toggling.code, { studentLimit: toggling.studentLimit, monthlyPrice: toggling.monthlyPrice, version: toggling.version, isActive: !toggling.isActive });
            await saved(toggling.isActive ? `Đã ngừng bán gói ${toggling.name}.` : `Gói ${toggling.name} được bán lại.`);
          }}
        >
          {toggling.isActive
            ? "Không chọn mới được gói này nữa. Trung tâm đang dùng vẫn giữ gói và gia hạn bình thường."
            : "Gói xuất hiện lại khi ghi thu và đổi gói."}
        </ConfirmDialog>
      ) : null}
    </div>
  );
}

function PlanForm({ plan, onSaved }: { plan?: SubscriptionPlan; onSaved: (plan: SubscriptionPlan) => void }) {
  const isFree = plan?.code === "FREE";
  const [code, setCode] = useState("");
  const [name, setName] = useState(plan?.name ?? "");
  const [price, setPrice] = useState(plan?.monthlyPrice ?? "");
  const [limit, setLimit] = useState(plan?.studentLimit == null ? "" : String(plan.studentLimit));
  const [validation, setValidation] = useState("");
  const [error, setError] = useState<unknown>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setValidation("");
    setError(undefined);
    if (!plan && !/^[A-Z][A-Z_]{1,29}$/.test(code)) {
      setValidation("Mã gói gồm 2–30 chữ in hoa không dấu, có thể dùng dấu gạch dưới.");
      return;
    }
    if (!isIntegerVndAmount(price) || (!plan && /^0+$/.test(price.trim()))) {
      setValidation("Giá phải là số nguyên đồng lớn hơn 0, không dấu chấm phẩy.");
      return;
    }
    if (limit.trim() && !/^[1-9]\d*$/.test(limit.trim())) {
      setValidation("Hạn mức phải là số nguyên lớn hơn 0, hoặc để trống nếu không giới hạn.");
      return;
    }
    const studentLimit = limit.trim() ? Number(limit.trim()) : null;
    setIsSubmitting(true);
    try {
      onSaved(plan
        ? await updateSubscriptionPlan(plan.code, { name: name.trim(), studentLimit, monthlyPrice: price.trim(), version: plan.version })
        : await createSubscriptionPlan({ code, name: name.trim(), studentLimit, monthlyPrice: price.trim() }));
    } catch (failure) {
      setError(failure);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3">
      {plan ? null : (
        <div>
          <label htmlFor="plan-code" className="mb-1 block text-sm font-semibold">Mã gói (không đổi được sau khi tạo)</label>
          <Input id="plan-code" required maxLength={30} placeholder="VD: CENTER_PLUS" value={code} onChange={(event) => setCode(event.target.value.toUpperCase())} disabled={isSubmitting} />
        </div>
      )}
      <div>
        <label htmlFor="plan-name" className="mb-1 block text-sm font-semibold">Tên gói</label>
        <Input id="plan-name" required maxLength={100} value={name} onChange={(event) => setName(event.target.value)} disabled={isSubmitting} />
      </div>
      <div>
        <label htmlFor="plan-price" className="mb-1 block text-sm font-semibold">Giá mỗi tháng (đồng)</label>
        <Input id="plan-price" inputMode="numeric" required value={price} onChange={(event) => setPrice(event.target.value)} disabled={isSubmitting || isFree} />
        {price && isIntegerVndAmount(price) ? <p className="mt-1 text-xs text-muted">{formatVndAmount(price)}</p> : null}
      </div>
      <div>
        <label htmlFor="plan-limit" className="mb-1 block text-sm font-semibold">Hạn mức học viên</label>
        <Input id="plan-limit" inputMode="numeric" placeholder="Không giới hạn" value={limit} onChange={(event) => setLimit(event.target.value)} disabled={isSubmitting} />
      </div>
      {plan ? (
        <Alert tone="warning">Hạn mức mới áp dụng ngay cho mọi trung tâm đang dùng gói này. Hạ thấp không xóa học viên đã có, chỉ chặn thêm mới. Giá mới chỉ dùng cho các lần ghi thu sau.</Alert>
      ) : null}
      {validation ? <Alert tone="danger">{validation}</Alert> : null}
      {error ? <ErrorNotice error={error} /> : null}
      <div><Button type="submit" disabled={isSubmitting}>{isSubmitting ? "Đang lưu…" : "Lưu gói"}</Button></div>
    </form>
  );
}
