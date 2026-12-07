import type { ReactNode } from "react";

import { cn } from "@/lib/utils";

export function Alert({
  children,
  tone = "info",
  className,
}: {
  children: ReactNode;
  tone?: "info" | "danger" | "success";
  className?: string;
}) {
  const tones = {
    info: "border-cyan-200 bg-cyan-50 text-cyan-950",
    danger: "border-red-200 bg-red-50 text-red-950",
    success: "border-emerald-200 bg-emerald-50 text-emerald-950",
  };
  return (
    <div className={cn("rounded-xl border px-4 py-3 text-sm", tones[tone], className)} role={tone === "danger" ? "alert" : "status"}>
      {children}
    </div>
  );
}
