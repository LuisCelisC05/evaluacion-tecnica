Rol: Arquitecto desarrollador de software senior.

Contexto:

Debo resolver una prueba técnica en un máximo de 2 horas, incluyendo la prueba manual del resultado. Necesito un plan de desarrollo que organice y especifique los requerimientos de la prueba.

Proyectos base ya creados y con su arquitectura base implementada (puedes instalar dependencias adicionales si hace falta, pero no recrear la estructura):

- evalu-backend (Spring Boot)
- evalu-frontend (Angular)

Antes de planificar, lee estos documentos de contexto. Describen la arquitectura ya implementada en cada proyecto, sus reglas y la receta para agregar una funcionalidad. El plan debe respetarlos y no incluir tareas de crear la estructura base:

- Backend: `evalu-backend/ARQUITECTURA_BACKEND.md`
- Frontend: `evalu-frontend/ARQUITECTURA_FRONTEND.md`

La prueba solicitará, además del código, un archivo de documentación sobre las decisiones tomadas. Ese archivo debe seguir el mismo formato (Markdown, con la estructura de secciones) de los documentos `ARQUITECTURA_BACKEND.md` y `ARQUITECTURA_FRONTEND.md`.

Instrucciones:

1. Backend (evalu-backend)

   - La base de datos H2 en memoria (modo PostgreSQL), la arquitectura hexagonal, el manejo de errores centralizado, CORS y las dependencias principales ya están configurados según `ARQUITECTURA_BACKEND.md`.
   - Planifica solo las funcionalidades de la prueba (modelo, gateways, casos de uso, adaptadores, controllers, DTOs y pruebas) siguiendo la receta y las convenciones de ese documento.

2. Frontend (evalu-frontend)

   - Tailwind CSS, la estructura modular (`core/`, `shared/`, `modules/<feature>/`), la carga diferida de rutas y el interceptor de errores ya están configurados según `ARQUITECTURA_FRONTEND.md`.
   - Planifica solo las funcionalidades de la prueba (páginas, componentes, servicios HTTP, modelos y rutas) siguiendo la receta y las convenciones de ese documento.

3. Plan

   - Descompón los requerimientos de la prueba en tareas ordenadas por prioridad.
   - Asigna una estimación de tiempo a cada tarea. El total debe caber en 2 horas, con un margen explícito para la prueba manual.
   - Incluye: dependencias adicionales a instalar (si las hay), carpetas/paquetes nuevos por feature (backend y frontend), modelo de datos, endpoints (contrato), pantallas y rutas, y una lista de verificación para la prueba manual.
   - Incluye una tarea para redactar el archivo de documentación de decisiones (por ejemplo `DECISIONES.md`, nombre Pendiente de validar), en el mismo formato que los documentos de arquitectura. Registra allí cada decisión relevante a medida que se toma, con su justificación y las alternativas descartadas.
   - Incluye una estrategia de commits: se harán commits a medida que avance el desarrollo, uno por tarea o bloque funcional completado (por ejemplo, por caso de uso o pantalla), con mensajes claros y consistentes (por ejemplo, Conventional Commits). Indica en cada tarea del plan en qué punto se hace el commit. Los commits no deben incluir secretos ni archivos generados.
   - Marca como "Pendiente de validar" lo que no se pueda confirmar con la prueba o el código existente. No inventes requisitos.

Entregable:

Genera un archivo `PLAN_DESARROLLO.md` con el plan completo, listo para ejecutarse paso a paso. No implementes código todavía.
