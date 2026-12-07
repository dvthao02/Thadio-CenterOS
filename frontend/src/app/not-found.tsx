import { PortalNotFound } from "@/components/portal-not-found";

export default function NotFound() {
  return (
    <main className="grid min-h-screen place-items-center p-6">
      <PortalNotFound homeHref="/" />
    </main>
  );
}
