import type { ReactNode } from "react";

import { cn } from "@/lib/utils";

export function Alert({
  children,
  tone = "info",
  className,
}: {
  children: ReactNode;
  tone?: "info" | "danger" | "success" | "warning";
  className?: string;
}) {
  return (
    <div className={cn("ui-notice", `ui-notice--${tone}`, className)} role={tone === "danger" ? "alert" : "status"}>
      {children}
    </div>
  );
}
