import { Dialog } from "@/components/ui/dialog";

import { TenantDetailView } from "./tenant-detail-view";
import type { TenantTab } from "./tenant-tabs";

/** Hồ sơ trung tâm trượt ra trên danh sách đang xem. */
export function TenantDrawer({ tenant, tab, onClose }: { tenant: { id: string; name: string }; tab?: TenantTab; onClose: () => void }) {
  return (
    <Dialog size="wide" title={tenant.name} fullHref={`/platform/tenants/${tenant.id}${tab ? `?tab=${tab}` : ""}`} onClose={onClose}>
      <TenantDetailView id={tenant.id} initialTab={tab} />
    </Dialog>
  );
}
