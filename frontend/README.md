# CollabSync frontend

React 18 + TypeScript + Vite + Tailwind CSS. Server state is managed with TanStack Query; live
updates arrive over a WebSocket from the realtime gateway. See the [root README](../README.md).

```bash
npm install
npm run dev      # http://localhost:5173 (proxies /api -> :8080 and /ws -> :8081)
npm test         # Vitest + Testing Library
npm run lint
npm run build
```
