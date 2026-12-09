/** Vẽ ảnh cùng origin (SVG mã QR) thành PNG rồi chép vào bộ nhớ tạm để dán vào Zalo. Ném lỗi khi trình duyệt không hỗ trợ. */
export async function copyImageAsPng(url: string, size = 600): Promise<void> {
  const png = new Promise<Blob>((resolve, reject) => {
    const image = new Image();
    image.onload = () => {
      const canvas = document.createElement("canvas");
      canvas.width = size;
      canvas.height = size;
      const context = canvas.getContext("2d");
      if (!context) { reject(new Error("canvas")); return; }
      context.fillStyle = "#ffffff";
      context.fillRect(0, 0, size, size);
      context.drawImage(image, 0, 0, size, size);
      canvas.toBlob((blob) => { if (blob) resolve(blob); else reject(new Error("png")); }, "image/png");
    };
    image.onerror = () => reject(new Error("image"));
    image.src = url;
  });
  // Đưa Promise thẳng vào ClipboardItem để vẫn tính là do người dùng bấm.
  await navigator.clipboard.write([new ClipboardItem({ "image/png": png })]);
}
