import type { Metadata } from "next";

import { PlanList } from "@/features/platform/plan-list";

export const metadata: Metadata = { title: "Gói dịch vụ" };

export default function PlansPage() { return <PlanList />; }
