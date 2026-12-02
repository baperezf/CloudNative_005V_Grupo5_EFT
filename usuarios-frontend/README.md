# React + Vite

This template provides a minimal setup to get React working in Vite with HMR and some Oxlint rules.

## Desarrollo local

Ejecuta `npm.cmd run dev:clean` en Windows para iniciar Vite tras eliminar locks
de desarrollo cuyo proceso ya no existe. Para ejecutar las comprobaciones:
`npm.cmd test`, `npm.cmd run lint` y `npm.cmd run build`.

## Microsoft Entra ID

Registra `http://localhost:5173` y `http://localhost:5173/auth-popup.html` como
Redirect URIs de tipo SPA. Copia `.env.example` a `.env.local` y configura
`VITE_API_SCOPE` con el nombre exacto de un scope delegado expuesto por la API.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the Oxlint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and Oxlint's TypeScript related rules in your project.
