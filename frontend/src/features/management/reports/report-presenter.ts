const DAY_MS = 24 * 60 * 60 * 1000;

function parseDate(value: string): number | undefined {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) return undefined;
  const timestamp = Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  const date = new Date(timestamp);
  if (date.getUTCFullYear() !== Number(match[1]) || date.getUTCMonth() !== Number(match[2]) - 1 || date.getUTCDate() !== Number(match[3])) return undefined;
  return timestamp;
}

export function validateReportDateRange(from: string, to: string): string | undefined {
  const fromTimestamp = parseDate(from);
  const toTimestamp = parseDate(to);
  if (fromTimestamp === undefined || toTimestamp === undefined) return "Hãy chọn đầy đủ ngày bắt đầu và ngày kết thúc.";
  if (fromTimestamp > toTimestamp) return "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.";
  const inclusiveDays = Math.floor((toTimestamp - fromTimestamp) / DAY_MS) + 1;
  if (inclusiveDays > 366) return "Khoảng báo cáo tối đa là 366 ngày.";
  return undefined;
}

export function formatReportMonth(value: string): string {
  const match = /^(\d{4})-(\d{2})$/.exec(value);
  return match ? `Tháng ${Number(match[2])}/${match[1]}` : value;
}
