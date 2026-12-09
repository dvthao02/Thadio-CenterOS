import Link from "next/link";
import type { ButtonHTMLAttributes, ComponentProps } from "react";

import { cn } from "@/lib/utils";

import { Icon, type IconName } from "./icon";

type ButtonVariant = "primary" | "secondary" | "danger" | "ghost";
type ButtonSize = "md" | "sm";

/** Dùng cho thẻ liên kết cần trông giống nút. */
export function buttonClass(variant: ButtonVariant = "primary", size: ButtonSize = "md", className?: string): string {
  return cn("ui-button", `ui-button--${variant}`, size === "sm" && "ui-button--sm", className);
}

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  /** Biểu tượng đứng trước chữ. */
  icon?: IconName;
}

export function Button({ className, variant = "primary", size = "md", type = "button", icon, children, ...props }: ButtonProps) {
  return (
    <button type={type} className={buttonClass(variant, size, className)} {...props}>
      {icon ? <Icon name={icon} /> : null}
      {children}
    </button>
  );
}

/** Nút chỉ có biểu tượng cho thao tác phụ. `label` là tên việc: rê chuột thấy, trình đọc màn hình đọc được. */
export function IconButton({ icon, label, variant = "ghost", size = "sm", className, ...props }: Omit<ButtonProps, "children" | "aria-label"> & { icon: IconName; label: string }) {
  return <Button variant={variant} size={size} className={cn("ui-button--icon", className)} aria-label={label} title={label} icon={icon} {...props} />;
}

export function IconLink({ icon, label, variant = "ghost", size = "sm", className, ...props }: Omit<ComponentProps<typeof Link>, "children" | "aria-label"> & { icon: IconName; label: string; variant?: ButtonVariant; size?: ButtonSize }) {
  return (
    <Link className={buttonClass(variant, size, cn("ui-button--icon", className))} aria-label={label} title={label} {...props}>
      <Icon name={icon} />
    </Link>
  );
}
