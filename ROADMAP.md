# Samaruc Code - Roadmap

## 🚀 Estado Actual: Completado e Implementado
- [x] **Navegación y Diagnósticos**:
  - [x] Doble clic en un error de la consola para saltar a la línea en el editor (`CompilationDiagnosticParserService`).
  - [x] Breadcrumb de símbolos (`SymbolBreadcrumbService`).
  - [x] "Go to definition" básico para funciones C y prototipos.
- [x] **Edición y Productividad (Estilo IDE Profesional)**:
  - [x] Plegado de bloques (`{ }` y regiones ASM) (`CodeFoldingService`).
  - [x] Autocompletado inteligente (`Ctrl+Space`) con Intellisense Contextual por SDK (GBDK, Conio, C estándar).
  - [x] Minimapa interactivo (Minimap) lateral con navegación rápida por clic y arrastre.
  - [x] Historial Local (Local History) automático por archivo con snapshots temporales y visor/restaurador de versiones (`LocalHistoryService`).
  - [x] Atajo de comentar/descomentar (`Ctrl+/`) adaptado por lenguaje (`//` para C, `;` para ASM).
  - [x] Multi-cursor y Selección de Columnas (`MultiCursorManager`) para edición simultánea en bloque (`Ctrl+Alt+Up/Down`).
  - [x] Formateador Automático de Código (`CodeFormatterService`) para indentación y embellecimiento (`Ctrl+Alt+L`).
  - [x] Estructura de Archivo / Outline View (`StructureViewService`) para análisis jerárquico de funciones, variables, macros y estructuras.
  - [x] Plantillas de código y proyectos nuevos (`FileTemplateService` para Game Boy, ZX Spectrum, Amstrad CPC, Atari, Commodore 64, Sega Master System, C genérico y ASM).
  - [x] Vista dividida para comparar archivos (Split View).
  - [x] Búsqueda y reemplazo avanzado en archivos y proyectos enteros.
- [x] **Plataformas y Emulación Retro**:
  - [x] Game Boy (GBDK-2020): editores de tiles, sprites multi-tamaño, generador de audio SFX, reproductor y tracker musical (`GameBoyAudioEditorController`, `GameBoyAudioPlayer`, `ModVgmImportService`).
  - [x] ZX Spectrum y Amstrad CPC (Z88DK), convertidores gráficos PNG a bitmap.
  - [x] Atari XE/XL (CC65).
  - [x] Commodore 64 (CC65 / VICE): plantillas, detección de plataforma, compilación y ejecución integrada con VICE.
  - [x] Sega Master System / Game Gear: plantillas, detección y compilación (`launchSmsEmulator` queda como alias sin uso; el flujo real reutiliza Emulicious).
  - [x] Opción independiente "Compilar y ejecutar" (Build & Run).
  - [x] Emulador CPC nativo Caprice32 (`cap32`) en `libs/emulators/cap32`, con carga de medios y arranque automático con `--autocmd`.
  - [x] Emuladores MSX y NES empaquetados e integrados: `openMSX` (`libs/emulators/openmsx`, carga de ROM y `.dsk` con `-diska`) y `Mesen` (`libs/emulators/mesen`, `.nes` posicional), con sus perfiles de plataforma y enlaces en el menú Ayuda.
- [x] **Editores Gráficos y de Assets**:
  - [x] Editor de Mapas de Tiles (`TilemapEditorController`) con scroll, capas de colisión y generación de arreglos C.
- [x] **Análisis y Refactorización**:
  - [x] Análisis Estático en Tiempo Real (`StaticAnalysisService`) para detección de errores y advertencias.
  - [x] Renombrado Seguro de Símbolos en Proyecto (`RenameRefactoringService`) con propagación automática por límites de palabra (`\b`).
  - [x] Estadísticas del proyecto (`ProjectStatisticsService`).
  - [x] Marketplace dinámico de idiomas y plugins.
  - [x] Terminal integrada con soporte PTY (`SamarucPtyTtyConnector`).
  - [x] Gestión de sesión y preferencias de apariencia (Modo oscuro modernizado y clásico).

---

## 🎯 Próximos Pasos y Nuevas Funcionalidades Propuestas

### 1. Experiencia de Edición Avanzada (Estilo IntelliJ / VS Code)
- [x] **Paleta de Comandos (`Ctrl+Shift+P`)**: Buscador flotante rápido para ejecutar cualquier comando, configuración, SDK o herramienta del IDE sin usar el menú superior. Incluye apertura rápida de archivos del proyecto (`Ctrl+P`).
- [ ] **Acciones Rápidas y Quick Fixes (Bombilla / Bulb Actions)**: Correcciones automáticas y sugerencias contextuales ante errores de compilación (ej. añadir includes faltantes, declarar prototipos).

