import { Component, PropsWithChildren } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import './app.scss';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: false,
      refetchOnWindowFocus: false,
      staleTime: 30_000,
    },
  },
});

class App extends Component<PropsWithChildren> {
  render() {
    return (
      <QueryClientProvider client={queryClient}>{this.props.children}</QueryClientProvider>
    );
  }
}

export default App;
