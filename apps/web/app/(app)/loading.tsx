import { QueryState } from '@/components/ui/query-state';

export default function AppLoading() {
  return (
    <div className="page-stack">
      <section className="panel">
        <QueryState isLoading empty={null}>{null}</QueryState>
      </section>
    </div>
  );
}
