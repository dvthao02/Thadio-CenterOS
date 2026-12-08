import Link from "next/link";

import { Card } from "@/components/ui/card";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";

export default function PlatformHomePage() {
  return (
    <div>
      <PageHeader title="Vận hành ClassOS" meta="Vòng đời tổ chức và trạng thái provisioning" />
      <Card className="max-w-lg">
        <div className="ui-list">
          <Link href="/platform/tenants">
            <Icon name="building" />
            <span>
              <strong className="font-medium">Tổ chức</strong>
              <small>Xem danh sách, trạng thái và chi tiết tạo schema.</small>
            </span>
          </Link>
        </div>
      </Card>
    </div>
  );
}
