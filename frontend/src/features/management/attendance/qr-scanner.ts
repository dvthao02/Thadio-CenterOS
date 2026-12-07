export interface BarcodeDetection {
  rawValue: string;
}

export interface BarcodeDetectorLike {
  detect(source: unknown): Promise<BarcodeDetection[]>;
}

type BarcodeDetectorConstructor = new (options?: { formats?: string[] }) => BarcodeDetectorLike;

export function createBarcodeDetector(scope: typeof globalThis = globalThis): BarcodeDetectorLike | null {
  const constructor = (scope as typeof globalThis & { BarcodeDetector?: BarcodeDetectorConstructor }).BarcodeDetector;
  return constructor ? new constructor({ formats: ["qr_code"] }) : null;
}

export function createScanDeduplicator(windowMs = 3_000, now: () => number = Date.now) {
  let lastValue = "";
  let lastAt = Number.NEGATIVE_INFINITY;
  return (value: string): boolean => {
    const currentAt = now();
    if (value === lastValue && currentAt - lastAt < windowMs) return false;
    lastValue = value;
    lastAt = currentAt;
    return true;
  };
}