### 2. Refactorización Avanzada
- [ ] **Jerarquía de Llamadas (Call Hierarchy)**: Visualización de qué funciones llaman a una función seleccionada y a qué funciones llama esta.

### 3. Control de Versiones y Colaboración (Git)
- [x] **Panel Git Integrado (Source Control View)**: panel de archivos modificados (`git status --porcelain`), diff visual en línea coloreado por tipo de línea, historial, staging por archivo, commit, pull, push, stash y restauración (`GitPanelController`, `GitService`, `GitCli`, `GitDiffViewer`).
  - [x] Staging y desstaging por archivo (`GitService.addFile` / `unstageFile`).
  - [x] Separar la vista "staged" de la vista "unstaged".
  - [x] Mover el panel a la barra lateral (`sidebarTabPane` / `gitSidebarTab`).
  - [x] Generar diff de archivos *untracked* (`??`) con `GitService.diffUntracked`.
- [x] **Gestión de Ramas (Branch Manager)**: selector de ramas y creación de ramas desde el panel Git y desde el menú contextual del explorador (`git checkout -b`).
  - [x] Interacción de la rama desde la barra de estado (`lblGitBranch` abre el panel Git).
- [x] **Explorador de Repositorios GitHub**: búsqueda en la API, catálogo, clonación con `git clone` y fallback a ZIP, listado y borrado de repos clonados, releases e issues (`GitHubRepoBrowserController`, `GitHubCloneService`, `GitHubApiService`).
  - [x] Acción de "Actualizar" (pull) sobre un repositorio ya clonado.

### 4. Emulación y Depuración Avanzada (Retro Debugging)
- [ ] **Depurador Fuente a Fuente Integrado (Source-level Debugger)**: disponible para Game Boy (GBDK) con Emulicious desde la 1.3.11.
  - [x] Game Boy: breakpoints en el margen (`F9`), ejecución paso a paso, pila de llamadas, variables locales, registros del hardware y expresiones vigiladas (`EmuliciousDebugSession`, `DebugController`).
  - [ ] Master System, Game Gear y MSX, y después el resto de plataformas.
  - [ ] Breakpoints condicionales y guardados con el proyecto.
  - [ ] Visor de memoria RAM, VRAM y paletas, y desensamblado.
- [ ] **Profiler de Ciclos de Reloj (T-States & Scanlines Analyzer)**: Herramienta de rendimiento para medir ciclos de CPU consumidos por rutinas críticas, optimizando código para pantallas de 50/60 Hz.

### 5. Herramientas Gráficas y de Audio Expandidas
- [ ] **Optimizador y Compresor de Tilesets**:
  - [x] Detección de tiles duplicados y, en Game Boy Color, espejados (Flip X/Y) en el conversor PNG → Game Boy (`TileDeduplicator`).
  - [ ] Tiles espejados en Master System y NES.
  - [ ] Compresión RLE y bitpacking.
- [ ] **Visor de Atributos de ZX Spectrum (Attribute Clash Analyzer)**:
  - [x] Conversor PNG → ZX Spectrum: cuenta, marca y corrige los bloques de 8x8 con más de dos colores (`ZxAttributeClash`).
  - [ ] Llevarlo al editor de pantallas ZX.
- [ ] **Tracker de Audio Multi-Canal Mejorado**: Exportación directa a formatos de driver populares (Arkos Tracker, AY/YM, Beep/PSG drivers).

### 6. Nuevas Plataformas y SDKs Retro
- [x] **MSX (Z88DK / openMSX)**: Plantillas, compilación, detección, editor de tiles/audio y emulación integrada. MSX2 queda fuera del alcance actual.
- [x] **NES / Famicom (CC65 / Mesen)**: Plantillas, compilación, detección, editor de tiles/audio y emulación integrada.

### 7. Ecosistema, Plugins e Inteligencia Artificial
- [ ] **SDK de Plugins Oficial y Documentado**: El manual in-app (`manual-plugins.html`) y la API (`com.retroeditor.plugin`) ya existen; falta documentación versionada y un formato de paquete estable (`.samaruc-plugin`).
- [ ] **Asistente IA Local / LLM Assistant (Ollama / Local API)**: Integración opcional con modelos locales para sugerir optimizaciones de código ensamblador, explicar rutinas retro complejas o generar esqueletos de juego.
