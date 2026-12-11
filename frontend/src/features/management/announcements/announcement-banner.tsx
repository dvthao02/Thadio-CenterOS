"use client";

import { useEffect, useState } from "react";

import { Alert } from "@/components/ui/alert";
import { IconButton } from "@/components/ui/button";
import { getSelectedTenantId } from "@/lib/selected-organization";
import { getTenantAnnouncements } from "@/services/announcement-service";
import type { AnnouncementNotice } from "@/types/announcement";

const DISMISSED_KEY = "classos.dismissedAnnouncements";

/** Chỉ là sở thích hiển thị trên máy này, không phải dữ liệu nghiệp vụ. */
function readDismissed(): string[] {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(DISMISSED_KEY) ?? "[]");
    return Array.isArray(value) ? value.filter((item): item is string => typeof item === "string") : [];
  } catch {
    return [];
  }
}

/** Thông báo của ClassOS cho trung tâm đang chọn. Tải lỗi thì bỏ qua: không được cản việc điểm danh, thu tiền. */
export function AnnouncementBanner() {
  const [notices, setNotices] = useState<AnnouncementNotice[]>([]);

  useEffect(() => {
    let mounted = true;
    const tenantId = getSelectedTenantId();
    if (!tenantId) return;
    getTenantAnnouncements(tenantId)
      .then((items) => {
        if (!mounted) return;
        const dismissed = readDismissed();
        setNotices(items.filter((item) => !dismissed.includes(item.id)));
      })
      // Lỗi máy chủ đã được ghi ở Developer Console; ở đây chỉ là phần phụ.
      .catch(() => undefined);
    return () => { mounted = false; };
  }, []);

  function dismiss(id: string) {
    localStorage.setItem(DISMISSED_KEY, JSON.stringify([...readDismissed(), id].slice(-50)));
    setNotices((current) => current.filter((item) => item.id !== id));
  }

  const notice = notices[0];
  if (!notice) return null;

  return (
    <Alert tone={notice.level === "WARNING" ? "warning" : "info"}>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <strong>{notice.title}</strong>
          <p className="whitespace-pre-line">{notice.body}</p>
          {notices.length > 1 ? <p className="mt-1 text-xs">Còn {notices.length - 1} thông báo khác.</p> : null}
          </div>
        <IconButton icon="close" label={`Đã hiểu: ${notice.title}`} onClick={() => dismiss(notice.id)} />
      </div>
    </Alert>
  );
}
