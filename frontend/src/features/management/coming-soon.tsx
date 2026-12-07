import { Card } from "@/components/ui/card";

export function ComingSoon({ title }: { title: string }) {
  return (
    <div className="mx-auto max-w-4xl">
      <p className="text-sm font-bold uppercase tracking-widest text-amber-700">Sắp có</p>
      <h1 className="mt-2 text-3xl font-black tracking-tight">{title}</h1>
      <Card className="mt-8 p-8 text-slate-600">Chức năng này chưa thuộc TASK-013 và chưa có dữ liệu giả hay nghiệp vụ tự suy diễn.</Card>
    </div>
  );
}
