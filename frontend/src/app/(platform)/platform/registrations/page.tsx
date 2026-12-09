import type { Metadata } from "next";

import { RegistrationList } from "@/features/platform/registration-list";

export const metadata: Metadata = { title: "Đăng ký chờ duyệt" };

export default function RegistrationsPage() {
  return <RegistrationList />;
}
