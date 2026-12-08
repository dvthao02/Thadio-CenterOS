import Link from "next/link";
import type { ReactNode } from "react";

/** Thanh tiêu đề của màn: vị trí bên trái, hành động bên phải (giống thanh trang của iOrder CMS). */
export function PageHeader({
  title,
  meta,
  back,
  actions,
}: {
  title: ReactNode;
  meta?: ReactNode;
  back?: { href: string; label: string };
  actions?: ReactNode;
}) {
  return (
    <div className="ui-pagebar">
      <div className="ui-pagebar__title">
        {back ? <Link href={back.href} className="ui-pagebar__back">{back.label}</Link> : null}
        <h1>{title}</h1>
        {meta ? <span className="ui-pagebar__meta">{meta}</span> : null}
      </div>
      {actions ? <div className="ui-pagebar__actions">{actions}</div> : null}
    </div>
  );
}
