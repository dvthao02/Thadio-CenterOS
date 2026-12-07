import { Card } from "@/components/ui/card";

export default function ManagementHomePage() {
  return (
    <div className="mx-auto max-w-5xl">
      <p className="text-sm font-bold uppercase tracking-widest text-cyan-800">Management Portal</p>
      <h1 className="mt-2 text-3xl font-black tracking-tight">Tổng quan tổ chức</h1>
      <Card className="mt-8 p-8">
        <p className="text-lg font-bold">Nghiệp vụ đang được xây dựng</p>
        <p className="mt-2 text-slate-600">Học viên, lớp, điểm danh và học phí sẽ được mở theo các task tiếp theo.</p>
      </Card>
    </div>
  );
}
