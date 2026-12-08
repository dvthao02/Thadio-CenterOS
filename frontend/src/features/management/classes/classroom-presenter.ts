import type { BadgeTone } from "@/components/ui/badge";
import type { ClassroomStatus } from "@/types/management";

export const CLASSROOM_STATUS_LABELS: Record<ClassroomStatus, string> = { DRAFT: "Bản nháp", ACTIVE: "Đang học", COMPLETED: "Đã kết thúc", ARCHIVED: "Đã lưu trữ" };
export const CLASSROOM_STATUS_TONES: Record<ClassroomStatus, BadgeTone> = { DRAFT: "warning", ACTIVE: "success", COMPLETED: "info", ARCHIVED: "neutral" };
