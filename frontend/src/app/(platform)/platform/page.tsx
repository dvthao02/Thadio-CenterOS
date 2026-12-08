import type { Metadata } from "next";

import { Dashboard } from "@/features/platform/dashboard";

export const metadata: Metadata = { title: "Dashboard" };

export default function PlatformHomePage() { return <Dashboard />; }
