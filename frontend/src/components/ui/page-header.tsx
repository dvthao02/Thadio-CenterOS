import Link from "next/link";
import type { ReactNode } from "react";

/** Thanh tiêu đề của màn: vị trí bên trái, hành động bên phải (giống thanh trang của iOrder CMS). */
export function PageHeader({
  title,
  meta,
  back,
  actions,
  sticky = false,
}: {
  title: ReactNode;
  meta?: ReactNode;
  back?: { href: string; label: string };
  actions?: ReactNode;
  /** Chỉ dùng cho màn dài cần giữ hành động khi cuộn. Mặc định là tiêu đề nội dung gọn. */
  sticky?: boolean;
}) {
  return (
    <div className={`ui-pagebar${sticky ? " ui-pagebar--sticky" : ""}`}>
      <div className="ui-pagebar__title">
        {back ? <Link href={back.href} className="ui-pagebar__back">{back.label}</Link> : null}
        <h1>{title}</h1>
        {meta ? <span className="ui-pagebar__meta">{meta}</span> : null}
      </div>
      {actions ? <div className="ui-pagebar__actions">{actions}</div> : null}
    </div>
  );
}
