import { notFound } from "next/navigation";

import { ComingSoon } from "@/features/management/coming-soon";

const sections: Record<string, string> = {
  students: "Học viên",
  classes: "Lớp",
  attendance: "Điểm danh",
  tuition: "Học phí",
};

export default async function ManagementSectionPage({ params }: { params: Promise<{ section: string }> }) {
  const { section } = await params;
  const title = sections[section];
  if (!title) notFound();
  return <ComingSoon title={title} />;
}
