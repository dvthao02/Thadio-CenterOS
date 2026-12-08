import { apiRequest } from "@/lib/api-client";
import type { Announcement, AnnouncementNotice, PublishAnnouncementRequest } from "@/types/announcement";
import type { PageResponse } from "@/types/api";

export function listAnnouncements(page = 0, size = 20): Promise<PageResponse<Announcement>> {
  return apiRequest(`/api/v1/platform/announcements?page=${page}&size=${size}`);
}

export function publishAnnouncement(request: PublishAnnouncementRequest): Promise<Announcement> {
  return apiRequest("/api/v1/platform/announcements", { method: "POST", body: request });
}

export function stopAnnouncement(id: string): Promise<Announcement> {
  return apiRequest(`/api/v1/platform/announcements/${encodeURIComponent(id)}/stop`, { method: "POST", body: {} });
}

export function getTenantAnnouncements(tenantId: string): Promise<AnnouncementNotice[]> {
  return apiRequest(`/api/v1/tenants/${encodeURIComponent(tenantId)}/announcements`);
}
