import type { Metadata } from "next";
import Link from "next/link";

import { Card } from "@/components/ui/card";
import { Icon } from "@/components/ui/icon";
import { PageHeader } from "@/components/ui/page-header";

export const metadata: Metadata = { title: "Dashboard" };

export default function PlatformHomePage() {
  return (
    <div>
      <PageHeader title="Dashboard" meta="Vận hành ClassOS" />
      <Card className="max-w-lg">
        <div className="ui-list">
          <Link href="/platform/tenants">
            <Icon name="building" />
            <span>
              <strong className="font-medium">Trung tâm</strong>
              <small>Danh sách, trạng thái, gói và tạo mới.</small>
            </span>
          </Link>
          <Link href="/platform/plans">
            <Icon name="box" />
            <span>
              <strong className="font-medium">Gói dịch vụ</strong>
              <small>Giá tham khảo và giới hạn học viên.</small>
            </span>
          </Link>
          <Link href="/platform/subscriptions">
            <Icon name="wallet" />
            <span>
              <strong className="font-medium">Đăng ký gói</strong>
              <small>Trung tâm nào sắp hoặc đã hết hạn.</small>
            </span>
          </Link>
          <Link href="/platform/accounts">
            <Icon name="users" />
            <span>
              <strong className="font-medium">Tài khoản</strong>
              <small>Tìm, khóa, mở và hỗ trợ đăng nhập.</small>
            </span>
          </Link>
          <Link href="/platform/audit">
            <Icon name="log" />
            <span>
              <strong className="font-medium">Audit Logs</strong>
              <small>Ai đã làm gì, và lịch sử đăng nhập.</small>
            </span>
          </Link>
        </div>
      </Card>
    </div>
  );
}
