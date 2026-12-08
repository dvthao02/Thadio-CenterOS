export type AnnouncementAudience = "STAFF" | "MANAGERS";
export type AnnouncementLevel = "INFO" | "WARNING";

export interface Announcement {
  id: string;
  /** null = mọi trung tâm. */
  tenantId: string | null;
  tenantName: string | null;
  audience: AnnouncementAudience;
  level: AnnouncementLevel;
  title: string;
  body: string;
  startsOn: string;
  endsOn: string;
  state: "SCHEDULED" | "ACTIVE" | "ENDED" | "STOPPED";
  createdByName: string | null;
  createdAt: string;
}

export interface PublishAnnouncementRequest {
  tenantId: string | null;
  audience: AnnouncementAudience;
  level: AnnouncementLevel;
  title: string;
  body: string;
  startsOn?: string;
  endsOn: string;
}

/** Thứ nhân sự của trung tâm nhận được. */
export interface AnnouncementNotice {
  id: string;
  level: AnnouncementLevel;
  title: string;
  body: string;
  endsOn: string;
}
