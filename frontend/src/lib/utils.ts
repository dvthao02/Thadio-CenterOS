export function cn(...classes: Array<string | false | null | undefined>): string {
  return classes.filter(Boolean).join(" ");
}

export function formatDateTime(value: string): string {
  return new Intl.DateTimeFormat("vi-VN", {
    dateStyle: "short",
    timeStyle: "short",
  }).format(new Date(value));
}

export function formatDate(value: string): string {
  const [year, month, day] = value.slice(0, 10).split("-");
  return year && month && day ? `${day}/${month}/${year}` : value;
}

/** API trả giờ dạng "18:00:00"; màn hình chỉ cần giờ và phút. */
export function formatTimeRange(startTime: string, endTime: string): string {
  return `${startTime.slice(0, 5)}–${endTime.slice(0, 5)}`;
}

/** Số Việt Nam lưu dạng +84… thì hiện lại dạng 0…; số khác giữ nguyên. */
export function formatPhone(value: string): string {
  return value.replace(/^\+84[ .]?/, "0");
}

export function formatVndAmount(value: string): string {
  const normalized = value.trim().replace(/\.0+$/, "");
  const match = /^(-?)(\d+)$/.exec(normalized);
  if (!match) return value;
  const digits = match[2].replace(/^0+(?=\d)/, "");
  return `${match[1]}${digits.replace(/\B(?=(\d{3})+(?!\d))/g, ".")} ₫`;
}

export function toLocalDateInput(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function isIntegerVndAmount(value: string, options: { allowNegative?: boolean } = {}): boolean {
  return (options.allowNegative ? /^-?\d+$/ : /^\d+$/).test(value.trim());
}

export function downloadBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = fileName;
  anchor.click();
  URL.revokeObjectURL(url);
}
