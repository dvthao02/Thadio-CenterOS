import { AttendanceScreen } from "@/features/management/attendance/attendance-screen";

export default async function AttendancePage({ params }: { params: Promise<{ id: string; sessionId: string }> }) {
  const { id, sessionId } = await params;
  return <AttendanceScreen classId={id} sessionId={sessionId} />;
}
