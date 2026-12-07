# ClassOS Frontend

Một ứng dụng Next.js App Router cho ba vùng `platform`, `management` và `learning`. Next.js proxy `/api/*` tới Spring Boot để cookie phiên và CSRF hoạt động cùng origin; frontend không lưu token đăng nhập trong `localStorage`.

## Phiên bản đã khóa

Các dependency dùng phiên bản chính xác, không dùng range hay tag `latest`:

- pnpm `10.28.2`: khóa bằng trường `packageManager`; dùng bản ổn định tương thích Node 24 và lockfile v9.
- Next.js `16.5.0`, React/React DOM `19.3.1`: Next.js 16 yêu cầu Node `>=20.9`; dự án nâng baseline lên Node `>=22.12` để đồng thời đáp ứng Vitest 5. App Router, TypeScript và ESLint là đường cấu hình chính thức của Next.js 16.
- TypeScript `6.0.3`: bản ổn định cao nhất còn nằm trong peer range `<6.1.0` của `eslint-config-next@16.5.0`; không chọn TypeScript 7 chỉ vì tag mới nhất.
- Tailwind CSS và `@tailwindcss/postcss` `4.3.5`: dùng cấu hình PostCSS và `@import "tailwindcss"` theo hướng dẫn Next.js/Tailwind hiện hành.
- Vitest `5.1.2`, Vite `8.4.1`, jsdom `31.0.1` và Testing Library: phù hợp Node 24 đang có trong môi trường dự án; chỉ phục vụ unit/component test, không thêm framework E2E ở task shell.
- Không thêm thư viện icon, state manager, form manager hay HTTP client. Component UI nhỏ theo cấu trúc shadcn/ui được lưu trong source và dùng phần tử HTML gốc để giảm dependency.

Nguồn đối chiếu ngày 2026-12-06: [Next.js installation](https://nextjs.org/docs/app/getting-started/installation), [Next.js 16 upgrade](https://nextjs.org/docs/app/guides/upgrading/version-16), [Tailwind với Next.js](https://tailwindcss.com/docs/installation/framework-guides/nextjs), [Vitest migration](https://vitest.dev/guide/migration/).

## Chạy local

```powershell
Copy-Item .env.example .env.local
pnpm install --frozen-lockfile
pnpm dev
```

Backend mặc định ở `http://localhost:8080`. Khi chạy local qua HTTP, backend cần `CLASSOS_SECURITY_COOKIE_SECURE=false`; production phải bật Secure cookie qua HTTPS.

## Kiểm tra

```powershell
pnpm lint
pnpm typecheck
pnpm test
pnpm build
```
