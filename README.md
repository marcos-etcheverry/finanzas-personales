💰 Finanzas Personales (Multiplataforma)

Sistema de gestión financiera personal soberano, privado y multiplataforma. Diseñado bajo la metodología Simple → Funcional → Probado → Documentado → Extensible, permitiendo el registro ágil de movimientos sin conexión, gestión avanzada de tarjetas de crédito con cuotas, manejo multimoneda, sincronización con la PC en red local y análisis tanto desde la app móvil como desde la Web Local.

🏗️ Arquitectura del Sistema

  ┌──────────────────────────────────────────────────────────┐
  │                 MODO CALLE (OFFLINE)                     │
  │  [ App Android (Kotlin / Jetpack Compose) ]              │
  │        │                                                 │
  │        ▼                                                 │
  │  [ SQLite Local (Room) ]  <-- Guarda movimientos y colas  │
  └────────────────────────┬─────────────────────────────────┘
                           │
                           │  LLEGÁS A CASA (Wi-Fi Local)
                           │  Sincronización a Demanda (HTTP REST)
                           ▼
  ┌──────────────────────────────────────────────────────────┐
  │                 PC LOCAL (EN CASA)                       │
  │  [ Backend API (Node.js / TS) ] ◄── (HTTP Fetch) ───┐    │
  │        │                                            │    │
  │        ▼                                            │    │
  │  [ SQLite Central (finanzas.db) ]           [ Web Local ]│
  └──────────────────────────────────────────────────────────┘


🚀 Stack Tecnológico

Backend: Node.js + TypeScript + better-sqlite3 (API REST HTTP nativa modular).

Base de Datos Central: SQLite (finanzas.db en la PC, tablas normalizadas para cuentas, saldos, categorías, movimientos, transferencias, tarjetas de crédito, cuotas y configuración).

Web Local: HTML5, CSS3, JavaScript Nativo (ES6 / Fetch API con vistas SPA dinámicas).

App Android: Kotlin + Jetpack Compose + Material 3 + Room + Retrofit + Gson.

Red Local: Sincronización HTTP directa sobre la red Wi-Fi doméstica con cola de pendientes offline.

📌 Estado Actual del Proyecto (Funcionalidades Clave)

Esquema de Base de Datos y Módulos Backend: Enrutadores desacoplados para cuentas, movimientos, transferencias, tarjetas de crédito y configuraciones.

App Android en Jetpack Compose:

Dashboard y Modo Privacidad: Resumen de patrimonio, ingresos y egresos por período y moneda con ocultamiento rápido de montos.

Explorador de Movimientos (MovementsOverviewScreen): Pestañas para Gastos, Ingresos, Transferencias y Todo (feed consolidado agrupado por fecha con Hoy, Ayer y fechas completas, gráfico donut por categoría en vistas por tipo y signos - / + para salidas y entradas de transferencias).

Auditoría de Cuentas y Categorías: Detalle filtrado por cuenta o categoría (incluyendo subcategorías), agrupado por día, con edición, eliminación y deduplicación defensiva de registros.

Carga Offline-First: Registro de gastos, ingresos, compras en cuotas y transferencias (incluyendo bimonetarias) en Room con cola de sincronización pendiente.

Motor de Tarjetas de Crédito y Cuotas:

Soporte de cuentas de tipo credit_card con día de cierre y vencimiento.

Generación y proyección de cuotas mensuales y control de cuotas pagadas/pendientes.

Interfaz Web Local y Cotizaciones:

Formulario unificado para Gastos, Ingresos y Transferencias, selección de cuotas y transferencias multimoneda (ej. ARS ↔ USD).

Configuración y uso de cotizaciones en el cálculo de transferencias.

🛠️ Guía de Ejecución

1. Levantar el Backend (PC)

Desde la carpeta raíz o de backend:

npm start
# O alternativamente:
npx ts-node src/server.ts


2. Abrir la Web Local (PC)

Navegá desde cualquier browser a:

http://localhost:3000


3. Ejecutar la App Android (Celular Físico)

Conectá el celular a la misma red Wi-Fi que la PC.

Abrí el proyecto en Android Studio.

Compilá y ejecutá en tu dispositivo físico apuntando a la IP local de la PC.

📄 Licencia y Privacidad

Proyecto de uso personal y privado. Toda la información reside exclusivamente en tu almacenamiento local en disco.