import { formatVndAmount } from "@/lib/utils";

export const monthLabel = (month: string) => `${month.slice(5)}/${month.slice(0, 4)}`;

/**
 * Tiền theo tháng: cột một chuỗi, một màu (không cần chú giải). Rê chuột thấy số từng tháng; trình đọc màn hình đọc bảng ẩn.
 * `amount` là chuỗi số nguyên đồng do máy chủ tính; ở đây chỉ dùng để vẽ chiều cao.
 */
export function MonthlyBars({ label, months, emptyText }: { label: string; months: Array<{ month: string; amount: string }>; emptyText: string }) {
  const max = Math.max(...months.map((row) => Number(row.amount)), 0);
  if (max <= 0) return <p className="mt-2 text-sm text-muted">{emptyText}</p>;
  const isShort = months.length <= 6;
  const highest = months.reduce((best, row) => (Number(row.amount) > Number(best.amount) ? row : best));
  return (
    <figure className="mt-3" aria-label={label}>
      <p className="text-xs text-muted" aria-hidden="true">Cao nhất: {formatVndAmount(highest.amount)} ({monthLabel(highest.month)})</p>
      <div className="mt-1 flex h-32 items-end gap-0.5 border-b border-line" aria-hidden="true">
        {months.map((row) => (
          <div key={row.month} className="flex h-full flex-1 items-end justify-center" title={`${monthLabel(row.month)}: ${formatVndAmount(row.amount)}`}>
            <div className="w-full max-w-8 rounded-t bg-primary" style={{ height: Number(row.amount) > 0 ? `max(2px, ${(Number(row.amount) / max) * 100}%)` : 0 }} />
          </div>
        ))}
      </div>
      <div className={`mt-1 flex text-xs text-muted ${isShort ? "" : "justify-between"}`} aria-hidden="true">
        {(isShort ? months : [months[0], months[months.length - 1]]).map((row) => (
          <span key={row.month} className={isShort ? "flex-1 text-center" : undefined}>{isShort ? row.month.slice(5) : monthLabel(row.month)}</span>
        ))}
      </div>
      <table className="sr-only">
        <tbody>
          {months.map((row) => <tr key={row.month}><th scope="row">{monthLabel(row.month)}</th><td>{formatVndAmount(row.amount)}</td></tr>)}
        </tbody>
      </table>
    </figure>
  );
}
