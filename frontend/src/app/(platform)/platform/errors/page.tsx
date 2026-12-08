import type { Metadata } from "next";

import { ErrorList } from "@/features/platform/error-list";

export const metadata: Metadata = { title: "Developer Console" };

export default function ErrorsPage() {
  return <ErrorList />;
}
