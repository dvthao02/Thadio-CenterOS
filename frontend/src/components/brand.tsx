import Link from "next/link";

export function Brand({ compact = false, inverse = false }: { compact?: boolean; inverse?: boolean }) {
  return (
    <Link href="/" className={inverse ? "ui-brand ui-brand--inverse" : "ui-brand"} aria-label="ClassOS - Trang chủ">
      <span className="ui-brand__mark" aria-hidden="true">
        C
      </span>
      {!compact ? (
        <span className="ui-brand__text">
          <strong>ClassOS</strong>
          <small>Vận hành lớp học gọn hơn</small>
        </span>
      ) : null}
    </Link>
  );
}
