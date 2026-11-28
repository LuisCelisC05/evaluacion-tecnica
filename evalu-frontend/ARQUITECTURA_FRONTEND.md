# Arquitectura del frontend (Angular modular por funcionalidad)

Documento de contexto para quien implemente el código. El esqueleto ya está creado y compila: **no reorganizar la estructura ni reinstalar Tailwind, solo agregar funcionalidades dentro de `modules/`.**

## Stack ya configurado

- Angular 20, componentes standalone, TypeScript estricto (`strict`, `strictTemplates`).
- Tailwind CSS v4 ya instalado y activo:
  - Paquetes: `tailwindcss`, `@tailwindcss/postcss`, `postcss`.
  - `.postcssrc.json` con el plugin `@tailwindcss/postcss`.
  - `src/tailwind.css` contiene `@import "tailwindcss";` y está registrado en `angular.json` (build y test). Usar clases de utilidad directamente en las plantillas. No hace falta `tailwind.config.js`.
- `HttpClient` registrado con un interceptor de errores (`app.config.ts`).
- Estilos de componente: SCSS por defecto del CLI, pero se prefiere Tailwind en la plantilla.
- Comandos: `npm start` (http://localhost:4200), `npm run build`, `npm test`.

## Estructura

```text
src/app/
├── app.ts / app.html / app.config.ts / app.routes.ts   # Raíz: <router-outlet />, providers, rutas lazy
├── core/                                # Singletons globales. Sin componentes de UI
│   ├── config/api.config.ts             # Token API_BASE_URL (http://localhost:8080/api/v1)
│   ├── interceptors/http-error.interceptor.ts   # Normaliza errores a ApiError
│   ├── guards/                          # Guards de ruta
│   └── services/                        # Servicios globales (providedIn: 'root')
├── shared/                              # Reutilizable y SIN lógica de negocio
│   ├── components/
│   ├── pipes/
│   └── directives/
└── modules/
    └── <feature>/                       # Una carpeta por funcionalidad
        ├── <feature>.routes.ts          # Rutas hijas de la feature
        ├── pages/<nombre>-page/         # Componentes enrutables (contenedores)
        ├── components/                  # Componentes de UI propios de la feature
        ├── services/                    # Servicios HTTP de la feature
        └── models/                      # Interfaces/tipos de la feature
```

`modules/home/` es un placeholder para mostrar el patrón. Reemplazarlo o eliminarlo (y su ruta en `app.routes.ts`) al crear la primera feature real.

## Reglas

1. **Lazy loading por feature**: cada feature se registra en `app.routes.ts` con `loadChildren: () => import('./modules/<feature>/<feature>.routes').then(m => m.<FEATURE>_ROUTES)`. Las páginas dentro de la feature usan `loadComponent`.
2. **Standalone con imports directos**: sin NgModules. Cada componente declara en `imports: [...]` lo que usa.
3. **Servicios HTTP separados de la UI**: los componentes nunca inyectan `HttpClient`. Solo llaman a servicios de `modules/<feature>/services/`.
4. **Tipado estricto**: sin `any`. Cada request/response tiene su interfaz en `models/`. Los métodos HTTP se tipan (`http.get<Item[]>(...)`).
5. **Dependencias entre capas**: `modules` puede importar de `core` y `shared`. `shared` no importa de `modules`. `core` no importa de `modules` ni de `shared`. Una feature no importa de otra feature.
6. **`shared/` sin negocio**: solo componentes, pipes y directivas genéricos (botón, tabla, modal, spinner, etc.).
7. **URL de la API**: inyectar `API_BASE_URL`; no escribir URLs en los servicios.
8. **Errores**: el interceptor entrega un `ApiError { timestamp, status, error, errors: string[] }`, el mismo formato que devuelve el backend. Los componentes muestran `errors`.
9. **Estado y plantillas**: preferir `signal`, `inject()`, `ChangeDetectionStrategy.OnPush` y control de flujo `@if` / `@for` (con `track`). Formularios con `ReactiveFormsModule` y validaciones que espejen las del backend.
10. **Estilos**: clases Tailwind en la plantilla; evitar CSS propio salvo necesidad.

## Convenciones de nombres (Angular 20: sin sufijo `.component`)

| Elemento | Archivo | Clase |
|---|---|---|
| Página | `pages/item-list-page/item-list-page.ts` | `ItemListPage` |
| Componente | `components/item-form/item-form.ts` | `ItemForm` |
| Servicio | `services/item.service.ts` | `ItemService` |
| Modelo | `models/item.model.ts` | `Item`, `CreateItemRequest` |
| Rutas | `item.routes.ts` | `ITEM_ROUTES` |
| Guard | `core/guards/auth.guard.ts` | `authGuard` |

Selector de componentes: prefijo `app-`.

## Receta para agregar una feature

Ejemplo ilustrativo con `item`; sustituir por la feature real.

1. Crear `modules/item/{pages,components,services,models}` y `item.routes.ts`.
2. `models/item.model.ts`: interfaces que espejan los DTO del backend.
3. `services/item.service.ts`:
   ```ts
   @Injectable({ providedIn: 'root' })
   export class ItemService {
     private readonly http = inject(HttpClient);
     private readonly baseUrl = `${inject(API_BASE_URL)}/items`;

     list(): Observable<Item[]> {
       return this.http.get<Item[]>(this.baseUrl);
     }
   }
   ```
4. Páginas y componentes standalone usando el servicio.
5. Registrar la ruta lazy en `app.routes.ts` (antes del comodín `**`).
6. Prueba mínima por servicio con `provideHttpClientTesting` y por componente con `TestBed`.

## Verificación

`npm run build` debe terminar sin errores. `npm test` (Karma + Jasmine) requiere Chrome instalado.
