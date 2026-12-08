import type { Metadata } from "next";

import { ErrorDetail } from "@/features/platform/error-detail";

export const metadata: Metadata = { title: "Chi tiết lỗi" };

export default async function ErrorEventPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <ErrorDetail key={id} id={id} />;
}
